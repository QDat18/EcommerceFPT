'use client';

import { useEffect, useMemo, useState } from 'react';
import {
  Alert,
  Button,
  Empty,
  Input,
  Select,
  Table,
  Tag,
  Tooltip,
  type TableProps,
} from 'antd';
import {
  CheckCircleOutlined,
  CloseCircleOutlined,
  DeleteOutlined,
  EditOutlined,
  PlusOutlined,
  ReloadOutlined,
  SearchOutlined,
  ShoppingOutlined,
  TeamOutlined,
  UserOutlined,
} from '@ant-design/icons';
import debounce from 'lodash/debounce';
import { useTableQuery } from '@/lib/use-table-query';
import { formatDateTime } from '@/lib/format';
import { useSession } from '@/features/auth/hooks';
import type { Customer } from '../types';
import { useCustomerList } from '../hooks';
import { CustomerEditor } from './CustomerEditor';
import { CustomerOrdersDrawer } from './CustomerOrdersDrawer';
import { CustomerDeleteModal } from './CustomerDeleteModal';
import styles from './Customers.module.scss';

export function AdminCustomers() {
  const { user } = useSession();
  const isAdmin = user?.role === 'ADMIN';
  const { page, params, update } = useTableQuery();

  const sort = /^(id|name),(asc|desc)$/.test(params.sort ?? '') ? params.sort : 'id,desc';
  const status = ['ACTIVE', 'INACTIVE'].includes(params.status ?? '') ? params.status : undefined;
  const urlKeyword = params.keyword ?? '';

  const [searchState, setSearchState] = useState({ url: urlKeyword, text: urlKeyword });
  if (searchState.url !== urlKeyword) {
    setSearchState({ url: urlKeyword, text: urlKeyword });
  }

  const search = useMemo(
    () => debounce((keyword: string) => update({ keyword, page: 1 }), 300),
    [update]
  );

  useEffect(() => () => search.cancel(), [search]);

  const customersQuery = useCustomerList({
    page: page - 1,
    size: 20,
    sort,
    status,
    keyword: urlKeyword.trim() || undefined,
  });

  const [editorTarget, setEditorTarget] = useState<{ open: boolean; customer: Customer | null }>({
    open: false,
    customer: null,
  });
  const [ordersTarget, setOrdersTarget] = useState<Customer | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<Customer | null>(null);

  // Content filtering if search keyword or status is present
  const rawList = useMemo(() => customersQuery.data?.content ?? [], [customersQuery.data?.content]);
  const filteredList = useMemo(() => {
    let result = rawList;
    if (status) {
      result = result.filter((c) => c.status === status);
    }
    if (urlKeyword.trim()) {
      const q = urlKeyword.trim().toLowerCase();
      result = result.filter(
        (c) =>
          c.name.toLowerCase().includes(q) ||
          c.email.toLowerCase().includes(q) ||
          (c.phone && c.phone.toLowerCase().includes(q))
      );
    }
    return result;
  }, [rawList, status, urlKeyword]);

  // Statistics calculation
  const totalCount = customersQuery.data?.totalElements ?? rawList.length;
  const activeCount = rawList.filter((c) => c.status === 'ACTIVE').length;
  const inactiveCount = rawList.filter((c) => c.status === 'INACTIVE').length;

  const columns: TableProps<Customer>['columns'] = [
    {
      title: 'Khách hàng',
      key: 'customer',
      sorter: true,
      sortOrder: sort === 'name,asc' ? 'ascend' : sort === 'name,desc' ? 'descend' : null,
      render: (_, record) => {
        const initials = record.name
          ? record.name
              .split(' ')
              .filter(Boolean)
              .slice(-2)
              .map((s) => s[0]?.toUpperCase())
              .join('')
          : 'KH';
        const isInactive = record.status === 'INACTIVE';

        return (
          <div className={styles.customerCell}>
            <div
              className={`${styles.avatar} ${isInactive ? styles.avatarInactive : ''}`}
              title={record.name}
            >
              {initials}
            </div>
            <div className={styles.customerInfo}>
              <div className={styles.customerName}>
                <span>{record.name}</span>
                <span className={styles.customerId}>#{record.id}</span>
              </div>
              <div>
                {record.userId ? (
                  <span className={styles.userBadge}>
                    <UserOutlined /> Tài khoản #{record.userId}
                  </span>
                ) : (
                  <span className={styles.unregisteredBadge}>Khách vãng lai</span>
                )}
              </div>
            </div>
          </div>
        );
      },
    },
    {
      title: 'Email',
      dataIndex: 'email',
      key: 'email',
      render: (email: string) => <span className={styles.customerEmail}>{email}</span>,
    },
    {
      title: 'Số điện thoại',
      dataIndex: 'phone',
      key: 'phone',
      render: (phone: string | null) => (
        <span className={styles.customerPhone}>{phone || '—'}</span>
      ),
    },
    {
      title: 'Ngày đăng ký',
      dataIndex: 'createdAt',
      key: 'createdAt',
      sorter: true,
      sortOrder: sort === 'id,asc' ? 'ascend' : sort === 'id,desc' ? 'descend' : null,
      render: (val: string) => formatDateTime(val, 'vietnam'),
    },
    {
      title: 'Trạng thái',
      dataIndex: 'status',
      key: 'status',
      width: 140,
      render: (st: string) => (
        <Tag color={st === 'ACTIVE' ? 'green' : 'default'}>
          {st === 'ACTIVE' ? 'Đang hoạt động' : 'Ngừng hoạt động'}
        </Tag>
      ),
    },
    {
      title: 'Thao tác',
      key: 'actions',
      width: 150,
      align: 'center',
      render: (_, record) => (
        <div className={styles.actions}>
          <Tooltip title="Xem lịch sử đơn hàng">
            <Button
              icon={<ShoppingOutlined />}
              aria-label={`Xem đơn hàng của ${record.name}`}
              onClick={() => setOrdersTarget(record)}
            />
          </Tooltip>

          {isAdmin && (
            <>
              <Tooltip title="Chỉnh sửa thông tin">
                <Button
                  icon={<EditOutlined />}
                  aria-label={`Sửa khách hàng ${record.name}`}
                  onClick={() => setEditorTarget({ open: true, customer: record })}
                />
              </Tooltip>

              <Tooltip title="Xóa hoặc chuyển trạng thái khách hàng">
                <Button
                  danger
                  icon={<DeleteOutlined />}
                  aria-label={`Xóa khách hàng ${record.name}`}
                  onClick={() => setDeleteTarget(record)}
                />
              </Tooltip>
            </>
          )}
        </div>
      ),
    },
  ];

  return (
    <div className={styles.page}>
      {/* Header section */}
      <div className={styles.heading}>
        <div>
          <span className={styles.eyebrow}>Hệ thống quản trị · Quản lý tài nguyên</span>
          <h1>Quản lý khách hàng</h1>
          <p>
            Theo dõi danh sách khách hàng, kiểm soát hồ sơ định danh và tra cứu toàn bộ lịch sử đơn
            hàng.
          </p>
        </div>

        {isAdmin && (
          <Button
            type="primary"
            icon={<PlusOutlined />}
            onClick={() => setEditorTarget({ open: true, customer: null })}
          >
            Thêm khách hàng
          </Button>
        )}
      </div>

      {/* Quick Statistics Overview Cards */}
      <div className={styles.statsGrid}>
        <div className={styles.statCard}>
          <div className={`${styles.statIcon} ${styles.statIconTotal}`}>
            <TeamOutlined />
          </div>
          <div className={styles.statBody}>
            <span className={styles.statLabel}>Tổng số khách hàng</span>
            <span className={styles.statValue}>{totalCount}</span>
          </div>
        </div>

        <div className={styles.statCard}>
          <div className={`${styles.statIcon} ${styles.statIconActive}`}>
            <CheckCircleOutlined />
          </div>
          <div className={styles.statBody}>
            <span className={styles.statLabel}>Đang hoạt động (Trang này)</span>
            <span className={styles.statValue}>{activeCount}</span>
          </div>
        </div>

        <div className={styles.statCard}>
          <div className={`${styles.statIcon} ${styles.statIconInactive}`}>
            <CloseCircleOutlined />
          </div>
          <div className={styles.statBody}>
            <span className={styles.statLabel}>Ngừng hoạt động (Trang này)</span>
            <span className={styles.statValue}>{inactiveCount}</span>
          </div>
        </div>
      </div>

      {/* Main Table Panel */}
      <div className={styles.panel}>
        <div className={styles.toolbar}>
          <div className={styles.filterGroup}>
            <Input
              className={styles.search}
              aria-label="Tìm kiếm theo tên, email hoặc SĐT"
              placeholder="Tìm theo tên, email, SĐT..."
              prefix={<SearchOutlined />}
              allowClear
              value={searchState.text}
              onChange={(e) => {
                setSearchState({ url: urlKeyword, text: e.target.value });
                search(e.target.value);
              }}
            />

            <Select
              className={styles.filter}
              aria-label="Lọc trạng thái hoạt động"
              allowClear
              placeholder="Tất cả trạng thái"
              value={status || undefined}
              options={[
                { value: 'ACTIVE', label: 'Đang hoạt động' },
                { value: 'INACTIVE', label: 'Ngừng hoạt động' },
              ]}
              onChange={(val) => {
                search.cancel();
                update({ status: val ?? '', page: 1 });
              }}
            />

            <Button
              icon={<ReloadOutlined />}
              loading={customersQuery.isFetching}
              onClick={() => customersQuery.refetch()}
            >
              Tải lại
            </Button>

            {(urlKeyword || status) && (
              <Button
                onClick={() => {
                  search.cancel();
                  setSearchState({ url: '', text: '' });
                  update({ keyword: '', status: '', sort: 'id,desc', page: 1 });
                }}
              >
                Xóa bộ lọc
              </Button>
            )}
          </div>
        </div>

        {customersQuery.isError ? (
          <Alert
            showIcon
            type="error"
            title="Không thể tải danh sách khách hàng"
            description={customersQuery.error?.message || 'Lỗi kết nối máy chủ.'}
            action={<Button onClick={() => customersQuery.refetch()}>Thử lại</Button>}
          />
        ) : (
          <Table<Customer>
            rowKey="id"
            columns={columns}
            dataSource={filteredList}
            loading={customersQuery.isFetching}
            scroll={{ x: 800 }}
            locale={{
              emptyText: <Empty description="Không tìm thấy khách hàng nào phù hợp." />,
            }}
            pagination={{
              current: page,
              pageSize: 20,
              total: customersQuery.data?.totalElements ?? 0,
              showSizeChanger: false,
              showTotal: (total) => `Tổng cộng ${total} khách hàng`,
            }}
            onChange={(pagination, _filters, sorter) => {
              const selected = Array.isArray(sorter) ? sorter[0] : sorter;
              const next = selected?.order
                ? `${String(selected.field)},${selected.order === 'ascend' ? 'asc' : 'desc'}`
                : 'id,desc';
              update({ sort: next, page: next !== sort ? 1 : pagination.current ?? 1 });
            }}
          />
        )}
      </div>

      {/* Customer Create / Edit Modal */}
      <CustomerEditor
        customer={editorTarget.customer}
        open={editorTarget.open}
        close={() => setEditorTarget({ open: false, customer: null })}
      />

      {/* Customer Orders History Drawer */}
      <CustomerOrdersDrawer
        customer={ordersTarget}
        open={Boolean(ordersTarget)}
        close={() => setOrdersTarget(null)}
      />

      {/* Customer Delete Confirmation Modal */}
      <CustomerDeleteModal
        customer={deleteTarget}
        open={Boolean(deleteTarget)}
        close={() => setDeleteTarget(null)}
      />
    </div>
  );
}
