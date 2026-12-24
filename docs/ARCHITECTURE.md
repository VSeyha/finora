# Finora — System Architecture & Free-Tier Technology Stack

| Property | Value |
| --- | --- |
| Product | Finora MVP 1.0 |
| Architecture Style | Modular Monolith (Backend) + SSR/SPA Web App (Frontend) |
| Repository Layout | Monorepo (`backend/`, `frontend/`, `docs/`, `docker-compose.yml`) |
| Cost Constraint | 100% Free / Open-Source stack with free-tier hosting options |

---

## 1. High-Level Architecture

```mermaid
flowchart LR
    Browser["Web Browser\n(Desktop / Tablet / Mobile)"]
    Nuxt["Nuxt 3 + Vue 3 + TS\n(Frontend Web App)"]
    API["Spring Boot 3 (Java 21)\nModular Monolith REST API"]
    PG[("PostgreSQL 16\nPrimary Financial DB")]
    Redis[("Redis 7 (Optional)\nRate Limit & Summary Cache")]
    Storage[("S3-Compatible Storage\n(MinIO local / Cloudflare R2 free)")]
    SMTP["Transactional Email\n(Mailpit local / Brevo or Resend free)"]
    FX["FX Rate Provider\n(ExchangeRate-API open.er-api.com free)"]

    Browser -->|HTTPS| Nuxt
    Nuxt -->|REST JSON + JWT/HttpOnly Cookie| API
    API -->|JPA + Flyway + ShedLock| PG
    API -.->|Optional Cache / Rate Limit| Redis
    API -->|Pre-signed / Scoped Uploads| Storage
    API -->|Password Reset & Alerts| SMTP
    API -.->|Daily FX Sync + Manual Override| FX
```

---

## 2. Recommended Free & Open-Source Technology Stack

All technologies below are open-source and/or offer generous free tiers suitable for MVP 1.0 and a live production demo (SRS §11.2).

### 2.1 Backend (`backend/`)

| Layer | Technology | License / Cost | Purpose |
| --- | --- | --- | --- |
| Runtime | **Java 21 (Eclipse Temurin LTS)** | Free / Open-Source | Virtual threads, records, pattern matching |
| Framework | **Spring Boot 3.4+** | Apache 2.0 | Web, Security, Data JPA, Validation, Actuator, Scheduling |
| Build Tool | **Maven** (with `./mvnw` wrapper) | Apache 2.0 | Standard Spring Boot builds & zero-setup CI |
| Database | **PostgreSQL 16** | PostgreSQL License | `NUMERIC` precision, partial unique indexes, `SELECT FOR UPDATE` |
| Migrations | **Flyway** | Apache 2.0 | Versioned SQL schema migrations (`V1__...`, `V2__...`) |
| Auth & Security | **Spring Security 6 + JJWT (Nimbus/JJWT) + Argon2id / BCrypt** | Open-Source | Short-lived JWT access token + HttpOnly rotating refresh token cookie |
| Rate Limiting | **Bucket4j** (in-memory or Redis-backed) | Apache 2.0 | Protects `/auth/*` endpoints (NFR-02) |
| Scheduler Locking | **ShedLock (JDBC Provider)** | Apache 2.0 | Concurrency-safe recurring transaction execution without extra infra |
| API Docs | **springdoc-openapi (Swagger UI / OpenAPI 3.1)** | Apache 2.0 | Auto-generated interactive API docs at `/swagger-ui.html` |
| Mapping | **MapStruct** | Apache 2.0 | Compile-time safe DTO ↔ Entity mapping |
| CSV / PDF Export | **OpenCSV** + **OpenPDF** | Apache 2.0 / LGPL | Free report & data exports (FR-10-005, FR-12-001) |
| File Storage | **MinIO** (local Docker) / **Cloudflare R2** (10 GB free) via AWS SDK v2 S3 | Open-Source / Free Tier | Receipt attachments with strict owner-scoped access (FR-05-009) |
| Testing | **JUnit 5 + Mockito + Testcontainers (PostgreSQL)** | Open-Source | Unit tests + real PostgreSQL integration & concurrency tests |

### 2.2 Frontend (`frontend/`)

| Layer | Technology | License / Cost | Purpose |
| --- | --- | --- | --- |
| Framework | **Nuxt 3 + Vue 3 + TypeScript** | MIT | SSR/SPA, file-based routing, auto-imports, TypeScript safety |
| Styling & UI | **Tailwind CSS + Nuxt UI** | MIT | Accessible, responsive desktop/tablet/mobile UI |
| State Management | **Pinia** | MIT | Auth session, user preferences (currency/locale), active filters |
| Forms & Validation | **VeeValidate + Zod** | MIT | Client-side validation mirroring backend rules |
| Charts | **Apache ECharts** (`vue-echarts`) | Apache 2.0 | Income vs. Expense trend, Category breakdown donut, Cash flow |
| Icons | **Lucide Vue** (`lucide-vue-next`) | ISC | Crisp category & navigation icons |
| Testing | **Vitest + Vue Test Utils + Playwright** | MIT / Apache 2.0 | Unit, component, and E2E tests |

### 2.3 Free-Tier Deployment & Operations (Production Demo)

| Component | Local Dev (Docker Compose) | Free Production Option |
| --- | --- | --- |
| Frontend (Nuxt 3) | Docker / `pnpm dev` | **Vercel** (Hobby free) or **Cloudflare Pages** (Free) |
| Backend (Spring Boot) | Docker / `./mvnw spring-boot:run` | **Render** (Free web service) or **Koyeb** / **Oracle Cloud Always Free VM** |
| Database (PostgreSQL) | `postgres:16-alpine` | **Neon** (Free 0.5 GB Postgres + automated snapshots) or **Supabase** (Free 500 MB) |
| Object Storage (Receipts) | `minio/minio` | **Cloudflare R2** (10 GB free, zero egress) |
| Email (Password Reset) | `axllent/mailpit` | **Resend** (3,000 emails/mo free) or **Brevo** (300/day free) |
| CI/CD | Local scripts | **GitHub Actions** (Free for public repos, 2,000 min/mo private) |
| HTTPS / TLS | Local self-signed / HTTP | Automatic TLS via Vercel / Cloudflare / Render |

---

## 3. Backend Modular Monolith Package Structure

Following NFR-05 and NFR-06, the backend is organized by **domain module** rather than purely technical layers, keeping clear boundaries so any module can be extracted later if needed:

```text
backend/src/main/java/com/finora/
├── FinoraApplication.java
├── common/
│   ├── config/          # Security, CORS, OpenAPI, Jackson (BigDecimal as String), ShedLock
│   ├── currency/        # ISO 4217 metadata, Money rounding (HALF_UP), FX conversion service
│   ├── error/           # GlobalExceptionHandler, RFC 7807 ProblemDetail error responses
│   ├── security/        # JwtService, CurrentUser, OwnershipGuard
│   └── audit/           # AuditLog entity, AuditService, @Audited aspect/hooks
├── auth/                # Registration, Login, Refresh, Logout, Password Reset
├── user/                # User profile, financial preferences, account deactivation
├── account/             # Cash, Bank, E-Wallet, Credit Card accounts & balance engine
├── category/            # System default seeding & custom income/expense categories
├── transaction/         # Income, Expense, Atomic Transfers, Filtering, Pagination
├── budget/              # Budgets, Category allocations, Progress, 80%/100% Alert triggers
├── savings/             # Savings goals, Contributions (allocation model), Completion
├── recurring/           # Recurring rules, Date math (BR-16), ShedLock scheduler, Executions
├── report/              # Dashboard summaries, Monthly/Income/Expense/CashFlow, CSV/PDF export
├── notification/        # In-app notifications & user preferences
└── file/                # Receipt upload validation, S3/MinIO storage, owner-scoped download
```

---

## 4. Core Architectural Decisions (ADRs)

### ADR-01: Account Balance & Concurrency Strategy (BR-04, BR-21)
- **Ledger + Projected Balance**: Every `accounts` row stores `opening_balance`, `current_balance`, and an optimistic lock `version` column.
- **Pessimistic Locking for Financial Mutations**: Any operation modifying an account's balance (create/update/delete transaction, transfer, savings contribution) acquires a row-level lock (`SELECT ... FOR UPDATE`) on the affected account(s) in deterministic UUID order (prevents deadlocks on concurrent bidirectional transfers).
- **Credit Card Liability Convention (BR-04)**:
  - For asset accounts (`CASH`, `BANK`, `EWALLET`): `INCOME` and `TRANSFER_IN` **increase** `current_balance`; `EXPENSE` and `TRANSFER_OUT` **decrease** `current_balance`.
  - For liability accounts (`CREDIT_CARD`): `current_balance` represents **amount owed (liability)** — an `EXPENSE` increases the owed balance (debt), while a `TRANSFER_IN` (card payment) or `INCOME` (refund/cashback) decreases the owed balance. In **Net Worth / Total Balance** summaries, asset accounts contribute `+balance` while credit card accounts contribute `-balance` (clearly labeled as Assets vs. Liabilities on the dashboard).

### ADR-02: Atomic Transfers & Historical Exchange Rates (BR-05, BR-06, BR-07)
- A transfer between two accounts creates **one** `transfers` record linked to **two** `transactions` rows (`TRANSFER_OUT` on source account, `TRANSFER_IN` on destination account) inside a single `@Transactional` database transaction.
- When source and destination currencies differ, `exchange_rate` (`NUMERIC(19, 8)`) and `destination_amount` are explicitly persisted on the transfer and destination transaction.
- Every transaction also stores `base_currency_code`, `exchange_rate_to_base`, and `base_amount` at recording time so historical reports remain immutable even if the user later changes their base currency or market FX rates fluctuate (FR-02-004, BR-07, BR-20).

### ADR-03: Savings Contributions Without Double-Counting (FR-07-005, BR-13)
- **Bucket Allocation Model**: A savings contribution deducts funds from a source account's available balance and adds to `savings_goals.current_amount` via a `savings_contributions` record + linked `SAVINGS_CONTRIBUTION` transaction (excluded from Income & Expense reports).
- **Net Worth Formula**: `Net Worth = Sum(Asset Accounts) + Sum(Savings Goals) - Sum(Credit Card Debt)`. Liquid cash decreases while allocated savings increase by the exact same amount, so net worth and cash flow are never double-counted.

### ADR-04: Recurring Transaction Idempotency, Month-End Math & Failures (BR-15, BR-16, UC-06)
- The scheduler runs every 15 minutes (or hourly) wrapped in **ShedLock** (`shedlock` table) so multiple backend instances cannot overlap.
- Each rule stores `anchor_day` (e.g., `31`) alongside `next_execution_date`. When advancing a `MONTHLY` rule, the engine computes `YearMonth.plusMonths(1).atDay(Math.min(anchorDay, nextMonth.lengthOfMonth()))` so Jan 31 → Feb 28/29 → Mar 31.
- The `recurring_executions` table enforces `UNIQUE (recurring_rule_id, scheduled_date)` at the PostgreSQL level, making duplicate executions structurally impossible.
- **Failure Policy**: Scheduled executions respect the account's `allow_overdraft` flag (and `credit_limit` for credit cards). If funds are insufficient or the account is archived, the system logs a `FAILED` execution, creates a `RECURRING_FAILED` notification, advances `next_execution_date` so future occurrences stay on schedule, and lets the user trigger a controlled manual retry via the UI/API.

### ADR-08: Multi-Currency Budgets & FX Sync (BR-07, BR-11, BR-20)
- **FX Source**: Daily scheduled sync from the free open endpoint (`open.er-api.com`, no API key required, covers USD, KHR, THB, EUR, JPY, and 160+ ISO 4217 currencies) persisted in `exchange_rates`, with manual rate override supported on transactions and transfers.
- **Budget Aggregation**: Budgets default to the user's `base_currency_code` and sum qualifying expense transactions using their stored historical `base_amount`, keeping budgets 100% consistent with Dashboard and Reports.

### ADR-05: Strict User Data Isolation (FR-01-005, BR-19)
- Every financial table has a non-null `user_id` foreign key.
- All repository queries explicitly include `WHERE user_id = :authenticatedUserId` (never `findById(id)` alone).
- Integration tests explicitly verify that User B receives `404 Not Found` or `403 Forbidden` when attempting to read, update, or delete any resource belonging to User A.

### ADR-06: Monetary Precision & JSON Serialization (Section 9)
- Database: `NUMERIC(19, 4)` for amounts and balances; `NUMERIC(19, 8)` for exchange rates.
- Java: `BigDecimal` only (zero `double`/`float` in financial code).
- API JSON: Monetary values serialized as **strings** (e.g. `"125.50"`) formatted to the currency's ISO 4217 minor unit (`USD: 2`, `KHR: 2`, `THB: 2`, `EUR: 2`, `JPY: 0`) using `RoundingMode.HALF_UP`.

### ADR-07: Authentication & Session Security (FR-01, NFR-02)
- Passwords hashed with **Argon2id** (`Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8()`).
- Access Token: Short-lived JWT (15 min) sent in `Authorization: Bearer <token>`.
- Refresh Token: Opaque random 256-bit token stored hashed (SHA-256) in `refresh_tokens` table, delivered via `HttpOnly`, `Secure`, `SameSite=Lax` cookie, rotated on every refresh, and revoked on logout.
- Rate limiting on `/api/v1/auth/login`, `/register`, and `/forgot-password` via Bucket4j (e.g., 10 requests/minute per IP).

---

## 5. Monorepo Directory Structure

```text
finora/
├── docs/
│   ├── SRS.md
│   ├── ARCHITECTURE.md
│   ├── DATABASE_SCHEMA.md
│   ├── API_SPEC.md
│   └── IMPLEMENTATION_PLAN.md
├── backend/                     # Java 21 + Spring Boot 3
│   ├── pom.xml
│   ├── Dockerfile
│   └── src/
│       ├── main/java/com/finora/...
│       ├── main/resources/
│       │   ├── application.yml
│       │   └── db/migration/    # Flyway SQL scripts (V1__init_schema.sql, ...)
│       └── test/java/com/finora/...
├── frontend/                    # Nuxt 3 + Vue 3 + TypeScript
│   ├── package.json
│   ├── nuxt.config.ts
│   ├── Dockerfile
│   └── app/
│       ├── pages/
│       ├── components/
│       ├── composables/
│       ├── stores/
│       └── types/
├── docker-compose.yml           # postgres, minio, mailpit, backend, frontend
├── .env.example
└── README.md
```
