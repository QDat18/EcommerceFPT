"use client";
import { useEffect, useState } from 'react';
import { Alert, App, Button, Form, Input, InputNumber, Modal, Select, Tooltip, Image } from 'antd';
import { HistoryOutlined, PictureOutlined, UploadOutlined } from '@ant-design/icons';
import type { Product } from '@/features/products/types';
import { useProductAuditHistory } from '@/features/products/hooks';
import { ApiError } from '@/lib/api-error';
import { formatDateTime, formatMoney } from '@/lib/format';
import { useSession } from '@/features/auth/hooks';
import { ErrorNotice } from '@/features/orders/components/PurchaseShared';
import {
  recordProductAudit,
  getLatestProductAudit,
  buildAuditSummary,
  normalizeRole,
  type ProductFieldChange,
} from '@/features/products/management/audit';
import { ProductHistoryModal } from '@/features/products/management/ProductHistoryModal';
import { useSaveOwnerProduct, useUploadOwnerImage } from './hooks';
import type { OwnerCategory } from './api';
import styles from './Owner.module.scss';

interface Fields {
  name: string;
  categoryId: number;
  price: number;
  stock: number;
  status: string;
}

export function OwnerProductEditor({
  product,
  categories,
  close,
}: {
  product: Product | null;
  categories: OwnerCategory[];
  close: () => void;
}) {
  const { user } = useSession();
  const [form] = Form.useForm<Fields>();
  const [current, setCurrent] = useState(product);
  const [file, setFile] = useState<File>();
  const [imageError, setImageError] = useState<string>();
  const [preview, setPreview] = useState<string>();
  const [created, setCreated] = useState(false);
  const [historyOpen, setHistoryOpen] = useState(false);
  const save = useSaveOwnerProduct();
  const upload = useUploadOwnerImage();
  const { message } = App.useApp();
  const busy = save.isPending || upload.isPending;

  useEffect(() => () => {
    if (preview) URL.revokeObjectURL(preview);
  }, [preview]);

  async function choose(file?: File) {
    setImageError(undefined);
    setFile(undefined);
    setPreview(undefined);
    if (!file) return;
    if (file.size === 0 || file.size > 5 * 1024 * 1024) {
      setImageError('Ảnh phải có dữ liệu và không vượt quá 5 MB.');
      return;
    }
    if (!['image/jpeg', 'image/png'].includes(file.type)) {
      setImageError('Chỉ chọn ảnh JPEG hoặc PNG.');
      return;
    }
    setFile(file);
    setPreview(URL.createObjectURL(file));
  }

  async function submit(values: Fields) {
    if (imageError) return;
    try {
      const data = {
        name: values.name.trim(),
        price: values.price,
        stock: values.stock,
        status: values.status,
        categoryId: current && values.categoryId === current.categoryId ? null : values.categoryId,
        imageUrl: null,
      };
      // Omit unchanged inventory/price on edits so another order's reservation is not overwritten.
      const edited = current
        ? {
            ...data,
            price: values.price === current.price ? undefined : values.price,
            stock: values.stock === current.stock ? undefined : values.stock,
            status: values.status === current.status ? undefined : values.status,
          }
        : data;

      const isNew = !current;
      const oldProduct = current;

      const saved = await save.mutateAsync({
        id: current?.id ?? null,
        data: edited,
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
          actorUsername: user?.username || 'owner',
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
        if (values.price !== oldProduct.price) {
          changes.push({
            field: 'price',
            fieldLabel: 'Giá bán',
            oldValue: formatMoney(oldProduct.price),
            newValue: formatMoney(values.price),
            rawOldValue: oldProduct.price,
            rawNewValue: values.price,
          });
        }
        if (values.stock !== oldProduct.stock) {
          changes.push({
            field: 'stock',
            fieldLabel: 'Tồn kho',
            oldValue: oldProduct.stock,
            newValue: values.stock,
            rawOldValue: oldProduct.stock,
            rawNewValue: values.stock,
          });
        }
        if (values.status !== oldProduct.status) {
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
            actorUsername: user?.username || 'owner',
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
        form.setFields(
          Object.entries(error.fields)
            .filter(([key]) => ['name', 'price', 'stock', 'status', 'categoryId'].includes(key))
            .map(([name, value]) => ({ name: name as keyof Fields, errors: [String(value)] }))
        );
      }
    }
  }

  const { data: auditLogs } = useProductAuditHistory(current?.id, Boolean(current));
  const latestAudit = auditLogs && auditLogs.length > 0 ? auditLogs[0] : (current ? getLatestProductAudit(current.id, current) : undefined);

  return (
    <>
      <Modal
        open
        title={current ? `Cập nhật sản phẩm #${current.id}` : 'Thêm sản phẩm mới'}
        onCancel={() => {
          if (!busy) close();
        }}
        closable={!busy}
        keyboard={!busy}
        mask={{ closable: !busy }}
        width={680}
        centered
        footer={null}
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

          <ErrorNotice error={save.error} />
          <ErrorNotice error={upload.error} />
        {created && upload.isError && (
          <Alert
            className={styles.notice}
            type="warning"
            showIcon
            title={`Sản phẩm #${current?.id} đã được tạo, ảnh chưa upload thành công.`}
            description="Bấm lưu lại để thử upload ảnh vào sản phẩm này; hệ thống không tạo sản phẩm trùng."
          />
        )}
        <Form
          form={form}
          layout="vertical"
          validateTrigger="onChange"
          initialValues={{
            name: product?.name ?? '',
            categoryId: product?.categoryId ?? categories.find((c) => c.status === 'ACTIVE')?.id,
            price: product?.price,
            stock: product?.stock ?? 0,
            status: product?.status ?? 'ACTIVE',
          }}
          onFinish={submit}
          disabled={busy}
        >
          <div className={styles.formGrid}>
            <Form.Item
              className={styles.spanAll}
              name="name"
              label="Tên sản phẩm"
              rules={[
                { required: true, whitespace: true, message: 'Tên sản phẩm không được để trống.' },
                { max: 255, message: 'Tên tối đa 255 ký tự.' },
              ]}
            >
              <Input maxLength={255} showCount placeholder="Tên hiển thị trong cửa hàng" allowClear />
            </Form.Item>

            <Form.Item
              name="categoryId"
              label="Danh mục được giao"
              rules={[{ required: true, message: 'Vui lòng chọn danh mục.' }]}
            >
              <Select
                showSearch
                optionFilterProp="label"
                placeholder="Chọn danh mục"
                options={categories.map((c) => ({
                  value: c.id,
                  label: c.name + (c.status !== 'ACTIVE' ? ' · Ngừng hoạt động' : ''),
                  disabled: c.status !== 'ACTIVE',
                }))}
              />
            </Form.Item>

            <Form.Item name="status" label="Trạng thái" rules={[{ required: true }]}>
              <Select
                options={[
                  { value: 'ACTIVE', label: 'Đang bán' },
                  { value: 'INACTIVE', label: 'Ngừng bán' },
                ]}
              />
            </Form.Item>

            <Form.Item
              name="price"
              label="Giá bán (₫)"
              rules={[
                { required: true, message: 'Giá sản phẩm bắt buộc.' },
                { type: 'number', min: 0.01, message: 'Giá sản phẩm phải lớn hơn 0.' },
                { type: 'number', max: 1e12, message: 'Giá không vượt quá 1.000 tỷ.' },
              ]}
            >
              <InputNumber<number>
                className={styles.fullWidth}
                min={0.01}
                max={1e12}
                placeholder="Ví dụ: 22.990.000"
                formatter={(value) => `${value}`.replace(/\B(?=(\d{3})+(?!\d))/g, '.')}
                parser={(value) => (value ? Number(value.replace(/\./g, '')) : (NaN as unknown as number))}
              />
            </Form.Item>

            <Form.Item
              name="stock"
              label="Tồn kho còn sẵn"
              rules={[
                { required: true, message: 'Số lượng tồn kho không được để trống.' },
                { type: 'integer', min: 0, message: 'Tồn kho phải là số nguyên không âm.' },
                { type: 'integer', max: 2147483647, message: 'Tồn kho vượt giới hạn.' },
              ]}
            >
              <InputNumber<number>
                className={styles.fullWidth}
                min={0}
                max={2147483647}
                placeholder="Ví dụ: 50"
                formatter={(value) => `${value}`.replace(/\B(?=(\d{3})+(?!\d))/g, '.')}
                parser={(value) => (value ? Number(value.replace(/\./g, '')) : (NaN as unknown as number))}
              />
            </Form.Item>
          </div>

          <div className={styles.imageUpload}>
            <div className={styles.imagePreviewWrapper}>
              {preview || current?.imageUrl ? (
                <Image
                  width={52}
                  height={52}
                  className={styles.imagePreview}
                  src={preview || current?.imageUrl || undefined}
                  alt="Ảnh sản phẩm"
                  preview={{ mask: 'Xem' }}
                />
              ) : (
                <PictureOutlined className={styles.noPhotoIcon} />
              )}
            </div>
            <div>
              <Tooltip title="JPEG/PNG tối đa 5 MB, 25 triệu pixel.">
                <Button
                  icon={<UploadOutlined />}
                  disabled={busy}
                  onClick={() => document.getElementById('owner-product-image')?.click()}
                >
                  {file ? 'Đổi ảnh khác' : current?.imageUrl ? 'Thay ảnh mới' : 'Chọn ảnh JPEG/PNG'}
                </Button>
              </Tooltip>
              <input
                className={styles.fileHidden}
                id="owner-product-image"
                type="file"
                accept="image/jpeg,image/png"
                disabled={busy}
                onChange={(event) => void choose(event.target.files?.[0])}
              />
              {file && (
                <Button
                  danger
                  disabled={busy}
                  className={styles.cancelFileBtn}
                  onClick={() => {
                    setFile(undefined);
                    setPreview(undefined);
                  }}
                >
                  Bỏ ảnh
                </Button>
              )}
            </div>
          </div>
          {imageError && <Alert className={styles.notice} type="error" showIcon message={imageError} />}
          <div className={styles.modalFooter}>
            {current ? (
              <Button icon={<HistoryOutlined />} onClick={() => setHistoryOpen(true)}>
                Xem lịch sử chỉnh sửa
              </Button>
            ) : (
              <span />
            )}
            <div className={styles.modalFooterRight}>
              <Button disabled={busy} onClick={close}>
                Đóng
              </Button>
              <Button type="primary" htmlType="submit" loading={busy} disabled={Boolean(imageError)}>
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
