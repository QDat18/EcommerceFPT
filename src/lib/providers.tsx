'use client';

import { useEffect, useState, type ReactNode } from 'react';
import { App, ConfigProvider, Result, Spin } from 'antd';
import viVN from 'antd/locale/vi_VN';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { useSessionExpiry } from '@/features/auth/hooks';
import { useCartLifecycle } from '@/features/cart/hooks';
import { theme } from './theme';
import styles from './providers.module.scss';

function SessionBridge() { useSessionExpiry(); useCartLifecycle(); return null; }

export function Providers({ children }: { children: ReactNode }) {
  const [client] = useState(() => new QueryClient({
    defaultOptions: { queries: { staleTime: 30_000, retry: false, refetchOnWindowFocus: false } },
  }));
  const [ready, setReady] = useState(false);
  const [failed, setFailed] = useState(false);
  useEffect(() => {
    let active = true;
    async function prepareRealApi() {
      // Remove only the old MSW registration before mounting queries.
      if ('serviceWorker' in navigator) {
        const registrations = await navigator.serviceWorker.getRegistrations();
        const oldWorkers = registrations.filter((registration) =>
          [registration.active, registration.waiting, registration.installing].some((worker) =>
            worker && new URL(worker.scriptURL).pathname.endsWith('/mockServiceWorker.js')));
        if (oldWorkers.length) {
          await Promise.all(oldWorkers.map((registration) => registration.unregister()));
          if (active) window.location.reload();
          return;
        }
      }
      if (active) setReady(true);
    }
    prepareRealApi().catch(() => { if (active) setFailed(true); });
    return () => { active = false; };
  }, []);
  return (
    <ConfigProvider locale={viVN} theme={theme}>
      <App>
        <QueryClientProvider client={client}><SessionBridge />
          {failed ? <Result status="error" title="Không chuẩn bị được kết nối" subTitle="Đóng tab cũ và mở lại ứng dụng để tải dữ liệu từ máy chủ." />
            : ready ? children : <div className={styles.loading}><Spin description="Đang chuẩn bị kết nối"><div className={styles.spinner} /></Spin></div>}
        </QueryClientProvider>
      </App>
    </ConfigProvider>
  );
}
