export interface Payment { paymentId: number; amount: number; status: string; completeUrl: string; }
export interface CheckoutReceipt { orderId: number; status: string; paymentId: number; amount: number; paymentUrl: string; expiresAt: string; }

export type PaymentMethod='VNPAY'|'DEMO_WALLET'|'DEMO_BANK'|'CASH';
