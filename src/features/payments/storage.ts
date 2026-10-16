import type { CheckoutReceipt } from './types';
const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
export function readCheckoutKey(userId: number, orderId: number): string | null {
  const key = localStorage.getItem(`ec-checkout:${userId}:${orderId}`);
  return key && uuid.test(key) ? key : null;
}
export function checkoutKey(userId: number, orderId: number) {
  const key = readCheckoutKey(userId, orderId) ?? crypto.randomUUID();
  try { localStorage.setItem(`ec-checkout:${userId}:${orderId}`, key); } catch { throw new Error('Trình duyệt không lưu được thông tin thanh toán. Vui lòng cho phép lưu dữ liệu trước khi gửi yêu cầu.'); }
  return key;
}
export function saveReceipt(userId: number, receipt: CheckoutReceipt) {
  try { localStorage.setItem(`ec-receipt:${userId}:${receipt.orderId}`, JSON.stringify(receipt)); return true; }
  catch { return false; }
}
export function readReceipt(userId: number, orderId: number): CheckoutReceipt | null {
  try {
    const data = JSON.parse(localStorage.getItem(`ec-receipt:${userId}:${orderId}`) ?? 'null');
    return data && data.orderId === orderId && Number.isSafeInteger(data.paymentId) && data.paymentId > 0 && Number.isFinite(data.amount) && data.amount > 0 && Number.isFinite(Date.parse(data.expiresAt)) ? data : null;
  } catch { return null; }
}
