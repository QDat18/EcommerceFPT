'use client';

import { useMemo } from 'react';
import Link from 'next/link';
import type { TopProductItem } from '../types';
import styles from './ReportsManagement.module.scss';

interface TopProductsBarChartProps {
  products: TopProductItem[];
}

export function TopProductsBarChart({ products }: TopProductsBarChartProps) {
  const maxSold = useMemo(() => {
    return Math.max(...products.map((p) => p.quantitySold), 1);
  }, [products]);

  if (!products || products.length === 0) {
    return <p className={styles.kpiSub}>Chưa ghi nhận số liệu bán chạy trong ngày hôm nay.</p>;
  }

  return (
    <div className={styles.topList}>
      {products.map((item, index) => {
        const ratio = Math.min(Math.round((item.quantitySold / maxSold) * 100), 100);
        const rankClass =
          index === 0
            ? styles.rank1
            : index === 1
            ? styles.rank2
            : index === 2
            ? styles.rank3
            : styles.rankOther;

        return (
          <div key={item.productId} className={styles.topItem}>
            <div className={styles.topInfo}>
              <div className={styles.topName}>
                <span className={`${styles.rankBadge} ${rankClass}`}>
                  {index + 1}
                </span>
                <Link
                  href={`/products/${item.productId}`}
                  className={styles.topName}
                  title={item.name}
                >
                  {item.name}
                </Link>
              </div>
              <span className={styles.topSold}>{item.quantitySold} cái</span>
            </div>

            {/* SVG Progress Bar thay thế inline style */}
            <svg width="100%" height="8">
              <defs>
                <linearGradient id={`grad-${item.productId}`} x1="0" y1="0" x2="1" y2="0">
                  <stop offset="0%" stopColor="#3b82f6" />
                  <stop offset="100%" stopColor="#2563eb" />
                </linearGradient>
              </defs>
              <rect width="100%" height="8" rx="4" fill="#f1f5f9" />
              <rect
                width={`${ratio}%`}
                height="8"
                rx="4"
                fill={`url(#grad-${item.productId})`}
              />
            </svg>
          </div>
        );
      })}
    </div>
  );
}
