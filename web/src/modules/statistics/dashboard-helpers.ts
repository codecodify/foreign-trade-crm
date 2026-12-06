import { formatCurrency, formatDecimal } from '@/core/utils/format';

export type DashboardPreset =
  | '7d'
  | '30d'
  | 'this_month'
  | 'this_quarter'
  | 'this_year';

export const DASHBOARD_PRESETS: readonly { key: DashboardPreset; label: string }[] = [
  { key: '7d', label: '近 7 天' },
  { key: '30d', label: '近 30 天' },
  { key: 'this_month', label: '本月' },
  { key: 'this_quarter', label: '本季度' },
  { key: 'this_year', label: '今年' },
];

/** 将预设时间段换算为后端所需 UTC ISO-8601 半开区间 [startTime, endTime) */
export function buildDashboardDateRange(
  preset: DashboardPreset,
  now = new Date(),
): { startTime: string; endTime: string } {
  const end = new Date(now.getTime());
  let start: Date;

  switch (preset) {
    case '7d':
      start = new Date(end.getTime() - 7 * 86_400_000);
      break;
    case '30d':
      start = new Date(end.getTime() - 30 * 86_400_000);
      break;
    case 'this_month':
      start = new Date(Date.UTC(end.getUTCFullYear(), end.getUTCMonth(), 1, 0, 0, 0, 0));
      break;
    case 'this_quarter': {
      const qMonth = Math.floor(end.getUTCMonth() / 3) * 3;
      start = new Date(Date.UTC(end.getUTCFullYear(), qMonth, 1, 0, 0, 0, 0));
      break;
    }
    case 'this_year':
      start = new Date(Date.UTC(end.getUTCFullYear(), 0, 1, 0, 0, 0, 0));
      break;
  }

  if (start.getTime() >= end.getTime()) {
    start = new Date(end.getTime() - 60_000);
  }

  return {
    startTime: start.toISOString(),
    endTime: end.toISOString(),
  };
}

/** 将自定义 YYYY-MM-DD 日期对转换为后端所需 UTC ISO-8601 区间 */
export function buildCustomDayRange(
  startDate: string,
  endDate: string,
): { startTime: string; endTime: string } | null {
  if (!startDate || !endDate) {
    return null;
  }
  const start = new Date(`${startDate}T00:00:00Z`);
  const end = new Date(`${endDate}T23:59:59.999Z`);
  if (!Number.isFinite(start.getTime()) || !Number.isFinite(end.getTime())) {
    return null;
  }
  if (start.getTime() >= end.getTime()) {
    return null;
  }
  return {
    startTime: start.toISOString(),
    endTime: end.toISOString(),
  };
}

export function formatPercent(value: number | null | undefined): string {
  if (value === null || value === undefined || !Number.isFinite(Number(value))) {
    return '—';
  }
  return `${formatDecimal(Number(value), 2)}%`;
}

export function formatResponseHours(hours: number | null | undefined): string {
  if (hours === null || hours === undefined || !Number.isFinite(Number(hours))) {
    return '—';
  }
  const num = Number(hours);
  if (num < 1) {
    const mins = Math.round(num * 60);
    return `${mins} 分钟`;
  }
  return `${formatDecimal(num, 2)} 小时`;
}

export function formatMainAmount(
  amount: number | null | undefined,
  mainCurrency: string | null | undefined,
): string {
  if (amount === null || amount === undefined || !Number.isFinite(Number(amount))) {
    return '未折算';
  }
  if (!mainCurrency) {
    return formatDecimal(Number(amount), 2);
  }
  return formatCurrency(Number(amount), mainCurrency);
}
