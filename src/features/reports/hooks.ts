'use client';

import { useMutation, useQuery } from '@tanstack/react-query';
import { isAxiosError } from 'axios';
import { reportsApi } from './api';
import type { ReportExportRequest } from './types';
import { useSession } from '@/features/auth/hooks';

export function useReportDefinition(code = 'RPT_REVENUE_DAILY') {
  const { user } = useSession();
  const isAdmin = user?.role === 'ADMIN';

  return useQuery({
    queryKey: ['report-definition', code],
    queryFn: ({ signal }) => reportsApi.getDefinition(code, signal),
    enabled: Boolean(isAdmin),
    staleTime: 5 * 60 * 1000,
  });
}

export function useDashboardReport() {
  const { user } = useSession();
  const isAuthorized = user?.role === 'ADMIN' || user?.role === 'PRODUCT_OWNER';

  return useQuery({
    queryKey: ['reports-dashboard'],
    queryFn: ({ signal }) => reportsApi.getDashboardReport(signal),
    enabled: Boolean(isAuthorized),
    refetchInterval: 30_000,
  });
}

export function useAdminDashboard(date?: string) {
  const { user } = useSession();
  const isAuthorized = user?.role === 'ADMIN' || user?.role === 'PRODUCT_OWNER';

  return useQuery({
    queryKey: ['admin-dashboard-data', date],
    queryFn: ({ signal }) => reportsApi.getAdminDashboard(date, signal),
    enabled: Boolean(isAuthorized),
    refetchInterval: 30_000,
  });
}

export function useExportReport() {
  return useMutation({
    mutationFn: async ({ code, request }: { code: string; request: ReportExportRequest }) => {
      try {
        return await reportsApi.exportReport(code, request);
      } catch (err: unknown) {
        if (isAxiosError(err) && err.response?.data instanceof Blob) {
          try {
            const text = await err.response.data.text();
            const json = JSON.parse(text) as { message?: string; error?: string };
            throw new Error(json.message || json.error || 'Xuất báo cáo thất bại');
          } catch (parseErr) {
            if (parseErr instanceof Error && parseErr.message !== 'Xuất báo cáo thất bại') {
              throw err;
            }
            throw parseErr;
          }
        }
        throw err;
      }
    },
  });
}
