import test from 'node:test';
import assert from 'node:assert/strict';
import { normalizeSearch, rankProducts } from '../src/features/products/search-ranking.ts';
const item=(id,name,price)=>({id,name,price,stock:1,status:'ACTIVE'});
test('exact then prefix then word match; price descending within same relevance',()=>{const list=[item(1,'Ốp lưng iPhone',900),item(2,'iPhone 16',100),item(3,'iPhone',1),item(4,'iPhone 13',50),item(5,'XiPhone',1000)];assert.deepEqual(rankProducts(list,'iphone').map(p=>p.id),[3,2,4,1,5]);});
test('Vietnamese accent/case/spacing normalize consistently',()=>{assert.equal(normalizeSearch('  ỐP   LƯNG ĐẸP '),'op lung dep');assert.deepEqual(rankProducts([item(1,'Ốp lưng',1),item(2,'Ốp lưng iPhone',9)],'OP LUNG').map(p=>p.id),[1,2]);});
test('exclude unmatched and empty, preserve source and stable ties',()=>{const list=[item(2,'Mac',1),item(1,'Mac',1),item(3,'iPad',9)];assert.deepEqual(rankProducts(list,'MAC').map(p=>p.id),[1,2]);assert.deepEqual(list.map(p=>p.id),[2,1,3]);assert.deepEqual(rankProducts(list,''),[]);assert.deepEqual(rankProducts(list,'xyz'),[]);});
