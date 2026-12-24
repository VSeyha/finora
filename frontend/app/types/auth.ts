export type UserRole = 'USER' | 'ADMIN'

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
  status: 'ACTIVE' | 'DEACTIVATED'
  baseCurrencyCode: string
  preferredLanguage: string
  timezone: string
  createdAt: string
  deactivatedAt: string | null
}

export interface AdminUsersPage {
  totalUsers: number
  activeUsers: number
  deactivatedUsers: number
  adminUsers: number
  content: AdminUserSummary[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface UserProfile extends AuthUser {
  profileImageUrl: string | null
  dateFormat: string
  numberFormat: string
  status: 'ACTIVE' | 'DEACTIVATED'
  createdAt: string
}

export interface AuthResponse {
  accessToken: string
  expiresInSeconds: number
  user: AuthUser
}

export interface CurrencyOption {
  code: string
  name: string
  symbol: string
  minorUnitDigits: number
}
