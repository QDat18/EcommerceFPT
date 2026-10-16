'use client';

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useSession } from '@/features/auth/hooks';
import { usersAdminApi } from './api';
import type { UpdateUserRolePayload, UpdateUserStatusPayload } from './types';

export const ADMIN_USERS_QUERY_KEY = ['admin-users'] as const;

export function useAdminUsers() {
  const { user } = useSession();
  const isAdmin = user?.role === 'ADMIN';

  return useQuery({
    queryKey: [...ADMIN_USERS_QUERY_KEY, user?.userId],
    queryFn: ({ signal }) => usersAdminApi.list(signal),
    enabled: Boolean(isAdmin),
    staleTime: 5000,
  });
}

export function useUpdateUserRole() {
  const client = useQueryClient();

  return useMutation({
    mutationFn: ({ userId, role }: UpdateUserRolePayload) =>
      usersAdminApi.updateRole(userId, role),
    onSuccess: () => {
      void client.invalidateQueries({ queryKey: ADMIN_USERS_QUERY_KEY });
      void client.invalidateQueries({ queryKey: ['po-assignments'] });
      void client.invalidateQueries({ queryKey: ['assignment-accounts'] });
      void client.invalidateQueries({ queryKey: ['auth'] });
    },
  });
}

export function useUpdateUserStatus() {
  const client = useQueryClient();

  return useMutation({
    mutationFn: ({ userId, status }: UpdateUserStatusPayload) =>
      usersAdminApi.updateStatus(userId, status),
    onSuccess: () => {
      void client.invalidateQueries({ queryKey: ADMIN_USERS_QUERY_KEY });
      void client.invalidateQueries({ queryKey: ['assignment-accounts'] });
      void client.invalidateQueries({ queryKey: ['auth'] });
    },
  });
}
