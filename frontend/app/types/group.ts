export type GroupStatus = 'ACTIVE' | 'ARCHIVED'
export type MemberType = 'REGISTERED' | 'GUEST'
export type GroupRole = 'OWNER' | 'ADMIN' | 'MEMBER'
export type MemberStatus = 'INVITED' | 'ACTIVE' | 'REMOVED'
export type SplitType = 'EQUAL' | 'CUSTOM' | 'PERCENTAGE'
export type ExpenseStatus = 'DRAFT' | 'POSTED' | 'CANCELLED'
export type SettlementStatus = 'PENDING_CONFIRMATION' | 'CONFIRMED' | 'REJECTED' | 'CANCELLED'
export type PaymentMethod = 'CASH' | 'BANK_TRANSFER' | 'EWALLET' | 'OTHER'

export interface GroupListItem {
  id: string
  name: string
  description: string | null
  currencyCode: string
  currencySymbol: string
  startDate: string | null
  endDate: string | null
  status: GroupStatus
  myRole: GroupRole
  activeMemberCount: number
  guestCount: number
  expenseCount: number
  totalExpenses: string
  myNetBalance: string
  createdAt: string
}

export interface GroupMemberItem {
  id: string
  userId: string | null
  memberType: MemberType
  displayName: string
  email: string | null
  phone: string | null
  notes: string | null
  role: GroupRole
  status: MemberStatus
  joinedAt: string | null
  claimedAt: string | null
}

export interface GroupInvitationItem {
  id: string
  groupId: string
  groupName: string
  groupCurrencyCode: string
  email: string
  role: GroupRole
  status: 'PENDING' | 'ACCEPTED' | 'REJECTED' | 'CANCELLED' | 'EXPIRED'
  expiresAt: string
  createdAt: string
}

export interface ClaimableGuestItem {
  memberId: string
  groupId: string
  groupName: string
  groupCurrencyCode: string
  displayName: string
  email: string
}

export interface GroupExpenseSplitItem {
  memberId: string
  memberName: string
  memberType: MemberType
  shareAmount: string
  percentage: string | null
}

export interface GroupExpenseItem {
  id: string
  groupId: string
  paidByMemberId: string
  paidByName: string
  description: string
  amount: string
  currencyCode: string
  currencySymbol: string
  splitType: SplitType
  expenseDate: string
  categoryName: string | null
  notes: string | null
  status: ExpenseStatus
  createdBy: string
  createdAt: string
  splits: GroupExpenseSplitItem[]
}

export interface GroupMemberBalanceItem {
  memberId: string
  userId: string | null
  displayName: string
  memberType: MemberType
  role: GroupRole
  status: MemberStatus
  totalPaid: string
  totalShare: string
  confirmedSent: string
  confirmedReceived: string
  netBalance: string
}

export interface SettlementSuggestionItem {
  fromMemberId: string
  fromMemberName: string
  toMemberId: string
  toMemberName: string
  amount: string
  currencySymbol: string
}

export interface GroupSettlementItem {
  id: string
  groupId: string
  fromMemberId: string
  fromMemberName: string
  toMemberId: string
  toMemberName: string
  toMemberIsGuest: boolean
  amount: string
  currencyCode: string
  currencySymbol: string
  paymentDate: string
  paymentMethod: PaymentMethod | null
  referenceNumber: string | null
  notes: string | null
  status: SettlementStatus
  recordedByUserId: string
  confirmedByUserId: string | null
  confirmedAt: string | null
  canConfirm: boolean
  canReject: boolean
  canCancel: boolean
  createdAt: string
}

export interface GroupDetailResponse {
  id: string
  name: string
  description: string | null
  currencyCode: string
  currencySymbol: string
  startDate: string | null
  endDate: string | null
  status: GroupStatus
  myRole: GroupRole
  myMemberId: string
  shareToken: string | null
  activeMemberCount: number
  guestCount: number
  expenseCount: number
  totalExpenses: string
  totalOutstandingDebt: string
  members: GroupMemberItem[]
  invitations: GroupInvitationItem[]
  balances: GroupMemberBalanceItem[]
  suggestions: SettlementSuggestionItem[]
  expenses: GroupExpenseItem[]
  settlements: GroupSettlementItem[]
}

export interface PersonalGroupSummary {
  baseCurrencyCode: string
  baseCurrencySymbol: string
  activeGroupsCount: number
  pendingInvitationsCount: number
  pendingConfirmationsCount: number
  totalReceivableInBase: string
  totalPayableInBase: string
  netGroupPositionInBase: string
}

export interface PublicGroupShareResponse {
  name: string
  description: string | null
  currencyCode: string
  currencySymbol: string
  startDate: string | null
  endDate: string | null
  status: GroupStatus
  activeMemberCount: number
  guestCount: number
  expenseCount: number
  totalExpenses: string
  totalOutstandingDebt: string
  balances: Array<{
    displayName: string
    memberType: MemberType
    totalPaid: string
    totalShare: string
    confirmedSent: string
    confirmedReceived: string
    netBalance: string
  }>
  suggestions: Array<{
    fromMemberName: string
    toMemberName: string
    amount: string
    currencySymbol: string
  }>
  expenses: Array<{
    description: string
    paidByName: string
    amount: string
    currencySymbol: string
    splitType: SplitType
    expenseDate: string
    categoryName: string | null
    notes: string | null
    status: ExpenseStatus
    splits: Array<{
      memberName: string
      memberType: MemberType
      shareAmount: string
      percentage: string | null
    }>
  }>
  settlements: Array<{
    fromMemberName: string
    toMemberName: string
    amount: string
    currencySymbol: string
    paymentDate: string
    paymentMethod: PaymentMethod | null
    status: SettlementStatus
  }>
}
