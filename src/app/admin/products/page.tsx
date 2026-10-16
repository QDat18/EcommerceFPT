import {Suspense} from 'react';
import {AdminProducts} from '@/features/products/management/AdminProducts';
export default function ProductsPage(){return <Suspense fallback={<p>Đang tải danh sách…</p>}><AdminProducts/></Suspense>;}
