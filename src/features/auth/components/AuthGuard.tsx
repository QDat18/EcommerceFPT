'use client';
import { useEffect, type ReactNode } from 'react';
import { usePathname, useRouter } from 'next/navigation';
import { Button, Result, Spin } from 'antd';
import { useSession } from '../hooks';
import type { Role } from '../types';
export function AuthGuard({ children, roles }: { children: ReactNode; roles: Role[] }) {
    const session = useSession(); const router = useRouter(); const pathname = usePathname();
    useEffect(() => { if (session.isSuccess && !session.user) router.replace('/login?returnTo=' + encodeURIComponent(pathname + window.location.search)); }, [session.isSuccess, session.user, pathname, router]);
    if (session.isPending || session.isSuccess && !session.user) return <Spin description="Đang kiểm tra phiên"><div aria-busy="true" /></Spin>;
    if (session.isError) return <Result status="error" title="Chưa kiểm tra được phiên đăng nhập" subTitle="Máy chủ đang không phản hồi. Thử lại để tiếp tục." extra={<Button onClick={() => session.refetch()}>Thử lại</Button>} />;
    if (!session.user || !roles.includes(session.user.role)) return <Result status="403" title="Bạn không có quyền truy cập trang này" extra={<Button href="/login">Về tài khoản</Button>} />;
    return children;
}
