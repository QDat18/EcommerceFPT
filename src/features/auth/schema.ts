import { z } from 'zod';
export const passwordRules = [
  { label: 'Ít nhất 8 ký tự', test: (v: string) => v.length >= 8 },
  { label: 'Có chữ thường (a–z)', test: (v: string) => /[a-z]/.test(v) },
  { label: 'Có chữ hoa (A–Z)', test: (v: string) => /[A-Z]/.test(v) },
  { label: 'Có chữ số (0–9)', test: (v: string) => /[0-9]/.test(v) },
  { label: 'Có ký tự đặc biệt @#$%^&+=!_', test: (v: string) => /[@#$%^&+=!_]/.test(v) },
  { label: 'Không quá 72 byte', test: (v: string) => new TextEncoder().encode(v).length <= 72 },
];
export const loginSchema = z.object({ username: z.string().trim().min(1, 'Nhập tên đăng nhập.').max(50, 'Tối đa 50 ký tự.'), password: z.string().min(1, 'Nhập mật khẩu.') });
export const loginFormSchema = loginSchema.extend({ fullName: z.string(), email: z.string(), phone: z.string(), confirmPassword: z.string() });
export const registerFields = z.object({
  username: z.string().trim().min(3, 'Tên đăng nhập cần ít nhất 3 ký tự.').max(50, 'Tên đăng nhập tối đa 50 ký tự.').regex(/^[a-zA-Z0-9]+$/, 'Chỉ dùng chữ a–z, A–Z và số; không dấu, không khoảng trắng.'),
  fullName: z.string().trim().max(255, 'Họ tên tối đa 255 ký tự.'),
  email: z.string().trim().min(1, 'Nhập email.').max(255, 'Email tối đa 255 ký tự.').email('Email chưa đúng định dạng.'),
  phone: z.string().trim().regex(/^(0[0-9]{9}|\+84[0-9]{9})$/, 'Dùng 10 số bắt đầu bằng 0 hoặc +84 và 9 số.'),
  password: z.string().superRefine((v, ctx) => { for (const rule of passwordRules) if (!rule.test(v)) ctx.addIssue({ code: 'custom', message: rule.label }); }),
});
export const registerSchema = registerFields.extend({ confirmPassword: z.string().min(1, 'Nhập lại mật khẩu.') }).refine(v => v.password === v.confirmPassword, { path: ['confirmPassword'], message: 'Mật khẩu xác nhận chưa khớp.' });
export type LoginInput = z.infer<typeof loginSchema>;
export type RegisterInput = z.infer<typeof registerSchema>;
export type RegisterRequest = z.infer<typeof registerFields>;
