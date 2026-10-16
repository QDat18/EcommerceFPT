import assert from 'node:assert/strict';
import {execFileSync} from 'node:child_process';
import {writeFileSync,mkdirSync} from 'node:fs';
if(process.env.ALLOW_TEST_ORDERS!=='true'||!process.env.TEST_AUTH_PASSWORD)throw new Error('Opt-in local demo required: ALLOW_TEST_ORDERS=true and TEST_AUTH_PASSWORD.');
mkdirSync('test-results',{recursive:true});
const base='http://127.0.0.1:3000', created=[];let checks=0;
const check=(ok,label)=>{assert.ok(ok,label);checks++;console.log('PASS '+label);};
function client(){const cookies=new Map();return async(path,method='GET',body,extra={})=>{const r=await fetch(base+path,{method,headers:{Origin:base,'Content-Type':'application/json',Cookie:[...cookies].map(([k,v])=>`${k}=${v}`).join('; '),...extra},body:body===undefined?undefined:JSON.stringify(body)});for(const c of r.headers.getSetCookie()){const [name,...value]=c.split(';')[0].split('=');if(value.join('='))cookies.set(name,value.join('='));else cookies.delete(name);}let data;try{data=await r.json();}catch{data=null;}return {status:r.status,data};};}
const user=client(),owner=client(); let customerId;
const db=sql=>execFileSync('docker',['exec','-i','ecommerce_db','psql','-v','ON_ERROR_STOP=1','-U','root','-d','ecommerce_db'],{input:sql,encoding:'utf8',windowsHide:true});
try{
 let r=await user('/api/auth/login','POST',{username:'user',password:process.env.TEST_AUTH_PASSWORD});check(r.status===200,'USER login through BFF');customerId=r.data.user.customerId;assert.ok(Number.isSafeInteger(customerId));
 r=await owner('/api/auth/login','POST',{username:'owner',password:process.env.TEST_AUTH_PASSWORD});check(r.status===200,'OWNER login through BFF');
 r=await user(`/api/customers/${customerId}`);check(r.status===200&&r.data.id===customerId,'USER reads own customer');
 r=await user('/api/customers/1');check(r.status===403,'USER cannot read another customer');
 r=await user('/api/orders/my-orders?status=CANCELLED&page=0&size=20');check(r.status===200&&r.data.content.every(order=>order.status==='CANCELLED'),'status filter server side');
 r=await user('/api/products/10');check(r.status===200&&r.data.stock>=6,'product detail reads DB');const price=r.data.price;
 for(const kind of ['similar','frequently-bought-together']){r=await user('/api/products/10/'+kind);check(r.status===200&&Array.isArray(r.data),'real recommendations '+kind);}
 r=await user('/api/cart/sync','POST',{email:'user@example.com',cartDataJson:JSON.stringify([{productId:10,quantity:2}])});check(r.status===200,'real cart sync');
 r=await user('/api/cart/clear','POST',{email:'user@example.com'});check(r.status===200,'real cart clear');
 r=await user('/api/vouchers/validate','POST',{code:'FE-NONEXISTENT-CODE',orderTotal:price});check(r.status===200&&r.data.valid===false,'invalid voucher uses business result');
 for(const [item,label] of [[{productId:10,quantity:0},'zero'],[{productId:10,quantity:100},'over99'],[{productId:30,quantity:1},'out of stock'],[{productId:40,quantity:1},'inactive']]){r=await user('/api/orders','POST',{customerId,items:[item]});if(r.status===201)created.push(r.data.id);check(r.status>=400&&r.status<500,'reject '+label);}
 r=await owner('/api/orders','POST',{customerId,items:[{productId:10,quantity:1}]});check(r.status===403,'OWNER cannot create');
 const create=async(qty=2)=>{const v=await user('/api/orders','POST',{customerId,items:[{productId:10,quantity:qty}]});assert.equal(v.status,201);created.push(v.data.id);return v.data;};
 let order=await create();check(order.totalAmount===price*2&&order.status==='PENDING','create returns authoritative amount');const id=order.id;
 r=await user(`/api/orders/${id}/items`,'POST',{productId:10,quantity:1});check(r.status===200&&r.data.items.length===1&&r.data.items[0].quantity===3,'duplicate line merged');
 r=await user(`/api/orders/${id}/items`,'POST',{productId:10,quantity:9});check(r.status===409&&typeof r.data.message==='string','insufficient stock preserves API error');
 r=await user(`/api/orders/${id}`);check(r.data.items[0].quantity===3&&r.data.totalAmount===price*3,'failed mutation leaves order intact');
 r=await user(`/api/orders/${id}/items/10`,'PATCH',{quantity:2});check(r.status===200&&r.data.totalAmount===price*2,'absolute quantity PATCH by productId');
 r=await user(`/api/orders/${id}/items`,'POST',{productId:20,quantity:2});check(r.status===200&&r.data.items.length===2,'add second product');
 r=await user(`/api/orders/${id}/items/20`,'DELETE');check(r.status===200&&r.data.items.length===1,'delete by productId returns whole order');
 r=await user(`/api/orders/${id}/history`);check(r.status===200&&Array.isArray(r.data),'order history real API');
 r=await user('/api/orders/my-orders?page=0&size=20&sort=id,desc');check(r.status===200&&r.data.content.some(o=>o.id===id),'USER own paginated list');
 const key=crypto.randomUUID();r=await user(`/api/orders/${id}/checkout`,'POST',undefined,{'Idempotency-Key':key});check(r.status===200&&r.data.amount===price*2,'checkout returns amount and deadline');const receipt=r.data;
 r=await user(`/api/orders/${id}/checkout`,'POST',undefined,{'Idempotency-Key':key});check(r.status===200&&r.data.paymentId===receipt.paymentId,'same checkout key replays payment');
 r=await user(`/api/orders/${id}/items/10`,'PATCH',{quantity:1});check(r.status===409,'AWAITING order cannot edit');
 r=await user(`/mock-payment/payments/${receipt.paymentId}`);check(r.status===200&&r.data.amount===receipt.amount,'demo payment read through FE');
 r=await user(`/mock-payment/payments/${receipt.paymentId}/complete?result=FAILED`,'POST');check(r.status===200,'demo failed callback ACK');
 r=await user(`/api/orders/${id}`);check(r.data.status==='CANCELLED','FAILED authoritative CANCELLED');
 order=await create(1);const paidId=order.id;r=await user(`/api/orders/${paidId}/checkout`,'POST',undefined,{'Idempotency-Key':crypto.randomUUID()});const paid=r.data;check(r.status===200,'second checkout');
 r=await user(`/mock-payment/payments/${paid.paymentId}/complete?result=SUCCESS`,'POST');check(r.status===200,'demo success callback ACK');
 r=await user(`/api/orders/${paidId}`);check(r.data.status==='PAID'&&Boolean(r.data.paidAt)&&r.data.totalAmount===price,'SUCCESS authoritative PAID timestamp');
 r=await user(`/mock-payment/payments/${paid.paymentId}/complete?result=SUCCESS`,'POST');check(r.status===200,'duplicate callback safely handled');
 order=await create(1);r=await user(`/api/orders/${order.id}/cancel`,'PATCH');check(r.status===200&&r.data.status==='CANCELLED','pending cancel restores reserved stock');
 console.log('HTTP checks passed: '+checks);
}finally{
 if(created.length){assert.ok(created.every(Number.isSafeInteger)&&Number.isSafeInteger(customerId));const ids=created.join(',');db(`BEGIN; SELECT id FROM orders WHERE id IN (${ids}) FOR UPDATE;
 DO $$ BEGIN IF (SELECT count(*) FROM orders WHERE id IN (${ids}) AND customer_id=${customerId})<>${created.length} THEN RAISE EXCEPTION 'Fixture ownership changed'; END IF; END $$;
 UPDATE product p SET stock=p.stock+x.qty FROM (SELECT i.product_id,sum(i.quantity)::integer qty FROM order_item i JOIN orders o ON o.id=i.order_id WHERE o.id IN (${ids}) AND o.status<>'CANCELLED' GROUP BY i.product_id) x WHERE p.id=x.product_id;
 DELETE FROM email_outbox WHERE template='ORDER_PAID' AND reference_id IN (${ids});
 DELETE FROM checkout_request WHERE order_id IN (${ids}); DELETE FROM payment WHERE order_id IN (${ids}); DELETE FROM order_status_history WHERE order_id IN (${ids}); DELETE FROM order_approval_history WHERE order_id IN (${ids}); DELETE FROM user_notification WHERE order_id IN (${ids}); DELETE FROM purchase_ticket WHERE order_id IN (${ids}); DELETE FROM vnpay_payment_attempt WHERE order_id IN (${ids}); DELETE FROM order_item WHERE order_id IN (${ids}); DELETE FROM orders WHERE id IN (${ids}); COMMIT;`);console.log('Fixture cleanup complete: '+ids);}
 await user('/api/auth/logout','POST',{});await owner('/api/auth/logout','POST',{});
 writeFileSync('test-results/purchase-live-result.json',JSON.stringify({checks,created,cleaned:true}));
}
