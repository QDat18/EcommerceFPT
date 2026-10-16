import {apiClient} from '@/lib/api-client';
export interface Assignment {categoryId:number;categoryName:string;userId:number|null;username:string|null;}
export interface Account {userId:number;username:string;role:string;status:string;}
export const getAssignments=async()=>(await apiClient.get<Assignment[]>('/api/admin/po-assignments')).data;
export const getAccounts=async()=>(await apiClient.get<Account[]>('/api/admin/users/assignment-options')).data;
export const assignCategories=async(userId:number,categoryIds:number[])=>(await apiClient.put<Assignment[]>(`/api/admin/users/${userId}/po-categories`,{categoryIds})).data;
