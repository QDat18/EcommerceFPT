"use client";
import {useQuery,useMutation,useQueryClient} from '@tanstack/react-query';
import {getAssignments,getAccounts,assignCategories} from './api';
export function useAssignments(){return useQuery({queryKey:['po-assignments'],queryFn:getAssignments,refetchInterval:5000});}
export function useAssignmentAccounts(){return useQuery({queryKey:['assignment-accounts'],queryFn:getAccounts});}
export function useAssignCategories(){const client=useQueryClient();return useMutation({mutationFn:({userId,categoryIds}:{userId:number;categoryIds:number[]})=>assignCategories(userId,categoryIds),retry:false,onSuccess:()=>{void client.invalidateQueries({queryKey:['po-assignments']});void client.invalidateQueries({queryKey:['assignment-accounts']});}});}
