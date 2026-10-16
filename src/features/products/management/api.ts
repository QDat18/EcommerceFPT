import {apiClient} from '@/lib/api-client';
import type {Product,ProductFilters} from '../types';
import type {Page} from '@/lib/types';
export type ManagedProductFilters=ProductFilters&{categoryId?:number};
export interface ProductWrite {name:string;categoryId:number|null;price?:number;stock?:number;status?:string;imageUrl?:string|null;}
export const productManagementApi={
 list:async(params:ManagedProductFilters,signal?:AbortSignal)=>(await apiClient.get<Page<Product>>('/api/products/managed',{params,signal})).data,
 save:async(id:number|null,data:ProductWrite,image?:File)=>{if(id){const body=new FormData();body.set('data',new Blob([JSON.stringify(data)],{type:'application/json'}));if(image)body.set('image',image);return (await apiClient.put<Product>(`/api/products/${id}`,body)).data;}return (await apiClient.post<Product>('/api/products',data)).data;},
 image:async(id:number,file:File)=>{const body=new FormData();body.set('file',file);return (await apiClient.post<Product>(`/api/products/${id}/image`,body)).data;},
 remove:async(id:number)=>{await apiClient.delete(`/api/products/${id}`);},
 import:async(categoryId:number,file:File)=>{const body=new FormData();body.set('file',file);return (await apiClient.post<{total:number;success:number;failed:number}>('/api/products/import',body,{params:{categoryId}})).data;},
};
