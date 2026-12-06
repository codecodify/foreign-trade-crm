import type { StatusTone } from '@/components/common/StatusBadge';

export type ReceiptPaymentType = 'DEPOSIT' | 'INTERIM' | 'BALANCE';

export type ReceiptPaymentMethod =
  | 'TT'
  | 'LC'
  | 'DP'
  | 'PAYPAL'
  | 'CREDIT_CARD'
  | 'OTHER';

export const RECEIPT_PAYMENT_TYPES: readonly {
  code: ReceiptPaymentType;
  label: string;
}[] = [
  { code: 'DEPOSIT', label: '定金 / 预付款' },
  { code: 'INTERIM', label: '中期进度款' },
  { code: 'BALANCE', label: '尾款 / 见提单余款' },
];

export const RECEIPT_PAYMENT_METHODS: readonly {
  code: ReceiptPaymentMethod;
  label: string;
}[] = [
  { code: 'TT', label: 'T/T 电汇' },
  { code: 'LC', label: 'L/C 信用证' },
  { code: 'DP', label: 'D/P 托收' },
  { code: 'PAYPAL', label: 'PayPal' },
  { code: 'CREDIT_CARD', label: '国际信用卡' },
  { code: 'OTHER', label: '其他方式' },
];

export interface ReceiptPlanStatusMeta {
  code: 0 | 1;
  label: string;
  tone: StatusTone;
}

export const RECEIPT_PLAN_STATUS_LIST: readonly ReceiptPlanStatusMeta[] = [
  { code: 0, label: '待回款', tone: 'warning' },
  { code: 1, label: '已完成', tone: 'success' },
];

export interface ReceiptStatusMeta {
  code: 0 | 1 | 2 | 3;
  label: string;
  tone: StatusTone;
}

export const RECEIPT_STATUS_LIST: readonly ReceiptStatusMeta[] = [
  { code: 0, label: '草稿', tone: 'default' },
  { code: 1, label: '审批中', tone: 'warning' },
  { code: 2, label: '已通过', tone: 'success' },
  { code: 3, label: '已驳回', tone: 'danger' },
];

export interface ReceiptPlanItem {
  id: string;
  customerId: string;
  customerName: string | null;
  orderId: string;
  periodNo: number;
  paymentType: ReceiptPaymentType | string;
  currency: string;
  plannedAmount: number;
  plannedDate: string;
  remindDays: number;
  receiptId: string | null;
  status: number;
  ownerUserId: string;
  ownerUserName: string | null;
  deptId: string | null;
  remark: string | null;
  createTime: string;
}

export interface ReceiptItem {
  id: string;
  receiptNo: string;
  customerId: string;
  customerName: string | null;
  orderId: string;
  planId: string | null;
  paymentType: ReceiptPaymentType | string;
  paymentMethod: ReceiptPaymentMethod | string;
  currency: string;
  exchangeRate: number;
  amount: number;
  bankFeeAmount: number;
  netReceivedAmount: number;
  receiptDate: string | null;
  bankReference: string | null;
  status: number;
  rejectReason: string | null;
  approverUserId: string | null;
  approveTime: string | null;
  ownerUserId: string;
  ownerUserName: string | null;
  deptId: string | null;
  remark: string | null;
  createTime: string;
}
