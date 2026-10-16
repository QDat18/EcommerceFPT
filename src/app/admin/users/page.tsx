import type { Metadata } from 'next';
import { UserRoleManagement } from '@/features/users';

export const metadata: Metadata = {
  title: 'Phân quyền người dùng | iStore Admin',
  description: 'Quản trị và phân cấp vai trò người dùng hệ thống iStore.',
};

export default function AdminUsersPage() {
  return <UserRoleManagement />;
}
