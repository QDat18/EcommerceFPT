// Integration smoke: creates one clearly named dev account. Never prints credentials or tokens.
import assert from 'node:assert/strict';
import { randomBytes } from 'node:crypto';
if (process.env.ALLOW_TEST_ACCOUNT !== 'true') throw new Error('Set ALLOW_TEST_ACCOUNT=true only after explicit authorization to create a local USER test account.');
const base = process.env.FE_TEST_URL ?? 'http://127.0.0.1:3000';
const cookies = new Map(); let checks = 0;
async function request(path, body, options = {}) {
 const headers = { Origin: base, ...options.headers }; if(cookies.size) headers.Cookie=[...cookies].map(([k,v])=>k+'='+v).join('; ');
 const response=await fetch(base+path,{method:body===undefined?'GET':'POST', ...options, headers: body===undefined?headers:{'Content-Type':'application/json',...headers}, body:body===undefined?undefined:JSON.stringify(body)});
 for(const cookie of response.headers.getSetCookie()){const pair=cookie.split(';')[0];const index=pair.indexOf('='); if(pair.slice(index+1))cookies.set(pair.slice(0,index),pair.slice(index+1));else cookies.delete(pair.slice(0,index));}
 const text=await response.text(); let data; try { data=JSON.parse(text); } catch { data=text; }
 return {response,data};
}
function check(condition,label){assert.ok(condition,label); checks++; console.log('PASS '+label);}
let result=await request('/api/auth/session'); check(result.response.status===200&&result.data.user===null,'anonymous session');
result=await request('/api/auth/login',{username:'dummy',password:'dummy'},{headers:{Origin:'https://untrusted.invalid'}});check(result.response.status===403&&result.data.code==='CSRF_REJECTED','cross origin rejected');
result=await request('/api/auth/register',{username:'x',email:'bad',phone:'bad',password:'bad'});check(result.response.status===400&&['username','email','phone','password'].every(k=>k in result.data.errors),'registration field errors');
const suffix=Date.now().toString(36)+randomBytes(3).toString('hex'); const username='feauth'+suffix;
const account={username,password:'FeAuth123!'+randomBytes(8).toString('hex'),fullName:'FE Auth Integration Test',email:username+'@example.com',phone:'0901234567'};
result=await request('/api/auth/register',account);check(result.response.status===201&&typeof result.data==='string','real BE registration 201 text');
result=await request('/api/auth/register',account);check(result.response.status===409&&result.data.errors.username&&result.data.errors.email,'real BE duplicate username and email fields');
result=await request('/api/auth/login',{username,password:'WrongPassword1!'});check(result.response.status===401,'real BE bad credentials');
result=await request('/api/auth/login',account);check(result.response.status===200&&result.data.user.role==='USER'&&result.data.user.customerId,'real USER login and customer identity');
check(!('accessToken' in result.data)&&!('refreshToken' in result.data)&&!('accessToken' in result.data.user),'no tokens exposed in browser JSON');
check(result.response.headers.getSetCookie().length===2&&result.response.headers.getSetCookie().every(v=>/HttpOnly/i.test(v)&&/SameSite=lax/i.test(v)),'HttpOnly SameSite cookies');
result=await request('/api/admin/dashboard');check(result.response.status===403,'BE denies USER admin resource');
result=await request('/api/customers');check(result.response.status===403,'BE denies USER customer list');
const sessions=await Promise.all(Array.from({length:5},()=>request('/api/auth/session')));check(sessions.every(v=>v.response.status===200&&v.data.user.username===username),'concurrent session restore and refresh rotation');
cookies.set('ec_access','expired-test-token'); result=await request('/api/products?page=0&size=1');check(result.response.status===200,'invalid access refreshes and retries resource once');
const access=cookies.get('ec_access'); result=await request('/api/auth/logout',{});check(result.response.status===200&&cookies.size===0,'logout clears browser cookies');
result=await request('/api/auth/session');check(result.data.user===null,'session remains anonymous after logout');
const revoked=await fetch('http://localhost:8080/api/products',{headers:{Authorization:'Bearer '+access}});check(revoked.status===401,'backend revokes old access token after logout');
console.log('HTTP auth checks passed: '+checks+'. One FE Auth Integration Test USER account created in local database.');
