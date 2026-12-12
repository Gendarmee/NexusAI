# NexusAI: руководство разработчика

Это практическая карта проекта: как он устроен, где что лежит, как поднять, как менять и где
обычно возникают проблемы. Детали API — в [API.md](API.md), инфраструктура — в
[ARCHITECTURE.md](ARCHITECTURE.md), эксплуатация — в [OPERATIONS.md](OPERATIONS.md).

## 1. Что это за система

NexusAI — OpenAI-совместимый агрегатор AI-провайдеров с собственной авторизацией, биллингом и
веб-консолью.

Клиент работает с одним API:

```text
POST /v1/chat/completions
POST /v1/audio/transcriptions
POST /v1/audio/speech
POST /v1/embeddings
POST /v1/images/generations
GET  /v1/models
```

Платформа сама выбирает провайдера по модели: OpenRouter, OpenAI, Ollama, локальный
voice-service или mock. Перед запросом проверяется и резервируется квота токенов, после —
списывается фактический usage.

## 2. Общая архитектура

```mermaid
flowchart LR
    Browser[React SPA] -->|JWT / API key| Nginx[Nginx :80]
    SDK[OpenAI SDK / curl] -->|Bearer nx_...| Nginx
    Nginx --> Gateway[Gateway :8081]
    Gateway -->|X-User-*| User[User-Service :8082]
    Gateway -->|X-User-*| Billing[Billing-Service :8083]
    Gateway -->|X-User-*| Payment[Payment-Service :8084]
    Gateway -->|X-User-*| Chat[Chat-Service :8086]

    User --> PG[(PostgreSQL)]
    Billing --> PG
    Payment --> PG
    Chat --> PG
    User --> Kafka[(Kafka)]
    Payment --> Kafka
    Kafka --> Billing

    Gateway --> Redis[(Redis)]
    Gateway --> Keycloak[Keycloak]
    Chat --> External[OpenRouter / OpenAI]
    Chat --> Ollama[Ollama]
    Chat --> Voice[voice-service]

    Prometheus -->|scrape| Services[All services]
    Services -->|OTLP traces| Alloy[Alloy]
    Docker[Docker logs] --> Alloy
    Alloy --> Tempo
    Alloy --> Loki
    Grafana --> Prometheus
    Grafana --> Loki
    Grafana --> Tempo
```

Ключевая идея: **Gateway — единственная публичная точка входа**. Внутренние сервисы не
публикуют порты наружу и доверяют заголовкам `X-User-Id`, `X-User-Email`, `X-User-Name`,
`X-User-Roles`, которые Gateway очищает от подделок и добавляет сам.

## 3. Сервисы

| Сервис | Стек | Ответственность |
|---|---|---|
| `web` | React 19, Vite 6, Nginx | SPA, reverse proxy, Keycloak proxy, SSE |
| `gateway` | Spring WebFlux, Security, Redis | JWT/API-key auth, rate limit, маршрутизация, Swagger |
| `user-service` | Spring MVC, JPA, Flyway | профили, API-ключи, `user.created` |
| `billing-service` | Spring MVC, JPA, Flyway | планы, подписки, ledger, резервы, usage |
| `payment-service` | Spring MVC, JPA, Stripe SDK | checkout, webhook, outbox, mock-платежи |
| `chat-service` | Spring WebFlux, R2DBC, Flyway | OpenAI API, провайдеры, SSE, STT/TTS, embeddings, images |
| `voice-service` | FastAPI, faster-whisper, espeak-ng | локальные STT/TTS, профиль `voice` |
| `discovery-server` | Eureka | опциональный discovery; по умолчанию не используется маршрутами |
| `keycloak` | Keycloak 26 | OIDC, direct grant для demo-входа, роли, пользователи |
| `nexus-postgres` | PostgreSQL 16 | БД `nexus` + схемы сервисов, отдельная БД `keycloak` |
| `kafka` | Kafka 3.9 KRaft | события между сервисами |
| `redis` | Redis 7 | кэш API-ключей, rate limiter |
| `prometheus/loki/tempo/alloy/grafana` | observability | метрики, логи, трейсы, дашборды |

### Порты

Внутри Docker:

- gateway `8081`, user `8082`, billing `8083`, payment `8084`, chat `8086`
- postgres `5432`, redis `6379`, kafka `9092`, keycloak `8080`
- voice `8000`, ollama `11434`

На хосте:

- web `80`, gateway `8088`, keycloak `8089` (+ management `9001`), postgres `5433`,
  kafka `29092`, redis `6379`, Eureka `8761`, Prometheus `9090`, Grafana `3000`.

## 4. Структура репозитория

```text
Shared/                 общие ApiError, PageResponse, headers, Kafka events
Gateway/                auth, routes, rate limit, Swagger aggregation
User-Service/           профили и API-ключи
Billing-Service/        планы, подписки, ledger, резервы, usage
Payment-Service/        Stripe/mock, webhook, outbox
Chat-Service/           OpenAI API, провайдеры, история, голос, embeddings, images
Discovery-Server/       Eureka
voice-service/          FastAPI + faster-whisper + espeak-ng
web/                    React SPA + Nginx
infrastructure/         Keycloak realm, Prometheus, Loki, Tempo, Alloy, Grafana
docker/                 Dockerfile.service
scripts/                demo.ps1 / demo.sh
docs/                   архитектура, API, операции, статус
```

Java-модули — один Gradle multi-project. `settings.gradle` подключает только существующие
директории, чтобы Docker-сборка одного сервиса не тащила остальные.

## 5. Потоки

### 5.1 Вход в браузере

1. `web` загружает SPA и показывает свою форму входа (`App.tsx` → `LoginGate`).
2. Форма вызывает Keycloak token endpoint с `grant_type=password`, client `nexus-web`,
   realm `nexus` (Direct Access Grant). Пользователь не уходит на hosted-страницу Keycloak.
3. Access/refresh token сохраняются в `localStorage`; `getToken()` обновляет access token через
   refresh token за 30 секунд до истечения.
4. JWT уходит в `Authorization: Bearer ...` на Nginx → Gateway.
5. Gateway валидирует подпись по JWK Set Keycloak.
6. `UserContextFilter` добавляет `X-User-*` и `X-Request-Id`.
7. Сервис читает `@CurrentUser` / `UserContext`.

Демо-пользователи: `demo/demo`, `admin/admin`.

> Это demo-подход. Для production нужен Authorization Code + PKCE и BFF/HttpOnly-сессия;
> Direct Access Grant и refresh token в localStorage — компромисс ради UX без редиректа.

### 5.2 API-ключ

1. Клиент передаёт `Authorization: Bearer nx_...`.
2. Gateway считает SHA-256 и смотрит Redis `nexus:apikey:<hash>`.
3. При промахе вызывает `POST /internal/api-keys/validate` в User-Service с
   `X-Internal-Token`.
4. User-Service проверяет HMAC-SHA256 с `API_KEY_PEPPER`.
5. Gateway кэширует результат на 60 секунд и создаёт `NexusPrincipal`.

Смена `API_KEY_PEPPER` инвалидирует все старые ключи.

### 5.3 Чат и биллинг

```text
POST /v1/chat/completions
  → Gateway: auth + rate limit
  → Chat: модель + capability, история, token estimate
  → Billing: reserve(requestId, estimated)
  → provider: stream / completion
  → SSE chunks клиенту
  → Billing: settle(requestId, actual usage)
  → Chat: assistant message + request_log
```

Если клиент оборвал SSE, Chat финализирует запрос со статусом `CANCELED`, сохраняет частичный
ответ и освобождает/списывает резерв.

Биллинг:

- `balance` — всего токенов, `reserved` — под активные запросы, `available = balance - reserved`.
- `reservations` уникальны по `requestId`, статусы `RESERVED/SETTLED/RELEASED/EXPIRED`.
- `settle` идемпотентен; `credit` идемпотентен по `reference_id`.
- Просроченные резервы освобождаются планировщиком (TTL по умолчанию 900 секунд).
- Если фактический usage больше резерва, баланс может уйти в минус; следующий запрос получит
  `402`. Это осознанный компромисс.

### 5.4 Подписки

- У пользователя одна запись `subscriptions`; `FREE` создаётся автоматически.
- Один активный тариф. Повторный checkout того же тарифа → `409`.
- Другой тариф — смена плана: новый период начинается сразу, квота пополняется **до** лимита
  нового тарифа (не суммируется бесконечно).
- `cancel` отключает автопродление, `resume` включает обратно.
- Mock-подписки продлеваются планировщиком Billing.
- Stripe Checkout — `SUBSCRIPTION`; `invoice.paid` создаёт renewal payment и продлевает период.
- `renewal=true` в checkout — явное досрочное продление текущего периода.
- Если токены кончились: `402 insufficient_quota`, в UI баннер и кнопка «Продлить сейчас» или
  смена тарифа.

### 5.5 Платежи и события

```text
checkout → payment-service → Stripe / mock
webhook / mock complete → payment SUCCEEDED
  → outbox_events(payment.succeeded)
  → Kafka nexus.payment.succeeded
  → Billing: activatePaid / renewal
```

Kafka topics:

- `nexus.user.created` — User → Billing (создать FREE-подписку).
- `nexus.payment.succeeded` — Payment → Billing.
- `nexus.payment.failed` — Payment → Billing.
- `nexus.billing.events` — зарезервировано под будущие события.

Payment использует transactional outbox, поэтому падение Kafka не теряет событие.

## 6. Данные

Один PostgreSQL, но **отдельные схемы**:

### `user_service`

- `user_profiles` — id, email, displayName, roles, provisioned.
- `api_keys` — prefix, HMAC hash, last4, revoked_at, last_used_at.

### `billing`

- `plans` — код, цена, токены, durationDays, features.
- `subscriptions` — одна запись на пользователя, plan/status/provider/period.
- `token_accounts` — balance/reserved/lifetime.
- `reservations` — requestId, reserved/charged, status, expiresAt.
- `token_transactions` — ledger, уникальный `reference_id`.
- `usage_records` — модель, токены, latency, статус.
- `processed_events` — идемпотентность Kafka.

### `payment`

- `payments` — платёж, провайдер, статус, provider ids, idempotency key.
- `payment_events` — обработанные webhook-события.
- `outbox_events` — события для Kafka.

### `chat_service`

- `models` — id, provider, upstream model, capabilities, context, multiplier, free.
- `conversations`, `messages`, `request_logs`.

Flyway-миграции лежат в `src/main/resources/db/migration`. Chat использует R2DBC, но Flyway
инициализируется отдельным `ChatFlywayConfig`; таблицы в сущностях указаны как
`@Table(..., schema = "chat_service")`. При добавлении таблиц в Chat не забывай про schema.

### 6.1 Flyway-миграции

Миграции есть в четырёх сервисах, у каждого своя история в своей schema:

| Сервис | Файлы | Что создаёт |
|---|---|---|
| User | `V1__init.sql` | `user_profiles`, `api_keys` |
| Billing | `V1__init.sql`, `V2__seed_plans.sql` | plans, subscriptions, token_accounts, reservations, transactions, usage, processed_events + FREE/PRO/ULTRA |
| Payment | `V1__init.sql` | payments, payment_events, outbox_events |
| Chat | `V1__init.sql`, `V2__seed_models.sql` | models, conversations, messages, request_logs + каталог моделей |

Правила:

- Применённую миграцию **нельзя менять** — Flyway проверяет checksum и упадёт.
- Новая схема/поле — новый файл `V3__description.sql`; сервис применит его при старте.
- Не нужен отдельный `flyway` CLI: миграции запускает сам сервис.
- User/Billing/Payment используют `spring-boot-starter-flyway`; Chat — явный `ChatFlywayConfig`.
- История лежит в `<schema>.flyway_schema_history`; при ошибке сервис не стартует, смотри
  `docker compose logs <service>`.
- `docker compose down -v` удаляет volumes, и миграции применяются с нуля (данные теряются).
- Keycloak не использует эти миграции: его БД создаётся `infrastructure/databases/init.sql`,
  а realm импортируется из `infrastructure/keycloak/realm-config.json`.

## 7. API и модели

Полный список — в [API.md](API.md). Основное:

- `/v1/chat/completions` — JSON и SSE, поддерживает `conversation_id`.
- `/v1/models` — OpenAI-формат, публичный.
- `/v1/audio/transcriptions`, `/v1/audio/speech`.
- `/v1/embeddings`, `/v1/images/generations`.
- `/api/v1/billing/me`, `/transactions`, `/usage`, `/subscription/cancel|resume`.
- `/api/v1/payments/checkout`, `/me`, `/mock/{id}/complete`.
- `/api/v1/users/me`, `/api/v1/users/me/api-keys`.
- `/api/v1/admin/**` — только `ADMIN`.

Модели seeded в `Chat-Service/src/main/resources/db/migration/V2__seed_models.sql`:
`nexus/chat`, `nexus/chat-pro`, `nexus/chat-max`, `nexus/chat-openai`, `nexus/local`,
`nexus/whisper*`, `nexus/tts*`, `nexus/embed*`, `nexus/image*`.

Провайдеры выбираются по полю `models.provider`:
`MOCK`, `OPENROUTER`, `OPENAI`, `OLLAMA`, `LOCAL_WHISPER`, `LOCAL_TTS`, `OPENAI_*`.

## 8. Локальная разработка

### Полный стек

```bash
cp .env.example .env
docker compose up --build -d
docker compose ps
```

Открыть:

- http://localhost — консоль
- http://localhost/swagger-ui/index.html
- http://localhost:3000 — Grafana (`admin/admin`)

### Профили

```bash
# локальный голос
docker compose --profile voice up -d voice-service

# Ollama + модель
docker compose --profile local-ai up -d ollama ollama-pull
```

После изменения `.env`:

```bash
docker compose up -d --force-recreate chat-service
```

Именно `--force-recreate`: обычный `restart` не перечитывает env контейнера.

### Frontend dev

```bash
cd web
npm ci
npm run dev
```

Vite на `http://localhost:3000`, проксирует `/api`, `/v1`, `/openapi`, `/swagger-ui`,
`/v3/api-docs` на Gateway `8088`, `/keycloak` на Keycloak `8089`. Это важно: если запускать
Vite без Docker, Gateway и Keycloak всё равно должны быть подняты.

Визуальный слой разделён на два файла: `styles.css` — базовая структура/компоненты,
`theme.css` — ChatGPT-подобная нейтральная тема, прямые углы и зелёный акцент. На `/chat`
Layout скрывает общий sidebar/topbar, а сама страница чата занимает весь viewport.

### IntelliJ IDEA

- Открывай корень `NexusAI`, не `Gateway/` и не `Payment-Service/`.
- Gradle JVM — JDK 21 (`ms-21` в текущей конфигурации), источник — `gradle-wrapper.properties`.
- В Gradle-панели должен быть один корень и 8 модулей. Если появились linked-проекты
  `Gateway`/`Payment-Service` — Detach.
- Lombok: `Settings → Compiler → Annotation Processors → Enable annotation processing`.
- После изменений в Gradle: `Reload All Gradle Projects`; при странной подсветке —
  `File → Invalidate Caches / Restart`.
- Вложенные `settings.gradle`/`gradlew` в сервисах специально удалены: они создавали
  несколько Gradle-корней и ломали sync.

### Тесты

```bash
# Linux/macOS
./gradlew test

# Windows
.\gradlew.bat test

# без локального Gradle
docker run --rm -v "${PWD}:/workspace" -v nexus-gradle-cache:/home/gradle/.gradle \
  -w /workspace gradle:9.7.1-jdk21-alpine gradle test --no-daemon --console=plain
```

Frontend:

```bash
cd web
npm run build
```

CI делает backend tests, frontend build, `docker compose config --quiet` и сборку образов.

### Полезные команды

```bash
docker compose logs -f --tail=200 gateway
docker compose ps
docker compose config --quiet
docker compose exec nexus-postgres psql -U nexus -d nexus
docker compose exec nexus-postgres psql -U nexus -d nexus -c '\dn'
```

## 9. Как расширять

### Добавить модель

1. Добавь строку в `chat_service.models` через админку
   (`POST /api/v1/admin/models`) или SQL.
2. Укажи `provider`, `upstream_model`, `capabilities`, `multiplier`, `free`, `context_length`.
3. Провайдер должен быть реализован и доступен (`ChatProviderFactory`).
4. Для OpenRouter можно вызвать `POST /api/v1/admin/models/sync` — импортирует каталог.

### Добавить провайдера

1. Реализуй интерфейс `ChatProvider` (или STT/TTS/Embedding/Image).
2. Поставь `@Component`, верни уникальный `provider()`.
3. `ChatProviderFactory` соберёт его автоматически.
4. Добавь модель с этим provider и настрой env/URL.

### Платёжные провайдеры

- `GET /api/v1/payments/providers` возвращает `{stripeEnabled, mockEnabled}`.
- UI показывает Stripe только если `stripeEnabled=true`; иначе активен Mock.
- Stripe включается `STRIPE_ENABLED=true` + `STRIPE_SECRET_KEY` + `STRIPE_WEBHOOK_SECRET`.
- Mock не требует ключей и работает всегда.

### Добавить тариф

1. `POST /api/v1/admin/plans` или Flyway seed.
2. Поля: code, name, priceCents, currency, tokens, durationDays, features, active.
3. UI подхватит через `GET /api/v1/plans`.

### Добавить endpoint

1. Контроллер в сервисе.
2. Если нужен внешний доступ — route в `Gateway/src/main/resources/application.yml`.
3. Если endpoint публичный — добавь в `nexus.gateway.public-endpoints`.
4. Для защищённого — Gateway прокидывает `X-User-*`; сервис читает `@CurrentUser`.
5. Опиши в OpenAPI/Swagger и `docs/API.md`.

## 10. Подводные камни

### Gateway и Docker DNS

Маршруты Gateway статические: `http://user-service:8082` и т.д., `EUREKA_ENABLED=false`.
После пересоздания downstream-контейнера Gateway может держать старый IP и вернуть
`502/500`. Решение: `docker compose restart gateway`. Eureka можно включить, но сервисы
дополнительно должны регистрироваться; сейчас это опциональная заготовка.

### Keycloak `sub`

В этом realm access token может не содержать `sub` (мы наблюдали это). Gateway берёт
`sub`, иначе `preferred_username`, и детерминированно превращает в UUID. Не завязывай
downstream-логику на наличие `sub`.

### Keycloak realm import

Realm импортируется только при пустой БД Keycloak. Если менял `realm-config.json`, а БД уже
создана, изменения не применятся. Для чистого старта — `docker compose down -v` (удалит данные).

### `nexus-postgres` init

`infrastructure/databases/init.sql` создаёт БД `keycloak` с owner `nexus`. Не меняй
`DB_USER` на другое имя без правки init.sql.

### Chat R2DBC

Chat использует R2DBC, а не JPA. Сущности должны указывать schema `chat_service`, а вставки с
заранее заданным UUID лучше делать через `R2dbcEntityTemplate.insert(...)`, иначе Spring Data
может попытаться сделать UPDATE.

### Токены и 402

`402 insufficient_quota` — не ошибка провайдера. Запрос не уходит в модель. В UI есть баннер и
переход в тарифы. Если баланс ушёл в минус из-за фактического usage больше резерва, следующий
запрос тоже получит 402 до пополнения/продления.

### Секреты

`.env` в `.gitignore`. Не коммить `OPENROUTER_API_KEY`, `OPENAI_API_KEY`, Stripe keys,
`API_KEY_PEPPER`, `INTERNAL_API_TOKEN`. Внутренние вызовы должны использовать
`X-Internal-Token`.

### Порты

Внутри Docker и на хосте порты разные: Gateway `8081`/`8088`, Keycloak `8080`/`8089`,
Postgres `5432`/`5433`. В конфигах сервисов — внутренние; в браузере/curl — хостовые.

## 11. Безопасность и production

- Gateway валидирует JWT по JWK Set и API-ключи по HMAC.
- Downstream-сервисы не публикуют порты и доверяют `X-User-*`; не выставляй их наружу.
- Rate limit в Redis на Gateway.
- Stripe webhook проверяется по подписи.
- Для production: TLS, `KC_HOSTNAME`, отключить `start-dev`, закрыть Grafana, Vault/Secrets
  Manager, увеличить Kafka replication factor, добавить Alertmanager.
- Смени `API_KEY_PEPPER` — старые API-ключи станут невалидными.

## 12. Что ещё не закрыто

- Нет полноценных интеграционных Testcontainers-тестов; покрытие unit-тестами частичное.
- Stripe recurring проверен подписанным тестовым webhook, но не реальным Stripe-ключом.
- OpenAI-провайдер не проверялся без ключа; OpenRouter проверен.
- Eureka не используется маршрутами по умолчанию.
- Nexus Repository и Kubernetes-манифесты не добавлены.
- Нет pay-as-you-go пакетов токенов: только квота подписки, смена тарифа и досрочное продление.
- Gateway требует перезапуска после пересоздания downstream-контейнеров (см. выше).

## 13. Куда смотреть дальше

- [ARCHITECTURE.md](ARCHITECTURE.md) — подробные потоки и схемы.
- [API.md](API.md) — endpoints и примеры.
- [OPERATIONS.md](OPERATIONS.md) — запуск, порты, troubleshooting, Docker-диск.
- [IMPLEMENTATION.md](IMPLEMENTATION.md) — соответствие ТЗ и отклонения.
- [STATUS.md](STATUS.md) — что проверено вживую и что осталось.
