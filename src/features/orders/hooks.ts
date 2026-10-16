'use client';
import { useEffect } from 'react';
import { useInfiniteQuery, useMutation, useMutationState, useQuery, useQueryClient } from '@tanstack/react-query';
import { ordersApi } from './api';
import { useSession } from '@/features/auth/hooks';
export function useOrder(id: number, expiresAt?: string) {
  const client = useQueryClient(); const { user } = useSession();
  const query = useQuery({ queryKey: ['orders', user?.userId, id], queryFn: ({ signal }) => ordersApi.get(id, signal), enabled: Boolean(user) && Number.isSafeInteger(id) && id > 0,
    refetchInterval: query => query.state.status==='error'?false:query.state.data?.status === 'AWAITING_PAYMENT' && (!expiresAt || Date.now() < Date.parse(expiresAt)) ? 2500 : query.state.data?.status==='PENDING'?5000:false });
  const status = query.data?.status;
  useEffect(() => { if (status === 'CONFIRMED' || status === 'PAID' || status === 'CANCELLED') { void client.invalidateQueries({ queryKey: ['order-history'] }); void client.invalidateQueries({ queryKey: ['orders-list'] }); void client.invalidateQueries({ queryKey: ['products'] }); void client.invalidateQueries({ queryKey: ['product'] }); } }, [status, id, client]);
  return query;
}
export function useOrderHistory(id: number) { const { user } = useSession(); return useQuery({ queryKey: ['order-history', user?.userId, id], queryFn: ({ signal }) => ordersApi.history(id, signal), enabled: Boolean(user) && Number.isSafeInteger(id) && id > 0 }); }
export function useOrderList(page: number, status?: string, enabled = true) { const { user } = useSession(); return useQuery({ queryKey: ['orders-list', user?.userId, page, status], queryFn: ({ signal }) => ordersApi.list(user?.role === 'USER', { page, size: 20, status }, signal), enabled: enabled && Boolean(user) }); }
export function useCustomer(id: number | null) { const { user } = useSession(); return useQuery({ queryKey: ['customers', user?.userId, id], queryFn: ({ signal }) => ordersApi.customer(id!, signal), enabled: Boolean(user && id) }); }
export function useCustomerOptions(enabled: boolean) { const { user } = useSession(); return useInfiniteQuery({ queryKey: ['customer-options', user?.userId], initialPageParam: 0, queryFn: ({ pageParam, signal }) => ordersApi.customers(pageParam, signal), getNextPageParam: page => page.last ? undefined : page.number + 1, enabled }); }
export function useCreateOrder() { const client = useQueryClient(); const { user } = useSession(); return useMutation({ mutationFn: ordersApi.create, onMutate: () => user?.userId, retry: false, onSuccess: (order, _body, owner) => { client.setQueryData(['orders', owner, order.id], order); void client.invalidateQueries({ queryKey: ['products'] }); void client.invalidateQueries({ queryKey: ['product'] }); void client.invalidateQueries({ queryKey: ['orders-list'] }); } }); }
export function useEditOrder(id: number) { const client = useQueryClient(); const { user } = useSession(); return useMutation({ onMutate: () => user?.userId, mutationFn: (change: { action: 'add' | 'update' | 'remove' | 'cancel'; productId?: number; quantity?: number }) => {
  if (change.action === 'cancel') return ordersApi.cancel(id);
  if (change.action === 'remove') return ordersApi.remove(id, change.productId!);
  return change.action === 'add' ? ordersApi.add(id, change.productId!, change.quantity!) : ordersApi.update(id, change.productId!, change.quantity!);
}, retry: false, onSuccess: (order, _body, owner) => client.setQueryData(['orders', owner, id], order), onSettled: () => { void client.invalidateQueries({ queryKey: ['orders'] }); void client.invalidateQueries({ queryKey: ['order-history'] }); void client.invalidateQueries({ queryKey: ['products'] }); void client.invalidateQueries({ queryKey: ['product'] }); void client.invalidateQueries({ queryKey: ['orders-list'] }); } }); }
export function useVoucher() { return useMutation({ mutationFn: ({ code, total }: { code: string; total: number }) => ordersApi.voucher(code, total), retry: false }); }
export function useCartSync() { const { user } = useSession(); return useMutation({ mutationKey: ['cart-sync', user?.userId], mutationFn: ({ email, items }: { email: string; items: { productId: number; quantity: number }[] }) => ordersApi.syncCart(email, items), retry: false }); }

export function useCartSyncError() { const { user } = useSession(); return useMutationState({ filters: { mutationKey: ['cart-sync', user?.userId], exact: true }, select: mutation => mutation.state.error instanceof Error ? mutation.state.error : null }).at(-1) ?? null; }
export function useInvoice(id: number) { return useMutation({ mutationFn: () => ordersApi.invoice(id), retry: false }); }

export function usePendingOrders(interval = 10_000) {
  const { user } = useSession();
  const isAdminOrPO = user?.role === 'ADMIN' || user?.role === 'PRODUCT_OWNER';

  return useQuery({
    queryKey: ['orders-list', 'pending-realtime', user?.userId],
    queryFn: ({ signal }) =>
      ordersApi.list(false, { page: 0, size: 8, status: 'PENDING' }, signal),
    enabled: Boolean(isAdminOrPO),
    refetchInterval: interval,
    refetchIntervalInBackground: false,
    staleTime: 3000,
  });
}


