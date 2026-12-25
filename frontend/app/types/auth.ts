export type UserRole = 'USER' | 'ADMIN'
export type UserStatus = 'ACTIVE' | 'PENDING' | 'REJECTED' | 'DEACTIVATED'

export interface AuthUser {
  id: string
  fullName: string
  email: string
  role: UserRole
  baseCurrencyCode: string
  timezone: string
  preferredLanguage: string
}

export interface AdminUserSummary {
  id: string
  fullName: string
  email: string
  role: UserRole
  status: UserStatus
  requestNote: string | null
  baseCurrencyCode: string
  preferredLanguage: string
  timezone: string
  createdAt: string
  deactivatedAt: string | null
}

export interface AdminUsersPage {
  totalUsers: number
  activeUsers: number
  pendingUsers: number
  deactivatedUsers: number
  adminUsers: number
  content: AdminUserSummary[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface AdminInviteSummary {
  id: string
  email: string | null
  role: UserRole
  note: string | null
  status: 'ACTIVE' | 'USED' | 'REVOKED' | 'EXPIRED'
  expiresAt: string
  usedAt: string | null
  revokedAt: string | null
  createdAt: string
}

export interface CreatedInviteResponse {
  inviteToken: string
  invite: AdminInviteSummary
}

export interface InviteValidationResponse {
  valid: boolean
  email: string | null
  role: string | null
  expiresAt: string | null
  message: string
}

export interface UserProfile extends AuthUser {
  defaultAdmin: boolean
  profileImageUrl: string | null
  dateFormat: string
  numberFormat: string
  status: UserStatus
  createdAt: string
}

export interface AuthResponse {
  accessToken: string
  expiresInSeconds: number
  user: AuthUser
}

export interface RegisterResponse {
  status: 'ACTIVE' | 'PENDING'
  message: string
  auth: AuthResponse | null
}

export interface CurrencyOption {
  code: string
  name: string
  symbol: string
  minorUnitDigits: number
}
