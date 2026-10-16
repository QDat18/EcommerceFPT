'use client';

import { useEffect, useMemo, useRef, useState } from 'react';
import { useRouter } from 'next/navigation';
import { App, Badge, Button, Empty, Popover, Tag } from 'antd';
import {
  BellOutlined,
  CheckCircleOutlined,
  ClockCircleOutlined,
  ReloadOutlined,
  RightOutlined,
  ShoppingOutlined,
} from '@ant-design/icons';
import { formatDateTime, formatMoney } from '@/lib/format';
import { usePendingOrders } from '@/features/orders/hooks';
import type { Order } from '@/features/orders/types';
import styles from './AdminShell.module.scss';

export function AdminNotificationBell() {
  const router = useRouter();
  const { notification } = App.useApp();
  const [open, setOpen] = useState(false);

  // Poll pending orders every 10 seconds for realtime notifications
  const query = usePendingOrders(10_000);
  const pendingCount = query.data?.totalElements ?? 0;
  const pendingOrders: Order[] = useMemo(
    () => query.data?.content ?? [],
    [query.data?.content]
  );

  // Track previous count to notify on newly created pending orders
  const prevCountRef = useRef<number | null>(null);

  useEffect(() => {
    if (query.data && prevCountRef.current !== null) {
      if (pendingCount > prevCountRef.current) {
        const latestOrder = pendingOrders[0];
        const newCount = pendingCount - prevCountRef.current;

        notification.info({
          message: 'Có đơn hàng mới chờ duyệt!',
          description: latestOrder
            ? `Đơn hàng #${latestOrder.id} vừa được tạo (${formatMoney(
                latestOrder.totalAmount
              )}). Có ${newCount} đơn mới cần kiểm tra.`
            : `Hệ thống vừa ghi nhận ${newCount} đơn hàng mới cần phê duyệt.`,
          placement: 'topRight',
          duration: 6,
          btn: latestOrder ? (
            <Button
              type="primary"
              size="small"
              onClick={() => {
                notification.destroy();
                router.push(`/admin/orders?keyword=${latestOrder.id}`);
              }}
            >
              Xem đơn ngay
            </Button>
          ) : undefined,
        });
      }
    }

    if (query.data) {
      prevCountRef.current = pendingCount;
    }
  }, [query.data, pendingCount, pendingOrders, notification, router]);

  const handleOrderClick = (orderId: number) => {
    setOpen(false);
    router.push(`/admin/orders?keyword=${orderId}`);
  };

  const handleViewAll = () => {
    setOpen(false);
    router.push('/admin/orders?status=PENDING');
  };

  const popoverContent = (
    <div className={styles.notificationPopover}>
      <div className={styles.notifHeader}>
        <div className={styles.notifTitleGroup}>
          <span className={styles.notifTitle}>Thông báo đơn hàng</span>
          {pendingCount > 0 ? (
            <span className={styles.notifBadgeTag}>{pendingCount} chờ duyệt</span>
          ) : (
            <Tag color="success">Đã hoàn tất</Tag>
          )}
        </div>
        <Button
          type="text"
          size="small"
          icon={<ReloadOutlined spin={query.isFetching} />}
          onClick={() => query.refetch()}
          title="Làm mới danh sách"
        />
      </div>

      <div className={styles.notifList}>
        {pendingCount === 0 ? (
          <div className={styles.emptyNotif}>
            <Empty
              image={<CheckCircleOutlined className={styles.emptyNotifIcon} />}
              description="Không có đơn hàng nào đang chờ duyệt."
            />
          </div>
        ) : (
          pendingOrders.map((order) => (
            <div
              key={order.id}
              className={styles.notifItem}
              onClick={() => handleOrderClick(order.id)}
            >
              <div className={styles.notifIcon}>
                <ShoppingOutlined />
              </div>
              <div className={styles.notifContent}>
                <div className={styles.notifItemRow}>
                  <span className={styles.notifOrderCode}>Đơn hàng #{order.id}</span>
                  <span className={styles.notifTime}>
                    {formatDateTime(order.createdAt, 'vietnam')}
                  </span>
                </div>
                <div className={styles.notifDetails}>
                  Khách hàng #{order.customerId} · {order.items?.length ?? 0} sản phẩm
                </div>
                <div className={styles.notifStatusRow}>
                  <span className={styles.notifAmount}>{formatMoney(order.totalAmount)}</span>
                  <Tag color="orange" className={styles.notifStatusTag}>
                    <ClockCircleOutlined /> Chờ duyệt
                  </Tag>
                </div>
              </div>
            </div>
          ))
        )}
      </div>

      {pendingCount > 0 && (
        <div className={styles.notifFooter}>
          <a
            role="button"
            tabIndex={0}
            className={styles.viewAllLink}
            onClick={handleViewAll}
            onKeyDown={(e) => {
              if (e.key === 'Enter' || e.key === ' ') handleViewAll();
            }}
          >
            Xem tất cả {pendingCount} đơn hàng chờ duyệt <RightOutlined />
          </a>
        </div>
      )}
    </div>
  );

  return (
    <Popover
      trigger="click"
      open={open}
      onOpenChange={setOpen}
      placement="bottomRight"
      content={popoverContent}
      arrow={false}
    >
      <button
        type="button"
        className={`${styles.bellTriggerBtn} ${open ? styles.bellActive : ''}`}
        aria-label="Thông báo đơn hàng"
        title="Thông báo đơn hàng chờ duyệt"
      >
        <Badge count={pendingCount} overflowCount={99} size="small" offset={[-2, 2]}>
          <BellOutlined />
        </Badge>
      </button>
    </Popover>
  );
}
