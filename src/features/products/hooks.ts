'use client';
import { useEffect, useState } from 'react';
import { normalizeSearch, rankProducts } from './search-ranking';
import { useQuery } from '@tanstack/react-query';
import { listProducts, listCategories, getProduct, getRecommendations, searchProductSuggestions, listManagedProducts, getProductAuditHistory } from './api';
import type { ProductFilters } from './types';
export function useProducts(params: ProductFilters, enabled = true) {
  return useQuery({ queryKey: ['products', params], queryFn: ({ signal }) => listProducts(params, signal), enabled });
}
export function useCategories(enabled = true) {
  return useQuery({ queryKey: ['categories', 'ALL'], enabled, queryFn: ({ signal }) => listCategories(signal), staleTime: 60_000 });
}

export function useProduct(id: number) { return useQuery({ queryKey: ['product', id], queryFn: ({ signal }) => getProduct(id, signal), enabled: Number.isSafeInteger(id) && id > 0 }); }
export function useRecommendations(id: number, kind: "similar" | "frequently-bought-together") { return useQuery({ queryKey: ['recommendations', id, kind], queryFn: ({ signal }) => getRecommendations(id, kind, signal), enabled: Number.isSafeInteger(id) && id > 0 }); }

export function useProductSuggestions(keyword: string, enabled: boolean) {
  const normalized = normalizeSearch(keyword);
  const [debounced, setDebounced] = useState('');
  useEffect(() => { const timer = setTimeout(() => setDebounced(normalized), 300); return () => clearTimeout(timer); }, [normalized]);
  const query = useQuery({ queryKey: ['product-suggestions', debounced], queryFn: async ({ signal }) => rankProducts(await searchProductSuggestions(debounced, signal), debounced), enabled: enabled && Boolean(debounced) && debounced === normalized, staleTime: 15_000 });
  return { ...query, waiting: Boolean(normalized) && debounced !== normalized, normalized };
}

export function useManagedProducts(params: ProductFilters, enabled = true) { return useQuery({ queryKey: ["products", "managed", params], queryFn: ({ signal }) => listManagedProducts(params, signal), enabled }); }

export function useProductAuditHistory(id: number | null | undefined, enabled = true) {
  return useQuery({
    queryKey: ['product-audit-history', id],
    queryFn: ({ signal }) => getProductAuditHistory(id!, signal),
    enabled: enabled && Number.isSafeInteger(id) && (id as number) > 0,
  });
}
