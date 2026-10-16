import { apiClient } from '@/lib/api-client';
import { profileSchema, type ProfileInput } from './schema';
import type { AccountProfile } from './types';
export async function getMyProfile(signal?: AbortSignal): Promise<AccountProfile> { return (await apiClient.get<AccountProfile>('/api/customers/me',{ signal })).data; }
export async function updateMyProfile(input: ProfileInput): Promise<AccountProfile> { const { name, phone } = profileSchema.parse(input); return (await apiClient.put<AccountProfile>('/api/customers/me',{ name, phone })).data; }
