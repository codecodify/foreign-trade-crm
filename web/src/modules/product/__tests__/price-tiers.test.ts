import { describe, expect, it } from 'vitest';
import { validatePriceTiers } from '../price-tiers';

describe('validatePriceTiers', () => {
  it('allows empty price tiers', () => {
    const res = validatePriceTiers([]);
    expect(res.valid).toBe(true);
    expect(res.sorted).toEqual([]);
  });

  it('sorts valid non-overlapping tiers by minQuantity ascending', () => {
    const res = validatePriceTiers([
      { minQuantity: 100, maxQuantity: null, unitPrice: 105 },
      { minQuantity: 1, maxQuantity: 99, unitPrice: 120 },
    ]);
    expect(res.valid).toBe(true);
    expect(res.sorted).toEqual([
      { minQuantity: 1, maxQuantity: 99, unitPrice: 120 },
      { minQuantity: 100, maxQuantity: null, unitPrice: 105 },
    ]);
  });

  it('rejects overlapping intervals', () => {
    const res = validatePriceTiers([
      { minQuantity: 1, maxQuantity: 100, unitPrice: 120 },
      { minQuantity: 100, maxQuantity: 500, unitPrice: 105 },
    ]);
    expect(res.valid).toBe(false);
    expect(res.error).toContain('存在重叠');
  });

  it('rejects additional tier after open-ended tier', () => {
    const res = validatePriceTiers([
      { minQuantity: 10, maxQuantity: null, unitPrice: 120 },
      { minQuantity: 100, maxQuantity: 200, unitPrice: 105 },
    ]);
    expect(res.valid).toBe(false);
    expect(res.error).toContain('无上限阶梯');
  });

  it('rejects invalid quantities and non-positive unit price', () => {
    expect(
      validatePriceTiers([{ minQuantity: 0, maxQuantity: 10, unitPrice: 100 }]).valid,
    ).toBe(false);
    expect(
      validatePriceTiers([{ minQuantity: 20, maxQuantity: 10, unitPrice: 100 }]).valid,
    ).toBe(false);
    expect(
      validatePriceTiers([{ minQuantity: 1, maxQuantity: 10, unitPrice: 0 }]).valid,
    ).toBe(false);
  });
});
