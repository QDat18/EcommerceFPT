'use client';
import { useState } from 'react';
import Link from 'next/link';
import { useRouter } from 'next/navigation';
import { App, Dropdown, Spin } from 'antd';
import { DownOutlined, HistoryOutlined, LogoutOutlined, UserOutlined } from '@ant-design/icons';
import { useLogout, useSession } from '@/features/auth/hooks';
import { useOrderList } from '@/features/orders/hooks';
import { STATUS_META } from '@/features/orders/status-rules';
import { formatMoney } from '@/lib/format';
import styles from './ShopShell.module.scss';

export function HeaderAccountMenu() {
  const { user } = useSession(); const logout = useLogout(); const router = useRouter(); const { message } = App.useApp();
  if (!user) {
    return (
      <div className={styles.authActions}>
        <Link className={styles.loginBtn} href="/login">Đăng nhập</Link>
        <Link className={styles.registerBtn} href="/register">Đăng ký</Link>
      </div>
    );
  }
  return <Dropdown trigger={['click']} placement="bottomRight" menu={{ items: [
    { key: 'identity', disabled: true, label: <span className={styles.identity}>{user.fullName || user.username}</span> },
    { key: 'account', icon: <UserOutlined />, label: <Link href="/account">Thông tin tài khoản</Link> },
    ...(user.role !== 'USER' ? [{ key: 'admin', label: <Link href={user.role==='ADMIN'?'/admin/dashboard':'/owner'}>{user.role==='ADMIN'?'Quản trị hệ thống':'Không gian Owner'}</Link> }] : []),
    { type: 'divider' },
    { key: 'logout', danger: true, icon: <LogoutOutlined />, disabled: logout.isPending, label: logout.isPending ? 'Đang đăng xuất…' : 'Đăng xuất' },
  ], onClick: async ({ key }) => { if (key !== 'logout') return; try { await logout.mutateAsync(); } catch { message.warning('Đã xóa phiên trên trình duyệt. Máy chủ chưa xác nhận thu hồi phiên.'); } finally { router.replace('/login'); } } }}>
    <button className={styles.menuButton} aria-label="Tài khoản" title="Thông tin và đăng xuất"><UserOutlined /><DownOutlined className={styles.chevron} /></button>
  </Dropdown>;
}

export function HeaderOrdersMenu() {
  const { user } = useSession(); const [open, setOpen] = useState(false); const orders = useOrderList(0, undefined, open && Boolean(user));
  if (!user) return null;
  return <Dropdown trigger={['click']} placement="bottomRight" open={open} onOpenChange={setOpen} popupRender={() => <div className={styles.ordersPopup}>
    <h3>{user?.role === 'USER' ? 'Đơn hàng của tôi' : 'Đơn hàng gần đây'}</h3>
    {orders.isPending ? <div className={styles.searchStatus}><Spin size="small" /> Đang tải đơn hàng…</div> : orders.isError ? <div className={styles.popupError}><p>{orders.error.message}</p><button onClick={() => orders.refetch()}>Thử lại</button></div> : !orders.data?.content.length ? <p>Chưa có đơn hàng.</p> : <nav aria-label="Đơn hàng gần đây">{orders.data.content.slice(0, 5).map(order => <Link key={order.id} href={`/orders/${order.id}`} onClick={() => setOpen(false)} className={styles.orderItem}>
      <span>Đơn #{order.id}<small>{STATUS_META[order.status]?.label ?? order.status}</small></span><strong>{formatMoney(order.totalAmount)}</strong>
    </Link>)}</nav>}
    <Link href="/orders" onClick={() => setOpen(false)} className={styles.allResults}>Xem tất cả đơn hàng →</Link>
  </div>}>
    <button className={styles.menuButton} aria-label="Đơn hàng của tôi" aria-expanded={open} aria-haspopup="dialog" title="Đơn hàng"><HistoryOutlined /><DownOutlined className={styles.chevron} /></button>
  </Dropdown>;
}
