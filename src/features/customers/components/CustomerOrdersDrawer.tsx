'use client';

import { useState } from 'react';
import { useRouter } from 'next/navigation';
import { Button, Drawer, Empty, Table, Tag, Tooltip, type TableProps } from 'antd';
import { EyeOutlined, ReloadOutlined, ShoppingCartOutlined } from '@ant-design/icons';
import { formatDateTime, formatMoney } from '@/lib/format';
import { STATUS_META, type OrderStatus } from '@/features/orders/status-rules';
import type { Customer, Order } from '../types';
import { useCustomerOrders } from '../hooks';
import styles from './Customers.module.scss';

interface CustomerOrdersDrawerProps {
  customer: Customer | null;
  open: boolean;
  close: () => void;
}

export function CustomerOrdersDrawer({
  customer,
  open,
  close,
}: CustomerOrdersDrawerProps) {
  const router = useRouter();
  const [page, setPage] = useState(1);
  const pageSize = 10;

  const ordersQuery = useCustomerOrders(customer?.id, {
    page: page - 1,
    size: pageSize,
  });

  if (!customer) return null;

  const initials = customer.name
    ? customer.name
        .split(' ')
        .filter(Boolean)
        .slice(-2)
        .map((s) => s[0]?.toUpperCase())
        .join('')
    : 'KH';

  const columns: TableProps<Order>['columns'] = [
    {
      title: 'Mã đơn',
      dataIndex: 'id',
      key: 'id',
      width: 90,
      render: (id: number) => <strong className={styles.orderIdText}>#{id}</strong>,
    },
    {
      title: 'Ngày đặt',
      dataIndex: 'createdAt',
      key: 'createdAt',
      width: 140,
      render: (val: string) => formatDateTime(val, 'vietnam'),
    },
    {
      title: 'Tổng tiền',
      dataIndex: 'totalAmount',
      key: 'totalAmount',
      align: 'right',
      render: (amount: number, record: Order) => (
        <div>
          <span className={styles.orderAmount}>{formatMoney(amount)}</span>
          {record.discountAmount > 0 && (
            <div className={styles.fieldNote}>
              Giảm {formatMoney(record.discountAmount)}
            </div>
          )}
        </div>
      ),
    },
    {
      title: 'Thanh toán',
      dataIndex: 'paymentMethod',
      key: 'paymentMethod',
      width: 110,
      render: (method: string | null) => (
        <span className={styles.customerPhone}>{method || 'COD'}</span>
      ),
    },
    {
      title: 'Trạng thái',
      dataIndex: 'status',
      key: 'status',
      width: 130,
      render: (status: OrderStatus) => {
        const meta = STATUS_META[status] ?? { label: status, color: 'default' };
        return <Tag color={meta.color}>{meta.label}</Tag>;
      },
    },
    {
      title: 'Thao tác',
      key: 'action',
      width: 80,
      align: 'center',
      render: (_, record: Order) => (
        <Tooltip title="Xem chi tiết đơn hàng trong Quản lý đơn">
          <Button
            size="small"
            type="text"
            icon={<EyeOutlined />}
            onClick={() => {
              close();
              router.push(`/admin/orders?keyword=${record.id}`);
            }}
          />
        </Tooltip>
      ),
    },
  ];

  return (
    <Drawer
      title={`Lịch sử đơn hàng: ${customer.name}`}
      placement="right"
      width={720}
      open={open}
      onClose={close}
      extra={
        <Button
          size="small"
          icon={<ReloadOutlined />}
          loading={ordersQuery.isFetching}
          onClick={() => ordersQuery.refetch()}
        >
          Làm mới
        </Button>
      }
    >
      <div className={styles.drawerProfile}>
        <div className={styles.drawerProfileInfo}>
          <div
            className={`${styles.avatar} ${
              customer.status === 'INACTIVE' ? styles.avatarInactive : ''
            }`}
          >
            {initials}
          </div>
          <div className={styles.drawerDetails}>
            <div className={styles.drawerName}>
              {customer.name} · #{customer.id}
            </div>
            <div className={styles.drawerMeta}>
              <span>{customer.email}</span>
              <span>{customer.phone || 'Chưa có SĐT'}</span>
            </div>
          </div>
        </div>

        <Tag color={customer.status === 'ACTIVE' ? 'green' : 'default'}>
          {customer.status === 'ACTIVE' ? 'Đang hoạt động' : 'Ngừng hoạt động'}
        </Tag>
      </div>

      <Table<Order>
        rowKey="id"
        columns={columns}
        dataSource={ordersQuery.data?.content ?? []}
        loading={ordersQuery.isFetching}
        locale={{
          emptyText: (
            <Empty
              image={<ShoppingCartOutlined className={styles.emptyIcon} />}
              description="Khách hàng này chưa có đơn hàng nào."
            />
          ),
        }}
        pagination={{
          current: page,
          pageSize,
          total: ordersQuery.data?.totalElements ?? 0,
          showSizeChanger: false,
          showTotal: (total) => `Tổng cộng ${total} đơn hàng`,
          onChange: (nextPage) => setPage(nextPage),
        }}
      />
    </Drawer>
  );
}
