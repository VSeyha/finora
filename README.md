# Finora — MVP 1.0

**Take Control of Your Money.**

Finora is a full-stack personal finance management platform built with **Java 21 + Spring Boot 3.4**, **Nuxt 3 + Vue 3 + TypeScript + Nuxt UI + Apache ECharts**, and **PostgreSQL 16**.

## Implemented Modules (MVP 1.0 Complete)

| Phase | Module | Highlights |
| --- | --- | --- |
| 1 | **Auth & User Management** | Argon2id hashing, 15m JWT + rotating `HttpOnly` refresh token cookie, Bucket4j rate limiting, Forgot/Reset Password (Mailpit/Resend), Base currency & preferences, Default 16 categories seeding |
| 2 | **Accounts, Categories & FX** | Cash, Bank, E-Wallet, Credit Card (liability-aware Net Worth), ISO 4217 `BigDecimal` `MoneyMath`, `open.er-api.com` daily FX sync + fallback, currency-change lock & archive protection |
| 3 | **Transactions, Transfers & Receipts** | Pessimistic row-locking, atomic multi-currency transfers, filtering/pagination, soft-delete balance reversal, JSONB audit logs, owner-scoped receipt uploads |
| 4 | **Budgets, Savings & Notifications** | Base-currency budgets with category limits, non-duplicating 80%/100% threshold alerts, bucket-allocation savings goals (progress capped at 100%, auto-complete), Net Worth neutrality |
| 5 | **Recurring Transactions** | ShedLock JDBC distributed lock, `anchor_day` month-end/leap-year math, DB unique idempotency (`BR-15`), failure notifications & controlled manual retries |
| 6 | **Dashboard, Reports & Exports** | Apache ECharts Income vs. Expense bar & Expense category donut, Monthly/Income/Expense/Cash Flow reports (transfers excluded), CSV & PDF exports, Personal Data JSON export, GitHub Actions CI |
| + | **Enhancements** | Mobile-first responsive navigation & cards, Loan Calculator (down payment, monthly payment, reducing/flat rate, amortization & CSV), English + Khmer (`km`) i18n, Admin User Management (`/admin/users`, RBAC) |

## Quick Start (Local Development)

### 1. Start PostgreSQL 16 & Mailpit
```bash
docker compose up -d postgres mailpit
```
*(PostgreSQL maps to host port `5433` by default to avoid conflicts with native macOS PostgreSQL on `5432`.)*

### 2. Start Backend API (`http://localhost:8080`)
```bash
cd backend
mvn spring-boot:run
```
- Interactive Swagger / OpenAPI 3.1 docs: `http://localhost:8080/swagger-ui.html`
- Health endpoint: `http://localhost:8080/actuator/health`

### 3. Start Frontend Web App (`http://localhost:3000`)
```bash
cd frontend
npm install
npm run dev
```
- Web App: `http://localhost:3000`
- Mailpit UI (Password reset emails): `http://localhost:8025`

## Running Tests & Typechecks

```bash
# Backend unit tests
cd backend && mvn test

# Frontend TypeScript check & production build
cd frontend && npm run typecheck && npm run build
```

## Documentation

- [Production Deployment Guide (Free Cloud & Self-Hosted Docker/Caddy)](docs/DEPLOYMENT.md)
- [Software Requirements Specification (SRS v1.0.0)](docs/SRS.md)
- [System Architecture & Free-Tier Stack](docs/ARCHITECTURE.md)
- [PostgreSQL Database Schema & ERD](docs/DATABASE_SCHEMA.md)
- [REST API Specification (v1)](docs/API_SPEC.md)
- [MVP 1.0 Implementation Plan](docs/IMPLEMENTATION_PLAN.md)
