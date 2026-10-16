'use client';

import { Suspense, useState, useEffect, type ReactNode } from 'react';
import Link from 'next/link';
import { usePathname, useSearchParams } from 'next/navigation';
import { SearchOutlined, ShoppingOutlined, CloseOutlined } from '@ant-design/icons';
import { useSession } from '@/features/auth/hooks';
import { useCart } from '@/features/cart/hooks';
import { useCategories } from '@/features/products/hooks';
import { HeaderAccountMenu, HeaderOrdersMenu } from './HeaderMenus';
import { HeaderSearch } from '@/features/products/components/HeaderSearch';
import styles from './ShopShell.module.scss';

const groups = [
  { label: 'iPhone', slugs: ['iphone'] }, { label: 'Mac', slugs: ['mac'] },
  { label: 'iPad', slugs: ['ipad'] }, { label: 'Watch', slugs: ['apple-watch'] },
  { label: 'Tai nghe, Loa', slugs: ['airpods', 'homepod'] },
  { label: 'Phụ kiện', slugs: ['accessories'] }, { label: 'Apple TV', slugs: ['apple-tv'] },
];

function BrandLogo() {
  return (
    <Link className={styles.brand} href="/products" aria-label="iStore — Cửa hàng Apple chính hãng">
      <div className={styles.brandLogo} aria-hidden="true">
        <svg className={styles.appleIcon} viewBox="0 0 170 170" fill="currentColor">
          <path d="M150.37 130.25c-2.45 5.66-5.35 10.87-8.71 15.66-4.58 6.53-8.33 11.05-11.22 13.56-4.48 4.12-9.28 6.23-14.42 6.35-3.69 0-8.14-1.05-13.32-3.18-5.19-2.12-9.97-3.17-14.34-3.17-4.58 0-9.49 1.05-14.75 3.17-5.26 2.13-9.5 3.24-12.74 3.35-4.35.13-9.16-1.9-14.42-6.08-3.7-3.04-7.58-7.73-11.65-14.07-5.99-9.35-10.7-19.92-14.13-31.71-3.43-11.79-5.15-23.01-5.15-33.66 0-14.24 3.59-25.92 10.77-35.04 7.18-9.12 16.29-13.78 27.33-13.98 5.33 0 11.19 1.41 17.58 4.24 6.39 2.83 10.45 4.3 12.18 4.41 1.63-.11 5.92-1.68 12.87-4.7 6.95-3.02 12.81-4.41 17.58-4.17 13.26.87 23.63 5.76 31.11 14.67-11.74 7.07-17.5 16.73-17.28 28.98.22 9.78 4.02 17.82 11.4 24.12 7.38 6.3 16.07 9.89 26.07 10.77-2.18 6.74-4.89 13.48-8.15 20.22zm-28.77-106.88c0 7.39-2.61 14.24-7.83 20.55-5.22 6.31-11.63 10.33-19.23 12.06-.98-1.52-1.47-3.48-1.47-5.88 0-7.39 2.72-14.35 8.16-20.88 5.44-6.53 11.85-10.43 19.23-11.72.76 1.96 1.14 3.92 1.14 5.87z" />
        </svg>
      </div>
      <div className={styles.brandText}>
        <span className={styles.brandTitle}><span>i</span>Store</span>
        <span className={styles.brandBadge}>PREMIUM</span>
      </div>
    </Link>
  );
}

function ShopHeader() {
  const [scrolled, setScrolled] = useState(false);
  const cart = useCart(); const count = cart.lines.reduce((sum,line) => sum + line.quantity,0);
  const { user } = useSession(); const categories = useCategories();
  const pathname = usePathname(); const search = useSearchParams();
  const [searchOpen, setSearchOpen] = useState(false);

  useEffect(() => {
    setSearchOpen(false);
  }, [pathname, search]);

  useEffect(() => {
    const handleScroll = () => {
      const y = window.scrollY;
      const ratio = Math.min(Math.max(y / 60, 0), 1);
      document.documentElement.style.setProperty('--scroll-ratio', ratio.toFixed(3));
      setScrolled(y > 10);
    };
    handleScroll();
    window.addEventListener('scroll', handleScroll, { passive: true });
    return () => window.removeEventListener('scroll', handleScroll);
  }, []);

  const selected = (search.get('categoryIds') ?? '').split(',').map(Number).filter(id => id > 0);
  const activeCategories = categories.data?.filter(category => category.status === 'ACTIVE') ?? [];
  const navigation = groups.map(group => ({ label: group.label,
    ids: activeCategories.filter(category => group.slugs.includes(category.slug)).map(category => category.id) }))
    .filter(group => group.ids.length > 0);
  const groupedSlugs = new Set(groups.flatMap(group => group.slugs));
  navigation.push(...activeCategories.filter(category => !groupedSlugs.has(category.slug)).map(category => ({ label: category.name, ids: [category.id] })));
  return <header className={`${styles.header} ${scrolled ? styles.scrolled : ''}`}>
    <div className={styles.headerInner}>
      <BrandLogo />
      <nav className={styles.navigation} aria-label="Danh mục sản phẩm">
        <Link href="/products" className={`${styles.navLink} ${pathname === '/products' && !selected.length ? styles.active : ''}`} aria-current={pathname === '/products' && !selected.length ? 'page' : undefined}>Tất cả</Link>
        {categories.isFetching && !categories.data && (
          <div className={styles.skeletonNav} aria-hidden="true">
            <span className={styles.skeletonTab} style={{ width: 52 }} />
            <span className={styles.skeletonTab} style={{ width: 44 }} />
            <span className={styles.skeletonTab} style={{ width: 46 }} />
            <span className={styles.skeletonTab} style={{ width: 54 }} />
            <span className={styles.skeletonTab} style={{ width: 78 }} />
          </div>
        )}
        {navigation.map(group => {
          const active = pathname === '/products' && selected.length > 0 && selected.every(id => group.ids.includes(id));
          return <Link key={group.ids.join(',')} href={`/products?categoryIds=${group.ids.join(',')}`} className={`${styles.navLink} ${active ? styles.active : ''}`} aria-current={active ? 'page' : undefined}>{group.label}</Link>;
        })}
        {categories.isError && <button className={styles.retry} onClick={() => categories.refetch()} title="Tải lại danh mục">Thử lại</button>}
      </nav>
      <div className={styles.actions}>
        <button className={styles.iconButton} aria-label="Tìm kiếm sản phẩm" aria-expanded={searchOpen} onClick={() => setSearchOpen(value => !value)}>{searchOpen ? <CloseOutlined /> : <SearchOutlined />}</button>
        <Link className={styles.iconButton} href="/cart" aria-label={`Giỏ hàng (${count})`} title="Giỏ hàng"><ShoppingOutlined />{count>0&&<span className={styles.cartCount}>{count}</span>}</Link>
        {user && <HeaderOrdersMenu />}
        <HeaderAccountMenu />
      </div>
    </div>
    {searchOpen && <div className={styles.searchBackdrop} onClick={() => setSearchOpen(false)} aria-hidden="true" />}
    {searchOpen && <HeaderSearch close={() => setSearchOpen(false)} />}
  </header>;
}

export function ShopShell({ children }: { children: ReactNode }) {
  return <><Suspense fallback={<header className={styles.header}><div className={styles.headerInner}><BrandLogo /></div></header>}><ShopHeader /></Suspense><main className={styles.content}>{children}</main></>;
}
