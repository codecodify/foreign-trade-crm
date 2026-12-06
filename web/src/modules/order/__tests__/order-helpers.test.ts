import { describe, expect, it } from 'vitest';
import {
  canAdvanceFulfillment,
  canCancelOrder,
  canConfirmOrder,
  canCreateReceiptForOrder,
  canDeleteOrder,
  canEditOrder,
  canSubmitOrder,
  canWithdrawOrder,
  getAllowedNextFulfillmentStatuses,
  getOrderApprovalMeta,
  getOrderFulfillmentMeta,
} from '../order-helpers';

describe('order-helpers', () => {
  it('resolves approval and fulfillment metadata', () => {
    expect(getOrderApprovalMeta(0).label).toBe('草稿');
    expect(getOrderApprovalMeta(2).label).toBe('已通过');
    expect(getOrderFulfillmentMeta(1).codeName).toBe('CONFIRMED');
    expect(getOrderFulfillmentMeta(6).label).toBe('已取消');
  });

  it('enforces exact OrderFulfillmentStatus transition matrix', () => {
    expect(getAllowedNextFulfillmentStatuses(0)).toEqual([]);
    expect(getAllowedNextFulfillmentStatuses(1).map((s) => s.codeName)).toEqual([
      'IN_PRODUCTION',
      'READY_TO_SHIP',
      'COMPLETED',
    ]);
    expect(getAllowedNextFulfillmentStatuses(2).map((s) => s.codeName)).toEqual([
      'READY_TO_SHIP',
    ]);
    expect(getAllowedNextFulfillmentStatuses(3).map((s) => s.codeName)).toEqual([
      'SHIPPED',
    ]);
    expect(getAllowedNextFulfillmentStatuses(4).map((s) => s.codeName)).toEqual([
      'COMPLETED',
    ]);
    expect(getAllowedNextFulfillmentStatuses(5)).toEqual([]);
    expect(getAllowedNextFulfillmentStatuses(6)).toEqual([]);
  });

  it('guards editable, lock, withdraw, advance, cancel, and receipt eligibility', () => {
    const draft = { approvalStatus: 0, fulfillmentStatus: 0, locked: false };
    expect(canEditOrder(draft)).toBe(true);
    expect(canSubmitOrder(draft)).toBe(true);
    expect(canDeleteOrder(draft)).toBe(true);
    expect(canWithdrawOrder(draft)).toBe(false);
    expect(canCreateReceiptForOrder(draft)).toBe(false);

    const approvedUnlocked = { approvalStatus: 2, fulfillmentStatus: 0, locked: false };
    expect(canEditOrder(approvedUnlocked)).toBe(false);
    expect(canWithdrawOrder(approvedUnlocked)).toBe(true);
    expect(canConfirmOrder(approvedUnlocked)).toBe(true);
    expect(canAdvanceFulfillment(approvedUnlocked)).toBe(false);
    expect(canCreateReceiptForOrder(approvedUnlocked)).toBe(true);

    const confirmedLocked = { approvalStatus: 2, fulfillmentStatus: 1, locked: true };
    expect(canEditOrder(confirmedLocked)).toBe(false);
    expect(canWithdrawOrder(confirmedLocked)).toBe(false);
    expect(canDeleteOrder(confirmedLocked)).toBe(false);
    expect(canConfirmOrder(confirmedLocked)).toBe(false);
    expect(canAdvanceFulfillment(confirmedLocked)).toBe(true);
    expect(canCancelOrder(confirmedLocked)).toBe(true);

    const cancelled = { approvalStatus: 2, fulfillmentStatus: 6, locked: true };
    expect(canCancelOrder(cancelled)).toBe(false);
    expect(canCreateReceiptForOrder(cancelled)).toBe(false);
  });
});
