'use client';

import { useState } from 'react';
import Link from 'next/link';
import { Alert, App, Avatar, Button, Form, Input, Modal, Skeleton, Tag, Tooltip } from 'antd';
import {
  CheckCircleOutlined,
  CrownOutlined,
  DashboardOutlined,
  EditOutlined,
  IdcardOutlined,
  MailOutlined,
  PhoneOutlined,
  SafetyCertificateOutlined,
  ShopOutlined,
  UserOutlined,
} from '@ant-design/icons';
import { Controller, useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useSession } from '@/features/auth/hooks';
import { ApiError } from '@/lib/api-error';
import { useMyProfile, useUpdateMyProfile } from '../hooks';
import { profileSchema, type ProfileInput } from '../schema';
import type { AccountProfile as Profile } from '../types';
import styles from './AccountProfile.module.scss';

const roles = {
  USER: 'Khách hàng',
  ADMIN: 'Quản trị viên (ADMIN)',
  PRODUCT_OWNER: 'Product Owner (PO)',
};

const date = (value: string | null) => {
  if (!value) return 'Chưa có thông tin';
  const d = new Date(value);
  return Number.isNaN(d.getTime()) ? 'Chưa có thông tin' : d.toLocaleString('vi-VN');
};

function Field({ label, value, hint }: { label: string; value: React.ReactNode; hint?: string }) {
  return (
    <div className={styles.field}>
      <dt>
        {label}
        {hint && (
          <Tooltip title={hint}>
            <SafetyCertificateOutlined aria-label={hint} />
          </Tooltip>
        )}
      </dt>
      <dd>{value ?? 'Chưa có thông tin'}</dd>
    </div>
  );
}

function ProfileEditor({ profile, close }: { profile: Profile; close: () => void }) {
  const update = useUpdateMyProfile();
  const { message } = App.useApp();
  const [serverError, setServerError] = useState('');
  const {
    control,
    handleSubmit,
    setError,
    clearErrors,
    formState: { errors, isDirty, isValid },
  } = useForm<ProfileInput>({
    resolver: zodResolver(profileSchema),
    mode: 'onChange',
    defaultValues: { name: profile.name, phone: profile.phone ?? '' },
  });

  const submit = handleSubmit(async (values) => {
    setServerError('');
    try {
      await update.mutateAsync(values);
      message.success('Đã cập nhật thông tin tài khoản thành công.');
      close();
    } catch (error) {
      setServerError(error instanceof Error ? error.message : 'Không lưu được thông tin. Vui lòng thử lại.');
      if (error instanceof ApiError) {
        for (const [key, value] of Object.entries(error.fields)) {
          if (key === 'name' || key === 'phone') {
            setError(key, { type: 'server', message: value }, { shouldFocus: true });
          }
        }
      }
    }
  });

  return (
    <Modal
      open
      title="Chỉnh sửa thông tin liên hệ"
      onCancel={() => { if (!update.isPending) close(); }}
      closable={!update.isPending}
      mask={{ closable: !update.isPending }}
      keyboard={!update.isPending}
      footer={null}
    >
      <p className={styles.editNote}>Cập nhật họ tên và số điện thoại liên hệ của bạn. Tên đăng nhập và email được giữ nguyên.</p>
      {serverError && <Alert type="error" showIcon title={serverError} className={styles.alert} />}
      <Form layout="vertical" noValidate onFinish={() => void submit()}>
        {(['name', 'phone'] as const).map((key) => (
          <Form.Item
            key={key}
            htmlFor={`profile-${key}`}
            label={key === 'name' ? 'Họ và tên *' : 'Số điện thoại'}
            validateStatus={errors[key] ? 'error' : undefined}
            help={errors[key] ? (
              <span id={`profile-${key}-error`} role="alert">{errors[key]?.message}</span>
            ) : key === 'phone' ? 'Có thể để trống nếu bạn chưa muốn cung cấp.' : undefined}
          >
            <Controller
              name={key}
              control={control}
              render={({ field }) => (
                <Input
                  {...field}
                  id={`profile-${key}`}
                  size="large"
                  autoFocus={key === 'name'}
                  disabled={update.isPending}
                  maxLength={key === 'name' ? 255 : 15}
                  autoComplete={key === 'name' ? 'name' : 'tel'}
                  inputMode={key === 'phone' ? 'tel' : undefined}
                  aria-required={key === 'name'}
                  aria-invalid={Boolean(errors[key])}
                  aria-describedby={errors[key] ? `profile-${key}-error` : undefined}
                  onChange={(e) => {
                    if (errors[key]?.type === 'server') clearErrors(key);
                    field.onChange(e);
                  }}
                />
              )}
            />
          </Form.Item>
        ))}
        <div className={styles.formActions}>
          <Button disabled={update.isPending} onClick={close}>Hủy</Button>
          <Button type="primary" htmlType="submit" loading={update.isPending} disabled={!isDirty || !isValid}>
            Lưu thay đổi
          </Button>
        </div>
      </Form>
    </Modal>
  );
}

export function AccountProfile() {
  const { user } = useSession();
  const profile = useMyProfile();
  const [editing, setEditing] = useState(false);

  if (!user) return null;

  if (profile.isPending) {
    return (
      <section className={styles.loading} aria-label="Đang tải hồ sơ">
        <Skeleton active avatar paragraph={{ rows: 7 }} />
      </section>
    );
  }

  if (profile.isError) {
    return (
      <section className={styles.loading}>
        <h1>Thông tin tài khoản</h1>
        <Alert
          type="error"
          showIcon
          title={profile.error.message}
          description="Chưa tải được hồ sơ. Vui lòng thử lại."
          action={<Button onClick={() => profile.refetch()} loading={profile.isFetching}>Thử lại</Button>}
        />
      </section>
    );
  }

  const p = profile.data;
  if (!p) return null;

  const name = p.name || user.username;
  const isAdmin = user.role === 'ADMIN';
  const isPO = user.role === 'PRODUCT_OWNER';

  return (
    <section className={styles.page}>
      {/* HEADER BREADCRUMB & TITLE */}
      <div className={styles.heading}>
        <span>
          {isAdmin ? 'HỆ THỐNG · QUẢN TRỊ VIÊN' : isPO ? 'ĐỐI TÁC · PRODUCT OWNER' : 'TÀI KHOẢN CỦA BẠN'}
        </span>
        <h1>{isAdmin ? 'Hồ sơ Quản trị viên' : isPO ? 'Hồ sơ Product Owner' : 'Thông tin tài khoản'}</h1>
        <p>
          {isAdmin
            ? 'Quản lý thông tin cá nhân, quyền hạn vận hành và định danh tài khoản quản trị.'
            : isPO
            ? 'Quản lý thông tin chủ sản phẩm, quyền phụ trách danh mục và gian hàng.'
            : 'Quản lý hồ sơ và thông tin liên hệ mua sắm của bạn.'}
        </p>
      </div>

      <div className={styles.layout}>
        {/* LEFT SUMMARY PANEL */}
        <aside className={styles.identity}>
          <div className={styles.avatar}>
            <Avatar
              size={84}
              icon={<UserOutlined />}
              style={{
                backgroundColor: isAdmin ? '#2563eb' : isPO ? '#7c3aed' : '#2358d5',
              }}
            >
              {name.trim().slice(0, 1).toUpperCase()}
            </Avatar>
          </div>
          <h2>{name}</h2>
          <p className={styles.usernameText}>@{user.username}</p>
          <Tag
            color={isAdmin ? 'blue' : isPO ? 'purple' : 'cyan'}
            icon={isAdmin ? <CrownOutlined /> : isPO ? <IdcardOutlined /> : <UserOutlined />}
            className={styles.roleTag}
          >
            {roles[user.role]}
          </Tag>

          <div className={styles.contact}>
            <span><MailOutlined className={styles.contactIcon} />{p.email || 'Chưa có email'}</span>
            <span><PhoneOutlined className={styles.contactIcon} />{p.phone || 'Chưa có số điện thoại'}</span>
          </div>

          {/* ACTION BUTTONS BASED ON ROLE */}
          <div className={styles.identityLinks}>
            {isAdmin && (
              <>
                <Link href="/admin/dashboard" className={styles.primaryActionLink}>
                  <DashboardOutlined /> Bảng điều khiển Dashboard →
                </Link>
                <Link href="/products" target="_blank" className={styles.secondaryActionLink}>
                  <ShopOutlined /> Ghé thăm Cửa hàng iStore ↗
                </Link>
              </>
            )}
            {isPO && (
              <>
                <Link href="/owner" className={styles.primaryActionLink}>
                  <ShopOutlined /> Quản lý gian hàng (Owner) →
                </Link>
                <Link href="/products" target="_blank" className={styles.secondaryActionLink}>
                  <ShopOutlined /> Xem Cửa hàng iStore ↗
                </Link>
              </>
            )}
            {!isAdmin && !isPO && (
              <Link href="/orders" className={styles.orderLink}>
                Xem đơn hàng của tôi →
              </Link>
            )}
          </div>
        </aside>

        {/* RIGHT PANELS */}
        <div className={styles.panels}>
          {/* CARD 1: PERSONAL CONTACT DETAILS */}
          <article className={styles.card}>
            <div className={styles.cardHeading}>
              <div>
                <h2>{isAdmin ? 'Thông tin cá nhân & Liên hệ' : isPO ? 'Thông tin Chủ sản phẩm' : 'Hồ sơ cá nhân'}</h2>
                <p>
                  {isAdmin
                    ? 'Thông tin định danh và số điện thoại liên hệ nội bộ.'
                    : isPO
                    ? 'Thông tin liên hệ phụ trách gian hàng.'
                    : 'Thông tin liên hệ sử dụng khi mua sắm.'}
                </p>
              </div>
              <Tooltip title="Chỉnh sửa họ tên và số điện thoại">
                <Button
                  type="primary"
                  aria-label="Chỉnh sửa"
                  icon={<EditOutlined />}
                  onClick={() => setEditing(true)}
                >
                  Chỉnh sửa
                </Button>
              </Tooltip>
            </div>
            <dl className={styles.grid}>
              <Field label="Họ và tên" value={p.name} />
              <Field label="Email liên kết" value={p.email} hint="Email bảo mật do hệ thống quản lý." />
              <Field label="Số điện thoại" value={p.phone || null} />
              <Field
                label="Trạng thái tài khoản"
                value={
                  <Tag color={p.status === 'ACTIVE' ? 'green' : 'default'}>
                    {p.status === 'ACTIVE' ? '● Đang hoạt động' : p.status === 'INACTIVE' ? 'Ngừng hoạt động' : p.status}
                  </Tag>
                }
              />
            </dl>
          </article>

          {/* CARD 2: AUTHENTICATION & PRIVILEGES */}
          <article className={styles.card}>
            <div className={styles.cardHeading}>
              <div>
                <h2>{isAdmin || isPO ? 'Định danh & Phân quyền tài khoản' : 'Thông tin đăng nhập'}</h2>
                <p>{isAdmin ? 'Quyền hạn quản trị cao nhất trên toàn hệ thống.' : 'Thông tin định danh và quyền của tài khoản.'}</p>
              </div>
              <SafetyCertificateOutlined className={styles.shield} />
            </div>
            <dl className={styles.grid}>
              <Field label="Tên đăng nhập" value={user.username} />
              <Field
                label="Vai trò hệ thống"
                value={
                  <Tag color={isAdmin ? 'blue' : isPO ? 'purple' : 'cyan'}>
                    {roles[user.role]}
                  </Tag>
                }
                hint="Quyền sử dụng do hệ thống phân bổ."
              />
              <Field label="Mã tài khoản (User ID)" value={`#${user.userId}`} />
              <Field label="Mã hồ sơ (Profile ID)" value={`#${p.id}`} />
              <Field label="Ngày tạo tài khoản" value={date(p.createdAt)} />
              <Field label="Cập nhật gần nhất" value={date(p.updatedAt)} />
            </dl>
            <p className={styles.securityNote}>
              <SafetyCertificateOutlined />
              Tài khoản được bảo vệ bằng chữ ký JWT và cookie HttpOnly an toàn.
            </p>
          </article>

          {/* CARD 3: ADMIN PRIVILEGES SCOPE (ONLY FOR ADMIN) */}
          {isAdmin && (
            <article className={styles.card}>
              <div className={styles.cardHeading}>
                <div>
                  <h2>Phạm vi phân quyền Quản trị (Admin Scope)</h2>
                  <p>Các phân hệ và chức năng bạn có toàn quyền truy cập và phê duyệt.</p>
                </div>
                <CrownOutlined style={{ color: '#2563eb', fontSize: 22 }} />
              </div>

              <div className={styles.scopeGrid}>
                <div className={styles.scopeItem}>
                  <CheckCircleOutlined className={styles.scopeIcon} />
                  <div>
                    <strong>Quản lý Sản phẩm & Danh mục</strong>
                    <p>Toàn quyền thêm, sửa, khóa sản phẩm, quản lý tồn kho và giá bán.</p>
                  </div>
                </div>
                <div className={styles.scopeItem}>
                  <CheckCircleOutlined className={styles.scopeIcon} />
                  <div>
                    <strong>Quản lý Khách hàng & Tài khoản</strong>
                    <p>Tra cứu danh sách người dùng, kích hoạt hoặc khóa tài khoản.</p>
                  </div>
                </div>
                <div className={styles.scopeItem}>
                  <CheckCircleOutlined className={styles.scopeIcon} />
                  <div>
                    <strong>Đơn hàng & Giao dịch toàn sàn</strong>
                    <p>Theo dõi luồng đơn hàng, xử lý thanh toán và trạng thái vận chuyển.</p>
                  </div>
                </div>
                <div className={styles.scopeItem}>
                  <CheckCircleOutlined className={styles.scopeIcon} />
                  <div>
                    <strong>Báo cáo & Phân tích Doanh thu</strong>
                    <p>Truy xuất báo cáo kinh doanh, biểu đồ tăng trưởng và thống kê bán hàng.</p>
                  </div>
                </div>
                <div className={styles.scopeItem}>
                  <CheckCircleOutlined className={styles.scopeIcon} />
                  <div>
                    <strong>Phân công Product Owner (PO)</strong>
                    <p>Ủy quyền quản lý danh mục và sản phẩm cho các đối tác phụ trách.</p>
                  </div>
                </div>
                <div className={styles.scopeItem}>
                  <CheckCircleOutlined className={styles.scopeIcon} />
                  <div>
                    <strong>Giám sát Hệ thống Mail & Hàng đợi</strong>
                    <p>Theo dõi tiến trình gửi email thông báo và xử lý lỗi hàng đợi.</p>
                  </div>
                </div>
              </div>
            </article>
          )}
        </div>
      </div>

      {editing && <ProfileEditor profile={p} close={() => setEditing(false)} />}
    </section>
  );
}
