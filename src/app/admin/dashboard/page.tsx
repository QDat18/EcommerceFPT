import {Suspense} from 'react';
import {DashboardPage} from '@/features/dashboard/components/DashboardPage';
export default function Page(){return <Suspense fallback={<p>Đang tải dashboard…</p>}><DashboardPage/></Suspense>;}
