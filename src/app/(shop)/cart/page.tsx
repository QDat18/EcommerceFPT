import { AuthGuard } from '@/features/auth/components/AuthGuard';
import { CartPage } from '@/features/cart/components/CartPage';
export default function Page() { return <AuthGuard roles={['USER','ADMIN']}><CartPage /></AuthGuard>; }
