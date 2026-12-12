# Реализация и отклонения от ТЗ

Документ фиксирует, что именно сделано, что отличается от исходного технического задания и что
осталось на следующий этап.

## Соответствие функциональным требованиям

| Требование ТЗ | Статус | Где |
|---|---|---|
| ФТ-1.1 Регистрация/аутентификация | ✅ | Keycloak realm `nexus`, OIDC, custom login (direct grant), JWT |
| ФТ-1.2 Профиль | ✅ | `User-Service`, `/api/v1/users/me` |
| ФТ-1.3 Роли | ✅ | `USER`/`ADMIN`, Gateway + AdminGuard |
| ФТ-2.1 Тарифы | ✅ | `Billing-Service`, Flyway seed + admin CRUD |
| ФТ-2.2 Подписки | ✅ | период, статус, отмена автопродления |
| ФТ-2.3 Биллинг токенов | ✅ | ledger, резервы, 402, история |
| ФТ-2.4 События | ✅ | Kafka `user.created`, `payment.*` |
| ФТ-3.1 Платежи | ✅ | Stripe Checkout + mock |
| ФТ-3.2 Webhook | ✅ | подпись, идемпотентность, события |
| ФТ-3.3 Публикация событий | ✅ | transactional outbox |
| ФТ-4.1 Каталог моделей | ✅ | seed + sync OpenRouter |
| ФТ-4.2 Проксирование | ✅ | Chat-Service, OpenRouter/OpenAI/Ollama |
| ФТ-4.3 SSE | ✅ | WebFlux `ServerSentEvent` |
| ФТ-4.4 Учёт токенов | ✅ | usage + reserve/settle |
| ФТ-4.5 Лимиты | ✅ | Redis rate limit, 402/429, концурренси |
| ФТ-4.6 История | ✅ | conversations/messages |
| НФТ-1 Производительность | ⚠️ | реактивный Chat, таймауты; нагрузочных тестов нет |
| НФТ-2 Отказоустойчивость | ⚠️ | outbox, идемпотентность, retry; circuit breaker не подключён |
| НФТ-3 Безопасность | ✅ | JWT, API keys, HMAC, internal token, secrets в env |
| НФТ-4 Observability | ✅ | Prometheus/Loki/Tempo/Grafana/Alloy |
| НФТ-5 CI/CD | ⚠️ | GitHub Actions собирает/тестирует; Nexus не поднят |
| НФТ-6 Swagger | ✅ | springdoc + агрегация в Gateway |

## Что добавлено сверх ТЗ

- **OpenAI-совместимый API** для чата, речи, embeddings и изображений.
- **Голосовой sidecar** на faster-whisper/espeak-ng.
- **Ollama-профиль** для локальных LLM.
- **API-ключи** `nx_…` с HMAC и Redis-кэшем.
- **Резервирование токенов** до запроса и финализация после стрима.
- **Веб-консоль** на React: чат, голос, баланс, тарифы, ключи, админка, Swagger.
- **Eureka** как отдельный Discovery Server и опциональный `lb://`-режим; по умолчанию Gateway
  использует Docker DNS, чтобы переживать пересоздание контейнеров.
- **Три Grafana-дашборда** и alert rules.
- **Demo-скрипты** для проверки end-to-end.

## Отклонения

### Kafka вместо RabbitMQ

В исходной инфраструктуре уже был Kafka, а ТЗ допускает брокер сообщений. Kafka используется для
`user.created`, `payment.succeeded`, `payment.failed`. RabbitMQ не добавлялся, чтобы не тащить
второй брокер.

### Только Java

ТЗ разрешает Java и C#. Все сервисы реализованы на Java 21 / Spring Boot 4.1.1, чтобы
использовать общий `Shared`-модуль, единые практики и один Gradle-билд.

### Stripe — subscription mode

Checkout переведён в `SUBSCRIPTION` с месячным recurring price. Billing хранит один активный
тариф, период, providerSubscriptionId и умеет менять план. Mock-подписки продлеваются
планировщиком Billing; `invoice.paid` создаёт renewal payment и продлевает период (проверено
подписанным тестовым событием, с реальным Stripe-ключом — следующий шаг). Одноразовая покупка
того же тарифа запрещена:
Payment возвращает `409`, UI предлагает управление подпиской.

### Nexus Repository

Nexus не поднят в `docker-compose.yml`, потому что он тяжёлый и не нужен для локального demo.
CI собирает JAR и Docker-образы; публикация в Nexus добавляется отдельным job при наличии
инстанса. В ТЗ это требование зафиксировано как «следующий шаг».

### Circuit Breaker

Явного Resilience4j нет. Есть таймауты WebClient, обработка 429/5xx, понятные 502/503 и retry
Kafka. Для продакшена стоит добавить Resilience4j CircuitBreaker на вызовы провайдеров и Billing.

### Покрытие тестами

Добавлены unit-тесты на критические участки: API-ключи, ledger/резервы, token estimation,
mock-провайдер, JWT-роли, mock-платёж. Целевые 70% покрытия не гарантируются; для полноты нужны
интеграционные тесты с Testcontainers (Postgres, Kafka, Redis, Keycloak).

## Следующие шаги

1. Resilience4j + fallback-модели при 429/5xx провайдера.
2. Прогон Stripe recurring subscriptions с реальным тестовым ключом (код `invoice.paid` уже есть).
3. Testcontainers-интеграция: полный payment → billing → chat сценарий.
4. Публикация в Nexus и деплой в Kubernetes (Helm/Argo CD).
5. Более строгий rate limit per API key и per model.
6. Админ-аудит действий и soft-delete пользователей.
7. S3/MinIO для аудио и изображений вместо inline base64.
8. Полноценный E2E на Playwright для консоли.
9. Load test SSE (k6) и настройка HPA.
10. Локализация интерфейса (i18n).
