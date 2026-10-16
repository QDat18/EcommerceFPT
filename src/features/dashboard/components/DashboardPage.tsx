'use client';

import { useSearchParams, useRouter } from 'next/navigation';
import Link from 'next/link';
import { Alert, Button, DatePicker, Empty, Skeleton, Tag } from 'antd';
import dayjs from 'dayjs';
import { useSession } from '@/features/auth/hooks';
import { useDashboard } from '../hooks';
import { ErrorNotice } from '@/features/orders/components/PurchaseShared';
import { formatMoney, todayVietnam } from '@/lib/format';
import { OrderStatusChart, TopProductsChart } from './DashboardCharts';
import styles from '@/features/orders/components/Management.module.scss';

export function DashboardPage({ basePath = '/admin' }: { basePath?: string }) {
  const { user } = useSession();
  const search = useSearchParams();
  const router = useRouter();

  const raw = search.get('date');
  const date = raw && /^\d{4}-\d{2}-\d{2}$/.test(raw) && dayjs(raw).format('YYYY-MM-DD') === raw ? raw : todayVietnam();
  const query = useDashboard(date);
  const d = query.data;

  const unavailable = () => (
    <Alert
      type="error"
      showIcon
      title="Không tải được dữ liệu"
      action={<Button loading={query.isFetching} onClick={() => query.refetch()}>Thử lại</Button>}
    />
  );

  return (
    <section className={styles.page}>
      <div className={styles.heading}>
        <div>
          <h1>Dashboard</h1>
          {user?.role === 'PRODUCT_OWNER' && (
            <p className={styles.muted}>
              Chỉ thống kê nhóm sản phẩm được phân công cho bạn. Giảm giá toàn đơn được phân bổ theo giá trị sản phẩm.
            </p>
          )}
          <p className={styles.muted}>Tình hình kinh doanh, đơn hàng và sản phẩm theo múi giờ Việt Nam.</p>
        </div>
        <div className={styles.actions}>
          <DatePicker
            aria-label="Ngày thống kê"
            allowClear={false}
            value={dayjs(date)}
            format="DD/MM/YYYY"
            onChange={(value) => {
              if (value) {
                router.replace(
                  `${basePath === '/owner' ? '/owner' : '/admin/dashboard'}?date=${value.format('YYYY-MM-DD')}`,
                  { scroll: false }
                );
              }
            }}
          />
          <Button loading={query.isFetching} onClick={() => query.refetch()}>Cập nhật</Button>
        </div>
      </div>

      <p className={styles.refresh}>
        Tự cập nhật mỗi 10 giây · Lần cập nhật: {query.dataUpdatedAt ? new Date(query.dataUpdatedAt).toLocaleTimeString('vi-VN') : '—'} · Thời gian xử lý: {d ? `${d.elapsedMs} ms` : '—'}
      </p>

      <ErrorNotice error={query.error} retry={() => query.refetch()} />
      {d?.partial && (
        <Alert
          className={styles.alert}
          showIcon
          type="warning"
          title="Một số phần chưa tải được. Các phần còn lại vẫn hiển thị bình thường."
        />
      )}

      <div className={styles.dashboardGrid}>
        {/* PANEL 1: REVENUE TODAY */}
        <article className={styles.panel}>
          <h2>Doanh thu trong ngày</h2>
          <p className={styles.muted}>
            Doanh thu ngày {dayjs(date).format('DD/MM/YYYY')} (Đơn đã thanh toán: PAID, CONFIRMED, COMPLETED).
          </p>
          {query.isPending ? (
            <Skeleton active />
          ) : !d || d.revenueToday === null ? (
            unavailable()
          ) : (
            <div className={styles.value}>{formatMoney(d.revenueToday)}</div>
          )}
        </article>

        {/* PANEL 2: ORDERS BY STATUS WITH DONUT CHART */}
        <article className={styles.panel}>
          <h2>Đơn hàng theo trạng thái</h2>
          <p className={styles.muted}>
            Thống kê toàn thời gian (All-time snapshot). Nhấp vào từng trạng thái để xem chi tiết.
          </p>
          {query.isPending ? (
            <Skeleton active />
          ) : !d || d.orderCountByStatus === null ? (
            unavailable()
          ) : (
            <OrderStatusChart
              orderCountByStatus={d.orderCountByStatus}
              basePath={basePath}
            />
          )}
        </article>

        {/* PANEL 3: TOP 5 SELLING PRODUCTS WITH BAR CHART */}
        <article className={styles.panel}>
          <h2>Top 5 sản phẩm bán chạy</h2>
          <p className={styles.muted}>
            Thống kê 30 ngày tính đến ngày {dayjs(date).format('DD/MM/YYYY')}.
          </p>
          {query.isPending ? (
            <Skeleton active />
          ) : !d || d.top5Products === null ? (
            unavailable()
          ) : !d.top5Products.length ? (
            <Empty description="Chưa có sản phẩm bán ra trong 30 ngày qua." />
          ) : (
            <TopProductsChart products={d.top5Products} />
          )}
        </article>

        {/* PANEL 4: LOW STOCK PRODUCTS */}
        <article className={styles.panel}>
          <h2>Sắp hết hàng</h2>
          <p className={styles.muted}>Sản phẩm đang bán, số lượng tồn kho còn từ 5 trở xuống.</p>
          {query.isPending ? (
            <Skeleton active />
          ) : !d || d.lowStockProducts === null ? (
            unavailable()
          ) : !d.lowStockProducts.length ? (
            <Empty description="Không có sản phẩm nào sắp hết hàng." />
          ) : (
            <ul className={styles.list}>
              {d.lowStockProducts.map((p) => (
                <li key={p.productId}>
                  <Link href={`/products/${p.productId}`}>{p.name}</Link>
                  <Tag color={p.stock === 0 ? 'red' : 'orange'}>
                    {p.stock === 0 ? 'Hết hàng' : `Còn ${p.stock}`}
                  </Tag>
                </li>
              ))}
            </ul>
          )}
        </article>
      </div>
    </section>
  );
}
