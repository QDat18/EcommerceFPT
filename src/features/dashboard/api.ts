import { apiClient } from '@/lib/api-client';
import type { Dashboard } from './types';
export async function getDashboard(date: string, signal?: AbortSignal): Promise<Dashboard> { return (await apiClient.get<Dashboard>('/api/admin/dashboard',{params:{date},signal})).data; }
