'use client';

import { useMemo, useState } from 'react';
import {
  Alert,
  App,
  Button,
  DatePicker,
  Form,
  InputNumber,
  Modal,
  Spin,
  Tooltip,
} from 'antd';
import {
  CalendarOutlined,
  CheckCircleFilled,
  ExclamationCircleFilled,
  EyeOutlined,
  FileDoneOutlined,
  FileExcelOutlined,
  FilePdfOutlined,
  InfoCircleOutlined,
} from '@ant-design/icons';
import dayjs, { type Dayjs } from 'dayjs';
import { useExportReport, useReportDefinition } from '../hooks';
import styles from './ReportsManagement.module.scss';

interface FormValues {
  dateRange: [Dayjs, Dayjs];
  customerId?: number;
  minAmount?: number;
}

interface ReportExportModalProps {
  open: boolean;
  onClose: () => void;
}

type ExportFormat = 'PDF' | 'XLSX';

export function ReportExportModal({ open, onClose }: ReportExportModalProps) {
  const { message } = App.useApp();
  const { data: definition, isLoading: isDefLoading } = useReportDefinition('RPT_REVENUE_DAILY');
  const exportMutation = useExportReport();

  const [form] = Form.useForm<FormValues>();
  const [selectedFormat, setSelectedFormat] = useState<ExportFormat>('PDF');
  const [activePreset, setActivePreset] = useState<string>('30d');
  const [dateDiffError, setDateDiffError] = useState<string | null>(null);
  const [currentDiffDays, setCurrentDiffDays] = useState<number>(30);
  const [previewPdfUrl, setPreviewPdfUrl] = useState<string | null>(null);
  const [isPreviewLoading, setIsPreviewLoading] = useState<boolean>(false);

  // Mặc định chọn 30 ngày gần nhất
  const defaultRange: [Dayjs, Dayjs] = useMemo(() => {
    return [dayjs().subtract(30, 'day'), dayjs()];
  }, []);

  // Lấy giá trị maxDays từ metadata param toDate
  const maxAllowedDays = useMemo(() => {
    if (!definition?.params) return 92;
    const toDateParam = definition.params.find((p) => p.name === 'toDate');
    return toDateParam?.maxDays ?? 92;
  }, [definition]);

  // Kiểm tra hợp lệ khoảng ngày (Task C4 · P2: Kiểm tra khoảng ngày tối đa 92 ngày)
  const validateDateRange = (dates: [Dayjs, Dayjs] | null) => {
    if (!dates || !dates[0] || !dates[1]) {
      setDateDiffError('Vui lòng chọn đầy đủ từ ngày và đến ngày.');
      setCurrentDiffDays(0);
      return false;
    }

    const [start, end] = dates;
    const diff = end.diff(start, 'day') + 1;
    setCurrentDiffDays(diff);

    if (diff <= 0) {
      setDateDiffError('Ngày kết thúc không được nhỏ hơn ngày bắt đầu.');
      return false;
    }

    if (diff > maxAllowedDays) {
      setDateDiffError(
        `Khoảng thời gian đã chọn là ${diff} ngày, vượt quá giới hạn tối đa cho phép (${maxAllowedDays} ngày).`
      );
      return false;
    }

    setDateDiffError(null);
    return true;
  };

  // Chọn nhanh khoảng ngày preset
  const handleApplyPreset = (daysBack: number, key: string) => {
    setActivePreset(key);
    const start = dayjs().subtract(daysBack, 'day');
    const end = dayjs();
    form.setFieldsValue({ dateRange: [start, end] });
    validateDateRange([start, end]);
  };

  const handleApplyThisMonth = () => {
    setActivePreset('thisMonth');
    const start = dayjs().startOf('month');
    const end = dayjs();
    form.setFieldsValue({ dateRange: [start, end] });
    validateDateRange([start, end]);
  };

  // Chuẩn bị payload xuất báo cáo
  const buildExportPayload = (values: FormValues, format: ExportFormat) => {
    const [start, end] = values.dateRange;
    const params: Record<string, unknown> = {
      fromDate: start.format('YYYY-MM-DD'),
      toDate: end.format('YYYY-MM-DD'),
    };

    if (values.customerId != null && values.customerId > 0) {
      params.customerId = values.customerId;
    }

    if (values.minAmount != null && values.minAmount > 0) {
      params.minAmount = values.minAmount;
    }

    return {
      code: definition?.code ?? 'RPT_REVENUE_DAILY',
      request: {
        format,
        params,
      },
    };
  };

  // Xử lý xuất file
  const handleExport = async (format: ExportFormat) => {
    try {
      const values = await form.validateFields();
      if (!validateDateRange(values.dateRange)) {
        return;
      }
      const payload = buildExportPayload(values, format);
      const result = await exportMutation.mutateAsync(payload);

      const url = window.URL.createObjectURL(result.blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = result.filename;
      document.body.appendChild(link);
      link.click();
      document.body.removeChild(link);
      window.URL.revokeObjectURL(url);

      void message.success(`Đã xuất và tải về báo cáo ${format}: ${result.filename}`);
    } catch (err: unknown) {
      if (err instanceof Error) {
        void message.error(err.message);
      }
    }
  };

  // Xử lý xem trước PDF
  const handlePreviewPdf = async () => {
    try {
      const values = await form.validateFields();
      if (!validateDateRange(values.dateRange)) {
        return;
      }
      setIsPreviewLoading(true);
      const payload = buildExportPayload(values, 'PDF');
      const result = await exportMutation.mutateAsync(payload);
      const url = window.URL.createObjectURL(result.blob);
      setPreviewPdfUrl(url);
    } catch (err: unknown) {
      if (err instanceof Error) {
        void message.error(err.message);
      }
    } finally {
      setIsPreviewLoading(false);
    }
  };

  const isRangeValid = !dateDiffError && currentDiffDays > 0;

  return (
    <>
      <Modal
        open={open}
        onCancel={onClose}
        width={740}
        destroyOnClose
        footer={null}
        title={null}
      >
        <div className={styles.modalContainer}>
          {/* Header cao cấp bên trong Modal */}
          <div className={styles.modalHeaderRow}>
            <div className={styles.modalIconCircle}>
              <FileDoneOutlined />
            </div>
            <div className={styles.modalHeaderText}>
              <h2 className={styles.modalTitleText}>
                <span>Xuất Báo cáo Doanh thu</span>
                <span className={styles.modalCodeBadge}>
                  {definition?.code ?? 'RPT_REVENUE_DAILY'} · P2
                </span>
              </h2>
              <p className={styles.modalSubText}>
                {definition?.name ?? 'Báo cáo doanh thu theo ngày'}. Trích xuất số liệu doanh thu
                chuẩn định dạng JasperReports (PDF/Excel) phục vụ kế toán & quản trị.
              </p>
            </div>
          </div>

          {isDefLoading ? (
            <Spin description="Đang tải cấu hình metadata báo cáo..." />
          ) : (
            <Form
              form={form}
              layout="vertical"
              initialValues={{
                dateRange: defaultRange,
              }}
              onValuesChange={(_, all) => {
                if (all.dateRange) {
                  setActivePreset('');
                  validateDateRange(all.dateRange);
                }
              }}
            >
              {/* Thẻ Chọn Định Dạng Xuất tương tác */}
              <div className={styles.formatGrid}>
                {/* Thẻ chọn PDF */}
                <div
                  className={`${styles.formatCard} ${
                    selectedFormat === 'PDF' ? styles.formatPdfActive : ''
                  }`}
                  onClick={() => setSelectedFormat('PDF')}
                >
                  <div className={`${styles.formatIconWrap} ${styles.pdfIconBox}`}>
                    <FilePdfOutlined />
                  </div>
                  <div className={styles.formatDetails}>
                    <span className={styles.formatHeading}>Tài liệu PDF (In ấn)</span>
                    <span className={styles.formatDesc}>
                      Mẫu in ấn chuẩn JasperReports A4, có bố cục và chữ ký xác thực.
                    </span>
                  </div>
                  {selectedFormat === 'PDF' && (
                    <div className={`${styles.formatCheckBadge} ${styles.pdfCheck}`}>
                      <CheckCircleFilled />
                    </div>
                  )}
                </div>

                {/* Thẻ chọn Excel */}
                <div
                  className={`${styles.formatCard} ${
                    selectedFormat === 'XLSX' ? styles.formatXlsxActive : ''
                  }`}
                  onClick={() => setSelectedFormat('XLSX')}
                >
                  <div className={`${styles.formatIconWrap} ${styles.xlsxIconBox}`}>
                    <FileExcelOutlined />
                  </div>
                  <div className={styles.formatDetails}>
                    <span className={styles.formatHeading}>Bảng tính Excel (.xlsx)</span>
                    <span className={styles.formatDesc}>
                      Dữ liệu số liệu phân tích dạng bảng, dễ dàng tính toán và lập biểu đồ.
                    </span>
                  </div>
                  {selectedFormat === 'XLSX' && (
                    <div className={`${styles.formatCheckBadge} ${styles.xlsxCheck}`}>
                      <CheckCircleFilled />
                    </div>
                  )}
                </div>
              </div>

              {/* Ràng buộc thông báo lỗi khoảng ngày nếu vi phạm */}
              {dateDiffError && (
                <Alert
                  type="error"
                  showIcon
                  message="Khoảng ngày không hợp lệ"
                  description={dateDiffError}
                />
              )}

              {/* Khối Chọn Khoảng Thời Gian */}
              <div className={styles.timeSectionCard}>
                <div className={styles.timeHeaderRow}>
                  <div className={styles.timeTitle}>
                    <CalendarOutlined />
                    <span>Khoảng thời gian báo cáo</span>
                  </div>

                  <span
                    className={`${styles.rangeStatusBadge} ${
                      isRangeValid ? styles.statusValid : styles.statusInvalid
                    }`}
                  >
                    {isRangeValid ? (
                      <>
                        <CheckCircleFilled />
                        <span>Đã chọn: {currentDiffDays} ngày (Hợp lệ, &le; {maxAllowedDays} ngày)</span>
                      </>
                    ) : (
                      <>
                        <ExclamationCircleFilled />
                        <span>{dateDiffError ?? 'Chưa chọn ngày hợp lệ'}</span>
                      </>
                    )}
                  </span>
                </div>

                {/* Nút chọn nhanh khoảng ngày dạng chip */}
                <div className={styles.presetChipsRow}>
                  <span className={styles.modalSubText}>Khoảng ngày nhanh:</span>
                  <button
                    type="button"
                    className={`${styles.presetChip} ${
                      activePreset === '7d' ? styles.chipActive : ''
                    }`}
                    onClick={() => handleApplyPreset(7, '7d')}
                  >
                    7 ngày qua
                  </button>
                  <button
                    type="button"
                    className={`${styles.presetChip} ${
                      activePreset === '14d' ? styles.chipActive : ''
                    }`}
                    onClick={() => handleApplyPreset(14, '14d')}
                  >
                    14 ngày qua
                  </button>
                  <button
                    type="button"
                    className={`${styles.presetChip} ${
                      activePreset === '30d' ? styles.chipActive : ''
                    }`}
                    onClick={() => handleApplyPreset(30, '30d')}
                  >
                    30 ngày qua
                  </button>
                  <button
                    type="button"
                    className={`${styles.presetChip} ${
                      activePreset === 'thisMonth' ? styles.chipActive : ''
                    }`}
                    onClick={handleApplyThisMonth}
                  >
                    Tháng này
                  </button>
                  <button
                    type="button"
                    className={`${styles.presetChip} ${
                      activePreset === '90d' ? styles.chipActive : ''
                    }`}
                    onClick={() => handleApplyPreset(90, '90d')}
                  >
                    90 ngày
                  </button>
                </div>

                {/* DatePicker RangePicker */}
                <Form.Item
                  name="dateRange"
                  rules={[{ required: true, message: 'Vui lòng chọn khoảng ngày xuất báo cáo' }]}
                >
                  <DatePicker.RangePicker
                    size="large"
                    format="YYYY-MM-DD"
                    disabledDate={(current) => current && current > dayjs().endOf('day')}
                  />
                </Form.Item>
              </div>

              {/* Khối Tham Số Lọc Nâng Cao */}
              <div className={styles.advancedSection}>
                <Form.Item
                  name="customerId"
                  label="Mã khách hàng (ID Khách hàng)"
                  tooltip="Bỏ trống nếu muốn xuất báo cáo toàn bộ khách hàng"
                >
                  <InputNumber
                    placeholder="ví dụ: 1, 2... (Tùy chọn)"
                    min={1}
                    size="middle"
                  />
                </Form.Item>

                <Form.Item
                  name="minAmount"
                  label="Doanh thu đơn tối thiểu (VND)"
                  tooltip="Lọc chỉ lấy các đơn hàng có giá trị bằng hoặc lớn hơn số tiền này"
                >
                  <InputNumber
                    placeholder="ví dụ: 100,000 đ (Tùy chọn)"
                    min={0}
                    step={50000}
                    size="middle"
                    formatter={(value) => `${value}`.replace(/\B(?=(\d{3})+(?!\d))/g, ',')}
                  />
                </Form.Item>
              </div>

              {/* Modal Footer Hành Động */}
              <div className={styles.modalFooter}>
                <div className={styles.footerLeftNotice}>
                  <InfoCircleOutlined />
                  <span>Dữ liệu được truy vấn và kết xuất tức thì từ máy chủ</span>
                </div>

                <div className={styles.footerButtons}>
                  <Button onClick={onClose} className={styles.actionCloseBtn}>
                    Đóng
                  </Button>

                  {selectedFormat === 'PDF' && (
                    <Tooltip title="Xem trước tài liệu PDF trong trình duyệt">
                      <Button
                        icon={<EyeOutlined />}
                        loading={isPreviewLoading}
                        onClick={handlePreviewPdf}
                        className={styles.actionPreviewBtn}
                      >
                        Xem trước
                      </Button>
                    </Tooltip>
                  )}

                  {selectedFormat === 'PDF' ? (
                    <Button
                      type="primary"
                      icon={<FilePdfOutlined />}
                      loading={
                        exportMutation.isPending &&
                        exportMutation.variables?.request.format === 'PDF'
                      }
                      disabled={Boolean(dateDiffError)}
                      onClick={() => handleExport('PDF')}
                      className={styles.actionExportPdfBtn}
                    >
                      Tải về báo cáo PDF
                    </Button>
                  ) : (
                    <Button
                      type="primary"
                      icon={<FileExcelOutlined />}
                      loading={
                        exportMutation.isPending &&
                        exportMutation.variables?.request.format === 'XLSX'
                      }
                      disabled={Boolean(dateDiffError)}
                      onClick={() => handleExport('XLSX')}
                      className={styles.actionExportXlsxBtn}
                    >
                      Tải về file Excel (XLSX)
                    </Button>
                  )}
                </div>
              </div>
            </Form>
          )}
        </div>
      </Modal>

      {/* Modal Xem trước file PDF */}
      <Modal
        title={
          <div className={styles.panelTitle}>
            <FilePdfOutlined />
            <span>Xem trước Báo cáo Doanh thu (PDF)</span>
          </div>
        }
        open={Boolean(previewPdfUrl)}
        onCancel={() => {
          if (previewPdfUrl) {
            window.URL.revokeObjectURL(previewPdfUrl);
          }
          setPreviewPdfUrl(null);
        }}
        width={920}
        footer={[
          <Button
            key="close"
            onClick={() => {
              if (previewPdfUrl) {
                window.URL.revokeObjectURL(previewPdfUrl);
              }
              setPreviewPdfUrl(null);
            }}
          >
            Đóng
          </Button>,
          <Button
            key="download"
            type="primary"
            icon={<FilePdfOutlined />}
            onClick={() => handleExport('PDF')}
            className={styles.actionExportPdfBtn}
          >
            Tải về máy
          </Button>,
        ]}
      >
        {previewPdfUrl && (
          <iframe
            src={previewPdfUrl}
            title="Xem trước Báo cáo PDF"
            width="100%"
            height="560"
          />
        )}
      </Modal>
    </>
  );
}
