'use client';
import { usePathname, useRouter, useSearchParams } from 'next/navigation';
import { useCallback } from 'react';
import type { ProductFilters } from './types';

export const catalogSorts = [
  { value: 'id,desc', label: 'Mới nhất' }, { value: 'price,asc', label: 'Giá thấp đến cao' },
  { value: 'price,desc', label: 'Giá cao đến thấp' }, { value: 'name,asc', label: 'Tên A–Z' },
];
function price(value: string | null) {
  if (!value) return undefined;
  return /^\d+(?:\.\d{1,2})?$/.test(value) && Number.isFinite(Number(value)) ? Number(value) : NaN;
}
export function useCatalogFilters() {
  const search = useSearchParams(); const pathname = usePathname(); const router = useRouter();
  const rawPage = Number(search.get('page') ?? 1);
  const page = Number.isSafeInteger(rawPage) && rawPage >= 1 ? rawPage : 1;
  const rawSize = Number(search.get('size') ?? 12); const size = [12, 24, 48].includes(rawSize) ? rawSize : 12;
  const rawSort = search.get('sort') ?? 'id,desc';
  const sort = catalogSorts.some(option => option.value === rawSort) ? rawSort : 'id,desc';
  const categoryIds = [...new Set((search.get('categoryIds') ?? '').split(',').map(Number).filter(id => Number.isSafeInteger(id) && id > 0))].slice(0,100);
  const minPrice = price(search.get('minPrice')); const maxPrice = price(search.get('maxPrice'));
  const validPrice = (minPrice === undefined || Number.isFinite(minPrice)) && (maxPrice === undefined || Number.isFinite(maxPrice))
    && (minPrice === undefined || maxPrice === undefined || minPrice <= maxPrice);
  const rawStatus = search.get('status') ?? ''; const status = ['ACTIVE','INACTIVE'].includes(rawStatus) ? rawStatus : '';
  const keyword = search.get('keyword') ?? ''; const inStock = search.get('inStock') === 'true';
  const params: ProductFilters = { page: page - 1, size, sort, keyword: keyword || undefined, status: status || undefined,
    categoryIds: categoryIds.length ? categoryIds.join(',') : undefined,
    minPrice: Number.isFinite(minPrice) ? minPrice : undefined, maxPrice: Number.isFinite(maxPrice) ? maxPrice : undefined,
    inStock: inStock || undefined };
  const update = useCallback((patch: Record<string, string | number | boolean | null>, resetPage = true) => {
    const next = new URLSearchParams(search.toString());
    for (const [key,value] of Object.entries(patch)) {
      if (value === null || value === '' || value === false) next.delete(key); else next.set(key,String(value));
    }
    if (resetPage) next.delete('page');
    router.replace(`${pathname}${next.size ? '?' + next.toString() : ''}`, { scroll: false });
  }, [search, pathname, router]);
  const reset = () => router.replace(pathname, { scroll: false });
  return { page, size, sort, keyword, status, categoryIds, minPrice, maxPrice, inStock, validPrice, params, update, reset };
}
