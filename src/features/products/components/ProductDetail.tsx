'use client';
import { useState } from 'react';
import Link from 'next/link';
import { Button, InputNumber, Skeleton, Tag, Tooltip, Empty } from 'antd';
import { useProduct, useRecommendations } from '../hooks';
import { AddCartButton, ErrorNotice, ProductPhoto } from '@/features/orders/components/PurchaseShared';
import { formatMoney } from '@/lib/format';
import styles from '@/features/orders/components/Purchase.module.scss';
function Recommendations({ id, kind, title }: { id: number; kind: 'similar' | 'frequently-bought-together'; title: string }) { const query = useRecommendations(id,kind);
  return <section className={styles.panel}><h2>{title}</h2>{query.isPending ? <Skeleton active /> : query.isError ? <ErrorNotice error={query.error} retry={() => query.refetch()} /> : !query.data?.length ? <Empty description="Chưa có sản phẩm gợi ý." />
    : <div className={styles.recommendations}>{query.data.map(product => <div key={product.id} className={styles.recommendation}><Link href={`/products/${product.id}`}><ProductPhoto key={product.imageUrl} product={product} /><h3>{product.name}</h3></Link><strong>{formatMoney(product.price)}</strong><AddCartButton product={product} /></div>)}</div>}</section>;
}
export function ProductDetail({ id }: { id: number }) { const query = useProduct(id); const [quantity,setQuantity] = useState(1);
  if (!Number.isSafeInteger(id) || id < 1) return <Empty description="Mã sản phẩm không hợp lệ." />;
  if (query.isPending) return <Skeleton active />; if (query.isError) return <ErrorNotice error={query.error} retry={() => query.refetch()} />; const product=query.data;
  return <section><Link href="/products">← Sản phẩm</Link><div className={styles.detailGrid}><ProductPhoto key={product.imageUrl} product={product} /><div className={styles.panel}>
    <p className={styles.muted}>{product.categoryName || 'Chưa phân loại'}</p><h1>{product.name}</h1><p className={styles.bigPrice}>{formatMoney(product.price)}</p><Tag color={product.status === 'ACTIVE' && product.stock > 0 ? 'green' : 'default'}>{product.status !== 'ACTIVE' ? 'Ngừng bán' : product.stock ? 'Còn hàng' : 'Hết hàng'}</Tag><p>Tồn kho: {product.stock}</p>
    <label htmlFor="product-quantity">Số lượng</label><InputNumber id="product-quantity" min={1} max={Math.max(1,Math.min(99,product.stock))} status={!Number.isInteger(quantity)||quantity<1||quantity>99?'error':undefined} value={quantity} onChange={value => setQuantity(value ?? 1)} disabled={product.status !== 'ACTIVE' || product.stock === 0} />
    <Tooltip title="Giỏ hàng chưa giữ chỗ tồn kho. Giá và tồn kho được kiểm tra lại khi tạo đơn."><p className={styles.muted}>Tối đa 99 sản phẩm mỗi dòng; số lượng phụ thuộc tồn kho hiện tại.</p></Tooltip><AddCartButton product={product} quantity={quantity} /><Button href="/cart" block className={styles.spaced}>Xem giỏ hàng</Button>
  </div></div><Recommendations id={id} kind="similar" title="Sản phẩm cùng danh mục" /><Recommendations id={id} kind="frequently-bought-together" title="Thường mua cùng" /></section>;
}
