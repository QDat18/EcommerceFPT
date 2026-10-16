'use client';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useEffect } from 'react';
import { authApi } from './api';
import { ApiError } from '@/lib/api-client';
import type { AuthSession } from './types';
const sessionKey = ['auth', 'session'] as const;
export function useSession() {
    const query = useQuery({ queryKey: sessionKey, queryFn: async ({ signal }) => { try { return await authApi.session(signal); } catch (error) { if (error instanceof ApiError && (error.status === 401 || error.status === 403)) return { user: null }; throw error; } }, staleTime: 60_000, refetchOnWindowFocus: 'always', retry: false });
    return { ...query, user: query.data?.user ?? null };
}
export function useLogin() { const client = useQueryClient(); return useMutation({ mutationFn: authApi.login, onSuccess: (data) => { client.clear(); client.setQueryData(sessionKey, data); window.dispatchEvent(new Event('auth:changed')); } }); }
export function useRegister() { return useMutation({ mutationFn: authApi.register }); }
export function useLogout() { const client = useQueryClient(); return useMutation({ mutationFn: authApi.logout, onSettled: () => { client.clear(); client.setQueryData<AuthSession>(sessionKey, { user: null }); window.dispatchEvent(new Event('auth:changed')); } }); }
export function useSessionExpiry() {
    const client = useQueryClient();
    useEffect(() => { let identity: string | undefined; const unsubscribe = client.getQueryCache().subscribe(event => { if (event.query.queryKey[0] !== 'auth' || event.query.queryKey[1] !== 'session') return; const data = event.query.state.data as AuthSession | undefined; if (!data) return; const next = data.user ? `${data.user.userId}:${data.user.role}` : ''; if (identity !== undefined && identity !== next) { const filter = { predicate: (query: { queryKey: readonly unknown[] }) => query.queryKey[0] !== 'auth' }; void client.cancelQueries(filter); client.removeQueries(filter); client.getMutationCache().clear(); } identity = next; }); const expire = () => { client.clear(); client.setQueryData<AuthSession>(sessionKey, { user: null }); }; window.addEventListener('auth:expired', expire); const channel = new BroadcastChannel('ec-session'); channel.onmessage = () => { void client.invalidateQueries({ queryKey: sessionKey }); }; const changed = () => channel.postMessage('changed'); window.addEventListener('auth:changed', changed); return () => { window.removeEventListener('auth:expired', expire); window.removeEventListener('auth:changed', changed); channel.close(); unsubscribe(); }; }, [client]);
}
