# Finora

**Take Control of Your Money.**

Finora is a web-based personal finance management platform built with **Java 21 + Spring Boot**, **Nuxt 3 + Vue 3 + TypeScript**, and **PostgreSQL**.

## Documentation

- [Software Requirements Specification (SRS v1.0.0)](docs/SRS.md)
- [System Architecture & Free-Tier Stack](docs/ARCHITECTURE.md)
- [PostgreSQL Database Schema & ERD](docs/DATABASE_SCHEMA.md)
- [REST API Specification (v1)](docs/API_SPEC.md)
- [MVP 1.0 Implementation Plan](docs/IMPLEMENTATION_PLAN.md)

## Monorepo Layout (Planned)

- `docs/` — Product requirements, architecture, ERD, API contract, and implementation roadmap.
- `backend/` — Java 21 + Spring Boot 3 modular monolith REST API with Flyway migrations.
- `frontend/` — Nuxt 3 + Vue 3 + TypeScript responsive web application.
- `docker-compose.yml` — Local development stack (PostgreSQL 16, MinIO, Mailpit).
