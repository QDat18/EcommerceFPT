import { z } from 'zod';

export const productEditorSchema = z.object({
  name: z
    .string({ error: 'Tên sản phẩm không được để trống.' })
    .trim()
    .min(1, 'Tên sản phẩm không được để trống.')
    .max(255, 'Tên sản phẩm tối đa 255 ký tự.'),
  categoryId: z
    .number({ error: 'Vui lòng chọn danh mục.' })
    .int('ID danh mục phải là số nguyên.')
    .positive('Vui lòng chọn danh mục.'),
  price: z
    .number({ error: 'Giá sản phẩm bắt buộc.' })
    .positive('Giá sản phẩm phải lớn hơn 0.')
    .min(0.01, 'Giá sản phẩm phải lớn hơn 0.')
    .max(1e12, 'Giá không vượt quá 1.000 tỷ.')
    .refine((v) => Math.abs(v * 100 - Math.round(v * 100)) < 0.001, 'Giá tối đa 2 chữ số thập phân.'),
  stock: z
    .number({ error: 'Số lượng tồn kho không được để trống.' })
    .int('Số lượng tồn kho phải là số nguyên.')
    .min(0, 'Số lượng tồn kho phải lớn hơn hoặc bằng 0.')
    .max(2147483647, 'Tồn kho không vượt quá 2.147.483.647.'),
  status: z.enum(['ACTIVE', 'INACTIVE'], {
    error: 'Trạng thái phải là ACTIVE hoặc INACTIVE.',
  }),
});

export type ProductEditorValues = z.infer<typeof productEditorSchema>;
