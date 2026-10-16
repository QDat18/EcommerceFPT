import {apiClient} from '@/lib/api-client';
import type {Product,ProductFilters} from '@/features/products/types';
import type {Page} from '@/lib/types';
export interface OwnerCategory {id:number;name:string;slug:string;status:string;displayOrder:number;productCount:number;pendingGroupCount:number;}
export interface ProductInput {name:string;price?:number;stock?:number;status?:string;categoryId:number|null;imageUrl?:string|null;}
export const ownerApi={
 categories:async(signal?:AbortSignal)=>(await apiClient.get<OwnerCategory[]>('/api/owner/categories',{signal})).data,
 products:async(params:ProductFilters&{categoryId?:number},signal?:AbortSignal)=>(await apiClient.get<Page<Product>>('/api/products/managed',{params,signal})).data,
 save:async(id:number|null,data:ProductInput,image?:File)=>{
  if(id){const form=new FormData();form.append('data',new Blob([JSON.stringify(data)],{type:'application/json'}));if(image)form.append('image',image);return (await apiClient.put<Product>(`/api/products/${id}`,form)).data;}
  return (await apiClient.post<Product>('/api/products',data)).data;
 },
 upload:async(id:number,file:File)=>{const form=new FormData();form.append('file',file);return (await apiClient.post<Product>(`/api/products/${id}/image`,form)).data;},
 import:async(categoryId:number,file:File)=>{const form=new FormData();form.append('file',file);return (await apiClient.post<{total:number;success:number;failed:number}>('/api/products/import',form,{params:{categoryId}})).data;},
};
