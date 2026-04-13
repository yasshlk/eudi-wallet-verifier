SHELL := /bin/bash
COMPOSE := docker compose -f docker-compose.dev.yml
MVN     := ./mvnw
FRONTEND_DIR := dashboard/src/main/frontend

.DEFAULT_GOAL := help

.PHONY: help dev dev-down dev-logs dev-logs-api build test test-unit \
        frontend-install frontend-dev frontend-build \
        db-migrate db-reset clean lint

# ── Help ──────────────────────────────────────────────────────────────────────
help: ## Print available targets with descriptions
	@awk 'BEGIN {FS = ":.*##"; printf "\nUsage:\n  make \033[36m<target>\033[0m\n\nTargets:\n"} \
	     /^[a-zA-Z_-]+:.*##/ { printf "  \033[36m%-20s\033[0m %s\n", $$1, $$2 }' $(MAKEFILE_LIST)

# ── Docker / Dev environment ──────────────────────────────────────────────────
dev: ## Start all services in detached mode
	$(COMPOSE) up --build -d

dev-down: ## Stop and remove containers
	$(COMPOSE) down

dev-logs: ## Tail logs for all services
	$(COMPOSE) logs -f

dev-logs-api: ## Tail logs for api-gateway only
	$(COMPOSE) logs -f api-gateway

# ── Java build & test ─────────────────────────────────────────────────────────
build: ## Build all Maven modules (skip tests)
	$(MVN) clean package -DskipTests

test: ## Run full test suite including Testcontainers integration tests
	$(MVN) verify

test-unit: ## Run unit tests only
	$(MVN) test

# ── Frontend ──────────────────────────────────────────────────────────────────
frontend-install: ## Install npm dependencies
	cd $(FRONTEND_DIR) && npm install

frontend-dev: ## Start Vite development server
	cd $(FRONTEND_DIR) && npm run dev

frontend-build: ## Build the frontend for production
	cd $(FRONTEND_DIR) && npm run build

# ── Database ──────────────────────────────────────────────────────────────────
db-migrate: ## Run Flyway migrations via Maven plugin
	$(MVN) flyway:migrate -pl verifier-core

db-reset: ## Drop and recreate the dev database (requires running postgres container)
	docker exec eudi-postgres psql -U eudi -c "DROP DATABASE IF EXISTS eudi_verifier;"
	docker exec eudi-postgres psql -U eudi -c "CREATE DATABASE eudi_verifier;"
	$(MAKE) db-migrate

# ── Lint ──────────────────────────────────────────────────────────────────────
lint: ## Run Checkstyle (Java) and ESLint (frontend)
	$(MVN) checkstyle:check || true
	cd $(FRONTEND_DIR) && npm run lint || true

# ── Clean ─────────────────────────────────────────────────────────────────────
clean: ## Remove build artifacts and tear down Docker volumes
	$(MVN) clean
	$(COMPOSE) down -v
