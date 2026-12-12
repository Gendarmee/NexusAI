# Архитектура NexusAI

## 1. Контекст

NexusAI — агрегатор AI-возможностей с собственной моделью доступа и биллинга. Пользователь
получает один OpenAI-совместимый API и консоль; платформа сама решает, в какой провайдер
отправить запрос (OpenRouter, OpenAI, Ollama, локальный voice-service или mock), списывает токены
и сохраняет историю.

### Основные сценарии

1. Пользователь входит через Keycloak и общается в веб-консоли.
2. Серверная интеграция создаёт API-ключ и вызывает `/v1/...` из OpenAI SDK.
3. Платформа проверяет баланс, резервирует токены, проксирует запрос и списывает факт.
4. Пользователь покупает тариф (Stripe или mock), Billing начисляет токены.
5. Инженер смотрит метрики, логи и трейсы в Grafana.

---

## 2. Компоненты

| Компонент | Порт | Ответственность |
|---|---:|---|
| `web` (Nginx + React) | 80 | SPA, reverse proxy, Keycloak proxy, SSE |
| `gateway` | 8081 | аутентификация, маршрутизация, rate limit, Swagger-агрегация |
| `discovery-server` | 8761 | Eureka |
| `user-service` | 8082 | профили, API-ключи, `user.created` |
| `billing-service` | 8083 | планы, подписки, ledger, резервы, usage |
| `payment-service` | 8084 | Stripe/mock checkout, webhook, outbox |
| `chat-service` | 8086 | OpenAI API, провайдеры, голос, embeddings, images |
| `voice-service` | 8000 | faster-whisper STT, espeak-ng TTS (профиль `voice`) |
| `keycloak` | 8080 | OIDC, пользователи, роли |
| `nexus-postgres` | 5432 | БД `nexus` + схемы сервисов, БД `keycloak` |
| `kafka` | 29092 (host) | события |
| `redis` | 6379 | кэш API-ключей, rate limit |
| `prometheus` | 9090 | метрики |
| `loki` | 3100 | логи |
| `tempo` | 3200 | трейсы |
| `alloy` | 4317/4318/9080 | единый коллектор |
| `grafana` | 3000 | дашборды |

---

## 3. Поток аутентификации

### Браузер

1. React показывает собственную минималистичную форму входа, без редиректа на hosted-страницу
   Keycloak.
2. Форма отправляет `grant_type=password` на token endpoint Keycloak (Direct Access Grant,
   client `nexus-web`). Клиент публичный, `directAccessGrantsEnabled=true`.
3. Access/refresh token сохраняются в браузере; access token обновляется через
   `grant_type=refresh_token`, refresh — по истечении.
4. Запрос идёт на Nginx → Gateway с `Authorization: Bearer <JWT>`.
5. `AuthenticationWebFilter` валидирует подпись через JWK Set Keycloak.
6. `UserContextFilter` добавляет `X-User-Id`, `X-User-Email`, `X-User-Name`, `X-User-Roles`.
7. Downstream-сервисы доверяют этим заголовкам, потому что они доступны только внутри Docker-сети
   и Gateway удаляет входящие поддельные `X-User-*`.

> Direct Access Grant выбран для demo/UX, чтобы не уводить пользователя на отдельный экран.
> Для production используйте Authorization Code + PKCE и BFF с HttpOnly-сессией; не храните
> refresh token в localStorage.

### API-ключ

1. Клиент передаёт `Authorization: Bearer nx_...`.
2. Gateway проверяет кэш Redis `nexus:apikey:<sha256>`.
3. При промахе вызывает `POST /internal/api-keys/validate` User-Service с `X-Internal-Token`.
4. User-Service сравнивает HMAC-SHA256 и возвращает профиль/роли.
5. Gateway кэширует результат на 60 секунд и создаёт `NexusPrincipal`.
6. Дальше — те же `X-User-*` заголовки.

### Роли

- `USER` — обычный доступ.
- `ADMIN` — `/api/v1/admin/**`.
- Gateway проверяет `hasRole("ADMIN")`; сервисы дополнительно вызывают `AdminGuard`.

---

## 4. Поток чата и биллинга

```text
Client
  │ POST /v1/chat/completions (stream=true)
  ▼
Gateway ── auth, rate limit, X-User-*
  ▼
Chat-Service
  1. ModelCatalogService: модель + capability CHAT
  2. ConversationService: история, сохранение user message
  3. TokenEstimator: prompt + max_tokens
  4. BillingClient.reserve(requestId, estimated)
  5. Provider.stream(...)
  6. SSE chunks → client
  7. BillingClient.settle(actual usage)
  8. save assistant message + request_log
```

### Резервирование

- `token_accounts.balance` — всего токенов.
- `token_accounts.reserved` — зарезервировано под активные запросы.
- `available = balance - reserved`.
- `reservations` — по одной на `requestId`, статусы `RESERVED/SETTLED/RELEASED/EXPIRED`.
- `settle` освобождает резерв и списывает фактическое значение; идемпотентен.
- Просроченные резервы освобождает `AccountService.expireReservations()`.

Если фактический usage превысил резерв, баланс может уйти в минус; следующий запрос получит 402.
Это осознанный компромисс: провайдер не должен терять токены из-за недооценки prompt.

### Стриминг и обрывы

- `Flux<ServerSentEvent<String>>` отдаёт чанки в формате OpenAI.
- При завершении отправляется финальный usage-чанк и `data: [DONE]`.
- При отмене клиентом `doOnCancel` вызывает финализацию со статусом `CANCELED`.
- Частичный ответ сохраняется, резерв освобождается/списывается по фактическому тексту.

---

## 5. Подписка и платёжный поток

Одна подписка на пользователя. `FREE` создаётся автоматически, платные тарифы — это recurring
subscription, а не одноразовый пакет токенов.

```text
Browser → POST /api/v1/payments/checkout
Payment-Service → Billing-Service GET /api/v1/plans/{code}
Payment-Service → Billing-Service GET /internal/billing/subscriptions/{userId}
  - если этот же тариф уже ACTIVE и renewal=false → 409, повторная покупка запрещена
  - если выбран другой тариф → plan change, новый период начинается сразу
  - renewal=true разрешает досрочное продление текущего периода
Payment-Service → Stripe Checkout (SUBSCRIPTION) / mock URL
Browser → Stripe / mock checkout
Stripe → POST /api/v1/payments/webhook/stripe
Payment-Service:
  - проверка подписи
  - payment_events(event_id) идемпотентность
  - payments.status = SUCCEEDED
  - outbox_events(payment.succeeded)
OutboxPublisher → Kafka nexus.payment.succeeded
Billing-Service:
  - processed_events(event_id)
  - subscriptions: план, период, provider, providerSubscriptionId
  - token_accounts: пополнение до квоты тарифа (не выше неё)
  - token_transactions: SUBSCRIPTION_START / PLAN_CHANGE / SUBSCRIPTION_RENEWAL
```

`POST /api/v1/billing/subscription/cancel` отключает автопродление, `.../resume` включает его
обратно. Mock-подписки продлеваются планировщиком Billing (`renewDue`), Stripe — через
`invoice.paid` (создаёт renewal payment и продлевает период; проверено подписанным тестовым
событием, реальный Stripe-ключ ещё не использовался).
При исчерпании квоты Chat возвращает `402 insufficient_quota`; в UI появляется баннер с
переходом в тарифы, где можно сменить тариф или досрочно продлить текущий период.

Mock-платёж проходит тот же путь, но `POST /api/v1/payments/mock/{id}/complete` вызывает
`markSucceeded` напрямую и кладёт событие в outbox.

---

## 6. Данные

### `user_service`

- `user_profiles` — id = Keycloak `sub`, email, displayName, roles, provisioned.
- `api_keys` — prefix, HMAC hash, last4, revoked_at, last_used_at.

### `billing`

- `plans` — код, цена, токены, срок, features JSON.
- `subscriptions` — одна запись на пользователя: plan, status, provider, providerSubscriptionId,
  period start/end, cancelAtPeriodEnd. План меняется в той же записи, история платежей остаётся
  в Payment-Service.
- `token_accounts` — balance/reserved/lifetime.
- `reservations` — requestId, reserved/charged, status.
- `token_transactions` — ledger, уникальный `reference_id`.
- `usage_records` — модель, токены, latency, статус.
- `processed_events` — идемпотентность Kafka.

### `payment`

- `payments` — платёж, провайдер, статус, checkout URL.
- `payment_events` — сырые webhook-события.
- `outbox_events` — гарантированная публикация.

### `chat_service`

- `models` — каталог и маршрутизация.
- `conversations` — диалоги.
- `messages` — JSON-контент, токены, статус.
- `request_logs` — метаданные запросов без текста промптов.

Все схемы создаются Flyway при старте сервиса.

---

## 7. Надёжность

- **Outbox** в Payment: событие и платёж пишутся в одной транзакции; публикация повторяется.
- **Идемпотентность**: `payment_events.event_id`, `processed_events.event_id`,
  `token_transactions.reference_id`, `usage_records.request_id`, `reservations.request_id`.
- **Retry**: Kafka listener по умолчанию повторяет сообщение; ошибки парсинга логируются.
- **Circuit breaker**: явного Resilience4j нет; таймауты WebClient (180 c) и понятные 502/503
  ошибки. Следующий шаг — добавить Resilience4j.
- **Healthchecks** у Postgres, Redis, Kafka, сервисов, web.
- **Graceful shutdown** включён у Spring-сервисов.

---

## 8. Масштабирование

- Gateway, User, Billing, Payment, Chat — stateless (кроме Redis/БД).
- Chat можно масштабировать горизонтально; SSE держится на Netty.
- Billing использует pessimistic lock на строке аккаунта — это осознанный выбор для корректности
  ledger. При высоком RPS стоит перейти на очередь списаний или партиционирование по userId.
- Kafka partitions = 1 в локальной конфигурации; для продакшена увеличить.
- Gateway по умолчанию маршрутизирует по Docker DNS (`http://user-service:8082` и т.д.), поэтому
  пересоздание контейнера не требует правки конфига. Eureka (`EUREKA_ENABLED=true`) остаётся
  заготовкой для `lb://` и горизонтального масштабирования.

---

## 9. Observability

- Метрики: Micrometer → `/actuator/prometheus` → Prometheus (прямой scrape сервисов).
- Трейсы: Micrometer Tracing + `spring-boot-starter-opentelemetry` → OTLP HTTP → Alloy → Tempo.
- Логи: JSON в stdout → Docker → Alloy → Loki.
- Correlation: `X-Request-Id` → `correlation_id` в MDC; `traceId`/`spanId` от Micrometer.
- Grafana datasource `PostgreSQL` читает таблицы billing/payment для бизнес-дашбордов.

---

## 10. Границы и компромиссы

- Внутренние сервисы не публикуют порты наружу (кроме Gateway и web); это упрощает модель доверия.
- API-ключи кэшируются 60 секунд: отзыв ключа применяется с задержкой.
- Stripe Checkout — subscription mode; `invoice.paid` создаёт renewal payment и продлевает
  период. С реальным Stripe-ключом ещё не прогонялся.
- Mock-провайдеры нужны для локального запуска и тестов, а не для продакшена.
