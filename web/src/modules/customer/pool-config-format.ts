import type { CustomerLevel } from './types';

export const ORDERED_LEVELS: CustomerLevel[] = ['A', 'B', 'C', 'D', 'E'];

export type LevelFollowDaysMap = Record<CustomerLevel, number>;

export const DEFAULT_LEVEL_FOLLOW_DAYS: LevelFollowDaysMap = {
  A: 60,
  B: 30,
  C: 15,
  D: 15,
  E: 30,
};

function isCustomerLevel(key: string): key is CustomerLevel {
  return ORDERED_LEVELS.includes(key as CustomerLevel);
}

/**
 * 解析后端返回的 levelFollowDaysJson（支持标准 JSON 对象串及 A:60,B:30 格式）。
 * 非法等级键或越界天数（非 1..3650 整数）将抛出 Error。
 */
export function parseLevelFollowDays(
  raw: string,
  fallbackDefaults: LevelFollowDaysMap = DEFAULT_LEVEL_FOLLOW_DAYS,
): LevelFollowDaysMap {
  if (!raw || !raw.trim()) {
    throw new Error('levelFollowDaysJson 不能为空');
  }

  let stripped = raw.trim();
  if (stripped.startsWith('{') && stripped.endsWith('}')) {
    stripped = stripped.slice(1, -1).trim();
  }
  if (!stripped) {
    throw new Error('levelFollowDaysJson 不能为空');
  }

  const result: LevelFollowDaysMap = { ...fallbackDefaults };
  const entries = stripped.split(',');
  for (const entry of entries) {
    const item = entry.trim();
    if (!item) continue;
    const colon = item.indexOf(':');
    if (colon <= 0 || colon === item.length - 1) {
      throw new Error(`分级周期配置格式不合法：${item}`);
    }
    const rawKey = item.slice(0, colon).trim().replace(/^["']|["']$/g, '').toUpperCase();
    if (!isCustomerLevel(rawKey)) {
      throw new Error(`仅支持客户等级 A..E，发现非法键：${rawKey}`);
    }
    const rawVal = item.slice(colon + 1).trim().replace(/^["']|["']$/g, '');
    if (!/^[0-9]+$/.test(rawVal)) {
      throw new Error(`等级 ${rawKey} 的回收天数必须为正整数`);
    }
    const days = Number(rawVal);
    if (!Number.isInteger(days) || days < 1 || days > 3650) {
      throw new Error(`等级 ${rawKey} 的回收天数必须在 1..3650 之间`);
    }
    result[rawKey] = days;
  }

  return result;
}

export function serializeLevelFollowDays(map: LevelFollowDaysMap): string {
  const ordered: Record<string, number> = {};
  for (const level of ORDERED_LEVELS) {
    const days = map[level];
    if (!Number.isInteger(days) || days < 1 || days > 3650) {
      throw new Error(`等级 ${level} 的回收天数必须在 1..3650 之间`);
    }
    ordered[level] = days;
  }
  return JSON.stringify(ordered);
}
