import type { Product } from './types';
export function normalizeSearch(value: string) {
  return value.normalize('NFD').replace(/\p{M}/gu, '').replace(/[đĐ]/g, 'd').toLowerCase().trim().replace(/\s+/g, ' ');
}
export function rankProducts(products: Product[], keyword: string) {
  const query = normalizeSearch(keyword);
  if (!query) return [];
  const score = (name: string) => name === query ? 0 : name.startsWith(query) ? 1 : name.includes(` ${query}`) ? 2 : 3;
  return products.filter(product => normalizeSearch(product.name).includes(query)).sort((a, b) => {
    const left = normalizeSearch(a.name), right = normalizeSearch(b.name);
    return score(left) - score(right) || b.price - a.price || left.localeCompare(right, 'vi') || a.id - b.id;
  });
}
