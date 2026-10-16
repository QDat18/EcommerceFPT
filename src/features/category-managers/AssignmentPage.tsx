'use client';

import { useMemo, useState } from 'react';
import Link from 'next/link';
import {
  Alert,
  App,
  Avatar,
  Badge,
  Button,
  Card,
  Empty,
  Input,
  Popconfirm,
  Select,
  Table,
  Tag,
} from 'antd';
import type { ColumnsType } from 'antd/es/table';
import {
  AppstoreOutlined,
  CheckCircleOutlined,
  ExclamationCircleOutlined,
  PartitionOutlined,
  SafetyCertificateOutlined,
  SearchOutlined,
  SyncOutlined,
  UserOutlined,
  UserSwitchOutlined,
} from '@ant-design/icons';
import { useAssignments, useAssignmentAccounts, useAssignCategories } from './hooks';
import type { Assignment } from './api';
import styles from './Assignment.module.scss';

export function AssignmentPage() {
  const { message } = App.useApp();
  const query = useAssignments();
  const accounts = useAssignmentAccounts();
  const save = useAssignCategories();

  const [selectedUserId, setSelectedUserId] = useState<number | undefined>();
  const [selectedCategoryIds, setSelectedCategoryIds] = useState<number[]>([]);
  const [categoryKeyword, setCategoryKeyword] = useState('');

  const isFetching = query.isFetching || accounts.isFetching;

  // Lọc các tài khoản có vai trò PRODUCT_OWNER đang ACTIVE
  const poAccounts = useMemo(() => {
    return (
      accounts.data?.filter(
        (a) => a.role === 'PRODUCT_OWNER' && a.status === 'ACTIVE'
      ) ?? []
    );
  }, [accounts.data]);

  // Thống kê phân công
  const stats = useMemo(() => {
    const totalCategories = query.data?.length ?? 0;
    const assignedCategories =
      query.data?.filter((a) => a.userId != null).length ?? 0;
    const unassignedCategories = totalCategories - assignedCategories;
    const totalPOs = poAccounts.length;

    return {
      totalCategories,
      assignedCategories,
      unassignedCategories,
      totalPOs,
    };
  }, [query.data, poAccounts]);

  // PO đang được chọn
  const selectedPO = useMemo(() => {
    return poAccounts.find((p) => p.userId === selectedUserId);
  }, [poAccounts, selectedUserId]);

  // Danh mục hiện đang gán cho PO được chọn trong DB
  const currentlyAssignedToSelectedPO = useMemo(() => {
    if (!selectedUserId || !query.data) return [];
    return query.data.filter((a) => a.userId === selectedUserId);
  }, [selectedUserId, query.data]);

  // Chọn PO
  const handleSelectPO = (id: number | undefined) => {
    setSelectedUserId(id);
    if (id) {
      const assignedIds =
        query.data?.filter((a) => a.userId === id).map((a) => a.categoryId) ?? [];
      setSelectedCategoryIds(assignedIds);
    } else {
      setSelectedCategoryIds([]);
    }
  };

  // Làm mới số liệu
  const handleRefresh = async () => {
    await Promise.all([query.refetch(), accounts.refetch()]);
    void message.success('Đã cập nhật dữ liệu phân công mới nhất');
  };

  // Lưu phân công
  const handleSave = async () => {
    if (!selectedUserId) return;
    try {
      await save.mutateAsync({
        userId: selectedUserId,
        categoryIds: selectedCategoryIds,
      });
      void message.success(
        `Đã lưu phân công ${selectedCategoryIds.length} danh mục cho PO "${selectedPO?.username}".`
      );
    } catch (err) {
      const errorMsg =
        err instanceof Error ? err.message : 'Không thể lưu phân công.';
      void message.error(errorMsg);
    }
  };

  // Gỡ phân công
  const handleClearAssignments = async () => {
    if (!selectedUserId) return;
    try {
      await save.mutateAsync({
        userId: selectedUserId,
        categoryIds: [],
      });
      setSelectedCategoryIds([]);
      void message.success(
        `Đã gỡ toàn bộ danh mục của PO "${selectedPO?.username}".`
      );
    } catch (err) {
      const errorMsg =
        err instanceof Error ? err.message : 'Không thể gỡ phân công.';
      void message.error(errorMsg);
    }
  };

  // Tìm kiếm danh mục trong bảng
  const filteredAssignments = useMemo(() => {
    if (!query.data) return [];
    if (!categoryKeyword.trim()) return query.data;
    const kw = categoryKeyword.toLowerCase().trim();
    return query.data.filter(
      (a) =>
        a.categoryName.toLowerCase().includes(kw) ||
        String(a.categoryId).includes(kw) ||
        (a.username && a.username.toLowerCase().includes(kw))
    );
  }, [query.data, categoryKeyword]);

  // Cấu hình bảng
  const columns: ColumnsType<Assignment> = [
    {
      title: 'Danh mục sản phẩm',
      key: 'category',
      render: (_, record) => (
        <div className={styles.categoryCell}>
          <Tag className={styles.categoryIdTag}>#{record.categoryId}</Tag>
          <span className={styles.categoryNameText}>{record.categoryName}</span>
        </div>
      ),
    },
    {
      title: 'PO phụ trách',
      key: 'po',
      render: (_, record) => {
        if (!record.userId) {
          return <Tag color="warning" className={styles.unassignedTag}>Chưa phân công</Tag>;
        }

        return (
          <div className={styles.assignedPOCell}>
            <Avatar size={26} className={styles.poAvatar}>
              {record.username?.slice(0, 2).toUpperCase()}
            </Avatar>
            <span className={styles.assignedPOUsername}>{record.username}</span>
            <Tag color="blue">PO #{record.userId}</Tag>
          </div>
        );
      },
    },
    {
      title: 'Thao tác',
      key: 'action',
      width: 140,
      align: 'right',
      render: (_, record) => (
        <Button
          size="small"
          type="link"
          className={styles.quickAssignBtn}
          onClick={() => {
            if (record.userId) {
              handleSelectPO(record.userId);
            } else if (poAccounts.length > 0) {
              const targetPOId = selectedUserId ?? poAccounts[0].userId;
              handleSelectPO(targetPOId);
              setSelectedCategoryIds((prev) =>
                prev.includes(record.categoryId)
                  ? prev
                  : [...prev, record.categoryId]
              );
            }
          }}
        >
          {record.userId ? 'Xem PO này' : 'Gán vào Form'}
        </Button>
      ),
    },
  ];

  return (
    <div className={styles.container}>
      {/* Header chuẩn phong cách Dashboard */}
      <div className={styles.header}>
        <div className={styles.headerInfo}>
          <div className={styles.titleRow}>
            <h1 className={styles.title}>Phân công PO Quản lý Danh mục</h1>
            <span className={styles.badgeCode}>C2 · P1</span>
          </div>
          <p className={styles.subtitle}>
            Thiết lập quyền quản trị và giám sát danh mục sản phẩm cho các Product Owner (PO), kiểm soát phạm vi duyệt đơn và quản lý vòng đời mặt hàng.
          </p>
        </div>

        <div className={styles.headerActions}>
          <Button
            icon={<SyncOutlined spin={isFetching} />}
            onClick={handleRefresh}
            className={styles.refreshBtn}
          >
            Làm mới số liệu
          </Button>

          <Link href="/admin/users">
            <Button
              type="primary"
              icon={<UserSwitchOutlined />}
              className={styles.primaryActionBtn}
            >
              Phân quyền người dùng (Cấp PO)
            </Button>
          </Link>
        </div>
      </div>

      {/* 4 Thẻ KPI Thống kê chuẩn phong cách */}
      <div className={styles.kpiGrid}>
        {/* Tổng danh mục */}
        <div className={styles.kpiCard}>
          <div className={`${styles.kpiIconBox} ${styles.blueIcon}`}>
            <AppstoreOutlined />
          </div>
          <div className={styles.kpiMeta}>
            <span className={styles.kpiLabel}>Tổng danh mục sản phẩm</span>
            <span className={styles.kpiValue}>{stats.totalCategories}</span>
            <span className={styles.kpiSub}>Toàn bộ danh mục hệ thống</span>
          </div>
        </div>

        {/* Đã có PO phụ trách */}
        <div className={styles.kpiCard}>
          <div className={`${styles.kpiIconBox} ${styles.emeraldIcon}`}>
            <CheckCircleOutlined />
          </div>
          <div className={styles.kpiMeta}>
            <span className={styles.kpiLabel}>Đã có PO phụ trách</span>
            <span className={styles.kpiValue}>{stats.assignedCategories}</span>
            <span className={styles.kpiSub}>Được giám sát trực tiếp</span>
          </div>
        </div>

        {/* Chưa có PO */}
        <div className={styles.kpiCard}>
          <div className={`${styles.kpiIconBox} ${styles.amberIcon}`}>
            <ExclamationCircleOutlined />
          </div>
          <div className={styles.kpiMeta}>
            <span className={styles.kpiLabel}>Chưa phân công PO</span>
            <span className={styles.kpiValue} style={{ color: stats.unassignedCategories > 0 ? '#d97706' : 'inherit' }}>
              {stats.unassignedCategories}
            </span>
            <span className={styles.kpiSub}>Cần gán quyền quản trị</span>
          </div>
        </div>

        {/* Tài khoản PO hoạt động */}
        <div className={styles.kpiCard}>
          <div className={`${styles.kpiIconBox} ${styles.purpleIcon}`}>
            <SafetyCertificateOutlined />
          </div>
          <div className={styles.kpiMeta}>
            <span className={styles.kpiLabel}>Tài khoản PO hoạt động</span>
            <span className={styles.kpiValue}>{stats.totalPOs}</span>
            <span className={styles.kpiSub}>Đã cấp quyền Product Owner</span>
          </div>
        </div>
      </div>

      {/* Bố cục 2 Cột: Form thiết lập + Bảng hiện trạng */}
      <div className={styles.mainGrid}>
        {/* Cột trái: Form phân công */}
        <Card
          className={styles.formCard}
          title={
            <span className={styles.cardHeaderTitle}>
              <UserOutlined style={{ color: '#2563eb' }} /> Thiết lập phân công cho PO
            </span>
          }
        >
          <div className={styles.formBox}>
            {poAccounts.length === 0 && !accounts.isLoading ? (
              <div className={styles.noPoWarning}>
                <div className={styles.warningHeader}>
                  <ExclamationCircleOutlined /> Chưa có tài khoản Product Owner (PO)
                </div>
                <p className={styles.warningDesc}>
                  Hệ thống hiện chưa có người dùng nào được cấp vai trò <strong>PRODUCT_OWNER</strong>. Vui lòng chuyển sang trang Phân quyền người dùng để nâng quyền tài khoản thành PO trước khi thực hiện phân công danh mục.
                </p>
                <Link href="/admin/users">
                  <Button
                    type="primary"
                    icon={<UserSwitchOutlined />}
                    className={styles.warningBtn}
                  >
                    Đến trang Phân quyền ngay
                  </Button>
                </Link>
              </div>
            ) : (
              <>
                {/* Chọn tài khoản PO */}
                <div className={styles.fieldGroup}>
                  <label className={styles.fieldLabel} htmlFor="po-select">
                    <span>Tài khoản Product Owner (PO) *</span>
                    <span className={styles.fieldHint}>
                      Chỉ hiển thị người dùng có Role PO
                    </span>
                  </label>
                  <Select
                    id="po-select"
                    className={styles.selectInput}
                    placeholder="-- Chọn tài khoản PO để phân công --"
                    value={selectedUserId}
                    onChange={handleSelectPO}
                    loading={accounts.isLoading}
                    allowClear
                    options={poAccounts.map((a) => {
                      const currentCount =
                        query.data?.filter((c) => c.userId === a.userId).length ?? 0;
                      return {
                        value: a.userId,
                        label: (
                          <div className={styles.poOptionItem}>
                            <div className={styles.poOptionLeft}>
                              <Avatar size={20} className={styles.poAvatar}>
                                {a.username.slice(0, 2).toUpperCase()}
                              </Avatar>
                              <span className={styles.poUsername}>{a.username}</span>
                              <span className={styles.poId}>(#{a.userId})</span>
                            </div>
                            <Tag color="cyan">{currentCount} danh mục</Tag>
                          </div>
                        ),
                      };
                    })}
                  />
                </div>

                {/* Chọn danh mục */}
                <div className={styles.fieldGroup}>
                  <label className={styles.fieldLabel} htmlFor="categories-select">
                    <span>Danh mục sản phẩm phụ trách</span>
                    <span className={styles.fieldHint}>
                      {selectedCategoryIds.length} danh mục được chọn
                    </span>
                  </label>
                  <Select
                    id="categories-select"
                    mode="multiple"
                    className={styles.selectInput}
                    placeholder={
                      selectedUserId
                        ? 'Chọn các danh mục giao cho PO này'
                        : 'Vui lòng chọn tài khoản PO ở trên trước'
                    }
                    disabled={!selectedUserId}
                    value={selectedCategoryIds}
                    onChange={setSelectedCategoryIds}
                    options={query.data?.map((c) => {
                      const isAssignedToOther =
                        Boolean(c.userId) && c.userId !== selectedUserId;
                      return {
                        value: c.categoryId,
                        label: isAssignedToOther
                          ? `${c.categoryName} (Đang giao: ${c.username})`
                          : c.categoryName,
                        disabled: isAssignedToOther,
                      };
                    })}
                  />
                </div>

                {/* Alert quy tắc */}
                <Alert
                  type="info"
                  showIcon
                  message="Nguyên tắc phân công"
                  description="Mỗi danh mục sản phẩm chỉ thuộc quyền quản lý của duy nhất 1 PO. Lưu phân công sẽ cập nhật lại toàn bộ danh mục của PO đã chọn."
                />

                {/* Tóm tắt lựa chọn */}
                {selectedPO && (
                  <div className={styles.selectionSummary}>
                    <div className={styles.summaryRow}>
                      <span className={styles.summaryLabel}>PO đang chọn:</span>
                      <span className={styles.summaryValue}>
                        {selectedPO.username} (#{selectedPO.userId})
                      </span>
                    </div>
                    <div className={styles.summaryRow}>
                      <span className={styles.summaryLabel}>Hiện đang quản lý:</span>
                      <span className={styles.summaryValue}>
                        {currentlyAssignedToSelectedPO.length} danh mục
                      </span>
                    </div>
                    <div className={styles.summaryRow}>
                      <span className={styles.summaryLabel}>Sau khi lưu:</span>
                      <span className={styles.summaryValue} style={{ color: '#2563eb' }}>
                        {selectedCategoryIds.length} danh mục
                      </span>
                    </div>
                  </div>
                )}

                {/* Thao tác nút */}
                <div className={styles.actionsRow}>
                  <Popconfirm
                    title="Xác nhận lưu phân công?"
                    description={`Gán ${selectedCategoryIds.length} danh mục cho PO "${selectedPO?.username}"?`}
                    disabled={!selectedUserId || save.isPending}
                    onConfirm={() => void handleSave()}
                    okText="Xác nhận"
                    cancelText="Hủy"
                  >
                    <Button
                      type="primary"
                      className={styles.saveBtn}
                      loading={save.isPending}
                      disabled={!selectedUserId}
                      icon={<CheckCircleOutlined />}
                    >
                      Lưu phân công
                    </Button>
                  </Popconfirm>

                  {currentlyAssignedToSelectedPO.length > 0 && (
                    <Popconfirm
                      title="Gỡ toàn bộ danh mục?"
                      description={`Bạn có chắc muốn gỡ toàn bộ danh mục của PO "${selectedPO?.username}"? Tài khoản này vẫn giữ quyền PO.`}
                      disabled={!selectedUserId || save.isPending}
                      onConfirm={() => void handleClearAssignments()}
                      okText="Gỡ toàn bộ"
                      cancelText="Hủy"
                      okButtonProps={{ danger: true }}
                    >
                      <Button
                        danger
                        className={styles.clearAssignBtn}
                        loading={save.isPending}
                        disabled={!selectedUserId}
                      >
                        Gỡ phân công
                      </Button>
                    </Popconfirm>
                  )}
                </div>
              </>
            )}
          </div>
        </Card>

        {/* Cột phải: Bảng hiện trạng phân công */}
        <Card
          className={styles.tableCard}
          title={
            <span className={styles.cardHeaderTitle}>
              <PartitionOutlined style={{ color: '#2563eb' }} /> Hiện trạng phân công theo danh mục
            </span>
          }
          extra={
            <Badge
              count={`${stats.assignedCategories}/${stats.totalCategories} đã phân công`}
              color={stats.unassignedCategories === 0 ? '#10b981' : '#f59e0b'}
            />
          }
        >
          <div className={styles.tableToolbar}>
            <Input
              prefix={<SearchOutlined />}
              placeholder="Tìm theo tên danh mục hoặc tên PO..."
              value={categoryKeyword}
              onChange={(e) => setCategoryKeyword(e.target.value)}
              allowClear
              className={styles.categorySearchInput}
            />
          </div>

          <Table<Assignment>
            rowKey="categoryId"
            dataSource={filteredAssignments}
            columns={columns}
            loading={query.isLoading}
            pagination={{
              pageSize: 10,
              showSizeChanger: true,
              pageSizeOptions: ['10', '20', '50'],
              showTotal: (total) => `Tổng cộng ${total} danh mục`,
            }}
            locale={{
              emptyText: (
                <Empty
                  image={Empty.PRESENTED_IMAGE_SIMPLE}
                  description="Không tìm thấy danh mục phù hợp."
                />
              ),
            }}
          />
        </Card>
      </div>
    </div>
  );
}
