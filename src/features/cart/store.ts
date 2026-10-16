'use client';
import { create } from 'zustand';
export interface CartLine { productId: number; quantity: number; }
interface CartState { owner: number | null; ready: boolean; storageError: string | null; lines: CartLine[]; load: (owner: number | null) => void; set: (productId: number, quantity: number) => void; clear: () => void; }
function save(owner: number | null, lines: CartLine[]) { try { if (owner) localStorage.setItem(`ec-cart:${owner}`, JSON.stringify(lines)); return null; } catch { return 'Chưa lưu được giỏ trên thiết bị. Giỏ hiện tại vẫn sử dụng được nhưng có thể mất khi tải lại trang.'; } }
export const useCartStore = create<CartState>((set, get) => ({ owner: null, ready: false, storageError: null, lines: [],
  load: owner => { if (get().ready && get().owner === owner) return; let lines: CartLine[] = [];
    try { const data: unknown = owner ? JSON.parse(localStorage.getItem(`ec-cart:${owner}`) ?? '[]') : [];
      if (Array.isArray(data)) lines = data.filter((line): line is CartLine => Boolean(line && Number.isSafeInteger(line.productId) && line.productId > 0 && Number.isInteger(line.quantity) && line.quantity >= 1 && line.quantity <= 99)).filter((line, i, all) => all.findIndex(value => value.productId === line.productId) === i);
    } catch { /* Corrupt local state is discarded; never invent products. */ } set({ owner, lines, ready: true, storageError: null }); },
  set: (productId, quantity) => { if (!Number.isSafeInteger(productId) || productId < 1 || !Number.isInteger(quantity) || quantity < 0 || quantity > 99) throw new Error('Số lượng phải là số nguyên từ 1 đến 99.');
    const current = get(); if (!current.owner) throw new Error('Vui lòng đăng nhập trước khi thêm giỏ hàng.');
    const lines = current.lines.filter(line => line.productId !== productId); if (quantity > 0) lines.push({ productId, quantity }); set({ lines, storageError: save(current.owner, lines) }); },
  clear: () => { set({ lines: [], storageError: save(get().owner, []) }); },
}));
