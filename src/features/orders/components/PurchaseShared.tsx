'use client';
import { useState } from 'react';
import { Alert, Image, Button, Tooltip, App, Tag } from 'antd';
import { PictureOutlined, ShoppingCartOutlined } from '@ant-design/icons';
import { ApiError } from '@/lib/api-error';
import { useSession } from '@/features/auth/hooks';
import { useAddToCart, useCart } from '@/features/cart/hooks';
import type { Product } from '@/features/products/types';
import { STATUS_META, type OrderStatus } from '../status-rules';
import styles from './Purchase.module.scss';

export function ErrorNotice({ error, retry }: { error: Error | null; retry?: () => void }) {
  if (!error) return null;
  const fields = error instanceof ApiError ? Object.entries(error.fields) : [];
  return <Alert type="error" showIcon title="Không thực hiện được thao tác" description={<><p>{error.message}</p>{fields.length > 0 && <ul>{fields.map(([field, value]) => <li key={field}>{field === 'quantity' ? 'Số lượng' : field === 'customerId' ? 'Khách hàng' : field === 'voucherCode' ? 'Mã giảm giá' : field}: {value}</li>)}</ul>}{error instanceof ApiError && error.status === 409 && <p>Dữ liệu đang được tải lại. Kiểm tra số lượng, tồn kho và trạng thái trước khi thử lại.</p>}</>}
    action={retry && <Button onClick={retry}>Thử lại</Button>} />;
}
export function ProductPhoto({ product, compact = false }: { product: Product; compact?: boolean }) {
  const [failed, setFailed] = useState(false); const url = product.imageUrl;
  return <div className={`${styles.photo} ${compact ? styles.compactPhoto : ''}`}>{url && (/^https?:\/\//i.test(url) || /^\/(?!\/)/.test(url)) && !failed
    ? <Image src={url} alt={product.name} loading="lazy" onError={() => setFailed(true)} /> : <div className={styles.noPhoto}><PictureOutlined /><span>Chưa có hình ảnh</span></div>}</div>;
}
export function AddCartButton({ product, quantity = 1 }: { product: Product; quantity?: number }) {
  const { user } = useSession(); const cart = useCart(); const add = useAddToCart(); const { message } = App.useApp();
  const reason = !user ? 'Đăng nhập để thêm giỏ hàng.' : !cart.ready ? 'Đang chuẩn bị giỏ hàng.' : user.role === 'PRODUCT_OWNER' ? 'Vai trò quản lý sản phẩm không có quyền đặt hàng.' : product.status !== 'ACTIVE' ? 'Sản phẩm đã ngừng bán.' : product.stock <= 0 ? 'Sản phẩm đang hết hàng.' : !Number.isInteger(quantity) || quantity < 1 || quantity > 99 ? 'Số lượng phải là số nguyên từ 1 đến 99.' : undefined;
  return <><Tooltip title={reason ?? 'Thêm vào giỏ hàng của bạn.'}><span className={styles.buttonWrap}><Button type="primary" block icon={<ShoppingCartOutlined />} disabled={Boolean(reason)} loading={add.isPending}
    onClick={() => add.mutate({ productId: product.id, quantity }, { onSuccess: () => message.success('Đã thêm vào giỏ hàng.') })}>Thêm vào giỏ</Button></span></Tooltip><ErrorNotice error={add.error} /></>;
}
export function OrderBadge({ status }: { status: OrderStatus }) { const meta = STATUS_META[status]; return <Tag color={meta?.color ?? 'default'}>{meta?.label ?? status}</Tag>; }

