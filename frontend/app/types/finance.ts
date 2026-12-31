export type AccountType = 'CASH' | 'BANK' | 'EWALLET' | 'CREDIT_CARD'
export type CategoryType = 'INCOME' | 'EXPENSE'

export interface AccountItem {
  id: string
  name: string
  type: AccountType
  liability: boolean
  currencyCode: string
  currencySymbol: string
  openingBalance: string
  currentBalance: string
  baseCurrencyCode: string
  currentBalanceInBase: string
  allowOverdraft: boolean
  creditLimit: string | null
  archived: boolean
  archivedAt: string | null
  createdAt: string
}

export interface AccountsOverview {
  baseCurrencyCode: string
  baseCurrencySymbol: string
  totalAssets: string
  totalLiabilities: string
  netWorth: string
  accounts: AccountItem[]
}

export interface CategoryItem {
  id: string
  name: string
  type: CategoryType
  icon: string
  color: string
  defaultCategory: boolean
  archived: boolean
}

export type TransactionType = 'INCOME' | 'EXPENSE' | 'TRANSFER_OUT' | 'TRANSFER_IN' | 'SAVINGS_CONTRIBUTION'

export interface TransactionItem {
  id: string
  type: TransactionType
  accountId: string
  accountName: string
  categoryId: string | null
  categoryName: string | null
  categoryColor: string | null
  transferId: string | null
  amount: string
  currencyCode: string
  currencySymbol: string
  baseAmount: string
  baseCurrencyCode: string
  exchangeRateToBase: string
  transactionDate: string
  description: string | null
  createdAt: string
}

export interface PageResponse<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export type BudgetPeriodType = 'WEEKLY' | 'MONTHLY' | 'YEARLY' | 'CUSTOM'

export interface BudgetCategoryProgress {
  budgetCategoryId: string
  categoryId: string
  categoryName: string
  categoryColor: string
  allocatedAmount: string
  spentAmount: string
  remainingAmount: string
  usagePercent: string
}

export interface BudgetItem {
  id: string
  name: string
  periodType: BudgetPeriodType
  startDate: string
  endDate: string
  currencyCode: string
  currencySymbol: string
  totalAmount: string
  totalSpent: string
  remainingAmount: string
  usagePercent: string
  archived: boolean
  categories: BudgetCategoryProgress[]
}

export type SavingsGoalStatus = 'ACTIVE' | 'COMPLETED' | 'CANCELLED'

export interface SavingsContributionItem {
  id: string
  sourceAccountId: string
  sourceAccountName: string
  amount: string
  sourceCurrencyCode: string
  convertedAmount: string
  goalCurrencyCode: string
  exchangeRate: string
  contributionDate: string
  note: string | null
  createdAt: string
}

export interface SavingsGoalItem {
  id: string
  name: string
  currencyCode: string
  currencySymbol: string
  targetAmount: string
  currentAmount: string
  remainingAmount: string
  progressPercent: string
  deadline: string | null
  description: string | null
  status: SavingsGoalStatus
  completedAt: string | null
  contributions: SavingsContributionItem[]
}

export interface NotificationItem {
  id: string
  type: string
  title: string
  message: string
  referenceType: string | null
  referenceId: string | null
  read: boolean
  readAt: string | null
  createdAt: string
}

export interface NotificationsPage {
  content: NotificationItem[]
  unreadCount: number
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface NotificationPreferences {
  budgetAlertsEnabled: boolean
  recurringRemindersEnabled: boolean
  savingsAlertsEnabled: boolean
  emailNotificationsEnabled: boolean
}

export type RecurringFrequency = 'DAILY' | 'WEEKLY' | 'MONTHLY' | 'YEARLY'
export type RecurringRuleType = 'INCOME' | 'EXPENSE' | 'TRANSFER'
export type RecurringRuleStatus = 'ACTIVE' | 'PAUSED' | 'COMPLETED'

export interface RecurringRuleItem {
  id: string
  type: RecurringRuleType
  accountId: string
  accountName: string
  destinationAccountId: string | null
  destinationAccountName: string | null
  categoryId: string | null
  categoryName: string | null
  amount: string
  currencyCode: string
  currencySymbol: string
  description: string | null
  frequency: RecurringFrequency
  anchorDay: number | null
  startDate: string
  endDate: string | null
  nextExecutionDate: string
  status: RecurringRuleStatus
  reminderDaysBefore: number
  createdAt: string
}

export interface RecurringExecutionItem {
  id: string
  recurringRuleId: string
  scheduledDate: string
  status: 'SUCCESS' | 'FAILED'
  errorMessage: string | null
  retryCount: number
  executedAt: string
}

export interface CategoryBreakdownItem {
  categoryId: string | null
  categoryName: string
  categoryColor: string
  amount: string
  percentage: string
  transactionCount: number
}

export interface MonthlySeriesPoint {
  month: string
  label: string
  income: string
  expenses: string
  netCashFlow: string
}

export interface DashboardSummary {
  baseCurrencyCode: string
  baseCurrencySymbol: string
  currentMonth: string
  netWorth: string
  totalAssets: string
  totalLiabilities: string
  monthlyIncome: string
  monthlyExpenses: string
  monthlyNetCashFlow: string
  savingsRatePercent: string
  incomeChangePercent: string
  expenseChangePercent: string
  trend: MonthlySeriesPoint[]
  expenseBreakdown: CategoryBreakdownItem[]
  accounts: AccountItem[]
  activeBudgets: BudgetItem[]
  activeSavingsGoals: SavingsGoalItem[]
  recentTransactions: TransactionItem[]
}

export type ExpensePeriod = 'DAY' | 'WEEK' | 'MONTH' | 'YEAR'

export interface DashboardExpenseSummary {
  period: ExpensePeriod
  fromDate: string
  toDate: string
  baseCurrencyCode: string
  baseCurrencySymbol: string
  totalExpenses: string
  previousTotalExpenses: string
  expenseChangePercent: string
  transactionCount: number
  expenseBreakdown: CategoryBreakdownItem[]
}

export interface CategoryReport {
  reportType: string
  fromDate: string
  toDate: string
  baseCurrencyCode: string
  baseCurrencySymbol: string
  totalAmount: string
  categories: CategoryBreakdownItem[]
}

export interface CashFlowReport {
  fromDate: string
  toDate: string
  baseCurrencyCode: string
  baseCurrencySymbol: string
  totalInflow: string
  totalOutflow: string
  netCashFlow: string
  periods: MonthlySeriesPoint[]
}
