"use client";
import { useEffect, useMemo, useState } from 'react';
import { useSearchParams } from 'next/navigation';
import {
  Alert,
  App,
  Button,
  Drawer,
  Empty,
  Input,
  Modal,
  Select,
  Table,
  Tag,
  Tooltip,
  type TableProps,
} from 'antd';
import {
  BranchesOutlined,
  DeleteOutlined,
  EditOutlined,
  HistoryOutlined,
  PlusOutlined,
  ReloadOutlined,
  SearchOutlined,
  UploadOutlined,
} from '@ant-design/icons';
import debounce from 'lodash/debounce';
import { useTableQuery } from '@/lib/use-table-query';
import { formatMoney } from '@/lib/format';
import { useSession } from '@/features/auth/hooks';
import { ErrorNotice, ProductPhoto } from '@/features/orders/components/PurchaseShared';
import { useCategories } from '../hooks';
import type { Product } from '../types';
import { useAdminProducts, useRemoveProduct } from './hooks';
import { recordProductAudit, normalizeRole, buildAuditSummary } from './audit';
import { ProductEditor } from './ProductEditor';
import { ProductImport } from './ProductImport';
import { ProductHistoryModal } from './ProductHistoryModal';
import styles from './Products.module.scss';

export interface VariantItem extends Product {
  variantDisplay: string;
}

export interface ParentProduct {
  id: number;
  name: string;
  categoryName?: string | null;
  categoryId?: number | null;
  imageUrl?: string | null;
  minPrice: number;
  maxPrice: number;
  totalStock: number;
  status: string;
  variants: VariantItem[];
  rawProduct: Product;
}

function parseProductParent(product: Product): { parentName: string; variantName: string } {
  const raw = product.name.trim();

  // 1. Khớp dung lượng/bộ nhớ ở cuối: vd " 128GB", " 256 GB", " - 512GB", " 1TB"
  const storageMatch = raw.match(/^(.*?)(?:\s*[-–/|]\s*|\s+)(\d+\s*(?:GB|TB|mb)(?:\s*[-–/|]\s*.*)?)$/i);
  if (storageMatch && storageMatch[1].trim()) {
    return {
      parentName: storageMatch[1].trim(),
      variantName: storageMatch[2].trim(),
    };
  }

  // 2. Khớp trong dấu ngoặc đơn: vd "iPhone 16 (128GB)" hoặc "Áo (Size L)"
  const parenMatch = raw.match(/^(.*?)\s*\(([^)]+)\)$/);
  if (parenMatch && parenMatch[1].trim()) {
    return {
      parentName: parenMatch[1].trim(),
      variantName: parenMatch[2].trim(),
    };
  }

  // 3. Khớp dấu gạch ngang phân tách: vd "iPhone 16 - Titan Sa Mạc"
  const dashMatch = raw.match(/^(.*?)\s*[-–]\s*([^-–]+)$/);
  if (dashMatch && dashMatch[1].trim() && dashMatch[2].trim()) {
    return {
      parentName: dashMatch[1].trim(),
      variantName: dashMatch[2].trim(),
    };
  }

  return {
    parentName: raw,
    variantName: 'Bản tiêu chuẩn',
  };
}

export function AdminProducts() {
  const { user } = useSession();
  const { page, params, update } = useTableQuery();
  const searchParams = useSearchParams();
  const raw = Number(searchParams.get('categoryId'));
  const categoryId = Number.isSafeInteger(raw) && raw > 0 ? raw : undefined;
  const sort = /^(id|name|price|stock),(asc|desc)$/.test(params.sort ?? '') ? params.sort : 'id,desc';
  const status = ['ACTIVE', 'INACTIVE'].includes(params.status ?? '') ? params.status : undefined;

  const categories = useCategories();
  const products = useAdminProducts({ ...params, keyword: params.keyword?.trim() || undefined, status, sort, categoryId });
  const remove = useRemoveProduct();
  const { message } = App.useApp();
  const [editor, setEditor] = useState<{ product: Product | null } | null>(null);
  const [importOpen, setImportOpen] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<Product | null>(null);
  const [historyTarget, setHistoryTarget] = useState<Product | null>(null);
  const [variantTarget, setVariantTarget] = useState<ParentProduct | null>(null);

  const urlKeyword = params.keyword ?? '';
  const [searchState, setSearchState] = useState({ url: urlKeyword, text: urlKeyword });
  if (searchState.url !== urlKeyword) setSearchState({ url: urlKeyword, text: urlKeyword });

  const search = useMemo(() => debounce((keyword: string) => update({ keyword, page: 1 }), 300), [update]);
  useEffect(() => () => search.cancel(), [search]);
  const active = categories.data?.some((c) => c.status === 'ACTIVE');

  // Nhóm danh sách sản phẩm phẳng thành các Sản Phẩm Cha tinh gọn
  const parentProducts = useMemo(() => {
    const rawList = products.data?.content ?? [];
    const map = new Map<string, ParentProduct>();

    rawList.forEach((p) => {
      const { parentName, variantName } = parseProductParent(p);
      const groupKey = `${parentName}__${p.categoryId ?? ''}`.toLowerCase();
      const variantItem: VariantItem = {
        ...p,
        variantDisplay: variantName,
      };

      if (!map.has(groupKey)) {
        map.set(groupKey, {
          id: p.id,
          name: parentName,
          categoryName: p.categoryName,
          categoryId: p.categoryId,
          imageUrl: p.imageUrl,
          minPrice: p.price,
          maxPrice: p.price,
          totalStock: p.stock,
          status: p.status,
          variants: [variantItem],
          rawProduct: p,
        });
      } else {
        const parent = map.get(groupKey)!;
        parent.variants.push(variantItem);
        parent.minPrice = Math.min(parent.minPrice, p.price);
        parent.maxPrice = Math.max(parent.maxPrice, p.price);
        parent.totalStock += p.stock;
        if (p.status === 'ACTIVE') {
          parent.status = 'ACTIVE';
        }
        if (!parent.imageUrl && p.imageUrl) {
          parent.imageUrl = p.imageUrl;
        }
      }
    });

    return Array.from(map.values());
  }, [products.data?.content]);

  // Cập nhật dữ liệu Drawer khi query cache làm mới
  const activeVariantTarget = useMemo(() => {
    if (!variantTarget) return null;
    return parentProducts.find((p) => p.name.toLowerCase() === variantTarget.name.toLowerCase()) ?? variantTarget;
  }, [parentProducts, variantTarget]);

  const columns: TableProps<ParentProduct>['columns'] = [
    {
      title: 'Ảnh',
      key: 'photo',
      width: 90,
      render: (_, p) => <ProductPhoto key={p.imageUrl ?? p.id} product={p.rawProduct} compact />,
    },
    {
      title: 'Tên sản phẩm',
      dataIndex: 'name',
      sorter: true,
      sortOrder: sort === 'name,asc' ? 'ascend' : sort === 'name,desc' ? 'descend' : null,
      render: (name, p) => (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 4 }}>
          <strong className={styles.name}>{name}</strong>
          <div style={{ display: 'flex', alignItems: 'center', gap: 8, flexWrap: 'wrap' }}>
            <span className={styles.muted}>
              #{p.id} · {p.categoryName || 'Chưa phân loại'}
            </span>
            {p.variants.length > 1 ? (
              <Button
                size="small"
                type="primary"
                ghost
                icon={<BranchesOutlined />}
                style={{
                  height: 22,
                  padding: '0 8px',
                  fontSize: 11,
                  borderRadius: 12,
                  lineHeight: '20px',
                  display: 'inline-flex',
                  alignItems: 'center',
                }}
                onClick={(e) => {
                  e.stopPropagation();
                  setVariantTarget(p);
                }}
              >
                {p.variants.length} biến thể ↗
              </Button>
            ) : (
              <Tag style={{ fontSize: 10, lineHeight: '18px', padding: '0 6px', margin: 0, borderRadius: 10 }} color="default">
                Đơn lẻ
              </Tag>
            )}
          </div>
        </div>
      ),
    },
    {
      title: 'Giá bán',
      dataIndex: 'minPrice',
      sorter: true,
      sortOrder: sort === 'price,asc' ? 'ascend' : sort === 'price,desc' ? 'descend' : null,
      render: (_, p) => {
        if (p.minPrice === p.maxPrice) {
          return formatMoney(p.minPrice);
        }
        return (
          <span>
            <span style={{ fontSize: 11, color: '#8c8c8c', marginRight: 4 }}>Từ</span>
            <strong>{formatMoney(p.minPrice)}</strong>
          </span>
        );
      },
    },
    {
      title: 'Tồn kho',
      dataIndex: 'totalStock',
      render: (stock) => (
        <Tag className={styles.stock} color={stock === 0 ? 'red' : stock <= 5 ? 'orange' : 'green'}>
          {stock === 0 ? 'Hết hàng' : `${stock} sản phẩm`}
        </Tag>
      ),
    },
    {
      title: 'Trạng thái',
      dataIndex: 'status',
      render: (value) => (
        <Tag color={value === 'ACTIVE' ? 'green' : 'default'}>
          {value === 'ACTIVE' ? 'Đang bán' : 'Ngừng bán'}
        </Tag>
      ),
    },
    {
      title: 'Thao tác',
      key: 'actions',
      width: 180,
      render: (_, p) => (
        <div className={styles.actions}>
          <Tooltip title="Xem chi tiết các biến thể">
            <Button
              icon={<BranchesOutlined />}
              aria-label={`Biến thể ${p.name}`}
              onClick={() => setVariantTarget(p)}
            />
          </Tooltip>
          <Tooltip title="Xem lịch sử chỉnh sửa & CRUD">
            <Button
              icon={<HistoryOutlined />}
              aria-label={`Lịch sử sản phẩm ${p.name}`}
              onClick={() => setHistoryTarget(p.rawProduct)}
            />
          </Tooltip>
          <Tooltip title="Sửa tên, giá, tồn kho, danh mục và ảnh">
            <Button
              icon={<EditOutlined />}
              aria-label={`Sửa sản phẩm ${p.name}`}
              onClick={() => setEditor({ product: p.rawProduct })}
            />
          </Tooltip>
          <Tooltip title={p.status === 'INACTIVE' ? 'Sản phẩm đã ngừng hoạt động.' : 'Xóa mềm; backend chặn nếu sản phẩm đã xuất hiện trong đơn.'}>
            <Button
              danger
              disabled={p.status === 'INACTIVE'}
              icon={<DeleteOutlined />}
              aria-label={`Xóa sản phẩm ${p.name}`}
              onClick={() => {
                remove.reset();
                setDeleteTarget(p.rawProduct);
              }}
            />
          </Tooltip>
        </div>
      ),
    },
  ];

  return (
    <section className={styles.page}>
      <div className={styles.heading}>
        <div>
          <div className={styles.eyebrow}>QUẢN TRỊ DANH MỤC</div>
          <h1>Quản lý sản phẩm</h1>
          <p>Cập nhật sản phẩm, giá bán, hình ảnh và tồn kho trong hệ sinh thái Apple.</p>
        </div>
        <div className={styles.actions}>
          <Tooltip title={active ? 'CSV UTF-8 tối đa 50 MB.' : 'Cần có danh mục đang hoạt động.'}>
            <span>
              <Button icon={<UploadOutlined />} disabled={!active} onClick={() => setImportOpen(true)}>
                Nhập CSV
              </Button>
            </span>
          </Tooltip>
          <Tooltip title={active ? 'Thêm sản phẩm vào danh mục đang hoạt động.' : 'Cần có danh mục đang hoạt động.'}>
            <span>
              <Button type="primary" icon={<PlusOutlined />} disabled={!active} onClick={() => setEditor({ product: null })}>
                Thêm sản phẩm
              </Button>
            </span>
          </Tooltip>
        </div>
      </div>

      <ErrorNotice error={categories.error} retry={() => categories.refetch()} />

      <div className={styles.panel}>
        <div className={styles.toolbar}>
          <Input
            className={styles.search}
            aria-label="Tìm tên sản phẩm"
            placeholder="Tìm tên sản phẩm"
            prefix={<SearchOutlined />}
            allowClear
            value={searchState.text}
            onChange={(event) => {
              setSearchState({ url: urlKeyword, text: event.target.value });
              search(event.target.value);
            }}
          />
          <Select
            className={styles.filter}
            aria-label="Lọc danh mục"
            allowClear
            placeholder="Tất cả danh mục"
            value={categoryId}
            options={categories.data?.map((c) => ({ value: c.id, label: c.name }))}
            onChange={(value) => {
              search.cancel();
              update({ categoryId: value ?? '', page: 1 });
            }}
          />
          <Select
            className={styles.filter}
            aria-label="Lọc trạng thái"
            allowClear
            placeholder="Tất cả trạng thái"
            value={status || undefined}
            options={[
              { value: 'ACTIVE', label: 'Đang bán' },
              { value: 'INACTIVE', label: 'Ngừng bán' },
            ]}
            onChange={(value) => {
              search.cancel();
              update({ status: value ?? '', page: 1 });
            }}
          />
          <Button icon={<ReloadOutlined />} loading={products.isFetching} onClick={() => products.refetch()}>
            Tải lại
          </Button>
          <Button
            onClick={() => {
              search.cancel();
              setSearchState({ url: '', text: '' });
              update({ keyword: '', categoryId: '', status: '', sort: 'id,desc', page: 1 });
            }}
          >
            Xóa bộ lọc
          </Button>
        </div>

        {products.isError ? (
          <Alert
            showIcon
            type="error"
            title="Không tải được danh sách"
            description={products.error.message}
            action={<Button onClick={() => products.refetch()}>Thử lại</Button>}
          />
        ) : (
          <Table<ParentProduct>
            rowKey="id"
            columns={columns}
            dataSource={parentProducts}
            loading={products.isFetching}
            scroll={{ x: 950 }}
            locale={{ emptyText: <Empty description="Chưa có sản phẩm phù hợp." /> }}
            pagination={{
              current: page,
              pageSize: 20,
              total: products.data?.totalElements ?? 0,
              showSizeChanger: false,
              showTotal: (total) => `${parentProducts.length} sản phẩm cha (${total} phân loại)`,
            }}
            onChange={(pagination, _filters, sorter) => {
              const selected = Array.isArray(sorter) ? sorter[0] : sorter;
              const next = selected.order ? `${String(selected.field)},${selected.order === 'ascend' ? 'asc' : 'desc'}` : 'id,desc';
              update({ sort: next, page: next !== sort ? 1 : pagination.current ?? 1 });
            }}
          />
        )}
      </div>

      {/* DRAWER XEM BIẾN THỂ TRƯỢT TỪ BÊN PHẢI (SLIDE-OVER TINH GỌN) */}
      {activeVariantTarget && (
        <Drawer
          open={!!activeVariantTarget}
          title={
            <div>
              <div style={{ fontSize: 16, fontWeight: 700, color: '#18365e' }}>
                Biến thể: {activeVariantTarget.name}
              </div>
              <div style={{ fontSize: 12, color: '#74839b', fontWeight: 400, marginTop: 2 }}>
                Mã cha #{activeVariantTarget.id} · {activeVariantTarget.categoryName || 'Chưa phân loại'} · Tổng tồn: {activeVariantTarget.totalStock} sản phẩm
              </div>
            </div>
          }
          width={640}
          onClose={() => setVariantTarget(null)}
          extra={
            <Button
              type="primary"
              icon={<PlusOutlined />}
              size="small"
              onClick={() => {
                setEditor({ product: null });
              }}
            >
              Thêm phân loại
            </Button>
          }
        >
          <div style={{ marginBottom: 16 }}>
            <Alert
              type="info"
              showIcon
              message={`Sản phẩm "${activeVariantTarget.name}" hiện có ${activeVariantTarget.variants.length} phân loại / biến thể.`}
              description="Mỗi biến thể có mã định danh, đơn giá và số lượng tồn kho riêng biệt."
            />
          </div>

          <Table<VariantItem>
            rowKey="id"
            size="middle"
            pagination={false}
            dataSource={activeVariantTarget.variants}
            columns={[
              {
                title: 'Ảnh',
                key: 'photo',
                width: 60,
                render: (_, v) => <ProductPhoto product={v} compact />,
              },
              {
                title: 'Phân loại / Biến thể',
                key: 'variant',
                render: (_, v) => (
                  <div>
                    <strong style={{ color: '#18365e', display: 'block' }}>{v.variantDisplay}</strong>
                    <span style={{ fontSize: 11, color: '#8c8c8c' }}>#{v.id} · {v.name}</span>
                  </div>
                ),
              },
              {
                title: 'Giá bán',
                dataIndex: 'price',
                width: 125,
                render: formatMoney,
              },
              {
                title: 'Tồn kho',
                dataIndex: 'stock',
                width: 110,
                render: (stock) => (
                  <Tag color={stock === 0 ? 'red' : stock <= 5 ? 'orange' : 'green'}>
                    {stock === 0 ? 'Hết hàng' : `${stock} sp`}
                  </Tag>
                ),
              },
              {
                title: 'Trạng thái',
                dataIndex: 'status',
                width: 95,
                render: (status) => (
                  <Tag color={status === 'ACTIVE' ? 'green' : 'default'}>
                    {status === 'ACTIVE' ? 'Đang bán' : 'Ngừng'}
                  </Tag>
                ),
              },
              {
                title: 'Thao tác',
                key: 'actions',
                width: 90,
                align: 'right',
                render: (_, v) => (
                  <div style={{ display: 'flex', gap: 6, justifyContent: 'flex-end' }}>
                    <Tooltip title="Sửa phân loại này">
                      <Button
                        size="small"
                        icon={<EditOutlined />}
                        onClick={() => setEditor({ product: v })}
                      />
                    </Tooltip>
                    <Tooltip title="Xóa phân loại">
                      <Button
                        size="small"
                        danger
                        icon={<DeleteOutlined />}
                        disabled={v.status === 'INACTIVE'}
                        onClick={() => {
                          remove.reset();
                          setDeleteTarget(v);
                        }}
                      />
                    </Tooltip>
                  </div>
                ),
              },
            ]}
          />
        </Drawer>
      )}

      {editor && (
        <ProductEditor
          key={editor.product?.id ?? 'new'}
          product={editor.product}
          categories={categories.data ?? []}
          close={() => setEditor(null)}
        />
      )}

      {importOpen && (
        <ProductImport categories={categories.data ?? []} close={() => setImportOpen(false)} />
      )}

      {historyTarget && (
        <ProductHistoryModal
          product={historyTarget}
          open={!!historyTarget}
          close={() => setHistoryTarget(null)}
        />
      )}

      {deleteTarget && (
        <Modal
          open
          title={`Xóa sản phẩm #${deleteTarget.id}?`}
          closable={!remove.isPending}
          keyboard={!remove.isPending}
          mask={{ closable: !remove.isPending }}
          onCancel={() => {
            if (!remove.isPending) setDeleteTarget(null);
          }}
          footer={
            <div className={styles.footer}>
              <Button disabled={remove.isPending} onClick={() => setDeleteTarget(null)}>
                Hủy
              </Button>
              <Button
                danger
                type="primary"
                loading={remove.isPending}
                onClick={async () => {
                  try {
                    await remove.mutateAsync(deleteTarget.id);
                    const changes = [
                      {
                        field: 'status',
                        fieldLabel: 'Trạng thái',
                        oldValue: deleteTarget.status === 'ACTIVE' ? 'Đang bán' : 'Ngừng bán',
                        newValue: 'Ngừng bán',
                      },
                    ];
                    recordProductAudit({
                      productId: deleteTarget.id,
                      productName: deleteTarget.name,
                      action: 'DEACTIVATE',
                      actorUsername: user?.username || 'admin',
                      actorRole: normalizeRole(user?.role, user?.username),
                      summary: buildAuditSummary('DEACTIVATE', changes, deleteTarget.name),
                      changes,
                    });
                    message.success('Đã ngừng hoạt động sản phẩm.');
                    setDeleteTarget(null);
                  } catch {
                    /* Keep the API error visible in the confirmation dialog. */
                  }
                }}
              >
                Xác nhận xóa
              </Button>
            </div>
          }
        >
          <p>
            <strong>{deleteTarget.name}</strong>
          </p>
          <p className={styles.muted}>
            Xóa mềm chuyển sang INACTIVE. Sản phẩm đã xuất hiện trong đơn hàng sẽ bị backend từ chối và giữ nguyên dữ liệu.
          </p>
          <ErrorNotice error={remove.error} />
        </Modal>
      )}
    </section>
  );
}
