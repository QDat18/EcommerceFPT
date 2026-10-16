'use client';

import { useMemo, useState } from 'react';
import styles from './ReportsManagement.module.scss';

const STATUS_CONFIG: Record<string, { label: string; color: string }> = {
  COMPLETED: { label: 'Hoàn tất', color: '#06b6d4' },
  CONFIRMED: { label: 'Đã xác nhận', color: '#3b82f6' },
  PAID: { label: 'Đã thanh toán', color: '#10b981' },
  AWAITING_PAYMENT: { label: 'Chờ thanh toán', color: '#f59e0b' },
  PENDING: { label: 'Chờ duyệt', color: '#8b5cf6' },
  CANCELLED: { label: 'Đã hủy', color: '#ef4444' },
};

interface OrderStatusDonutChartProps {
  orderCountByStatus?: Record<string, number>;
}

export function OrderStatusDonutChart({ orderCountByStatus = {} }: OrderStatusDonutChartProps) {
  const [hoveredStatus, setHoveredStatus] = useState<string | null>(null);

  // Tính tổng số đơn hàng
  const totalOrders = useMemo(() => {
    return Object.values(orderCountByStatus).reduce((sum, count) => sum + count, 0);
  }, [orderCountByStatus]);

  // Thông số hình học Donut SVG
  const center = 95;
  const radius = 68;
  const strokeWidth = 16;
  const circumference = 2 * Math.PI * radius; // ~427.25

  // Tính toán các lát cắt donut
  const slices = useMemo(() => {
    let accumulatedLength = 0;
    const statuses = Object.keys(STATUS_CONFIG);

    return statuses.map((status) => {
      const count = orderCountByStatus[status] ?? 0;
      const ratio = totalOrders > 0 ? count / totalOrders : 0;
      const strokeDash = ratio * circumference;
      const strokeOffset = -accumulatedLength;
      accumulatedLength += strokeDash;

      return {
        status,
        count,
        ratio,
        percent: (ratio * 100).toFixed(1),
        strokeDash,
        strokeOffset,
        color: STATUS_CONFIG[status].color,
        label: STATUS_CONFIG[status].label,
      };
    });
  }, [orderCountByStatus, totalOrders, circumference]);

  const activeHoverData = hoveredStatus
    ? slices.find((s) => s.status === hoveredStatus)
    : null;

  return (
    <div className={styles.donutRow}>
      {/* Cột biểu đồ Donut SVG */}
      <div className={styles.donutSvgBox}>
        <svg viewBox="0 0 190 190" className={styles.donutSvg}>
          {/* Vòng nền mờ */}
          <circle
            cx={center}
            cy={center}
            r={radius}
            className={styles.donutBg}
            strokeWidth={strokeWidth}
          />

          {/* Các lát cắt (xoay -90 độ để bắt đầu từ đỉnh 12h) */}
          <g transform={`rotate(-90 ${center} ${center})`}>
            {totalOrders > 0 &&
              slices.map((slice) => {
                if (slice.count <= 0) return null;
                const isHovered = hoveredStatus === slice.status;
                const isDimmed = hoveredStatus && hoveredStatus !== slice.status;

                return (
                  <circle
                    key={slice.status}
                    cx={center}
                    cy={center}
                    r={radius}
                    className={styles.donutSlice}
                    stroke={slice.color}
                    strokeWidth={isHovered ? strokeWidth + 4 : strokeWidth}
                    strokeDasharray={`${slice.strokeDash} ${circumference}`}
                    strokeDashoffset={slice.strokeOffset}
                    opacity={isDimmed ? 0.35 : 1}
                    onMouseEnter={() => setHoveredStatus(slice.status)}
                    onMouseLeave={() => setHoveredStatus(null)}
                  />
                );
              })}
          </g>

          {/* Nội dung ở tâm vòng tròn */}
          {activeHoverData ? (
            <g pointerEvents="none">
              <text
                x={center}
                y={center - 14}
                textAnchor="middle"
                dominantBaseline="central"
                className={styles.donutTotalText}
                fill={activeHoverData.color}
              >
                {activeHoverData.count}
              </text>
              <text
                x={center}
                y={center + 6}
                textAnchor="middle"
                dominantBaseline="central"
                className={styles.donutLabelText}
                fill="#475569"
              >
                {activeHoverData.label.toUpperCase()}
              </text>
              <text
                x={center}
                y={center + 24}
                textAnchor="middle"
                dominantBaseline="central"
                className={styles.donutSubText}
                fill={activeHoverData.color}
              >
                {activeHoverData.percent}%
              </text>
            </g>
          ) : (
            <g pointerEvents="none">
              <text
                x={center}
                y={center - 8}
                textAnchor="middle"
                dominantBaseline="central"
                className={styles.donutTotalText}
              >
                {totalOrders}
              </text>
              <text
                x={center}
                y={center + 14}
                textAnchor="middle"
                dominantBaseline="central"
                className={styles.donutLabelText}
              >
                TỔNG ĐƠN HÀNG
              </text>
            </g>
          )}
        </svg>
      </div>

      {/* Cột chú giải (Legend) */}
      <div className={styles.legendList}>
        {slices.map((slice) => {
          return (
            <div
              key={slice.status}
              className={styles.legendItem}
              onMouseEnter={() => setHoveredStatus(slice.status)}
              onMouseLeave={() => setHoveredStatus(null)}
            >
              <div className={styles.legendDotLabel}>
                {/* SVG rect thay cho inline style background */}
                <svg width="10" height="10" className={styles.legendDot}>
                  <rect width="10" height="10" rx="3" fill={slice.color} />
                </svg>
                <span>{slice.label}</span>
              </div>
              <span className={styles.legendCount}>
                {slice.count} ({slice.percent}%)
              </span>
            </div>
          );
        })}
      </div>
    </div>
  );
}
