# Tenantly

Multi-tenant mini-CRM platform (Accounts, Contacts, Leads, Opportunities) built with Spring Boot, PostgreSQL (RLS + Hibernate filters), Redis, Kafka, React, Prometheus/Grafana, and a Salesforce Developer Edition integration.

## Repository Layout

- `/backend` — Spring Boot 3 (Java 21) REST API, Flyway migrations, security, tests
- `/frontend` — React + TypeScript + Vite dashboard (Phase 7)
- `/infra` — Docker Compose, PostgreSQL init scripts, Prometheus, Grafana, k6 load tests
- `/docs` — Architecture diagrams, ADRs, and API documentation

> Built incrementally across 8 phases. See `/docs/architecture.md` for current design notes.

## Local Observability Stack

Copy `infra/.env.example` to `infra/.env`, then start the local services from the repository root:

```powershell
Copy-Item infra/.env.example infra/.env
docker compose --env-file infra/.env -f infra/docker-compose.yml up --build -d
```

The stack includes PostgreSQL, Redis, Kafka, the API, React frontend, Prometheus, and Grafana. The first API startup applies Flyway migrations. Prometheus scrapes the API's `/actuator/prometheus` endpoint.

- Grafana: `http://localhost:3000` (credentials from `infra/.env`, default `admin` / `tenantly_dev`)
- Prometheus: `http://localhost:9090`
- API Swagger UI: `http://localhost:8080/swagger-ui.html`
- Tenantly dashboard: `http://localhost:5173`

Run the account read load scenario with k6 installed:

```powershell
k6 run infra/k6/crm-read-load.js
```

Set `BASE_URL`, `VUS`, or `DURATION` to override the defaults. The script creates a separate PRO tenant for each run.
