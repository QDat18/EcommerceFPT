import { apiClient } from '@/lib/api-client';
import type {
  AdminDashboardData,
  DashboardReportData,
  ReportDefinition,
  ReportExportRequest,
} from './types';

export const reportsEndpoint = '/api/reports';

export interface ExportResult {
  blob: Blob;
  filename: string;
}

export const reportsApi = {
  getDefinition: async (
    code = 'RPT_REVENUE_DAILY',
    signal?: AbortSignal
  ): Promise<ReportDefinition> => {
    const response = await apiClient.get<ReportDefinition>(`${reportsEndpoint}/${code}`, {
      signal,
    });
    return response.data;
  },

  exportReport: async (
    code: string,
    body: ReportExportRequest,
    signal?: AbortSignal
  ): Promise<ExportResult> => {
    const response = await apiClient.post<Blob>(
      `${reportsEndpoint}/${code}/export`,
      body,
      {
        responseType: 'blob',
        signal,
      }
    );

    // Trích xuất filename từ header Content-Disposition nếu có
    const disposition = response.headers['content-disposition'] as string | undefined;
    let filename = `${code}_${new Date().toISOString().slice(0, 10)}.${body.format.toLowerCase()}`;

    if (disposition) {
      const match = /filename=["']?([^"';]+)["']?/.exec(disposition);
      if (match?.[1]) {
        filename = match[1];
      }
    }

    return {
      blob: response.data,
      filename,
    };
  },

  getDashboardReport: async (signal?: AbortSignal): Promise<DashboardReportData> => {
    const response = await apiClient.get<DashboardReportData>(`${reportsEndpoint}/dashboard`, {
      signal,
    });
    return response.data;
  },

  getAdminDashboard: async (
    date?: string,
    signal?: AbortSignal
  ): Promise<AdminDashboardData> => {
    const response = await apiClient.get<AdminDashboardData>('/api/admin/dashboard', {
      params: { date, mode: 'parallel' },
      signal,
    });
    return response.data;
  },
};
