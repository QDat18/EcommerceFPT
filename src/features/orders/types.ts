import type { OrderStatus } from './status-rules';
export interface Order { id: number; customerId: number; status: OrderStatus; totalAmount: number; paidAt: string | null; items: OrderItem[]; createdAt: string; updatedAt: string; discountAmount: number; voucherCode: string | null; paymentReference: string | null; paymentMethod: string | null; approvalStatus: 'PENDING'|'APPROVED'|'CANCELLED'|'REJECTED'; approvedBy: string|null; approvedAt:string|null; }
export interface OrderItem { id: number; productId: number; productName: string; quantity: number; unitPrice: number; subtotal: number; }
export interface Customer { id: number; name: string; email: string; phone: string | null; status: string; }
export interface CreateOrder { customerId: number; items: { productId: number; quantity: number }[]; voucherCode?: string; }
export interface OrderHistory { id: number; previousStatus: OrderStatus; newStatus: OrderStatus; changedBy: string; username: string; reason: string | null; note: string | null; createdAt: string; }
export interface Voucher { valid: boolean; message: string; discountAmount: number; }

export interface ApprovalGroup { id:number; categoryId:number|null; categoryName:string; assignedUserId:number|null; assignedUsername:string|null; status:'PENDING'|'APPROVED'|'REJECTED'|'CANCELLED'; decidedBy:string|null; decidedAt:string|null; note:string|null; productIds:number[]; }
