import { AuthGuard } from '@/features/auth/components/AuthGuard';
import { OrderDetail } from '@/features/orders/components/OrderDetail';
export default async function Page({params}:{params:Promise<{id:string}>}) { const {id}=await params; return <AuthGuard roles={['USER','ADMIN','PRODUCT_OWNER']}><OrderDetail id={Number(id)} /></AuthGuard>; }
