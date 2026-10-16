import {Suspense} from 'react';
import {OwnerOverview} from '@/features/owner/Overview';
export default function Page(){return <Suspense fallback={<p>Đang tải tổng quan…</p>}><OwnerOverview/></Suspense>;}
