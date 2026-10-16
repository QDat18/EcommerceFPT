'use client';

import { useState } from 'react';
import { Alert, Button, Modal, Select } from 'antd';
import { DownloadOutlined, InboxOutlined, UploadOutlined } from '@ant-design/icons';
import { useImportOwnerProducts } from './hooks';
import type { OwnerCategory } from './api';
import { ErrorNotice } from '@/features/orders/components/PurchaseShared';
import styles from './Owner.module.scss';

export function OwnerProductImport({
  categories,
  close,
}: {
  categories: OwnerCategory[];
  close: () => void;
}) {
  const [categoryId, setCategoryId] = useState<number>();
  const [file, setFile] = useState<File>();
  const [error, setError] = useState<string>();
  const upload = useImportOwnerProducts();

  function template() {
    const url = URL.createObjectURL(
      new Blob(['name,price,stock,status\n'], {
        type: 'text/csv;charset=utf-8',
      })
    );
    const a = document.createElement('a');
    a.href = url;
    a.download = 'product-import-template.csv';
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }

  return (
    <Modal
      open
      title="Nhập sản phẩm từ file CSV"
      onCancel={() => {
        if (!upload.isPending) close();
      }}
      closable={!upload.isPending}
      keyboard={!upload.isPending}
      mask={{ closable: !upload.isPending }}
      width={560}
      centered
      footer={null}
    >
      <div className={styles.modalScrollBody}>
        <p className={styles.muted}>
          File CSV định dạng UTF-8, cột header bắt buộc:{' '}
          <code>name, price, stock, status</code>. Mỗi dòng hợp lệ sẽ tạo một sản phẩm mới trong
          danh mục được chọn.
        </p>

        <div className={styles.importSection}>
          <Button icon={<DownloadOutlined />} onClick={template}>
            Tải file CSV mẫu
          </Button>
        </div>

        <div className={styles.importSection}>
          <label htmlFor="owner-import-category" className={styles.formLabel}>
            Danh mục sản phẩm tiếp nhận
          </label>
          <Select
            id="owner-import-category"
            aria-label="Danh mục nhập CSV"
            className={styles.fullWidth}
            placeholder="Chọn danh mục áp dụng"
            value={categoryId}
            onChange={setCategoryId}
            disabled={upload.isPending}
            options={categories
              .filter((c) => c.status === 'ACTIVE')
              .map((c) => ({ value: c.id, label: c.name }))}
          />
        </div>

        <div className={styles.importSection}>
          <label htmlFor="owner-import-file" className={styles.formLabel}>
            File dữ liệu CSV (tối đa 50 MB)
          </label>

          <div
            className={styles.importDropzone}
            onClick={() => document.getElementById('owner-import-file')?.click()}
          >
            <InboxOutlined className={styles.importDropzoneIcon} />
            <p className={styles.importDropzoneText}>
              {file ? file.name : 'Nhấp để chọn file CSV từ máy tính'}
            </p>
            <span className={styles.importDropzoneHint}>
              {file ? `${(file.size / 1024).toFixed(1)} KB` : 'Hỗ trợ file .csv UTF-8'}
            </span>
          </div>

          <input
            id="owner-import-file"
            className={styles.fileHidden}
            type="file"
            accept=".csv,text/csv"
            disabled={upload.isPending}
            onChange={(event) => {
              const f = event.target.files?.[0];
              setError(undefined);
              setFile(undefined);
              upload.reset();
              if (!f) return;
              if (
                !f.name.toLowerCase().endsWith('.csv') ||
                f.size === 0 ||
                f.size > 50 * 1024 * 1024
              ) {
                setError('Vui lòng chọn file CSV có dữ liệu hợp lệ, dung lượng tối đa 50 MB.');
                return;
              }
              setFile(f);
            }}
          />
        </div>

        {error && <Alert type="error" showIcon className={styles.notice} message={error} />}
        <ErrorNotice error={upload.error} />
        {upload.error && (
          <Alert
            type="warning"
            showIcon
            className={styles.notice}
            message="Kiểm tra danh sách sản phẩm trước khi nhập lại nếu yêu cầu bị mất kết nối."
          />
        )}
        {upload.data && (
          <Alert
            type={upload.data.failed ? 'warning' : 'success'}
            showIcon
            className={styles.result}
            message="Đã xử lý file CSV thành công"
            description={`Tổng cộng ${upload.data.total} dòng · Thành công ${upload.data.success} sản phẩm · Bỏ qua ${upload.data.failed} dòng lỗi.`}
          />
        )}

        <div className={styles.modalFooter}>
          <Button disabled={upload.isPending} onClick={close}>
            Đóng
          </Button>
          <Button
            type="primary"
            icon={<UploadOutlined />}
            loading={upload.isPending}
            disabled={!categoryId || !file || Boolean(upload.data)}
            onClick={() => {
              if (categoryId && file) upload.mutate({ categoryId, file });
            }}
          >
            Bắt đầu nhập
          </Button>
        </div>
      </div>
    </Modal>
  );
}
