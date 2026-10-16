import { Suspense } from 'react';
import { AuthGuard } from '@/features/auth/components/AuthGuard';
import { PaymentPage } from '@/features/payments/components/PaymentPage';
export default async function Page({params}:{params:Promise<{id:string}>}) { const {id}=await params; return <AuthGuard roles={['USER','ADMIN']}><Suspense fallback={<p>Đang tải giao dịch…</p>}><PaymentPage id={Number(id)} /></Suspense></AuthGuard>; }
