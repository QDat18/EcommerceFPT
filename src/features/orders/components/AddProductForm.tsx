'use client';
import { Button, InputNumber, Select, Tooltip } from 'antd';
import { Controller, useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import type { Product } from '@/features/products/types';
import { addProductSchema } from '../schema';
import { formatMoney } from '@/lib/format';
import styles from './Purchase.module.scss';

export function AddProductForm({ products, loading, busy, label, search, add }: {
  products?: Product[]; loading: boolean; busy: boolean; label: string;
  search: (keyword: string) => void; add: (productId: number, quantity: number) => Promise<unknown>;
}) {
  const { control, handleSubmit, formState: { errors, isValid } } = useForm({ resolver: zodResolver(addProductSchema), defaultValues: { productId: null as number | null, quantity: 1 }, mode: 'onChange' });
  return <form onSubmit={handleSubmit(async values => { try { await add(values.productId!, values.quantity); } catch { /* Parent mutation displays the original API error. */ } })}>
    <div className={styles.addRow}>
      <Controller name="productId" control={control} render={({ field }) => <Select {...field} showSearch filterOption={false} onSearch={search} disabled={busy} loading={loading} className={styles.productSelect} placeholder="Tìm sản phẩm" aria-label={label} status={errors.productId ? 'error' : undefined}
        options={products?.map(product => ({ value: product.id, label: `${product.name} · ${formatMoney(product.price)} · ${product.status !== 'ACTIVE' ? 'Ngừng bán' : product.stock ? 'Còn '+product.stock : 'Hết hàng'}`, disabled: product.status !== 'ACTIVE' || product.stock === 0 }))} />} />
      <Controller name="quantity" control={control} render={({ field }) => <Tooltip title="Số lượng nguyên từ 1 đến 99. Thêm trùng sẽ cộng vào cùng một dòng."><InputNumber {...field} min={1} max={99} aria-label="Số lượng thêm" disabled={busy} status={errors.quantity ? 'error' : undefined} /></Tooltip>} />
      <Tooltip title="Chọn sản phẩm đang bán, còn hàng và nhập số lượng hợp lệ."><span><Button htmlType="submit" disabled={busy || !isValid} loading={busy}>Thêm</Button></span></Tooltip>
    </div>
    {(errors.productId || errors.quantity) && <p className={styles.errorText} role="alert">{errors.productId?.message || errors.quantity?.message}</p>}
  </form>;
}
