# Статус реализации и проверки

Дата проверки: 2026-12-04.

## Что проверено вживую

| Сценарий | Результат |
|---|---|
| `docker compose up -d` | все контейнеры поднялись (ядро + observability; voice/Ollama — профилями) |
| Keycloak realm `nexus` | импортирован, `demo/demo` и `admin/admin` работают |
| `GET /api/v1/users/me` | профиль создаётся, роли приходят из JWT |
| `GET /api/v1/billing/me` | Free-план, 100 000 токенов, usage |
| `POST /v1/chat/completions` (JSON) | mock-ответ, usage, UTF-8 |
| `POST /v1/chat/completions` (SSE) | чанки, финальный usage, `[DONE]` |
| API-ключ `nx_...` | создание, `/v1/models`, `/v1/chat/completions` |
| `POST /v1/embeddings` | 384-мерный mock-вектор |
| `POST /v1/images/generations` | валидный PNG в base64 |
| `POST /v1/audio/speech` | mock WAV (`RIFF`), 28 КБ |
| `POST /v1/audio/transcriptions` | mock-расшифровка |
| Профиль `voice` | espeak-ng TTS + faster-whisper STT |
| `nexus/tts-local` через Chat API | WAV (`RIFF`), 124 КБ |
| `nexus/whisper-local` через Chat API | «Hello, this is Nexus AI local speech.» |
| Профиль `local-ai` (Ollama) | `llama3.2:1b` скачана, `nexus/local` ответил «Hello.» (36 токенов) |
| Реальный OpenRouter | `nexus/chat-pro` → «OpenRouter works», usage 18 |
| OpenRouter SSE | стриминг чанков и `[DONE]` |
| OpenRouter billing | списано 54 + 69 токенов, баланс уменьшился |
| Sync OpenRouter | импортировано 100 моделей, всего 115 |
| Импортированная free-модель | `openrouter/baidu/ernie-5.5-flash-preview:free` → «OK» |
| OpenRouter из UI | выбор `nexus/chat-pro`, ответ «UI OpenRouter works» |
| Один активный тариф | повторный checkout того же плана → `409 subscription_conflict` |
| Смена тарифа | PRO → ULTRA: новый период, квота 25 000 000 |
| Автопродление mock | период продлён, квота пополнена до лимита |
| Досрочное продление | `renewal=true`: период сдвинут, квота восстановлена |
| Исчерпание токенов | `402 insufficient_quota`, баннер в чате со ссылкой на тарифы |
| Мобильное меню | скрыто на desktop, открывает sidebar на mobile |
| Cancel/resume | автопродление отключается и включается обратно |
| Stripe invoice.paid | подписанный тестовый webhook создал renewal payment, период продлён |
| Stripe invoice idempotency | повторный webhook с тем же invoice id не создал второй платёж |
| Stripe без ключей | `/payments/providers` → stripe=false, mock=true; UI блокирует Stripe |
| mock-платёж PRO | `SUCCEEDED`, Kafka → Billing, +5 000 000 токенов |
| История платежей/транзакций | отображается, ledger корректен |
| Swagger UI | `http://localhost/swagger-ui/index.html` |
| Grafana | datasources + 3 дашборда провижинятся |
| Prometheus | все scrape-targets `up`, `nexus_ai_requests_total` есть |
| Loki | логи 7 сервисов по `service_name` |
| Tempo | трейсы принимаются (`tempo_distributor_spans_received_total > 0`) |
| Backend tests | `gradle test` — BUILD SUCCESSFUL |
| Frontend build | `tsc --noEmit && vite build` — успешно |
| Landing | рендерится без авторизации (headless Edge DOM) |
| UI-вход через Keycloak | своя форма, direct grant, без редиректа → `/chat` |
| Сессия после reload | access/refresh token восстанавливаются |
| Выход | localStorage очищается, форма входа возвращается |
| Чат в браузере | сообщение отправлено, ответ отрисован |
| Dashboard / Billing / API Keys | заголовки и данные отрисованы, скриншоты сохранены |
| Админка | Playwright: `admin/admin`, таблица моделей (15 строк) |

## Что не проверено из-за отсутствия внешних ключей

- OpenAI (`OPENAI_API_KEY`) — ключа нет; OpenRouter проверен реальным ключом.
- Stripe Checkout с реальным тестовым ключом. `invoice.paid` проверен подписанным тестовым
  webhook-событием (без реального Stripe API); mock-подписки и автопродление проверены.
- Ключ OpenRouter был передан в чате: после проверки его стоит перевыпустить. В репозиторий он
  не попал — лежит только в gitignored `.env`.
- Для стабильности voice-service зафиксированы `av==13.1.0`, `huggingface-hub==0.30.2`,
  `requests==2.32.3`.
- Нагрузочное тестирование SSE и p95 под нагрузкой.

## Известные ограничения

- Gateway использует Docker DNS, а не Eureka `lb://` по умолчанию. После пересоздания
  downstream-контейнера JVM переспрашивает DNS (TTL 0), но при нестандартных сценариях может
  потребоваться `docker compose restart gateway`.
- OTLP-метрики в Alloy отключены, чтобы не дублировать прямой scrape Prometheus. Трейсы идут
  через Alloy в Tempo.
- Stripe Checkout работает в `SUBSCRIPTION` mode, `invoice.paid` обрабатывается и проверен
  подписанным тестовым событием; с реальным Stripe-ключом ещё не прогонялся.
- Покрытие тестами ниже 70%; есть unit-тесты на ключевые участки, интеграционные
  Testcontainers-тесты — следующий шаг.
- Nexus Repository не поднят; CI собирает образы, публикация в Nexus — отдельный job.

## Как проверить самому

```bash
docker compose up --build -d
./scripts/demo.sh        # Linux/macOS
./scripts/demo.ps1       # Windows PowerShell
```

Откройте:

- http://localhost — консоль (demo/demo или admin/admin)
- http://localhost/swagger-ui/index.html
- http://localhost:3000 — Grafana
- http://localhost:9090 — Prometheus
