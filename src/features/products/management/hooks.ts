"use client";
import {useMutation,useQuery,useQueryClient} from '@tanstack/react-query';
import {useSession} from '@/features/auth/hooks';
import {productManagementApi,type ManagedProductFilters,type ProductWrite} from './api';
export function useAdminProducts(params:ManagedProductFilters){const {user}=useSession();return useQuery({queryKey:['products','admin',user?.userId,params],queryFn:({signal})=>productManagementApi.list(params,signal),enabled:user?.role==='ADMIN',retry:false});}
function useRefresh(){const client=useQueryClient();return()=>Promise.all(['products','product','owner-categories','dashboard','recommendations','product-suggestions'].map(key=>client.invalidateQueries({queryKey:[key]})));}
export function useWriteProduct(){const refresh=useRefresh();return useMutation({mutationFn:({id,data,image}:{id:number|null;data:ProductWrite;image?:File})=>productManagementApi.save(id,data,image),onSettled:refresh,retry:false});}
export function useProductImage(){const refresh=useRefresh();return useMutation({mutationFn:({id,file}:{id:number;file:File})=>productManagementApi.image(id,file),onSettled:refresh,retry:false});}
export function useRemoveProduct(){const refresh=useRefresh();return useMutation({mutationFn:productManagementApi.remove,onSettled:refresh,retry:false});}
export function useImportProducts(){const refresh=useRefresh();return useMutation({mutationFn:({categoryId,file}:{categoryId:number;file:File})=>productManagementApi.import(categoryId,file),onSettled:refresh,retry:false});}
