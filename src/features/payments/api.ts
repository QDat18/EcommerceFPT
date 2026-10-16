import { apiClient } from '@/lib/api-client';
import type { Order } from '@/features/orders/types';
import type { Payment } from './types';
import type {PaymentMethod} from './types';
export const paymentsApi = {
  select: async(id:number,method:PaymentMethod)=>(await apiClient.put<Order>(`/api/orders/${id}/payment-method`,{method})).data,
  cash: async(id:number)=>(await apiClient.post<Order>(`/api/orders/${id}/cash/confirm`)).data,
  demo: async(id:number,method:'bank'|'wallet')=>(await apiClient.post<Order>(`/api/orders/${id}/pay`,undefined,{params:{method}})).data,
  vnpay: async(id:number,bankCode:string)=>(await apiClient.get<{url:string}>(`/api/orders/${id}/vnpay-url`,{params:{bankCode}})).data,

  get: async (id: number, signal?: AbortSignal) => (await apiClient.get<Payment>(`/mock-payment/payments/${id}`, { signal })).data,
  complete: async (id: number, result: 'SUCCESS' | 'FAILED') => (await apiClient.post<{ status: string }>(`/mock-payment/payments/${id}/complete`, undefined, { params: { result } })).data,
};
