export interface AuthUser {
  id: string
  fullName: string
  email: string
  baseCurrencyCode: string
  timezone: string
  preferredLanguage: string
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
