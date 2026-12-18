# Tenantly

Tenantly is a multi-tenant CRM portfolio project built with Spring Boot and React. It brings accounts, contacts, leads, and opportunities together in a shared deployment with tenant-scoped data, background processing, and operational dashboards.

## Features

- Manage CRM records and convert leads into accounts, contacts, and optional opportunities.
- Move opportunities through a kanban pipeline and view workspace summaries.
- Define custom fields per CRM object and validate values on write.
- Import accounts from CSV and inspect job progress and row errors.
- Browse records with cursor pagination and custom-field filters.
- Cache account details and field definitions in Redis.
- Process events through Kafka with a transactional outbox and dead-letter handling.
- View request metrics, latency, cache activity, and outbox depth in Grafana.
- Optionally synchronize demo tenant accounts with a Salesforce Developer Edition org.

## Technology stack

| Area | Technology |
| --- | --- |
| Backend | Java 21, Spring Boot 3, Spring Data JPA, Spring Security, Flyway |
| Database | PostgreSQL 16, JSONB, row-level security |
| Cache and messaging | Redis, Kafka |
| Frontend | React, TypeScript, Vite, Nginx |
| Tests | JUnit 5, Mockito, Testcontainers, Playwright, JaCoCo |
| Operations | Docker Compose, Micrometer, Prometheus, Grafana, k6, GitHub Actions |

## Quick start

Install Docker with Compose. Run these commands from the repository root in PowerShell.

```powershell
Copy-Item infra/.env.example infra/.env
docker compose --env-file infra/.env -f infra/docker-compose.yml up --build -d
docker compose --env-file infra/.env -f infra/docker-compose.yml ps -a
```

The API runs Flyway migrations on startup. The `seed-demo` service creates the demo workspace and sample CRM records after the API becomes healthy. Check that it exits successfully before signing in. The seeder can be run again against the same workspace.

| Service | Local address |
| --- | --- |
| CRM dashboard | http://localhost:5173 |
| API documentation | http://localhost:8080/swagger-ui.html |
| Prometheus | http://localhost:9090 |
| Grafana | http://localhost:3000 |

### Demo workspace

The example environment file supplies local development credentials.

| Field | Default |
| --- | --- |
| Workspace slug | `demo` |
| Email | `admin@demo.tenantly.local` |
| Password | `DemoPassw0rd!` |
| Grafana user | `admin` |
| Grafana password | `tenantly_dev` |

Change local defaults in `infra/.env` before sharing the environment. This file is excluded from Git.

### Logs and shutdown

```powershell
docker compose --env-file infra/.env -f infra/docker-compose.yml logs -f api
docker compose --env-file infra/.env -f infra/docker-compose.yml logs seed-demo
docker compose --env-file infra/.env -f infra/docker-compose.yml down
```

Adding `-v` to the shutdown command removes the Compose volumes, including local database data.

## Explore the CRM

1. Sign in to the demo workspace and view the overview.
2. Open Accounts or Contacts to inspect and edit records.
3. Create a lead and convert it to an account, contact, and opportunity.
4. Open Opportunities and change a deal's pipeline stage.
5. Add a custom field in workspace settings and use it on a record.
6. Upload an account CSV with `name,industry,website,phone` headers from Imports. Inspect the job status and row errors.

See the [demo walkthrough](docs/demo-walkthrough.md) for a guided session.

## Architecture

```mermaid
flowchart LR
    Browser[React dashboard] --> API[Spring Boot API]
    API --> DB[(PostgreSQL)]
    API --> Redis[(Redis)]
    DB --> Outbox[Outbox publisher]
    Outbox --> Kafka[Kafka]
    Kafka --> Workers[Event consumers]
    Workers --> DB
    Workers --> Salesforce[Salesforce API]
    API --> Metrics[Prometheus]
    Metrics --> Grafana[Grafana]
```

The API handles interactive CRM operations. Events are written to the outbox alongside business changes and published to Kafka for background processing. Consumers record processed event IDs to handle redelivery.

### Tenant isolation

Tenant-owned records carry a `tenant_id`. The application uses the authenticated tenant context for Hibernate filtering and tenant-scoped repository queries. PostgreSQL row-level security applies a second boundary using a transaction-local tenant value. Integration tests cover cross-tenant reads and writes. See [architecture notes](docs/architecture.md) for the design and its limits.

### Design decisions

- **Custom fields:** JSONB keeps values with the record and supports indexed containment queries. The [custom fields ADR](docs/adr-001-custom-fields.md) compares JSONB with EAV.
- **Pagination:** Cursor pagination uses stable ordering and tie breakers for list reads.
- **Caching:** Account details and field definitions use cache-aside reads with invalidation after writes.
- **Messaging:** The transactional outbox ties event creation to the database transaction. Consumers handle duplicate delivery.
- **Metrics:** Tenant plan tiers are used for aggregation to keep metric label cardinality bounded.

## Repository layout

```text
backend/    Spring API, database migrations, and Java tests
frontend/   React application and Playwright tests
infra/      Compose, demo seeding, Prometheus, Grafana, and k6
docs/       Architecture, design decisions, and performance notes
.github/    GitHub Actions workflows
```

## Development and tests

The backend requires Java 21. Use the Maven wrapper from the backend directory.

```powershell
Set-Location backend
.\mvnw.cmd verify
Set-Location ..
```

The build produces a JaCoCo report under `backend/target/site/jacoco`. Docker is needed for Testcontainers integration tests.

For frontend development, keep the API running on port 8080. Vite proxies requests under `/api` to the backend.

```powershell
Set-Location frontend
npm ci
npm run lint
npm run build
npm run dev
```

Run browser tests with the backend and its dependencies running.

```powershell
npx playwright install chromium
npm run test:e2e
Set-Location ..
```

The [CI workflow](.github/workflows/ci.yml) defines backend verification, frontend checks, browser tests, and application image builds for pull requests and pushes to `main`.

## Performance checks

The k6 scenario creates a separate PRO workspace and measures account list and detail reads. Run both cache modes with the same machine, virtual user count, and duration.

```powershell
$env:TENANTLY_CACHE_ENABLED = "false"
docker compose --env-file infra/.env -f infra/docker-compose.yml up --build -d api
k6 run infra/k6/crm-read-load.js
$env:TENANTLY_CACHE_ENABLED = "true"
docker compose --env-file infra/.env -f infra/docker-compose.yml up --build -d api
k6 run infra/k6/crm-read-load.js
```

Record measured results after each run. The table currently has no measured baseline.

| Cache | VUs and duration | p50 | p95 | p99 | Requests/s | Errors |
| --- | --- | --- | --- | --- | --- | --- |
| Off | Pending | Pending | Pending | Pending | Pending | Pending |
| On | Pending | Pending | Pending | Pending | Pending | Pending |

The [query plan guide](docs/performance/keyset-query-plan.md) describes the PostgreSQL index comparison and how to reproduce the measurements.

## Salesforce integration

The optional integration targets one configured demo tenant and maps account details to Salesforce Accounts. It uses an external ID to identify matching records on repeated delivery. The destination org must provide the configured external ID field and connection settings. Live synchronization requires a Salesforce Developer Edition org.

## Project status

The application includes the eight planned phases. Full environment verification remains dependent on Docker, the CI runner, and a Salesforce Developer Edition org. The documented service coverage measurement was 49.2%, below the requested 80% target. The coverage gate and measured load results remain open work.
