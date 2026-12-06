import { describe, expect, it } from 'vitest';
import {
  calcNetReceivedAmount,
  calcOrderReceiptProgress,
  canDeleteReceipt,
  canEditReceipt,
  canEditReceiptPlan,
  canSubmitReceipt,
  canWithdrawReceipt,
  isReceiptPlanDueSoon,
  isReceiptPlanOverdue,
  isValidBankFee,
} from '../receipt-helpers';

describe('receipt-helpers', () => {
  it('computes net received amount and validates bank fee rule', () => {
    expect(calcNetReceivedAmount(2850, 35)).toBe(2815);
    expect(calcNetReceivedAmount(100, 150)).toBe(0);
    expect(isValidBankFee(2850, 35)).toBe(true);
    expect(isValidBankFee(100, 0)).toBe(true);
    expect(isValidBankFee(100, 100)).toBe(false);
    expect(isValidBankFee(100, -1)).toBe(false);
  });

  it('calculates order receipt progress matching occupied status [0,1,2]', () => {
    const receipts = [
      { id: '1', amount: 2850, status: 2 }, // approved
      { id: '2', amount: 1000, status: 1 }, // pending approval -> still occupies quota
      { id: '3', amount: 500, status: 0 }, // draft -> still occupies quota
      { id: '4', amount: 900, status: 3 }, // rejected -> excluded
    ];

    const full = calcOrderReceiptProgress(9500, receipts);
    expect(full.approvedAmount).toBe(2850);
    expect(full.occupiedAmount).toBe(4350);
    expect(full.remainingAmount).toBe(5150);
    expect(full.approvedPercent).toBe(30);

    const editingDraft = calcOrderReceiptProgress(9500, receipts, '3');
    expect(editingDraft.occupiedAmount).toBe(3850);
    expect(editingDraft.remainingAmount).toBe(5650);
  });

  it('detects overdue and due-soon receipt plans accurately', () => {
    expect(isReceiptPlanOverdue('2026-12-05', 0, '2026-12-06')).toBe(true);
    expect(isReceiptPlanOverdue('2026-12-06', 0, '2026-12-06')).toBe(false);
    expect(isReceiptPlanOverdue('2026-12-05', 1, '2026-12-06')).toBe(false);

    expect(isReceiptPlanDueSoon('2026-12-09', 0, 3, '2026-12-06')).toBe(true);
    expect(isReceiptPlanDueSoon('2026-12-10', 0, 3, '2026-12-06')).toBe(false);
    expect(isReceiptPlanDueSoon('2026-12-08', 1, 3, '2026-12-06')).toBe(false);
  });

  it('enforces receipt plan and approved receipt immutability guards', () => {
    expect(canEditReceiptPlan({ status: 0, receiptId: null })).toBe(true);
    expect(canEditReceiptPlan({ status: 0, receiptId: '101' })).toBe(false);
    expect(canEditReceiptPlan({ status: 1, receiptId: '101' })).toBe(false);

    expect(canEditReceipt({ status: 0 })).toBe(true);
    expect(canSubmitReceipt({ status: 3 })).toBe(true);
    expect(canWithdrawReceipt({ status: 1 })).toBe(true);

    // Approved receipts are strictly immutable
    expect(canEditReceipt({ status: 2 })).toBe(false);
    expect(canSubmitReceipt({ status: 2 })).toBe(false);
    expect(canWithdrawReceipt({ status: 2 })).toBe(false);
    expect(canDeleteReceipt({ status: 2 })).toBe(false);
  });
});
