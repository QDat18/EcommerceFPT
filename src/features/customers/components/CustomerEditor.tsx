'use client';

import { useEffect } from 'react';
import { App, Button, Form, Input, Modal, Select, Switch, Tag, Tooltip } from 'antd';
import {
  KeyOutlined,
  LockOutlined,
  MailOutlined,
  PhoneOutlined,
  UserOutlined,
} from '@ant-design/icons';
import { Controller, useForm, useWatch } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { ApiError } from '@/lib/api-error';
import type { Customer } from '../types';
import { customerSchema, type CustomerFormValues } from '../schema';
import { useCreateCustomer, useUpdateCustomer } from '../hooks';
import styles from './Customers.module.scss';

interface CustomerEditorProps {
  customer: Customer | null;
  open: boolean;
  close: () => void;
}

function generateRandomSecurePassword(): string {
  const upper = 'ABCDEFGHJKLMNPQRSTUVWXYZ';
  const lower = 'abcdefghijkmnpqrstuvwxyz';
  const numbers = '23456789';
  const specials = '@#$%^&+=!_';

  const getRandomChar = (str: string) => str[Math.floor(Math.random() * str.length)];

  const p1 = getRandomChar(upper);
  const p2 = getRandomChar(lower);
  const p3 = getRandomChar(numbers);
  const p4 = getRandomChar(specials);
  const p5 = getRandomChar(upper);
  const p6 = getRandomChar(lower);
  const p7 = getRandomChar(numbers);
  const p8 = getRandomChar(specials);

  return `${p1}${p2}${p3}${p4}${p5}${p6}${p7}${p8}`;
}

export function CustomerEditor({ customer, open, close }: CustomerEditorProps) {
  const { message } = App.useApp();
  const isEditing = Boolean(customer);

  const createMutation = useCreateCustomer();
  const updateMutation = useUpdateCustomer();

  const isBusy = createMutation.isPending || updateMutation.isPending;

  const {
    control,
    handleSubmit,
    reset,
    setError,
    setValue,
    formState: { errors },
  } = useForm<CustomerFormValues>({
    resolver: zodResolver(customerSchema),
    mode: 'onTouched',
    defaultValues: {
      createAccount: false,
      name: '',
      email: '',
      phone: '',
      status: 'ACTIVE',
      username: '',
      password: '',
    },
  });

  const watchCreateAccount = useWatch({
    control,
    name: 'createAccount',
  });

  useEffect(() => {
    if (open) {
      if (customer) {
        reset({
          createAccount: false,
          name: customer.name ?? '',
          email: customer.email ?? '',
          phone: customer.phone ?? '',
          status: customer.status === 'INACTIVE' ? 'INACTIVE' : 'ACTIVE',
          username: '',
          password: '',
        });
      } else {
        reset({
          createAccount: false,
          name: '',
          email: '',
          phone: '',
          status: 'ACTIVE',
          username: '',
          password: '',
        });
      }
    }
  }, [open, customer, reset]);

  const handleSuggestPassword = () => {
    const suggested = generateRandomSecurePassword();
    setValue('password', suggested, { shouldValidate: true });
    message.info('Đã tạo mật khẩu ngẫu nhiên bảo mật.');
  };

  const onSubmit = async (values: CustomerFormValues) => {
    try {
      if (isEditing && customer) {
        // Cập nhật khách hàng hiện có
        await updateMutation.mutateAsync({
          id: customer.id,
          data: {
            name: values.name.trim(),
            phone: values.phone?.trim() || null,
            status: values.status,
          },
        });
        message.success('Cập nhật thông tin khách hàng thành công!');
      } else if (values.createAccount) {
        // Tạo khách hàng CÓ tài khoản đăng nhập (Button = ON)
        await createMutation.mutateAsync({
          createAccount: true,
          username: values.username!.trim(),
          password: values.password!,
          name: values.name.trim(),
          email: values.email.trim(),
          phone: values.phone.trim(),
        });
        message.success(
          `Đã tạo tài khoản "${values.username?.trim()}" và hồ sơ khách hàng thành công!`
        );
      } else {
        // Chỉ thêm khách hàng vãng lai (Button = OFF)
        await createMutation.mutateAsync({
          createAccount: false,
          name: values.name.trim(),
          email: values.email.trim(),
          phone: values.phone?.trim() || null,
        });
        message.success('Thêm mới khách hàng vãng lai thành công!');
      }
      close();
    } catch (err: unknown) {
      if (err instanceof ApiError) {
        if (err.fields && err.fields.username) {
          setError('username', {
            type: 'server',
            message: err.fields.username,
          });
        }
        if (err.fields && err.fields.email) {
          setError('email', {
            type: 'server',
            message: err.fields.email,
          });
        }
        if (err.fields && err.fields.phone) {
          setError('phone', {
            type: 'server',
            message: err.fields.phone,
          });
        }
        if (err.fields && err.fields.name) {
          setError('name', {
            type: 'server',
            message: err.fields.name,
          });
        }

        if (err.code === 'USERNAME_ALREADY_EXISTS') {
          setError('username', {
            type: 'server',
            message: 'Tên đăng nhập này đã được sử dụng. Vui lòng chọn tên khác.',
          });
          return;
        }

        if (err.status === 409 || err.code === 'EMAIL_ALREADY_EXISTS') {
          setError('email', {
            type: 'server',
            message: 'Email này đã tồn tại trong hệ thống. Vui lòng chọn email khác.',
          });
          return;
        }

        if (
          !err.fields?.username &&
          !err.fields?.email &&
          !err.fields?.phone &&
          !err.fields?.name
        ) {
          message.error(err.message || 'Không thể lưu thông tin. Vui lòng kiểm tra lại.');
        }
      } else {
        message.error('Đã xảy ra lỗi không mong muốn. Vui lòng thử lại sau.');
      }
    }
  };

  return (
    <Modal
      title={isEditing ? `Chỉnh sửa khách hàng #${customer?.id}` : 'Thêm khách hàng mới'}
      open={open}
      onCancel={isBusy ? undefined : close}
      destroyOnClose
      width={540}
      footer={null}
    >
      <form onSubmit={handleSubmit(onSubmit)} className={styles.modalForm} noValidate>
        {/* Switch tạo tài khoản (chỉ hiển thị khi thêm mới) */}
        {!isEditing && (
          <div
            className={`${styles.accountToggleCard} ${
              watchCreateAccount ? styles.accountToggleCardActive : ''
            }`}
          >
            <div className={styles.accountToggleInfo}>
              <span className={styles.accountToggleTitle}>
                Cấp tài khoản đăng nhập cho khách hàng
              </span>
              <span className={styles.accountToggleDesc}>
                {watchCreateAccount
                  ? 'BẬT: Cấp luôn tài khoản USER để khách hàng tự đăng nhập mua sắm.'
                  : 'TẮT: Chỉ lưu khách vãng lai (không tạo tài khoản đăng nhập).'}
              </span>
            </div>
            <Controller
              name="createAccount"
              control={control}
              render={({ field }) => (
                <Switch
                  checked={field.value}
                  onChange={(checked) => field.onChange(checked)}
                  disabled={isBusy}
                />
              )}
            />
          </div>
        )}

        {/* Khối nhập thông tin tài khoản khi Toggle = ON */}
        {!isEditing && watchCreateAccount && (
          <div className={styles.accountFieldsBox}>
            {/* Tên đăng nhập */}
            <Form.Item
              label="Tên đăng nhập (Username)"
              required
              validateStatus={errors.username ? 'error' : undefined}
              help={errors.username?.message}
            >
              <Controller
                name="username"
                control={control}
                render={({ field }) => (
                  <Input
                    {...field}
                    prefix={<UserOutlined />}
                    placeholder="VD: nguyenvanan123 (3-50 ký tự, không dấu)"
                    autoComplete="username"
                    disabled={isBusy}
                  />
                )}
              />
            </Form.Item>

            {/* Mật khẩu */}
            <Form.Item
              label="Mật khẩu (Password)"
              required
              validateStatus={errors.password ? 'error' : undefined}
              help={errors.password?.message}
            >
              <div className={styles.passwordInputWrapper}>
                <Controller
                  name="password"
                  control={control}
                  render={({ field }) => (
                    <Input.Password
                      {...field}
                      prefix={<LockOutlined />}
                      placeholder="Tối thiểu 8 ký tự (chữ hoa, thường, số, ký tự đặc biệt)"
                      autoComplete="new-password"
                      disabled={isBusy}
                    />
                  )}
                />
                <Tooltip title="Tự động tạo mật khẩu mạnh">
                  <Button
                    icon={<KeyOutlined />}
                    onClick={handleSuggestPassword}
                    disabled={isBusy}
                  >
                    Gợi ý
                  </Button>
                </Tooltip>
              </div>
            </Form.Item>
          </div>
        )}

        {/* Họ và tên */}
        <Form.Item
          label="Họ và tên khách hàng"
          required
          validateStatus={errors.name ? 'error' : undefined}
          help={errors.name?.message}
        >
          <Controller
            name="name"
            control={control}
            render={({ field }) => (
              <Input
                {...field}
                prefix={<UserOutlined />}
                placeholder="Nhập đầy đủ họ và tên khách hàng"
                autoComplete="name"
                disabled={isBusy}
              />
            )}
          />
        </Form.Item>

        {/* Email */}
        <Form.Item
          label="Địa chỉ Email"
          required={!isEditing}
          validateStatus={errors.email ? 'error' : undefined}
          help={
            errors.email?.message ||
            (isEditing ? 'Email định danh tài khoản và đơn hàng, không thể thay đổi.' : undefined)
          }
        >
          <Controller
            name="email"
            control={control}
            render={({ field }) => (
              <Input
                {...field}
                prefix={<MailOutlined />}
                placeholder="vidu@domain.com"
                type="email"
                disabled={isEditing || isBusy}
                className={isEditing ? styles.readOnlyField : undefined}
                autoComplete="email"
              />
            )}
          />
        </Form.Item>

        {/* Số điện thoại */}
        <Form.Item
          label={
            watchCreateAccount && !isEditing
              ? 'Số điện thoại (Bắt buộc khi tạo tài khoản)'
              : 'Số điện thoại'
          }
          required={watchCreateAccount && !isEditing}
          validateStatus={errors.phone ? 'error' : undefined}
          help={errors.phone?.message}
        >
          <Controller
            name="phone"
            control={control}
            render={({ field }) => (
              <Input
                {...field}
                prefix={<PhoneOutlined />}
                placeholder={
                  watchCreateAccount && !isEditing
                    ? '0987654321 (10 chữ số, bắt đầu bằng 0 hoặc +84)'
                    : '0987654321 (10-11 chữ số, tùy chọn)'
                }
                autoComplete="tel"
                disabled={isBusy}
              />
            )}
          />
        </Form.Item>

        {/* Trạng thái hoạt động (chỉ hiện khi chỉnh sửa) */}
        {isEditing && (
          <Form.Item
            label="Trạng thái tài khoản"
            validateStatus={errors.status ? 'error' : undefined}
            help={errors.status?.message}
          >
            <Controller
              name="status"
              control={control}
              render={({ field }) => (
                <Select
                  {...field}
                  disabled={isBusy}
                  options={[
                    {
                      value: 'ACTIVE',
                      label: <Tag color="green">ACTIVE (Đang hoạt động)</Tag>,
                    },
                    {
                      value: 'INACTIVE',
                      label: <Tag color="default">INACTIVE (Ngừng hoạt động)</Tag>,
                    },
                  ]}
                />
              )}
            />
          </Form.Item>
        )}

        <div className={styles.modalFooter}>
          <Button onClick={close} disabled={isBusy}>
            Hủy bỏ
          </Button>
          <Button type="primary" htmlType="submit" loading={isBusy}>
            {isEditing
              ? 'Lưu thay đổi'
              : watchCreateAccount
              ? 'Tạo khách hàng & Tài khoản'
              : 'Tạo khách vãng lai'}
          </Button>
        </div>
      </form>
    </Modal>
  );
}
