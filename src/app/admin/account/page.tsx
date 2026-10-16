import { AuthGuard } from '@/features/auth/components/AuthGuard';
import { AccountProfile } from '@/features/account/components/AccountProfile';

export default function AdminAccountPage() {
  return (
    <AuthGuard roles={['ADMIN']}>
      <AccountProfile />
    </AuthGuard>
  );
}
