'use client';

import type { ReactNode } from 'react';
import Link from 'next/link';
import { usePathname, useRouter } from 'next/navigation';
import { Badge, Button, Menu } from 'antd';
import {
  AppstoreOutlined,
  AuditOutlined,
  DashboardOutlined,
  MenuFoldOutlined,
  MenuUnfoldOutlined,
  ShopOutlined,
  ShoppingOutlined,
  UserOutlined,
} from '@ant-design/icons';
import { useUiStore } from '@/lib/ui-store';
import { useOwnerCategories } from './hooks';
import { AdminUserMenu } from '@/components/shared/AdminUserMenu';
import { AdminNotificationBell } from '@/components/shared/AdminNotificationBell';
import styles from './Owner.module.scss';

const navigation = [
  ['/owner', 'Tổng quan', DashboardOutlined],
  ['/owner/categories', 'Danh mục được giao', AppstoreOutlined],
  ['/owner/products', 'Sản phẩm & tồn kho', ShoppingOutlined],
  ['/owner/orders', 'Duyệt nhóm đơn hàng', AuditOutlined],
  ['/owner/account', 'Thông tin tài khoản', UserOutlined],
] as const;

export function OwnerShell({ children }: { children: ReactNode }) {
  const pathname = usePathname();
  const router = useRouter();
  const { collapsed, toggleSidebar } = useUiStore();

  // Lấy dữ liệu danh mục của PO để tính tổng số nhóm đơn chờ duyệt thời gian thực
  const categoriesQuery = useOwnerCategories();
  const totalPendingGroups =
    categoriesQuery.data?.reduce(
      (sum, category) => sum + (category.pendingGroupCount ?? 0),
      0
    ) ?? 0;

  return (
    <div className={`${styles.shell} ${collapsed ? styles.collapsed : ''}`}>
      {/* SIDEBAR PRODUCT OWNER */}
      <aside className={styles.sidebar}>
        <Link href="/owner" className={styles.brand}>
          <div className={styles.brandIconWrapper}>
            <span className={styles.brandIconText}>PO</span>
          </div>
          {!collapsed && (
            <div className={styles.brandInfo}>
              <span className={styles.brandTitle}>iStore</span>
              <span className={styles.brandSubtitle}>Product Owner</span>
            </div>
          )}
        </Link>

        <Menu
          mode="inline"
          onClick={({ key }) => router.push(key)}
          inlineCollapsed={collapsed}
          selectedKeys={[
            navigation.find(([url]) => (url === '/owner' ? pathname === url : pathname.startsWith(url)))?.[0] ?? '',
          ]}
          items={navigation.map(([url, label, Icon]) => {
            const isOrders = url === '/owner/orders';

            return {
              key: url,
              title: label,
              'aria-label': label,
              icon:
                collapsed && isOrders && totalPendingGroups > 0 ? (
                  <Badge count={totalPendingGroups} size="small" offset={[4, -4]} overflowCount={99}>
                    <Icon />
                  </Badge>
                ) : (
                  <Icon />
                ),
              label: (
                <div className={styles.navItemRow}>
                  <Link href={url} className={styles.navLink}>
                    {label}
                  </Link>
                  {!collapsed && isOrders && (
                    <span
                      className={totalPendingGroups > 0 ? styles.sidebarBadge : styles.sidebarBadgeZero}
                      title={
                        totalPendingGroups > 0
                          ? `${totalPendingGroups} nhóm đơn chờ phê duyệt`
                          : 'Hiện không có nhóm đơn chờ duyệt'
                      }
                    >
                      {totalPendingGroups > 99 ? '99+' : totalPendingGroups}
                    </span>
                  )}
                </div>
              ),
            };
          })}
        />

        <div className={styles.sidebarNote}>
          Phân hệ Product Owner<br />
          Quản lý danh mục &amp; phê duyệt nhóm đơn
        </div>
      </aside>

      {/* WORKSPACE CONTENT AREA */}
      <div className={styles.workspace}>
        {/* HEADER TOPBAR */}
        <header className={styles.header}>
          <div className={styles.headerLeft}>
            <Button
              type="text"
              icon={collapsed ? <MenuUnfoldOutlined /> : <MenuFoldOutlined />}
              aria-label={collapsed ? 'Mở rộng menu' : 'Thu gọn menu'}
              onClick={toggleSidebar}
            />
            <span className={styles.workspaceTitle}>Không gian Product Owner</span>
            <span className={styles.headerTitleTag}>PO Portal</span>
          </div>

          <div className={styles.headerActions}>
            {/* Nút hành động nhanh duyệt đơn nếu có nhóm đơn chờ */}
            {totalPendingGroups > 0 && (
              <Link href="/owner/orders?status=PENDING" className={styles.pendingAlertBtn}>
                <AuditOutlined />
                <span>Duyệt {totalPendingGroups} nhóm đơn</span>
              </Link>
            )}

            {/* Nút xem giao diện cửa hàng */}
            <Link href="/products" target="_blank" className={styles.storeLinkBtn}>
              <ShopOutlined />
              <span>Xem cửa hàng</span>
            </Link>

            {/* Chuông thông báo realtime */}
            <AdminNotificationBell />

            {/* Menu người dùng xịn sò */}
            <AdminUserMenu />
          </div>
        </header>

        {/* MAIN BODY */}
        <main className={styles.content}>{children}</main>
      </div>
    </div>
  );
}
