import { z } from 'zod';

const phoneOptionalRegex = /^$|^(0|\+84)[0-9]{9,10}$|^[0-9]{10,11}$/;
const phoneStrictRegex = /^(0[0-9]{9}|\+84[0-9]{9})$/;
const usernameRegex = /^[a-zA-Z0-9]+$/;
const passwordRegex = /^(?=.*[0-9])(?=.*[a-z])(?=.*[A-Z])(?=.*[@#$%^&+=!_]).*$/;

export const customerSchema = z
  .object({
    createAccount: z.boolean(),
    name: z
      .string()
      .trim()
      .min(1, 'Họ và tên khách hàng không được để trống')
      .max(100, 'Họ và tên không được vượt quá 100 ký tự'),
    email: z
      .string()
      .trim()
      .min(1, 'Email không được để trống')
      .email('Định dạng email không hợp lệ (ví dụ: customer@example.com)')
      .max(100, 'Email không được vượt quá 100 ký tự'),
    phone: z.string().trim(),
    status: z.enum(['ACTIVE', 'INACTIVE']),
    username: z.string().trim().optional(),
    password: z.string().optional(),
  })
  .superRefine((data, ctx) => {
    if (data.createAccount) {
      if (!data.phone) {
        ctx.addIssue({
          code: z.ZodIssueCode.custom,
          path: ['phone'],
          message: 'Số điện thoại bắt buộc khi tạo tài khoản đăng nhập',
        });
      } else if (!phoneStrictRegex.test(data.phone)) {
        ctx.addIssue({
          code: z.ZodIssueCode.custom,
          path: ['phone'],
          message: 'Số điện thoại phải gồm 10 chữ số (bắt đầu bằng 0 hoặc +84)',
        });
      }

      if (!data.username || data.username.length < 3) {
        ctx.addIssue({
          code: z.ZodIssueCode.custom,
          path: ['username'],
          message: 'Tên đăng nhập phải có ít nhất 3 ký tự',
        });
      } else if (data.username.length > 50) {
        ctx.addIssue({
          code: z.ZodIssueCode.custom,
          path: ['username'],
          message: 'Tên đăng nhập tối đa 50 ký tự',
        });
      } else if (!usernameRegex.test(data.username)) {
        ctx.addIssue({
          code: z.ZodIssueCode.custom,
          path: ['username'],
          message: 'Tên đăng nhập chỉ được chứa chữ cái không dấu và chữ số',
        });
      }

      if (!data.password || data.password.length < 8) {
        ctx.addIssue({
          code: z.ZodIssueCode.custom,
          path: ['password'],
          message: 'Mật khẩu phải có ít nhất 8 ký tự',
        });
      } else if (!passwordRegex.test(data.password)) {
        ctx.addIssue({
          code: z.ZodIssueCode.custom,
          path: ['password'],
          message:
            'Mật khẩu phải có chữ hoa (A-Z), chữ thường (a-z), chữ số (0-9) và ký tự đặc biệt (@#$%^&+=!_)',
        });
      }
    } else {
      if (data.phone && !phoneOptionalRegex.test(data.phone)) {
        ctx.addIssue({
          code: z.ZodIssueCode.custom,
          path: ['phone'],
          message: 'Số điện thoại không hợp lệ (phải từ 10-11 chữ số)',
        });
      }
    }
  });

export type CustomerFormValues = z.infer<typeof customerSchema>;
