"use client";
import {useState} from 'react';
import {Alert,Button,Modal,Select} from 'antd';
import {ErrorNotice} from '@/features/orders/components/PurchaseShared';
import type {Category} from '../types';
import {useImportProducts} from './hooks';
import styles from './Products.module.scss';
export function ProductImport({categories,close}:{categories:Category[];close:()=>void}){
 const [categoryId,setCategoryId]=useState<number>();const [file,setFile]=useState<File>();const [error,setError]=useState<string>();const upload=useImportProducts();
 function template(){const url=URL.createObjectURL(new Blob(['name,price,stock,status\n'],{type:'text/csv;charset=utf-8'}));const a=document.createElement('a');a.href=url;a.download='products-template.csv';a.click();setTimeout(()=>URL.revokeObjectURL(url),1000);}
 return <Modal open title="Nhập sản phẩm CSV" footer={null} onCancel={()=>{if(!upload.isPending)close();}} closable={!upload.isPending} keyboard={!upload.isPending} mask={{closable:!upload.isPending}}>
  <p className={styles.importInfo}>CSV UTF-8, header đúng thứ tự: name,price,stock,status. Mỗi dòng hợp lệ tạo sản phẩm mới; không cập nhật sản phẩm trùng tên. Dòng sai được bỏ qua.</p><Button onClick={template}>Tải mẫu CSV</Button>
  <label className={styles.importLabel} htmlFor="admin-import-category">Danh mục nhận sản phẩm</label><Select id="admin-import-category" className={styles.full} disabled={upload.isPending||Boolean(upload.data)} value={categoryId} placeholder="Chọn danh mục" onChange={setCategoryId} options={categories.filter(c=>c.status==='ACTIVE').map(c=>({value:c.id,label:c.name}))}/>
  <label className={styles.importLabel} htmlFor="admin-import-file">File CSV tối đa 50 MB</label><input id="admin-import-file" className={styles.file} type="file" accept=".csv,text/csv" disabled={upload.isPending} onChange={event=>{const selected=event.target.files?.[0];setFile(undefined);setError(undefined);upload.reset();if(!selected)return;if(selected.size===0||selected.size>50*1024*1024||!selected.name.toLowerCase().endsWith('.csv')){setError('Chọn file CSV có dữ liệu, tối đa 50 MB.');return;}setFile(selected);}}/>
  {error&&<Alert className={styles.notice} type="error" title={error}/>}<ErrorNotice error={upload.error}/>{upload.error&&<Alert className={styles.notice} type="warning" title="Nếu kết nối bị gián đoạn, kiểm tra danh sách trước khi nhập lại để tránh trùng sản phẩm."/>}
  {upload.data&&<Alert className={styles.notice} showIcon type={upload.data.failed?'warning':'success'} title="Đã xử lý CSV" description={`Tổng ${upload.data.total} dòng · Thành công ${upload.data.success} · Bỏ qua ${upload.data.failed}.`}/>}
  <div className={styles.footer}><Button disabled={upload.isPending} onClick={close}>Đóng</Button><Button type="primary" loading={upload.isPending} disabled={!file||!categoryId||Boolean(upload.data)} onClick={()=>{if(file&&categoryId)upload.mutate({file,categoryId});}}>Nhập sản phẩm</Button></div>
 </Modal>;
}
