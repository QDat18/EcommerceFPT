import {Suspense} from 'react';
import {OwnerProducts} from '@/features/owner/Products';
export default function Page(){return <Suspense fallback={<p>Đang tải sản phẩm…</p>}><OwnerProducts/></Suspense>;}
