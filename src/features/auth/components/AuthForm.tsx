'use client';

import { useEffect, useState } from 'react';
import { useRouter, usePathname, useSearchParams } from 'next/navigation';
import { Alert, Button, Form, Input, Result, Spin, Typography } from 'antd';
import {
  CheckCircleFilled,
  SafetyCertificateOutlined,
  UserOutlined,
  LockOutlined,
  MailOutlined,
  PhoneOutlined,
  SmileOutlined,
  ThunderboltOutlined,
  SafetyOutlined,
  GiftOutlined,
  ArrowRightOutlined,
} from '@ant-design/icons';
import { Controller, useForm, useWatch } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import {
  registerSchema,
  passwordRules,
  loginSchema,
  type RegisterInput,
  type LoginInput,
} from '../schema';
import { useLogin, useRegister, useSession } from '../hooks';
import { safeDestination } from '../access';
import { ApiError } from '@/lib/api-error';
import styles from './AuthForm.module.scss';

const labels: Record<string, string> = {
  username: 'Tên đăng nhập',
  fullName: 'Họ và tên',
  email: 'Email',
  phone: 'Số điện thoại',
  password: 'Mật khẩu',
  confirmPassword: 'Nhập lại mật khẩu',
};

export function AuthForm({ register = false }: { register?: boolean }) {
  const router = useRouter();
  const pathname = usePathname();
  const searchParams = useSearchParams();
  const session = useSession();
  const login = useLogin();
  const signup = useRegister();

  const [mode, setMode] = useState<'login' | 'register'>(register ? 'register' : 'login');
  const [serverError, setServerError] = useState('');
  const [registered, setRegistered] = useState(false);

  // Sync mode when pathname changes
  useEffect(() => {
    if (pathname === '/register') {
      setMode('register');
    } else if (pathname === '/login') {
      setMode('login');
    }
  }, [pathname]);

  // Handle browser Back / Forward buttons
  useEffect(() => {
    const handlePopState = () => {
      const isReg = window.location.pathname === '/register';
      setMode(isReg ? 'register' : 'login');
      setServerError('');
    };
    window.addEventListener('popstate', handlePopState);
    return () => window.removeEventListener('popstate', handlePopState);
  }, []);

  const switchMode = (newMode: 'login' | 'register') => {
    if (mode === newMode) return;
    setMode(newMode);
    setServerError('');
    const dest = newMode === 'register' ? '/register' : '/login';
    const returnTo = searchParams?.get('returnTo');
    const targetUrl = returnTo ? `${dest}?returnTo=${encodeURIComponent(returnTo)}` : dest;
    window.history.pushState(null, '', targetUrl);
  };

  // Redirect if user is already logged in
  useEffect(() => {
    if (session.user) {
      const returnTo = searchParams?.get('returnTo');
      router.replace(safeDestination(returnTo, session.user));
    }
  }, [router, session.user, searchParams]);

  // Separate form instances for Login and Register
  const loginForm = useForm<LoginInput>({
    resolver: zodResolver(loginSchema),
    mode: 'onBlur',
    defaultValues: { username: '', password: '' },
  });

  const registerForm = useForm<RegisterInput>({
    resolver: zodResolver(registerSchema),
    mode: 'onChange',
    reValidateMode: 'onChange',
    criteriaMode: 'all',
    defaultValues: {
      username: '',
      fullName: '',
      email: '',
      phone: '',
      password: '',
      confirmPassword: '',
    },
  });

  const regPassword = useWatch({ control: registerForm.control, name: 'password' });
  const regConfirm = useWatch({ control: registerForm.control, name: 'confirmPassword' });

  useEffect(() => {
    if (mode === 'register' && regConfirm) {
      void registerForm.trigger('confirmPassword');
    }
  }, [regPassword, regConfirm, mode, registerForm]);

  const busy = login.isPending || signup.isPending;

  const onLoginSubmit = loginForm.handleSubmit(async (values) => {
    setServerError('');
    try {
      await login.mutateAsync(values);
    } catch (error) {
      if (error instanceof ApiError) {
        setServerError(error.message);
        for (const [name, message] of Object.entries(error.fields)) {
          if (name in labels) {
            loginForm.setError(name as keyof LoginInput, { type: 'server', message }, { shouldFocus: true });
          }
        }
      } else {
        setServerError('Không thực hiện được đăng nhập. Vui lòng kiểm tra lại thông tin.');
      }
    }
  });

  const onRegisterSubmit = registerForm.handleSubmit(async (values) => {
    setServerError('');
    try {
      await signup.mutateAsync(values);
      setRegistered(true);
    } catch (error) {
      if (error instanceof ApiError) {
        setServerError(error.message);
        for (const [name, message] of Object.entries(error.fields)) {
          if (name in labels) {
            registerForm.setError(name as keyof RegisterInput, { type: 'server', message }, { shouldFocus: true });
          }
        }
      } else {
        setServerError('Không thể tạo tài khoản. Vui lòng thử lại.');
      }
    }
  });

  if (registered) {
    return (
      <section className={styles.page}>
        <div className={styles.successCard}>
          <Result
            status="success"
            title="Đăng ký tài khoản thành công!"
            subTitle="Tài khoản iStore của bạn đã sẵn sàng. Hãy đăng nhập để bắt đầu trải nghiệm mua sắm."
            extra={[
              <Button
                key="login"
                type="primary"
                size="large"
                icon={<ArrowRightOutlined />}
                className={styles.submitBtn}
                onClick={() => {
                  const registeredUsername = registerForm.getValues('username');
                  if (registeredUsername) {
                    loginForm.setValue('username', registeredUsername);
                  }
                  setRegistered(false);
                  switchMode('login');
                }}
              >
                Đăng nhập ngay
              </Button>,
              <Button
                key="home"
                size="large"
                onClick={() => router.push('/products')}
              >
                Xem danh mục sản phẩm
              </Button>,
            ]}
          />
        </div>
      </section>
    );
  }

  if (session.isPending || session.user) {
    return (
      <div className={styles.redirect} role="status">
        <Spin size="large" />
        <span>{session.user ? 'Đang chuyển trang…' : 'Đang kiểm tra phiên…'}</span>
      </div>
    );
  }

  return (
    <section className={styles.page}>
      {/* LEFT INTRO PANEL */}
      <aside className={styles.intro}>
        <div className={styles.introBrand}>
          <div className={styles.introLogo}>
            <svg className={styles.appleIcon} viewBox="0 0 170 170" fill="currentColor">
              <path d="M150.37 130.25c-2.45 5.66-5.35 10.87-8.71 15.66-4.58 6.53-8.33 11.05-11.22 13.56-4.48 4.12-9.28 6.23-14.42 6.35-3.69 0-8.14-1.05-13.32-3.18-5.19-2.12-9.97-3.17-14.34-3.17-4.58 0-9.49 1.05-14.75 3.17-5.26 2.13-9.5 3.24-12.74 3.35-4.35.13-9.16-1.9-14.42-6.08-3.7-3.04-7.58-7.73-11.65-14.07-5.99-9.35-10.7-19.92-14.13-31.71-3.43-11.79-5.15-23.01-5.15-33.66 0-14.24 3.59-25.92 10.77-35.04 7.18-9.12 16.29-13.78 27.33-13.98 5.33 0 11.19 1.41 17.58 4.24 6.39 2.83 10.45 4.3 12.18 4.41 1.63-.11 5.92-1.68 12.87-4.7 6.95-3.02 12.81-4.41 17.58-4.17 13.26.87 23.63 5.76 31.11 14.67-11.74 7.07-17.5 16.73-17.28 28.98.22 9.78 4.02 17.82 11.4 24.12 7.38 6.3 16.07 9.89 26.07 10.77-2.18 6.74-4.89 13.48-8.15 20.22zm-28.77-106.88c0 7.39-2.61 14.24-7.83 20.55-5.22 6.31-11.63 10.33-19.23 12.06-.98-1.52-1.47-3.48-1.47-5.88 0-7.39 2.72-14.35 8.16-20.88 5.44-6.53 11.85-10.43 19.23-11.72.76 1.96 1.14 3.92 1.14 5.87z" />
            </svg>
          </div>
          <div className={styles.introBrandName}>
            <span>i</span>Store
            <span className={styles.introBadge}>AUTHENTIC</span>
          </div>
        </div>

        <div className={styles.introContentSlider}>
          {/* LOGIN HERO TEXT */}
          <div className={`${styles.introContent} ${mode === 'login' ? styles.introActive : styles.introHidden}`}>
            <span className={styles.eyebrow}>
              <SafetyCertificateOutlined /> CHÀO MỪNG TRỞ LẠI
            </span>
            <h2>Trải nghiệm Apple chuẩn mực.</h2>
            <p>
              Đăng nhập để theo dõi đơn hàng, quản lý bảo hành và nhận ưu đãi độc quyền dành riêng cho bạn.
            </p>
            <div className={styles.perks}>
              <div className={styles.perkItem}>
                <ThunderboltOutlined className={styles.perkIcon} />
                <span>Giao hàng hoả tốc 2H</span>
              </div>
              <div className={styles.perkItem}>
                <SafetyOutlined className={styles.perkIcon} />
                <span>Bảo hành chính hãng Apple</span>
              </div>
              <div className={styles.perkItem}>
                <GiftOutlined className={styles.perkIcon} />
                <span>Đặc quyền iStore Rewards</span>
              </div>
            </div>
          </div>

          {/* REGISTER HERO TEXT */}
          <div className={`${styles.introContent} ${mode === 'register' ? styles.introActive : styles.introHidden}`}>
            <span className={styles.eyebrow}>
              <GiftOutlined /> THÀNH VIÊN MỚI
            </span>
            <h2>Khởi đầu hành trình iStore.</h2>
            <p>
              Tạo tài khoản nhanh chóng để nhận voucher chào mừng, lưu giỏ hàng và mở khóa nhiều quyền lợi.
            </p>
            <div className={styles.perks}>
              <div className={styles.perkItem}>
                <GiftOutlined className={styles.perkIcon} />
                <span>Voucher chào mừng 100.000₫</span>
              </div>
              <div className={styles.perkItem}>
                <SafetyCertificateOutlined className={styles.perkIcon} />
                <span>Kích hoạt bảo hành điện tử</span>
              </div>
              <div className={styles.perkItem}>
                <ThunderboltOutlined className={styles.perkIcon} />
                <span>Ưu tiên đặt trước máy mới</span>
              </div>
            </div>
          </div>
        </div>

        <div className={styles.note}>
          <SafetyOutlined className={styles.noteIcon} />
          <span>Bảo mật dữ liệu 256-bit SSL. Thông tin của bạn được cam kết an toàn.</span>
        </div>
      </aside>

      {/* RIGHT SLIDING FORM CARD */}
      <div className={styles.card}>
        {/* SEGMENTED PILL SWITCH */}
        <div className={styles.segmentedContainer} role="tablist">
          <div
            className={`${styles.segmentedPill} ${mode === 'register' ? styles.pillRight : styles.pillLeft}`}
            aria-hidden="true"
          />
          <button
            type="button"
            className={`${styles.tabBtn} ${mode === 'login' ? styles.activeTab : ''}`}
            onClick={() => switchMode('login')}
            role="tab"
            aria-selected={mode === 'login'}
          >
            Đăng nhập
          </button>
          <button
            type="button"
            className={`${styles.tabBtn} ${mode === 'register' ? styles.activeTab : ''}`}
            onClick={() => switchMode('register')}
            role="tab"
            aria-selected={mode === 'register'}
          >
            Đăng ký tài khoản
          </button>
        </div>

        {serverError && (
          <Alert
            className={styles.alert}
            type="error"
            showIcon
            title={serverError}
            closable
            afterClose={() => setServerError('')}
          />
        )}

        {session.isError && (
          <Alert
            className={styles.alert}
            type="warning"
            title="Chưa kiểm tra được phiên hiện tại. Bạn vẫn có thể thử đăng nhập."
          />
        )}

        {/* SLIDING VIEWPORT */}
        <div className={styles.sliderWindow}>
          <div
            className={styles.sliderTrack}
            style={{
              transform: mode === 'register' ? 'translateX(-50%)' : 'translateX(0%)',
            }}
          >
            {/* PANE 1: LOGIN */}
            <div className={`${styles.slidePane} ${mode === 'login' ? styles.paneVisible : styles.paneHidden}`}>
              <div className={styles.paneHeader}>
                <Typography.Title level={2} className={styles.paneTitle}>Đăng nhập</Typography.Title>
                <p className={styles.paneSubtitle}>Chào mừng bạn quay lại, vui lòng điền tài khoản để tiếp tục.</p>
              </div>

              <Form noValidate layout="vertical" onFinish={() => void onLoginSubmit()} requiredMark={false} className={styles.formContainer}>
                <Form.Item
                  htmlFor="login-username"
                  label="Tên đăng nhập *"
                  validateStatus={loginForm.formState.errors.username ? 'error' : undefined}
                  help={loginForm.formState.errors.username?.message}
                >
                  <Controller
                    name="username"
                    control={loginForm.control}
                    render={({ field }) => (
                      <Input
                        {...field}
                        id="login-username"
                        size="large"
                        disabled={busy}
                        prefix={<UserOutlined className={styles.inputPrefix} />}
                        placeholder="Nhập tên đăng nhập của bạn"
                        autoComplete="username"
                        onChange={(e) => {
                          if (loginForm.formState.errors.username?.type === 'server') {
                            loginForm.clearErrors('username');
                          }
                          field.onChange(e);
                        }}
                      />
                    )}
                  />
                </Form.Item>

                <Form.Item
                  htmlFor="login-password"
                  label="Mật khẩu *"
                  validateStatus={loginForm.formState.errors.password ? 'error' : undefined}
                  help={loginForm.formState.errors.password?.message}
                >
                  <Controller
                    name="password"
                    control={loginForm.control}
                    render={({ field }) => (
                      <Input.Password
                        {...field}
                        id="login-password"
                        size="large"
                        disabled={busy}
                        prefix={<LockOutlined className={styles.inputPrefix} />}
                        placeholder="Nhập mật khẩu"
                        autoComplete="current-password"
                        onChange={(e) => {
                          if (loginForm.formState.errors.password?.type === 'server') {
                            loginForm.clearErrors('password');
                          }
                          field.onChange(e);
                        }}
                      />
                    )}
                  />
                </Form.Item>

                <Button
                  type="primary"
                  htmlType="submit"
                  block
                  size="large"
                  loading={busy}
                  className={styles.submitBtn}
                >
                  Đăng nhập ngay
                </Button>
              </Form>

              <div className={styles.switchBox}>
                <span>Chưa có tài khoản iStore?</span>{' '}
                <button
                  type="button"
                  className={styles.inlineSwitchBtn}
                  onClick={() => switchMode('register')}
                >
                  Đăng ký tài khoản mới <ArrowRightOutlined />
                </button>
              </div>
            </div>

            {/* PANE 2: REGISTER */}
            <div className={`${styles.slidePane} ${mode === 'register' ? styles.paneVisible : styles.paneHidden}`}>
              <div className={styles.paneHeader}>
                <Typography.Title level={2} className={styles.paneTitle}>Tạo tài khoản</Typography.Title>
                <p className={styles.paneSubtitle}>Thông tin có dấu * là bắt buộc để kích hoạt tài khoản.</p>
              </div>

              <Form noValidate layout="vertical" onFinish={() => void onRegisterSubmit()} requiredMark={false} className={styles.formContainer}>
                {/* ROW 1: Username & Full Name */}
                <div className={styles.formRow}>
                  <Form.Item
                    htmlFor="reg-username"
                    label="Tên đăng nhập *"
                    className={styles.formCol}
                    validateStatus={registerForm.formState.errors.username ? 'error' : undefined}
                    help={registerForm.formState.errors.username?.message}
                  >
                    <Controller
                      name="username"
                      control={registerForm.control}
                      render={({ field }) => (
                        <Input
                          {...field}
                          id="reg-username"
                          size="large"
                          disabled={busy}
                          prefix={<UserOutlined className={styles.inputPrefix} />}
                          placeholder="3–50 ký tự a-z, 0-9"
                          autoComplete="username"
                          onChange={(e) => {
                            if (registerForm.formState.errors.username?.type === 'server') {
                              registerForm.clearErrors('username');
                            }
                            field.onChange(e);
                          }}
                        />
                      )}
                    />
                  </Form.Item>

                  <Form.Item
                    htmlFor="reg-fullName"
                    label="Họ và tên"
                    className={styles.formCol}
                    validateStatus={registerForm.formState.errors.fullName ? 'error' : undefined}
                    help={registerForm.formState.errors.fullName?.message}
                  >
                    <Controller
                      name="fullName"
                      control={registerForm.control}
                      render={({ field }) => (
                        <Input
                          {...field}
                          id="reg-fullName"
                          size="large"
                          disabled={busy}
                          prefix={<SmileOutlined className={styles.inputPrefix} />}
                          placeholder="Nguyễn Văn A"
                          autoComplete="name"
                        />
                      )}
                    />
                  </Form.Item>
                </div>

                {/* ROW 2: Email & Phone */}
                <div className={styles.formRow}>
                  <Form.Item
                    htmlFor="reg-email"
                    label="Email *"
                    className={styles.formCol}
                    validateStatus={registerForm.formState.errors.email ? 'error' : undefined}
                    help={registerForm.formState.errors.email?.message}
                  >
                    <Controller
                      name="email"
                      control={registerForm.control}
                      render={({ field }) => (
                        <Input
                          {...field}
                          id="reg-email"
                          type="email"
                          size="large"
                          disabled={busy}
                          prefix={<MailOutlined className={styles.inputPrefix} />}
                          placeholder="name@example.com"
                          autoComplete="email"
                          onChange={(e) => {
                            if (registerForm.formState.errors.email?.type === 'server') {
                              registerForm.clearErrors('email');
                            }
                            field.onChange(e);
                          }}
                        />
                      )}
                    />
                  </Form.Item>

                  <Form.Item
                    htmlFor="reg-phone"
                    label="Số điện thoại *"
                    className={styles.formCol}
                    validateStatus={registerForm.formState.errors.phone ? 'error' : undefined}
                    help={registerForm.formState.errors.phone?.message}
                  >
                    <Controller
                      name="phone"
                      control={registerForm.control}
                      render={({ field }) => (
                        <Input
                          {...field}
                          id="reg-phone"
                          type="tel"
                          inputMode="tel"
                          size="large"
                          disabled={busy}
                          prefix={<PhoneOutlined className={styles.inputPrefix} />}
                          placeholder="0912345678"
                          autoComplete="tel"
                          onChange={(e) => {
                            if (registerForm.formState.errors.phone?.type === 'server') {
                              registerForm.clearErrors('phone');
                            }
                            field.onChange(e);
                          }}
                        />
                      )}
                    />
                  </Form.Item>
                </div>

                {/* ROW 3: Password & Confirm Password */}
                <div className={styles.formRow}>
                  <Form.Item
                    htmlFor="reg-password"
                    label="Mật khẩu *"
                    className={styles.formCol}
                    validateStatus={registerForm.formState.errors.password ? 'error' : undefined}
                    help={registerForm.formState.errors.password?.message}
                  >
                    <Controller
                      name="password"
                      control={registerForm.control}
                      render={({ field }) => (
                        <Input.Password
                          {...field}
                          id="reg-password"
                          size="large"
                          disabled={busy}
                          prefix={<LockOutlined className={styles.inputPrefix} />}
                          placeholder="Nhập mật khẩu"
                          autoComplete="new-password"
                        />
                      )}
                    />
                  </Form.Item>

                  <Form.Item
                    htmlFor="reg-confirmPassword"
                    label="Nhập lại mật khẩu *"
                    className={styles.formCol}
                    validateStatus={registerForm.formState.errors.confirmPassword ? 'error' : undefined}
                    help={registerForm.formState.errors.confirmPassword?.message}
                  >
                    <Controller
                      name="confirmPassword"
                      control={registerForm.control}
                      render={({ field }) => (
                        <Input.Password
                          {...field}
                          id="reg-confirmPassword"
                          size="large"
                          disabled={busy}
                          prefix={<LockOutlined className={styles.inputPrefix} />}
                          placeholder="Khớp mật khẩu"
                          autoComplete="new-password"
                        />
                      )}
                    />
                  </Form.Item>
                </div>

                {/* COMPACT PASSWORD CHECKLIST */}
                <ul className={styles.rules} aria-label="Yêu cầu mật khẩu">
                  {passwordRules.map((rule) => (
                    <li
                      key={rule.label}
                      className={rule.test(regPassword || '') && regPassword ? styles.passed : ''}
                    >
                      <CheckCircleFilled /> {rule.label}
                    </li>
                  ))}
                </ul>

                <Button
                  type="primary"
                  htmlType="submit"
                  block
                  size="large"
                  loading={busy}
                  className={styles.submitBtn}
                >
                  Tạo tài khoản iStore
                </Button>
              </Form>

              <p className={styles.hint}>
                Bằng việc tạo tài khoản, bạn đồng ý với Điều khoản & Chính sách iStore.
              </p>

              <div className={styles.switchBox}>
                <span>Đã có tài khoản iStore?</span>{' '}
                <button
                  type="button"
                  className={styles.inlineSwitchBtn}
                  onClick={() => switchMode('login')}
                >
                  Đăng nhập ngay <ArrowRightOutlined />
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}
