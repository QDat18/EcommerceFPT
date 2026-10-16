'use client';

import Link from 'next/link';
import {
  Alert,
  Avatar,
  Button,
  Spin,
} from 'antd';
import {
  AppstoreOutlined,
  AuditOutlined,
  CheckCircleOutlined,
  ExclamationCircleOutlined,
  FolderOpenOutlined,
  PlusOutlined,
  RightOutlined,
  ShoppingOutlined,
} from '@ant-design/icons';
import { useSession } from '@/features/auth/hooks';
import { DashboardPage } from '@/features/dashboard/components/DashboardPage';
import { useOwnerCategories } from './hooks';
import { ErrorNotice } from '@/features/orders/components/PurchaseShared';
import styles from './Owner.module.scss';

export function OwnerOverview() {
  const { user } = useSession();
  const categoriesQuery = useOwnerCategories();

  const categories = categoriesQuery.data ?? [];
  const totalCategories = categories.length;
  const totalProducts = categories.reduce((sum, c) => sum + (c.productCount ?? 0), 0);
  const totalPendingGroups = categories.reduce(
    (sum, c) => sum + (c.pendingGroupCount ?? 0),
    0
  );

  const initialLetter = (user?.fullName || user?.username || 'P')
    .trim()
    .charAt(0)
    .toUpperCase();

  return (
    <section>
      {/* HERO WELCOME BANNER */}
      <div className={styles.heroBanner}>
        <div className={styles.heroContent}>
          <Avatar className={styles.heroAvatar}>
            {initialLetter}
          </Avatar>
          <div className={styles.heroText}>
            <div className={styles.heroGreetingRow}>
              <h1 className={styles.heroGreeting}>
                Xin chào, {user?.fullName || user?.username}!
              </h1>
              <span className={styles.heroRoleBadge}>Product Owner</span>
            </div>
            <p className={styles.heroDesc}>
              Không gian quản lý sản phẩm, theo dõi doanh thu theo thời gian thực và phê duyệt các
              nhóm đơn hàng thuộc danh mục được phân công.
            </p>
          </div>
        </div>

        {/* 3 HIGHLIGHT METRIC PILLS */}
        <div className={styles.heroStatsGrid}>
          {/* Danh mục được giao */}
          <Link href="/owner/categories" className={styles.heroStatItem}>
            <div className={styles.heroStatIcon}>
              <AppstoreOutlined />
            </div>
            <div className={styles.heroStatMeta}>
              <span className={styles.heroStatValue}>{totalCategories}</span>
              <span className={styles.heroStatLabel}>Danh mục quản lý</span>
            </div>
          </Link>

          {/* Tổng sản phẩm phụ trách */}
          <Link href="/owner/products" className={styles.heroStatItem}>
            <div className={styles.heroStatIcon}>
              <ShoppingOutlined />
            </div>
            <div className={styles.heroStatMeta}>
              <span className={styles.heroStatValue}>{totalProducts}</span>
              <span className={styles.heroStatLabel}>Sản phẩm phụ trách</span>
            </div>
          </Link>

          {/* Nhóm đơn chờ duyệt */}
          <Link
            href="/owner/orders?status=PENDING"
            className={`${styles.heroStatItem} ${
              totalPendingGroups > 0 ? styles.statItemAlert : ''
            }`}
          >
            <div className={styles.heroStatIcon}>
              {totalPendingGroups > 0 ? (
                <ExclamationCircleOutlined />
              ) : (
                <CheckCircleOutlined />
              )}
            </div>
            <div className={styles.heroStatMeta}>
              <span className={styles.heroStatValue}>{totalPendingGroups}</span>
              <span className={styles.heroStatLabel}>Nhóm đơn chờ duyệt</span>
            </div>
          </Link>
        </div>
      </div>

      {/* ERROR NOTICE NẾU CÓ LỖI TẢI DANH MỤC */}
      <ErrorNotice error={categoriesQuery.error} retry={() => categoriesQuery.refetch()} />

      {/* DANH SÁCH DANH MỤC ĐƯỢC PHÂN CÔNG */}
      <div className={styles.sectionCard}>
        <div className={styles.sectionHeader}>
          <div>
            <h2 className={styles.sectionTitle}>
              <FolderOpenOutlined />
              <span>Danh mục sản phẩm được phân công cho bạn</span>
            </h2>
            <span className={styles.sectionSubtitle}>
              Mỗi đơn hàng chứa sản phẩm thuộc danh mục dưới đây sẽ tạo một nhóm duyệt riêng cho bạn.
            </span>
          </div>

          <Link href="/owner/categories">
            <Button size="small">
              Xem tất cả ({totalCategories}) &rarr;
            </Button>
          </Link>
        </div>

        {categoriesQuery.isLoading ? (
          <Spin description="Đang tải danh mục được phân công..." />
        ) : categories.length > 0 ? (
          <div className={styles.catGrid}>
            {categories.map((cat) => {
              return (
                <Link
                  key={cat.id}
                  href={`/owner/products?categoryId=${cat.id}`}
                  className={styles.catCard}
                >
                  <div className={styles.catTopRow}>
                    <div className={styles.catIcon}>
                      <AppstoreOutlined />
                    </div>
                    <span className={styles.catNameText} title={cat.name}>
                      {cat.name}
                    </span>
                    <RightOutlined />
                  </div>

                  <div className={styles.catStatsRow}>
                    <span className={styles.catProductCount}>
                      <strong>{cat.productCount}</strong> sản phẩm
                    </span>
                    {cat.pendingGroupCount > 0 ? (
                      <span className={styles.catPendingBadge}>
                        {cat.pendingGroupCount} đơn chờ
                      </span>
                    ) : (
                      <span className={styles.catProductCount}>Đã duyệt hết</span>
                    )}
                  </div>
                </Link>
              );
            })}
          </div>
        ) : (
          categoriesQuery.isSuccess && (
            <Alert
              type="info"
              showIcon
              message="Chưa có danh mục nào được phân công"
              description="Tài khoản của bạn hiện chưa được phân công danh mục sản phẩm nào. Vui lòng liên hệ Quản trị viên (ADMIN) để được gán quyền duyệt nhóm đơn hàng."
            />
          )
        )}

        {/* HÀNH ĐỘNG NHANH CHO PRODUCT OWNER */}
        <div className={styles.quickActionsRow}>
          <Link href="/owner/orders?status=PENDING">
            <Button
              type="primary"
              icon={<AuditOutlined />}
              className={styles.quickActionBtn}
            >
              Duyệt nhóm đơn đang chờ ({totalPendingGroups})
            </Button>
          </Link>

          <Link href="/owner/products">
            <Button
              icon={<PlusOutlined />}
              className={styles.quickActionBtn}
            >
              Thêm &amp; Quản lý sản phẩm
            </Button>
          </Link>

          <Link href="/owner/categories">
            <Button
              icon={<AppstoreOutlined />}
              className={styles.quickActionBtn}
            >
              Chi tiết danh mục được giao
            </Button>
          </Link>
        </div>
      </div>

      {/* DASHBOARD THỐNG KÊ CHI TIẾT (DOANH THU, TOP SẢN PHẨM, TRẠNG THÁI ĐƠN, TỒN KHO) */}
      <DashboardPage basePath="/owner" />
    </section>
  );
}
