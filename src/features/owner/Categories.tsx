'use client';

import Link from 'next/link';
import { Button, Empty, Skeleton, Tag, Tooltip } from 'antd';
import {
  AppstoreOutlined,
  AuditOutlined,
  ReloadOutlined,
  ShoppingOutlined,
} from '@ant-design/icons';
import { useOwnerCategories } from './hooks';
import { ErrorNotice } from '@/features/orders/components/PurchaseShared';
import styles from './Owner.module.scss';

export function OwnerCategories() {
  const query = useOwnerCategories();

  return (
    <section>
      <div className={styles.heading}>
        <div>
          <div className={styles.eyebrow}>PHẠM VI QUẢN LÝ</div>
          <h1>Danh mục được giao</h1>
          <p>
            Phân công do ADMIN quản lý. Trách nhiệm với nhóm đơn cũ được giữ khi phân công thay đổi.
          </p>
        </div>
        <div className={styles.actions}>
          <Tooltip title="Tải lại danh sách danh mục phân công">
            <Button
              icon={<ReloadOutlined />}
              loading={query.isFetching}
              onClick={() => query.refetch()}
            >
              Cập nhật
            </Button>
          </Tooltip>
        </div>
      </div>

      <ErrorNotice error={query.error} retry={() => query.refetch()} />

      {query.isPending ? (
        <Skeleton active />
      ) : query.data && !query.data.length ? (
        <div className={styles.panel}>
          <Empty description="Bạn chưa được giao danh mục nào. Vui lòng liên hệ Quản trị viên (ADMIN) để được phân công." />
        </div>
      ) : (
        <div className={styles.categoryGrid}>
          {query.data?.map((c) => (
            <article className={styles.categoryCard} key={c.id}>
              <div className={styles.categoryTopRow}>
                <div className={styles.categoryIcon}>
                  <AppstoreOutlined />
                </div>
                <Tag color={c.status === 'ACTIVE' ? 'green' : 'default'}>
                  {c.status === 'ACTIVE' ? 'Đang hoạt động' : 'Ngừng hoạt động'}
                </Tag>
              </div>

              <div className={styles.categoryTitleRow}>
                <h2>{c.name}</h2>
                <span className={styles.muted}>Mã danh mục #{c.id}</span>
              </div>

              <div className={styles.categoryStats}>
                <div className={styles.categoryStatCol}>
                  <strong>{c.productCount}</strong>
                  <span>Sản phẩm</span>
                </div>
                <div className={styles.categoryStatCol}>
                  <strong>{c.pendingGroupCount}</strong>
                  <span>Chờ bạn duyệt</span>
                </div>
              </div>

              <div className={styles.categoryActions}>
                <Link href={`/owner/products?categoryId=${c.id}`}>
                  <Button icon={<ShoppingOutlined />}>Quản lý SP</Button>
                </Link>
                <Link href="/owner/orders?status=PENDING">
                  <Button type="primary" icon={<AuditOutlined />}>
                    Xem đơn ({c.pendingGroupCount})
                  </Button>
                </Link>
              </div>
            </article>
          ))}
        </div>
      )}
    </section>
  );
}
