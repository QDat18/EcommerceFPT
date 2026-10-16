import { apiClient } from '@/lib/api-client';
import type { AuthSession } from './types';
import type { LoginInput, RegisterInput } from './schema';
export const authApi = {
    session: async (signal?: AbortSignal) => (await apiClient.get<AuthSession>('/api/auth/session', { signal })).data,
    login: async (input: LoginInput) => (await apiClient.post<AuthSession>('/api/auth/login', input)).data,
    register: async (input: RegisterInput) => { const { username, password, fullName, email, phone } = input; await apiClient.post('/api/auth/register', { username: username.trim(), password, fullName: fullName.trim(), email: email.trim(), phone: phone.trim() }); },
    logout: async () => { await apiClient.post('/api/auth/logout'); },
};
