'use client';
import { Tag } from 'antd';
import { STATUS_META, type OrderStatus } from '@/features/orders/status-rules';
export function StatusTag({ status }: { status: OrderStatus }) {
  const meta = STATUS_META[status];
  return <Tag color={meta?.color}>{meta?.label ?? 'Trạng thái khác'}</Tag>;
}
