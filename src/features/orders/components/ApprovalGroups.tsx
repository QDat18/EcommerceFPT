"use client";
import {useState} from 'react';
import {Alert,Button,Input,Modal,Popconfirm,Skeleton,Tag,Tooltip} from 'antd';
import {useSession} from '@/features/auth/hooks';
import {useApprovalGroups,useDecideApprovalGroup} from '../management-hooks';
import type {ApprovalGroup} from '../types';
import {ErrorNotice} from './PurchaseShared';
import {formatDateTime} from '@/lib/format';
import styles from './Management.module.scss';
import groupStyles from './ApprovalGroups.module.scss';
const labels={PENDING:'Chờ duyệt',APPROVED:'Đã duyệt',REJECTED:'Từ chối',CANCELLED:'Đã hủy'};
export function ApprovalGroups({id,pending}:{id:number;pending:boolean}){
 const {user}=useSession();const query=useApprovalGroups(id);const decide=useDecideApprovalGroup(id);const [reject,setReject]=useState<ApprovalGroup|null>(null);const [note,setNote]=useState('');
 const completed=query.data?.filter(g=>g.status==='APPROVED').length??0;
 return <article className={styles.panel}><h2>Duyệt theo danh mục <Tag>{completed}/{query.data?.length??0}</Tag></h2><p className={styles.muted}>Khách chỉ được thanh toán khi tất cả nhóm đã được duyệt. Nếu có nhóm bị từ chối, khách hàng có thể chọn tiếp tục mua phần sản phẩm đã được duyệt.</p><ErrorNotice error={query.error} retry={()=>query.refetch()}/><ErrorNotice error={decide.error}/>{query.isPending?<Skeleton active/>:!query.data?.length?<p>Chưa có nhóm duyệt.</p>:query.data.map(group=>{
 const allowed=pending&&group.status==='PENDING'&&(user?.role==='ADMIN'||(user?.role==='PRODUCT_OWNER'&&user.userId===group.assignedUserId));
 return <div key={group.id} className={groupStyles.group}><div className={groupStyles.heading}><strong>{group.categoryName}</strong><Tag color={group.status==='APPROVED'?'green':group.status==='REJECTED'?'red':group.status==='PENDING'?'gold':'default'}>{labels[group.status]}</Tag></div><p className={styles.muted}>PO: {group.assignedUsername??'Chưa phân công — ADMIN xử lý'} · {group.productIds.length} dòng sản phẩm</p>{group.decidedBy&&<p className={styles.muted}>{group.decidedBy} · {formatDateTime(group.decidedAt,'utc')}{group.note&&` · ${group.note}`}</p>}{allowed&&<div className={groupStyles.actions}><Popconfirm title={`Duyệt nhóm ${group.categoryName}?`} onConfirm={()=>decide.mutateAsync({groupId:group.id,approve:true,note:''})}><Button type="primary" loading={decide.isPending}>Duyệt nhóm</Button></Popconfirm><Tooltip title="Từ chối duyệt nhóm sản phẩm này"><Button danger disabled={decide.isPending} onClick={()=>{setNote('');setReject(group);decide.reset();}}>Từ chối</Button></Tooltip></div>}</div>;
 })}<Modal open={Boolean(reject)} title={`Từ chối nhóm ${reject?.categoryName??''}`} onCancel={()=>{if(!decide.isPending)setReject(null);}} footer={<Button danger type="primary" loading={decide.isPending} disabled={!note.trim()} onClick={async()=>{if(!reject)return;try{await decide.mutateAsync({groupId:reject.id,approve:false,note});setReject(null);}catch{/* API error is shown. */}}}>Xác nhận từ chối</Button>}><Alert type="warning" showIcon title="Nếu đơn có các nhóm khác đã duyệt, khách hàng có thể chọn tiếp tục mua phần sản phẩm hợp lệ."/><label htmlFor="group-rejection-note">Lý do từ chối</label><Input.TextArea id="group-rejection-note" value={note} onChange={e=>setNote(e.target.value)} maxLength={500} showCount rows={3}/><ErrorNotice error={decide.error}/></Modal></article>;
}

