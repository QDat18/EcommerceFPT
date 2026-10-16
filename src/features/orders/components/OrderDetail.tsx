'use client';
import { useEffect, useMemo, useState } from 'react';
import Link from 'next/link';
import { Alert, Button, Empty, InputNumber, Popconfirm, Skeleton, Tooltip } from 'antd';
import { DeleteOutlined, InfoCircleOutlined } from '@ant-design/icons';
import debounce from 'lodash/debounce';
import { Controller, useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { quantityFormSchema } from '../schema';
import { AddProductForm } from './AddProductForm';
import { canCheckoutOrder, orderNote, orderActor } from '../status-rules';
import { useOrder, useOrderHistory, useCustomer, useEditOrder } from '../hooks';
import { useProduct, useProducts } from '@/features/products/hooks';
import { useSession } from '@/features/auth/hooks';
import { useReceipt, useCheckout, useCountdown } from '@/features/payments/hooks';
import { ErrorNotice, OrderBadge, ProductPhoto } from './PurchaseShared';
import { formatMoney, formatDateTime } from '@/lib/format';
import styles from './Purchase.module.scss';
import details from './OrderDetail.module.scss';
import { InvoiceActions } from './InvoiceActions';
import { ApprovalGroups } from './ApprovalGroups';
import { useApprovalGroups, useAcceptApprovedGroups } from '../management-hooks';
function QuantityEditor({ quantity, disabled, name, save }: { quantity: number; disabled: boolean; name: string; save: (value: number) => Promise<unknown> }) {
  const { control, handleSubmit, reset, formState: { errors, isDirty, isValid } } = useForm({ resolver: zodResolver(quantityFormSchema), mode: 'onChange', defaultValues: { quantity } });
  return <form onSubmit={handleSubmit(async values => { try { await save(values.quantity); } catch { reset({ quantity }); } })}><div className={styles.quantityRow}>
    <Controller name="quantity" control={control} render={({ field }) => <InputNumber {...field} min={1} max={99} aria-label={`Số lượng ${name}`} disabled={disabled} status={errors.quantity ? 'error' : undefined} />} />
    <Tooltip title="Lưu số lượng mới. Hệ thống kiểm tra tồn kho và tính lại đơn."><Button htmlType="submit" disabled={disabled || !isDirty || !isValid}>Lưu</Button></Tooltip></div>
    {errors.quantity && <p className={styles.errorText} role="alert">{errors.quantity.message}</p>}</form>;
}
function OrderProduct({ id, name }: { id: number; name: string }) {
  const product = useProduct(id);
  return <div className={styles.cartProduct}>{product.data && <ProductPhoto key={`${id}-${product.data.imageUrl}`} product={product.data} compact />}<div><Link href={`/products/${id}`}>{name}</Link><p className={styles.muted}>Mã sản phẩm #{id}</p></div></div>;
}
export function OrderDetail({ id }: { id: number }) {
  const { user } = useSession(); const receipt = useReceipt(id); const order = useOrder(id, receipt.data?.expiresAt); const history = useOrderHistory(id); const customer = useCustomer(user?.role === 'PRODUCT_OWNER' ? null : order.data?.customerId ?? null);
  const edit = useEditOrder(id); const checkout = useCheckout(id); const countdown = useCountdown(receipt.data?.expiresAt);
  const approvalGroups = useApprovalGroups(id); const acceptPartial = useAcceptApprovedGroups(id);
  const [keyword, setKeyword] = useState('');
  const products = useProducts({ page: 0, size: 20, keyword }); const search = useMemo(() => debounce((value: string) => setKeyword(value), 300), []); useEffect(() => () => search.cancel(), [search]);
  const refetch = order.refetch; useEffect(() => { if (countdown.expired) void refetch(); }, [countdown.expired, refetch]);
  if (!Number.isSafeInteger(id) || id < 1) return <Empty description="Mã đơn không hợp lệ." />;
  if (order.isPending) return <Skeleton active />; if (!order.data) return <ErrorNotice error={order.error} retry={() => order.refetch()} />; const data = order.data;
  const buyer = user?.role === 'USER' || user?.role === 'ADMIN'; const editable = data.status === 'PENDING' && buyer; const payable = canCheckoutOrder(data) && buyer; const busy = edit.isPending || checkout.isPending || acceptPartial.isPending;
  const groups = approvalGroups.data ?? []; const approvedGroups = groups.filter(g => g.status === 'APPROVED'); const rejectedGroups = groups.filter(g => g.status === 'REJECTED'); const isPartialApproved = data.status === 'PENDING' && approvedGroups.length > 0 && rejectedGroups.length > 0;
  const events = history.data?.slice().sort((a, b) => a.createdAt.localeCompare(b.createdAt)) ?? []; const cancelled = events.filter(event => event.newStatus === 'CANCELLED').at(-1);
  return <section className={details.page}><ErrorNotice error={order.error} retry={() => order.refetch()} /><Link href="/orders">← Đơn hàng</Link><div className={`${styles.pageHeading} ${details.heading}`}><div><p className={styles.eyebrow}>ĐƠN HÀNG CỦA BẠN</p><h1>Đơn hàng #{data.id}</h1><p className={styles.muted}>Tạo lúc {formatDateTime(data.createdAt, 'vietnam')}</p></div><div className={details.headerActions}><OrderBadge status={data.status} /><InvoiceActions key={data.id} id={data.id} available={['PAID', 'CONFIRMED', 'COMPLETED'].includes(data.status)} /></div></div>
    {data.status === 'PAID' || Boolean(data.paidAt) || data.status === 'COMPLETED' ? <Alert type="success" showIcon title="Thanh toán đã được xác nhận" description={`Thời điểm thanh toán: ${formatDateTime(data.paidAt, 'utc')}. Email xác nhận được hệ thống gửi riêng.`} /> : data.status === 'CANCELLED' ? <Alert type="warning" showIcon title="Đơn hàng đã hủy" description={cancelled ? orderNote(cancelled.reason || cancelled.note) : 'Đơn đã bị hủy. Tồn kho được hệ thống hoàn lại theo trạng thái thực tế.'} /> : null}
    <div className={details.overview}><div><span>Giá trị đơn hàng</span><strong>{formatMoney(data.totalAmount)}</strong></div><div><span>Sản phẩm đã đặt</span><strong>{data.items.reduce((sum, item) => sum + item.quantity, 0)} <small>sản phẩm</small></strong></div><div><span>Phương thức thanh toán</span><strong>{({ CASH: 'Tiền mặt', VNPAY: 'VNPay', DEMO_BANK: 'Chuyển khoản', DEMO_WALLET: 'Ví điện tử', MOCK: 'Thanh toán demo' } as Record<string, string>)[data.paymentMethod ?? ''] ?? (data.paymentMethod || 'Chưa chọn')}</strong></div></div><div className={details.grid}><div>
      {isPartialApproved && buyer && (
        <Alert
          type="warning"
          showIcon
          className={details.partialAlert}
          message="Một số nhóm sản phẩm bị từ chối duyệt"
          description={
            <div>
              <p className={details.partialDesc}>
                Sản phẩm thuộc nhóm <strong>{rejectedGroups.map(g => g.categoryName).join(', ')}</strong> đã bị từ chối phê duyệt
                {rejectedGroups.some(g => g.note) ? ` (Lý do: ${rejectedGroups.map(g => g.note).filter(Boolean).join('; ')})` : ''}.
                Bạn có muốn tiếp tục mua các sản phẩm đã được phê duyệt (<strong>{approvedGroups.map(g => g.categoryName).join(', ')}</strong>) không?
              </p>
              <div className={details.partialButtons}>
                <Popconfirm
                  title="Xác nhận tiếp tục mua các sản phẩm đã được duyệt?"
                  description="Các sản phẩm bị từ chối sẽ được loại bỏ khỏi đơn hàng và tổng tiền thanh toán sẽ được tính lại."
                  onConfirm={() => acceptPartial.mutateAsync()}
                >
                  <Button type="primary" loading={acceptPartial.isPending}>
                    Có, tiếp tục mua phần được duyệt
                  </Button>
                </Popconfirm>
                <Popconfirm
                  title="Hủy toàn bộ đơn hàng?"
                  description="Đơn hàng sẽ bị hủy hoàn toàn và tồn kho của tất cả sản phẩm sẽ được hoàn lại."
                  onConfirm={() => edit.mutateAsync({ action: 'cancel' })}
                >
                  <Button danger disabled={acceptPartial.isPending || busy}>
                    Không, hủy toàn bộ đơn
                  </Button>
                </Popconfirm>
              </div>
            </div>
          }
        />
      )}
      <section className={styles.panel}><h2>Sản phẩm trong đơn</h2><ErrorNotice error={edit.error} /><div className={styles.tableScroll}><table className={styles.table}><thead><tr><th>Sản phẩm</th><th>Đơn giá</th><th>Số lượng</th><th>Thành tiền</th>{editable && <th />}</tr></thead><tbody>{data.items.map(item => <tr key={item.productId}><td><OrderProduct id={item.productId} name={item.productName} /></td><td>{formatMoney(item.unitPrice)}</td><td>{editable ? <QuantityEditor key={`${item.productId}:${item.quantity}`} quantity={item.quantity} disabled={busy} name={item.productName} save={value => edit.mutateAsync({ action: 'update', productId: item.productId, quantity: value })} /> : item.quantity}</td><td>{formatMoney(item.subtotal)}</td>{editable && <td><Tooltip title="Xóa dòng và hoàn lại tồn kho"><Popconfirm title={`Xóa ${item.productName} khỏi đơn?`} onConfirm={() => edit.mutateAsync({ action: 'remove', productId: item.productId })}><Button danger disabled={busy} icon={<DeleteOutlined />} aria-label={`Xóa ${item.productName}`} /></Popconfirm></Tooltip></td>}</tr>)}</tbody></table></div>
      {!data.items.length && <Empty description="Đơn chưa có sản phẩm. Thêm ít nhất một sản phẩm trước khi thanh toán." />}
      {editable && <><h3>Thêm sản phẩm</h3><AddProductForm products={products.data?.content} loading={products.isFetching} busy={busy} label="Chọn sản phẩm thêm vào đơn" search={search} add={(productId, quantity) => edit.mutateAsync({ action: 'add', productId, quantity })} /><ErrorNotice error={products.error} retry={() => products.refetch()} /></>}
      {!editable && <p className={styles.muted}><InfoCircleOutlined /> Đơn hiện chỉ được xem; sản phẩm chỉ sửa khi đơn mới tạo.</p>}
      <div className={styles.totalRow}><span>Tạm tính</span><strong>{formatMoney(data.items.reduce((sum, item) => sum + item.subtotal, 0))}</strong></div><div className={styles.totalRow}><span>Giảm giá {data.voucherCode && `(${data.voucherCode})`}</span><strong>{formatMoney(data.discountAmount ?? 0)}</strong></div><div className={styles.totalRow}><span>Tổng thanh toán</span><strong>{formatMoney(data.totalAmount)}</strong></div>
    </section></div>
      <aside className={details.sidebar}><ApprovalGroups id={id} pending={data.status==='PENDING'} /><section className={styles.panel}><h2>Thông tin đơn</h2><p>Khách hàng: {customer.data?.name || `#${data.customerId}`}</p><ErrorNotice error={customer.error} retry={() => customer.refetch()} /><p className={styles.muted}>Email: <a href={`mailto:${customer.data?.email}`}>{customer.data?.email}</a></p><div className={styles.totalRow}><span>Số tiền</span><strong>{formatMoney(data.totalAmount)}</strong></div><ErrorNotice error={checkout.error} />
        {payable && <><Tooltip title={data.items.length && data.totalAmount > 0 ? 'Gửi yêu cầu thanh toán, đơn sẽ không sửa được sau bước này.' : 'Thêm sản phẩm có giá trị trước khi thanh toán.'}><span className={styles.buttonWrap}><Popconfirm title={`Thanh toán đơn #${data.id}?`} description={`Số tiền ${formatMoney(data.totalAmount)}. Sau khi gửi, đơn chuyển sang chờ thanh toán.`} onConfirm={() => checkout.mutateAsync(false)} disabled={!data.items.length || data.totalAmount <= 0 || busy}><Button type="primary" block size="large" loading={checkout.isPending} disabled={busy || !data.items.length || data.totalAmount <= 0}>Gửi yêu cầu thanh toán</Button></Popconfirm></span></Tooltip></>}
        {editable && <><Popconfirm title="Hủy đơn và hoàn lại tồn kho?" onConfirm={() => edit.mutateAsync({ action: 'cancel' })}><Button danger block className={styles.spaced} disabled={busy}>Hủy đơn hàng</Button></Popconfirm></>}
        {data.status === 'PENDING' && data.approvalStatus !== 'APPROVED' && !isPartialApproved && <Alert type="info" showIcon title="Chờ ADMIN/PO duyệt đơn" description="Bạn có thể sửa sản phẩm khi đơn còn mới tạo. Sau khi được duyệt, bạn mới được gửi yêu cầu thanh toán. Nếu sửa sản phẩm sau duyệt, đơn phải được duyệt lại." />}
        {data.status === 'PENDING' && isPartialApproved && <Alert type="warning" showIcon title="Cần bạn xác nhận đơn hàng" description="Một số sản phẩm bị từ chối duyệt. Vui lòng xác nhận tiếp tục mua các sản phẩm được duyệt hoặc hủy đơn ở thông báo phía trên." />}
        {payable && <Alert type="success" showIcon title="Đơn đã được duyệt" description="Kiểm tra số tiền rồi gửi yêu cầu thanh toán. Nếu thay đổi sản phẩm, đơn cần được duyệt lại." />}
        {data.status === 'AWAITING_PAYMENT' && <>{receipt.data ? <><p className={styles.muted}>Mã giao dịch #{receipt.data.paymentId}</p><p>Số tiền: {formatMoney(receipt.data.amount)}</p><Tooltip title="Thời hạn lấy từ giao dịch của hệ thống; hết giờ sẽ chờ hệ thống xác nhận hủy."><div className={styles.countdown}>{countdown.text}</div></Tooltip><p className={styles.muted}>Hạn: {formatDateTime(receipt.data.expiresAt, 'vietnam')}</p>{countdown.expired ? <Alert type="warning" title="Đã hết thời hạn thanh toán" description="Đang chờ hệ thống cập nhật kết quả. Bấm tải lại để xem trạng thái mới nhất." /> : <Button type="primary" block href={`/payment/${receipt.data.paymentId}?orderId=${data.id}`}>Mở trang thanh toán</Button>}</> : <Alert type="warning" title="Chưa có biên nhận trên thiết bị này" description="Khôi phục bằng khóa đã lưu trên thiết bị đã gửi yêu cầu thanh toán. Nếu không có khóa, mở lại thiết bị đó; không tạo giao dịch mới." action={buyer && <Button loading={checkout.isPending} onClick={() => checkout.mutate(true)}>Khôi phục biên nhận</Button>} />}</>}
        <Button block className={styles.spaced} loading={order.isFetching} onClick={() => { void order.refetch(); void history.refetch(); }}>Tải lại trạng thái</Button><p className={styles.muted}>Số tiền và trạng thái lấy trực tiếp từ hệ thống. Trong thời hạn chờ thanh toán, trang tự cập nhật.</p>
      </section><section className={`${styles.panel} ${details.historyPanel}`}><div className={details.historyHeading}><h2>Lịch sử đơn & thanh toán</h2><span>{events.length} sự kiện</span></div>{history.isPending ? <Skeleton active /> : history.isError ? <ErrorNotice error={history.error} retry={() => history.refetch()} /> : !events.length ? <Empty description="Chưa có lịch sử." /> : <ol className={details.timeline} tabIndex={0} aria-label="Lịch sử đơn hàng, cuộn để xem các sự kiện">{events.map(event => <li key={event.id}><OrderBadge status={event.newStatus} /> {formatDateTime(event.createdAt, 'vietnam')} · {orderActor(event.changedBy || event.username)}<Tooltip title={orderNote(event.reason || event.note)}><p>{orderNote(event.reason || event.note)}</p></Tooltip></li>)}</ol>}</section></aside></div>
  </section>;
}

