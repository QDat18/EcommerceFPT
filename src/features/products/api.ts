import { apiClient } from '@/lib/api-client';
import type { Page } from '@/lib/types';
import type { Product, ProductFilters, Category } from './types';

export async function listProducts(params: ProductFilters, signal?: AbortSignal): Promise<Page<Product>> {
  const { data } = await apiClient.get<Page<Product>>('/api/products', { params, signal });
  return { ...data, content: data.content.map(({ id, name, price, stock, status, imageUrl, categoryId, categoryName, categorySlug }) =>
    ({ id, name, price, stock, status, imageUrl: imageUrl ?? null, categoryId: categoryId ?? null, categoryName: categoryName ?? null, categorySlug: categorySlug ?? null })) };
}
export async function listCategories(signal?: AbortSignal): Promise<Category[]> {
  const { data } = await apiClient.get<Category[]>('/api/categories', { params: { status: 'ALL' }, signal });
  return data;
}

export async function getProduct(id: number, signal?: AbortSignal): Promise<Product> { return (await apiClient.get<Product>(`/api/products/${id}`, { signal })).data; }
export async function getRecommendations(id: number, kind: "similar" | "frequently-bought-together", signal?: AbortSignal): Promise<Product[]> { return (await apiClient.get<Product[]>(`/api/products/${id}/${kind}`, { signal })).data; }

export async function searchProductSuggestions(keyword: string, signal?: AbortSignal): Promise<Product[]> {
  const products: Product[] = [];
  let page = 0;
  while (true) {
    signal?.throwIfAborted();
    const result = await listProducts({ keyword, page, size: 100, sort: 'price,desc' }, signal);
    products.push(...result.content);
    if (result.last || !result.content.length || page + 1 >= result.totalPages) return products;
    page++;
  }
}
export async function listManagedProducts(params: import("./types").ProductFilters, signal?: AbortSignal) { return (await apiClient.get<import("@/lib/types").Page<import("./types").Product>>("/api/products/managed", { params, signal })).data; }

export async function getProductAuditHistory(id: number, signal?: AbortSignal): Promise<import('./management/audit').ProductAuditEntry[]> {
  const { data } = await apiClient.get<import('./management/audit').ProductAuditEntry[]>(`/api/products/${id}/audit-history`, { signal });
  return data;
}
