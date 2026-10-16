export type Role = 'USER' | 'ADMIN' | 'PRODUCT_OWNER';
export interface AuthUser { userId: number; customerId: number | null; username: string; role: Role; fullName: string; email: string | null; phone: string | null; status: string; }
export interface AuthSession { user: AuthUser | null; }
export interface TokenResponse extends AuthUser { accessToken: string; refreshToken: string; tokenType: string; }
