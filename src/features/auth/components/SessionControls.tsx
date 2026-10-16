'use client';
import Link from 'next/link';
import { Button, App, Space, Tag } from 'antd';
import { useRouter } from 'next/navigation';
import { useLogout, useSession } from '../hooks';
export function SessionControls({ showIdentity = true }: { showIdentity?: boolean }) {
    const { user } = useSession(); const logout = useLogout(); const router = useRouter(); const { message } = App.useApp();
    if (!user) return <Link href="/login">Đăng nhập</Link>;
    return <Space wrap>{showIdentity && <><span>{user.fullName || user.username}</span><Tag>{user.role}</Tag></>}<Button loading={logout.isPending} onClick={async () => { try { await logout.mutateAsync(); } catch { message.warning('Đã xóa phiên trên trình duyệt. Máy chủ chưa xác nhận thu hồi phiên; hãy thử đăng nhập lại rồi đăng xuất.'); } finally { router.replace('/login'); } }}>Đăng xuất</Button></Space>;
}
