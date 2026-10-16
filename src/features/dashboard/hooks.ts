'use client';
import { useQuery } from '@tanstack/react-query';
import { useSession } from '@/features/auth/hooks';
import { getDashboard } from './api';
export function useDashboard(date:string){const {user}=useSession();return useQuery({queryKey:['dashboard',user?.userId,date],queryFn:({signal})=>getDashboard(date,signal),enabled:Boolean(user&&user.role!=='USER'),staleTime:0,refetchInterval:q=>q.state.status==='error'?false:10000,refetchIntervalInBackground:false,refetchOnWindowFocus:'always',refetchOnReconnect:'always',retry:false});}
