export interface Product {
  id: number;
  name: string;
  price: number;
  stock: number;
  status: string;
  imageUrl?: string | null;
  categoryId?: number | null;
  categoryName?: string | null;
  categorySlug?: string | null;
  ownerId?: number | null;
  ownerUsername?: string | null;
  createdAt?: string | null;
  updatedAt?: string | null;
}
export interface ProductFilters {
  page: number; size: number; sort?: string; keyword?: string; status?: string;
  categoryIds?: string; minPrice?: number; maxPrice?: number; inStock?: boolean;
}
export interface Category { id: number; name: string; slug: string; status: string; displayOrder: number; }
