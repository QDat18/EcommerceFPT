'use client';

import { useState } from 'react';
import Link from 'next/link';
import { useRouter } from 'next/navigation';
import { App, Avatar, Badge, Button, Divider, Dropdown, Tag } from 'antd';
import {
  CrownOutlined,
  DashboardOutlined,
  DownOutlined,
  IdcardOutlined,
  LogoutOutlined,
  MailOutlined,
  PhoneOutlined,
  ShopOutlined,
  UserOutlined,
} from '@ant-design/icons';
import { useLogout, useSession } from '@/features/auth/hooks';
import styles from './AdminShell.module.scss';

export function AdminUserMenu() {
  const { user } = useSession();
  const logout = useLogout();
  const router = useRouter();
  const { message } = App.useApp();
  const [open, setOpen] = useState(false);

  if (!user) {
    return <Link href="/login" className={styles.loginBtn}>Đăng nhập</Link>;
  }

  const roleMeta = {
    ADMIN: { label: 'Quản trị viên', color: 'blue', icon: <CrownOutlined /> },
    PRODUCT_OWNER: { label: 'Product_Owner', color: 'purple', icon: <IdcardOutlined /> },
    USER: { label: 'Khách hàng', color: 'green', icon: <UserOutlined /> },
  }[user.role] ?? { label: user.role, color: 'default', icon: <UserOutlined /> };

  const handleLogout = async () => {
    try {
      await logout.mutateAsync();
      message.success('Đã đăng xuất thành công');
    } catch {
      message.warning('Đã xóa phiên trên trình duyệt.');
    } finally {
      router.replace('/login');
    }
  };

  const initial = (user.fullName || user.username || 'A').charAt(0).toUpperCase();

  return (
    <Dropdown
      trigger={['click']}
      placement="bottomRight"
      open={open}
      onOpenChange={setOpen}
      popupRender={() => (
        <div className={styles.userDropdownPopup}>
          {/* USER HEADER INFO */}
          <div className={styles.dropdownHeader}>
            <Avatar
              size={48}
              className={styles.headerAvatar}
              style={{
                backgroundColor: user.role === 'ADMIN' ? '#2563eb' : '#7c3aed',
              }}
            >
              {initial}
            </Avatar>
            <div className={styles.headerInfo}>
              <div className={styles.headerName} title={user.fullName || user.username}>
                {user.fullName || user.username}
              </div>
              <div className={styles.headerUsername}>@{user.username}</div>
              <div className={styles.headerBadges}>
                <Tag color={roleMeta.color} icon={roleMeta.icon} className={styles.roleTag}>
                  {roleMeta.label}
                </Tag>
                <Badge
                  status={user.status === 'ACTIVE' ? 'success' : 'default'}
                  text={<span className={styles.statusText}>{user.status === 'ACTIVE' ? 'Hoạt động' : user.status}</span>}
                />
              </div>
            </div>
          </div>

          <Divider className={styles.dropdownDivider} />

          {/* DETAILED USER INFO */}
          <div className={styles.detailsList}>
            <div className={styles.detailRow}>
              <MailOutlined className={styles.detailIcon} />
              <span className={styles.detailLabel}>Email:</span>
              <span className={styles.detailValue} title={user.email ?? ''}>
                {user.email || 'Chưa liên kết email'}
              </span>
            </div>
            <div className={styles.detailRow}>
              <PhoneOutlined className={styles.detailIcon} />
              <span className={styles.detailLabel}>SĐT:</span>
              <span className={styles.detailValue}>
                {user.phone || 'Chưa liên kết SĐT'}
              </span>
            </div>
            <div className={styles.detailRow}>
              <IdcardOutlined className={styles.detailIcon} />
              <span className={styles.detailLabel}>Mã định danh:</span>
              <span className={styles.detailValue}>
                User #{user.userId} {user.customerId ? `· KH #${user.customerId}` : ''}
              </span>
            </div>
          </div>

          <Divider className={styles.dropdownDivider} />

          {/* QUICK NAVIGATION LINKS */}
          <div className={styles.dropdownLinks}>
            <Link
              href="/admin/dashboard"
              className={styles.dropdownLinkItem}
              onClick={() => setOpen(false)}
            >
              <DashboardOutlined /> Bảng điều khiển (Dashboard)
            </Link>
            <Link
              href={user.role === 'PRODUCT_OWNER' ? '/owner/account' : '/admin/account'}
              className={styles.dropdownLinkItem}
              onClick={() => setOpen(false)}
            >
              <UserOutlined /> Thông tin tài khoản quản trị
            </Link>
            <Link
              href="/products"
              target="_blank"
              className={styles.dropdownLinkItem}
              onClick={() => setOpen(false)}
            >
              <ShopOutlined /> Xem giao diện Cửa hàng (iStore) ↗
            </Link>
          </div>

          <Divider className={styles.dropdownDivider} />

          {/* LOGOUT BUTTON */}
          <div className={styles.logoutWrapper}>
            <Button
              danger
              block
              icon={<LogoutOutlined />}
              loading={logout.isPending}
              onClick={handleLogout}
              className={styles.logoutBtn}
            >
              Đăng xuất tài khoản
            </Button>
          </div>
        </div>
      )}
    >
      <button className={styles.userTriggerBtn} aria-label="Hồ sơ tài khoản quản trị" aria-expanded={open}>
        <Avatar
          size={34}
          className={styles.triggerAvatar}
          style={{
            backgroundColor: user.role === 'ADMIN' ? '#2563eb' : '#7c3aed',
          }}
        >
          {initial}
        </Avatar>
        <div className={styles.triggerText}>
          <span className={styles.triggerName}>{user.fullName || user.username}</span>
          <span className={styles.triggerRole}>
            {user.role === 'ADMIN' ? 'Quản trị viên' : user.role === 'PRODUCT_OWNER' ? 'Chủ hàng' : 'Người dùng'}
          </span>
        </div>
        <DownOutlined className={`${styles.triggerChevron} ${open ? styles.chevronOpen : ''}`} />
      </button>
    </Dropdown>
  );
}
