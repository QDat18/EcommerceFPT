import { Suspense } from 'react';
import { Skeleton } from 'antd';
import { ProductCatalog } from '@/features/products/components/ProductCatalog';

export default function ProductsPage() {
  return (
    <Suspense fallback={<div style={{ padding: '32px 0' }}><Skeleton active paragraph={{ rows: 6 }} /></div>}>
      <ProductCatalog />
    </Suspense>
  );
}


