'use client';

import { useMemo, useState } from 'react';
import {
  App,
  Button,
  Empty,
  Input,
  Popconfirm,
  Progress,
  Select,
  Switch,
  Table,
  Tag,
  Tooltip,
} from 'antd';
import type { ColumnsType } from 'antd/es/table';
import {
  CheckCircleOutlined,
  ClockCircleOutlined,
  CloseCircleOutlined,
  CopyOutlined,
  DeleteOutlined,
  EditOutlined,
  GiftOutlined,
  PlusOutlined,
  ReloadOutlined,
  SearchOutlined,
  StopOutlined,
  TagOutlined,
} from '@ant-design/icons';
import dayjs from 'dayjs';
import { formatDateTime, formatMoney } from '@/lib/format';
import type { Voucher, VoucherStatus } from '../types';
import {
  useAdminVouchers,
  useDeleteVoucher,
  useToggleVoucherStatus,
} from '../hooks';
import { VoucherEditorModal } from './VoucherEditorModal';
import styles from './Vouchers.module.scss';

export function AdminVouchers() {
  const { message } = App.useApp();

  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [keyword, setKeyword] = useState('');
  const [statusFilter, setStatusFilter] = useState<string>('ALL');
  const [typeFilter, setTypeFilter] = useState<string>('ALL');

  const { data, isLoading, isFetching, refetch } = useAdminVouchers({
    page: page - 1,
    size: pageSize,
    sort: 'createdAt,desc',
  });

  const deleteMutation = useDeleteVoucher();
  const toggleMutation = useToggleVoucherStatus();

  const [modalState, setModalState] = useState<{
    open: boolean;
    voucher: Voucher | null;
  }>({
    open: false,
    voucher: null,
  });

  // Calculate detailed status for each voucher
  const getVoucherStatus = (v: Voucher): VoucherStatus => {
    if (!v.isActive) return 'INACTIVE';
    const now = dayjs();
    if (v.validFrom && dayjs(v.validFrom).isAfter(now)) return 'UPCOMING';
    if (v.validTo && dayjs(v.validTo).isBefore(now)) return 'EXPIRED';
    if (v.maxUsage != null && v.currentUsage >= v.maxUsage) return 'EXHAUSTED';
    return 'ACTIVE';
  };

  const rawList = useMemo(() => data?.content ?? [], [data?.content]);

  // Client-side filtering for fast interactive search & status filtering
  const filteredList = useMemo(() => {
    return rawList.filter((v) => {
      // Keyword filter
      if (keyword.trim()) {
        const q = keyword.trim().toUpperCase();
        if (!v.code.toUpperCase().includes(q)) return false;
      }

      // Status filter
      if (statusFilter !== 'ALL') {
        const st = getVoucherStatus(v);
        if (st !== statusFilter) return false;
      }

      // Discount type filter
      if (typeFilter === 'AMOUNT') {
        if (!v.discountAmount || Number(v.discountAmount) <= 0) return false;
      } else if (typeFilter === 'PERCENTAGE') {
        if (!v.discountPercentage || Number(v.discountPercentage) <= 0) return false;
      }

      return true;
    });
  }, [rawList, keyword, statusFilter, typeFilter]);

  // Statistics calculation across currently loaded items
  const stats = useMemo(() => {
    const total = data?.totalElements ?? rawList.length;
    let active = 0;
    let expiredOrExhausted = 0;
    let inactive = 0;

    rawList.forEach((v) => {
      const st = getVoucherStatus(v);
      if (st === 'ACTIVE') active++;
      else if (st === 'EXPIRED' || st === 'EXHAUSTED') expiredOrExhausted++;
      else if (st === 'INACTIVE') inactive++;
    });

    return { total, active, expiredOrExhausted, inactive };
  }, [data?.totalElements, rawList]);

  const handleCopy = (code: string) => {
    void navigator.clipboard.writeText(code);
    message.success(`Đã sao chép mã: ${code}`);
  };

  const handleDelete = async (id: number, code: string) => {
    try {
      await deleteMutation.mutateAsync(id);
      message.success(`Đã xóa voucher ${code} khỏi hệ thống`);
    } catch {
      message.error(`Không thể xóa voucher ${code}. Vui lòng thử lại.`);
    }
  };

  const handleToggleActive = async (voucher: Voucher, nextActive: boolean) => {
    try {
      await toggleMutation.mutateAsync({ voucher, isActive: nextActive });
      message.success(
        nextActive
          ? `Đã kích hoạt voucher ${voucher.code}`
          : `Đã tạm khóa voucher ${voucher.code}`
      );
    } catch {
      message.error('Không thể thay đổi trạng thái voucher.');
    }
  };

  const columns: ColumnsType<Voucher> = [
    {
      title: 'Mã voucher',
      dataIndex: 'code',
      key: 'code',
      render: (code: string) => (
        <div className={styles.codeCell}>
          <span className={styles.codeBadge}>{code}</span>
          <Tooltip title="Sao chép mã">
            <Button
              type="text"
              size="small"
              icon={<CopyOutlined />}
              onClick={() => handleCopy(code)}
            />
          </Tooltip>
        </div>
      ),
    },
    {
      title: 'Mức giảm giá',
      key: 'discount',
      render: (_, record) => {
        const hasAmount =
          record.discountAmount != null && Number(record.discountAmount) > 0;
        const hasPercent =
          record.discountPercentage != null && Number(record.discountPercentage) > 0;

        if (hasAmount) {
          return (
            <Tag color="blue" className={styles.discountAmount}>
              Giảm {formatMoney(Number(record.discountAmount))}
            </Tag>
          );
        }
        if (hasPercent) {
          return (
            <Tag color="purple" className={styles.discountPercent}>
              Giảm {Number(record.discountPercentage)}%
            </Tag>
          );
        }
        return <span className={styles.emptyCell}>—</span>;
      },
    },
    {
      title: 'Lượt sử dụng',
      key: 'usage',
      render: (_, record) => {
        const max = record.maxUsage ?? 100;
        const current = record.currentUsage ?? 0;
        const percent = Math.min(100, Math.round((current / max) * 100));
        const isFull = current >= max;

        return (
          <div className={styles.usageBox}>
            <Progress
              percent={percent}
              size="small"
              status={isFull ? 'exception' : percent > 80 ? 'active' : 'normal'}
              strokeColor={isFull ? '#ef4444' : percent > 80 ? '#f59e0b' : '#3b82f6'}
              showInfo={false}
            />
            <div className={styles.usageText}>
              <span>
                <strong>{current}</strong> / {max} lượt
              </span>
              <span>{percent}%</span>
            </div>
          </div>
        );
      },
    },
    {
      title: 'Thời gian hiệu lực',
      key: 'validity',
      render: (_, record) => {
        if (!record.validFrom && !record.validTo) {
          return <span className={styles.permanentDate}>Vô thời hạn</span>;
        }

        return (
          <div className={styles.dateRange}>
            <span>
              Từ: {record.validFrom ? formatDateTime(record.validFrom, 'vietnam') : 'Bắt đầu ngay'}
            </span>
            <span>
              Đến: {record.validTo ? formatDateTime(record.validTo, 'vietnam') : 'Vô thời hạn'}
            </span>
          </div>
        );
      },
    },
    {
      title: 'Trạng thái',
      key: 'status',
      render: (_, record) => {
        const st = getVoucherStatus(record);
        switch (st) {
          case 'ACTIVE':
            return (
              <Tag color="success" icon={<CheckCircleOutlined />}>
                Đang hiệu lực
              </Tag>
            );
          case 'UPCOMING':
            return (
              <Tag color="processing" icon={<ClockCircleOutlined />}>
                Chưa bắt đầu
              </Tag>
            );
          case 'EXPIRED':
            return (
              <Tag color="error" icon={<CloseCircleOutlined />}>
                Đã hết hạn
              </Tag>
            );
          case 'EXHAUSTED':
            return (
              <Tag color="warning" icon={<StopOutlined />}>
                Hết lượt dùng
              </Tag>
            );
          case 'INACTIVE':
            return (
              <Tag color="default" icon={<CloseCircleOutlined />}>
                Tạm khóa
              </Tag>
            );
        }
      },
    },
    {
      title: 'Kích hoạt',
      key: 'isActive',
      render: (_, record) => (
        <Popconfirm
          title={
            record.isActive
              ? `Tạm khóa voucher ${record.code}?`
              : `Kích hoạt lại voucher ${record.code}?`
          }
          description={
            record.isActive
              ? 'Khách hàng sẽ không thể nhập mã này cho các đơn hàng mới.'
              : 'Mã sẽ có thể áp dụng lại nếu vẫn còn lượt và trong thời hạn.'
          }
          onConfirm={() => handleToggleActive(record, !record.isActive)}
          okText={record.isActive ? 'Tạm khóa' : 'Kích hoạt'}
          cancelText="Hủy"
        >
          <Switch
            size="small"
            checked={record.isActive}
            loading={toggleMutation.isPending}
          />
        </Popconfirm>
      ),
    },
    {
      title: 'Thao tác',
      key: 'actions',
      render: (_, record) => (
        <div className={styles.actionCell}>
          <Tooltip title="Chỉnh sửa voucher">
            <Button
              type="text"
              icon={<EditOutlined />}
              onClick={() => setModalState({ open: true, voucher: record })}
            />
          </Tooltip>
          <Tooltip title="Xóa voucher vĩnh viễn">
            <Popconfirm
              title={`Xóa vĩnh viễn voucher ${record.code}?`}
              description="Hành động này sẽ xóa hẳn bản ghi voucher khỏi hệ thống."
              onConfirm={() => handleDelete(record.id, record.code)}
              okText="Xóa"
              okType="danger"
              cancelText="Hủy"
            >
              <Button
                type="text"
                danger
                icon={<DeleteOutlined />}
                loading={deleteMutation.isPending}
              />
            </Popconfirm>
          </Tooltip>
        </div>
      ),
    },
  ];

  return (
    <div className={styles.page}>
      {/* Header */}
      <div className={styles.heading}>
        <div>
          <span className={styles.eyebrow}>Khuyến mãi & Ưu đãi</span>
          <h1>Quản lý Voucher</h1>
          <p>
            Cấu hình mã giảm giá, mức chiết khấu theo số tiền hoặc phần trăm, thời hạn và số lượt sử dụng.
          </p>
        </div>
        <div className={styles.headingActions}>
          <Button
            icon={<ReloadOutlined spin={isFetching} />}
            onClick={() => refetch()}
            disabled={isFetching}
          >
            Tải lại
          </Button>
          <Button
            type="primary"
            icon={<PlusOutlined />}
            size="large"
            onClick={() => setModalState({ open: true, voucher: null })}
          >
            Tạo voucher mới
          </Button>
        </div>
      </div>

      {/* Statistics Cards */}
      <div className={styles.statsGrid}>
        <div className={styles.statCard}>
          <div className={`${styles.statIcon} ${styles.statIconTotal}`}>
            <TagOutlined />
          </div>
          <div className={styles.statBody}>
            <span className={styles.statLabel}>Tổng số voucher</span>
            <span className={styles.statValue}>{stats.total}</span>
          </div>
        </div>

        <div className={styles.statCard}>
          <div className={`${styles.statIcon} ${styles.statIconActive}`}>
            <CheckCircleOutlined />
          </div>
          <div className={styles.statBody}>
            <span className={styles.statLabel}>Đang có hiệu lực</span>
            <span className={styles.statValue}>{stats.active}</span>
          </div>
        </div>

        <div className={styles.statCard}>
          <div className={`${styles.statIcon} ${styles.statIconExpired}`}>
            <CloseCircleOutlined />
          </div>
          <div className={styles.statBody}>
            <span className={styles.statLabel}>Hết hạn / Hết lượt</span>
            <span className={styles.statValue}>{stats.expiredOrExhausted}</span>
          </div>
        </div>

        <div className={styles.statCard}>
          <div className={`${styles.statIcon} ${styles.statIconInactive}`}>
            <StopOutlined />
          </div>
          <div className={styles.statBody}>
            <span className={styles.statLabel}>Đang tạm khóa</span>
            <span className={styles.statValue}>{stats.inactive}</span>
          </div>
        </div>
      </div>

      {/* Filter Card */}
      <div className={styles.filterCard}>
        <div className={styles.filterRow}>
          <Input
            prefix={<SearchOutlined className={styles.searchIcon} />}
            placeholder="Tìm theo mã voucher (VD: WELCOME, SUMMER)..."
            allowClear
            value={keyword}
            onChange={(e) => setKeyword(e.target.value)}
            className={styles.searchInput}
          />

          <Select
            value={statusFilter}
            onChange={setStatusFilter}
            className={styles.filterSelect}
            options={[
              { value: 'ALL', label: 'Tất cả trạng thái' },
              { value: 'ACTIVE', label: 'Đang hiệu lực' },
              { value: 'UPCOMING', label: 'Chưa bắt đầu' },
              { value: 'EXPIRED', label: 'Đã hết hạn' },
              { value: 'EXHAUSTED', label: 'Hết lượt sử dụng' },
              { value: 'INACTIVE', label: 'Tạm khóa' },
            ]}
          />

          <Select
            value={typeFilter}
            onChange={setTypeFilter}
            className={styles.filterSelect}
            options={[
              { value: 'ALL', label: 'Tất cả loại giảm' },
              { value: 'AMOUNT', label: 'Giảm số tiền (₫)' },
              { value: 'PERCENTAGE', label: 'Giảm phần trăm (%)' },
            ]}
          />
        </div>
      </div>

      {/* Table Card */}
      <div className={styles.tableCard}>
        <Table<Voucher>
          rowKey="id"
          loading={isLoading}
          columns={columns}
          dataSource={filteredList}
          locale={{
            emptyText: (
              <Empty
                image={<GiftOutlined className={styles.emptyIcon} />}
                description="Không tìm thấy voucher phù hợp"
              >
                <Button
                  type="primary"
                  icon={<PlusOutlined />}
                  onClick={() => setModalState({ open: true, voucher: null })}
                >
                  Tạo voucher đầu tiên
                </Button>
              </Empty>
            ),
          }}
          pagination={{
            current: page,
            pageSize: pageSize,
            total: data?.totalElements ?? filteredList.length,
            showSizeChanger: true,
            pageSizeOptions: ['10', '20', '50'],
            showTotal: (total) => `Tổng cộng ${total} voucher`,
            onChange: (p, s) => {
              setPage(p);
              setPageSize(s);
            },
          }}
          scroll={{ x: 880 }}
        />
      </div>

      {/* Modal Editor */}
      {modalState.open && (
        <VoucherEditorModal
          open={modalState.open}
          voucher={modalState.voucher}
          onClose={() => setModalState({ open: false, voucher: null })}
        />
      )}
    </div>
  );
}
