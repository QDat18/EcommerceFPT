'use client';

import { useMemo, useState } from 'react';
import {
  Alert,
  App,
  DatePicker,
  Form,
  Input,
  InputNumber,
  Modal,
  Radio,
  Switch,
} from 'antd';
import {
  GiftOutlined,
  PercentageOutlined,
  TagOutlined,
} from '@ant-design/icons';
import dayjs, { type Dayjs } from 'dayjs';
import { ApiError } from '@/lib/api-error';
import type { Voucher, VoucherPayload } from '../types';
import { useCreateVoucher, useUpdateVoucher } from '../hooks';
import styles from './Vouchers.module.scss';

interface VoucherEditorModalProps {
  open: boolean;
  voucher: Voucher | null;
  onClose: () => void;
}

type DiscountType = 'AMOUNT' | 'PERCENTAGE';

interface FormValues {
  code: string;
  discountType: DiscountType;
  discountAmount?: number | null;
  discountPercentage?: number | null;
  maxUsage: number;
  validFrom?: Dayjs | null;
  validTo?: Dayjs | null;
  isActive: boolean;
}

export function VoucherEditorModal({
  open,
  voucher,
  onClose,
}: VoucherEditorModalProps) {
  const { message } = App.useApp();
  const [form] = Form.useForm<FormValues>();
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const isEditing = Boolean(voucher);
  const createMutation = useCreateVoucher();
  const updateMutation = useUpdateVoucher();
  const isSubmitting = createMutation.isPending || updateMutation.isPending;

  const initialValues: FormValues = useMemo(() => {
    if (!voucher) {
      return {
        code: '',
        discountType: 'AMOUNT',
        discountAmount: 50000,
        discountPercentage: 10,
        maxUsage: 100,
        validFrom: null,
        validTo: null,
        isActive: true,
      };
    }

    const hasPercent =
      voucher.discountPercentage != null &&
      Number(voucher.discountPercentage) > 0 &&
      (!voucher.discountAmount || Number(voucher.discountAmount) <= 0);

    return {
      code: voucher.code,
      discountType: hasPercent ? 'PERCENTAGE' : 'AMOUNT',
      discountAmount:
        voucher.discountAmount != null && Number(voucher.discountAmount) > 0
          ? Number(voucher.discountAmount)
          : 50000,
      discountPercentage:
        voucher.discountPercentage != null && Number(voucher.discountPercentage) > 0
          ? Number(voucher.discountPercentage)
          : 10,
      maxUsage: voucher.maxUsage ?? 100,
      validFrom: voucher.validFrom ? dayjs(voucher.validFrom) : null,
      validTo: voucher.validTo ? dayjs(voucher.validTo) : null,
      isActive: voucher.isActive ?? true,
    };
  }, [voucher]);

  const discountType = Form.useWatch('discountType', form) ?? initialValues.discountType;

  const handleSubmit = async () => {
    try {
      const values = await form.validateFields();
      setErrorMessage(null);

      const code = values.code.trim().toUpperCase();

      if (values.validFrom && values.validTo && values.validTo.isBefore(values.validFrom)) {
        setErrorMessage('Thời gian kết thúc phải sau thời gian bắt đầu.');
        return;
      }

      const validFrom = values.validFrom
        ? values.validFrom.format('YYYY-MM-DDTHH:mm:ss')
        : null;
      const validTo = values.validTo
        ? values.validTo.format('YYYY-MM-DDTHH:mm:ss')
        : null;

      const payload: VoucherPayload = {
        code,
        discountAmount:
          discountType === 'AMOUNT' ? Number(values.discountAmount ?? 0) : 0,
        discountPercentage:
          discountType === 'PERCENTAGE' ? Number(values.discountPercentage ?? 0) : 0,
        maxUsage: values.maxUsage ?? 100,
        validFrom,
        validTo,
        isActive: values.isActive ?? true,
      };

      if (isEditing && voucher) {
        await updateMutation.mutateAsync({
          id: voucher.id,
          payload,
        });
        message.success(`Đã cập nhật voucher ${code} thành công`);
      } else {
        await createMutation.mutateAsync(payload);
        message.success(`Đã tạo voucher ${code} thành công`);
      }

      onClose();
    } catch (err: unknown) {
      if (err instanceof ApiError) {
        if (err.code === 'VOUCHER_CODE_EXISTS') {
          setErrorMessage('Mã voucher này đã tồn tại trong hệ thống. Vui lòng chọn mã khác.');
        } else if (err.code === 'CONCURRENT_MODIFICATION') {
          setErrorMessage('Voucher vừa được cập nhật bởi một phiên khác. Vui lòng tải lại trang.');
        } else {
          setErrorMessage(err.message || 'Có lỗi xảy ra khi lưu voucher.');
        }
      } else if (err && typeof err === 'object' && 'errorFields' in err) {
        // Ant Design validation error
      } else {
        setErrorMessage('Không thể kết nối đến máy chủ. Vui lòng thử lại.');
      }
    }
  };

  return (
    <Modal
      open={open}
      centered
      title={
        <div className={styles.modalTitle}>
          <TagOutlined className={styles.modalIcon} />
          <span>{isEditing ? `Chỉnh sửa voucher #${voucher?.code}` : 'Tạo mã voucher mới'}</span>
        </div>
      }
      okText={isEditing ? 'Lưu thay đổi' : 'Tạo voucher'}
      cancelText="Hủy bỏ"
      confirmLoading={isSubmitting}
      onOk={handleSubmit}
      onCancel={onClose}
      destroyOnClose
      width={600}
    >
      <div className={styles.modalScrollBody}>
        {errorMessage && (
          <Alert
            type="error"
            showIcon
            className={styles.modalAlert}
            message={errorMessage}
          />
        )}

        <Form
          form={form}
          layout="vertical"
          requiredMark={false}
          initialValues={initialValues}
        >
          <Form.Item
            name="code"
            label="Mã voucher"
            normalize={(val: string) => (val ? val.toUpperCase().replace(/\s+/g, '') : '')}
            rules={[
              { required: true, message: 'Vui lòng nhập mã voucher.' },
              {
                pattern: /^[A-Z0-9_-]{2,50}$/,
                message: 'Mã từ 2 đến 50 ký tự, chỉ gồm chữ, số, gạch ngang và gạch dưới.',
              },
            ]}
            extra="Mã sẽ tự động viết hoa (ví dụ: WELCOME10, GIAM50K, FREESHIP)."
          >
            <Input placeholder="Nhập mã voucher (VD: SUMMER2026)" maxLength={50} />
          </Form.Item>

          <Form.Item name="discountType" label="Hình thức giảm giá">
            <Radio.Group buttonStyle="solid" className={styles.discountTypeGroup}>
              <Radio.Button value="AMOUNT">
                <GiftOutlined className={styles.radioIcon} />
                Giảm số tiền cố định (₫)
              </Radio.Button>
              <Radio.Button value="PERCENTAGE">
                <PercentageOutlined className={styles.radioIcon} />
                Giảm theo phần trăm (%)
              </Radio.Button>
            </Radio.Group>
          </Form.Item>

          <div className={styles.twoColGrid}>
            {discountType === 'AMOUNT' ? (
              <Form.Item
                name="discountAmount"
                label="Số tiền giảm (VND)"
                rules={[
                  { required: true, message: 'Vui lòng nhập số tiền giảm.' },
                  {
                    type: 'number',
                    min: 1000,
                    message: 'Số tiền giảm tối thiểu là 1.000 ₫.',
                  },
                ]}
              >
                <InputNumber<number>
                  className={styles.inputFull}
                  placeholder="50,000"
                  suffix="₫"
                  min={1000}
                  step={10000}
                  formatter={(value) =>
                    value ? `${value}`.replace(/\B(?=(\d{3})+(?!\d))/g, ',') : ''
                  }
                  parser={(value) => (value ? Number(value.replace(/\$\s?|(,*)/g, '')) : 0)}
                />
              </Form.Item>
            ) : (
              <Form.Item
                name="discountPercentage"
                label="Phần trăm giảm (%)"
                rules={[
                  { required: true, message: 'Vui lòng nhập phần trăm giảm.' },
                  {
                    type: 'number',
                    min: 1,
                    max: 100,
                    message: 'Phần trăm giảm từ 1% đến 100%.',
                  },
                ]}
              >
                <InputNumber<number>
                  className={styles.inputFull}
                  placeholder="10"
                  suffix="%"
                  min={1}
                  max={100}
                  step={1}
                />
              </Form.Item>
            )}

            <Form.Item
              name="maxUsage"
              label="Số lượt sử dụng tối đa"
              rules={[
                { required: true, message: 'Vui lòng nhập số lượt sử dụng.' },
                { type: 'number', min: 1, message: 'Tối thiểu 1 lượt.' },
              ]}
            >
              <InputNumber<number> className={styles.inputFull} min={1} placeholder="100" />
            </Form.Item>
          </div>

          <div className={styles.dateGrid}>
            <Form.Item
              name="validFrom"
              label="Bắt đầu từ"
              extra="Để trống để áp dụng ngay."
            >
              <DatePicker
                showTime
                format="DD/MM/YYYY HH:mm:ss"
                className={styles.inputFull}
                placeholder="Bắt đầu ngay"
              />
            </Form.Item>

            <Form.Item
              name="validTo"
              label="Kết thúc lúc"
              extra="Để trống nếu vô thời hạn."
            >
              <DatePicker
                showTime
                format="DD/MM/YYYY HH:mm:ss"
                className={styles.inputFull}
                placeholder="Vô thời hạn"
              />
            </Form.Item>
          </div>

          <Form.Item
            name="isActive"
            label="Trạng thái kích hoạt"
            valuePropName="checked"
            extra="Tắt để tạm ngừng áp dụng mã mà không cần xóa khỏi hệ thống."
          >
            <Switch checkedChildren="Đang kích hoạt" unCheckedChildren="Tạm khóa" />
          </Form.Item>
        </Form>
      </div>
    </Modal>
  );
}
