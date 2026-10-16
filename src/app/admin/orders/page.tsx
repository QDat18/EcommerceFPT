import {Suspense} from 'react';
import {ManagedOrderList} from '@/features/orders/components/ManagedOrderList';
export default function Page(){return <Suspense fallback={<p>Đang tải danh sách đơn…</p>}><ManagedOrderList/></Suspense>;}
