'use client';

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { emailsApi } from './api';
import type { AdminEmailListParams } from './types';
import { useSession } from '@/features/auth/hooks';

export function useAdminEmails(params?: AdminEmailListParams, interval = 10_000) {
  const { user } = useSession();
  const isAdmin = user?.role === 'ADMIN';

  return useQuery({
    queryKey: ['admin-emails', params],
    queryFn: ({ signal }) => emailsApi.list(params, signal),
    enabled: Boolean(isAdmin),
    refetchInterval: interval,
  });
}

export function useAdminEmailStats(interval = 10_000) {
  const { user } = useSession();
  const isAdmin = user?.role === 'ADMIN';

  return useQuery({
    queryKey: ['admin-email-stats'],
    queryFn: ({ signal }) => emailsApi.stats(signal),
    enabled: Boolean(isAdmin),
    refetchInterval: interval,
  });
}

export function useFailedEmailsCount(interval = 10_000) {
  const query = useAdminEmailStats(interval);
  return query.data?.FAILED ?? 0;
}

export function useRetryEmail() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (id: number) => emailsApi.retry(id),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['admin-emails'] });
      void queryClient.invalidateQueries({ queryKey: ['admin-email-stats'] });
    },
  });
}

export function useCancelEmail() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (id: number) => emailsApi.cancel(id),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['admin-emails'] });
      void queryClient.invalidateQueries({ queryKey: ['admin-email-stats'] });
    },
  });
}

export function useUpdateEmailRecipient() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({ id, recipient }: { id: number; recipient: string }) =>
      emailsApi.updateRecipient(id, recipient),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['admin-emails'] });
    },
  });
}

export function useSendTestEmail() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (recipient: string) => emailsApi.sendTest(recipient),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['admin-emails'] });
      void queryClient.invalidateQueries({ queryKey: ['admin-email-stats'] });
    },
  });
}
