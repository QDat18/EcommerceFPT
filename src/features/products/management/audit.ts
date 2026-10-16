'use client';

import type { Product } from '../types';

export type ProductAction =
  | 'CREATE'
  | 'UPDATE'
  | 'IMAGE_UPLOAD'
  | 'DEACTIVATE'
  | 'ACTIVATE'
  | 'IMPORT';

export interface ProductFieldChange {
  field: string;
  fieldLabel: string;
  oldValue: string | number | null | undefined;
  newValue: string | number | null | undefined;
  rawOldValue?: number;
  rawNewValue?: number;
}

export type ProductActorRole = 'Admin' | 'PO';

export interface ProductAuditEntry {
  id: string;
  productId: number;
  productName: string;
  action: ProductAction;
  actionLabel: string;
  actorUsername: string;
  actorRole: ProductActorRole;
  timestamp: string; // ISO string
  summary: string;
  changes?: ProductFieldChange[];
}

const STORAGE_KEY = 'ec_product_audit_history_v1';

export const ACTION_CONFIG: Record<
  ProductAction,
  { label: string; color: string; badgeColor: string }
> = {
  CREATE: { label: 'Tạo sản phẩm', color: 'green', badgeColor: '#22c55e' },
  UPDATE: { label: 'Cập nhật thông tin', color: 'blue', badgeColor: '#3b82f6' },
  IMAGE_UPLOAD: { label: 'Cập nhật hình ảnh', color: 'purple', badgeColor: '#a855f7' },
  DEACTIVATE: { label: 'Ngừng bán', color: 'red', badgeColor: '#ef4444' },
  ACTIVATE: { label: 'Mở bán lại', color: 'cyan', badgeColor: '#06b6d4' },
  IMPORT: { label: 'Nhập từ CSV', color: 'geekblue', badgeColor: '#6366f1' },
};

/**
 * Chuẩn hoá vai trò tác nhân: chỉ hiển thị 'Admin' hoặc 'PO'
 */
export function normalizeRole(role?: string, username?: string): ProductActorRole {
  const r = (role || '').toUpperCase();
  const u = (username || '').toLowerCase();
  if (r === 'ADMIN' || r === 'ROLE_ADMIN' || u === 'admin') {
    return 'Admin';
  }
  return 'PO';
}

/**
 * Xây dựng thông điệp tóm tắt chi tiết, thể hiện rõ số lượng thêm/bớt tồn kho, điều chỉnh giá, đổi trạng thái
 */
export function buildAuditSummary(
  action: ProductAction,
  changes: ProductFieldChange[] = [],
  productName?: string
): string {
  if (action === 'CREATE') {
    const stockChange = changes.find((c) => c.field === 'stock');
    const priceChange = changes.find((c) => c.field === 'price');
    const stockVal = stockChange?.newValue ?? 0;
    const priceVal = priceChange?.newValue ? `, giá bán ${priceChange.newValue}` : '';
    return `Tạo mới sản phẩm "${productName || ''}" (Tồn kho ban đầu: ${stockVal} sản phẩm${priceVal})`;
  }

  if (action === 'DEACTIVATE') {
    return 'Ngừng bán sản phẩm (chuyển trạng thái sang INACTIVE)';
  }

  if (action === 'ACTIVATE') {
    return 'Mở bán lại sản phẩm trên cửa hàng (chuyển trạng thái sang ACTIVE)';
  }

  if (action === 'IMAGE_UPLOAD' && changes.length === 1 && changes[0].field === 'image') {
    return `Cập nhật hình ảnh sản phẩm mới (${changes[0].newValue})`;
  }

  if (changes.length > 0) {
    const messages: string[] = [];

    for (const change of changes) {
      if (change.field === 'stock') {
        const oldStock = Number(change.rawOldValue ?? change.oldValue);
        const newStock = Number(change.rawNewValue ?? change.newValue);
        if (!isNaN(oldStock) && !isNaN(newStock)) {
          const diff = newStock - oldStock;
          if (diff > 0) {
            messages.push(`Thêm ${diff} sản phẩm vào tồn kho (tăng từ ${oldStock} lên ${newStock})`);
          } else if (diff < 0) {
            messages.push(`Giảm ${Math.abs(diff)} sản phẩm trong tồn kho (từ ${oldStock} xuống ${newStock})`);
          } else {
            messages.push(`Cập nhật tồn kho: ${newStock} sản phẩm`);
          }
        } else {
          messages.push(`Cập nhật tồn kho: ${change.oldValue} → ${change.newValue}`);
        }
      } else if (change.field === 'price') {
        const oldPriceNum = Number(change.rawOldValue);
        const newPriceNum = Number(change.rawNewValue);
        if (!isNaN(oldPriceNum) && !isNaN(newPriceNum)) {
          const diff = newPriceNum - oldPriceNum;
          if (diff > 0) {
            messages.push(`Tăng giá bán từ ${change.oldValue} lên ${change.newValue} (+${diff.toLocaleString('vi-VN')} ₫)`);
          } else if (diff < 0) {
            messages.push(`Giảm giá bán từ ${change.oldValue} xuống ${change.newValue} (-${Math.abs(diff).toLocaleString('vi-VN')} ₫)`);
          } else {
            messages.push(`Cập nhật giá bán: ${change.newValue}`);
          }
        } else {
          messages.push(`Điều chỉnh giá bán từ ${change.oldValue} thành ${change.newValue}`);
        }
      } else if (change.field === 'name') {
        messages.push(`Đổi tên sản phẩm từ "${change.oldValue}" thành "${change.newValue}"`);
      } else if (change.field === 'categoryId') {
        messages.push(`Chuyển sang danh mục "${change.newValue}" (danh mục cũ: "${change.oldValue}")`);
      } else if (change.field === 'status') {
        messages.push(`Đổi trạng thái: ${change.oldValue} → ${change.newValue}`);
      } else if (change.field === 'image') {
        messages.push(`Đổi ảnh đại diện (${change.newValue})`);
      } else {
        messages.push(`Cập nhật ${change.fieldLabel}: ${change.oldValue} → ${change.newValue}`);
      }
    }

    return messages.join(' · ');
  }

  return 'Cập nhật thông tin sản phẩm.';
}

function readLogsFromStorage(): ProductAuditEntry[] {
  if (typeof window === 'undefined') return [];
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

function writeLogsToStorage(logs: ProductAuditEntry[]): void {
  if (typeof window === 'undefined') return;
  try {
    const trimmed = logs.slice(0, 500);
    localStorage.setItem(STORAGE_KEY, JSON.stringify(trimmed));
  } catch {
    // storage quota or private browsing
  }
}

export function recordProductAudit(
  entry: Omit<ProductAuditEntry, 'id' | 'timestamp' | 'actionLabel'>
): ProductAuditEntry {
  const fullEntry: ProductAuditEntry = {
    ...entry,
    actorRole: normalizeRole(entry.actorRole, entry.actorUsername),
    id: `audit_${Date.now()}_${Math.random().toString(36).slice(2, 7)}`,
    actionLabel: ACTION_CONFIG[entry.action]?.label || entry.action,
    timestamp: new Date().toISOString(),
  };

  const logs = readLogsFromStorage();
  logs.unshift(fullEntry);
  writeLogsToStorage(logs);
  return fullEntry;
}

export function getProductAuditHistory(
  productId: number,
  fallbackProduct?: Product | null
): ProductAuditEntry[] {
  const allLogs = readLogsFromStorage();
  const productLogs = allLogs
    .filter((log) => log.productId === productId)
    .map((log) => ({
      ...log,
      actorRole: normalizeRole(log.actorRole, log.actorUsername),
    }));

  const result: ProductAuditEntry[] = [...productLogs];

  if (fallbackProduct) {
    const ownerName = fallbackProduct.ownerUsername || 'admin';
    const role = normalizeRole(undefined, ownerName);

    // If no logs recorded yet, synthesize update log if updatedAt !== createdAt
    if (result.length === 0 && fallbackProduct.updatedAt && fallbackProduct.updatedAt !== fallbackProduct.createdAt) {
      result.push({
        id: `synth_upd_${fallbackProduct.id}`,
        productId: fallbackProduct.id,
        productName: fallbackProduct.name,
        action: 'UPDATE',
        actionLabel: 'Cập nhật thông tin',
        actorUsername: ownerName,
        actorRole: role,
        timestamp: fallbackProduct.updatedAt,
        summary: `Cập nhật thông tin sản phẩm (Tồn kho hiện tại: ${fallbackProduct.stock} sản phẩm, Trạng thái: ${fallbackProduct.status === 'ACTIVE' ? 'Đang bán' : 'Ngừng bán'}).`,
      });
    }

    // Baseline creation log if no CREATE action is recorded yet
    const hasCreate = result.some((log) => log.action === 'CREATE');
    if (!hasCreate && fallbackProduct.createdAt) {
      result.push({
        id: `synth_create_${fallbackProduct.id}`,
        productId: fallbackProduct.id,
        productName: fallbackProduct.name,
        action: 'CREATE',
        actionLabel: 'Tạo sản phẩm ban đầu',
        actorUsername: ownerName,
        actorRole: role,
        timestamp: fallbackProduct.createdAt,
        summary: `Tạo mới sản phẩm "${fallbackProduct.name}" (Tồn kho ban đầu: ${fallbackProduct.stock} sản phẩm, Danh mục: ${fallbackProduct.categoryName || 'Apple'}).`,
      });
    }
  }

  return result.sort((a, b) => new Date(b.timestamp).getTime() - new Date(a.timestamp).getTime());
}

export function getLatestProductAudit(
  productId: number,
  fallbackProduct?: Product | null
): ProductAuditEntry | null {
  const history = getProductAuditHistory(productId, fallbackProduct);
  return history.length > 0 ? history[0] : null;
}
