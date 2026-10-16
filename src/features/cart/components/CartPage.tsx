'use client';
import { useEffect, useMemo, useState } from 'react';
import Link from 'next/link';
import { useRouter } from 'next/navigation';
import { Alert, Button, Empty, Input, InputNumber, Popconfirm, Select, Skeleton, Tooltip } from 'antd';
import { DeleteOutlined } from '@ant-design/icons';
import debounce from 'lodash/debounce';
import { useSession } from '@/features/auth/hooks';
import { useCartProducts, useAddToCart } from '../hooks';
import { useProducts } from '@/features/products/hooks';
import { AddProductForm } from '@/features/orders/components/AddProductForm';
import { useCreateOrder, useCustomer, useCustomerOptions, useVoucher, useCartSync, useCartSyncError } from '@/features/orders/hooks';
import { ErrorNotice, ProductPhoto } from '@/features/orders/components/PurchaseShared';
import { formatMoney } from '@/lib/format';
import styles from '@/features/orders/components/Purchase.module.scss';

export function CartPage() {
  const { user } = useSession(); const { cart, queries } = useCartProducts(); const router=useRouter();
  const create=useCreateOrder(); const add=useAddToCart(); const voucher=useVoucher(); const sync=useCartSync(); const syncError=useCartSyncError();
  const [selectedCustomer,setSelectedCustomer]=useState<number | null>(null); const [keyword,setKeyword]=useState(''); const [code,setCode]=useState('');
  const customers=useCustomerOptions(user?.role === 'ADMIN'); const customerId=user?.role === 'USER' ? user.customerId : selectedCustomer; const customer=useCustomer(customerId);
  const options=useProducts({ page:0, size:20, keyword });
  const search=useMemo(() => debounce((value: string) => setKeyword(value),300),[]); useEffect(() => () => search.cancel(),[search]);
  const loading=!cart.ready || queries.some(query=>query.isPending);
  const valid=cart.lines.length>0 && queries.every((query,index)=>!query.isError && query.data?.status === 'ACTIVE' && query.data.stock >= cart.lines[index].quantity);
  const total=queries.reduce((sum,query,index)=>sum+(query.data?.price ?? 0)*cart.lines[index].quantity,0);
  const customerActive=customer.data?.status === 'ACTIVE';
  const reason=loading ? 'Đang kiểm tra sản phẩm.' : !cart.lines.length ? 'Giỏ hàng đang trống.' : !valid ? 'Có sản phẩm không còn bán hoặc không đủ tồn kho.' : !customerId ? 'Vui lòng chọn khách hàng.' : !customerActive ? 'Khách hàng chưa hợp lệ hoặc đã ngừng hoạt động.' : undefined;
  async function submit() { if (reason || !customerId) return; try { const order=await create.mutateAsync({ customerId, items:cart.lines, ...(code.trim() ? { voucherCode:code.trim() } : {}) }); cart.clear(); router.push(`/orders/${order.id}`); } catch { queries.forEach(query=>void query.refetch()); } }
  return <section><div className={styles.pageHeading}><div><p className={styles.eyebrow}>MUA HÀNG</p><h1>Giỏ hàng của bạn</h1><p className={styles.muted}>Kiểm tra sản phẩm và số lượng trước khi tạo đơn.</p></div><Link href="/products">Tiếp tục mua sắm →</Link></div>
    {cart.storageError&&<Alert type="warning" showIcon title="Chưa lưu được giỏ hàng" description={cart.storageError} />}<div className={styles.purchaseGrid}><div><section className={styles.panel}><h2>Thêm sản phẩm</h2><AddProductForm products={options.data?.content} loading={options.isFetching} busy={add.isPending||create.isPending} label="Chọn sản phẩm thêm vào giỏ" search={search} add={(productId,quantity)=>add.mutateAsync({productId,quantity})} /><ErrorNotice error={options.error} retry={()=>options.refetch()} /><ErrorNotice error={add.error} /></section>
    <section className={styles.panel}><h2>Sản phẩm đã chọn ({cart.lines.length})</h2>{loading ? <Skeleton active /> : !cart.lines.length ? <Empty description="Giỏ hàng chưa có sản phẩm." /> : <div className={styles.tableScroll}><table className={styles.table}><thead><tr><th>Sản phẩm</th><th>Đơn giá</th><th>Số lượng</th><th>Tạm tính</th><th /></tr></thead><tbody>{cart.lines.map((line,index)=>{const query=queries[index]; const product=query.data; return <tr key={line.productId}><td><div className={styles.cartProduct}>{product && <ProductPhoto key={`${product.id}-${product.imageUrl}`} product={product} compact />}<Link href={`/products/${line.productId}`}>{product?.name ?? `Sản phẩm #${line.productId}`}</Link></div>{query.isError&&<ErrorNotice error={query.error} retry={()=>query.refetch()} />}{product&&(product.status!=='ACTIVE'||product.stock<line.quantity)&&<p className={styles.errorText}>{product.status!=='ACTIVE'?'Đã ngừng bán':`Chỉ còn ${product.stock}; giỏ đang có ${line.quantity}.`}</p>}</td><td>{product ? formatMoney(product.price) : '—'}</td><td><Tooltip title="Số lượng 1–99. Chỉ kiểm tra tồn kho khi tạo đơn; giỏ chưa giữ hàng."><InputNumber min={1} max={99} precision={0} value={line.quantity} disabled={create.isPending} aria-label={`Số lượng ${product?.name??line.productId}`} onChange={value=>{if(value&&Number.isInteger(value)&&value>=1&&value<=99)cart.set(line.productId,value);}} /></Tooltip></td><td>{product ? formatMoney(product.price*line.quantity) : '—'}</td><td><Tooltip title="Xóa sản phẩm khỏi giỏ"><Popconfirm title="Xóa sản phẩm này khỏi giỏ?" onConfirm={()=>cart.set(line.productId,0)}><Button aria-label={`Xóa ${product?.name??line.productId}`} danger icon={<DeleteOutlined />} disabled={create.isPending} /></Popconfirm></Tooltip></td></tr>;})}</tbody></table></div>}</section></div>
    <aside className={styles.panel}><h2>Thông tin đặt hàng</h2>{user?.role==='ADMIN'?<><label>Khách hàng</label><Select showSearch optionFilterProp="label" className={styles.fullWidth} placeholder="Chọn khách hàng đang hoạt động" aria-label="Chọn khách hàng" value={customerId} onChange={setSelectedCustomer} loading={customers.isFetching} options={customers.data?.pages.flatMap(page=>page.content).filter(customer=>customer.status==='ACTIVE').map(customer=>({value:customer.id,label:customer.name+' · '+customer.email}))} /><ErrorNotice error={customers.error} retry={()=>customers.refetch()} />{customers.hasNextPage&&<Button onClick={()=>customers.fetchNextPage()} loading={customers.isFetchingNextPage}>Tải thêm khách hàng</Button>}</>:<><p>{customer.data?.name||user?.fullName||user?.username}</p><p className={styles.muted}>{customer.data?.email||user?.email}</p></>}
      <ErrorNotice error={customer.error} retry={()=>customer.refetch()} /><label htmlFor="cart-voucher">Mã giảm giá</label><div className={styles.addRow}><Input id="cart-voucher" value={code} onChange={event=>{setCode(event.target.value);voucher.reset();}} placeholder="Nhập mã nếu có" /><Button loading={voucher.isPending} disabled={!code.trim()||!total} onClick={()=>voucher.mutate({code:code.trim(),total})}>Kiểm tra</Button></div><ErrorNotice error={voucher.error} />{voucher.data&&<Alert type={voucher.data.valid?'success':'warning'} title={voucher.data.message} description={voucher.data.valid?`Giảm dự kiến ${formatMoney(voucher.data.discountAmount)}. Mã được kiểm tra lại khi tạo đơn.`:undefined} />}
      <div className={styles.totalRow}><span>Tạm tính</span><strong>{loading?'—':formatMoney(total)}</strong></div><p className={styles.muted}>Đây là giá dự kiến. Số tiền cuối cùng và giảm giá do hệ thống tính khi tạo đơn.</p><ErrorNotice error={create.error} />{create.error&&<Link href="/orders">Kiểm tra đơn hàng đã tạo trước khi thử lại →</Link>}
      {syncError&&<Alert type="warning" title="Chưa đồng bộ được giỏ hàng" description={`Giỏ vẫn được giữ trên thiết bị này. ${syncError?.message??''}`} action={<Button onClick={()=>user?.email&&sync.mutate({email:user.email,items:cart.lines})}>Thử lại</Button>} />}
      <Tooltip title={reason??'Tạo đơn sẽ giữ số lượng tồn kho và chuyển sang trang chi tiết.'}><span className={styles.buttonWrap}><Button type="primary" block size="large" loading={create.isPending} disabled={Boolean(reason)} onClick={submit}>Tạo đơn hàng</Button></span></Tooltip><p className={styles.muted}>Bạn sẽ xem lại tổng tiền trước khi gửi yêu cầu thanh toán.</p>
    </aside></div>
  </section>;
}

