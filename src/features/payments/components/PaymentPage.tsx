 'use client';
import Link from 'next/link';
import {useEffect,useState} from 'react';
import {useSearchParams,useRouter} from 'next/navigation';
import {Alert,Button,Empty,Popconfirm,Select,Skeleton,Tooltip} from 'antd';
import {useOrder} from '@/features/orders/hooks';
import {useReceipt,usePayMethod,useCountdown} from '../hooks';
import type {PaymentMethod} from '../types';
import {ErrorNotice,OrderBadge} from '@/features/orders/components/PurchaseShared';
import {formatMoney,formatDateTime} from '@/lib/format';
import styles from '@/features/orders/components/Purchase.module.scss';
import payStyles from './Payment.module.scss';
const methods:{value:PaymentMethod;label:string;description:string}[]=[{value:'VNPAY',label:'VNPay',description:'Thanh toán tại cổng VNPay qua thẻ hoặc ngân hàng.'},{value:'DEMO_WALLET',label:'Ví điện tử · Demo',description:'Kiểm thử bằng API ví điện tử của hệ thống, không thu tiền thật.'},{value:'DEMO_BANK',label:'Chuyển khoản · Demo',description:'Kiểm thử chuyển khoản bằng API hiện có, không thu tiền thật.'},{value:'CASH',label:'Tiền mặt',description:'ADMIN/PO xác nhận đã thu đủ tiền trước khi duyệt đơn.'}];
export function PaymentPage({id}:{id:number}){
 const search=useSearchParams();const orderId=Number(search.get('orderId'));const router=useRouter();const receipt=useReceipt(orderId);const order=useOrder(orderId,receipt.data?.expiresAt);const pay=usePayMethod(orderId);const countdown=useCountdown(receipt.data?.expiresAt);const [choice,setChoice]=useState<PaymentMethod>('VNPAY');const [bankCode,setBankCode]=useState('VNBANK');
 const refetch=order.refetch;useEffect(()=>{if(countdown.expired)void refetch();},[countdown.expired,refetch]);
 if(!Number.isSafeInteger(id)||id<1||!Number.isSafeInteger(orderId)||orderId<1)return <Empty description="Mã giao dịch không hợp lệ. Hãy mở thanh toán từ trang đơn hàng."/>;
 if(order.isPending||receipt.isPending)return <Skeleton active/>;if(!order.data)return <ErrorNotice error={order.error} retry={()=>order.refetch()}/>;
 const o=order.data;const match=receipt.data?.paymentId===id&&receipt.data.orderId===orderId;const selected=methods.find(m=>m.value===o.paymentMethod)?.value??choice;const locked=Boolean(o.paymentMethod);const waiting=o.status==='AWAITING_PAYMENT';const allowed=match&&waiting&&!countdown.expired&&receipt.data!.amount===o.totalAmount;
 async function submit(){try{const url=await pay.mutateAsync({method:selected,bankCode});if(url){window.location.assign(url);return;}if(selected!=='CASH')router.replace(`/orders/${orderId}`);}catch{void order.refetch();}}
 return <section className={`${styles.panel} ${styles.paymentPanel}`}><p className={styles.eyebrow}>THANH TOÁN</p><h1>Thanh toán đơn #{orderId}</h1><OrderBadge status={o.status}/><ErrorNotice error={order.error} retry={()=>order.refetch()}/><ErrorNotice error={pay.error}/>
 {!match?<Alert type="warning" title="Không tìm thấy biên nhận phù hợp" description="Mở lại từ đơn hàng trên thiết bị đã tạo giao dịch để khôi phục biên nhận."/>:<><div className={styles.receiptGrid}><p>Mã giao dịch<strong>#{id}</strong></p><p>Số tiền<strong>{formatMoney(o.totalAmount)}</strong></p><p>Hạn thanh toán<strong>{formatDateTime(receipt.data!.expiresAt,'vietnam')}</strong></p></div>{waiting&&<div className={styles.countdown}>{countdown.text}</div>}
 {!waiting?<Alert type={o.status==='CANCELLED'?'warning':'success'} title="Đơn đã kết thúc bước thanh toán" description="Xem kết quả được hệ thống xác nhận tại trang đơn hàng."/>:countdown.expired?<Alert type="warning" title="Giao dịch đã hết hạn" description="Tải lại đơn hàng để kiểm tra trạng thái. Không tiếp tục thanh toán."/>:!allowed?<Alert type="error" title="Số tiền giao dịch không khớp" description="Tải lại đơn hàng và biên nhận trước khi thanh toán."/>:<><div className={payStyles.methods} role="radiogroup" aria-label="Phương thức thanh toán">{methods.map(m=><label className={payStyles.method} key={m.value}><input type="radio" name="payment-method" value={m.value} checked={selected===m.value} disabled={locked||pay.isPending} onChange={()=>setChoice(m.value)}/><span><strong>{m.label}</strong><small>{m.description}</small></span></label>)}</div>
 {selected==='VNPAY'&&<div className={payStyles.channel}><label htmlFor="vnpay-channel">Kênh thanh toán VNPay</label><Select id="vnpay-channel" value={bankCode} onChange={setBankCode} disabled={pay.isPending} options={[{value:'VNBANK',label:'Thẻ ATM / Ngân hàng nội địa'},{value:'INTCARD',label:'Thẻ quốc tế'},{value:'',label:'Chọn tại VNPay'}]}/></div>}
 {selected==='CASH'&&locked?<Alert className={payStyles.cash} type="info" showIcon title="Chờ xác nhận thu tiền mặt" description="Liên hệ cửa hàng và thanh toán trước hạn giao dịch. ADMIN/PO sẽ xác nhận đã thu đủ tiền; sau đó đơn mới được duyệt."/>:<Tooltip title="Phương thức được giữ cố định khi gửi yêu cầu để tránh xử lý trùng giao dịch."><Popconfirm title={selected==='CASH'?'Chọn tiền mặt và chờ cửa hàng xác nhận thu tiền?':selected==='VNPAY'?'Tiếp tục tại cổng VNPay?':'Xác nhận thanh toán demo? Không thu tiền thật.'} onConfirm={submit} disabled={pay.isPending}><Button className={payStyles.submit} block type="primary" loading={pay.isPending}>{selected==='CASH'?'Chọn thanh toán tiền mặt':selected==='VNPAY'?'Thanh toán qua VNPay':'Thanh toán demo'}</Button></Popconfirm></Tooltip>}
 </> }</>}
 <Button block className={styles.spaced} loading={order.isFetching} onClick={()=>void order.refetch()}>Kiểm tra trạng thái</Button><p><Link href={`/orders/${orderId}`}>← Quay lại đơn hàng</Link></p></section>;
}
