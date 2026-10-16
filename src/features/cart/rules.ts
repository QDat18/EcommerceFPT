import type { Product } from '@/features/products/types';
export function validateQuantity(quantity: number) {
  if (!Number.isInteger(quantity) || quantity < 1 || quantity > 99) throw new Error('Số lượng phải là số nguyên từ 1 đến 99.');
}
export function cartQuantity(product: Product, existing: number, added: number) {
  validateQuantity(added);
  if (product.status !== 'ACTIVE') throw new Error(`${product.name} đã ngừng bán.`);
  const total = existing + added;
  if (total > 99) throw new Error(`${product.name}: tổng số lượng sau khi cộng không được vượt 99.`);
  if (total > product.stock) throw new Error(`${product.name} chỉ còn ${product.stock} sản phẩm; giỏ sẽ có ${total}.`);
  return total;
}
