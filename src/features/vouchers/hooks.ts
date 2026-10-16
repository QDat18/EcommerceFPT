'use client';

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { ListParams } from '@/lib/types';
import { adminVouchersApi } from './api';
import type { Voucher, VoucherPayload } from './types';

export const ADMIN_VOUCHERS_KEY = ['admin-vouchers'] as const;

export function useAdminVouchers(params: Partial<ListParams> = {}) {
  return useQuery({
    queryKey: [...ADMIN_VOUCHERS_KEY, params],
    queryFn: () => adminVouchersApi.list(params),
    placeholderData: (prev) => prev,
  });
}

export function useCreateVoucher() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: VoucherPayload) => adminVouchersApi.create(payload),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ADMIN_VOUCHERS_KEY });
    },
  });
}

export function useUpdateVoucher() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: VoucherPayload }) =>
      adminVouchersApi.update(id, payload),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ADMIN_VOUCHERS_KEY });
    },
  });
}

export function useDeleteVoucher() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => adminVouchersApi.delete(id),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ADMIN_VOUCHERS_KEY });
    },
  });
}

export function useToggleVoucherStatus() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ voucher, isActive }: { voucher: Voucher; isActive: boolean }) =>
      adminVouchersApi.update(voucher.id, {
        code: voucher.code,
        discountAmount: voucher.discountAmount,
        discountPercentage: voucher.discountPercentage,
        maxUsage: voucher.maxUsage,
        currentUsage: voucher.currentUsage,
        validFrom: voucher.validFrom,
        validTo: voucher.validTo,
        isActive,
      }),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ADMIN_VOUCHERS_KEY });
    },
  });
}
