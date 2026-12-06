import type { CurrencyConfig } from '@/modules/system/types';

export interface QuotationTotalsResult {
  itemsTotalAmount: number;
  discountPercent: number;
  discountedGoodsAmount: number;
  discountDeductionAmount: number;
  freightAmount: number;
  insuranceAmount: number;
  totalAmount: number;
}

export const MAX_AUTO_APPROVE_DISCOUNT_PERCENT = 5;

function roundTo(value: number, scale: number): number {
  if (!Number.isFinite(value)) {
    return 0;
  }
  const factor = 10 ** scale;
  return Math.round((value + Number.EPSILON) * factor) / factor;
}

/** 计算单行产品小计：数量 * 报价单价（保留 4 位小数，与后端 MONEY_SCALE 对齐） */
export function calcLineTotal(quantity: number, unitPrice: number): number {
  const safeQty = Number.isFinite(quantity) && quantity > 0 ? quantity : 0;
  const safePrice = Number.isFinite(unitPrice) && unitPrice > 0 ? unitPrice : 0;
  return roundTo(safeQty * safePrice, 4);
}

/** 计算报价单整单金额（对齐后端 DefaultStandardPricingCalculator） */
export function calcQuotationTotals(input: {
  lineTotals: number[];
  discountPercent?: number;
  freightAmount?: number;
  insuranceAmount?: number;
}): QuotationTotalsResult {
  const itemsTotalAmount = roundTo(
    input.lineTotals.reduce(
      (sum, line) => sum + (Number.isFinite(line) && line > 0 ? line : 0),
      0,
    ),
    4,
  );
  const rawDiscount = Number(input.discountPercent ?? 0);
  const discountPercent = roundTo(
    Math.min(100, Math.max(0, Number.isFinite(rawDiscount) ? rawDiscount : 0)),
    2,
  );
  const freightAmount = roundTo(
    Math.max(0, Number.isFinite(Number(input.freightAmount)) ? Number(input.freightAmount) : 0),
    4,
  );
  const insuranceAmount = roundTo(
    Math.max(0, Number.isFinite(Number(input.insuranceAmount)) ? Number(input.insuranceAmount) : 0),
    4,
  );

  const discountedGoodsAmount = roundTo((itemsTotalAmount * (100 - discountPercent)) / 100, 4);
  const discountDeductionAmount = roundTo(itemsTotalAmount - discountedGoodsAmount, 4);
  const totalAmount = roundTo(discountedGoodsAmount + freightAmount + insuranceAmount, 4);

  return {
    itemsTotalAmount,
    discountPercent,
    discountedGoodsAmount,
    discountDeductionAmount,
    freightAmount,
    insuranceAmount,
    totalAmount,
  };
}

/** 判定提交时是否触发审批红线：任意明细低于底价，或整单折扣超过 5% */
export function needsQuotationApproval(input: {
  discountPercent?: number;
  hasAnyBelowFloorPrice?: boolean;
}): boolean {
  const discount = Number(input.discountPercent ?? 0);
  return Boolean(input.hasAnyBelowFloorPrice) || (Number.isFinite(discount) && discount > MAX_AUTO_APPROVE_DISCOUNT_PERCENT);
}

/** 从系统本位币与固定汇率配置解析新建报价单的默认单据汇率 */
export function resolveDefaultExchangeRate(
  currency: string,
  config?: CurrencyConfig | null,
): number {
  const normalized = currency.trim().toUpperCase();
  if (!normalized || !config) {
    return 1;
  }
  if (config.mainCurrency && config.mainCurrency.trim().toUpperCase() === normalized) {
    return 1;
  }
  const matched = config.fixedRates?.find(
    (item) => item.currency.trim().toUpperCase() === normalized,
  );
  if (matched && Number.isFinite(matched.rate) && matched.rate > 0) {
    return matched.rate;
  }
  return 1;
}
