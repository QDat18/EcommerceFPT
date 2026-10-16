'use client';

import { useMemo, useState } from 'react';
import type { DailyRevenueItem } from '../types';
import styles from './ReportsManagement.module.scss';

interface RevenueTrendChartProps {
  data: DailyRevenueItem[];
}

export function RevenueTrendChart({ data }: RevenueTrendChartProps) {
  const [hoveredIndex, setHoveredIndex] = useState<number | null>(null);

  // Chuẩn hóa dữ liệu nếu rỗng
  const chartData = useMemo(() => {
    if (!data || data.length === 0) {
      return [
        { date: 'Ngày 1', revenue: 0 },
        { date: 'Ngày 2', revenue: 0 },
        { date: 'Ngày 3', revenue: 0 },
        { date: 'Ngày 4', revenue: 0 },
        { date: 'Ngày 5', revenue: 0 },
        { date: 'Ngày 6', revenue: 0 },
        { date: 'Ngày 7', revenue: 0 },
      ];
    }
    return data;
  }, [data]);

  // Kích thước SVG
  const width = 600;
  const height = 240;
  const paddingLeft = 55;
  const paddingRight = 25;
  const paddingTop = 20;
  const paddingBottom = 35;

  const plotWidth = width - paddingLeft - paddingRight;
  const plotHeight = height - paddingTop - paddingBottom;

  // Tính toán min & max
  const maxRevenue = useMemo(() => {
    const rawMax = Math.max(...chartData.map((d) => d.revenue), 10_000_000);
    const factor = Math.pow(10, Math.floor(Math.log10(rawMax)));
    return Math.ceil(rawMax / factor) * factor;
  }, [chartData]);

  // Tọa độ các điểm trên biểu đồ
  const points = useMemo(() => {
    const count = chartData.length;
    return chartData.map((d, i) => {
      const x = paddingLeft + (i / Math.max(count - 1, 1)) * plotWidth;
      const y = paddingTop + plotHeight - (d.revenue / maxRevenue) * plotHeight;
      return { x, y, ...d };
    });
  }, [chartData, maxRevenue, paddingLeft, paddingTop, plotWidth, plotHeight]);

  // Tạo đường dẫn SVG Path cho Polyline và Area fill
  const { linePath, areaPath } = useMemo(() => {
    if (points.length === 0) return { linePath: '', areaPath: '' };

    const first = points[0];
    const last = points[points.length - 1];

    let lPath = `M ${first.x} ${first.y}`;
    for (let i = 1; i < points.length; i++) {
      const prev = points[i - 1];
      const curr = points[i];
      const cpX1 = prev.x + (curr.x - prev.x) / 2;
      const cpY1 = prev.y;
      const cpX2 = prev.x + (curr.x - prev.x) / 2;
      const cpY2 = curr.y;
      lPath += ` C ${cpX1} ${cpY1}, ${cpX2} ${cpY2}, ${curr.x} ${curr.y}`;
    }

    const aPath = `${lPath} L ${last.x} ${paddingTop + plotHeight} L ${first.x} ${paddingTop + plotHeight} Z`;

    return { linePath: lPath, areaPath: aPath };
  }, [points, paddingTop, plotHeight]);

  // Định dạng tiền tệ VND
  const formatVND = (amount: number) => {
    return new Intl.NumberFormat('vi-VN', {
      style: 'currency',
      currency: 'VND',
      maximumFractionDigits: 0,
    }).format(amount);
  };

  // Định dạng rút gọn cho trục Y
  const formatShortVND = (amount: number) => {
    if (amount >= 1_000_000_000) return `${(amount / 1_000_000_000).toFixed(1)} Tỷ`;
    if (amount >= 1_000_000) return `${(amount / 1_000_000).toFixed(0)} Tr`;
    if (amount >= 1_000) return `${(amount / 1_000).toFixed(0)} K`;
    return `${amount}`;
  };

  const hoveredPoint = hoveredIndex !== null ? points[hoveredIndex] : null;

  return (
    <div className={styles.trendChartBox}>
      <svg viewBox={`0 0 ${width} ${height}`} className={styles.trendSvg}>
        <defs>
          <linearGradient id="revenueGradient" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#2563eb" stopOpacity="0.45" />
            <stop offset="100%" stopColor="#2563eb" stopOpacity="0.0" />
          </linearGradient>
          <filter id="tooltipShadow" x="-20%" y="-20%" width="140%" height="140%">
            <feDropShadow dx="0" dy="4" stdDeviation="4" floodOpacity="0.15" />
          </filter>
        </defs>

        {/* Lưới ngang và nhãn trục Y */}
        {[0, 0.25, 0.5, 0.75, 1].map((ratio) => {
          const y = paddingTop + plotHeight * (1 - ratio);
          const val = maxRevenue * ratio;
          return (
            <g key={ratio}>
              <line
                x1={paddingLeft}
                y1={y}
                x2={width - paddingRight}
                y2={y}
                className={styles.trendGridLine}
              />
              <text
                x={paddingLeft - 8}
                y={y}
                textAnchor="end"
                dominantBaseline="central"
                className={styles.trendAxisText}
              >
                {formatShortVND(val)}
              </text>
            </g>
          );
        })}

        {/* Diện tích tô mờ dưới đường xu hướng */}
        <path d={areaPath} className={styles.trendArea} />

        {/* Đường cong xu hướng chính */}
        <path d={linePath} className={styles.trendLine} />

        {/* Các data point và trục X nhãn ngày */}
        {points.map((pt, idx) => {
          const isHovered = hoveredIndex === idx;
          return (
            <g key={idx}>
              {/* Vạch gióng dọc khi hover */}
              {isHovered && (
                <line
                  x1={pt.x}
                  y1={paddingTop}
                  x2={pt.x}
                  y2={paddingTop + plotHeight}
                  stroke="#94a3b8"
                  strokeDasharray="3 3"
                  strokeWidth={1.5}
                />
              )}

              {/* Data point circle */}
              <circle
                cx={pt.x}
                cy={pt.y}
                r={isHovered ? 7 : 4.5}
                className={styles.trendPoint}
                onMouseEnter={() => setHoveredIndex(idx)}
                onMouseLeave={() => setHoveredIndex(null)}
              />

              {/* Nhãn ngày trục X */}
              <text
                x={pt.x}
                y={height - 10}
                textAnchor="middle"
                className={styles.trendAxisText}
              >
                {pt.date}
              </text>
            </g>
          );
        })}

        {/* Tooltip SVG thuần khi hover (100% không dùng inline CSS style={{ ... }}) */}
        {hoveredPoint && (
          <g
            transform={`translate(${Math.min(Math.max(hoveredPoint.x - 70, 10), width - 150)}, ${Math.max(hoveredPoint.y - 52, 10)})`}
            filter="url(#tooltipShadow)"
            pointerEvents="none"
          >
            <rect
              width="140"
              height="44"
              rx="8"
              fill="#0f172a"
            />
            <text
              x="70"
              y="16"
              textAnchor="middle"
              fill="#94a3b8"
              fontSize="11"
              fontFamily="sans-serif"
            >
              Ngày: {hoveredPoint.date}
            </text>
            <text
              x="70"
              y="32"
              textAnchor="middle"
              fill="#38bdf8"
              fontSize="12"
              fontWeight="bold"
              fontFamily="sans-serif"
            >
              {formatVND(hoveredPoint.revenue)}
            </text>
          </g>
        )}
      </svg>
    </div>
  );
}
