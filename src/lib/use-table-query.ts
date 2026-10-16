'use client';

import { useCallback } from 'react';
import { usePathname, useRouter, useSearchParams } from 'next/navigation';
import type { ListParams } from './types';

export function useTableQuery() {
  const search = useSearchParams();
  const pathname = usePathname();
  const router = useRouter();
  const rawPage = Number(search.get('page') ?? 1);
  const page = Number.isSafeInteger(rawPage) && rawPage >= 1 ? rawPage : 1;
  const sort = search.get('sort') ?? 'id,desc';
  const keyword = search.get('keyword') ?? '';
  const status = search.get('status') ?? '';
  const params: ListParams = { page: page - 1, size: 20, sort, keyword, status };
  const update = useCallback((patch: Record<string, string | number | null>) => {
    const next = new URLSearchParams(search.toString());
    for (const [key, value] of Object.entries(patch)) {
      if (value === null || value === '') next.delete(key); else next.set(key, String(value));
    }
    router.replace(`${pathname}?${next.toString()}`, { scroll: false });
  }, [search, pathname, router]);
  return { page, params, update };
}
