# API

## База

- Через Nginx: `http://localhost`
- OpenAI-совместимые endpoints: `http://localhost/v1`
- Swagger UI: `http://localhost/swagger-ui.html`
- OpenAPI JSON: `http://localhost/v3/api-docs` и `/openapi/{user|billing|payment|chat}/v3/api-docs`

## Аутентификация

```http
Authorization: Bearer <Keycloak JWT>
```

или

```http
Authorization: Bearer nx_...
```

JWT получается из Keycloak (realm `nexus`, client `nexus-web`). API-ключ создаётся в консоли
или через `POST /api/v1/users/me/api-keys`.

## Ошибки

Все сервисы возвращают единый `ApiError`:

```json
{
  "code": "validation_error",
  "message": "Request validation failed",
  "requestId": "…",
  "timestamp": "2026-01-01T00:00:00Z",
  "details": { "model": "model is required" }
}
```

AI-endpoints (`/v1/...`) возвращают OpenAI-совместимую ошибку:

```json
{
  "error": {
    "message": "Model not found or disabled: nexus/unknown",
    "type": "invalid_request_error",
    "param": null,
    "code": "model_not_found"
  }
}
```

Коды: `invalid_request_error`, `model_not_found`, `capability_mismatch`, `insufficient_quota`,
`rate_limit_exceeded`, `provider_unavailable`, `provider_error`, `forbidden`, `not_found`.

---

## Chat

### `POST /v1/chat/completions`

Тело — стандартный OpenAI Chat Completions. Дополнительно поддерживается `conversation_id`.

```json
{
  "model": "nexus/chat",
  "messages": [
    { "role": "system", "content": "Ты полезный ассистент" },
    { "role": "user", "content": "Привет!" }
  ],
  "temperature": 0.7,
  "max_tokens": 1024,
  "stream": false,
  "conversation_id": "optional-uuid"
}
```

Ответ без стрима:

```json
{
  "id": "chatcmpl-…",
  "object": "chat.completion",
  "created": 1760000000,
  "model": "nexus/chat",
  "choices": [
    {
      "index": 0,
      "message": { "role": "assistant", "content": "…" },
      "finish_reason": "stop"
    }
  ],
  "usage": { "prompt_tokens": 12, "completion_tokens": 80, "total_tokens": 92 }
}
```

Стрим (`stream: true`) отдаёт `text/event-stream`:

```text
data: {"id":"chatcmpl-…","object":"chat.completion.chunk","choices":[{"index":0,"delta":{"role":"assistant"},"finish_reason":null}]}

data: {"id":"chatcmpl-…","object":"chat.completion.chunk","choices":[{"index":0,"delta":{"content":"Привет"},"finish_reason":null}]}

data: {"id":"chatcmpl-…","object":"chat.completion.chunk","choices":[],"usage":{"prompt_tokens":12,"completion_tokens":80,"total_tokens":92,"charged_tokens":92}}

data: [DONE]
```

Особенности:

- `conversation_id` — история хранится на сервере; отправляйте только новое сообщение.
- При обрыве соединения частичный ответ сохраняется со статусом `CANCELED`.
- `max_tokens` ограничивается контекстом модели.
- Для бесплатных моделей `charged_tokens = 0`, но usage всё равно пишется.

### `GET /v1/models`

OpenAI-формат:

```json
{
  "object": "list",
  "data": [
    {
      "id": "nexus/chat",
      "object": "model",
      "created": 0,
      "owned_by": "mock",
      "capabilities": ["CHAT"],
      "context_length": 8192,
      "free": true
    }
  ]
}
```

### `GET /api/v1/models`

Расширенный каталог для консоли: провайдер, множитель токенов, цены, `enabled`.

---

## Conversations

| Метод | Путь | Описание |
|---|---|---|
| `GET` | `/api/v1/conversations` | список диалогов |
| `POST` | `/api/v1/conversations` | создать `{title, model}` |
| `GET` | `/api/v1/conversations/{id}` | диалог + сообщения |
| `DELETE` | `/api/v1/conversations/{id}` | удалить |

---

## Voice

### `POST /v1/audio/transcriptions`

`multipart/form-data`:

| Поле | Обязательно | Описание |
|---|---|---|
| `file` | да | webm/wav/mp3/ogg |
| `model` | нет | по умолчанию `nexus/whisper` |
| `language` | нет | `ru`, `en`, … |
| `prompt` | нет | подсказка распознавания |

```bash
curl http://localhost/v1/audio/transcriptions \
  -H "Authorization: Bearer nx_..." \
  -F "file=@recording.webm" \
  -F "model=nexus/whisper" \
  -F "language=ru"
```

Ответ:

```json
{ "text": "…", "language": "ru", "duration": 3.2, "model": "nexus/whisper" }
```

### `POST /v1/audio/speech`

```json
{
  "model": "nexus/tts",
  "input": "Привет!",
  "voice": "default",
  "response_format": "wav"
}
```

Ответ — аудио (`audio/wav`, `audio/mpeg`, …).

### `GET /v1/audio/voices`

Список имён голосов.

---

## Embeddings

### `POST /v1/embeddings`

```json
{
  "model": "nexus/embed",
  "input": ["первый текст", "второй текст"]
}
```

Ответ:

```json
{
  "object": "list",
  "data": [
    { "object": "embedding", "index": 0, "embedding": [0.1, 0.2, …] }
  ],
  "model": "nexus/embed",
  "usage": { "prompt_tokens": 12, "total_tokens": 12 }
}
```

Mock-модель возвращает детерминированный вектор размерности 384.

---

## Images

### `POST /v1/images/generations`

```json
{
  "model": "nexus/image",
  "prompt": "neon city at night",
  "n": 1,
  "size": "512x512",
  "response_format": "b64_json"
}
```

Ответ:

```json
{
  "created": 1760000000,
  "data": [{ "b64_json": "iVBORw0KGgo…" }]
}
```

---

## Billing

| Метод | Путь | Описание |
|---|---|---|
| `GET` | `/api/v1/plans` | публичный каталог тарифов |
| `GET` | `/api/v1/plans/{code}` | тариф |
| `GET` | `/api/v1/billing/me` | баланс, подписка, план, usage за 30 дней |
| `GET` | `/api/v1/billing/transactions?page=&size=` | ledger |
| `GET` | `/api/v1/billing/usage?page=&size=` | история запросов |
| `GET` | `/api/v1/billing/usage/daily?from=&to=` | агрегаты по дням |
| `POST` | `/api/v1/billing/subscription/cancel` | отключить автопродление в конце периода |
| `POST` | `/api/v1/billing/subscription/resume` | включить автопродление обратно |

`GET /api/v1/billing/me`:

```json
{
  "balance": {
    "userId": "…",
    "balance": 100000,
    "reserved": 0,
    "available": 100000,
    "lifetimeGranted": 100000,
    "lifetimeSpent": 0
  },
  "subscription": {
    "planCode": "FREE",
    "status": "ACTIVE",
    "currentPeriodStart": "…",
    "currentPeriodEnd": "…",
    "cancelAtPeriodEnd": false,
    "provider": "MOCK",
    "autoRenew": true
  },
  "plan": { "code": "FREE", "name": "Free", "priceCents": 0, "tokens": 100000, … },
  "usage": { "requests": 0, "promptTokens": 0, "completionTokens": 0, "chargedTokens": 0, … }
}
```

Если квота исчерпана, Chat возвращает `402` с кодом `insufficient_quota` и `details.required` /
`details.available`. Это не ошибка провайдера: запрос не уходит в модель, пока тариф не будет
продлён или изменён.

Админ:

| Метод | Путь |
|---|---|
| `GET` | `/api/v1/admin/plans` |
| `POST` | `/api/v1/admin/plans` |
| `PUT` | `/api/v1/admin/plans/{code}` |
| `DELETE` | `/api/v1/admin/plans/{code}` |

---

## Payments

| Метод | Путь | Описание |
|---|---|---|
| `GET` | `/api/v1/payments/providers` | `{stripeEnabled, mockEnabled}` |
| `POST` | `/api/v1/payments/checkout` | `{planCode, provider: "MOCK"|"STRIPE", renewal?: boolean}` |
| `GET` | `/api/v1/payments/me` | история пользователя |
| `GET` | `/api/v1/payments/{id}` | платёж |
| `POST` | `/api/v1/payments/mock/{id}/complete` | подтвердить mock-платёж |
| `POST` | `/api/v1/payments/{id}/cancel` | отменить неоплаченный |
| `POST` | `/api/v1/payments/webhook/stripe` | Stripe webhook (публичный) |

`POST /api/v1/payments/checkout`:

```json
{ "planCode": "PRO", "provider": "MOCK", "renewal": false }
```

Если этот тариф уже активен и `renewal=false`, возвращается `409 subscription_conflict`.
`renewal=true` — явное досрочное продление текущего периода. Если выбран другой тариф,
Billing меняет план и начинает новый период.

Ответ:

```json
{
  "paymentId": "…",
  "provider": "MOCK",
  "status": "PENDING",
  "checkoutUrl": "http://localhost/checkout/mock/…",
  "amountCents": 1900,
  "currency": "USD",
  "planCode": "PRO",
  "planName": "Pro"
}
```

Админ: `GET /api/v1/admin/payments`.

---

## Users

| Метод | Путь | Описание |
|---|---|---|
| `GET` | `/api/v1/users/me` | текущий профиль (создаётся при первом вызове) |
| `PUT` | `/api/v1/users/me` | `{displayName, avatarUrl, locale, timezone}` |
| `GET` | `/api/v1/users/me/api-keys` | список ключей |
| `POST` | `/api/v1/users/me/api-keys` | `{name}` → полный ключ один раз |
| `DELETE` | `/api/v1/users/me/api-keys/{id}` | отозвать |

Админ:

| Метод | Путь |
|---|---|
| `GET` | `/api/v1/admin/users?query=&page=&size=` |
| `PATCH` | `/api/v1/admin/users/{id}/roles` `{roles:["USER","ADMIN"]}` |

---

## Модели и маршрутизация

| ID | Провайдер | Возможности | Условие |
|---|---|---|---|
| `nexus/chat` | MOCK | CHAT | всегда |
| `nexus/chat-pro` | OPENROUTER | CHAT,VISION | `OPENROUTER_ENABLED=true` |
| `nexus/chat-max` | OPENROUTER | CHAT,VISION | `OPENROUTER_ENABLED=true` |
| `nexus/chat-openai` | OPENAI | CHAT,VISION | `OPENAI_ENABLED=true` |
| `nexus/local` | OLLAMA | CHAT | `OLLAMA_ENABLED=true` + профиль `local-ai` |
| `nexus/whisper` | MOCK | STT | всегда |
| `nexus/whisper-local` | LOCAL_WHISPER | STT | `VOICE_ENABLED=true` + профиль `voice` |
| `nexus/whisper-openai` | OPENAI | STT | `OPENAI_ENABLED=true` |
| `nexus/tts` | MOCK | TTS | всегда |
| `nexus/tts-local` | LOCAL_TTS | TTS | `VOICE_ENABLED=true` + профиль `voice` |
| `nexus/tts-openai` | OPENAI | TTS | `OPENAI_ENABLED=true` |
| `nexus/embed` | MOCK | EMBEDDINGS | всегда |
| `nexus/embed-openai` | OPENAI | EMBEDDINGS | `OPENAI_ENABLED=true` |
| `nexus/image` | MOCK | IMAGE | всегда |
| `nexus/image-openai` | OPENAI | IMAGE | `OPENAI_ENABLED=true` |

Админ: `GET/POST/PUT/DELETE /api/v1/admin/models`, `POST /api/v1/admin/models/sync` (OpenRouter).
