import { Suspense } from 'react';
import type { Metadata } from 'next';
import { AdminVouchers } from '@/features/vouchers/components/AdminVouchers';

export const metadata: Metadata = {
  title: 'Quản lý Voucher | iStore Admin',
  description: 'Quản trị mã giảm giá, khuyến mãi và số lượt sử dụng trên hệ thống',
};

export default function AdminVouchersPage() {
  return (
    <Suspense fallback={<p>Đang tải danh sách voucher…</p>}>
      <AdminVouchers />
    </Suspense>
  );
}
