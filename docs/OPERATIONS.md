# Эксплуатация

## Запуск

```bash
cp .env.example .env
docker compose up --build -d
docker compose ps
```

Первый запуск скачивает образы и собирает Java-сервисы/фронтенд. Проверка:

```bash
curl -fsS http://localhost:8088/actuator/health
curl -fsS http://localhost/actuator/health
```

## Остановка и данные

```bash
docker compose down            # остановить, данные сохранить
docker compose down -v         # остановить и удалить volumes (БД, Kafka, Grafana)
```

## Логи

```bash
docker compose logs -f --tail=200 gateway
docker compose logs -f --tail=200 chat-service
docker compose logs -f --tail=200 nexus-postgres
```

Логи — JSON. В Loki ищите по `service_name`, `traceId`, `correlation_id`.

## Порты

| Порт | Компонент |
|---:|---|
| 80 | web/nginx |
| 3000 | Grafana |
| 5433 | PostgreSQL (host; внутри Docker — 5432) |
| 6379 | Redis |
| 8089 | Keycloak (host; внутри Docker — 8080) |
| 8088 | Gateway (host; внутри Docker — 8081) |
| 8761 | Eureka |
| 9090 | Prometheus |
| 29092 | Kafka (host listener) |
| 11434 | Ollama (профиль local-ai) |
| 8000 | voice-service (профиль voice) |

## Переменные окружения

Основные — в `.env.example`:

- `DB_USER`, `DB_PASSWORD`, `DB_NAME`
- `KC_ADMIN_USER`, `KC_ADMIN_PASSWORD`
- `REDIS_PASSWORD`
- `INTERNAL_API_TOKEN` — общий секрет внутренних вызовов
- `API_KEY_PEPPER` — HMAC-ключ для API-ключей
- `OPENROUTER_ENABLED`, `OPENROUTER_API_KEY`
- `OPENAI_ENABLED`, `OPENAI_API_KEY`
- `STRIPE_ENABLED`, `STRIPE_SECRET_KEY`, `STRIPE_WEBHOOK_SECRET`
- `OLLAMA_ENABLED`, `OLLAMA_MODEL`
- `VOICE_ENABLED`, `WHISPER_MODEL`, `TTS_VOICE`

После изменения `.env`:

```bash
docker compose up -d
```

## Проверка сценария

```powershell
./scripts/demo.ps1
```

```bash
./scripts/demo.sh
```

Сценарий: health → Keycloak token → профиль → биллинг → mock-чат → создание API-ключа →
запрос `/v1/models` с ключом.

## Частые проблемы

### Keycloak: `Realm does not exist`

Проверьте импорт:

```bash
docker compose logs keycloak | Select-String -Pattern "realm|import|ERROR"
```

Realm лежит в `infrastructure/keycloak/realm-config.json`. Если БД Keycloak уже создана с другим
realm, удалите volume `postgres_data` (потеряются все данные) или импортируйте realm вручную.

### Gateway 503 / `Unable to find instance`

Eureka ещё не увидел сервис. Подождите 20–40 секунд, проверьте:

```bash
curl -s http://localhost:8761/eureka/apps | Select-String -Pattern "USER-SERVICE|CHAT-SERVICE"
```

Убедитесь, что сервис healthy и `EUREKA_URL` указывает на `http://discovery-server:8761/eureka/`.

### 401 на `/v1/...`

- JWT истёк — обновите токен в консоли.
- API-ключ отозван — кэш Gateway держит 60 секунд.
- `INTERNAL_API_TOKEN` в Gateway и User-Service должен совпадать.

### 402 `insufficient_quota`

Недостаточно доступных токенов. Пополните тариф (mock-платёж) или проверьте, не зависли ли
резервы:

```sql
SELECT * FROM billing.reservations WHERE status = 'RESERVED' ORDER BY created_at DESC;
```

Просроченные освобождаются автоматически раз в минуту.

### 429 `rate_limit_exceeded`

Gateway ограничивает запросы через Redis. Лимиты — в `Gateway/src/main/resources/application.yml`
(`RequestRateLimiter`). Для локальной нагрузки увеличьте `replenishRate`/`burstCapacity`.

### Chat отвечает 503 `provider_unavailable`

Модель выбрана, но провайдер не настроен:

- `nexus/chat-pro` → `OPENROUTER_ENABLED=true` + ключ;
- `nexus/local` → профиль `local-ai` + `OLLAMA_ENABLED=true`;
- `nexus/whisper-local`/`nexus/tts-local` → профиль `voice` + `VOICE_ENABLED=true`;
- `nexus/*-openai` → `OPENAI_ENABLED=true` + ключ.

Либо выберите mock-модель.

### Stripe disabled / `Stripe is disabled`

- В `.env` должен быть `STRIPE_ENABLED=true` **и** непустой `STRIPE_SECRET_KEY`.
- Без ключей UI блокирует Stripe и оставляет Mock — это ожидаемо.
- Проверка: `GET /api/v1/payments/providers` → `stripeEnabled`.
- Не ставьте `STRIPE_ENABLED=true` с пустым ключом.

### Stripe webhook 400

- Проверьте `STRIPE_WEBHOOK_SECRET`.
- Для локальной разработки используйте `stripe listen --forward-to http://localhost/api/v1/payments/webhook/stripe`.
- Заголовок `Stripe-Signature` должен присутствовать.

### Голосовой сервис долго стартует

Первый STT-запрос скачивает модель Whisper в volume `voice_models`. Проверьте:

```bash
docker compose --profile voice logs -f voice-service
curl http://localhost:8000/health
```

### Grafana пустая

- Проверьте, что `alloy` жив: `http://localhost:9080`.
- Prometheus remote write: `http://localhost:9090/api/v1/write`.
- Метрики появляются после первых запросов.
- Дашборды лежат в `infrastructure/grafana/dashboards`.

## Docker занимает много места

Сначала посмотрите, что именно занимает место:

```bash
docker system df
```

Безопасно удалить кэш сборки и «висячие» образы (образы и контейнеры, которые используются,
останутся):

```bash
docker builder prune -af
docker image prune -f
docker system df
```

Если Docker Desktop на Windows всё равно показывает большой `docker_data.vhdx`, это
виртуальный диск WSL2: после prune он не сжимается автоматически. Варианты:

1. Docker Desktop → **Settings → Resources → Advanced → Disk usage → Clean / Purge data**
   (удаляет образы, контейнеры и volumes — данные БД будут потеряны).
2. Остановить Docker Desktop, выполнить `wsl --shutdown`, затем сжать диск через
   `Optimize-VHD` (Hyper-V) или `diskpart`. Это требует прав администратора.

В этом репозитории источник данных — Flyway-миграции, поэтому после очистки Docker-данных
достаточно снова выполнить `docker compose up --build -d`; БД, Keycloak realm и тарифы
пересоздадутся автоматически.

## Сброс окружения

```bash
docker compose down -v
docker compose up --build -d
```

## Ротация секретов

1. Смените `DB_PASSWORD`, `REDIS_PASSWORD`, `INTERNAL_API_TOKEN`, `API_KEY_PEPPER` в `.env`.
2. Перезапустите стек.
3. Старые API-ключи станут невалидными при смене `API_KEY_PEPPER` — создайте новые.
4. Пароли Keycloak/Grafana меняйте в их админках.

## Бэкапы

- PostgreSQL: `docker compose exec nexus-postgres pg_dump -U nexus nexus > nexus.sql`
- Keycloak: отдельный дамп БД `keycloak`.
- Grafana: volume `grafana_data` или provisioning как код.
- Kafka: для локальной разработки не критично; события можно переиграть.

## Production-заметки

- Уберите `start-dev` у Keycloak, настройте TLS и `KC_HOSTNAME`.
- Отключите анонимный доступ Grafana.
- Увеличьте replication factor Kafka и партиции.
- Добавьте Alertmanager и внешний SMTP/Telegram для алертов.
- Ограничьте CORS конкретным доменом.
- Вынесите секреты в Vault/Secrets Manager.
- Включите HTTPS в Nginx и HSTS.
