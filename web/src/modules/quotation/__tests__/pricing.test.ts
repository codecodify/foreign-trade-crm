import { describe, expect, it } from 'vitest';
import {
  calcLineTotal,
  calcQuotationTotals,
  needsQuotationApproval,
  resolveDefaultExchangeRate,
} from '../pricing';

describe('quotation pricing', () => {
  it('computes line totals rounded to 4 decimals', () => {
    expect(calcLineTotal(100, 105)).toBe(10500);
    expect(calcLineTotal(3, 10.12345)).toBe(30.3704);
    expect(calcLineTotal(-5, 10)).toBe(0);
  });

  it('computes quotation totals aligned with DefaultStandardPricingCalculator', () => {
    const totals = calcQuotationTotals({
      lineTotals: [calcLineTotal(100, 105), calcLineTotal(50, 20)],
      discountPercent: 5,
      freightAmount: 450,
      insuranceAmount: 50,
    });

    expect(totals.itemsTotalAmount).toBe(11500);
    expect(totals.discountPercent).toBe(5);
    expect(totals.discountDeductionAmount).toBe(575);
    expect(totals.discountedGoodsAmount).toBe(10925);
    expect(totals.totalAmount).toBe(11425);
  });

  it('triggers approval when below floor price OR discount > 5%', () => {
    expect(needsQuotationApproval({ discountPercent: 5, hasAnyBelowFloorPrice: false })).toBe(
      false,
    );
    expect(needsQuotationApproval({ discountPercent: 5.01, hasAnyBelowFloorPrice: false })).toBe(
      true,
    );
    expect(needsQuotationApproval({ discountPercent: 0, hasAnyBelowFloorPrice: true })).toBe(true);
  });

  it('resolves default exchange rate from currency config', () => {
    const config = {
      mainCurrency: 'CNY',
      fixedRates: [
        { currency: 'USD', rate: 7.25 },
        { currency: 'EUR', rate: 7.85 },
      ],
    };
    expect(resolveDefaultExchangeRate('CNY', config)).toBe(1);
    expect(resolveDefaultExchangeRate('usd', config)).toBe(7.25);
    expect(resolveDefaultExchangeRate('GBP', config)).toBe(1);
  });
});
