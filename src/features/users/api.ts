import { apiClient } from '@/lib/api-client';
import type { UserDetail, UserRole, UserStatus } from './types';

export const usersAdminApi = {
  list: async (signal?: AbortSignal): Promise<UserDetail[]> => {
    return (await apiClient.get<UserDetail[]>('/api/admin/users', { signal })).data;
  },

  updateRole: async (userId: number, role: UserRole): Promise<UserDetail> => {
    return (await apiClient.put<UserDetail>(`/api/admin/users/${userId}/role`, { role })).data;
  },

  updateStatus: async (userId: number, status: UserStatus): Promise<UserDetail> => {
    return (await apiClient.put<UserDetail>(`/api/admin/users/${userId}/status`, { status })).data;
  },
};
