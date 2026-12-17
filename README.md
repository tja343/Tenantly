# Tenantly

Multi-tenant mini-CRM platform (Accounts, Contacts, Leads, Opportunities) built with Spring Boot, PostgreSQL (RLS + Hibernate filters), Redis, RabbitMQ, React, Prometheus/Grafana, and a Salesforce Developer Edition integration.

## Repository Layout

- `/backend` — Spring Boot 3 (Java 21) REST API, Flyway migrations, security, tests
- `/frontend` — React + TypeScript + Vite dashboard (Phase 7)
- `/infra` — Docker Compose, PostgreSQL init scripts, Prometheus, Grafana, k6 load tests
- `/docs` — Architecture diagrams, ADRs, and API documentation

> Built incrementally across 8 phases. See `/docs/architecture.md` for current design notes.
