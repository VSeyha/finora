# Finora MVP 1.0 — 6–8 Week Implementation Plan

This plan maps all 12 MVP modules from [SRS.md](./SRS.md) into 6 structured weekly phases, following the Definition of Done (SRS §14) and targeting ≥ 80% test coverage on critical financial business logic.

---

## Phase 1 (Week 1): Monorepo Scaffold, Infrastructure & Auth
**Goal:** Running local Docker Compose stack, Flyway database schema, and secure authentication.

- [ ] Initialize `backend/` (Java 21 + Spring Boot 3 + Maven Wrapper + Flyway + Spring Security + springdoc-openapi).
- [ ] Initialize `frontend/` (Nuxt 3 + Vue 3 + TypeScript + Tailwind CSS + Pinia).
- [ ] Add `docker-compose.yml` (`postgres:16`, `minio`, `mailpit`) and `.env.example`.
- [ ] Apply `V1__init_schema.sql` Flyway migration and verify with Testcontainers.
- [ ] Implement `auth` module: Register (Argon2id + default categories/preferences seeding), Login (JWT + rotating HttpOnly refresh token), Logout, Forgot/Reset Password, and Bucket4j rate limiting.
- [ ] Implement `user` module: Profile view/update, Financial preferences (base currency, date/number format, timezone), Account deactivation.
- [ ] Build frontend Auth pages (Login, Register, Forgot Password) and Onboarding flow.
- [ ] **Tests:** Auth integration tests, duplicate email rejection, token expiration, rate-limit check.

---

## Phase 2 (Week 2): Accounts, Categories & Currency Engine
**Goal:** Multi-currency accounts with liability-aware balance tracking and customizable categories.

- [ ] Implement `common/currency` ISO 4217 service (`BigDecimal`, currency-specific minor units, `HALF_UP` rounding) and FX rate lookup.
- [ ] Implement `account` module: CRUD for `CASH`, `BANK`, `EWALLET`, `CREDIT_CARD`; archive protection (BR-10); currency-change lock after activity (BR-06).
- [ ] Implement `category` module: System default seeding on registration + custom CRUD + archive protection.
- [ ] Build frontend Accounts overview (Assets vs. Liabilities cards) and Category manager.
- [ ] **Tests:** Balance calculation tests (asset vs. credit card), currency-lock tests, user isolation tests (User B cannot access User A's accounts/categories).

---

## Phase 3 (Week 3): Core Transaction Engine, Transfers & Receipts
**Goal:** Rock-solid financial ledger with atomic transfers, concurrency safety, and receipt uploads.

- [ ] Implement `transaction` module: Income & Expense creation, category-type validation (BR-09), insufficient-funds check (with `allow_overdraft`), update & soft-delete with balance reversal (BR-17), historical FX capture (BR-07).
- [ ] Implement atomic `transfer` module: deterministic UUID row-locking (`SELECT FOR UPDATE`), cross-currency conversion, paired `TRANSFER_OUT` / `TRANSFER_IN` entries, atomic rollback on failure (BR-05, BR-21).
- [ ] Implement paginated search & filtering (`fromDate`, `toDate`, `accountId`, `categoryId`, `type`, `minAmount`, `maxAmount`, keyword, default sort `transactionDate DESC, createdAt DESC`).
- [ ] Implement `audit` logging for all financial mutations (BR-22).
- [ ] Implement `file` module: Receipt upload/download/delete via MinIO/R2 with MIME type, size, and ownership validation.
- [ ] Build frontend Transaction Ledger, Quick-Add modal (Income/Expense/Transfer tabs), filters, and receipt viewer.
- [ ] **Tests:** Financial precision tests, concurrent transfer deadlock/lost-update tests (Testcontainers), transfer rollback tests, isolation tests.

---

## Phase 4 (Week 4): Budgets, Savings Goals & Notifications
**Goal:** Spending control with non-duplicating threshold alerts and allocation-based savings tracking.

- [ ] Implement `budget` module: Weekly/Monthly/Yearly/Custom budgets, category allocations, real-time spending calculation (excluding income & transfers, BR-11), budget history.
- [ ] Implement `budget` threshold alert engine: 80% and 100% triggers guarded by `budget_alert_logs` unique constraint (BR-12).
- [ ] Implement `savings` module: Savings goals, contributions linked to funding account without double-counting income/net worth (BR-13), progress capped at 100%, auto-completion (BR-14).
- [ ] Implement `notification` module: In-app notifications list, mark read / mark all read, notification preferences.
- [ ] Build frontend Budgets page (progress bars + category breakdown), Savings Goals page, and Notification bell drawer.
- [ ] **Tests:** Budget spending accuracy tests, duplicate-alert prevention tests, savings net-worth neutrality tests.

---

## Phase 5 (Week 5): Recurring Transactions & Scheduler
**Goal:** Reliable, idempotent automated transaction generation.

- [ ] Configure ShedLock (JDBC) for distributed-safe scheduled execution.
- [ ] Implement `recurring` module: Daily/Weekly/Monthly/Yearly rules, month-end `anchor_day` date calculator (Jan 31 → Feb 28/29 → Mar 31, BR-16), pause/resume.
- [ ] Implement scheduled job processor: idempotent execution guarded by `UNIQUE (recurring_rule_id, scheduled_date)` (BR-15), failure logging, controlled retry, and upcoming reminders.
- [ ] Build frontend Recurring Rules manager & execution history view.
- [ ] **Tests:** Month-end & leap-year date math unit tests, duplicate execution prevention integration tests, archived-account failure handling tests.

---

## Phase 6 (Weeks 6–7): Dashboard, Reports, Exports & Production Release
**Goal:** Executive financial insights, exports, performance tuning, and free-tier production deployment.

- [ ] Implement `dashboard` summary endpoint (optimized aggregate SQL queries, zero N+1, base-currency conversion using stored historical FX).
- [ ] Implement `report` module: Monthly, Income, Expense, and Cash Flow reports (transfers excluded), period comparison, and CSV/PDF export (OpenCSV / OpenPDF) + personal data export (FR-12-001).
- [ ] Build frontend Dashboard (KPI cards, Income vs. Expense trend chart, Category donut chart, Active budgets/goals, Recent transactions) and Reports & Export page.
- [ ] Performance & security audit: verify p95 < 500 ms (API) / < 1 s (Dashboard), OpenAPI Swagger coverage, HTTPS, CORS, and automated PostgreSQL backup configuration.
- [ ] Configure GitHub Actions CI (backend tests + frontend typecheck/build) and deploy production demo (Neon + Render/Koyeb + Vercel/Cloudflare R2).
