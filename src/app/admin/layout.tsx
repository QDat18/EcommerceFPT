"use client";
import {useEffect} from 'react';
import {usePathname,useRouter} from 'next/navigation';
import {Spin} from 'antd';
import {AdminShell} from '@/components/shared/AdminShell';
import {AuthGuard} from '@/features/auth/components/AuthGuard';
import {useSession} from '@/features/auth/hooks';
export default function AdminLayout({children}:{children:React.ReactNode}){const path=usePathname();const router=useRouter();const {user}=useSession();const owner=user?.role==='PRODUCT_OWNER';useEffect(()=>{if(owner)router.replace((path.startsWith('/admin/dashboard')?'/owner':path.startsWith('/admin/account')?'/owner/account':/^\/admin\/(orders|products)(\/|$)/.test(path)?path.replace('/admin/','/owner/'):'/owner')+window.location.search);},[owner,path,router]);return <AuthGuard roles={['ADMIN','PRODUCT_OWNER']}>{owner?<Spin description="Đang mở không gian của bạn"><div aria-busy="true"/></Spin>:<AdminShell>{children}</AdminShell>}</AuthGuard>;}
