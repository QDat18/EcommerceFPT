import { z } from 'zod';
export const quantitySchema = z.number({ error: 'Nhập số lượng.' }).int('Số lượng phải là số nguyên.').min(1, 'Số lượng tối thiểu là 1.').max(99, 'Số lượng tối đa là 99.');
export const quantityFormSchema = z.object({ quantity: quantitySchema });
export const addProductSchema = z.object({
  productId: z.number({ error: 'Chọn sản phẩm.' }).int().positive().nullable().refine(value => value !== null, 'Chọn sản phẩm.'),
  quantity: quantitySchema,
});
