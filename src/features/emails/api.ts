import { apiClient } from '@/lib/api-client';
import type { AdminEmail, AdminEmailListParams, EmailStatsMap } from './types';

export const emailsEndpoint = '/api/admin/emails';

export const emailsApi = {
  list: async (params?: AdminEmailListParams, signal?: AbortSignal): Promise<AdminEmail[]> => {
    const response = await apiClient.get<AdminEmail[]>(emailsEndpoint, {
      params,
      signal,
    });
    return response.data;
  },

  stats: async (signal?: AbortSignal): Promise<EmailStatsMap> => {
    const response = await apiClient.get<EmailStatsMap>(`${emailsEndpoint}/stats`, {
      signal,
    });
    return response.data;
  },

  retry: async (id: number): Promise<{ message: string }> => {
    const response = await apiClient.post<{ message: string }>(`${emailsEndpoint}/${id}/retry`);
    return response.data;
  },

  cancel: async (id: number): Promise<{ message: string }> => {
    const response = await apiClient.post<{ message: string }>(`${emailsEndpoint}/${id}/cancel`);
    return response.data;
  },

  updateRecipient: async (id: number, recipient: string): Promise<{ message: string }> => {
    const response = await apiClient.put<{ message: string }>(
      `${emailsEndpoint}/${id}/recipient`,
      { recipient }
    );
    return response.data;
  },

  sendTest: async (recipient: string): Promise<{ message: string }> => {
    const response = await apiClient.post<{ message: string }>(
      `${emailsEndpoint}/test`,
      undefined,
      {
        params: { recipient },
      }
    );
    return response.data;
  },
};
