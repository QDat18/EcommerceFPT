export type UserRole = 'ADMIN' | 'PRODUCT_OWNER' | 'USER';
export type UserStatus = 'ACTIVE' | 'INACTIVE';

export interface UserDetail {
  id: number;
  username: string;
  role: UserRole;
  status: UserStatus;
  customerId: number | null;
  customerName: string | null;
  customerEmail: string | null;
  customerPhone: string | null;
  managedCategories: string[];
  createdAt: string | null;
}

export interface UpdateUserRolePayload {
  userId: number;
  role: UserRole;
}

export interface UpdateUserStatusPayload {
  userId: number;
  status: UserStatus;
}
