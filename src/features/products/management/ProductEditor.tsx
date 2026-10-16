"use client";
import { useEffect, useRef, useState } from 'react';
import { Alert, App, Button, Form, Image, Input, InputNumber, Modal, Select } from 'antd';
import { HistoryOutlined, PictureOutlined, UploadOutlined } from '@ant-design/icons';
import { Controller, useForm, useWatch } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { ApiError } from '@/lib/api-error';
import { formatDateTime, formatMoney } from '@/lib/format';
import { useSession } from '@/features/auth/hooks';
import { ErrorNotice } from '@/features/orders/components/PurchaseShared';
import type { Product, Category } from '../types';
import { useProductAuditHistory } from '../hooks';
import { productEditorSchema, type ProductEditorValues } from './schema';
import { useWriteProduct, useProductImage } from './hooks';
import {
  recordProductAudit,
  getLatestProductAudit,
  buildAuditSummary,
  normalizeRole,
  type ProductFieldChange,
} from './audit';
import { ProductHistoryModal } from './ProductHistoryModal';
import styles from './Products.module.scss';

export function ProductEditor({
  product,
  categories,
  close,
}: {
  product: Product | null;
  categories: Category[];
  close: () => void;
}) {
  const { user } = useSession();
  const {
    control,
    handleSubmit,
    setError,
    formState: { errors, isValid },
  } = useForm<ProductEditorValues>({
    resolver: zodResolver(productEditorSchema),
    mode: 'onChange',
    defaultValues: {
      name: product?.name ?? '',
      categoryId: product?.categoryId ?? categories.find((c) => c.status === 'ACTIVE')?.id,
      price: product ? product.price : (undefined as unknown as number),
      stock: product?.stock ?? 0,
      status: product?.status === 'INACTIVE' ? 'INACTIVE' : 'ACTIVE',
    },
  });

  const [current, setCurrent] = useState(product);
  const [file, setFile] = useState<File>();
  const [preview, setPreview] = useState<string>();
  const [imageError, setImageError] = useState<string>();
  const [checking, setChecking] = useState(false);
  const [created, setCreated] = useState(false);
  const [historyOpen, setHistoryOpen] = useState(false);
  const imageSequence = useRef(0);
  const write = useWriteProduct();
  const upload = useProductImage();
  const { message } = App.useApp();
  const busy = write.isPending || upload.isPending || checking;

  useEffect(() => () => {
    if (preview) URL.revokeObjectURL(preview);
  }, [preview]);

  async function choose(selected?: File) {
    const sequence = ++imageSequence.current;
    setFile(undefined);
    setPreview(undefined);
    setImageError(undefined);
    upload.reset();
    setChecking(false);
    if (!selected) return;

    if (selected.size === 0 || selected.size > 5 * 1024 * 1024) {
      setImageError('Ảnh phải có dữ liệu và không vượt quá 5 MB.');
      return;
    }
    if (!['image/jpeg', 'image/png'].includes(selected.type)) {
      setImageError('Chỉ chọn ảnh định dạng JPEG hoặc PNG.');
      return;
    }

    setChecking(true);
    try {
      const bitmap = await createImageBitmap(selected);
      const pixels = bitmap.width * bitmap.height;
      bitmap.close();
      if (sequence !== imageSequence.current) return;
      if (pixels > 25000000) {
        setImageError('Ảnh không được vượt quá 25 triệu pixel.');
        return;
      }
      setFile(selected);
      setPreview(URL.createObjectURL(selected));
    } catch {
      if (sequence === imageSequence.current) {
        setImageError('File ảnh không hợp lệ hoặc không đọc được.');
      }
    } finally {
      if (sequence === imageSequence.current) setChecking(false);
    }
  }

  async function submit(values: ProductEditorValues) {
    if (imageError || busy) return;
    try {
      const data = {
        name: values.name.trim(),
        categoryId: current && current.categoryId === values.categoryId ? null : values.categoryId,
        price: current && current.price === values.price ? undefined : values.price,
        stock: current && current.stock === values.stock ? undefined : values.stock,
        status: current && current.status === values.status ? undefined : values.status,
        imageUrl: null,
      };

      const isNew = !current;
      const oldProduct = current;

      const saved = await write.mutateAsync({
        id: current?.id ?? null,
        data,
        image: current ? file : undefined,
      });

      if (isNew) {
        setCurrent(saved);
        setCreated(true);
        if (file) await upload.mutateAsync({ id: saved.id, file });

        recordProductAudit({
          productId: saved.id,
          productName: saved.name,
          action: 'CREATE',
          actorUsername: user?.username || 'admin',
          actorRole: normalizeRole(user?.role, user?.username),
          summary: `Tạo mới sản phẩm "${saved.name}" (Tồn kho ban đầu: ${saved.stock} sản phẩm, Giá bán: ${formatMoney(saved.price)})`,
          changes: [
            { field: 'name', fieldLabel: 'Tên sản phẩm', oldValue: null, newValue: saved.name },
            { field: 'price', fieldLabel: 'Giá bán', oldValue: null, newValue: formatMoney(saved.price), rawOldValue: undefined, rawNewValue: saved.price },
            { field: 'stock', fieldLabel: 'Tồn kho ban đầu', oldValue: null, newValue: saved.stock, rawOldValue: undefined, rawNewValue: saved.stock },
            { field: 'status', fieldLabel: 'Trạng thái', oldValue: null, newValue: saved.status === 'ACTIVE' ? 'Đang bán' : 'Ngừng bán' },
            ...(file ? [{ field: 'image', fieldLabel: 'Ảnh sản phẩm', oldValue: null, newValue: file.name }] : []),
          ],
        });
      } else if (oldProduct) {
        const changes: ProductFieldChange[] = [];
        if (values.name.trim() !== oldProduct.name) {
          changes.push({ field: 'name', fieldLabel: 'Tên sản phẩm', oldValue: oldProduct.name, newValue: values.name.trim() });
        }
        if (values.categoryId && values.categoryId !== oldProduct.categoryId) {
          const oldCat = categories.find((c) => c.id === oldProduct.categoryId)?.name || `#${oldProduct.categoryId}`;
          const newCat = categories.find((c) => c.id === values.categoryId)?.name || `#${values.categoryId}`;
          changes.push({ field: 'categoryId', fieldLabel: 'Danh mục', oldValue: oldCat, newValue: newCat });
        }
        if (values.price !== undefined && values.price !== oldProduct.price) {
          changes.push({
            field: 'price',
            fieldLabel: 'Giá bán',
            oldValue: formatMoney(oldProduct.price),
            newValue: formatMoney(values.price),
            rawOldValue: oldProduct.price,
            rawNewValue: values.price,
          });
        }
        if (values.stock !== undefined && values.stock !== oldProduct.stock) {
          changes.push({
            field: 'stock',
            fieldLabel: 'Tồn kho',
            oldValue: oldProduct.stock,
            newValue: values.stock,
            rawOldValue: oldProduct.stock,
            rawNewValue: values.stock,
          });
        }
        if (values.status && values.status !== oldProduct.status) {
          changes.push({
            field: 'status',
            fieldLabel: 'Trạng thái',
            oldValue: oldProduct.status === 'ACTIVE' ? 'Đang bán' : 'Ngừng bán',
            newValue: values.status === 'ACTIVE' ? 'Đang bán' : 'Ngừng bán',
          });
        }
        if (file) {
          changes.push({
            field: 'image',
            fieldLabel: 'Ảnh sản phẩm',
            oldValue: oldProduct.imageUrl ? 'Ảnh hiện tại' : 'Chưa có ảnh',
            newValue: `Tải ảnh mới: ${file.name}`,
          });
        }

        if (changes.length > 0) {
          const action = file && changes.length === 1 ? 'IMAGE_UPLOAD' : 'UPDATE';
          const summary = buildAuditSummary(action, changes, values.name.trim() || oldProduct.name);
          recordProductAudit({
            productId: oldProduct.id,
            productName: values.name.trim() || oldProduct.name,
            action,
            actorUsername: user?.username || 'admin',
            actorRole: normalizeRole(user?.role, user?.username),
            summary,
            changes,
          });
        }
      }

      message.success(isNew ? 'Đã tạo sản phẩm thành công.' : 'Đã cập nhật sản phẩm.');
      close();
    } catch (error) {
      if (error instanceof ApiError) {
        for (const [key, value] of Object.entries(error.fields)) {
          if (['name', 'categoryId', 'price', 'stock', 'status'].includes(key)) {
            setError(key as keyof ProductEditorValues, { type: 'server', message: value });
          }
        }
      }
    }
  }

  const categoryId = useWatch({ control, name: 'categoryId' });
  const { data: auditLogs } = useProductAuditHistory(current?.id, Boolean(current));
  const latestAudit = auditLogs && auditLogs.length > 0 ? auditLogs[0] : (current ? getLatestProductAudit(current.id, current) : undefined);

  return (
    <>
      <Modal
        open
        title={current ? `Sửa sản phẩm #${current.id}` : 'Thêm sản phẩm mới'}
        width={680}
        centered
        footer={null}
        onCancel={() => {
          if (!busy) close();
        }}
        closable={!busy}
        keyboard={!busy}
        mask={{ closable: !busy }}
      >
        <div className={styles.modalScrollBody}>
          {current && latestAudit && (
            <div className={styles.latestAuditNotice}>
              <HistoryOutlined />
              <span>
                Thực hiện mới nhất: <strong>{latestAudit.actionLabel}</strong> bởi{' '}
                <strong>{latestAudit.actorUsername}</strong> ({normalizeRole(latestAudit.actorRole, latestAudit.actorUsername)}) lúc{' '}
                {formatDateTime(latestAudit.timestamp, 'vietnam')}
              </span>
              <Button type="link" size="small" onClick={() => setHistoryOpen(true)}>
                Xem chi tiết
              </Button>
            </div>
          )}

          <ErrorNotice error={write.error} />
          <ErrorNotice error={upload.error} />
        {created && upload.isError && (
          <Alert
            className={styles.notice}
            showIcon
            type="warning"
            title={`Đã tạo sản phẩm #${current?.id}, upload ảnh chưa thành công.`}
            description="Lưu lại để upload vào ID này; không tạo thêm sản phẩm."
          />
        )}
        {write.error instanceof ApiError && write.error.status === 0 && !current && (
          <Alert
            className={styles.notice}
            type="warning"
            title="Kiểm tra danh sách trước khi tạo lại vì kết nối bị gián đoạn."
          />
        )}

        <Form layout="vertical" disabled={busy} onFinish={() => void handleSubmit(submit)()}>
          <div className={styles.formGrid}>
            <Form.Item
              className={styles.spanAll}
              label="Tên sản phẩm"
              required
              htmlFor="admin-product-name"
              help={errors.name?.message}
              validateStatus={errors.name ? 'error' : undefined}
            >
              <Controller
                control={control}
                name="name"
                render={({ field }) => (
                  <Input
                    {...field}
                    id="admin-product-name"
                    maxLength={255}
                    showCount
                    placeholder="Ví dụ: iPhone 16 Pro Max 256GB"
                    allowClear
                  />
                )}
              />
            </Form.Item>

            <Form.Item
              label="Danh mục"
              required
              htmlFor="admin-product-category"
              help={errors.categoryId?.message}
              validateStatus={errors.categoryId ? 'error' : undefined}
            >
              <Controller
                control={control}
                name="categoryId"
                render={({ field }) => (
                  <Select
                    {...field}
                    id="admin-product-category"
                    className={styles.full}
                    showSearch
                    optionFilterProp="label"
                    placeholder="Chọn danh mục Apple"
                    options={categories.map((c) => ({
                      value: c.id,
                      label: c.name + (c.status === 'INACTIVE' ? ' · Ngừng hoạt động' : ''),
                      disabled: c.status !== 'ACTIVE',
                    }))}
                  />
                )}
              />
            </Form.Item>

            <Form.Item
              label="Trạng thái"
              htmlFor="admin-product-status"
              help={errors.status?.message}
              validateStatus={errors.status ? 'error' : undefined}
            >
              <Controller
                control={control}
                name="status"
                render={({ field }) => (
                  <Select
                    {...field}
                    id="admin-product-status"
                    className={styles.full}
                    options={[
                      {
                        value: 'ACTIVE',
                        label: 'Đang bán',
                        disabled: categories.find((c) => c.id === categoryId)?.status !== 'ACTIVE',
                      },
                      { value: 'INACTIVE', label: 'Ngừng bán' },
                    ]}
                  />
                )}
              />
            </Form.Item>

            <Form.Item
              label="Giá bán (₫)"
              required
              htmlFor="admin-product-price"
              help={errors.price?.message}
              validateStatus={errors.price ? 'error' : undefined}
            >
              <Controller
                control={control}
                name="price"
                render={({ field }) => (
                  <InputNumber
                    {...field}
                    id="admin-product-price"
                    className={styles.full}
                    min={0.01}
                    max={1e12}
                    placeholder="Ví dụ: 22.990.000"
                    formatter={(value) => `${value}`.replace(/\B(?=(\d{3})+(?!\d))/g, '.')}
                    parser={(value) => (value ? Number(value.replace(/\./g, '')) : (NaN as unknown as number))}
                    onChange={(v) => field.onChange(v ?? NaN)}
                  />
                )}
              />
            </Form.Item>

            <Form.Item
              label="Tồn kho còn sẵn"
              required
              htmlFor="admin-product-stock"
              help={errors.stock?.message}
              validateStatus={errors.stock ? 'error' : undefined}
            >
              <Controller
                control={control}
                name="stock"
                render={({ field }) => (
                  <InputNumber
                    {...field}
                    id="admin-product-stock"
                    className={styles.full}
                    min={0}
                    max={2147483647}
                    placeholder="Ví dụ: 50"
                    formatter={(value) => `${value}`.replace(/\B(?=(\d{3})+(?!\d))/g, '.')}
                    parser={(value) => (value ? Number(value.replace(/\./g, '')) : (NaN as unknown as number))}
                    onChange={(v) => field.onChange(v ?? NaN)}
                  />
                )}
              />
            </Form.Item>
          </div>

          {/* Compact Image Upload Section */}
          <div className={styles.imageSection}>
            <div className={styles.imageLabel}>Ảnh sản phẩm (Tùy chọn)</div>
            <div className={styles.photoContainer}>
              <div className={styles.photoPreviewWrapper}>
                {preview || current?.imageUrl ? (
                  <Image
                    width={52}
                    height={52}
                    src={preview || current?.imageUrl || undefined}
                    alt="Ảnh sản phẩm"
                    preview={{ mask: 'Xem' }}
                  />
                ) : (
                  <div className={styles.noPhotoBox}>
                    <PictureOutlined className={styles.noPhotoIcon} />
                    <span>Trống</span>
                  </div>
                )}
              </div>
              <div className={styles.photoActions}>
                <div className={styles.photoButtonsRow}>
                  <input
                    className={styles.fileHidden}
                    id="admin-product-image"
                    type="file"
                    accept="image/jpeg,image/png"
                    disabled={busy}
                    onChange={(e) => void choose(e.target.files?.[0])}
                  />
                  <Button
                    icon={<UploadOutlined />}
                    disabled={busy}
                    onClick={() => document.getElementById('admin-product-image')?.click()}
                  >
                    {file ? 'Đổi ảnh khác' : current?.imageUrl ? 'Thay ảnh mới' : 'Chọn ảnh JPEG/PNG'}
                  </Button>
                  {file && (
                    <Button danger disabled={busy} onClick={() => void choose()}>
                      Bỏ ảnh
                    </Button>
                  )}
                </div>
                <div className={styles.imageHelpText}>
                  {file ? (
                    <span className={styles.fileName}>
                      Đã chọn: <strong>{file.name}</strong> ({(file.size / 1024).toFixed(0)} KB)
                    </span>
                  ) : (
                    'Định dạng JPEG/PNG, tối đa 5 MB và 25 triệu điểm ảnh.'
                  )}
                </div>
              </div>
            </div>
            {checking && <p className={styles.checkingText}>Đang kiểm tra chất lượng và kích thước ảnh…</p>}
            {imageError && <Alert type="error" showIcon className={styles.imageAlert} message={imageError} />}
          </div>

          <div className={styles.footer}>
            {current ? (
              <Button icon={<HistoryOutlined />} onClick={() => setHistoryOpen(true)}>
                Xem lịch sử chỉnh sửa
              </Button>
            ) : (
              <span />
            )}
            <div className={styles.footerRight}>
              <Button disabled={busy} onClick={close}>
                Hủy
              </Button>
              <Button
                type="primary"
                htmlType="submit"
                loading={busy}
                disabled={!isValid || Boolean(imageError)}
              >
                {current ? 'Lưu thay đổi' : 'Tạo sản phẩm'}
              </Button>
            </div>
          </div>
        </Form>
      </div>
    </Modal>

    {historyOpen && current && (
      <ProductHistoryModal
        product={current}
        open={historyOpen}
        close={() => setHistoryOpen(false)}
      />
    )}
  </>
  );
}

