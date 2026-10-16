'use client';

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useSession } from '@/features/auth/hooks';
import { customerApi } from './api';
import type {
  Customer,
  CreateCustomerInput,
  CustomerFilters,
  UpdateCustomerInput,
} from './types';

export function useCustomerList(params: CustomerFilters) {
  const { user } = useSession();
  const isAdminOrPO = user?.role === 'ADMIN' || user?.role === 'PRODUCT_OWNER';

  return useQuery({
    queryKey: ['customers', params, user?.userId],
    queryFn: ({ signal }) => customerApi.list(params, signal),
    enabled: Boolean(isAdminOrPO),
    retry: false,
  });
}

export function useCustomerDetail(id?: number) {
  const { user } = useSession();

  return useQuery({
    queryKey: ['customer', id],
    queryFn: ({ signal }) => (id ? customerApi.getById(id, signal) : Promise.reject(new Error('Missing id'))),
    enabled: Boolean(id && user),
    retry: false,
  });
}

export function useCustomerOrders(
  customerId?: number,
  params?: { page?: number; size?: number; status?: string }
) {
  const { user } = useSession();

  return useQuery({
    queryKey: ['customer-orders', customerId, params],
    queryFn: ({ signal }) =>
      customerId
        ? customerApi.orders(customerId, params, signal)
        : Promise.reject(new Error('Missing customerId')),
    enabled: Boolean(customerId && (user?.role === 'ADMIN' || user?.role === 'PRODUCT_OWNER')),
    retry: false,
  });
}

function useCustomerRefresh() {
  const client = useQueryClient();
  return () =>
    Promise.all([
      client.invalidateQueries({ queryKey: ['customers'] }),
      client.invalidateQueries({ queryKey: ['customer'] }),
      client.invalidateQueries({ queryKey: ['orders'] }),
    ]);
}

export type CreateCustomerPayload =
  | ({ createAccount?: false } & CreateCustomerInput)
  | {
      createAccount: true;
      username: string;
      password: string;
      name: string;
      email: string;
      phone: string;
    };

export function useCreateCustomer() {
  const refresh = useCustomerRefresh();
  return useMutation<Customer | string, Error, CreateCustomerPayload>({
    mutationFn: (data: CreateCustomerPayload) => {
      if (data.createAccount) {
        return customerApi.createWithAccount({
          username: data.username,
          password: data.password,
          name: data.name,
          email: data.email,
          phone: data.phone,
        });
      }
      return customerApi.create({
        name: data.name,
        email: data.email,
        phone: data.phone,
      });
    },
    onSettled: refresh,
    retry: false,
  });
}

export function useCreateCustomerWithAccount() {
  const refresh = useCustomerRefresh();
  return useMutation({
    mutationFn: (data: {
      username: string;
      password: string;
      name: string;
      email: string;
      phone: string;
    }) => customerApi.createWithAccount(data),
    onSettled: refresh,
    retry: false,
  });
}

export function useUpdateCustomer() {
  const refresh = useCustomerRefresh();
  return useMutation({
    mutationFn: ({ id, data }: { id: number; data: UpdateCustomerInput }) =>
      customerApi.update(id, data),
    onSettled: refresh,
    retry: false,
  });
}

export function useDeleteCustomer() {
  const refresh = useCustomerRefresh();
  return useMutation({
    mutationFn: (id: number) => customerApi.delete(id),
    onSettled: refresh,
    retry: false,
  });
}
