import { apiClient } from '@/lib/api-client';
import type { Page } from '@/lib/types';
import type {
  Customer,
  CreateCustomerInput,
  UpdateCustomerInput,
  CustomerFilters,
  Order,
} from './types';

export const customerApi = {
  list: async (params: CustomerFilters, signal?: AbortSignal) => {
    const res = await apiClient.get<Page<Customer>>('/api/customers', {
      params: {
        page: params.page,
        size: params.size,
        sort: params.sort,
      },
      signal,
    });
    return res.data;
  },

  getById: async (id: number, signal?: AbortSignal) => {
    const res = await apiClient.get<Customer>(`/api/customers/${id}`, { signal });
    return res.data;
  },

  create: async (data: CreateCustomerInput) => {
    const res = await apiClient.post<Customer>('/api/customers', data);
    return res.data;
  },

  createWithAccount: async (data: {
    username: string;
    password: string;
    name: string;
    email: string;
    phone: string;
  }) => {
    const res = await apiClient.post<string>('/api/auth/register', {
      username: data.username.trim(),
      password: data.password,
      fullName: data.name.trim(),
      email: data.email.trim(),
      phone: data.phone.trim(),
    });
    return res.data;
  },

  update: async (id: number, data: UpdateCustomerInput) => {
    const res = await apiClient.put<Customer>(`/api/customers/${id}`, data);
    return res.data;
  },

  delete: async (id: number) => {
    await apiClient.delete(`/api/customers/${id}`);
  },

  orders: async (
    customerId: number,
    params?: { page?: number; size?: number; status?: string },
    signal?: AbortSignal
  ) => {
    const res = await apiClient.get<Page<Order>>(`/api/customers/${customerId}/orders`, {
      params: {
        page: params?.page ?? 0,
        size: params?.size ?? 10,
        status: params?.status || undefined,
        sort: 'id,desc',
      },
      signal,
    });
    return res.data;
  },
};
