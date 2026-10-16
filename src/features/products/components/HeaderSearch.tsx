'use client';
import { useState } from 'react';
import Link from 'next/link';
import { useRouter } from 'next/navigation';
import { Spin } from 'antd';
import { CloseOutlined, SearchOutlined } from '@ant-design/icons';
import { useSession } from '@/features/auth/hooks';
import { useProductSuggestions } from '../hooks';
import { formatMoney } from '@/lib/format';
import styles from '@/components/shared/ShopShell.module.scss';

export function HeaderSearch({ close }: { close: () => void }) {
  const { user } = useSession(); const router = useRouter();
  const [keyword, setKeyword] = useState(''); const [active, setActive] = useState(-1);
  const query = useProductSuggestions(keyword, true);
  const results = !query.waiting && query.normalized ? query.data?.slice(0, 8) ?? [] : [];
  const busy = query.waiting || (Boolean(query.normalized) && query.isFetching);
  const allHref = `/products?${new URLSearchParams({ keyword: keyword.trim(), sort: 'price,desc' })}`;
  const choose = (href: string) => { close(); router.push(href); };
  return <div className={styles.searchPanel}>
    <form onSubmit={event => { event.preventDefault(); if (keyword.trim()) choose(active >= 0 && results[active] ? `/products/${results[active].id}` : allHref); }} className={styles.searchForm}>
      <SearchOutlined /><input id="header-product-search" aria-label="Tìm sản phẩm trên header" type="search" autoFocus autoComplete="off" placeholder="Tìm iPhone, iPad, phụ kiện…" value={keyword}
        onChange={event => { setKeyword(event.target.value); setActive(-1); }} onKeyDown={event => {
          if (event.key === 'Escape') { event.preventDefault(); close(); }
          if (event.key === 'ArrowDown' && results.length) { event.preventDefault(); setActive(index => (index + 1) % results.length); }
          if (event.key === 'ArrowUp' && results.length) { event.preventDefault(); setActive(index => index <= 0 ? results.length - 1 : index - 1); }
        }} aria-controls="header-search-results" aria-describedby="header-search-status" />
      <button type="submit" disabled={!keyword.trim()}>Tìm kiếm</button><button type="button" aria-label="Đóng tìm kiếm" onClick={close}><CloseOutlined /></button>
    </form>
    <div className={styles.searchResults} id="header-search-results" aria-label="Sản phẩm gợi ý">
      <div id="header-search-status" className={styles.searchStatus} role="status">
        {!query.normalized ? 'Nhập tên sản phẩm để xem gợi ý.' : busy ? <><Spin size="small" /> Đang tìm sản phẩm…</> : query.isError ? <><span>{query.error.message}</span><button type="button" onClick={() => query.refetch()}>Thử lại</button></> : !results.length ? 'Không tìm thấy sản phẩm phù hợp.' : 'Ưu tiên tên khớp nhất, sau đó giá cao đến thấp.'}
      </div>
      {!busy && !query.isError && results.length > 0 && <><ul className={styles.suggestions}>{results.map((product, index) => <li key={product.id}>
        <Link href={`/products/${product.id}`} onClick={close} className={`${styles.suggestion} ${active === index ? styles.suggestionActive : ''}`}>
          <span className={styles.resultName}>{product.name}<small>{product.categoryName ?? 'Chưa phân loại'} · {product.status !== 'ACTIVE' ? 'Ngừng bán' : product.stock ? 'Còn hàng' : 'Hết hàng'}</small></span><strong>{formatMoney(product.price)}</strong>
        </Link></li>)}</ul><Link className={styles.allResults} href={allHref} onClick={close}>Xem tất cả {query.data?.length} kết quả →</Link></>}
    </div>
  </div>;
}
