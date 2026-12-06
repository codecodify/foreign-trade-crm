import type { StatusTone } from '@/components/common/StatusBadge';

export type TradeIncoterm = 'EXW' | 'FCA' | 'FOB' | 'CFR' | 'CIF' | 'DAP' | 'DDP';

export const INCOTERMS: readonly { code: TradeIncoterm; label: string }[] = [
  { code: 'EXW', label: 'EXW · 工厂交货' },
  { code: 'FCA', label: 'FCA · 货交承运人' },
  { code: 'FOB', label: 'FOB · 船上交货' },
  { code: 'CFR', label: 'CFR · 成本加运费' },
  { code: 'CIF', label: 'CIF · 成本保险费加运费' },
  { code: 'DAP', label: 'DAP · 目的地交货' },
  { code: 'DDP', label: 'DDP · 完税后交货' },
];

export type QuotationStatusCode = 0 | 1 | 2 | 3 | 4 | 5 | 6;

export interface QuotationStatusMeta {
  code: QuotationStatusCode;
  label: string;
  tone: StatusTone;
}

export const QUOTATION_STATUS_LIST: readonly QuotationStatusMeta[] = [
  { code: 0, label: '草稿', tone: 'default' },
  { code: 1, label: '待审批', tone: 'warning' },
  { code: 2, label: '已批准', tone: 'info' },
  { code: 3, label: '已驳回', tone: 'danger' },
  { code: 4, label: '已发送', tone: 'primary' },
  { code: 5, label: '客户已确认', tone: 'success' },
  { code: 6, label: '已转PI', tone: 'success' },
];

const DEFAULT_QUOTATION_STATUS = QUOTATION_STATUS_LIST[0]!;

const STATUS_MAP = new Map<number, QuotationStatusMeta>(
  QUOTATION_STATUS_LIST.map((item) => [item.code, item]),
);

export function getQuotationStatusMeta(status: number | null | undefined): QuotationStatusMeta {
  if (status === null || status === undefined) {
    return DEFAULT_QUOTATION_STATUS;
  }
  return STATUS_MAP.get(status) ?? DEFAULT_QUOTATION_STATUS;
}

export interface QuotationLineItem {
  id: string;
  quotationId: string;
  productId: string;
  sku: string;
  productName: string;
  unit: string | null;
  quantity: number;
  recommendedUnitPrice: number;
  unitPrice: number;
  totalPrice: number;
  belowMoq: boolean;
  belowFloorPrice: boolean;
  remark: string | null;
}

export interface QuotationItem {
  id: string;
  quoteNo: string;
  customerId: string;
  customerName: string | null;
  opportunityId: string | null;
  contactId: string | null;
  currency: string;
  exchangeRate: number;
  incoterm: TradeIncoterm | string;
  validUntil: string;
  discountPercent: number;
  freightAmount: number;
  insuranceAmount: number;
  itemsTotalAmount: number;
  totalAmount: number;
  approvalRequired: boolean;
  status: number;
  rejectReason: string | null;
  approverUserId: string | null;
  approveTime: string | null;
  sentTime: string | null;
  confirmTime: string | null;
  piNo: string | null;
  piTime: string | null;
  ownerUserId: string;
  ownerUserName: string | null;
  deptId: string | null;
  remark: string | null;
  items: QuotationLineItem[];
  createTime: string;
}

export interface QuotationItemEntry {
  productId: string;
  quantity: number;
  unitPrice?: number;
  remark?: string;
}

export interface QuotationConvertToPiResponse {
  quotationId: string;
  piNo: string;
}
