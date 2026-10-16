'use client';

import type { ReactNode } from 'react';
import Link from 'next/link';
import { usePathname, useRouter } from 'next/navigation';
import { Badge, Button, Menu } from 'antd';
import {
  AppstoreOutlined,
  BarChartOutlined,
  DashboardOutlined,
  MailOutlined,
  MenuFoldOutlined,
  MenuUnfoldOutlined,
  PartitionOutlined,
  ShoppingOutlined,
  TagOutlined,
  TeamOutlined,
  UserSwitchOutlined,
} from '@ant-design/icons';
import { useUiStore } from '@/lib/ui-store';
import { useSession } from '@/features/auth/hooks';
import { usePendingOrders } from '@/features/orders/hooks';
import { useFailedEmailsCount } from '@/features/emails/hooks';
import { AdminUserMenu } from './AdminUserMenu';
import { AdminNotificationBell } from './AdminNotificationBell';
import styles from './AdminShell.module.scss';

const navigation = [
  ['/admin/dashboard', 'Dashboard', DashboardOutlined],
  ['/admin/products', 'Sản phẩm', AppstoreOutlined],
  ['/admin/customers', 'Khách hàng', TeamOutlined],
  ['/admin/orders', 'Đơn hàng', ShoppingOutlined],
  ['/admin/vouchers', 'Voucher', TagOutlined],
  ['/admin/users', 'Phân quyền', UserSwitchOutlined],
  ['/admin/po-assignments', 'Phân công PO', PartitionOutlined],
  ['/admin/emails', 'Mail lỗi', MailOutlined],
  ['/admin/reports', 'Báo cáo', BarChartOutlined],
] as const;

export function AdminShell({ children }: { children: ReactNode }) {
  const { user } = useSession();
  const visibleNavigation =
    user?.role === 'PRODUCT_OWNER'
      ? navigation.filter(
          ([path]) =>
            path === '/admin/orders' ||
            path === '/admin/dashboard' ||
            path === '/admin/products'
        )
      : navigation;
  const pathname = usePathname();
  const router = useRouter();
  const { collapsed, toggleSidebar } = useUiStore();

  // Realtime pending approval orders count for sidebar badge and header notification
  const pendingOrdersQuery = usePendingOrders(10_000);
  const pendingCount = pendingOrdersQuery.data?.totalElements ?? 0;

  // Realtime failed emails count for sidebar badge
  const failedEmailsCount = useFailedEmailsCount(10_000);

  return (
    <div className={`${styles.shell} ${collapsed ? styles.collapsed : ''}`}>
      <aside className={styles.sidebar}>
        <Link
          href={user?.role === 'PRODUCT_OWNER' ? '/admin/orders' : '/admin/dashboard'}
          className={styles.brand}
        >
          {collapsed ? 'iS' : 'iStore'}
          <span>Không gian quản trị</span>
        </Link>

        <Menu
          mode="inline"
          onClick={({ key }) => router.push(key)}
          inlineCollapsed={collapsed}
          selectedKeys={[
            visibleNavigation.find(([path]) => pathname.startsWith(path))?.[0] ?? '',
          ]}
          items={visibleNavigation.map(([path, label, Icon]) => {
            const isOrders = path === '/admin/orders';
            const isEmails = path === '/admin/emails';

            let badgeCount = 0;
            let badgeTitle = '';

            if (isOrders) {
              badgeCount = pendingCount;
              badgeTitle =
                pendingCount > 0
                  ? `${pendingCount} đơn hàng chờ duyệt`
                  : 'Hiện không có đơn hàng chờ duyệt';
            } else if (isEmails) {
              badgeCount = failedEmailsCount;
              badgeTitle =
                failedEmailsCount > 0
                  ? `${failedEmailsCount} email gửi lỗi cần xử lý`
                  : 'Không có email lỗi';
            }

            const hasActiveBadge = isOrders || isEmails;

            return {
              key: path,
              title: label,
              'aria-label': label,
              icon:
                collapsed && hasActiveBadge && badgeCount > 0 ? (
                  <Badge count={badgeCount} size="small" offset={[4, -4]} overflowCount={99}>
                    <Icon />
                  </Badge>
                ) : (
                  <Icon />
                ),
              label: (
                <div className={styles.navItemRow}>
                  <Link href={path} className={styles.navLink}>
                    {label}
                  </Link>
                  {!collapsed && hasActiveBadge && (
                    <span
                      className={badgeCount > 0 ? styles.sidebarBadge : styles.sidebarBadgeZero}
                      title={badgeTitle}
                    >
                      {badgeCount > 99 ? '99+' : badgeCount}
                    </span>
                  )}
                </div>
              ),
            };
          })}
        />
        <div className={styles.footer}>Hệ thống · Vận hành</div>
      </aside>

      <div className={styles.workspace}>
        <header className={styles.header}>
          <Button
            type="text"
            aria-label={collapsed ? 'Mở menu' : 'Thu gọn menu'}
            onClick={toggleSidebar}
            icon={collapsed ? <MenuUnfoldOutlined /> : <MenuFoldOutlined />}
          />
          <span>Không gian quản trị</span>

          <div className={styles.actions}>
            <AdminNotificationBell />
            <AdminUserMenu />
          </div>
        </header>

        <main className={styles.content}>{children}</main>
      </div>
    </div>
  );
}
