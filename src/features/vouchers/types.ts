export interface Voucher {
  id: number;
  version: number;
  code: string;
  discountPercentage: number | null;
  discountAmount: number | null;
  maxUsage: number;
  currentUsage: number;
  validFrom: string | null;
  validTo: string | null;
  isActive: boolean;
  createdAt: string;
}

export interface VoucherPayload {
  code: string;
  discountPercentage?: number | null;
  discountAmount?: number | null;
  maxUsage?: number;
  currentUsage?: number;
  validFrom?: string | null;
  validTo?: string | null;
  isActive?: boolean;
}

export type VoucherStatus =
  | 'ACTIVE'
  | 'UPCOMING'
  | 'EXPIRED'
  | 'EXHAUSTED'
  | 'INACTIVE';
