import { describe, expect, it } from 'vitest';
import {
  calcWeightedAmount,
  getStageMeta,
  getStagnantDays,
  isLoseReasonRequired,
  isOpportunityStagnant,
  isStageClosed,
} from '../stage-helpers';

describe('opportunity stage-helpers', () => {
  it('returns exact stage defaults and terminal rules', () => {
    expect(getStageMeta('REQUIREMENT_CONFIRM').defaultWinRate).toBe(10);
    expect(getStageMeta('QUOTED').defaultWinRate).toBe(30);
    expect(getStageMeta('SAMPLING').defaultWinRate).toBe(50);
    expect(getStageMeta('NEGOTIATION').defaultWinRate).toBe(70);
    expect(getStageMeta('WON').defaultWinRate).toBe(100);
    expect(isStageClosed('WON')).toBe(true);
    expect(isStageClosed('NEGOTIATION')).toBe(false);
    expect(isLoseReasonRequired('LOST')).toBe(true);
    expect(isLoseReasonRequired('INVALID')).toBe(true);
    expect(isLoseReasonRequired('WON')).toBe(false);
  });

  it('computes weighted amount safely', () => {
    expect(calcWeightedAmount(50000, 30)).toBe(15000);
    expect(calcWeightedAmount(12345.67, 70)).toBe(8641.97);
    expect(calcWeightedAmount(-100, 50)).toBe(0);
    expect(calcWeightedAmount(1000, 150)).toBe(1000);
  });

  it('flags 14-day stagnant open opportunities but excludes closed deals', () => {
    const now = Date.parse('2026-12-06T00:00:00Z');
    const fifteenDaysAgo = '2026-11-20T00:00:00Z';
    const threeDaysAgo = '2026-12-03T00:00:00Z';

    expect(getStagnantDays(fifteenDaysAgo, now)).toBe(16);
    expect(isOpportunityStagnant(fifteenDaysAgo, 'NEGOTIATION', 14, now)).toBe(true);
    expect(isOpportunityStagnant(threeDaysAgo, 'NEGOTIATION', 14, now)).toBe(false);
    expect(isOpportunityStagnant(fifteenDaysAgo, 'WON', 14, now)).toBe(false);
    expect(isOpportunityStagnant(fifteenDaysAgo, 'LOST', 14, now)).toBe(false);
  });
});
