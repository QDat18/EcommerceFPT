import type {ReactNode} from 'react';
import {AuthGuard} from '@/features/auth/components/AuthGuard';
import {OwnerShell} from '@/features/owner/OwnerShell';
export default function Layout({children}:{children:ReactNode}){return <AuthGuard roles={['PRODUCT_OWNER']}><OwnerShell>{children}</OwnerShell></AuthGuard>;}
