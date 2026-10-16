import { apiClient } from '@/lib/api-client';
import type { Page, ListParams } from '@/lib/types';
import type { Voucher, VoucherPayload } from './types';

export const adminVouchersApi = {
  list: async (params: Partial<ListParams>): Promise<Page<Voucher>> => {
    const { data } = await apiClient.get<Page<Voucher>>('/api/admin/vouchers', {
      params: {
        page: params.page ?? 0,
        size: params.size ?? 20,
        sort: params.sort ?? 'createdAt,desc',
      },
    });
    return data;
  },

  create: async (payload: VoucherPayload): Promise<Voucher> => {
    const { data } = await apiClient.post<Voucher>('/api/admin/vouchers', payload);
    return data;
  },

  update: async (id: number, payload: VoucherPayload): Promise<Voucher> => {
    const { data } = await apiClient.put<Voucher>(`/api/admin/vouchers/${id}`, payload);
    return data;
  },

  delete: async (id: number): Promise<void> => {
    await apiClient.delete(`/api/admin/vouchers/${id}`);
  },
};
