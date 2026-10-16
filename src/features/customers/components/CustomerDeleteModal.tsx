'use client';

import { App, Button, Modal } from 'antd';
import { ExclamationCircleOutlined } from '@ant-design/icons';
import { ApiError } from '@/lib/api-error';
import type { Customer } from '../types';
import { useDeleteCustomer } from '../hooks';
import styles from './Customers.module.scss';

interface CustomerDeleteModalProps {
  customer: Customer | null;
  open: boolean;
  close: () => void;
}

export function CustomerDeleteModal({
  customer,
  open,
  close,
}: CustomerDeleteModalProps) {
  const { message } = App.useApp();
  const deleteMutation = useDeleteCustomer();

  if (!customer) return null;

  const handleDelete = async () => {
    try {
      await deleteMutation.mutateAsync(customer.id);
      message.success(
        `Xử lý xóa khách hàng "${customer.name}" thành công (nếu có đơn hàng, trạng thái được chuyển sang Ngừng hoạt động).`
      );
      close();
    } catch (err: unknown) {
      if (err instanceof ApiError) {
        if (
          err.code === 'DATA_CONSTRAINT' ||
          err.message?.toLowerCase().includes('inactive') ||
          err.status === 409
        ) {
          message.warning(
            'Khách hàng này đã có đơn hàng và hiện tại đã ở trạng thái Ngừng hoạt động (INACTIVE), không thể xóa vĩnh viễn.'
          );
        } else {
          message.error(err.message || 'Không thể xóa khách hàng này.');
        }
      } else {
        message.error('Đã xảy ra lỗi khi thực hiện thao tác xóa.');
      }
    }
  };

  return (
    <Modal
      title="Xác nhận xóa khách hàng"
      open={open}
      onCancel={deleteMutation.isPending ? undefined : close}
      destroyOnClose
      width={500}
      footer={[
        <Button key="cancel" onClick={close} disabled={deleteMutation.isPending}>
          Hủy bỏ
        </Button>,
        <Button
          key="delete"
          type="primary"
          danger
          loading={deleteMutation.isPending}
          onClick={handleDelete}
        >
          Xác nhận xóa
        </Button>,
      ]}
    >
      <div className={styles.deleteDialog}>
        <ExclamationCircleOutlined className={styles.deleteIcon} />
        <div className={styles.deleteBody}>
          <h4>
            Bạn có chắc chắn muốn xóa khách hàng <strong>{customer.name}</strong>?
          </h4>
          <p>
            Mã KH: <strong>#{customer.id}</strong> · Email: <strong>{customer.email}</strong>
          </p>

          <div className={styles.deleteNotice}>
            <strong>Cơ chế bảo vệ dữ liệu:</strong>
            <ul>
              <li>
                Nếu khách hàng <strong>chưa từng có đơn hàng</strong>: Toàn bộ hồ sơ và tài khoản
                sẽ được xóa vĩnh viễn khỏi cơ sở dữ liệu.
              </li>
              <li>
                Nếu khách hàng <strong>đã từng phát sinh đơn hàng</strong>: Hệ thống sẽ tự động
                chuyển trạng thái sang <strong>Ngừng hoạt động (INACTIVE)</strong> để bảo toàn số
                liệu hóa đơn và chứng từ kế toán.
              </li>
            </ul>
          </div>
        </div>
      </div>
    </Modal>
  );
}
