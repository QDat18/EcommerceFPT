'use client';

import { Button, Empty, Modal, Skeleton, Tag } from 'antd';
import {
  ClockCircleOutlined,
  UserOutlined,
  PlusCircleOutlined,
  EditOutlined,
  PictureOutlined,
  StopOutlined,
  CheckCircleOutlined,
  UploadOutlined,
  HistoryOutlined,
} from '@ant-design/icons';
import type { Product } from '../types';
import { formatDateTime } from '@/lib/format';
import { useProductAuditHistory } from '../hooks';
import {
  ACTION_CONFIG,
  normalizeRole,
  type ProductAction,
  type ProductAuditEntry,
} from './audit';
import styles from './ProductHistoryModal.module.scss';

function getActionIcon(action: ProductAction) {
  switch (action) {
    case 'CREATE':
      return <PlusCircleOutlined />;
    case 'UPDATE':
      return <EditOutlined />;
    case 'IMAGE_UPLOAD':
      return <PictureOutlined />;
    case 'DEACTIVATE':
      return <StopOutlined />;
    case 'ACTIVATE':
      return <CheckCircleOutlined />;
    case 'IMPORT':
      return <UploadOutlined />;
    default:
      return <HistoryOutlined />;
  }
}

const DOT_CLASSES: Record<ProductAction, string> = {
  CREATE: styles.dotCreate,
  UPDATE: styles.dotUpdate,
  IMAGE_UPLOAD: styles.dotImage,
  DEACTIVATE: styles.dotDeactivate,
  ACTIVATE: styles.dotActivate,
  IMPORT: styles.dotImport,
};

export function ProductHistoryModal({
  product,
  open,
  close,
}: {
  product: Product | null;
  open: boolean;
  close: () => void;
}) {
  const { data: history = [], isLoading } = useProductAuditHistory(product?.id, open);

  const latest: ProductAuditEntry | undefined = history[0];

  return (
    <Modal
      open={open}
      title="Lịch sử chỉnh sửa & CRUD sản phẩm"
      width={640}
      centered
      onCancel={close}
      footer={
        <Button type="primary" onClick={close}>
          Đóng
        </Button>
      }
    >
      <div className={styles.historyBody}>
        {product && (
          <div className={styles.productHeader}>
            <h3>{product.name}</h3>
            <p>
              Mã sản phẩm: #{product.id} · Danh mục: {product.categoryName || 'Apple'} · Trạng thái: {product.status === 'ACTIVE' ? 'Đang bán' : 'Ngừng bán'}
            </p>
          </div>
        )}

        {isLoading ? (
          <div style={{ padding: '24px 0' }}>
            <Skeleton active paragraph={{ rows: 5 }} />
          </div>
        ) : (
          <>
            {latest && (
              <div className={styles.latestBanner}>
                <div className={styles.bannerItem}>
                  <span className={styles.bannerLabel}>Hành động gần nhất</span>
                  <div className={styles.bannerValue}>
                    <Tag color={ACTION_CONFIG[latest.action]?.color || 'blue'}>
                      {latest.actionLabel}
                    </Tag>
                  </div>
                </div>

                <div className={styles.bannerItem}>
                  <span className={styles.bannerLabel}>Tác nhân thực hiện</span>
                  <div className={styles.bannerValue}>
                    <UserOutlined />
                    <span>{latest.actorUsername}</span>
                    <span className={styles.actorRoleBadge}>{normalizeRole(latest.actorRole, latest.actorUsername)}</span>
                  </div>
                </div>

                <div className={styles.bannerItem}>
                  <span className={styles.bannerLabel}>Ngày thực hiện mới nhất</span>
                  <div className={styles.bannerValue}>
                    <ClockCircleOutlined />
                    <span>{formatDateTime(latest.timestamp, 'vietnam')}</span>
                  </div>
                </div>
              </div>
            )}

            {history.length === 0 ? (
              <Empty description="Chưa có bản ghi lịch sử nào cho sản phẩm này." />
            ) : (
              <div className={styles.timelineList}>
            {history.map((item) => {
              const config = ACTION_CONFIG[item.action];
              const dotClass = DOT_CLASSES[item.action] || styles.dotUpdate;
              return (
                <div key={item.id} className={styles.timelineItem}>
                  <div className={`${styles.timelineDot} ${dotClass}`}>
                    {getActionIcon(item.action)}
                  </div>

                  <div className={styles.timelineContent}>
                    <div className={styles.timelineTop}>
                      <div className={styles.timelineActionGroup}>
                        <Tag color={config?.color || 'blue'}>{item.actionLabel}</Tag>
                      </div>
                      <div className={styles.timelineTime}>
                        <ClockCircleOutlined />
                        <span>{formatDateTime(item.timestamp, 'vietnam')}</span>
                      </div>
                    </div>

                    <div className={styles.timelineActor}>
                      <UserOutlined />
                      <span>{item.actorUsername}</span>
                      <span className={styles.actorRoleBadge}>{normalizeRole(item.actorRole, item.actorUsername)}</span>
                    </div>

                    <p className={styles.timelineSummary}>{item.summary}</p>

                    {item.changes && item.changes.length > 0 && (
                      <div className={styles.changesList}>
                        {item.changes.map((change, idx) => (
                          <div key={idx} className={styles.changeRow}>
                            <span className={styles.changeField}>{change.fieldLabel}:</span>
                            <span className={styles.changeOld}>
                              {change.oldValue !== null && change.oldValue !== undefined ? String(change.oldValue) : '—'}
                            </span>
                            <span className={styles.changeArrow}>→</span>
                            <span className={styles.changeNew}>
                              {change.newValue !== null && change.newValue !== undefined ? String(change.newValue) : '—'}
                            </span>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </>
    )}
  </div>
</Modal>
  );
}
