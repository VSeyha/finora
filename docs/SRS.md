# FINORA

## Software Requirements Specification (SRS)

| Document property | Value                               |
| ----------------- | ----------------------------------- |
| Product           | Finora                              |
| Document          | Software Requirements Specification |
| Version           | 1.0.0                               |
| Status            | Initial baseline                    |
| Release           | MVP 1.0                             |
| Target duration   | 6–8 weeks                           |
| Application type  | Web-based Personal Finance SaaS     |
| Backend           | Java 21 + Spring Boot               |
| Frontend          | Nuxt 3 + Vue 3 + TypeScript         |
| Database          | PostgreSQL                          |

---

# 1. Product Overview

## 1.1 Introduction

Finora is a web-based personal finance management platform that allows individuals to track, manage, and analyze their financial activities.

The system provides centralized management of financial accounts, income, expenses, transfers, budgets, savings goals, recurring transactions, and financial reports.

The primary objective is to help users understand their financial situation and make better financial decisions through accurate financial records and meaningful insights.

## 1.2 Product Vision

**Take Control of Your Money.**

Finora aims to become a reliable personal finance platform that makes managing personal finances simple, transparent, and accessible.

## 1.3 Product Objectives

1. Allow users to manage multiple financial accounts.
2. Track income, expenses, and money transfers.
3. Provide accurate account balance calculations.
4. Help users establish and monitor spending budgets.
5. Allow users to create and track savings goals.
6. Automate recurring financial transactions.
7. Provide meaningful financial reports and analytics.
8. Protect users' financial information through strong security controls.

## 1.4 Success Metrics

| Metric                 | MVP target                                    |
| ---------------------- | --------------------------------------------- |
| Account creation       | Users can create multiple accounts            |
| Transaction recording  | Income, expense, and transfer supported       |
| Balance accuracy       | All balance calculations pass financial tests |
| Data isolation         | Users cannot access other users' records      |
| Budget tracking        | Spending calculated correctly by category     |
| Recurring transactions | No duplicate execution                        |
| API documentation      | All MVP endpoints documented                  |
| Test coverage          | At least 80% for critical business logic      |
| Deployment             | Accessible production demo                    |

---

# 2. Project Scope

## 2.1 In Scope — MVP 1.0

The initial release includes the following modules.

| Module                 | Included functionality                      |
| ---------------------- | ------------------------------------------- |
| Authentication         | Registration, login, logout, password reset |
| User Management        | Profile and preferences                     |
| Account Management     | Create, update, archive accounts            |
| Category Management    | Income and expense categories               |
| Transaction Management | Income, expense, transfer                   |
| Budget Management      | Monthly and category budgets                |
| Savings Goals          | Create goals and record contributions       |
| Recurring Transactions | Automated transaction generation            |
| Dashboard              | Financial summaries and charts              |
| Financial Reports      | Income, expenses, cash flow                 |
| Notifications          | Budget alerts and recurring reminders       |
| File Management        | Receipt attachments                         |

## 2.2 Out of Scope — MVP 1.0

The following features are reserved for future versions.

- Direct bank API integration.
- Automatic bank transaction synchronization.
- AI-powered financial recommendations.
- OCR receipt recognition.
- Investment and stock portfolio management.
- Cryptocurrency tracking.
- Loan and debt management.
- Shared family accounts.
- Native mobile applications.
- Payment gateway and subscription billing.

## 2.3 Supported Platforms

- Desktop browsers.
- Tablet browsers.
- Mobile browsers through responsive design.

## 2.4 Supported Currencies

Initial support:

- USD — US Dollar.
- KHR — Cambodian Riel.
- THB — Thai Baht.
- EUR — Euro.

The application should support adding other ISO 4217 currencies without changing its core business logic.

---

# 3. Stakeholders and User Roles

## 3.1 Stakeholders

| Stakeholder          | Responsibility                         |
| -------------------- | -------------------------------------- |
| Product Owner        | Defines product requirements           |
| End User             | Manages personal finances              |
| Developer            | Designs and implements the application |
| QA Engineer          | Validates requirements and quality     |
| System Administrator | Maintains infrastructure               |

## 3.2 User Roles

MVP 1.0 uses an individual-user access model.

### Standard User

A registered user who owns and manages their personal financial information.

Permissions:

- Manage personal profile.
- Manage personal accounts.
- Create and manage transactions.
- Manage personal categories.
- Manage budgets.
- Manage savings goals.
- Manage recurring transactions.
- View personal financial reports.
- Manage notifications.
- Export personal financial data.

### System Administrator

Responsible for technical platform administration.

Responsibilities:

- Monitor application health.
- Manage system configuration.
- Monitor background jobs.
- Review operational errors.
- Manage application infrastructure.

System administrators must not automatically receive access to users' private financial records.

---

# 4. Functional Requirements

Functional requirements define what the system must do.

Priority definitions:

- MUST: Required for MVP release.
- SHOULD: Important but can be deferred if necessary.
- COULD: Optional enhancement.

## FR-01: Authentication and Authorization

### FR-01-001: User Registration

Priority: MUST

The system shall allow users to register an account.

Required information:

- Full name.
- Email address.
- Password.
- Password confirmation.

Validation:

1. Email must be valid.
2. Email must be unique.
3. Password must meet security requirements.
4. Password confirmation must match.
5. Password must be securely hashed before storage.

Acceptance criteria:

- A user can successfully register using valid information.
- Duplicate email addresses are rejected.
- Invalid input produces meaningful validation errors.
- Passwords are never stored in plain text.

### FR-01-002: User Login

Priority: MUST

The system shall authenticate users using email and password.

Acceptance criteria:

- Valid credentials allow access.
- Invalid credentials are rejected.
- Authentication tokens are securely managed.
- Expired or invalid tokens cannot access protected resources.

### FR-01-003: Logout

Priority: MUST

The system shall allow users to terminate their authenticated session.

### FR-01-004: Password Reset

Priority: SHOULD

The system shall allow users to reset forgotten passwords through a secure verification process.

### FR-01-005: Authorization

Priority: MUST

Users may access only their own financial resources.

The backend must validate ownership for every protected resource.

---

## FR-02: User Profile and Preferences

### FR-02-001: View Profile

Priority: MUST

Users can view their personal information.

### FR-02-002: Update Profile

Priority: MUST

Users can update:

- Full name.
- Profile image.
- Preferred language.
- Timezone.

### FR-02-003: Financial Preferences

Priority: MUST

Users can configure:

- Base currency.
- Date format.
- Number format.
- Preferred timezone.

### FR-02-004: Default Currency

Priority: MUST

The system shall require each user to have a default reporting currency.

The default currency is used for financial summaries and reporting.

Changing the default currency must not modify existing transactions.

---

## FR-03: Account Management

### FR-03-001: Create Account

Priority: MUST

Users can create financial accounts.

Required fields:

- Account name.
- Account type.
- Currency.
- Opening balance.

Supported account types:

- CASH.
- BANK.
- EWALLET.
- CREDIT_CARD.

### FR-03-002: Update Account

Priority: MUST

Users can update account details.

Changing the account currency after financial transactions exist should be prohibited in MVP 1.0.

### FR-03-003: View Accounts

Priority: MUST

Users can view their accounts and corresponding balances.

### FR-03-004: Archive Account

Priority: MUST

Users can archive accounts that are no longer in use.

Archived accounts:

- Cannot receive new transactions.
- Remain visible in historical records.
- Preserve transaction history.
- Cannot be permanently deleted while referenced by financial records.

### FR-03-005: Account Balance

Priority: MUST

The system shall calculate balances using the account's opening balance and financial activity.

Balance calculation:

Balance = Opening Balance + Income - Expense + Transfer In - Transfer Out.

Credit card accounts require appropriate liability handling. A credit card balance should not be treated like a positive cash asset.

---

## FR-04: Category Management

### FR-04-001: Default Categories

Priority: MUST

The system shall provide predefined income and expense categories.

Default expense categories:

- Food & Dining.
- Transportation.
- Housing.
- Utilities.
- Shopping.
- Healthcare.
- Education.
- Entertainment.
- Travel.
- Other.

Default income categories:

- Salary.
- Freelance.
- Business.
- Investment Income.
- Gift.
- Other.

### FR-04-002: Create Category

Priority: MUST

Users can create custom categories.

Required fields:

- Category name.
- Category type.
- Icon.
- Color.

### FR-04-003: Update Category

Priority: MUST

Users can update their custom categories.

### FR-04-004: Archive Category

Priority: MUST

Categories referenced by existing transactions must not be permanently deleted.

Archived categories remain available for historical reporting.

### FR-04-005: Category Type Validation

Priority: MUST

Income categories may only be assigned to income transactions.

Expense categories may only be assigned to expense transactions.

Transfers do not require income or expense categories.

---

## FR-05: Transaction Management

This is the most important module in Finora.

### FR-05-001: Create Income Transaction

Priority: MUST

Users can record income.

Required fields:

- Account.
- Category.
- Amount.
- Transaction date.
- Description (optional).

### FR-05-002: Create Expense Transaction

Priority: MUST

Users can record expenses.

Required fields:

- Account.
- Category.
- Amount.
- Transaction date.
- Description (optional).

### FR-05-003: Create Transfer

Priority: MUST

Users can transfer money between their accounts.

Required fields:

- Source account.
- Destination account.
- Amount.
- Transaction date.
- Description (optional).

Validation:

- Source and destination must be different accounts.
- Both accounts must belong to the authenticated user.
- Both accounts must be active.
- Amount must be greater than zero.
- Source account must have sufficient funds unless overdrafts are explicitly enabled.
- Currency conversion must be supported when account currencies differ.

### FR-05-004: Update Transaction

Priority: MUST

Users can update their transactions.

The system must recalculate affected account balances and financial reports.

### FR-05-005: Delete Transaction

Priority: MUST

Users can remove incorrect transactions.

Deletion must reverse the financial effect of the original transaction.

Financial history must remain auditable.

### FR-05-006: Transaction History

Priority: MUST

Users can view transaction history with:

- Transaction date.
- Description.
- Category.
- Account.
- Transaction type.
- Amount.
- Currency.

### FR-05-007: Search and Filtering

Priority: MUST

Users can filter transactions by:

- Date range.
- Account.
- Category.
- Transaction type.
- Minimum amount.
- Maximum amount.
- Keyword.

### FR-05-008: Pagination and Sorting

Priority: MUST

Transaction history must support pagination and sorting.

Default sorting: transaction date descending, then creation timestamp descending.

### FR-05-009: Receipt Attachments

Priority: SHOULD

Users can upload receipt images or documents associated with transactions.

File access must be restricted to the owner.

---

## FR-06: Budget Management

### FR-06-001: Create Budget

Priority: MUST

Users can create budgets.

Required fields:

- Budget name.
- Budget amount.
- Budget period.
- Start date.
- End date.

Supported periods:

- WEEKLY.
- MONTHLY.
- YEARLY.
- CUSTOM.

### FR-06-002: Category Budget

Priority: MUST

Users can allocate budget limits to individual expense categories.

### FR-06-003: Budget Progress

Priority: MUST

The system shall calculate:

- Budget amount.
- Total spending.
- Remaining budget.
- Spending percentage.

Formula:

Remaining = Budget Amount - Total Spending.

Usage Percentage = Total Spending / Budget Amount × 100.

### FR-06-004: Budget Alerts

Priority: SHOULD

The system shall generate notifications when spending reaches:

- 80% of the budget.
- 100% of the budget.

Notifications should be generated only once per threshold crossing for each budget period.

### FR-06-005: Budget History

Priority: MUST

Users can review historical budget performance.

---

## FR-07: Savings Goals

### FR-07-001: Create Savings Goal

Priority: MUST

Users can create savings goals.

Required fields:

- Goal name.
- Target amount.
- Currency.
- Deadline (optional).
- Description (optional).

### FR-07-002: Add Contribution

Priority: MUST

Users can add contributions toward savings goals.

Required fields:

- Source account.
- Contribution amount.
- Contribution date.

### FR-07-003: Track Progress

Priority: MUST

The system shall calculate:

Remaining Amount = Target Amount - Total Contributions.

Progress = Total Contributions / Target Amount × 100.

Progress must not exceed 100% in the displayed completion indicator.

### FR-07-004: Goal Completion

Priority: MUST

The system shall mark a goal as completed when the total contributions reach or exceed the target.

### FR-07-005: Savings History

Priority: MUST

Users can view their contribution history.

Important: A savings contribution is a financial allocation, not new income. It must not incorrectly inflate income or reduce net worth twice.

---

## FR-08: Recurring Transactions

### FR-08-001: Create Recurring Rule

Priority: MUST

Users can configure recurring financial transactions.

Supported frequencies:

- DAILY.
- WEEKLY.
- MONTHLY.
- YEARLY.

### FR-08-002: Automatic Generation

Priority: MUST

The system shall automatically generate transactions based on active recurring rules.

Examples:

- Monthly salary.
- House rent.
- Electricity bill.
- Internet subscription.

### FR-08-003: Pause and Resume

Priority: MUST

Users can pause or resume recurring rules.

### FR-08-004: Recurring History

Priority: MUST

Users can view all executions generated from a recurring rule.

### FR-08-005: Duplicate Prevention

Priority: MUST

A recurring rule must not generate multiple transactions for the same scheduled occurrence.

### FR-08-006: Failed Execution

Priority: SHOULD

Failed executions must be logged and eligible for controlled retry.

---

## FR-09: Dashboard and Analytics

### FR-09-001: Financial Summary

Priority: MUST

The dashboard shall display:

- Total account balance.
- Monthly income.
- Monthly expenses.
- Monthly net cash flow.
- Active budgets.
- Active savings goals.

### FR-09-002: Income and Expense Chart

Priority: MUST

The dashboard shall display income and expenses over time.

### FR-09-003: Expense Breakdown

Priority: MUST

The dashboard shall show expenses grouped by category.

### FR-09-004: Recent Transactions

Priority: MUST

The dashboard shall display recent transactions.

### FR-09-005: Period Comparison

Priority: SHOULD

Users can compare current and previous periods.

### FR-09-006: Currency Conversion

Priority: MUST

Financial summaries shall use the user's base currency.

The exchange rate used for historical reporting must be traceable.

---

## FR-10: Financial Reports

### FR-10-001: Monthly Report

Priority: MUST

The system shall generate monthly financial summaries.

### FR-10-002: Income Report

Priority: MUST

Users can view income grouped by category and period.

### FR-10-003: Expense Report

Priority: MUST

Users can view expenses grouped by category and period.

### FR-10-004: Cash Flow Report

Priority: MUST

The system shall show money entering and leaving financial accounts.

Transfers must not be counted as income or expenses.

### FR-10-005: Export Reports

Priority: SHOULD

Users can export reports to CSV and PDF.

---

## FR-11: Notifications

### FR-11-001: Budget Notifications

Priority: SHOULD

Notify users when budgets reach configured thresholds.

### FR-11-002: Recurring Reminders

Priority: SHOULD

Notify users before upcoming recurring transactions when reminders are enabled.

### FR-11-003: Savings Notifications

Priority: COULD

Notify users when savings goals are achieved.

### FR-11-004: Notification Management

Priority: MUST

Users can:

- View notifications.
- Mark notifications as read.
- Mark all notifications as read.
- Configure notification preferences.

---

## FR-12: Data Export and Privacy

### FR-12-001: Export Personal Data

Priority: SHOULD

Users can export their personal financial records.

### FR-12-002: Account Ownership

Priority: MUST

Users cannot access, update, or delete resources owned by another user.

### FR-12-003: Account Deactivation

Priority: SHOULD

Users can request account deactivation.

### FR-12-004: Data Retention

Priority: MUST

The application must retain financial records according to its documented retention policy.

---

# 5. Non-Functional Requirements

## NFR-01: Performance

- Standard API requests should complete within 500 ms at the 95th percentile under the defined MVP test load.
- Dashboard requests should complete within 1 second at the 95th percentile.
- Transaction history must support pagination.
- Expensive reports must use optimized database queries.
- The application must avoid N+1 database query problems.

## NFR-02: Security

- Passwords must be hashed using Argon2id or BCrypt.
- Authentication must use securely managed tokens.
- All production traffic must use HTTPS.
- APIs must validate authenticated ownership.
- Inputs must be validated on the backend.
- Sensitive configuration must be stored in environment variables or a secret manager.
- Protection against SQL injection, XSS, and CSRF must be implemented where applicable.
- Rate limiting must protect authentication endpoints.
- File uploads must validate file type, size, and ownership.

## NFR-03: Data Integrity

- Monetary calculations must use BigDecimal.
- Database monetary fields must use NUMERIC.
- Financial operations must be transactional.
- Transfers must be atomic.
- Duplicate recurring transactions must be prevented.
- Financial history must be auditable.
- Exchange rates must be preserved for historical transactions.

## NFR-04: Reliability

- Failed financial operations must not leave partially updated data.
- Scheduled jobs must support retry and duplicate prevention.
- Database backups must be configured.
- Application errors must be logged.
- Background job execution must be observable.

## NFR-05: Maintainability

- Backend modules must follow clear domain boundaries.
- Frontend components must be reusable.
- Business logic must be separated from controllers.
- APIs must be documented.
- Database changes must use Flyway migrations.
- Code must follow consistent naming conventions.

## NFR-06: Scalability

- Application components should be stateless where practical.
- Database connections must use connection pooling.
- Redis caching may be used for frequently accessed summaries.
- Reporting queries should remain efficient as transaction volume grows.
- The modular monolith should allow future module extraction if justified.

## NFR-07: Usability

- The application must support responsive layouts.
- Common transaction operations should be easy to complete.
- Financial values must display currency symbols and formatting.
- Empty states and validation errors must be understandable.
- Charts must include meaningful labels and legends.

## NFR-08: Compatibility

- Support current versions of Chrome, Safari, Firefox, and Edge.
- Support desktop, tablet, and mobile screen sizes.

---

# 6. User Stories and Acceptance Criteria

## US-01: User Registration

**As a** new user,

**I want** to create a Finora account,

**So that** I can manage my personal finances.

Acceptance criteria:

- Given a valid registration form, when I submit it, then an account is created.
- Given an existing email, when I register again, then the system rejects the request.
- Given an invalid password, when I submit the form, then validation errors are displayed.

## US-02: Create Financial Account

**As a** user,

**I want** to create multiple financial accounts,

**So that** I can manage money across different wallets and banks.

Acceptance criteria:

- I can select an account type.
- I can select an account currency.
- I can define an opening balance.
- The account appears in my account list.
- Its initial balance is calculated correctly.

## US-03: Record Income

**As a** user,

**I want** to record income,

**So that** my financial balance reflects incoming money.

Acceptance criteria:

- I can select an account and income category.
- The amount must be greater than zero.
- The account balance increases by the recorded amount.
- The income appears in transaction history.

## US-04: Record Expense

**As a** user,

**I want** to record expenses,

**So that** I can track where my money goes.

Acceptance criteria:

- I can select an account and expense category.
- The account balance decreases.
- The expense is included in the correct reporting period.
- Expenses are grouped by category in reports.

## US-05: Transfer Money

**As a** user,

**I want** to transfer money between accounts,

**So that** I can manage funds across my wallets and banks.

Acceptance criteria:

- Source and destination accounts must be different.
- Both accounts must belong to me.
- Both account balances must be updated correctly.
- The transfer must not count as income or expense.
- If processing fails, no partial transfer is recorded.

## US-06: Create Budget

**As a** user,

**I want** to define monthly spending limits,

**So that** I can control my expenses.

Acceptance criteria:

- I can create a monthly budget.
- I can assign category limits.
- Spending is calculated from qualifying expense transactions.
- The remaining budget updates when transactions change.

## US-07: Track Savings Goals

**As a** user,

**I want** to create savings goals,

**So that** I can track progress toward financial targets.

Acceptance criteria:

- I can define a target amount.
- I can add contributions.
- Progress updates correctly.
- Completed goals are marked as completed.

## US-08: Configure Recurring Transactions

**As a** user,

**I want** to schedule recurring transactions,

**So that** I don't need to manually record the same financial activity repeatedly.

Acceptance criteria:

- I can configure a recurring frequency.
- Scheduled transactions are generated automatically.
- A scheduled occurrence cannot be duplicated.
- I can pause or resume the recurring rule.

## US-09: View Financial Dashboard

**As a** user,

**I want** to view a financial dashboard,

**So that** I can understand my financial situation quickly.

Acceptance criteria:

- The dashboard shows account balances.
- It shows monthly income and expenses.
- It displays category-based expense analysis.
- It displays recent transactions.
- All totals use the selected reporting currency.

## US-10: View Financial Reports

**As a** user,

**I want** to view financial reports,

**So that** I can understand my financial performance over time.

Acceptance criteria:

- I can select a reporting period.
- I can view income and expenses.
- I can view expense categories.
- Transfers are excluded from income and expense totals.
- Reports reflect transaction updates and deletions.

## US-11: Receive Budget Alerts

**As a** user,

**I want** to receive budget alerts,

**So that** I know when I am approaching my spending limit.

Acceptance criteria:

- An alert is generated at 80% usage.
- Another alert is generated at 100% usage.
- Repeated calculations do not create duplicate alerts for the same threshold crossing.

## US-12: Export Financial Data

**As a** user,

**I want** to export my financial information,

**So that** I can keep a personal copy of my records.

Acceptance criteria:

- I can select a date range.
- The export includes only my records.
- The generated file uses the correct currency and date formatting.

---

# 7. Use Cases

## UC-01: Register Account

**Actor:** Guest User

**Precondition:** User does not already have an account with the email address.

**Main flow:**

1. User opens the registration page.
2. System displays registration form.
3. User enters name, email, and password.
4. User submits the form.
5. System validates input.
6. System checks email uniqueness.
7. System hashes the password.
8. System creates the user.
9. System initializes default preferences and categories.
10. System confirms successful registration.

**Alternative flows:**

- A1: Email already exists → Reject registration.
- A2: Invalid input → Return validation errors.
- A3: Database failure → Roll back registration.

**Postcondition:** User account is created successfully.

## UC-02: Record Expense

**Actor:** Authenticated User

**Precondition:**

- User is authenticated.
- Account is active.
- Expense category is available.

**Main flow:**

1. User opens the transaction form.
2. User selects EXPENSE.
3. User selects an account.
4. User selects a category.
5. User enters amount and transaction date.
6. User submits.
7. System validates account ownership.
8. System validates category type.
9. System validates amount and account funds.
10. System saves the transaction.
11. System updates the account balance projection, if maintained.
12. System updates relevant financial summaries.
13. System returns success.

**Alternative flows:**

- A1: Insufficient funds → Reject transaction if overdraft is disabled.
- A2: Invalid category → Reject transaction.
- A3: Account belongs to another user → Deny access.
- A4: Persistence failure → Roll back operation.

**Postcondition:** Expense is recorded and reflected in financial calculations.

## UC-03: Transfer Between Accounts

**Actor:** Authenticated User

**Precondition:**

- User has at least two active accounts.

**Main flow:**

1. User opens transfer form.
2. User selects source account.
3. User selects destination account.
4. User enters amount.
5. User submits.
6. System validates ownership and account status.
7. System validates source balance.
8. System determines whether currency conversion is required.
9. System calculates the exchange amount.
10. System creates the transfer record.
11. System records the corresponding financial entries.
12. System commits the transaction.
13. System returns success.

**Alternative flows:**

- A1: Same source and destination → Reject.
- A2: Insufficient funds → Reject.
- A3: Invalid exchange rate → Reject.
- A4: Database failure → Roll back all changes.

**Postcondition:** Money is moved between accounts without affecting total income or expenses.

## UC-04: Create Budget

**Actor:** Authenticated User

**Main flow:**

1. User opens budget management.
2. User creates a budget.
3. User selects period.
4. User sets total amount.
5. User assigns category limits.
6. System validates the configuration.
7. System saves the budget.
8. System calculates initial spending.
9. System displays budget progress.

**Postcondition:** Budget is available for monitoring.

## UC-05: Add Savings Contribution

**Actor:** Authenticated User

**Main flow:**

1. User selects a savings goal.
2. User selects a funding account.
3. User enters contribution amount.
4. System validates ownership and account balance.
5. System records the contribution.
6. System records the corresponding money movement.
7. System updates savings progress.
8. System marks the goal completed if the target is reached.

**Postcondition:** Contribution is recorded without double-counting income.

## UC-06: Execute Recurring Transaction

**Actor:** System Scheduler

**Precondition:** Recurring rule is active and its next execution date is due.

**Main flow:**

1. Scheduler identifies due recurring rules.
2. System acquires a processing lock or uses an equivalent concurrency-safe mechanism.
3. System checks whether the occurrence has already been processed.
4. System validates the associated account.
5. System creates the financial transaction.
6. System creates an execution history record.
7. System advances the next execution date.
8. System commits the operation.

**Alternative flows:**

- A1: Occurrence already processed → Skip.
- A2: Account archived → Record failure.
- A3: Insufficient funds → Record failure according to recurring transaction policy.
- A4: Processing error → Roll back and allow controlled retry.

**Postcondition:** The scheduled occurrence is processed exactly once from the business perspective.

---

# 8. Business Rules

Business rules define the constraints and calculations that govern Finora.

## BR-01: Financial Account Ownership

Every financial account must belong to exactly one user.

Users cannot create transactions using accounts they do not own.

## BR-02: Positive Transaction Amount

All transaction amounts must be greater than zero.

Negative values must not be used to represent expenses or transfers.

Transaction type determines the financial direction.

## BR-03: Transaction Types

Supported transaction types:

- INCOME
- EXPENSE
- TRANSFER

Income increases an asset account.

Expense decreases an asset account.

Transfer moves money between accounts.

## BR-04: Account Balance

For normal asset accounts:

Balance = Opening Balance + Income - Expense + Transfer In - Transfer Out.

Credit card accounts must use a liability-aware balance convention.

## BR-05: Transfer Integrity

A transfer must be processed atomically.

Either every financial entry is recorded or none is recorded.

Transfers must not affect income and expense reports.

## BR-06: Account Currency

Each account has one currency.

Changing account currency is prohibited after financial activity exists.

Currency conversion requires an explicit exchange rate.

## BR-07: Historical Exchange Rates

The exchange rate used in a financial transaction must be preserved.

Historical reports must not silently change because an external exchange rate changes.

## BR-08: Transaction Date

Users may record historical transactions.

The transaction date determines the reporting period.

Creation timestamp determines when the record was entered into Finora.

## BR-09: Category Validation

Income transactions require income categories.

Expense transactions require expense categories.

Transfers do not require categories.

## BR-10: Account Archiving

An account with existing financial records may be archived but not permanently deleted.

Archived accounts remain available for historical reporting.

## BR-11: Budget Calculation

Only qualifying expense transactions contribute to expense budgets.

Income and transfers are excluded.

A transaction contributes to a budget when its transaction date falls within the budget period and its category is included.

## BR-12: Budget Threshold

Budget alert thresholds are initially 80% and 100%.

The system must avoid generating duplicate alerts for the same budget period and threshold.

## BR-13: Savings Contribution

A savings contribution must reference a valid funding account.

A contribution is an allocation of existing funds, not new income.

It must not be counted twice in net worth or cash flow.

## BR-14: Savings Goal Completion

A savings goal is completed when total valid contributions are greater than or equal to its target amount.

## BR-15: Recurring Transaction Idempotency

A recurring rule can have only one successful execution per scheduled occurrence.

A database uniqueness constraint must enforce this rule.

## BR-16: Recurring Date Calculation

Monthly recurring transactions must handle shorter months consistently.

For example, a recurring transaction scheduled on the 31st should execute on the last valid day of shorter months, while retaining the original intended day for future months.

## BR-17: Transaction Deletion

Deleting a transaction must reverse its financial effect.

Transactions that have been deleted must not contribute to active financial reports.

The audit history must preserve the original action.

## BR-18: Financial Precision

Monetary calculations must use decimal arithmetic.

Floating-point arithmetic must not be used for money.

The supported decimal precision must respect the currency and application calculation rules.

## BR-19: User Data Isolation

Every financial resource must be scoped to its owner.

The system must validate ownership in backend business operations, not merely hide resources in the frontend.

## BR-20: Base Currency

Each user has one reporting currency.

Account currencies may differ from the base currency.

All converted reporting values must use documented exchange-rate and rounding rules.

## BR-21: Concurrent Updates

Concurrent financial updates must not result in incorrect balances or lost updates.

The system must use suitable transaction isolation, locking, or version checks.

## BR-22: Auditability

Important financial actions must be traceable, including:

- Transaction creation.
- Transaction modification.
- Transaction deletion.
- Account transfers.
- Savings contributions.
- Recurring executions.

---

# 9. Financial Data and Calculation Standards

This section is especially important because incorrect calculations would make Finora unreliable.

## 9.1 Monetary Representation

Backend:

- Java BigDecimal.

Database:

- PostgreSQL NUMERIC.

API:

- Decimal values represented as strings where precision preservation is required.

Example:

`"amount": "125.50"`

## 9.2 Currency Precision

Use ISO 4217 currency metadata.

Examples:

| Currency | Minor-unit digits |
| -------- | ----------------: |
| USD      |                 2 |
| KHR      |                 2 |
| THB      |                 2 |
| EUR      |                 2 |
| JPY      |                 0 |

Do not hardcode two decimal places for every currency.

## 9.3 Rounding

Define one consistent rounding policy.

Recommended initial policy:

- Monetary display: currency-specific decimal digits.
- Currency conversion: retain sufficient intermediate precision.
- Final converted amount: round using HALF_UP to the target currency's supported precision.
- Never repeatedly round intermediate calculations unnecessarily.

## 9.4 Financial Summary Definitions

Income = Sum of valid income transactions.

Expenses = Sum of valid expense transactions.

Net Cash Flow = Income - Expenses.

Account Balance = Opening Balance + Financial Entries.

Savings Contributions = Sum of valid savings contributions.

Transfers are excluded from income and expense calculations.

For cross-currency reporting, convert transaction amounts into the reporting currency using their stored exchange rates.

---

# 10. System Workflows

## 10.1 First-Time User Onboarding

1. User registers.
2. User verifies email when email verification is enabled.
3. User completes profile.
4. User selects base currency.
5. System initializes default categories.
6. User creates their first financial account.
7. User enters opening balance.
8. User arrives at the dashboard.

## 10.2 Record Financial Activity

1. User selects transaction type.
2. User selects account.
3. User enters transaction information.
4. System validates business rules.
5. System saves financial records.
6. System updates relevant balance projections.
7. System refreshes dashboard information.

## 10.3 Monthly Financial Review

1. User opens dashboard.
2. System calculates current monthly income.
3. System calculates current monthly expenses.
4. System calculates net cash flow.
5. System aggregates category spending.
6. System calculates budget utilization.
7. System displays savings progress.

---

# 11. Assumptions and Constraints

## 11.1 Assumptions

1. Each registered user initially manages their own personal financial records.
2. Finora does not directly connect to bank accounts in MVP 1.0.
3. Users manually record financial activities.
4. Users provide accurate transaction information.
5. Exchange rates are supplied by a configured provider or manually entered.
6. Financial reports are generated from recorded transactions.
7. The initial release supports web browsers.

## 11.2 Technical Constraints
Use recommended free/open-source technology.

---

# 12. Risks and Mitigation

| Risk                             | Impact   | Mitigation                            |
| -------------------------------- | -------- | ------------------------------------- |
| Incorrect balance calculation    | Critical | Automated financial calculation tests |
| Duplicate recurring transactions | High     | Idempotency and unique constraints    |
| Cross-user data access           | Critical | Ownership checks and isolation tests  |
| Currency conversion errors       | High     | Historical exchange-rate storage      |
| Slow financial reports           | Medium   | Query optimization and indexes        |
| Concurrent transfers             | High     | Atomic transactions and locking       |
| Data loss                        | Critical | Backups and recovery testing          |
| Scope expansion                  | High     | Strict MVP feature prioritization     |

---

# 13. MVP Release Acceptance Criteria

Finora MVP 1.0 is considered ready for release when all mandatory conditions are satisfied.

## Authentication

- [ ] Users can register and log in.
- [ ] Protected endpoints require authentication.
- [ ] Users cannot access another user's information.

## Accounts

- [ ] Users can create multiple accounts.
- [ ] Users can manage different currencies.
- [ ] Account balances are calculated correctly.
- [ ] Archived accounts retain historical information.

## Transactions

- [ ] Users can record income.
- [ ] Users can record expenses.
- [ ] Users can transfer money.
- [ ] Transfers are atomic.
- [ ] Transaction filtering and pagination work.
- [ ] Updating and deleting transactions correctly adjusts financial results.

## Budgets

- [ ] Users can create budgets.
- [ ] Users can configure category limits.
- [ ] Budget progress is accurate.
- [ ] Threshold alerts do not duplicate.

## Savings

- [ ] Users can create savings goals.
- [ ] Users can record contributions.
- [ ] Goal progress is correct.

## Recurring Transactions

- [ ] Users can configure recurring rules.
- [ ] Scheduled transactions execute correctly.
- [ ] Duplicate execution is prevented.

## Reports

- [ ] Dashboard totals are accurate.
- [ ] Income and expenses are grouped correctly.
- [ ] Transfers are excluded from income and expense totals.
- [ ] Currency conversion is traceable.

## Quality and Deployment

- [ ] Critical business logic has automated tests.
- [ ] API documentation is available.
- [ ] Docker deployment works.
- [ ] Production HTTPS is configured.
- [ ] Database backup strategy is configured.

---

# 14. Definition of Done

A feature is considered complete only when:

1. Functional requirements are implemented.
2. Business rules are enforced in the backend.
3. Input validation is implemented.
4. Authorization checks are implemented.
5. Database migrations are included.
6. Unit tests are written.
7. Integration tests are written where applicable.
8. API documentation is updated.
9. Frontend integration is complete.
10. Error handling is implemented.
11. Code is reviewed.
12. No critical or high-severity defects remain.

---

# 15. Future Roadmap

| Version | Planned capabilities                     |
| ------- | ---------------------------------------- |
| 1.0     | Core personal finance management         |
| 1.1     | Advanced reports and CSV/PDF exports     |
| 1.2     | Receipt OCR and document management      |
| 1.3     | AI-powered spending insights             |
| 1.4     | Shared family financial accounts         |
| 2.0     | Bank integrations and mobile application |

---

# 16. Final Product Definition

Finora MVP 1.0 is a personal finance management platform that enables individuals to manage multiple financial accounts, track income and expenses, transfer money, monitor budgets, manage savings goals, automate recurring transactions, and analyze their financial performance.

The application must prioritize:

1. Financial accuracy.
2. Data integrity.
3. User privacy.
4. Reliable business logic.
5. Maintainable architecture.
6. Clear and useful user experience.

**End of Software Requirements Specification — Version 1.0.0**
