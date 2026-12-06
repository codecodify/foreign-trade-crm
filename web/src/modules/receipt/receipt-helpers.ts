import {
  RECEIPT_PAYMENT_METHODS,
  RECEIPT_PAYMENT_TYPES,
  RECEIPT_PLAN_STATUS_LIST,
  RECEIPT_STATUS_LIST,
  type ReceiptPlanStatusMeta,
  type ReceiptStatusMeta,
} from './types';

const DEFAULT_PLAN_STATUS = RECEIPT_PLAN_STATUS_LIST[0]!;
const DEFAULT_RECEIPT_STATUS = RECEIPT_STATUS_LIST[0]!;

const PLAN_STATUS_MAP = new Map<number, ReceiptPlanStatusMeta>(
  RECEIPT_PLAN_STATUS_LIST.map((item) => [item.code, item]),
);

const RECEIPT_STATUS_MAP = new Map<number, ReceiptStatusMeta>(
  RECEIPT_STATUS_LIST.map((item) => [item.code, item]),
);

const PAYMENT_TYPE_MAP = new Map<string, string>(
  RECEIPT_PAYMENT_TYPES.map((item) => [item.code, item.label]),
);

const PAYMENT_METHOD_MAP = new Map<string, string>(
  RECEIPT_PAYMENT_METHODS.map((item) => [item.code, item.label]),
);

function roundTo(value: number, scale: number): number {
  if (!Number.isFinite(value)) {
    return 0;
  }
  const factor = 10 ** scale;
  return Math.round((value + Number.EPSILON) * factor) / factor;
}

export function getReceiptPlanStatusMeta(
  status: number | null | undefined,
): ReceiptPlanStatusMeta {
  if (status === null || status === undefined) {
    return DEFAULT_PLAN_STATUS;
  }
  return PLAN_STATUS_MAP.get(status) ?? DEFAULT_PLAN_STATUS;
}

export function getReceiptStatusMeta(status: number | null | undefined): ReceiptStatusMeta {
  if (status === null || status === undefined) {
    return DEFAULT_RECEIPT_STATUS;
  }
  return RECEIPT_STATUS_MAP.get(status) ?? DEFAULT_RECEIPT_STATUS;
}

export function getPaymentTypeLabel(code: string | null | undefined): string {
  if (!code) return '—';
  return PAYMENT_TYPE_MAP.get(code.toUpperCase()) ?? code;
}

export function getPaymentMethodLabel(code: string | null | undefined): string {
  if (!code) return '—';
  return PAYMENT_METHOD_MAP.get(code.toUpperCase()) ?? code;
}

/** 计算实收净额：amount - bankFeeAmount（保留 4 位小数） */
export function calcNetReceivedAmount(amount: number, bankFeeAmount: number): number {
  const safeAmount = Number.isFinite(amount) && amount > 0 ? amount : 0;
  const safeFee = Number.isFinite(bankFeeAmount) && bankFeeAmount > 0 ? bankFeeAmount : 0;
  return Math.max(0, roundTo(safeAmount - safeFee, 4));
}

/** 对齐后端 ReceiptAmounts：银行手续费必须 >= 0 且严格小于回款金额（当 amount > 0） */
export function isValidBankFee(amount: number, bankFeeAmount: number): boolean {
  if (!Number.isFinite(amount) || amount <= 0) {
    return false;
  }
  if (!Number.isFinite(bankFeeAmount) || bankFeeAmount < 0) {
    return false;
  }
  return bankFeeAmount < amount;
}

export interface OrderReceiptProgress {
  orderTotal: number;
  approvedAmount: number;
  occupiedAmount: number;
  remainingAmount: number;
  approvedPercent: number;
}

/**
 * 统计销售订单下的已审批回款与已占用回款（status IN [0,1,2] 防超收口径，对齐 ReceiptMapper.java）
 */
export function calcOrderReceiptProgress(
  orderTotal: number,
  receipts: readonly { id?: string; amount: number; status: number }[],
  excludeReceiptId?: string,
): OrderReceiptProgress {
  const safeTotal = Number.isFinite(orderTotal) && orderTotal > 0 ? roundTo(orderTotal, 4) : 0;
  let approvedSum = 0;
  let occupiedSum = 0;

  for (const r of receipts) {
    if (excludeReceiptId && r.id === excludeReceiptId) {
      continue;
    }
    const amt = Number(r.amount || 0);
    if (!Number.isFinite(amt) || amt <= 0) {
      continue;
    }
    if (r.status === 2) {
      approvedSum += amt;
    }
    if (r.status === 0 || r.status === 1 || r.status === 2) {
      occupiedSum += amt;
    }
  }

  const approvedAmount = roundTo(approvedSum, 4);
  const occupiedAmount = roundTo(occupiedSum, 4);
  const remainingAmount = Math.max(0, roundTo(safeTotal - occupiedAmount, 4));
  const approvedPercent =
    safeTotal > 0 ? Math.min(100, roundTo((approvedAmount / safeTotal) * 100, 1)) : 0;

  return {
    orderTotal: safeTotal,
    approvedAmount,
    occupiedAmount,
    remainingAmount,
    approvedPercent,
  };
}

function parseIsoDayUtcMs(dateStr: string | null | undefined): number | null {
  if (!dateStr) return null;
  const trimmed = dateStr.trim().slice(0, 10);
  if (!/^\d{4}-\d{2}-\d{2}$/.test(trimmed)) return null;
  const ms = Date.parse(`${trimmed}T00:00:00Z`);
  return Number.isFinite(ms) ? ms : null;
}

function resolveTodayDayStr(todayDateStr?: string): string {
  if (todayDateStr) return todayDateStr;
  return new Date().toISOString().slice(0, 10);
}

/** 判断待回款计划是否已逾期（plannedDate < today 且 status === 0） */
export function isReceiptPlanOverdue(
  plannedDate: string,
  status: number,
  todayDateStr?: string,
): boolean {
  if (status !== 0) return false;
  const planMs = parseIsoDayUtcMs(plannedDate);
  const todayMs = parseIsoDayUtcMs(resolveTodayDayStr(todayDateStr));
  if (planMs === null || todayMs === null) return false;
  return planMs < todayMs;
}

/** 判断待回款计划是否进入预警窗口（含已逾期与提前 remindDays 天内到期） */
export function isReceiptPlanDueSoon(
  plannedDate: string,
  status: number,
  remindDays: number,
  todayDateStr?: string,
): boolean {
  if (status !== 0) return false;
  const planMs = parseIsoDayUtcMs(plannedDate);
  const todayMs = parseIsoDayUtcMs(resolveTodayDayStr(todayDateStr));
  if (planMs === null || todayMs === null) return false;
  const safeDays = Number.isFinite(remindDays) && remindDays >= 0 ? Math.floor(remindDays) : 3;
  const windowEndMs = todayMs + safeDays * 86_400_000;
  return planMs <= windowEndMs;
}

export function canEditReceiptPlan(plan: { status: number; receiptId: string | null }): boolean {
  return plan.status === 0 && !plan.receiptId;
}

export function canEditReceipt(receipt: { status: number }): boolean {
  return receipt.status === 0 || receipt.status === 3;
}

export function canSubmitReceipt(receipt: { status: number }): boolean {
  return receipt.status === 0 || receipt.status === 3;
}

export function canWithdrawReceipt(receipt: { status: number }): boolean {
  return receipt.status === 1;
}

export function canDeleteReceipt(receipt: { status: number }): boolean {
  return receipt.status === 0 || receipt.status === 3;
}
