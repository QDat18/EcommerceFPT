'use client';

import { useMemo, useState } from 'react';
import Link from 'next/link';
import {
  App,
  Avatar,
  Badge,
  Button,
  Card,
  Empty,
  Input,
  Modal,
  Popconfirm,
  Radio,
  Select,
  Table,
  Tag,
  Tooltip,
} from 'antd';
import type { ColumnsType } from 'antd/es/table';
import {
  CrownOutlined,
  LockOutlined,
  PartitionOutlined,
  ReloadOutlined,
  SafetyCertificateOutlined,
  SearchOutlined,
  UnlockOutlined,
  UserOutlined,
  UserSwitchOutlined,
} from '@ant-design/icons';
import { useSession } from '@/features/auth/hooks';
import { useAdminUsers, useUpdateUserRole, useUpdateUserStatus } from '../hooks';
import type { UserDetail, UserRole } from '../types';
import styles from './UserRoleManagement.module.scss';

const ROLE_CONFIG: Record<
  UserRole,
  {
    name: string;
    tagColor: string;
    tagBorder: string;
    textColor: string;
    icon: typeof CrownOutlined;
    description: string;
    badgeText: string;
  }
> = {
  ADMIN: {
    name: 'Quản trị viên (ADMIN)',
    tagColor: '#faf5ff',
    tagBorder: '#e9d5ff',
    textColor: '#9333ea',
    icon: CrownOutlined,
    description:
      'Toàn quyền quản trị: quản lý sản phẩm, đơn hàng, khách hàng, báo cáo doanh thu, email và phân quyền hệ thống.',
    badgeText: 'Toàn quyền',
  },
  PRODUCT_OWNER: {
    name: 'Quản lý sản phẩm (PO)',
    tagColor: '#f0fdf4',
    tagBorder: '#bbf7d0',
    textColor: '#16a34a',
    icon: SafetyCertificateOutlined,
    description:
      'Quản lý sản phẩm và phê duyệt các đơn hàng thuộc các danh mục được phân công phụ trách.',
    badgeText: 'Theo danh mục',
  },
  USER: {
    name: 'Khách hàng / Thành viên (USER)',
    tagColor: '#f8fafc',
    tagBorder: '#e2e8f0',
    textColor: '#475569',
    icon: UserOutlined,
    description:
      'Tài khoản mua hàng tiêu chuẩn. Xem sản phẩm, đặt hàng, quản lý đơn cá nhân và nhận thông báo.',
    badgeText: 'Tiêu chuẩn',
  },
};

export function UserRoleManagement() {
  const { user: currentSessionUser } = useSession();
  const { message } = App.useApp();

  const { data: users = [], isLoading, isFetching, refetch } = useAdminUsers();
  const updateRoleMutation = useUpdateUserRole();
  const updateStatusMutation = useUpdateUserStatus();

  // Search & Filter state
  const [keyword, setKeyword] = useState('');
  const [roleFilter, setRoleFilter] = useState<string>('ALL');
  const [statusFilter, setStatusFilter] = useState<string>('ALL');

  // Role Switcher Modal state
  const [targetUser, setTargetUser] = useState<UserDetail | null>(null);
  const [selectedRole, setSelectedRole] = useState<UserRole>('USER');
  const [isModalOpen, setIsModalOpen] = useState(false);

  // Filtered users calculation
  const filteredUsers = useMemo(() => {
    return users.filter((u) => {
      const matchKeyword =
        !keyword ||
        u.username.toLowerCase().includes(keyword.toLowerCase()) ||
        String(u.id).includes(keyword) ||
        (u.customerName && u.customerName.toLowerCase().includes(keyword.toLowerCase())) ||
        (u.customerEmail && u.customerEmail.toLowerCase().includes(keyword.toLowerCase())) ||
        (u.customerPhone && u.customerPhone.includes(keyword));

      const matchRole = roleFilter === 'ALL' || u.role === roleFilter;
      const matchStatus = statusFilter === 'ALL' || u.status === statusFilter;

      return matchKeyword && matchRole && matchStatus;
    });
  }, [users, keyword, roleFilter, statusFilter]);

  // Statistics calculation
  const stats = useMemo(() => {
    const total = users.length;
    const admins = users.filter((u) => u.role === 'ADMIN').length;
    const pos = users.filter((u) => u.role === 'PRODUCT_OWNER').length;
    const regularUsers = users.filter((u) => u.role === 'USER').length;
    return { total, admins, pos, regularUsers };
  }, [users]);

  // Handle open role modal
  const handleOpenRoleModal = (u: UserDetail) => {
    setTargetUser(u);
    setSelectedRole(u.role);
    setIsModalOpen(true);
  };

  // Handle confirm role change
  const handleConfirmRoleChange = async () => {
    if (!targetUser) return;
    if (selectedRole === targetUser.role) {
      setIsModalOpen(false);
      return;
    }

    try {
      await updateRoleMutation.mutateAsync({
        userId: targetUser.id,
        role: selectedRole,
      });
      message.success(
        `Đã chuyển vai trò của tài khoản "${targetUser.username}" thành ${selectedRole} thành công.`
      );
      setIsModalOpen(false);
      setTargetUser(null);
    } catch (err) {
      const errorMsg =
        err instanceof Error ? err.message : 'Không thể thay đổi vai trò người dùng.';
      message.error(errorMsg);
    }
  };

  // Handle toggle user status
  const handleToggleStatus = async (u: UserDetail) => {
    const nextStatus = u.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';
    try {
      await updateStatusMutation.mutateAsync({
        userId: u.id,
        status: nextStatus,
      });
      message.success(
        `Đã ${nextStatus === 'ACTIVE' ? 'mở khóa' : 'vô hiệu hóa'} tài khoản "${u.username}".`
      );
    } catch (err) {
      const errorMsg =
        err instanceof Error ? err.message : 'Không thể cập nhật trạng thái người dùng.';
      message.error(errorMsg);
    }
  };

  // Table columns definition
  const columns: ColumnsType<UserDetail> = [
    {
      title: 'Tài khoản',
      key: 'user',
      width: 220,
      render: (_, record) => {
        const isSelf = currentSessionUser?.userId === record.id;
        const initials = record.username.slice(0, 2).toUpperCase();

        const avatarClass =
          record.role === 'ADMIN'
            ? styles.avatarAdmin
            : record.role === 'PRODUCT_OWNER'
              ? styles.avatarPO
              : styles.avatarUser;

        return (
          <div className={styles.userCell}>
            <Avatar size={40} className={`${styles.userAvatar} ${avatarClass}`}>
              {initials}
            </Avatar>
            <div className={styles.userNameBox}>
              <div className={styles.usernameRow}>
                <span className={styles.usernameText}>{record.username}</span>
                {isSelf && <Tag className={styles.youTag}>Bạn</Tag>}
              </div>
              <span className={styles.userIdText}>ID: #{record.id}</span>
            </div>
          </div>
        );
      },
    },
    {
      title: 'Khách hàng liên kết',
      key: 'customer',
      width: 240,
      render: (_, record) => {
        if (!record.customerName && !record.customerEmail) {
          return <span className={styles.noCustomerTag}>Chưa liên kết</span>;
        }
        return (
          <div className={styles.customerBox}>
            <span className={styles.customerName}>{record.customerName || record.username}</span>
            <div className={styles.customerMeta}>
              {record.customerEmail && <span>{record.customerEmail}</span>}
              {record.customerPhone && <span>· {record.customerPhone}</span>}
            </div>
          </div>
        );
      },
    },
    {
      title: 'Vai trò (Role)',
      dataIndex: 'role',
      key: 'role',
      width: 190,
      render: (role: UserRole) => {
        const conf = ROLE_CONFIG[role] || ROLE_CONFIG.USER;
        const Icon = conf.icon;

        return (
          <Tag
            icon={<Icon />}
            color={role === 'ADMIN' ? 'purple' : role === 'PRODUCT_OWNER' ? 'blue' : 'default'}
          >
            {conf.name}
          </Tag>
        );
      },
    },
    {
      title: 'Danh mục phụ trách (PO)',
      key: 'categories',
      render: (_, record) => {
        if (record.role !== 'PRODUCT_OWNER') {
          return <span className={styles.emptyCategory}>—</span>;
        }

        if (!record.managedCategories || record.managedCategories.length === 0) {
          return (
            <Tooltip title="Tài khoản PO chưa được phân công danh mục nào. Hãy click 'Phân công PO' để gán.">
              <Tag color="warning">Chưa gán danh mục</Tag>
            </Tooltip>
          );
        }

        return (
          <div className={styles.categoryList}>
            {record.managedCategories.map((catName) => (
              <Tag key={catName} className={styles.categoryTag}>
                {catName}
              </Tag>
            ))}
          </div>
        );
      },
    },
    {
      title: 'Trạng thái',
      dataIndex: 'status',
      key: 'status',
      width: 130,
      render: (status: string) => (
        <Badge
          status={status === 'ACTIVE' ? 'success' : 'error'}
          text={status === 'ACTIVE' ? 'Hoạt động' : 'Đã khóa'}
        />
      ),
    },
    {
      title: 'Thao tác',
      key: 'actions',
      width: 220,
      align: 'right',
      render: (_, record) => {
        const isSelf = currentSessionUser?.userId === record.id;

        return (
          <div className={styles.actionsCell}>
            <Tooltip
              title={
                isSelf
                  ? 'Không thể tự thay đổi vai trò của tài khoản đang đăng nhập'
                  : 'Chuyển đổi quyền hạn của tài khoản này'
              }
            >
              <Button
                type="primary"
                ghost
                size="small"
                icon={<UserSwitchOutlined />}
                disabled={isSelf}
                onClick={() => handleOpenRoleModal(record)}
                className={styles.roleSwitchBtn}
              >
                Chuyển Role
              </Button>
            </Tooltip>

            <Tooltip
              title={
                isSelf
                  ? 'Không thể tự vô hiệu hóa tài khoản của chính mình'
                  : record.status === 'ACTIVE'
                    ? 'Khóa tài khoản này'
                    : 'Mở khóa tài khoản'
              }
            >
              <Popconfirm
                title={
                  record.status === 'ACTIVE'
                    ? `Bạn có chắc muốn vô hiệu hóa tài khoản "${record.username}"?`
                    : `Mở khóa và kích hoạt lại tài khoản "${record.username}"?`
                }
                disabled={isSelf}
                onConfirm={() => void handleToggleStatus(record)}
                okText="Đồng ý"
                cancelText="Hủy"
              >
                <Button
                  danger={record.status === 'ACTIVE'}
                  size="small"
                  disabled={isSelf}
                  loading={updateStatusMutation.isPending}
                  icon={record.status === 'ACTIVE' ? <LockOutlined /> : <UnlockOutlined />}
                  className={styles.statusToggleBtn}
                >
                  {record.status === 'ACTIVE' ? 'Khóa' : 'Mở'}
                </Button>
              </Popconfirm>
            </Tooltip>
          </div>
        );
      },
    },
  ];

  return (
    <div className={styles.container}>
      {/* Header Banner */}
      <div className={styles.pageHeader}>
        <div className={styles.headerTitleBox}>
          <h1 className={styles.pageTitle}>
            <UserSwitchOutlined className={styles.titleIcon} />
            Phân quyền người dùng
          </h1>
          <p className={styles.pageSubtitle}>
            Quản trị và phân cấp vai trò người dùng (ADMIN, PRODUCT_OWNER, USER), điều phối thẩm quyền duyệt đơn và quản lý tài khoản.
          </p>
        </div>

        <div className={styles.headerActions}>
          <Link href="/admin/po-assignments">
            <Button icon={<PartitionOutlined />} className={styles.poAssignBtn}>
              Phân công danh mục PO
            </Button>
          </Link>
          <Button
            icon={<ReloadOutlined spin={isFetching} />}
            onClick={() => void refetch()}
            title="Làm mới danh sách"
          >
            Làm mới
          </Button>
        </div>
      </div>

      {/* Stats Cards */}
      <div className={styles.statsGrid}>
        <div className={styles.statCard}>
          <div className={`${styles.statIconBox} ${styles.iconAll}`}>
            <UserOutlined />
          </div>
          <div className={styles.statInfo}>
            <span className={styles.statLabel}>Tổng tài khoản</span>
            <span className={styles.statValue}>{stats.total}</span>
          </div>
        </div>

        <div className={styles.statCard}>
          <div className={`${styles.statIconBox} ${styles.iconAdmin}`}>
            <CrownOutlined />
          </div>
          <div className={styles.statInfo}>
            <span className={styles.statLabel}>Quản trị viên (ADMIN)</span>
            <span className={styles.statValue}>{stats.admins}</span>
          </div>
        </div>

        <div className={styles.statCard}>
          <div className={`${styles.statIconBox} ${styles.iconPO}`}>
            <SafetyCertificateOutlined />
          </div>
          <div className={styles.statInfo}>
            <span className={styles.statLabel}>Quản lý SP (PO)</span>
            <span className={styles.statValue}>{stats.pos}</span>
          </div>
        </div>

        <div className={styles.statCard}>
          <div className={`${styles.statIconBox} ${styles.iconUser}`}>
            <UserOutlined />
          </div>
          <div className={styles.statInfo}>
            <span className={styles.statLabel}>Khách hàng (USER)</span>
            <span className={styles.statValue}>{stats.regularUsers}</span>
          </div>
        </div>
      </div>

      {/* Control Bar */}
      <div className={styles.toolbarCard}>
        <Input
          prefix={<SearchOutlined />}
          placeholder="Tìm theo username, tên khách hàng, email, SĐT..."
          value={keyword}
          onChange={(e) => setKeyword(e.target.value)}
          allowClear
          className={styles.searchBox}
        />

        <div className={styles.filterGroup}>
          <Select
            value={roleFilter}
            onChange={setRoleFilter}
            className={styles.filterSelect}
            options={[
              { value: 'ALL', label: 'Tất cả vai trò' },
              { value: 'ADMIN', label: 'Quản trị viên (ADMIN)' },
              { value: 'PRODUCT_OWNER', label: 'Quản lý SP (PO)' },
              { value: 'USER', label: 'Khách hàng (USER)' },
            ]}
          />

          <Select
            value={statusFilter}
            onChange={setStatusFilter}
            className={styles.statusSelect}
            options={[
              { value: 'ALL', label: 'Tất cả trạng thái' },
              { value: 'ACTIVE', label: 'Hoạt động' },
              { value: 'INACTIVE', label: 'Đã khóa' },
            ]}
          />
        </div>
      </div>

      {/* Users Table */}
      <Card className={styles.tableCard} styles={{ body: { padding: 0 } }}>
        <Table<UserDetail>
          rowKey="id"
          columns={columns}
          dataSource={filteredUsers}
          loading={isLoading}
          pagination={{
            pageSize: 10,
            showSizeChanger: true,
            pageSizeOptions: ['10', '20', '50'],
            showTotal: (total, range) => `${range[0]}-${range[1]} / ${total} tài khoản`,
          }}
          locale={{
            emptyText: (
              <Empty
                image={Empty.PRESENTED_IMAGE_SIMPLE}
                description="Không tìm thấy tài khoản người dùng phù hợp."
              />
            ),
          }}
        />
      </Card>

      {/* Role Switcher Modal */}
      <Modal
        title={
          <span>
            <UserSwitchOutlined /> Chuyển đổi vai trò người dùng
          </span>
        }
        open={isModalOpen}
        onCancel={() => {
          setIsModalOpen(false);
          setTargetUser(null);
        }}
        onOk={() => void handleConfirmRoleChange()}
        confirmLoading={updateRoleMutation.isPending}
        okText="Xác nhận chuyển Role"
        cancelText="Đóng"
        width={560}
        destroyOnClose
      >
        {targetUser && (
          <div>
            <div className={styles.modalTargetBox}>
              <div className={styles.modalTargetLeft}>
                <Avatar size={40} className={styles.userAvatar}>
                  {targetUser.username.slice(0, 2).toUpperCase()}
                </Avatar>
                <div>
                  <div className={styles.modalTargetUser}>
                    {targetUser.username} (#{targetUser.id})
                  </div>
                  <div className={styles.modalTargetSubtitle}>
                    {targetUser.customerName || targetUser.customerEmail || 'Chưa liên kết hồ sơ'}
                  </div>
                </div>
              </div>
              <Tag color={targetUser.role === 'ADMIN' ? 'purple' : targetUser.role === 'PRODUCT_OWNER' ? 'blue' : 'default'}>
                Hiện tại: {targetUser.role}
              </Tag>
            </div>

            <div className={styles.roleCardsList}>
              {(['USER', 'PRODUCT_OWNER', 'ADMIN'] as UserRole[]).map((role) => {
                const conf = ROLE_CONFIG[role];
                const Icon = conf.icon;
                const isSelected = selectedRole === role;

                return (
                  <div
                    key={role}
                    className={`${styles.roleOptionCard} ${isSelected ? styles.roleSelected : ''}`}
                    onClick={() => setSelectedRole(role)}
                  >
                    <Radio checked={isSelected} className={styles.roleRadio} />
                    <div className={styles.roleCardBody}>
                      <div className={styles.roleCardHeader}>
                        <Icon />
                        <span className={styles.roleCardTitle}>{conf.name}</span>
                        <Tag color={isSelected ? 'blue' : 'default'}>{conf.badgeText}</Tag>
                      </div>
                      <p className={styles.roleCardDesc}>{conf.description}</p>
                      {role === 'PRODUCT_OWNER' && (
                        <span className={styles.roleCardTip}>
                          💡 Sau khi chuyển sang PO, bạn có thể phân công danh mục phụ trách ở trang Phân công PO.
                        </span>
                      )}
                    </div>
                  </div>
                );
              })}
            </div>

            {targetUser.role === 'PRODUCT_OWNER' && selectedRole !== 'PRODUCT_OWNER' && (
              <div className={styles.modalNotice}>
                <Tag color="warning">
                  ⚠️ Lưu ý: Chuyển tài khoản khỏi PO sẽ tự động gỡ các danh mục đang được phân công cho người này.
                </Tag>
              </div>
            )}
          </div>
        )}
      </Modal>
    </div>
  );
}
