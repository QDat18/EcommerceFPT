// Deterministic backend stub: no real database, credentials, or backend changes.
import { createServer } from 'node:http';
import { spawn } from 'node:child_process';
import assert from 'node:assert/strict';
const base='http://127.0.0.1:3001'; let mode='ok', rotations=0, serial=0;
const access=new Map(), refresh=new Map();
function issue(role){const user={userId:role==='ADMIN'?1:2,customerId:role==='ADMIN'?null:2,username:role.toLowerCase(),role,fullName:'Test',email:null,phone:null,status:'ACTIVE'};const token=()=>Buffer.from('header').toString('base64url')+'.'+Buffer.from(JSON.stringify({exp:Math.floor(Date.now()/1000)+900,n:++serial})).toString('base64url')+'.signature';const a=token(),r=token();access.set(a,user);refresh.set(r,user);return {...user,accessToken:a,refreshToken:r,tokenType:'Bearer'};}
const stub=createServer(async(req,res)=>{let text='';for await(const chunk of req)text+=chunk;const body=text?JSON.parse(text):{};const json=(status,data)=>{res.writeHead(status,{'Content-Type':'application/json'});res.end(JSON.stringify(data));};
 if(req.url==='/api/auth/login'){if(body.username==='disabled')return json(403,{message:'Tài khoản đã bị vô hiệu hóa.'});return json(200,issue(body.username==='admin'?'ADMIN':'USER'));}
 if(req.url==='/api/auth/refresh'){rotations++;if(mode==='refresh503')return json(503,{code:'AUTHENTICATION_UNAVAILABLE',message:'Tạm không thể xác thực.'});if(mode==='refresh401'||!refresh.has(body.refreshToken))return json(401,{message:'Refresh token không hợp lệ.'});const user=refresh.get(body.refreshToken);refresh.delete(body.refreshToken);return json(200,issue(user.role));}
 if(req.url==='/api/auth/logout'){if(mode==='logout503')return json(503,{message:'Thu hồi phiên tạm không khả dụng.'});return json(200,{message:'Đã đăng xuất.'});}
 if(mode==='resource503')return json(503,{message:'Dịch vụ tạm ngừng.'});
 const user=access.get((req.headers.authorization??'').replace('Bearer ',''));
 if(mode==='disabled401')return json(401,{code:'ACCOUNT_DISABLED',message:'Tài khoản đã bị vô hiệu hóa.'});
 if(!user||mode==='always401')return json(401,{code:'INVALID_TOKEN',message:'Token không hợp lệ.'});
 if(req.url.startsWith('/api/admin')&&user.role!=='ADMIN')return json(403,{message:'Không có quyền.'});return json(200,{allowed:true});
});
await new Promise(resolve=>stub.listen(18081,'127.0.0.1',resolve));
const next=spawn(process.execPath,['node_modules/next/dist/bin/next','start','--port','3001','--hostname','127.0.0.1'],{env:{...process.env,BE_API_URL:'http://127.0.0.1:18081'},stdio:'ignore',windowsHide:true});
const jar=new Map(); let checks=0;
async function req(path,body){const headers={Origin:base,'Content-Type':'application/json',Cookie:[...jar].map(([k,v])=>k+'='+v).join('; ')};const response=await fetch(base+path,{headers,method:body===undefined?'GET':'POST',body:body===undefined?undefined:JSON.stringify(body)});for(const cookie of response.headers.getSetCookie()){const [name,value]=cookie.split(';')[0].split('=');if(value)jar.set(name,value);else jar.delete(name);}const data=await response.json();return {response,data};}
const check=(condition,label)=>{assert.ok(condition,label);checks++;console.log('PASS '+label);};
try {
 let ready=false;for(let i=0;i<40;i++){try { await fetch(base+'/api/auth/session');ready=true;break; }catch {await new Promise(r=>setTimeout(r,200));}}assert.ok(ready,'Next test server starts');
 let result=await req('/api/auth/login',{username:'admin',password:'test'});check(result.data.user.role==='ADMIN','ADMIN profile supported');check(result.response.headers.getSetCookie().every(v=>/Secure/i.test(v)&&/HttpOnly/i.test(v)),'production cookies Secure and HttpOnly');
 result=await req('/api/admin/dashboard');check(result.response.status===200,'ADMIN can access backend resource');
 result=await req('/api/cart/clear',{email:'test@example.test'});check(result.response.status===200,'POST cart clear reaches backend through BFF');
 result=await req('/api/cart/sync',{email:'test@example.test',cartDataJson:'[]'});check(result.response.status===200,'POST cart sync reaches backend through BFF');
 result=await req('/api/cart/clear');check(result.response.status===404,'GET cart clear remains unsupported');
 result=await req('/api/cart/unknown',{});check(result.response.status===404,'unknown cart routes remain blocked');

 await req('/api/auth/login',{username:'user',password:'test'}); const before403=rotations;result=await req('/api/admin/dashboard');check(result.response.status===403&&rotations===before403,'403 does not trigger refresh');
 const before=rotations; const parallel=await Promise.all(Array.from({length:5},()=>req('/api/auth/session')));check(parallel.every(v=>v.response.status===200)&&rotations===before+1,'five concurrent session requests rotate only once');
 mode='resource503';const before503=rotations;result=await req('/api/products');check(result.response.status===503&&rotations===before503&&jar.has('ec_refresh'),'resource 503 preserves session without refresh');
 mode='refresh503';result=await req('/api/auth/session');check(result.response.status===503&&jar.has('ec_refresh'),'refresh 503 preserves recoverable session');
 jar.delete('ec_access');result=await req('/api/auth/logout',{});check(result.response.status===503&&jar.size===0,'logout with missing access and unavailable refresh reports failure and clears cookies');
 mode='ok';await req('/api/auth/login',{username:'user',password:'test'});mode='disabled401';const beforeDisabled=rotations;result=await req('/api/products');check(result.response.status===401&&rotations===beforeDisabled&&jar.size===0,'disabled account does not refresh and clears session');
 mode='ok';await req('/api/auth/login',{username:'user',password:'test'});mode='always401';const beforeRetry=rotations;result=await req('/api/products');check(result.response.status===401&&rotations===beforeRetry+1&&jar.size===0,'resource retries once then clears invalid session');
 mode='ok';await req('/api/auth/login',{username:'user',password:'test'});mode='refresh401';result=await req('/api/auth/session');check(result.response.status===401&&jar.size===0,'invalid refresh clears cookies');
 mode='ok';await req('/api/auth/login',{username:'user',password:'test'});mode='logout503';result=await req('/api/auth/logout',{});check(result.response.status===503&&jar.size===0,'failed backend logout clears local session and preserves error');
 result=await req('/api/auth/login',{username:'disabled',password:'test'});check(result.response.status===403&&result.data.message==='Tài khoản đã bị vô hiệu hóa.','disabled login preserves backend message');
 console.log('BFF deterministic checks passed: '+checks);
} finally {next.kill();await new Promise(resolve=>stub.close(resolve));}
