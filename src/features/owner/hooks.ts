"use client";
import {useQuery,useMutation,useQueryClient} from '@tanstack/react-query';
import {useSession} from '@/features/auth/hooks';
import {ownerApi,type ProductInput} from './api';
import type {ProductFilters} from '@/features/products/types';
export function useOwnerCategories(){const {user}=useSession();return useQuery({queryKey:['owner-categories',user?.userId],queryFn:({signal})=>ownerApi.categories(signal),enabled:user?.role==='PRODUCT_OWNER',refetchInterval:10000,retry:false});}
export function useOwnerProducts(params:ProductFilters&{categoryId?:number}){const {user}=useSession();return useQuery({queryKey:['products','owner',user?.userId,params],queryFn:({signal})=>ownerApi.products(params,signal),enabled:user?.role==='PRODUCT_OWNER',refetchInterval:10000,retry:false});}
function useRefreshOwner(){const client=useQueryClient();return ()=>Promise.all(['products','product','owner-categories','dashboard'].map(key=>client.invalidateQueries({queryKey:[key]})));}
export function useSaveOwnerProduct(){const refresh=useRefreshOwner();return useMutation({mutationFn:({id,data,image}:{id:number|null;data:ProductInput;image?:File})=>ownerApi.save(id,data,image),onSettled:refresh,retry:false});}
export function useUploadOwnerImage(){const refresh=useRefreshOwner();return useMutation({mutationFn:({id,file}:{id:number;file:File})=>ownerApi.upload(id,file),onSettled:refresh,retry:false});}
export function useImportOwnerProducts(){const refresh=useRefreshOwner();return useMutation({mutationFn:({categoryId,file}:{categoryId:number;file:File})=>ownerApi.import(categoryId,file),onSettled:refresh,retry:false});}
