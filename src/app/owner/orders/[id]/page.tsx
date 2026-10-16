import {ManagedOrderDetail} from '@/features/orders/components/ManagedOrderDetail';
export default async function Page({params}:{params:Promise<{id:string}>}){const {id}=await params;return <ManagedOrderDetail id={Number(id)} basePath="/owner"/>;}
