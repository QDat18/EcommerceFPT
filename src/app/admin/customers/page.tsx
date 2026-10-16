import { Suspense } from 'react';
import { AdminCustomers } from '@/features/customers/components/AdminCustomers';

export default function CustomersPage() {
  return (
    <Suspense fallback={<p>Đang tải danh sách khách hàng…</p>}>
      <AdminCustomers />
    </Suspense>
  );
}
