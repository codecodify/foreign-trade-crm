import { describe, expect, it } from 'vitest';
import {
  buildCustomDayRange,
  buildDashboardDateRange,
  formatMainAmount,
  formatPercent,
  formatResponseHours,
} from '../dashboard-helpers';

describe('statistics dashboard-helpers', () => {
  it('builds valid ISO-8601 UTC ranges with startTime strictly before endTime', () => {
    const fixedNow = new Date('2026-12-06T02:00:00.000Z');
    const range30 = buildDashboardDateRange('30d', fixedNow);
    expect(Date.parse(range30.startTime)).toBeLessThan(Date.parse(range30.endTime));
    expect(range30.endTime).toBe('2026-12-06T02:00:00.000Z');
    expect(range30.startTime).toBe('2026-11-06T02:00:00.000Z');

    const month = buildDashboardDateRange('this_month', fixedNow);
    expect(month.startTime).toBe('2026-12-01T00:00:00.000Z');

    const quarter = buildDashboardDateRange('this_quarter', fixedNow);
    expect(quarter.startTime).toBe('2026-10-01T00:00:00.000Z');

    const year = buildDashboardDateRange('this_year', fixedNow);
    expect(year.startTime).toBe('2026-01-01T00:00:00.000Z');
  });

  it('validates custom day ranges and formats metrics cleanly', () => {
    expect(buildCustomDayRange('2026-12-01', '2026-12-06')).toEqual({
      startTime: '2026-12-01T00:00:00.000Z',
      endTime: '2026-12-06T23:59:59.999Z',
    });
    expect(buildCustomDayRange('2026-12-07', '2026-12-06')).toBeNull();

    expect(formatPercent(62.5)).toBe('62.50%');
    expect(formatPercent(null)).toBe('—');
    expect(formatResponseHours(0.5)).toBe('30 分钟');
    expect(formatResponseHours(4.25)).toBe('4.25 小时');
    expect(formatResponseHours(null)).toBe('—');
    expect(formatMainAmount(null, 'USD')).toBe('未折算');
    expect(formatMainAmount(9500, 'USD')).toContain('9,500.00');
  });
});
