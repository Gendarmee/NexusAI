# NexusAI

**OpenAI-совместимый AI-провайдер с биллингом токенов, голосом и полным observability-стеком.**

NexusAI — учебный, но приближенный к продакшену монорепозиторий: единый API для чата, речи,
embeddings и изображений, собственные API-ключи, тарифы, подписки, платежи и консоль управления.
Из коробки работает **без внешних ключей** на mock-провайдере, а затем переключается на OpenRouter,
OpenAI или локальные модели.

![NexusAI landing](docs/screenshots/landing-minimal.png)

---

## Что уже есть

| Блок | Возможности |
|---|---|
| **AI API** | `POST /v1/chat/completions` (SSE и JSON), `POST /v1/audio/transcriptions`, `POST /v1/audio/speech`, `POST /v1/embeddings`, `POST /v1/images/generations`, `GET /v1/models` |
| **Провайдеры** | OpenRouter, OpenAI, Ollama (локально), локальный faster-whisper/espeak, mock |
| **Биллинг** | тарифы, подписки, баланс, резервирование токенов до запроса, фактическое списание после, история транзакций и usage |
| **Платежи** | Stripe Checkout (test mode) и mock-платежи, webhook с проверкой подписи, идемпотентность, outbox-публикация событий |
| **Доступ** | Keycloak (OIDC, вход без редиректа), JWT, API-ключи `nx_…` с HMAC-хешированием, роли `USER`/`ADMIN`, rate limiting в Redis |
| **Консоль** | чат со стримингом, запись голоса, озвучка ответов, баланс, тарифы, платежи, API-ключи, админка, Swagger |
| **Инфраструктура** | PostgreSQL, Kafka (KRaft), Redis, Keycloak, Eureka, Prometheus, Loki, Tempo, Grafana, Alloy, Nginx |
| **Качество** | unit-тесты, Flyway-миграции, healthchecks, structured JSON logs, OpenAPI, CI |

---

## Архитектура

```mermaid
flowchart LR
    Browser[React console] -->|JWT / API key| Nginx
    SDK[OpenAI SDK / curl] -->|Bearer nx_...| Nginx
    Nginx --> Gateway[Gateway :8081]
    Gateway -->|JWT / API key / rate limit| User[User-Service :8082]
    Gateway --> Billing[Billing-Service :8083]
    Gateway --> Payment[Payment-Service :8084]
    Gateway --> Chat[Chat-Service :8086]

    User --> PG[(PostgreSQL)]
    Billing --> PG
    Payment --> PG
    Chat --> PG

    User --> Kafka[(Kafka)]
    Payment --> Kafka
    Kafka --> Billing

    Gateway --> Redis[(Redis)]
    Gateway --> Keycloak[Keycloak]
    Chat -->|OpenRouter / OpenAI| External[External AI APIs]
    Chat -->|local profile| Ollama[Ollama]
    Chat -->|voice profile| Voice[Voice service]

    Services[All services] -->|OTLP traces| Alloy[Grafana Alloy]
    Prometheus -->|scrape /actuator/prometheus| Services
    Alloy --> Tempo
    Docker[Docker logs] --> Alloy
    Alloy --> Loki
    Grafana --> Prometheus
    Grafana --> Loki
    Grafana --> Tempo
```

### Сервисы

- **Gateway** — единственная точка входа. Проверяет JWT Keycloak и API-ключи, кэширует проверку
  ключей в Redis, прокидывает `X-User-*`, ограничивает rate limit, агрегирует Swagger.
- **User-Service** — профиль, API-ключи, первичная провизия пользователя через Kafka.
- **Billing-Service** — каталог тарифов, подписки, ledger токенов, резервы, usage, ежедневное
  продление бесплатных планов.
- **Payment-Service** — Stripe Checkout, mock-платежи, webhook, outbox и события
  `payment.succeeded` / `payment.failed`.
- **Chat-Service** — OpenAI-совместимый API, маршрутизация по моделям, SSE-стриминг, STT/TTS,
  embeddings, изображения, история диалогов.
- **Discovery-Server** — Eureka; маршруты Gateway по умолчанию используют Docker DNS, а Eureka можно включить через `EUREKA_ENABLED=true`.
- **Voice-Service** (профиль `voice`) — faster-whisper STT и espeak-ng TTS.

---

## Быстрый старт

Требования: Docker Desktop (Compose v2), свободные порты `80`, `3000`, `5433`, `6379`, `8089`,
`8088`, `8761`, `9090`, `29092`.

```bash
cp .env.example .env
# для локального запуска можно оставить значения по умолчанию

docker compose up --build -d
docker compose ps
```

Первый запуск собирает Java-сервисы и фронтенд, поэтому занимает несколько минут.

### Скриншоты

| Лендинг | Чат |
|---|---|
| ![Лендинг](docs/screenshots/landing-minimal.png) | ![Чат](docs/screenshots/chat-minimal.png) |

| Обзор | Биллинг |
|---|---|
| ![Обзор](docs/screenshots/dashboard.png) | ![Биллинг](docs/screenshots/billing-minimal.png) |

| Админка | Swagger |
|---|---|
| ![Админка](docs/screenshots/admin.png) | ![Swagger](docs/screenshots/swagger.png) |

| Мобильный чат | Мобильное меню |
|---|---|
| ![Мобильный чат](docs/screenshots/chat-mobile-minimal.png) | ![Мобильное меню](docs/screenshots/mobile-menu.png) |

## Куда открывать

| Что | URL |
|---|---|
| Веб-консоль | http://localhost |
| Swagger (все сервисы) | http://localhost/swagger-ui.html |
| Keycloak | http://localhost/keycloak |
| Grafana | http://localhost:3000 (`admin` / `admin`) |
| Prometheus | http://localhost:9090 |
| Gateway health | http://localhost:8088/actuator/health |

Вход выполняется в самой консоли — без перехода на hosted-страницу Keycloak.

Демо-пользователи:

- `demo` / `demo` — роль `user`
- `admin` / `admin` — роли `admin`, `user`

> Смените пароли и `INTERNAL_API_TOKEN` / `API_KEY_PEPPER` перед любым публичным запуском.

### Первый запрос

```bash
curl http://localhost/v1/chat/completions \
  -H "Authorization: Bearer <JWT или nx_...>" \
  -H "Content-Type: application/json" \
  -d '{
    "model": "nexus/chat",
    "messages": [{"role": "user", "content": "Привет!"}],
    "stream": true
  }'
```

JWT для `curl` можно получить из Keycloak:

```bash
curl -s http://localhost/keycloak/realms/nexus/protocol/openid-connect/token \
  -d grant_type=password \
  -d client_id=nexus-web \
  -d username=demo \
  -d password=demo
```

Или создайте постоянный API-ключ в консоли: **API-ключи → Создать ключ**.

Готовый smoke-сценарий:

```powershell
./scripts/demo.ps1
```

```bash
./scripts/demo.sh
```

---

## Подключение моделей

### Mock (по умолчанию)

`nexus/chat` работает всегда и не требует ключей. Это удобно для демо, тестов и разработки
фронтенда.

### OpenRouter

```env
OPENROUTER_ENABLED=true
OPENROUTER_API_KEY=sk-or-v1-...
```

После перезапуска Chat-Service доступны `nexus/chat-pro` и `nexus/chat-max`. В админке можно
нажать **Sync OpenRouter**, чтобы импортировать каталог моделей.

### OpenAI

```env
OPENAI_ENABLED=true
OPENAI_API_KEY=sk-...
```

Даёт `nexus/chat-openai`, `nexus/whisper-openai`, `nexus/tts-openai`, `nexus/embed-openai`,
`nexus/image-openai`.

### Локальные модели (Ollama)

```bash
docker compose --profile local-ai up -d ollama ollama-pull
```

В `.env`:

```env
OLLAMA_ENABLED=true
OLLAMA_MODEL=llama3.2:1b
```

Модель `nexus/local` начнёт отвечать через Ollama.

### Локальный голос

```bash
docker compose --profile voice up -d voice-service
```

В `.env`:

```env
VOICE_ENABLED=true
WHISPER_MODEL=tiny
```

Модели `nexus/whisper-local` и `nexus/tts-local` станут доступны. Первый запрос STT скачает
модель Whisper в volume `voice_models`.

### Stripe

```env
STRIPE_ENABLED=true
STRIPE_SECRET_KEY=sk_test_...
STRIPE_WEBHOOK_SECRET=whsec_...
```

Без этих ключей Stripe-кнопка в биллинге disabled и помечена «не настроен»; Mock остаётся
активным по умолчанию. Не включай `STRIPE_ENABLED=true` с пустым `STRIPE_SECRET_KEY`.

Checkout создаётся в режиме `SUBSCRIPTION` с месячным recurring price. Webhook:
`POST /api/v1/payments/webhook/stripe`. Для локальной проверки используйте Stripe CLI:

```bash
stripe listen --forward-to http://localhost/api/v1/payments/webhook/stripe
```

Webhook обрабатывает `checkout.session.completed` и `invoice.paid`: второе создаёт renewal
payment, продлевает подписку и идемпотентно по invoice id. Для локальной проверки без Stripe
используется mock-подписка.

Без Stripe работает mock-платёж: выберите тариф в консоли и подтвердите его на странице
`/checkout/mock/:id`.

---

## Биллинг: как это устроено

### Подписки

- У пользователя один активный тариф. Повторная покупка того же тарифа возвращает `409` — вместо
  этого в консоли показывается «Активен» и управление автопродлением.
- Выбор другого тарифа — это **смена плана**: новый период начинается сразу, остаток старого
  периода не переносится. Квота токенов пополняется до лимита нового тарифа.
- Mock-подписки продлеваются автоматически планировщиком Billing. Stripe Checkout работает в
  режиме `SUBSCRIPTION`; для реального Stripe recurring invoices нужен `invoice.paid` webhook.
- `Отключить автопродление` оставляет доступ до конца периода, `Возобновить` включает его обратно.
- Квота не копится бесконечно: при старте периода баланс пополняется **до** лимита тарифа, а не
  суммируется с остатком.
- Если токены закончились, запросы возвращают `402 insufficient_quota`, в чате появляется баннер
  с переходом в тарифы. Там можно сменить тариф или нажать «Продлить сейчас» — это оплата
  следующего периода с немедленным пополнением квоты.

1. Chat-Service оценивает prompt и `max_tokens`, умножает на множитель модели.
2. Billing-Service создаёт **резерв** и проверяет доступный баланс (атомарно, под pessimistic lock).
3. Провайдер отвечает; Chat-Service считает фактический usage.
4. Billing-Service освобождает резерв и списывает фактическое количество токенов.
5. Если клиент оборвал SSE, резерв освобождается, а частичный ответ сохраняется со статусом
   `CANCELED`.
6. Просроченные резервы автоматически освобождаются планировщиком.

Все списания идемпотентны по `requestId`; начисления — по `referenceId` (payment id, free grant,
renewal marker). Платежи публикуются через transactional outbox, поэтому падение Kafka не теряет
событие.

---

## Наблюдаемость

- **Prometheus** — HTTP-метрики, `nexus_ai_requests_total`, `nexus_ai_tokens_total`,
  `nexus_billing_*`, `nexus_payments_total`.
- **Loki** — JSON-логи из Docker через Alloy; поля `service_name`, `traceId`, `spanId`,
  `correlation_id`. Тексты промптов не логируются.
- **Tempo** — OTLP-трейсы; W3C `traceparent` пробрасывается между сервисами.
- **Grafana** — три дашборда: System Overview, LLM Gateway, Billing; datasource PostgreSQL для
  таблиц тарифов и платежей.
- **Alert rules** — error rate > 5%, p95 > 2s, низкий глобальный баланс, ошибки провайдеров.

Grafana: http://localhost:3000. Анонимный просмотр включён, редактирование — под `admin`.

---

## Разработка

### Backend

```bash
./gradlew :User-Service:test
./gradlew :Billing-Service:test
./gradlew test
```

Сборка одного образа:

```bash
docker build -f docker/Dockerfile.service --build-arg SERVICE=Chat-Service -t nexus-chat .
```

### IntelliJ IDEA

Открывай **корень репозитория**, а не `Gateway/` или `Payment-Service/`:

1. `File → Open` → `D:\dev\projects\java\NexusAI`.
2. `File → Invalidate Caches / Restart` — если проект уже был открыт.
3. `Settings → Build, Execution, Deployment → Build Tools → Gradle`:
   - **Gradle JVM: 21** (в проекте используется `ms-21`);
   - **Use Gradle from: gradle-wrapper.properties**;
   - нажми **Reload All Gradle Projects**.
4. Если Lombok-геттеры красные: `Settings → Build, Execution, Deployment → Compiler →
   Annotation Processors` → включи **Enable annotation processing**.
5. В Gradle-панели должен быть один корень `NexusAI` и 8 модулей:
   `Shared`, `Gateway`, `User-Service`, `Billing-Service`, `Payment-Service`, `Chat-Service`,
   `Discovery-Server` и root.
6. Если видишь отдельные linked-проекты `Gateway`/`Payment-Service` — удали их:
   Gradle tool window → правый клик → **Detach**.

Проверка из терминала:

```bash
./gradlew projects
./gradlew compileJava

# Windows PowerShell
.\gradlew.bat projects
.\gradlew.bat compileJava
```

Вложенные `settings.gradle`/`gradlew` в сервисах удалены специально: они заставляли IDEA
импортировать сервисы как отдельные Gradle-проекты и ломали sync/подсветку.

### Frontend

```bash
cd web
npm install
npm run dev
```

Vite proxy отправляет `/api`, `/v1` и `/keycloak` на локальные сервисы. Для dev-режима Keycloak
должен быть запущен (`docker compose up -d keycloak nexus-postgres`), а в realm уже есть
`http://localhost:3000/*`.

### Полезные команды

```bash
make up          # docker compose up --build -d
make down        # остановить
make logs        # логи всех сервисов
make test        # backend unit-тесты
make smoke       # demo-сценарий
make reset       # удалить volumes (осторожно: данные!)
```

---

## Структура репозитория

```text
.
├── Gateway/                 # Spring Cloud Gateway, Keycloak JWT, API keys, rate limit
├── User-Service/            # профили и API-ключи
├── Billing-Service/         # тарифы, подписки, ledger, usage
├── Payment-Service/         # Stripe + mock, webhook, outbox
├── Chat-Service/            # OpenAI-compatible API, провайдеры, голос
├── Discovery-Server/        # Eureka
├── Shared/                  # общие события, заголовки, ApiError
├── web/                     # React + Vite консоль
├── voice-service/           # FastAPI + faster-whisper + espeak-ng
├── infrastructure/          # Keycloak, Prometheus, Loki, Tempo, Alloy, Grafana
├── docker/                  # общий Dockerfile сервисов
├── docs/                    # ТЗ, архитектура, API, эксплуатация
└── scripts/                 # demo/smoke
```

---

## Безопасность

- Секреты не хранятся в коде: `.env` в `.gitignore`, в репозитории только `.env.example`.
- API-ключи хранятся как HMAC-SHA256, полный ключ показывается один раз.
- Gateway — единственная публичная точка; внутренние сервисы требуют `X-Internal-Token`.
- Пароли пользователей живут только в Keycloak.
- Вебхуки Stripe проверяются по подписи.
- Логи содержат идентификаторы, модель, токены и статус, но не тексты промптов.
- Для публичного деплоя обязательно смените `DB_PASSWORD`, `REDIS_PASSWORD`,
  `INTERNAL_API_TOKEN`, `API_KEY_PEPPER`, пароли Keycloak/Grafana и отключите анонимный доступ
  Grafana.

---

## Отличия от исходного ТЗ

Подробно — в [docs/IMPLEMENTATION.md](docs/IMPLEMENTATION.md). Кратко:

- Kafka вместо RabbitMQ (уже был в инфраструктуре проекта).
- Java/Spring для всех сервисов; C# не добавлялся.
- Stripe Checkout переведён в subscription mode, `invoice.paid` создаёт renewal payment;
  mock-подписки продлеваются автоматически. Реальный Stripe-ключ ещё не использовался.
- Добавлены Discovery-Server, voice-service и веб-консоль, которых в ТЗ не было.
- Nexus Repository не поднят в compose; артефакты собираются в CI и могут публиковаться в Nexus
  отдельным job.

---

## Разработчику

Архитектура, потоки, структура кода, локальная разработка, расширение провайдеров/моделей,
подводные камни и production-заметки — в [docs/DEVELOPER_GUIDE.md](docs/DEVELOPER_GUIDE.md).

## Статус проверки

Что уже проверено вживую, какие сценарии требуют внешних ключей и какие ограничения остались —
в [docs/STATUS.md](docs/STATUS.md).

## Лицензия

Учебный проект. Добавьте выбранную лицензию перед публикацией.
