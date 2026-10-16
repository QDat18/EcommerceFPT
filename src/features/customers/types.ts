import type { Order } from '@/features/orders/types';

export interface Customer {
  id: number;
  name: string;
  email: string;
  phone: string | null;
  status: 'ACTIVE' | 'INACTIVE';
  userId: number | null;
  createdAt: string;
  updatedAt: string;
}

export interface CreateCustomerInput {
  name: string;
  email: string;
  phone?: string | null;
}

export interface UpdateCustomerInput {
  name: string;
  phone?: string | null;
  status?: 'ACTIVE' | 'INACTIVE';
}

export interface CustomerFilters {
  page: number;
  size: number;
  sort?: string;
  keyword?: string;
  status?: string;
}

export type { Order };
