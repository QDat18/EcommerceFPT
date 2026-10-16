export interface ReportDefinition {
  code: string;
  name: string;
  templatePath?: string;
  params: ReportParam[];
}

export interface ReportParam {
  name: string;
  dataType: string;
  required: boolean;
  format: string | null;
  rangeStart: string | null;
  maxDays: number | null;
  lookupSql?: string | null;
}

export interface ReportExportRequest {
  format: 'PDF' | 'XLSX';
  params: Record<string, unknown>;
}

export interface DailyRevenueItem {
  date: string;
  revenue: number;
}

export interface LowStockProductItem {
  id: number;
  name: string;
  stock: number;
}

export interface DashboardReportData {
  totalRevenue: number;
  totalOrders: number;
  pendingOrders: number;
  dailyRevenue: DailyRevenueItem[];
  lowStockProducts: LowStockProductItem[];
}

export interface TopProductItem {
  productId: number;
  name: string;
  quantitySold: number;
}

export interface AdminDashboardData {
  date?: string;
  revenueToday?: number;
  orderCountByStatus?: Record<string, number>;
  top5Products?: TopProductItem[];
  lowStockProducts?: LowStockProductItem[];
  elapsedMs?: number;
  partial?: boolean;
}
