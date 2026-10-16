import { Suspense } from 'react';
import { AuthGuard } from '@/features/auth/components/AuthGuard';
import { OrderList } from '@/features/orders/components/OrderList';
export default function Page() { return <AuthGuard roles={['USER','ADMIN','PRODUCT_OWNER']}><Suspense fallback={<p>Đang tải đơn hàng…</p>}><OrderList /></Suspense></AuthGuard>; }
