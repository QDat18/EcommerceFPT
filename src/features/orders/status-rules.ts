export const ORDER_STATUSES = ['PENDING', 'AWAITING_PAYMENT', 'PAID', 'CONFIRMED', 'COMPLETED', 'CANCELLED'] as const;
export type OrderStatus = typeof ORDER_STATUSES[number] | 'REJECTED' | 'RETURNED';
export const STATUS_META: Record<OrderStatus, { label: string; color: string }> = {
  PENDING: { label: 'Mới tạo', color: 'gold' },
  AWAITING_PAYMENT: { label: 'Chờ thanh toán', color: 'orange' },
  PAID: { label: 'Đã thanh toán', color: 'green' },
  CONFIRMED: { label: 'Đã xác nhận', color: 'blue' },
  COMPLETED: { label: 'Hoàn thành', color: 'cyan' },
  CANCELLED: { label: 'Đã huỷ', color: 'red' },
  REJECTED: { label: 'Đã từ chối', color: 'red' },
  RETURNED: { label: 'Đã trả lại', color: 'purple' },
};
// Only the 3 admin actions required by the PDF; checkout/callback belong to BE.
export const ADMIN_TRANSITIONS: Partial<Record<OrderStatus, { next: OrderStatus; label: string }>> = {
  PENDING: { next: 'CANCELLED', label: 'Huỷ đơn' },
  PAID: { next: 'CONFIRMED', label: 'Xác nhận' },
  CONFIRMED: { next: 'COMPLETED', label: 'Hoàn thành' },
};
export function canEditOrder(status: OrderStatus) { return status === 'PENDING'; }

const ORDER_NOTES: Record<string, string> = {
  ORDER_APPROVED: 'Tất cả nhóm danh mục đã được duyệt, cho phép thanh toán.',
  CATEGORY_APPROVED: 'Một nhóm danh mục đã được PO hoặc ADMIN duyệt.',
  CATEGORY_REJECTED: 'Một nhóm danh mục bị từ chối duyệt.',
  ALL_CATEGORIES_REJECTED: 'Tất cả các nhóm sản phẩm trong đơn đã bị từ chối; toàn đơn đã bị hủy.',
  PARTIAL_APPROVAL_ACCEPTED: 'Khách hàng đồng ý tiếp tục mua các sản phẩm đã được duyệt.',
  ORDER_APPROVAL_INVALIDATED: 'Sản phẩm trong đơn đã đổi; cần ADMIN/PO duyệt lại.',
  CASH_RECEIVED: 'Đã xác nhận thu đủ tiền mặt.',
  CHECKOUT: 'Đã gửi yêu cầu thanh toán.',
  PAYMENT_SUCCESS: 'Thanh toán thành công.',
  PAYMENT_FAILED: 'Thanh toán thất bại; đơn đã bị hủy.',
  PAYMENT_TIMEOUT: 'Quá thời hạn thanh toán; đơn đã bị hủy.',
};
export function orderNote(note?: string | null) { return note ? ORDER_NOTES[note] ?? note : 'Không có ghi chú.'; }
export function orderActor(actor?: string) { return actor === 'SYSTEM' ? 'Hệ thống' : actor === 'PAYMENT_GATEWAY' ? 'Cổng thanh toán' : actor; }

export function getManagedAction(status:OrderStatus){return ADMIN_TRANSITIONS[status];}
export function canManageTransition(current:OrderStatus,next:OrderStatus){return ADMIN_TRANSITIONS[current]?.next===next;}
export function canCheckoutOrder(order:{status:OrderStatus;approvalStatus:string;paidAt:string|null}){return order.status==='PENDING'&&order.approvalStatus==='APPROVED'&&!order.paidAt;}

export const APPROVAL_LABELS:Record<string,string>={PENDING:'Chờ duyệt',APPROVED:'Đã duyệt',CANCELLED:'Đã hủy',REJECTED:'Đã từ chối'};

