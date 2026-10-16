import dayjs from 'dayjs';
import utc from 'dayjs/plugin/utc';
import timezone from 'dayjs/plugin/timezone';
import 'dayjs/locale/vi';

dayjs.extend(utc);
dayjs.extend(timezone);
dayjs.locale('vi');
export const VIETNAM_TIMEZONE = 'Asia/Ho_Chi_Minh';
export function formatMoney(value: number) {
  return `${new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 0 }).format(value)} ₫`;
}
// paidAt: UTC without Z; legacy createdAt: server-local without offset.
// Callers must choose the documented source timezone explicitly.
export function formatDateTime(value: string | null | undefined, sourceZone: 'utc' | 'vietnam') {
  if (!value) return '—';
  const hasOffset = /(?:Z|[+-]\d{2}:?\d{2})$/i.test(value);
  const parsed = hasOffset ? dayjs(value)
    : sourceZone === 'utc' ? dayjs.utc(value) : dayjs.tz(value, VIETNAM_TIMEZONE);
  return parsed.isValid() ? parsed.tz(VIETNAM_TIMEZONE).format('DD/MM/YYYY HH:mm') : '—';
}
export function todayVietnam() { return dayjs().tz(VIETNAM_TIMEZONE).format('YYYY-MM-DD'); }
