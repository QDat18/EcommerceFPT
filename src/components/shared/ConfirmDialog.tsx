'use client';
import type { ReactNode } from 'react';
import { Modal } from 'antd';
export function ConfirmDialog({ open, title, children, loading, onConfirm, onCancel }: {
  open: boolean; title: string; children: ReactNode; loading?: boolean;
  onConfirm: () => void; onCancel: () => void;
}) {
  return <Modal open={open} title={title} confirmLoading={loading} onOk={onConfirm} onCancel={onCancel}
    okText="Xác nhận" cancelText="Huỷ">{children}</Modal>;
}
