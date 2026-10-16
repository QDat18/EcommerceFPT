'use client';
import { useEffect } from 'react';
import { useQueries, useMutation, useQueryClient } from '@tanstack/react-query';
import { useCartStore } from './store';
import { useSession } from '@/features/auth/hooks';
import { getProduct } from '@/features/products/api';
import { useCartSync } from '@/features/orders/hooks';
import { cartQuantity, validateQuantity } from './rules';
const empty: { productId: number; quantity: number }[] = [];
export function useCartLifecycle() {
  const { user, isSuccess } = useSession(); const cart = useCartStore(); const load = cart.load; const { mutate } = useCartSync();
  useEffect(() => { if (isSuccess) load(user?.userId ?? null); }, [user?.userId, isSuccess, load]);
  useEffect(() => { if (!cart.ready || cart.owner !== user?.userId || !user?.email || user.role === 'PRODUCT_OWNER') return;
    const email = user.email; const timer = setTimeout(() => mutate({ email, items: cart.lines }), 800);
    return () => clearTimeout(timer);
  }, [cart.ready, cart.owner, cart.lines, user?.userId, user?.email, user?.role, mutate]);
}
export function useCart() { const { user } = useSession(); const state = useCartStore(); return { ...state, lines: state.owner === user?.userId ? state.lines : empty, ready: state.ready && state.owner === user?.userId }; }
export function useCartProducts() { const cart = useCart(); const queries = useQueries({ queries: cart.lines.map(line => ({ queryKey: ['product', line.productId], queryFn: ({ signal }: { signal: AbortSignal }) => getProduct(line.productId, signal), staleTime: 0 })) }); return { cart, queries }; }

export function useAddToCart() { const client = useQueryClient(); const { user } = useSession(); return useMutation({ mutationFn: async ({ productId, quantity = 1 }: { productId: number; quantity?: number }) => {
  validateQuantity(quantity);
  if (!user || !useCartStore.getState().ready || useCartStore.getState().owner !== user.userId) throw new Error('Phiên giỏ hàng chưa sẵn sàng. Vui lòng thử lại.');
  const product = await getProduct(productId); client.setQueryData(['product', productId], product);
  const store = useCartStore.getState(); if (store.owner !== user.userId) throw new Error('Phiên đăng nhập đã thay đổi. Vui lòng thử lại.'); const total = cartQuantity(product, store.lines.find(line => line.productId === productId)?.quantity ?? 0, quantity);
  store.set(productId, total); return product;
}, retry: false }); }
