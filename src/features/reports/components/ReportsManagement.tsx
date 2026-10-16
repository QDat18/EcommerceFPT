'use client';

import { useState } from 'react';
import {
  AlertOutlined,
  DollarCircleOutlined,
  FieldTimeOutlined,
  FilePdfOutlined,
  FireOutlined,
  LineChartOutlined,
  PieChartOutlined,
  ShoppingOutlined,
  SyncOutlined,
  WarningOutlined,
} from '@ant-design/icons';
import { App, Button, Empty, Spin } from 'antd';
import Link from 'next/link';
import { useAdminDashboard, useDashboardReport } from '../hooks';
import { OrderStatusDonutChart } from './OrderStatusDonutChart';
import { ReportExportModal } from './ReportExportForm';
import { RevenueTrendChart } from './RevenueTrendChart';
import { TopProductsBarChart } from './TopProductsBarChart';
import styles from './ReportsManagement.module.scss';

export function ReportsManagement() {
  const { message } = App.useApp();
  const [exportModalOpen, setExportModalOpen] = useState<boolean>(false);

  const dashboardReportQuery = useDashboardReport();
  const adminDashboardQuery = useAdminDashboard();

  const isFetching = dashboardReportQuery.isFetching || adminDashboardQuery.isFetching;

  // Dữ liệu từ API /api/reports/dashboard
  const reportData = dashboardReportQuery.data;

  // Dữ liệu từ API /api/admin/dashboard
  const adminData = adminDashboardQuery.data;

  // Làm mới toàn bộ dữ liệu
  const handleRefresh = async () => {
    await Promise.all([dashboardReportQuery.refetch(), adminDashboardQuery.refetch()]);
    void message.success('Đã cập nhật dữ liệu báo cáo và biểu đồ mới nhất');
  };

  // Định dạng tiền tệ VND
  const formatVND = (amount?: number | null) => {
    if (amount == null) return '0 đ';
    return new Intl.NumberFormat('vi-VN', {
      style: 'currency',
      currency: 'VND',
      maximumFractionDigits: 0,
    }).format(amount);
  };

  const lowStockList = reportData?.lowStockProducts ?? adminData?.lowStockProducts ?? [];

  return (
    <div className={styles.container}>
      {/* Header */}
      <div className={styles.header}>
        <div className={styles.headerInfo}>
          <div className={styles.titleRow}>
            <h1 className={styles.title}>Trung tâm Báo cáo & Phân tích Doanh thu</h1>
            <span className={styles.badgeP2}>C4 · P2</span>
          </div>
          <p className={styles.subtitle}>
            Tổng hợp dữ liệu doanh thu, phân bổ đơn hàng, xu hướng bán lẻ và xuất file báo cáo định kỳ
            chuẩn JasperReports (PDF/Excel) phục vụ kiểm toán tài chính.
          </p>
        </div>

        <div className={styles.headerActions}>
          <Button
            icon={<SyncOutlined spin={isFetching} />}
            onClick={handleRefresh}
            className={styles.refreshBtn}
          >
            Làm mới số liệu
          </Button>

          <Button
            type="primary"
            icon={<FilePdfOutlined />}
            onClick={() => setExportModalOpen(true)}
            className={styles.exportTriggerBtn}
          >
            Xuất báo cáo doanh thu
          </Button>
        </div>
      </div>

      {/* KPI Summary Cards */}
      <div className={styles.kpiGrid}>
        {/* Tổng doanh thu */}
        <div className={styles.kpiCard}>
          <div className={`${styles.kpiIconBox} ${styles.blueIcon}`}>
            <DollarCircleOutlined />
          </div>
          <div className={styles.kpiMeta}>
            <span className={styles.kpiLabel}>Tổng doanh thu tích lũy</span>
            <span className={styles.kpiValue}>{formatVND(reportData?.totalRevenue)}</span>
            <span className={styles.kpiSub}>Đơn hoàn tất toàn hệ thống</span>
          </div>
        </div>

        {/* Doanh thu hôm nay */}
        <div className={styles.kpiCard}>
          <div className={`${styles.kpiIconBox} ${styles.emeraldIcon}`}>
            <FireOutlined />
          </div>
          <div className={styles.kpiMeta}>
            <span className={styles.kpiLabel}>Doanh thu hôm nay</span>
            <span className={styles.kpiValue}>{formatVND(adminData?.revenueToday)}</span>
            <span className={styles.kpiSub}>Cập nhật theo ngày thực tế</span>
          </div>
        </div>

        {/* Tổng đơn hàng */}
        <div className={styles.kpiCard}>
          <div className={`${styles.kpiIconBox} ${styles.purpleIcon}`}>
            <ShoppingOutlined />
          </div>
          <div className={styles.kpiMeta}>
            <span className={styles.kpiLabel}>Tổng đơn hàng ghi nhận</span>
            <span className={styles.kpiValue}>{reportData?.totalOrders ?? 0}</span>
            <span className={styles.kpiSub}>Bao gồm mọi trạng thái</span>
          </div>
        </div>

        {/* Đơn chờ duyệt / xử lý */}
        <div className={styles.kpiCard}>
          <div className={`${styles.kpiIconBox} ${styles.amberIcon}`}>
            <FieldTimeOutlined />
          </div>
          <div className={styles.kpiMeta}>
            <span className={styles.kpiLabel}>Đơn chờ duyệt (PENDING)</span>
            <span className={styles.kpiValue}>{reportData?.pendingOrders ?? 0}</span>
            <span className={styles.kpiSub}>Cần Admin / PO phê duyệt</span>
          </div>
        </div>
      </div>

      {/* Grid biểu đồ chính (Doanh thu & Cơ cấu trạng thái đơn) */}
      <div className={styles.chartsSection}>
        {/* Biểu đồ xu hướng doanh thu theo ngày */}
        <div className={styles.cardPanel}>
          <div className={styles.panelHeader}>
            <div className={styles.panelTitle}>
              <LineChartOutlined />
              <span>Xu hướng Doanh thu (7 ngày gần nhất)</span>
            </div>
            <span className={styles.panelBadge}>Đơn vị: VND</span>
          </div>

          {dashboardReportQuery.isLoading ? (
            <Spin description="Đang tải dữ liệu biểu đồ doanh thu..." />
          ) : (
            <RevenueTrendChart data={reportData?.dailyRevenue ?? []} />
          )}
        </div>

        {/* Biểu đồ cơ cấu trạng thái đơn hàng */}
        <div className={styles.cardPanel}>
          <div className={styles.panelHeader}>
            <div className={styles.panelTitle}>
              <PieChartOutlined />
              <span>Phân bổ Trạng thái Đơn hàng</span>
            </div>
            <span className={styles.panelBadge}>Tỷ lệ %</span>
          </div>

          {adminDashboardQuery.isLoading ? (
            <Spin description="Đang tải dữ liệu trạng thái đơn..." />
          ) : (
            <OrderStatusDonutChart orderCountByStatus={adminData?.orderCountByStatus} />
          )}
        </div>
      </div>

      {/* Grid phụ: Top 5 sản phẩm bán chạy & Cảnh báo tồn kho thấp */}
      <div className={styles.secondarySection}>
        {/* Top 5 sản phẩm bán chạy */}
        <div className={styles.cardPanel}>
          <div className={styles.panelHeader}>
            <div className={styles.panelTitle}>
              <FireOutlined />
              <span>Top 5 Sản phẩm Bán chạy trong ngày</span>
            </div>
            <span className={styles.panelBadge}>Theo số lượng</span>
          </div>

          {adminDashboardQuery.isLoading ? (
            <Spin description="Đang tải danh sách sản phẩm bán chạy..." />
          ) : (
            <TopProductsBarChart products={adminData?.top5Products ?? []} />
          )}
        </div>

        {/* Cảnh báo tồn kho thấp (Stock <= 5) */}
        <div className={styles.cardPanel}>
          <div className={styles.panelHeader}>
            <div className={styles.panelTitle}>
              <WarningOutlined />
              <span>Cảnh báo Tồn kho thấp (&le; 5 cái)</span>
            </div>
            <span className={styles.panelBadge}>Cần nhập hàng</span>
          </div>

          {dashboardReportQuery.isLoading ? (
            <Spin description="Đang kiểm tra tồn kho sản phẩm..." />
          ) : lowStockList.length > 0 ? (
            <table className={styles.lowStockTable}>
              <thead>
                <tr>
                  <th>Mã SP</th>
                  <th>Tên sản phẩm</th>
                  <th>Số lượng</th>
                  <th>Mức cảnh báo</th>
                </tr>
              </thead>
              <tbody>
                {lowStockList.map((product) => {
                  const isCritical = product.stock <= 1;
                  return (
                    <tr key={product.id}>
                      <td>#{product.id}</td>
                      <td>
                        <Link href={`/products/${product.id}`} className={styles.topName}>
                          {product.name}
                        </Link>
                      </td>
                      <td>
                        <strong>{product.stock}</strong> cái
                      </td>
                      <td>
                        <span
                          className={
                            isCritical ? styles.stockBadgeCritical : styles.stockBadgeWarning
                          }
                        >
                          <AlertOutlined /> {isCritical ? 'Khẩn cấp' : 'Sắp hết'}
                        </span>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          ) : (
            <Empty description="Kho hàng đảm bảo an toàn, không có sản phẩm nào chạm ngưỡng tồn kho thấp." />
          )}
        </div>
      </div>

      {/* Box nổi xuất báo cáo doanh thu khi click nút ở Header */}
      <ReportExportModal
        open={exportModalOpen}
        onClose={() => setExportModalOpen(false)}
      />
    </div>
  );
}
