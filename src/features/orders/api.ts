import { apiClient } from '@/lib/api-client';
import type { Page } from '@/lib/types';
import type { Order, CreateOrder, Customer, OrderHistory, Voucher } from './types';
import { validateQuantity } from '@/features/cart/rules';
import type { CheckoutReceipt } from '@/features/payments/types';
export const ordersApi = {
  invoice: async (id: number) => {
    const response = await apiClient.get<Blob>(`/api/orders/${id}/invoice/preview`, { responseType: 'blob', headers: { Accept: 'application/pdf' } });
    if (!(response.data instanceof Blob) || !(await response.data.slice(0, 5).text()).startsWith('%PDF-')) throw new Error('Máy chủ chưa trả về file PDF hợp lệ. Vui lòng thử lại.');
    return response.data;
  },
  get: async (id: number, signal?: AbortSignal) => (await apiClient.get<Order>(`/api/orders/${id}`, { signal })).data,
  list: async (user: boolean, params: { page: number; size: number; status?: string }, signal?: AbortSignal) => (await apiClient.get<Page<Order>>(user ? '/api/orders/my-orders' : '/api/orders', { params: { ...params, sort: 'id,desc' }, signal })).data,
  create: async (body: CreateOrder) => { body.items.forEach(item => validateQuantity(item.quantity)); return (await apiClient.post<Order>('/api/orders', body)).data; },
  add: async (id: number, productId: number, quantity: number) => { validateQuantity(quantity); return (await apiClient.post<Order>(`/api/orders/${id}/items`, { productId, quantity })).data; },
  update: async (id: number, productId: number, quantity: number) => { validateQuantity(quantity); return (await apiClient.patch<Order>(`/api/orders/${id}/items/${productId}`, { quantity })).data; },
  remove: async (id: number, productId: number) => (await apiClient.delete<Order>(`/api/orders/${id}/items/${productId}`)).data,
  cancel: async (id: number) => (await apiClient.patch<Order>(`/api/orders/${id}/cancel`)).data,
  checkout: async (id: number, key: string) => (await apiClient.post<CheckoutReceipt>(`/api/orders/${id}/checkout`, undefined, { headers: { 'Idempotency-Key': key } })).data,
  history: async (id: number, signal?: AbortSignal) => (await apiClient.get<OrderHistory[]>(`/api/orders/${id}/history`, { signal })).data,
  customer: async (id: number, signal?: AbortSignal) => (await apiClient.get<Customer>(`/api/customers/${id}`, { signal })).data,
  customers: async (page: number, signal?: AbortSignal) => (await apiClient.get<Page<Customer>>('/api/customers', { params: { page, size: 20, sort: 'name,asc' }, signal })).data,
  voucher: async (code: string, orderTotal: number) => (await apiClient.post<Voucher>('/api/vouchers/validate', { code, orderTotal })).data,
  syncCart: async (email: string, items: { productId: number; quantity: number }[]) => { await apiClient.post(items.length ? '/api/cart/sync' : '/api/cart/clear', items.length ? { email, cartDataJson: JSON.stringify(items) } : { email }); },
};

export async function listManagedOrders(page:number,status?:string,customerId?:number,signal?:AbortSignal){return (await apiClient.get<Page<Order>>(customerId?`/api/customers/${customerId}/orders`:'/api/orders',{params:{page,size:20,status,sort:'id,desc'},signal})).data;}
export async function changeOrderStatus(id:number,status:string,note:string){return (await apiClient.patch<Order>(`/api/orders/${id}/status`,{status,note})).data;}

export async function approveOrderCreation(id:number){return (await apiClient.post<Order>(`/api/orders/${id}/approve`)).data;}


export async function getApprovalGroups(id:number,signal?:AbortSignal){return (await apiClient.get<import('./types').ApprovalGroup[]>(`/api/orders/${id}/approval-groups`,{signal})).data;}
export async function decideApprovalGroup(id:number,groupId:number,approve:boolean,note:string){return (await apiClient.post<Order>(`/api/orders/${id}/approval-groups/${groupId}/${approve?'approve':'reject'}`,{note})).data;}
export async function acceptApprovedGroups(id:number){return (await apiClient.post<Order>(`/api/orders/${id}/approval-groups/accept-approved`)).data;}
