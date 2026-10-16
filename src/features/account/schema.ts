import { z } from 'zod';
export const profileSchema = z.object({
 name: z.string().trim().min(1,'Nhập họ và tên.').max(255,'Họ tên tối đa 255 ký tự.').regex(/^[^\p{Cc}]+$/u,'Họ tên không được chứa ký tự điều khiển.'),
 phone: z.string().trim().refine(v => !v || /^(0[0-9]{9}|\+84[0-9]{9})$/.test(v),'Dùng 10 số bắt đầu bằng 0 hoặc +84 và 9 số.'),
});
export type ProfileInput = z.infer<typeof profileSchema>;
