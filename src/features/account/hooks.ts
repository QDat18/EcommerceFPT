'use client';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useSession } from '@/features/auth/hooks';
import { getMyProfile, updateMyProfile } from './api';
export function useMyProfile() { const { user }=useSession(); return useQuery({queryKey:['account-profile',user?.userId],queryFn:({signal})=>getMyProfile(signal),enabled:Boolean(user),staleTime:30_000}); }
export function useUpdateMyProfile() { const client=useQueryClient(); const { user }=useSession(); return useMutation({mutationFn:updateMyProfile,onSuccess:async data=>{client.setQueryData(['account-profile',user?.userId],data); await client.invalidateQueries({queryKey:['auth','session']});}}); }
