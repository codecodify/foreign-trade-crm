import dayjs from 'dayjs';
import 'dayjs/locale/zh-cn';
import relativeTime from 'dayjs/plugin/relativeTime';
import timezone from 'dayjs/plugin/timezone';
import utc from 'dayjs/plugin/utc';

dayjs.extend(utc);
dayjs.extend(timezone);
dayjs.extend(relativeTime);
dayjs.locale('zh-cn');

export function formatDateTime(
  iso: string | null | undefined,
  pattern = 'YYYY-MM-DD HH:mm',
): string {
  if (!iso) {
    return '—';
  }
  const d = dayjs(iso);
  return d.isValid() ? d.format(pattern) : '—';
}

export function formatDate(iso: string | null | undefined): string {
  return formatDateTime(iso, 'YYYY-MM-DD');
}

export function formatTime(time: string | null | undefined): string {
  if (!time) {
    return '—';
  }
  return time.length >= 5 ? time.slice(0, 5) : time;
}

export function formatRelative(iso: string | null | undefined): string {
  if (!iso) {
    return '—';
  }
  const d = dayjs(iso);
  return d.isValid() ? d.fromNow() : '—';
}

/** 将 HTML input[type="datetime-local"] 值转换为 UTC ISO-8601 字符串 */
export function toUtcIso(localDateTime: string | null | undefined): string | undefined {
  if (!localDateTime || !localDateTime.trim()) {
    return undefined;
  }
  const d = dayjs(localDateTime);
  return d.isValid() ? d.toISOString() : undefined;
}

/** 将后端 UTC ISO 字符串转为 input[type="datetime-local"] 所需本地格式 YYYY-MM-DDTHH:mm */
export function toLocalDateTimeInput(iso: string | null | undefined): string {
  if (!iso) {
    return '';
  }
  const d = dayjs(iso);
  return d.isValid() ? d.format('YYYY-MM-DDTHH:mm') : '';
}

export function formatDecimal(
  value: number | string | null | undefined,
  fractionDigits = 2,
): string {
  if (value === null || value === undefined || value === '') {
    return '—';
  }
  const num = typeof value === 'string' ? Number(value) : value;
  if (!Number.isFinite(num)) {
    return String(value);
  }
  return new Intl.NumberFormat('zh-CN', {
    minimumFractionDigits: fractionDigits,
    maximumFractionDigits: fractionDigits,
  }).format(num);
}

export function formatCurrency(
  amount: number | string | null | undefined,
  currency = 'USD',
): string {
  if (amount === null || amount === undefined || amount === '') {
    return '—';
  }
  const num = typeof amount === 'string' ? Number(amount) : amount;
  if (!Number.isFinite(num)) {
    return `${currency} ${amount}`;
  }
  try {
    return new Intl.NumberFormat('zh-CN', {
      style: 'currency',
      currency: currency.toUpperCase(),
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    }).format(num);
  } catch {
    return `${currency.toUpperCase()} ${formatDecimal(num, 2)}`;
  }
}

export interface CountryOption {
  code: string;
  label: string;
}

export const COMMON_COUNTRIES: CountryOption[] = [
  { code: 'US', label: '美国 (US)' },
  { code: 'DE', label: '德国 (DE)' },
  { code: 'GB', label: '英国 (GB)' },
  { code: 'FR', label: '法国 (FR)' },
  { code: 'JP', label: '日本 (JP)' },
  { code: 'AU', label: '澳大利亚 (AU)' },
  { code: 'CA', label: '加拿大 (CA)' },
  { code: 'AE', label: '阿联酋 (AE)' },
  { code: 'SA', label: '沙特阿拉伯 (SA)' },
  { code: 'SG', label: '新加坡 (SG)' },
  { code: 'NL', label: '荷兰 (NL)' },
  { code: 'IT', label: '意大利 (IT)' },
  { code: 'ES', label: '西班牙 (ES)' },
  { code: 'PL', label: '波兰 (PL)' },
  { code: 'BR', label: '巴西 (BR)' },
  { code: 'MX', label: '墨西哥 (MX)' },
  { code: 'IN', label: '印度 (IN)' },
  { code: 'VN', label: '越南 (VN)' },
  { code: 'TH', label: '泰国 (TH)' },
  { code: 'MY', label: '马来西亚 (MY)' },
  { code: 'ID', label: '印度尼西亚 (ID)' },
  { code: 'KR', label: '韩国 (KR)' },
  { code: 'CN', label: '中国 (CN)' },
];

const COUNTRY_MAP = new Map(COMMON_COUNTRIES.map((c) => [c.code, c.label]));

export function getCountryLabel(code: string | null | undefined): string {
  if (!code) {
    return '—';
  }
  const upper = code.toUpperCase();
  return COUNTRY_MAP.get(upper) ?? upper;
}

export const COMMON_CURRENCIES = [
  { code: 'USD', label: 'USD · 美元' },
  { code: 'CNY', label: 'CNY · 人民币' },
  { code: 'EUR', label: 'EUR · 欧元' },
  { code: 'GBP', label: 'GBP · 英镑' },
  { code: 'HKD', label: 'HKD · 港币' },
  { code: 'JPY', label: 'JPY · 日元' },
  { code: 'AUD', label: 'AUD · 澳元' },
  { code: 'CAD', label: 'CAD · 加元' },
  { code: 'SGD', label: 'SGD · 新加坡元' },
  { code: 'AED', label: 'AED · 阿联酋迪拉姆' },
] as const;
