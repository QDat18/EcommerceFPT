"use client";
import { useEffect, useMemo, useState } from 'react';
import { useSearchParams } from 'next/navigation';
import { App, Button, Empty, Input, Popconfirm, Select, Table, Tag, Tooltip } from 'antd';
import { EditOutlined, HistoryOutlined, PlusOutlined, SearchOutlined, UploadOutlined } from '@ant-design/icons';
import debounce from 'lodash/debounce';
import type { Product } from '@/features/products/types';
import { useSession } from '@/features/auth/hooks';
import { useTableQuery } from '@/lib/use-table-query';
import { formatMoney } from '@/lib/format';
import { ErrorNotice, ProductPhoto } from '@/features/orders/components/PurchaseShared';
import { recordProductAudit, normalizeRole, buildAuditSummary } from '@/features/products/management/audit';
import { ProductHistoryModal } from '@/features/products/management/ProductHistoryModal';
import { useOwnerProducts, useOwnerCategories, useSaveOwnerProduct } from './hooks';
import { OwnerProductEditor } from './ProductEditor';
import { OwnerProductImport } from './ProductImport';
import styles from './Owner.module.scss';

export function OwnerProducts() {
  const { user } = useSession();
  const { page, params, update } = useTableQuery();
  const searchParams = useSearchParams();
  const raw = Number(searchParams.get('categoryId'));
  const categoryId = Number.isSafeInteger(raw) && raw > 0 ? raw : undefined;
  const categories = useOwnerCategories();
  const query = useOwnerProducts({
    ...params,
    categoryId,
    sort: /^(id|name|price|stock),(asc|desc)$/.test(params.sort ?? '') ? params.sort : 'id,desc',
  });
  const save = useSaveOwnerProduct();
  const { message } = App.useApp();
  const [editor, setEditor] = useState<{ product: Product | null } | null>(null);
  const [importOpen, setImportOpen] = useState(false);
  const [historyTarget, setHistoryTarget] = useState<Product | null>(null);
  const [keyword, setKeyword] = useState(params.keyword ?? '');

  const search = useMemo(() => debounce((val: string) => update({ keyword: val, page: 1 }), 300), [update]);
  useEffect(() => () => search.cancel(), [search]);
  const active = categories.data?.some((c) => c.status === 'ACTIVE');

  return (
    <section>
      <div className={styles.heading}>
        <div>
          <div className={styles.eyebrow}>DANH MỤC CỦA BẠN</div>
          <h1>Sản phẩm & tồn kho</h1>
          <p>Chỉ quản lý sản phẩm trong các danh mục được giao. Dữ liệu tự cập nhật mỗi 10 giây.</p>
        </div>
        <div className={styles.actions}>
          <Tooltip title={active ? 'CSV UTF-8, tối đa 50 MB.' : 'Cần có danh mục ACTIVE được giao.'}>
            <span>
              <Button icon={<UploadOutlined />} disabled={!active} onClick={() => setImportOpen(true)}>
                Nhập CSV
              </Button>
            </span>
          </Tooltip>
          <Tooltip title={active ? 'Tạo sản phẩm trong danh mục được giao.' : 'Cần có danh mục ACTIVE được giao.'}>
            <span>
              <Button type="primary" icon={<PlusOutlined />} disabled={!active} onClick={() => setEditor({ product: null })}>
                Thêm sản phẩm
              </Button>
            </span>
          </Tooltip>
        </div>
      </div>
      <ErrorNotice error={categories.error} retry={() => categories.refetch()} />
      <ErrorNotice error={save.error} />
      <div className={styles.panel}>
        <div className={styles.toolbar}>
          <Input
            className={styles.search}
            prefix={<SearchOutlined />}
            placeholder="Tìm tên sản phẩm"
            aria-label="Tìm sản phẩm của PO"
            allowClear
            value={keyword}
            onChange={(e) => {
              setKeyword(e.target.value);
              search(e.target.value);
            }}
          />
          <Select
            className={styles.filter}
            aria-label="Lọc danh mục được giao"
            allowClear
            placeholder="Tất cả danh mục"
            value={categoryId}
            onChange={(id) => update({ categoryId: id ?? '', page: 1 })}
            options={categories.data?.map((c) => ({ value: c.id, label: c.name }))}
          />
          <Select
            className={styles.filter}
            aria-label="Lọc trạng thái sản phẩm"
            allowClear
            placeholder="Tất cả trạng thái"
            value={params.status || undefined}
            onChange={(status) => update({ status: status ?? '', page: 1 })}
            options={[
              { value: 'ACTIVE', label: 'Đang bán' },
              { value: 'INACTIVE', label: 'Ngừng bán' },
            ]}
          />
          <Button loading={query.isFetching} onClick={() => query.refetch()}>
            Cập nhật
          </Button>
          <Button
            onClick={() => {
              setKeyword('');
              search.cancel();
              update({ keyword: '', status: '', categoryId: '', page: 1 });
            }}
          >
            Xóa bộ lọc
          </Button>
        </div>
        <ErrorNotice error={query.error} retry={() => query.refetch()} />
        <Table<Product>
          rowKey="id"
          loading={query.isPending}
          dataSource={query.data?.content ?? []}
          scroll={{ x: 950 }}
          locale={{
            emptyText: (
              <Empty
                description={
                  categories.isSuccess && !categories.data.length
                    ? 'Chưa có danh mục được giao. Liên hệ ADMIN.'
                    : 'Chưa có sản phẩm phù hợp.'
                }
              />
            ),
          }}
          pagination={{
            current: page,
            pageSize: 20,
            total: query.data?.totalElements ?? 0,
            showSizeChanger: false,
            showTotal: (total) => `${total} sản phẩm`,
          }}
          onChange={(pagination, _filters, sorter) => {
            const s = Array.isArray(sorter) ? sorter[0] : sorter;
            update({
              page: pagination.current ?? 1,
              sort: s.order ? `${String(s.field)},${s.order === 'ascend' ? 'asc' : 'desc'}` : 'id,desc',
            });
          }}
          columns={[
            { title: 'Ảnh', key: 'photo', width: 90, render: (_, p) => <ProductPhoto key={p.imageUrl} product={p} compact /> },
            {
              title: 'Sản phẩm',
              dataIndex: 'name',
              sorter: true,
              render: (name, p) => (
                <>
                  <strong>{name}</strong>
                  <p className={styles.muted}>
                    #{p.id} · {p.categoryName}
                  </p>
                </>
              ),
            },
            { title: 'Giá bán', dataIndex: 'price', sorter: true, render: formatMoney },
            {
              title: 'Còn sẵn',
              dataIndex: 'stock',
              sorter: true,
              render: (stock) => (
                <Tag color={stock === 0 ? 'red' : stock <= 5 ? 'orange' : 'green'}>{stock} sản phẩm</Tag>
              ),
            },
            {
              title: 'Trạng thái',
              dataIndex: 'status',
              render: (status) => (
                <Tag color={status === 'ACTIVE' ? 'green' : 'default'}>
                  {status === 'ACTIVE' ? 'Đang bán' : 'Ngừng bán'}
                </Tag>
              ),
            },
            {
              title: 'Thao tác',
              key: 'actions',
              render: (_, p) => (
                <div className={styles.actions}>
                  <Tooltip title="Xem lịch sử chỉnh sửa & CRUD">
                    <Button icon={<HistoryOutlined />} onClick={() => setHistoryTarget(p)} />
                  </Tooltip>
                  <Tooltip title="Sửa thông tin, tồn kho và ảnh Cloudinary">
                    <Button icon={<EditOutlined />} onClick={() => setEditor({ product: p })}>
                      Sửa
                    </Button>
                  </Tooltip>
                  <Popconfirm
                    title={p.status === 'ACTIVE' ? 'Ngừng bán sản phẩm này?' : 'Mở bán sản phẩm này?'}
                    onConfirm={async () => {
                      try {
                        const nextStatus = p.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';
                        await save.mutateAsync({
                          id: p.id,
                          data: { name: p.name, categoryId: null, status: nextStatus },
                        });
                        const changes = [
                          {
                            field: 'status',
                            fieldLabel: 'Trạng thái',
                            oldValue: p.status === 'ACTIVE' ? 'Đang bán' : 'Ngừng bán',
                            newValue: nextStatus === 'ACTIVE' ? 'Đang bán' : 'Ngừng bán',
                          },
                        ];
                        const action = nextStatus === 'INACTIVE' ? 'DEACTIVATE' : 'ACTIVATE';
                        recordProductAudit({
                          productId: p.id,
                          productName: p.name,
                          action,
                          actorUsername: user?.username || 'owner',
                          actorRole: normalizeRole(user?.role, user?.username),
                          summary: buildAuditSummary(action, changes, p.name),
                          changes,
                        });
                        message.success('Đã cập nhật trạng thái.');
                      } catch {
                        /* API error stays visible. */
                      }
                    }}
                  >
                    <Button
                      danger={p.status === 'ACTIVE'}
                      disabled={
                        save.isPending ||
                        (p.status !== 'ACTIVE' &&
                          categories.data?.find((c) => c.id === p.categoryId)?.status !== 'ACTIVE')
                      }
                    >
                      {p.status === 'ACTIVE' ? 'Ngừng bán' : 'Mở bán'}
                    </Button>
                  </Popconfirm>
                </div>
              ),
            },
          ]}
        />
      </div>
      {editor && (
        <OwnerProductEditor
          key={editor.product?.id ?? 'new'}
          product={editor.product}
          categories={categories.data ?? []}
          close={() => setEditor(null)}
        />
      )}
      {importOpen && (
        <OwnerProductImport categories={categories.data ?? []} close={() => setImportOpen(false)} />
      )}
      {historyTarget && (
        <ProductHistoryModal
          product={historyTarget}
          open={!!historyTarget}
          close={() => setHistoryTarget(null)}
        />
      )}
    </section>
  );
}
