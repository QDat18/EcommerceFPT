'use client';
import { useEffect, useMemo } from 'react';
import { Alert, Button, Card, Input, Select, Tag, Typography, type TableProps } from 'antd';
import { ReloadOutlined, SearchOutlined } from '@ant-design/icons';
import debounce from 'lodash/debounce';
import { useProducts, useManagedProducts } from '../hooks';
import type { Product } from '../types';
import { useTableQuery } from '@/lib/use-table-query';
import { formatMoney } from '@/lib/format';
import { DataTable } from '@/components/shared/DataTable';
import styles from './ProductList.module.scss';

export function ProductList({ storefront = false }: { storefront?: boolean }) {
  const { page, params, update } = useTableQuery();
  const publicProducts = useProducts(params, storefront); const managedProducts = useManagedProducts(params, !storefront); const query = storefront ? publicProducts : managedProducts;
  const search = useMemo(() => debounce((keyword: string) => update({ keyword, page: 1 }), 300), [update]);
  useEffect(() => () => search.cancel(), [search]);
  const columns: TableProps<Product>['columns'] = [
    { title: 'Tên sản phẩm', dataIndex: 'name', sorter: true,
      sortOrder: params.sort === 'name,asc' ? 'ascend' : params.sort === 'name,desc' ? 'descend' : null },
    { title: 'Giá bán', dataIndex: 'price', render: formatMoney, sorter: true,
      sortOrder: params.sort === 'price,asc' ? 'ascend' : params.sort === 'price,desc' ? 'descend' : null },
    { title: 'Tồn kho', dataIndex: 'stock' },
    { title: 'Trạng thái', dataIndex: 'status', render: (status: string) => <Tag color={status === 'ACTIVE' ? 'green' : 'default'}>{status === 'ACTIVE' ? 'Đang bán' : 'Ngừng bán'}</Tag> },
  ];
  return <section>
    {!storefront && <div className={styles.eyebrow}>DANH MỤC · A1–A2 · P0</div>}
    <Typography.Title level={2}>Sản phẩm</Typography.Title>
    <Typography.Paragraph type="secondary">{storefront ? 'Khám phá sản phẩm và tìm lựa chọn phù hợp với bạn.' : 'Quản lý tên, giá, tồn kho và trạng thái kinh doanh.'}</Typography.Paragraph>
    <Card className={styles.card}>
      <div className={styles.toolbar}>
        <Input defaultValue={params.keyword} allowClear placeholder="Tìm tên sản phẩm" aria-label="Tìm tên sản phẩm" prefix={<SearchOutlined />}
          onChange={(event) => search(event.target.value)} className={styles.search} />
        <Select value={params.status || undefined} allowClear placeholder="Tất cả trạng thái" aria-label="Lọc trạng thái" className={styles.filter}
          options={[{ value: 'ACTIVE', label: 'Đang bán' }, { value: 'INACTIVE', label: 'Ngừng bán' }]}
          onChange={(status) => update({ status: status ?? '', page: 1 })} />
        <Button icon={<ReloadOutlined />} loading={query.isFetching} onClick={() => query.refetch()}>Tải lại</Button>
      </div>
      {query.isError ? <Alert type="error" showIcon title="Không tải được danh sách" description={query.error.message}
        action={<Button onClick={() => query.refetch()}>Thử lại</Button>} /> :
        <DataTable<Product> columns={columns} dataSource={query.data?.content ?? []} loading={query.isFetching}
          pagination={{ current: page, pageSize: 20, total: query.data?.totalElements ?? 0, showSizeChanger: false }}
          onChange={(pagination, _filters, sorter) => {
            const sort = Array.isArray(sorter) ? sorter[0] : sorter;
            const field = String(sort.field ?? 'id');
            const nextSort = sort.order ? `${field},${sort.order === 'ascend' ? 'asc' : 'desc'}` : 'id,desc';
            update({ page: nextSort !== params.sort ? 1 : pagination.current ?? 1, sort: nextSort });
          }} />}
    </Card>
  </section>;
}

