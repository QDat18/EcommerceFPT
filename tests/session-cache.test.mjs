import test from 'node:test';
import assert from 'node:assert/strict';
import { QueryClient, QueryObserver } from '@tanstack/react-query';
import { replaceSession, sessionKey } from '../src/features/auth/session-cache.ts';
const user={userId:2,customerId:2,username:'user',role:'USER',fullName:'User',email:null,phone:null,status:'ACTIVE'};
test('login and logout reach the same mounted session observer; private cache is removed',async()=>{
 const client=new QueryClient();client.setQueryData(sessionKey,{user:null});client.setQueryData(['orders'],['private']);
 const original=client.getQueryCache().find({queryKey:sessionKey});const observer=new QueryObserver(client,{queryKey:sessionKey,enabled:false});const identities=[];const unsubscribe=observer.subscribe(result=>identities.push(result.data.user?.userId??null));
 await replaceSession(client,{user});assert.equal(client.getQueryCache().find({queryKey:sessionKey}),original);assert.equal(observer.getCurrentResult().data.user.userId,2);assert.equal(client.getQueryData(['orders']),undefined);
 await replaceSession(client,{user:null});assert.equal(observer.getCurrentResult().data.user,null);assert.deepEqual(identities,[2,null]);unsubscribe();client.clear();
});
test('cancel a stale pending session request before applying login identity',async()=>{
 const client=new QueryClient();let resolve;const pending=client.fetchQuery({queryKey:sessionKey,queryFn:()=>new Promise(done=>{resolve=done;})}).catch(()=>{});
 await replaceSession(client,{user});resolve({user:null});await pending;assert.equal(client.getQueryData(sessionKey).user.userId,2);client.clear();
});
