import { AuthGuard } from '@/features/auth/components/AuthGuard';
import { AccountProfile } from '@/features/account/components/AccountProfile';
export default function AccountPage(){return <AuthGuard roles={['USER','ADMIN','PRODUCT_OWNER']}><AccountProfile/></AuthGuard>;}
