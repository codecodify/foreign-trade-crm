export interface PriceTierDraft {
  minQuantity: number;
  maxQuantity: number | null;
  unitPrice: number;
}

export interface PriceTierValidationResult {
  valid: boolean;
  error?: string;
  sorted: PriceTierDraft[];
}

export function validatePriceTiers(
  tiers: readonly PriceTierDraft[],
): PriceTierValidationResult {
  if (tiers.length === 0) {
    return { valid: true, sorted: [] };
  }

  for (let i = 0; i < tiers.length; i++) {
    const t = tiers[i]!;
    if (!Number.isInteger(t.minQuantity) || t.minQuantity < 1) {
      return {
        valid: false,
        error: `第 ${i + 1} 阶梯起始数量必须为 >= 1 的整数`,
        sorted: [],
      };
    }
    if (t.maxQuantity !== null) {
      if (!Number.isInteger(t.maxQuantity) || t.maxQuantity < t.minQuantity) {
        return {
          valid: false,
          error: `第 ${i + 1} 阶梯上限数量不能小于起始数量`,
          sorted: [],
        };
      }
    }
    if (!Number.isFinite(t.unitPrice) || t.unitPrice <= 0) {
      return {
        valid: false,
        error: `第 ${i + 1} 阶梯单价必须大于 0`,
        sorted: [],
      };
    }
  }

  const sorted = [...tiers].sort((a, b) => a.minQuantity - b.minQuantity);

  for (let i = 0; i < sorted.length - 1; i++) {
    const current = sorted[i]!;
    const next = sorted[i + 1]!;
    if (current.maxQuantity === null) {
      return {
        valid: false,
        error: `起始数量 ${current.minQuantity} 的无上限阶梯之后不能再配置更高数量区间`,
        sorted: [],
      };
    }
    if (next.minQuantity <= current.maxQuantity) {
      return {
        valid: false,
        error: `阶梯区间 [${current.minQuantity}..${current.maxQuantity}] 与 [${next.minQuantity}..${next.maxQuantity ?? '∞'}] 存在重叠`,
        sorted: [],
      };
    }
  }

  return { valid: true, sorted };
}
