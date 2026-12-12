SHELL := /bin/sh
COMPOSE := docker compose
GRADLE_IMAGE := gradle:9.7.1-jdk21-alpine
GRADLE_CACHE := nexus-gradle-cache

.PHONY: help up down build logs ps test backend-test frontend-build smoke demo reset voice local-ai

help:
	@echo "NexusAI commands:"
	@echo "  make up             build and start the whole stack"
	@echo "  make down           stop containers"
	@echo "  make build          build all images"
	@echo "  make logs           follow logs"
	@echo "  make ps             show container status"
	@echo "  make test           run backend tests"
	@echo "  make frontend-build build the web console"
	@echo "  make smoke          run the end-to-end demo"
	@echo "  make voice          start local faster-whisper/espeak voice profile"
	@echo "  make local-ai       start Ollama and pull the local model"
	@echo "  make reset          stop and remove volumes (DESTROYS DATA)"

up:
	$(COMPOSE) up --build -d

down:
	$(COMPOSE) down

build:
	$(COMPOSE) build

logs:
	$(COMPOSE) logs -f --tail=200

ps:
	$(COMPOSE) ps

backend-test:
	docker run --rm -v "$(CURDIR):/workspace" -v $(GRADLE_CACHE):/home/gradle/.gradle \
		-w /workspace $(GRADLE_IMAGE) gradle test --no-daemon --console=plain

test: backend-test

frontend-build:
	docker run --rm -v "$(CURDIR)/web:/app" -w /app node:22-alpine sh -c "npm install && npm run build"

smoke:
	./scripts/demo.sh

demo: smoke

voice:
	$(COMPOSE) --profile voice up -d voice-service

local-ai:
	$(COMPOSE) --profile local-ai up -d ollama ollama-pull

reset:
	$(COMPOSE) down -v
