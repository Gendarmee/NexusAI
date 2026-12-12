# Contributing

## Ветки и коммиты

- `main` — стабильная ветка.
- `feature/<short-name>` — новая функциональность.
- `fix/<short-name>` — исправления.
- Коммиты — [Conventional Commits](https://www.conventionalcommits.org/):
  `feat(chat): add streaming usage chunk`, `fix(billing): lock reservation on settle`.

## Локальная разработка

```bash
cp .env.example .env
docker compose up -d nexus-postgres redis kafka keycloak discovery-server
```

Затем можно запускать сервисы из IDE или через Gradle:

```bash
./gradlew :Chat-Service:bootRun
```

Для фронтенда:

```bash
cd web
npm install
npm run dev
```

## Перед PR

```bash
./gradlew test
cd web && npm run build
docker compose config --quiet
```

## Стиль

- Java 21, Spring Boot 4, constructor injection, records для DTO.
- Не логировать тексты промптов и секреты.
- Новые таблицы — только через Flyway-миграции.
- Новые внешние вызовы — с таймаутом и понятной ошибкой.
- Для денег/токенов — идемпотентность по бизнес-ключу.
- UI-тексты — на русском, код и идентификаторы — на английском.

## Секреты

Не коммитьте `.env`, ключи Stripe/OpenRouter/OpenAI, пароли. В репозитории допустимы только
placeholders в `.env.example`.
