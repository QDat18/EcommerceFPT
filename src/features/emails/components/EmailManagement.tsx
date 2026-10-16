'use client';

import { useMemo, useState } from 'react';
import {
  Button,
  Drawer,
  Empty,
  Form,
  Input,
  Modal,
  Pagination,
  Popconfirm,
  Segmented,
  Table,
  Tag,
  Tooltip,
  message,
} from 'antd';
import type { ColumnsType } from 'antd/es/table';
import {
  AlertOutlined,
  CheckCircleOutlined,
  ClockCircleOutlined,
  CopyOutlined,
  EditOutlined,
  ExclamationCircleOutlined,
  InboxOutlined,
  MailOutlined,
  RedoOutlined,
  SearchOutlined,
  SendOutlined,
  StopOutlined,
  SyncOutlined,
} from '@ant-design/icons';
import { useSession } from '@/features/auth/hooks';
import {
  useAdminEmails,
  useAdminEmailStats,
  useCancelEmail,
  useRetryEmail,
  useSendTestEmail,
  useUpdateEmailRecipient,
} from '../hooks';
import type { AdminEmail } from '../types';
import styles from './EmailManagement.module.scss';

export function EmailManagement() {
  const { user } = useSession();

  // State bộ lọc và phân trang (page 0-indexed cho BE)
  const [selectedStatus, setSelectedStatus] = useState<string>('FAILED');
  const [page, setPage] = useState<number>(0);
  const [pageSize, setPageSize] = useState<number>(20);
  const [searchKeyword, setSearchKeyword] = useState<string>('');

  // Modals & Drawer State
  const [testModalOpen, setTestModalOpen] = useState<boolean>(false);
  const [editRecipientTarget, setEditRecipientTarget] = useState<AdminEmail | null>(null);
  const [viewErrorTarget, setViewErrorTarget] = useState<AdminEmail | null>(null);

  // Forms
  const [testForm] = Form.useForm<{ recipient: string }>();
  const [recipientForm] = Form.useForm<{ recipient: string }>();

  // Queries
  const statsQuery = useAdminEmailStats(10_000);
  const emailsQuery = useAdminEmails(
    {
      status: selectedStatus || undefined,
      page,
      size: pageSize,
    },
    10_000
  );

  // Mutations
  const retryMutation = useRetryEmail();
  const cancelMutation = useCancelEmail();
  const updateRecipientMutation = useUpdateEmailRecipient();
  const sendTestMutation = useSendTestEmail();

  const stats = statsQuery.data ?? {};
  const failedCount = stats.FAILED ?? 0;
  const pendingCount = stats.PENDING ?? 0;
  const sentCount = stats.SENT ?? 0;
  const cancelledCount = stats.CANCELLED ?? 0;
  const totalCount = failedCount + pendingCount + sentCount + cancelledCount;

  // Lấy tổng số lượng bản ghi cho phân trang dựa vào trạng thái đang chọn
  const currentTotal = useMemo(() => {
    if (selectedStatus === 'FAILED') return failedCount;
    if (selectedStatus === 'PENDING') return pendingCount;
    if (selectedStatus === 'SENT') return sentCount;
    if (selectedStatus === 'CANCELLED') return cancelledCount;
    return totalCount;
  }, [selectedStatus, failedCount, pendingCount, sentCount, cancelledCount, totalCount]);

  // Lọc tìm kiếm client-side nhanh theo người nhận hoặc tiêu đề
  const filteredEmails = useMemo(() => {
    const list = emailsQuery.data ?? [];
    if (!searchKeyword.trim()) return list;
    const lower = searchKeyword.toLowerCase();
    return list.filter(
      (item) =>
        item.recipient.toLowerCase().includes(lower) ||
        item.subject.toLowerCase().includes(lower) ||
        item.eventKey.toLowerCase().includes(lower)
    );
  }, [emailsQuery.data, searchKeyword]);

  // Hành động làm mới
  const handleRefresh = async () => {
    await Promise.all([emailsQuery.refetch(), statsQuery.refetch()]);
    void message.success('Đã làm mới danh sách email và thống kê');
  };

  // Hành động gửi lại (Retry/Resend)
  const handleRetry = async (email: AdminEmail) => {
    try {
      await retryMutation.mutateAsync(email.id);
      void message.success(`Đã đưa email #${email.id} trở lại hàng đợi PENDING để gửi lại.`);
    } catch {
      void message.error(`Không thể gửi lại email #${email.id}. Chỉ email FAILED mới được gửi lại.`);
    }
  };

  // Hành động hủy email
  const handleCancel = async (email: AdminEmail) => {
    try {
      await cancelMutation.mutateAsync(email.id);
      void message.success(`Đã hủy gửi email #${email.id}`);
    } catch {
      void message.error(`Không thể hủy email #${email.id}`);
    }
  };

  // Mở modal sửa người nhận
  const handleOpenEditRecipient = (email: AdminEmail) => {
    setEditRecipientTarget(email);
    recipientForm.setFieldsValue({ recipient: email.recipient });
  };

  // Submit sửa người nhận
  const handleSubmitUpdateRecipient = async (values: { recipient: string }) => {
    if (!editRecipientTarget) return;
    try {
      await updateRecipientMutation.mutateAsync({
        id: editRecipientTarget.id,
        recipient: values.recipient.trim(),
      });
      void message.success(`Đã cập nhật địa chỉ người nhận thành ${values.recipient.trim()}`);
      setEditRecipientTarget(null);
      recipientForm.resetFields();
    } catch {
      void message.error('Cập nhật người nhận thất bại');
    }
  };

  // Submit gửi email test
  const handleSubmitSendTest = async (values: { recipient: string }) => {
    try {
      await sendTestMutation.mutateAsync(values.recipient.trim());
      void message.success(`Đã tạo email kiểm tra SMTP gửi đến ${values.recipient.trim()}`);
      setTestModalOpen(false);
      testForm.resetFields();
    } catch {
      void message.error('Không thể tạo email kiểm tra');
    }
  };

  // Sao chép email người nhận
  const handleCopyEmail = (emailStr: string) => {
    void navigator.clipboard.writeText(emailStr);
    void message.info('Đã sao chép địa chỉ email');
  };

  // Định dạng ngày giờ
  const formatDateTime = (dateStr?: string | null) => {
    if (!dateStr) return '—';
    try {
      const d = new Date(dateStr);
      return d.toLocaleString('vi-VN', {
        hour: '2-digit',
        minute: '2-digit',
        second: '2-digit',
        day: '2-digit',
        month: '2-digit',
        year: 'numeric',
      });
    } catch {
      return dateStr;
    }
  };

  // Render Status Tag
  const renderStatusTag = (status: string) => {
    switch (status) {
      case 'FAILED':
        return (
          <Tag color="error" icon={<AlertOutlined />}>
            Thất bại (FAILED)
          </Tag>
        );
      case 'PENDING':
        return (
          <Tag color="warning" icon={<ClockCircleOutlined />}>
            Chờ gửi (PENDING)
          </Tag>
        );
      case 'PROCESSING':
        return (
          <Tag color="processing" icon={<SyncOutlined spin />}>
            Đang xử lý
          </Tag>
        );
      case 'SENT':
        return (
          <Tag color="success" icon={<CheckCircleOutlined />}>
            Đã gửi (SENT)
          </Tag>
        );
      case 'CANCELLED':
        return (
          <Tag color="default" icon={<StopOutlined />}>
            Đã hủy (CANCELLED)
          </Tag>
        );
      default:
        return <Tag>{status}</Tag>;
    }
  };

  // Cấu hình các cột của bảng
  const columns: ColumnsType<AdminEmail> = [
    {
      title: 'Mã & Sự kiện',
      key: 'idAndEvent',
      width: 140,
      render: (_, record) => (
        <div>
          <div className={styles.recipientEmail}>#{record.id}</div>
          <span className={styles.eventBadge}>{record.eventKey}</span>
        </div>
      ),
    },
    {
      title: 'Người nhận & Tiêu đề',
      key: 'recipient',
      render: (_, record) => (
        <div className={styles.recipientCell}>
          <div className={styles.recipientEmail}>
            <span>{record.recipient}</span>
            <Tooltip title="Sao chép email">
              <Button
                type="text"
                size="small"
                icon={<CopyOutlined />}
                onClick={() => handleCopyEmail(record.recipient)}
              />
            </Tooltip>
            <button
              type="button"
              className={styles.editRecipientBtn}
              onClick={() => handleOpenEditRecipient(record)}
            >
              <EditOutlined /> Sửa
            </button>
          </div>
          <div className={styles.statLabel}>{record.subject}</div>
        </div>
      ),
    },
    {
      title: 'Trạng thái',
      key: 'status',
      width: 150,
      render: (_, record) => renderStatusTag(record.status),
    },
    {
      title: 'Số lần thử',
      key: 'attempts',
      width: 110,
      render: (_, record) => {
        const isHigh = record.attempts >= 3;
        return (
          <span
            className={`${styles.attemptsBadge} ${isHigh ? styles.attemptsHigh : styles.attemptsNormal}`}
          >
            {record.attempts} / 5 lần
          </span>
        );
      },
    },
    {
      title: 'Lỗi gần nhất',
      key: 'lastError',
      render: (_, record) => {
        if (!record.lastError) {
          return <span className={styles.noErrorText}>Không ghi nhận lỗi</span>;
        }
        return (
          <div className={styles.errorCell}>
            <div className={styles.errorSnippet} title={record.lastError}>
              {record.lastError}
            </div>
            <button
              type="button"
              className={styles.viewErrorLink}
              onClick={() => setViewErrorTarget(record)}
            >
              Xem chi tiết lỗi &rarr;
            </button>
          </div>
        );
      },
    },
    {
      title: 'Thời gian',
      key: 'createdAt',
      width: 170,
      render: (_, record) => (
        <div className={styles.recipientCell}>
          <span className={styles.statLabel}>Tạo: {formatDateTime(record.createdAt)}</span>
          {record.sentAt && (
            <span className={styles.statLabel}>Gửi: {formatDateTime(record.sentAt)}</span>
          )}
        </div>
      ),
    },
    {
      title: 'Thao tác',
      key: 'actions',
      width: 170,
      render: (_, record) => {
        const isFailed = record.status === 'FAILED';
        const isCancelled = record.status === 'CANCELLED';

        return (
          <div className={styles.actionsCell}>
            {isFailed && (
              <Button
                type="primary"
                size="small"
                icon={<RedoOutlined />}
                loading={retryMutation.isPending && retryMutation.variables === record.id}
                onClick={() => handleRetry(record)}
                className={styles.retryBtn}
              >
                Gửi lại
              </Button>
            )}

            {!isCancelled && (
              <Popconfirm
                title="Hủy xử lý email?"
                description="Email này sẽ không được hệ thống tự động gửi nữa."
                onConfirm={() => handleCancel(record)}
                okText="Hủy gửi"
                cancelText="Quay lại"
                okButtonProps={{ danger: true }}
              >
                <Button
                  size="small"
                  danger
                  icon={<StopOutlined />}
                  loading={cancelMutation.isPending && cancelMutation.variables === record.id}
                  className={styles.cancelActionBtn}
                >
                  Hủy
                </Button>
              </Popconfirm>
            )}
          </div>
        );
      },
    },
  ];

  return (
    <div className={styles.container}>
      {/* Header */}
      <div className={styles.header}>
        <div className={styles.headerInfo}>
          <div className={styles.titleRow}>
            <h1 className={styles.title}>Quản trị Mail gửi lỗi & Outbox</h1>
            <span className={styles.badgeP1}>C3 · P1</span>
          </div>
          <p className={styles.subtitle}>
            Giám sát toàn bộ tiến trình gửi email hệ thống, theo dõi các thư gửi thất bại do lỗi
            SMTP, sửa địa chỉ người nhận và kích hoạt gửi lại tức thì.
          </p>
        </div>

        <div className={styles.headerActions}>
          <Button
            icon={<SyncOutlined spin={emailsQuery.isFetching} />}
            onClick={handleRefresh}
            className={styles.refreshBtn}
          >
            Làm mới
          </Button>

          <Button
            type="primary"
            icon={<SendOutlined />}
            onClick={() => {
              testForm.setFieldsValue({ recipient: user?.email ?? '' });
              setTestModalOpen(true);
            }}
            className={styles.sendTestBtn}
          >
            Gửi email kiểm tra SMTP
          </Button>
        </div>
      </div>

      {/* Thẻ thống kê tương tác */}
      <div className={styles.statsGrid}>
        <div
          className={`${styles.statCard} ${selectedStatus === 'FAILED' ? styles.activeFailed : ''}`}
          onClick={() => {
            setSelectedStatus('FAILED');
            setPage(0);
          }}
        >
          <div className={`${styles.statIconBox} ${styles.failedIcon}`}>
            <AlertOutlined />
          </div>
          <div className={styles.statMeta}>
            <span className={styles.statLabel}>Thất bại (FAILED)</span>
            <span className={styles.statValue}>{failedCount}</span>
          </div>
        </div>

        <div
          className={`${styles.statCard} ${selectedStatus === 'PENDING' ? styles.activePending : ''}`}
          onClick={() => {
            setSelectedStatus('PENDING');
            setPage(0);
          }}
        >
          <div className={`${styles.statIconBox} ${styles.pendingIcon}`}>
            <ClockCircleOutlined />
          </div>
          <div className={styles.statMeta}>
            <span className={styles.statLabel}>Chờ gửi (PENDING)</span>
            <span className={styles.statValue}>{pendingCount}</span>
          </div>
        </div>

        <div
          className={`${styles.statCard} ${selectedStatus === 'SENT' ? styles.activeSent : ''}`}
          onClick={() => {
            setSelectedStatus('SENT');
            setPage(0);
          }}
        >
          <div className={`${styles.statIconBox} ${styles.sentIcon}`}>
            <CheckCircleOutlined />
          </div>
          <div className={styles.statMeta}>
            <span className={styles.statLabel}>Đã gửi (SENT)</span>
            <span className={styles.statValue}>{sentCount}</span>
          </div>
        </div>

        <div
          className={`${styles.statCard} ${selectedStatus === 'CANCELLED' ? styles.activeCard : ''}`}
          onClick={() => {
            setSelectedStatus('CANCELLED');
            setPage(0);
          }}
        >
          <div className={`${styles.statIconBox} ${styles.cancelledIcon}`}>
            <StopOutlined />
          </div>
          <div className={styles.statMeta}>
            <span className={styles.statLabel}>Đã hủy (CANCELLED)</span>
            <span className={styles.statValue}>{cancelledCount}</span>
          </div>
        </div>

        <div
          className={`${styles.statCard} ${selectedStatus === '' ? styles.activeCard : ''}`}
          onClick={() => {
            setSelectedStatus('');
            setPage(0);
          }}
        >
          <div className={`${styles.statIconBox} ${styles.totalIcon}`}>
            <MailOutlined />
          </div>
          <div className={styles.statMeta}>
            <span className={styles.statLabel}>Tất cả thư</span>
            <span className={styles.statValue}>{totalCount}</span>
          </div>
        </div>
      </div>

      {/* Filter Bar */}
      <div className={styles.filterCard}>
        <div className={styles.filterLeft}>
          <Segmented
            className={styles.filterStatusSegmented}
            value={selectedStatus}
            onChange={(val) => {
              setSelectedStatus(val as string);
              setPage(0);
            }}
            options={[
              { label: `FAILED (${failedCount})`, value: 'FAILED' },
              { label: `PENDING (${pendingCount})`, value: 'PENDING' },
              { label: `SENT (${sentCount})`, value: 'SENT' },
              { label: `CANCELLED (${cancelledCount})`, value: 'CANCELLED' },
              { label: `Tất cả (${totalCount})`, value: '' },
            ]}
          />

          <Input
            placeholder="Tìm theo người nhận, tiêu đề..."
            prefix={<SearchOutlined />}
            value={searchKeyword}
            onChange={(e) => setSearchKeyword(e.target.value)}
            allowClear
            className={styles.searchInput}
          />
        </div>

        <div className={styles.filterRight}>
          <span>Đang hiển thị: {filteredEmails.length} email</span>
        </div>
      </div>

      {/* Table Danh sách Email */}
      <div className={styles.tableContainer}>
        <Table
          rowKey="id"
          columns={columns}
          dataSource={filteredEmails}
          loading={emailsQuery.isLoading}
          pagination={false}
          locale={{
            emptyText: (
              <Empty
                image={<InboxOutlined className={styles.statValue} />}
                description={
                  selectedStatus === 'FAILED'
                    ? 'Không có email nào bị gửi lỗi. Hệ thống email đang vận hành ổn định!'
                    : 'Không tìm thấy email nào phù hợp bộ lọc hiện tại.'
                }
              />
            ),
          }}
        />

        {/* Phân trang */}
        <div className={styles.paginationRow}>
          <Pagination
            current={page + 1}
            pageSize={pageSize}
            total={currentTotal}
            showSizeChanger
            pageSizeOptions={['10', '20', '50', '100']}
            showTotal={(total, range) => `${range[0]}-${range[1]} trong tổng số ${total} email`}
            onChange={(newPage, newPageSize) => {
              setPage(newPage - 1);
              setPageSize(newPageSize);
            }}
          />
        </div>
      </div>

      {/* Modal Đổi địa chỉ người nhận */}
      <Modal
        title="Chỉnh sửa địa chỉ người nhận"
        open={Boolean(editRecipientTarget)}
        onCancel={() => {
          setEditRecipientTarget(null);
          recipientForm.resetFields();
        }}
        footer={null}
        destroyOnClose
      >
        {editRecipientTarget && (
          <Form
            form={recipientForm}
            layout="vertical"
            onFinish={handleSubmitUpdateRecipient}
          >
            <div className={styles.recipientCell}>
              <span className={styles.statLabel}>Email ID #{editRecipientTarget.id}</span>
              <span className={styles.statLabel}>Tiêu đề: {editRecipientTarget.subject}</span>
            </div>

            <Form.Item
              name="recipient"
              label="Địa chỉ email mới"
              rules={[
                { required: true, message: 'Vui lòng nhập địa chỉ email người nhận' },
                { type: 'email', message: 'Định dạng email không hợp lệ' },
              ]}
            >
              <Input placeholder="ví dụ: customer@example.com" />
            </Form.Item>

            <div className={styles.headerActions}>
              <Button
                onClick={() => {
                  setEditRecipientTarget(null);
                  recipientForm.resetFields();
                }}
              >
                Hủy bỏ
              </Button>
              <Button
                type="primary"
                htmlType="submit"
                loading={updateRecipientMutation.isPending}
              >
                Lưu địa chỉ mới
              </Button>
            </div>
          </Form>
        )}
      </Modal>

      {/* Modal Gửi email kiểm tra SMTP */}
      <Modal
        title="Gửi email kiểm tra kết nối SMTP"
        open={testModalOpen}
        onCancel={() => {
          setTestModalOpen(false);
          testForm.resetFields();
        }}
        footer={null}
        destroyOnClose
      >
        <Form
          form={testForm}
          layout="vertical"
          onFinish={handleSubmitSendTest}
        >
          <p className={styles.statLabel}>
            Hệ thống sẽ xếp một email kiểm tra vào hàng đợi outbox với tiêu đề &quot;Test Mail from
            Admin&quot;. Worker gửi thư ngầm sẽ nhận diện và phát đi qua máy chủ SMTP.
          </p>

          <Form.Item
            name="recipient"
            label="Địa chỉ người nhận thử nghiệm"
            rules={[
              { required: true, message: 'Vui lòng nhập email nhận thử nghiệm' },
              { type: 'email', message: 'Định dạng email không hợp lệ' },
            ]}
          >
            <Input placeholder="customer@example.com" />
          </Form.Item>

          <div className={styles.headerActions}>
            <Button
              onClick={() => {
                setTestModalOpen(false);
                testForm.resetFields();
              }}
            >
              Hủy
            </Button>
            <Button
              type="primary"
              htmlType="submit"
              icon={<SendOutlined />}
              loading={sendTestMutation.isPending}
            >
              Đưa vào hàng đợi gửi
            </Button>
          </div>
        </Form>
      </Modal>

      {/* Drawer Xem Chi Tiết Lỗi */}
      <Drawer
        title="Chi tiết lỗi gửi email"
        open={Boolean(viewErrorTarget)}
        onClose={() => setViewErrorTarget(null)}
        width={560}
      >
        {viewErrorTarget && (
          <div className={styles.drawerContent}>
            <div className={styles.drawerMetaGrid}>
              <div className={styles.drawerMetaItem}>
                <span className={styles.drawerMetaLabel}>Email ID</span>
                <span className={styles.drawerMetaValue}>#{viewErrorTarget.id}</span>
              </div>
              <div className={styles.drawerMetaItem}>
                <span className={styles.drawerMetaLabel}>Sự kiện</span>
                <span className={styles.drawerMetaValue}>{viewErrorTarget.eventKey}</span>
              </div>
              <div className={styles.drawerMetaItem}>
                <span className={styles.drawerMetaLabel}>Người nhận</span>
                <span className={styles.drawerMetaValue}>{viewErrorTarget.recipient}</span>
              </div>
              <div className={styles.drawerMetaItem}>
                <span className={styles.drawerMetaLabel}>Số lần thử</span>
                <span className={styles.drawerMetaValue}>
                  {viewErrorTarget.attempts} lần thử
                </span>
              </div>
              <div className={styles.drawerMetaItem}>
                <span className={styles.drawerMetaLabel}>Thời gian tạo</span>
                <span className={styles.drawerMetaValue}>
                  {formatDateTime(viewErrorTarget.createdAt)}
                </span>
              </div>
              <div className={styles.drawerMetaItem}>
                <span className={styles.drawerMetaLabel}>Trạng thái</span>
                <span className={styles.drawerMetaValue}>
                  {renderStatusTag(viewErrorTarget.status)}
                </span>
              </div>
            </div>

            <div>
              <div className={styles.titleRow}>
                <ExclamationCircleOutlined className={styles.attemptsHigh} />
                <h4 className={styles.statLabel}>Thông báo lỗi từ hệ thống / máy chủ SMTP</h4>
              </div>
              <pre className={styles.errorPre}>{viewErrorTarget.lastError ?? 'Không có stack trace'}</pre>
            </div>

            {viewErrorTarget.status === 'FAILED' && (
              <div className={styles.headerActions}>
                <Button
                  type="primary"
                  icon={<RedoOutlined />}
                  loading={retryMutation.isPending}
                  onClick={() => {
                    void handleRetry(viewErrorTarget);
                    setViewErrorTarget(null);
                  }}
                  className={styles.retryBtn}
                >
                  Thử gửi lại ngay
                </Button>
                <Button
                  icon={<EditOutlined />}
                  onClick={() => {
                    handleOpenEditRecipient(viewErrorTarget);
                    setViewErrorTarget(null);
                  }}
                >
                  Sửa địa chỉ người nhận
                </Button>
              </div>
            )}
          </div>
        )}
      </Drawer>
    </div>
  );
}
