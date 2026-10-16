import type { AuthUser } from './types';

export function landing(user: AuthUser) {
  return user.role === 'ADMIN' ? '/admin/dashboard' : user.role === 'USER' ? '/orders/new' : '/owner';
}

export function safeDestination(value: string | null, user: AuthUser) {
  if (!value || !value.startsWith('/') || value.startsWith('//') || /[\\\r\n]/.test(value)) return landing(user);
  try {
    const url = new URL(value, 'https://local.invalid');
    if (url.origin !== 'https://local.invalid') return landing(user);

    // 1. Cho phép các trang mua sắm & tài khoản chung
    if (/^\/products(?:\/\d+)?$/.test(url.pathname) || url.pathname === '/account' || url.pathname === '/cart' || url.pathname === '/orders') {
      return url.pathname + url.search + url.hash;
    }

    if (user.role === 'PRODUCT_OWNER' && /^\/owner(?:\/(?:categories|products|orders(?:\/\d+)?|account))?$/.test(url.pathname)) return url.pathname + url.search + url.hash;
    if (user.role === 'PRODUCT_OWNER' && /^\/admin\/(orders|dashboard|products|account)(\/|$)/.test(url.pathname)) {
      if (url.pathname.startsWith('/admin/dashboard')) return '/owner' + url.search + url.hash;
      if (url.pathname.startsWith('/admin/account')) return '/owner/account' + url.search + url.hash;
      return url.pathname.replace('/admin/', '/owner/') + url.search + url.hash;
    }
    // 2. Phân quyền ADMIN và PRODUCT_OWNER
    if ((url.pathname.startsWith('/admin/') && user.role === 'ADMIN') ||
      (/^\/admin\/(orders|dashboard|products|account)(\/|$)/.test(url.pathname) && user.role === 'PRODUCT_OWNER')) {
      return url.pathname + url.search + url.hash;
    }

    // 3. Phân quyền chi tiết orders & payment
    if (/^\/(orders|payment)\//.test(url.pathname) && (user.role === 'USER' || user.role === 'ADMIN')) {
      return url.pathname + url.search + url.hash;
    }
  } catch { /* fall back to landing */ }

  return landing(user);
}

