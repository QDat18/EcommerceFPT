import {Suspense} from 'react';
import {ManagedOrderList} from '@/features/orders/components/ManagedOrderList';
export default function Page(){return <Suspense fallback={<p>Đang tải đơn hàng…</p>}><ManagedOrderList basePath="/owner"/></Suspense>;}
