# Finora — REST API Specification (v1)

| Property | Value |
| --- | --- |
| Base Path | `/api/v1` |
| Content-Type | `application/json` (except file upload `multipart/form-data` and exports `text/csv`, `application/pdf`) |
| Auth | `Authorization: Bearer <accessToken>` + HttpOnly `refresh_token` cookie |
| Money Format | Decimal **strings** formatted to ISO 4217 minor units (e.g., `"125.50"`, `"1500"`) |
| Date Format | ISO-8601 (`YYYY-MM-DD` for dates, `YYYY-MM-DDTHH:mm:ssZ` for timestamps) |
| Error Format | RFC 7807 `application/problem+json` |

---

## 1. Standard Response & Error Conventions

### Paginated List Envelope
```json
{
  "content": [ ... ],
  "page": 0,
  "size": 20,
  "totalElements": 145,
  "totalPages": 8
}
```

### Error Response (RFC 7807 ProblemDetail)
```json
{
  "type": "https://finora.app/errors/insufficient-funds",
  "title": "Insufficient Funds",
  "status": 422,
  "detail": "Account 'Cash Wallet' has balance 50.00 USD, which is less than 75.00 USD.",
  "instance": "/api/v1/transactions",
  "errors": {
    "amount": "Exceeds available balance"
  }
}
```

---

## 2. Authentication (`/api/v1/auth`) — Public + Rate Limited

| Method | Path | Description | SRS Ref |
| --- | --- | --- | --- |
| `POST` | `/auth/register` | Register user, hash password (Argon2id), seed default categories & preferences | FR-01-001 |
| `POST` | `/auth/login` | Authenticate email + password, return access token + set HttpOnly refresh cookie | FR-01-002 |
| `POST` | `/auth/refresh` | Rotate refresh token cookie and issue new short-lived access token | FR-01-002 |
| `POST` | `/auth/logout` | Revoke refresh token and clear cookie | FR-01-003 |
| `POST` | `/auth/forgot-password` | Issue single-use password reset token via email | FR-01-004 |
| `POST` | `/auth/reset-password` | Verify reset token and update password | FR-01-004 |

---

## 3. User Profile & Preferences (`/api/v1/users`)

| Method | Path | Description | SRS Ref |
| --- | --- | --- | --- |
| `GET` | `/users/me` | Get authenticated user profile and preferences | FR-02-001 |
| `PATCH` | `/users/me` | Update full name, profile image, language, timezone | FR-02-002 |
| `PATCH` | `/users/me/preferences` | Update base currency, date format, number format, timezone | FR-02-003, FR-02-004 |
| `POST` | `/users/me/deactivate` | Request account deactivation (soft deactivation) | FR-12-003 |
| `GET` | `/users/me/export` | Export all personal financial data (JSON / CSV bundle) | FR-12-001 |

---

## 4. Currencies & Exchange Rates (`/api/v1/currencies`)

| Method | Path | Description | SRS Ref |
| --- | --- | --- | --- |
| `GET` | `/currencies` | List active ISO 4217 currencies with symbol and minor unit digits | §2.4, §9.2 |
| `GET` | `/currencies/rates` | Query exchange rate (`?from=USD&to=KHR&date=2026-12-24`) | BR-07, §9.3 |

---

## 5. Accounts (`/api/v1/accounts`)

| Method | Path | Description | SRS Ref |
| --- | --- | --- | --- |
| `GET` | `/accounts` | List user accounts (`?includeArchived=false`) with calculated balances | FR-03-003, FR-03-005 |
| `POST` | `/accounts` | Create account (`name`, `type`, `currencyCode`, `openingBalance`, `allowOverdraft`, `creditLimit`) | FR-03-001 |
| `GET` | `/accounts/{id}` | Get account details (owner-verified) | FR-03-003 |
| `PATCH` | `/accounts/{id}` | Update account (currency change rejected with `409 Conflict` if transactions exist) | FR-03-002, BR-06 |
| `POST` | `/accounts/{id}/archive` | Archive account (blocks new transactions, retains history) | FR-03-004, BR-10 |
| `DELETE` | `/accounts/{id}` | Permanently delete account ONLY if zero transactions exist; otherwise `409 Conflict` | FR-03-004 |

---

## 6. Categories (`/api/v1/categories`)

| Method | Path | Description | SRS Ref |
| --- | --- | --- | --- |
| `GET` | `/categories` | List user's default + custom categories (`?type=INCOME|EXPENSE&includeArchived=false`) | FR-04-001 |
| `POST` | `/categories` | Create custom category (`name`, `type`, `icon`, `color`) | FR-04-002 |
| `PATCH` | `/categories/{id}` | Update custom category | FR-04-003 |
| `POST` | `/categories/{id}/archive` | Archive category (preserves historical reports) | FR-04-004 |

---

## 7. Transactions & Transfers (`/api/v1/transactions`, `/api/v1/transfers`)

| Method | Path | Description | SRS Ref |
| --- | --- | --- | --- |
| `GET` | `/transactions` | Paginated & filtered history (`fromDate`, `toDate`, `accountId`, `categoryId`, `type`, `minAmount`, `maxAmount`, `q`, `page`, `size`, `sort`) | FR-05-006..008 |
| `POST` | `/transactions` | Create `INCOME` or `EXPENSE` transaction (validates ownership, category type, balance) | FR-05-001, FR-05-002 |
| `GET` | `/transactions/{id}` | Get transaction details including receipt metadata | FR-05-006 |
| `PATCH` | `/transactions/{id}` | Update transaction & atomically recalculate balances and budget alerts | FR-05-004 |
| `DELETE` | `/transactions/{id}` | Soft-delete transaction, reverse balance effect, write audit log | FR-05-005, BR-17 |
| `POST` | `/transfers` | Atomic transfer between two owned active accounts (with optional explicit `exchangeRate`) | FR-05-003, BR-05 |
| `GET` | `/transfers/{id}` | Get transfer details | FR-05-003 |
| `DELETE` | `/transfers/{id}` | Atomically reverse & soft-delete transfer and its two ledger transactions | FR-05-005, BR-05 |
| `POST` | `/transactions/{id}/receipts` | Upload receipt (`multipart/form-data`, validated MIME type & max 5 MB) | FR-05-009 |
| `GET` | `/transactions/{id}/receipts/{receiptId}` | Download/stream receipt (strict owner check) | FR-05-009 |
| `DELETE` | `/transactions/{id}/receipts/{receiptId}` | Delete receipt from storage and DB | FR-05-009 |

### Example: `POST /api/v1/transactions`
```json
{
  "type": "EXPENSE",
  "accountId": "7f3c9b12-...",
  "categoryId": "2a8d4e90-...",
  "amount": "24.75",
  "transactionDate": "2026-12-24",
  "description": "Team lunch"
}
```

### Example: `POST /api/v1/transfers`
```json
{
  "sourceAccountId": "7f3c9b12-...",
  "destinationAccountId": "9c1e5a44-...",
  "amount": "100.00",
  "exchangeRate": "4050.00000000",
  "transferDate": "2026-12-24",
  "description": "Top up KHR e-wallet"
}
```

---

## 8. Budgets (`/api/v1/budgets`)

| Method | Path | Description | SRS Ref |
| --- | --- | --- | --- |
| `GET` | `/budgets` | List active and historical budgets with real-time progress (`spent`, `remaining`, `usagePercent`) | FR-06-003, FR-06-005 |
| `POST` | `/budgets` | Create budget with period (`WEEKLY|MONTHLY|YEARLY|CUSTOM`) and optional category limits | FR-06-001, FR-06-002 |
| `GET` | `/budgets/{id}` | Get budget detail with per-category spending breakdown | FR-06-003 |
| `PATCH` | `/budgets/{id}` | Update budget amount, dates, or category allocations | FR-06-001, FR-06-002 |
| `DELETE` | `/budgets/{id}` | Archive/delete budget | FR-06-001 |

---

## 9. Savings Goals (`/api/v1/savings-goals`)

| Method | Path | Description | SRS Ref |
| --- | --- | --- | --- |
| `GET` | `/savings-goals` | List goals with `currentAmount`, `remainingAmount`, `progressPercent` (capped at 100%) | FR-07-003 |
| `POST` | `/savings-goals` | Create savings goal (`name`, `targetAmount`, `currencyCode`, `deadline`, `description`) | FR-07-001 |
| `GET` | `/savings-goals/{id}` | Get goal details + contribution history | FR-07-005 |
| `PATCH` | `/savings-goals/{id}` | Update goal details | FR-07-001 |
| `POST` | `/savings-goals/{id}/contributions` | Add contribution from a funding account; auto-marks `COMPLETED` if target reached | FR-07-002, FR-07-004 |
| `DELETE` | `/savings-goals/{id}/contributions/{contributionId}` | Reverse contribution and update account & goal balances | FR-07-005 |

---

## 10. Recurring Transactions (`/api/v1/recurring-rules`)

| Method | Path | Description | SRS Ref |
| --- | --- | --- | --- |
| `GET` | `/recurring-rules` | List recurring rules (`?status=ACTIVE|PAUSED`) | FR-08-001 |
| `POST` | `/recurring-rules` | Create recurring rule (`DAILY|WEEKLY|MONTHLY|YEARLY`, `anchorDay`, `startDate`) | FR-08-001, BR-16 |
| `PATCH` | `/recurring-rules/{id}` | Update recurring rule | FR-08-001 |
| `POST` | `/recurring-rules/{id}/pause` | Pause rule | FR-08-003 |
| `POST` | `/recurring-rules/{id}/resume` | Resume rule | FR-08-003 |
| `GET` | `/recurring-rules/{id}/executions` | List execution history (successes & failures) | FR-08-004, FR-08-006 |
| `POST` | `/recurring-rules/{id}/executions/{executionId}/retry` | Controlled manual retry of a failed occurrence | FR-08-006 |

---

## 11. Dashboard & Financial Reports (`/api/v1/dashboard`, `/api/v1/reports`)

| Method | Path | Description | SRS Ref |
| --- | --- | --- | --- |
| `GET` | `/dashboard/summary` | Total assets/liabilities/net balance, monthly income, expenses, net cash flow, active budgets & savings, recent transactions (all in user's base currency) | FR-09-001..006 |
| `GET` | `/reports/monthly` | Monthly summary (`?year=2026&month=12&comparePrevious=true`) | FR-10-001, FR-09-005 |
| `GET` | `/reports/income` | Income grouped by category and period (`?fromDate=...&toDate=...`) | FR-10-002 |
| `GET` | `/reports/expenses` | Expenses grouped by category and period (`?fromDate=...&toDate=...`) | FR-10-003 |
| `GET` | `/reports/cash-flow` | Period-by-period cash flow (transfers excluded from income/expense) | FR-10-004 |
| `GET` | `/reports/export` | Export report (`?type=MONTHLY|INCOME|EXPENSES|CASH_FLOW&format=CSV|PDF&fromDate=...&toDate=...`) | FR-10-005 |

---

## 12. Notifications (`/api/v1/notifications`)

| Method | Path | Description | SRS Ref |
| --- | --- | --- | --- |
| `GET` | `/notifications` | List notifications (`?unreadOnly=false&page=0&size=20`) | FR-11-004 |
| `PATCH` | `/notifications/{id}/read` | Mark single notification as read | FR-11-004 |
| `POST` | `/notifications/read-all` | Mark all notifications as read | FR-11-004 |
| `GET` | `/notifications/preferences` | Get notification preferences | FR-11-004 |
| `PATCH` | `/notifications/preferences` | Update notification preferences | FR-11-004 |
