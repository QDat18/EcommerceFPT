'use client';
import Link from 'next/link';
import {useRouter,useSearchParams} from 'next/navigation';
import {Alert,Button,Select,Table,Tabs,Tooltip} from 'antd';
import {ReloadOutlined} from '@ant-design/icons';
import {useTableQuery} from '@/lib/use-table-query';
import {useCustomerOptions} from '../hooks';
import {useManagedOrders,useOrderCustomers} from '../management-hooks';
import {APPROVAL_LABELS,ORDER_STATUSES,STATUS_META} from '../status-rules';
import type {Order} from '../types';
import {ErrorNotice,OrderBadge} from './PurchaseShared';
import {formatDateTime,formatMoney} from '@/lib/format';
import styles from './Management.module.scss';
export function ManagedOrderList({basePath="/admin"}:{basePath?:string}){const router=useRouter();const search=useSearchParams();const {page,params,update}=useTableQuery();const rawCustomer=Number(search.get('customerId'));const customerId=Number.isSafeInteger(rawCustomer)&&rawCustomer>0?rawCustomer:undefined;const status=ORDER_STATUSES.includes(params.status as typeof ORDER_STATUSES[number])?params.status:undefined;
const orders=useManagedOrders(page-1,status,customerId);const customers=useCustomerOptions(true);const names=useOrderCustomers(orders.data?.content.map(o=>o.customerId)??[]);const known=new Map(names.flatMap(q=>q.data?[[q.data.id,q.data] as const]:[]));
return <section className={styles.page}><div className={styles.heading}><div><h1>Duyệt đơn hàng</h1><p className={styles.muted}>PO duyệt nhóm danh mục được giao; ADMIN xử lý toàn đơn sau khi thanh toán.</p></div><div><Tooltip title="Tự cập nhật mỗi 5 giây khi đang mở trang"><Button icon={<ReloadOutlined/>} loading={orders.isFetching} onClick={()=>orders.refetch()}>Cập nhật</Button></Tooltip><p className={styles.refresh}>Cập nhật: {orders.dataUpdatedAt?new Date(orders.dataUpdatedAt).toLocaleTimeString('vi-VN'):'—'} · mỗi 5 giây</p></div></div>
<section className={styles.panel}><Tabs activeKey={status??'ALL'} onChange={key=>update({status:key==='ALL'?'':key,page:1})} items={[{key:'ALL',label:'Tất cả'},...ORDER_STATUSES.map(key=>({key,label:STATUS_META[key].label}))]}/>
<div className={styles.toolbar}><Select className={styles.customerSelect} allowClear showSearch optionFilterProp="label" aria-label="Lọc theo khách hàng" placeholder="Tất cả khách hàng" value={customerId} onChange={id=>update({customerId:id??'',page:1})} loading={customers.isFetching} options={customers.data?.pages.flatMap(p=>p.content).map(c=>({value:c.id,label:`${c.name} · #${c.id}`}))}/>{customers.hasNextPage&&<Button onClick={()=>customers.fetchNextPage()} loading={customers.isFetchingNextPage}>Tải thêm khách hàng</Button>}<Button onClick={()=>update({status:'',customerId:'',page:1})}>Xóa bộ lọc</Button></div>
<ErrorNotice error={customers.error} retry={()=>customers.refetch()}/><ErrorNotice error={orders.error} retry={()=>orders.refetch()}/>{names.some(q=>q.isError)&&<Alert className={styles.alert} type="warning" title="Chưa tải được tên của một số khách hàng" action={<Button onClick={()=>names.filter(q=>q.isError).forEach(q=>void q.refetch())}>Thử lại</Button>}/>}
<Table<Order> rowKey="id" loading={orders.isPending} dataSource={orders.data?.content??[]} scroll={{x:820}} locale={{emptyText:'Không có đơn hàng phù hợp.'}} rowClassName={styles.tableRow} onRow={order=>({onClick:()=>router.push(`${basePath}/orders/${order.id}`)})} pagination={{current:page,pageSize:20,total:orders.data?.totalElements??0,showSizeChanger:false,onChange:page=>update({page}),showTotal:total=>`${total} đơn hàng`}} columns={[
{title:'Mã đơn',dataIndex:'id',render:id=><Link href={`${basePath}/orders/${id}`}>#{id}</Link>},
{title:'Khách hàng',dataIndex:'customerId',render:id=><Tooltip title={known.get(id)?.email}><span>{known.get(id)?.name??`Khách hàng #${id}`}</span></Tooltip>},
{title:'Duyệt đơn mới',dataIndex:'approvalStatus',render:value=>APPROVAL_LABELS[value]??'—'},{title:'Tổng tiền',dataIndex:'totalAmount',render:formatMoney},{title:'Trạng thái',dataIndex:'status',render:status=><OrderBadge status={status}/>},{title:'Ngày tạo',dataIndex:'createdAt',render:value=>formatDateTime(value,'vietnam')},{title:'',render:(_,o)=><Link href={`${basePath}/orders/${o.id}`}>Chi tiết →</Link>}]}/></section></section>;
}

