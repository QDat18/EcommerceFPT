'use client';
import Link from 'next/link';
import { Empty, Pagination, Select, Skeleton } from 'antd';
import { useOrderList } from '../hooks';
import { useTableQuery } from '@/lib/use-table-query';
import { ORDER_STATUSES, STATUS_META } from '../status-rules';
import { ErrorNotice, OrderBadge } from './PurchaseShared';
import { formatDateTime, formatMoney } from '@/lib/format';
import styles from './Purchase.module.scss';
export function OrderList() {
  const { page, params, update } = useTableQuery(); const query = useOrderList(page - 1, params.status || undefined);
  return <section><div className={styles.pageHeading}><div><p className={styles.eyebrow}>LỊCH SỬ MUA HÀNG</p><h1>Đơn hàng</h1></div><Link href="/products">Mua sắm →</Link></div><section className={styles.panel}><Select aria-label="Trạng thái đơn hàng" value={params.status || ''} options={[{ value: '', label: 'Tất cả trạng thái' }, ...ORDER_STATUSES.map(status => ({ value: status, label: STATUS_META[status].label }))]} onChange={status => update({ status, page: 1 })} />{query.isPending ? <Skeleton active /> : query.isError ? <ErrorNotice error={query.error} retry={() => query.refetch()} /> : !query.data?.content.length ? <Empty description="Chưa có đơn hàng ở trang này." /> : <div className={styles.tableScroll}><table className={styles.table}><thead><tr><th>Mã đơn</th><th>Trạng thái</th><th>Tổng tiền</th><th>Ngày tạo</th><th /></tr></thead><tbody>{query.data.content.map(order => <tr key={order.id}><td>#{order.id}</td><td><OrderBadge status={order.status} /></td><td>{formatMoney(order.totalAmount)}</td><td>{formatDateTime(order.createdAt, 'vietnam')}</td><td><Link href={`/orders/${order.id}`}>Xem chi tiết →</Link></td></tr>)}</tbody></table></div>}{query.data && <Pagination current={page} pageSize={20} total={query.data.totalElements} showSizeChanger={false} onChange={page => update({ page })} />}</section></section>;
}
