'use client';

import { useState } from 'react';
import Link from 'next/link';
import { AddCartButton } from '@/features/orders/components/PurchaseShared';
import { Alert, Button, Checkbox, Drawer, Empty, Image, Input, InputNumber, Pagination, Radio, Select, Skeleton, Tag } from 'antd';
import { FilterOutlined, PictureOutlined, ReloadOutlined, SearchOutlined } from '@ant-design/icons';
import { useCategories, useProducts } from '../hooks';
import { catalogSorts, useCatalogFilters } from '../use-catalog-filters';
import type { Product } from '../types';
import { formatMoney } from '@/lib/format';
import styles from './ProductCatalog.module.scss';

function ProductImage({ product }: { product: Product }) {
  const [failed, setFailed] = useState(false);
  const url = product.imageUrl;
  const safeUrl = url && (/^https?:\/\//i.test(url) || /^\/(?!\/)/.test(url));
  return <div className={styles.productImage}>
    {safeUrl && !failed ? <Image src={url} alt={product.name} preview={false} loading="lazy" onError={() => setFailed(true)} />
      : <div className={styles.noImage}><PictureOutlined aria-hidden /><span>Chưa có hình ảnh</span></div>}
  </div>;
}

export function ProductCatalog() {
  const filters = useCatalogFilters(); const categories = useCategories();
  const products = useProducts(filters.params, filters.validPrice);
  const [drawerOpen, setDrawerOpen] = useState(false);
  const activeCount = filters.categoryIds.length + Number(Boolean(filters.status)) + Number(filters.inStock)
    + Number(filters.minPrice !== undefined) + Number(filters.maxPrice !== undefined);
  const sidebar = (scope: string) => <div className={styles.filterContent}>
    <div className={styles.filterHeading}><h2>Bộ lọc</h2><Button type="link" onClick={filters.reset}>Xóa tất cả</Button></div>
    <section className={styles.filterGroup}><h3>Danh mục</h3>
      {categories.isPending ? <Skeleton active paragraph={{ rows: 4 }} title={false} /> : categories.isError
        ? <Alert type="error" title="Không tải được danh mục" description={categories.error.message} action={<Button onClick={() => categories.refetch()}>Thử lại</Button>} />
        : categories.data?.length ? <Checkbox.Group value={filters.categoryIds} className={styles.categoryOptions}
          onChange={(values) => filters.update({ categoryIds: values.join(',') })}
          options={categories.data.map(category => ({ value: category.id, label: category.name + (category.status === 'INACTIVE' ? ' (ngừng hoạt động)' : '') }))} />
          : <p className={styles.muted}>Chưa có danh mục.</p>}
    </section>
    <section className={styles.filterGroup}><h3>Khoảng giá</h3>
      <label className={styles.priceLabel} htmlFor={`catalog-min-price-${scope}`}>Giá từ (₫)</label>
      <InputNumber id={`catalog-min-price-${scope}`} min={0} precision={2} className={styles.priceInput} placeholder="Không giới hạn"
        value={Number.isFinite(filters.minPrice) ? filters.minPrice : null} onChange={(value) => filters.update({ minPrice: value })} />
      <label className={styles.priceLabel} htmlFor={`catalog-max-price-${scope}`}>Giá đến (₫)</label>
      <InputNumber id={`catalog-max-price-${scope}`} min={0} precision={2} className={styles.priceInput} placeholder="Không giới hạn"
        value={Number.isFinite(filters.maxPrice) ? filters.maxPrice : null} onChange={(value) => filters.update({ maxPrice: value })} />
      {!filters.validPrice && <p className={styles.fieldError} role="alert">Giá phải không âm; giá đến phải lớn hơn hoặc bằng giá từ.</p>}
    </section>
    <section className={styles.filterGroup}><h3>Trạng thái</h3>
      <Radio.Group value={filters.status} className={styles.statusOptions} onChange={(event) => filters.update({ status: event.target.value })}>
        <Radio value="">Tất cả sản phẩm</Radio><Radio value="ACTIVE">Đang bán</Radio><Radio value="INACTIVE">Ngừng bán</Radio>
      </Radio.Group>
    </section>
    <section className={styles.filterGroup}><Checkbox checked={filters.inStock} onChange={(event) => filters.update({ inStock: event.target.checked })}>Chỉ sản phẩm còn hàng</Checkbox></section>
  </div>;
  return <section className={styles.catalog}>
    <div className={styles.heading}><span className={styles.eyebrow}>KHÁM PHÁ APPLE</span><h1>Sản phẩm</h1><p>Tìm sản phẩm phù hợp với bạn trong hệ sinh thái Apple.</p></div>
    <div className={styles.layout}>
      <aside className={styles.sidebar} aria-label="Lọc sản phẩm">{sidebar('desktop')}</aside>
      <div className={styles.results}>
        <div className={styles.toolbar}>
          <Input.Search key={filters.keyword} defaultValue={filters.keyword} allowClear placeholder="Tìm tên sản phẩm…" aria-label="Tìm tên sản phẩm"
            prefix={<SearchOutlined />} onSearch={(keyword) => filters.update({ keyword: keyword.trim() })} className={styles.search} />
          <Select value={filters.sort} options={catalogSorts} aria-label="Sắp xếp sản phẩm" onChange={(sort) => filters.update({ sort })} className={styles.sort} />
          <Button icon={<ReloadOutlined />} aria-label="Tải lại sản phẩm" disabled={!filters.validPrice} loading={products.isFetching} onClick={() => products.refetch()} />
        </div>
        <div className={styles.resultsHeading}>
          <p aria-live="polite">{filters.validPrice && products.data && !products.isError ? <><strong>{products.data.totalElements}</strong> sản phẩm</> : 'Danh sách sản phẩm'}</p>
          <Button className={styles.mobileFilter} icon={<FilterOutlined />} onClick={() => setDrawerOpen(true)}>Bộ lọc{activeCount ? ` (${activeCount})` : ''}</Button>
          {activeCount > 0 && <Button type="link" onClick={filters.reset}>Xóa bộ lọc</Button>}
        </div>
        <div className={styles.chips}>
          {filters.categoryIds.map(id => <Tag key={id} closable onClose={() => filters.update({ categoryIds: filters.categoryIds.filter(value => value !== id).join(',') })}>{categories.data?.find(category => category.id === id)?.name ?? `Danh mục #${id}`}</Tag>)}
          {filters.keyword && <Tag closable onClose={() => filters.update({ keyword: '' })}>Tìm: {filters.keyword}</Tag>}
          {filters.minPrice !== undefined && Number.isFinite(filters.minPrice) && <Tag closable onClose={() => filters.update({ minPrice: null })}>Từ {formatMoney(filters.minPrice)}</Tag>}
          {filters.maxPrice !== undefined && Number.isFinite(filters.maxPrice) && <Tag closable onClose={() => filters.update({ maxPrice: null })}>Đến {formatMoney(filters.maxPrice)}</Tag>}
          {filters.status && <Tag closable onClose={() => filters.update({ status: '' })}>{filters.status === 'ACTIVE' ? 'Đang bán' : 'Ngừng bán'}</Tag>}
          {filters.inStock && <Tag closable onClose={() => filters.update({ inStock: false })}>Còn hàng</Tag>}
        </div>
        {!filters.validPrice ? <Alert type="warning" showIcon title="Khoảng giá chưa hợp lệ" description="Điều chỉnh bộ lọc giá để xem sản phẩm." />
          : products.isError ? <Alert type="error" showIcon title="Không tải được sản phẩm" description={products.error.message} action={<Button onClick={() => products.refetch()}>Thử lại</Button>} />
          : products.isPending || products.isFetching ? <div className={styles.grid} aria-busy="true" aria-label="Đang tải sản phẩm">{Array.from({ length: 6 }, (_, index) => <div key={index} className={styles.card}><div className={styles.skeletonImage} /><Skeleton active paragraph={{ rows: 2 }} /></div>)}</div>
          : products.data?.content.length ? <>
            <div className={styles.grid}>{products.data.content.map(product => <article key={product.id} className={styles.card}>
              <Link href={`/products/${product.id}`} aria-label={`Xem chi tiết ${product.name}`}><ProductImage key={`${product.id}-${product.imageUrl}`} product={product} /></Link>
              <div className={styles.cardBody}><p className={styles.category}>{product.categoryName || 'Chưa phân loại'}</p><h2><Link href={`/products/${product.id}`}>{product.name}</Link></h2>
                <p className={styles.price}>{formatMoney(product.price)}</p>
                <div className={styles.cardFooter}><Tag color={product.status !== 'ACTIVE' ? 'default' : product.stock > 0 ? 'green' : 'orange'}>{product.status !== 'ACTIVE' ? 'Ngừng bán' : product.stock > 0 ? 'Còn hàng' : 'Hết hàng'}</Tag><span>Tồn kho: {product.stock}</span></div><AddCartButton product={product} />
              </div>
            </article>)}</div>
          </> : <div className={styles.empty}><Empty description={filters.page > 1 ? 'Trang này không có sản phẩm.' : 'Không tìm thấy sản phẩm phù hợp.'} />
            <Button onClick={() => filters.page > 1 ? filters.update({ page: 1 }, false) : filters.reset()}>{filters.page > 1 ? 'Về trang đầu' : 'Xóa bộ lọc'}</Button></div>}
        {filters.validPrice && products.data && !products.isError && <div className={styles.pagination}><Pagination current={filters.page} pageSize={filters.size} total={products.data.totalElements}
          showSizeChanger pageSizeOptions={[12,24,48]} showTotal={(total) => `${total} sản phẩm`} onChange={(page,size) => filters.update({ page: size === filters.size ? page : 1, size }, false)} /></div>}
      </div>
    </div>
    <Drawer title="Lọc sản phẩm" open={drawerOpen} onClose={() => setDrawerOpen(false)} footer={<Button type="primary" block onClick={() => setDrawerOpen(false)}>Xem kết quả</Button>}>{drawerOpen && sidebar('mobile')}</Drawer>
  </section>;
}
