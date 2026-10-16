'use client';

import { useState } from 'react';
import Link from 'next/link';
import { Tag } from 'antd';
import { ORDER_STATUSES, STATUS_META } from '@/features/orders/status-rules';
import styles from './DashboardCharts.module.scss';

const STATUS_HEX: Record<string, string> = {
  PENDING: '#eab308',         // Vàng
  AWAITING_PAYMENT: '#f97316',// Cam
  PAID: '#22c55e',            // Xanh lá
  CONFIRMED: '#3b82f6',       // Xanh dương
  COMPLETED: '#06b6d4',       // Xanh ngọc
  CANCELLED: '#ef4444',       // Đỏ
};

interface OrderStatusChartProps {
  orderCountByStatus: Record<string, number>;
  basePath: string;
}

export function OrderStatusChart({ orderCountByStatus, basePath }: OrderStatusChartProps) {
  const [hoveredStatus, setHoveredStatus] = useState<string | null>(null);

  const totalOrders = ORDER_STATUSES.reduce(
    (sum, status) => sum + (orderCountByStatus?.[status] ?? 0),
    0
  );

  // SVG Donut metrics with viewBox 200x200
  const center = 100;
  const radius = 70;
  const strokeWidth = 14;
  const circumference = 2 * Math.PI * radius; // ~439.82
  let accumulatedLength = 0;

  const activeSlices = ORDER_STATUSES.filter(
    (status) => (orderCountByStatus?.[status] ?? 0) > 0
  ).map((status) => {
    const count = orderCountByStatus?.[status] ?? 0;
    const ratio = totalOrders > 0 ? count / totalOrders : 0;
    const strokeDash = ratio * circumference;
    const strokeOffset = -accumulatedLength;
    accumulatedLength += strokeDash;
    return {
      status,
      count,
      ratio,
      percentage: (ratio * 100).toFixed(1),
      strokeDash,
      strokeOffset,
      color: STATUS_HEX[status] || '#94a3b8',
      label: STATUS_META[status]?.label ?? status,
    };
  });

  const activeHoverData = hoveredStatus
    ? {
        label: STATUS_META[hoveredStatus as keyof typeof STATUS_META]?.label ?? hoveredStatus,
        count: orderCountByStatus?.[hoveredStatus] ?? 0,
        percent: totalOrders > 0
          ? (((orderCountByStatus?.[hoveredStatus] ?? 0) / totalOrders) * 100).toFixed(1)
          : '0.0',
        color: STATUS_HEX[hoveredStatus] || '#0f172a',
      }
    : null;

  return (
    <div>
      <div className={styles.chartContainer}>
        {/* DONUT CHART SVG */}
        <div className={styles.donutCol}>
          <svg viewBox="0 0 200 200" className={styles.donutSvg}>
            {/* Background ring */}
            <circle
              cx={center}
              cy={center}
              r={radius}
              className={styles.donutBg}
              strokeWidth={strokeWidth}
            />

            {/* Slices group: Rotated -90deg natively around center */}
            <g transform={`rotate(-90 ${center} ${center})`}>
              {totalOrders > 0 &&
                activeSlices.map((slice) => (
                  <circle
                    key={slice.status}
                    cx={center}
                    cy={center}
                    r={radius}
                    className={styles.donutSlice}
                    stroke={slice.color}
                    strokeWidth={hoveredStatus === slice.status ? strokeWidth + 4 : strokeWidth}
                    strokeDasharray={`${slice.strokeDash} ${circumference}`}
                    strokeDashoffset={slice.strokeOffset}
                    opacity={hoveredStatus && hoveredStatus !== slice.status ? 0.35 : 1}
                    onMouseEnter={() => setHoveredStatus(slice.status)}
                    onMouseLeave={() => setHoveredStatus(null)}
                  >
                    <title>{`${slice.label}: ${slice.count} đơn (${slice.percentage}%)`}</title>
                  </circle>
                ))}
            </g>

            {/* Center text: perfectly centered at x=100, guaranteed no overflow */}
            {activeHoverData ? (
              <>
                <text
                  x={center}
                  y={84}
                  textAnchor="middle"
                  dominantBaseline="central"
                  className={styles.donutTotal}
                  style={{ fill: activeHoverData.color }}
                >
                  {activeHoverData.count}
                </text>
                <text
                  x={center}
                  y={108}
                  textAnchor="middle"
                  dominantBaseline="central"
                  className={styles.donutLabel}
                  style={{ fill: activeHoverData.color }}
                >
                  {activeHoverData.label}
                </text>
                <text
                  x={center}
                  y={124}
                  textAnchor="middle"
                  dominantBaseline="central"
                  className={styles.donutPercent}
                >
                  {activeHoverData.percent}%
                </text>
              </>
            ) : (
              <>
                <text
                  x={center}
                  y={92}
                  textAnchor="middle"
                  dominantBaseline="central"
                  className={styles.donutTotal}
                >
                  {totalOrders}
                </text>
                <text
                  x={center}
                  y={116}
                  textAnchor="middle"
                  dominantBaseline="central"
                  className={styles.donutLabel}
                >
                  TỔNG ĐƠN
                </text>
              </>
            )}
          </svg>
        </div>

        {/* 6 STATUS CARDS WITH MULTI-ROW ROBUST LAYOUT */}
        <div className={styles.statusCardsCol}>
          {ORDER_STATUSES.map((status) => {
            const count = orderCountByStatus?.[status] ?? 0;
            const percent = totalOrders > 0 ? (count / totalOrders) * 100 : 0;
            const color = STATUS_HEX[status] || '#64748b';
            const isHovered = hoveredStatus === status;

            return (
              <Link
                key={status}
                href={`${basePath}/orders?status=${status}`}
                className={`${styles.statusCard} ${isHovered ? styles.cardHovered : ''}`}
                onMouseEnter={() => setHoveredStatus(status)}
                onMouseLeave={() => setHoveredStatus(null)}
                title={`Xem tất cả đơn ${STATUS_META[status]?.label}`}
              >
                <div className={styles.cardHeaderRow}>
                  <Tag color={STATUS_META[status]?.color} className={styles.statusTag}>
                    {STATUS_META[status]?.label}
                  </Tag>
                </div>
                <div className={styles.cardBodyRow}>
                  <strong className={styles.cardCount}>{count}</strong>
                  <span className={styles.cardPercent}>{percent.toFixed(0)}%</span>
                </div>
                <div className={styles.progressBarWrap}>
                  <div
                    className={styles.progressBarFill}
                    style={{
                      width: `${percent}%`,
                      backgroundColor: color,
                    }}
                  />
                </div>
              </Link>
            );
          })}
        </div>
      </div>

      {/* STACKED RATIO PROGRESS BAR */}
      {totalOrders > 0 && (
        <div className={styles.stackedWrap}>
          <div className={styles.stackedHeader}>
            <span>Phân bố tỷ lệ đơn toàn hệ thống</span>
            <span className={styles.stackedRatio}>
              Thành công / Hoàn thành:{' '}
              {(
                (((orderCountByStatus?.PAID ?? 0) +
                  (orderCountByStatus?.CONFIRMED ?? 0) +
                  (orderCountByStatus?.COMPLETED ?? 0)) /
                  totalOrders) *
                100
              ).toFixed(1)}%
            </span>
          </div>
          <div className={styles.stackedBar}>
            {activeSlices.map((slice) => (
              <div
                key={slice.status}
                title={`${slice.label}: ${slice.count} đơn (${slice.percentage}%)`}
                className={styles.stackedSegment}
                style={{
                  width: `${slice.ratio * 100}%`,
                  backgroundColor: slice.color,
                }}
                onMouseEnter={() => setHoveredStatus(slice.status)}
                onMouseLeave={() => setHoveredStatus(null)}
              />
            ))}
          </div>
        </div>
      )}
    </div>
  );
}

interface TopProductsChartProps {
  products: { productId: number; name: string; quantitySold: number }[];
}

export function TopProductsChart({ products }: TopProductsChartProps) {
  if (!products.length) return null;

  const maxSold = Math.max(...products.map((p) => p.quantitySold), 1);

  return (
    <div className={styles.topProductList}>
      {products.map((p, idx) => {
        const ratio = (p.quantitySold / maxSold) * 100;
        const rankClass =
          idx === 0
            ? styles.rank1
            : idx === 1
            ? styles.rank2
            : idx === 2
            ? styles.rank3
            : styles.rankOther;

        return (
          <div key={p.productId} className={styles.topProductItem}>
            <div className={styles.productInfoRow}>
              <div className={styles.productNameCol}>
                <span className={`${styles.rankBadge} ${rankClass}`}>
                  {idx + 1}
                </span>
                <Link
                  href={`/products/${p.productId}`}
                  className={styles.productLink}
                  title={p.name}
                >
                  {p.name}
                </Link>
              </div>
              <span className={styles.productSold}>{p.quantitySold} sản phẩm</span>
            </div>
            <div className={styles.productBarWrap}>
              <div
                className={styles.productBarFill}
                style={{ width: `${ratio}%` }}
              />
            </div>
          </div>
        );
      })}
    </div>
  );
}
