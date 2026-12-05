export interface BuildPatchOptions<T extends Record<string, unknown>> {
  maskedFields?: readonly (keyof T)[];
  nullableFields?: readonly (keyof T)[];
  omitFields?: readonly (keyof T)[];
}

export class MaskedFieldWriteError extends Error {
  readonly field: string;

  constructor(field: string, message = '联系方式不能包含脱敏星号（*）') {
    super(message);
    this.name = 'MaskedFieldWriteError';
    this.field = field;
  }
}

export function containsAsterisk(value: unknown): boolean {
  return typeof value === 'string' && value.includes('*');
}

function normalizeValue(value: unknown, isNullable: boolean): unknown {
  if (value === undefined) {
    return null;
  }
  if (isNullable && typeof value === 'string' && value.trim() === '') {
    return null;
  }
  return value;
}

function areEqual(a: unknown, b: unknown): boolean {
  if (Object.is(a, b)) {
    return true;
  }
  if (Array.isArray(a) && Array.isArray(b)) {
    return a.length === b.length && a.every((item, idx) => areEqual(item, b[idx]));
  }
  return false;
}

/**
 * 根据初始值与当前表单值生成严格对齐后端 FieldChange 语义的局部更新载荷：
 * - 未变更字段不传（后端保持原值）；
 * - nullableFields 中的空字符串序列化为 null（后端清空字段）；
 * - maskedFields 若维持原始带 '*' 的脱敏串则自动跳过不传；若人工输入含 '*' 则拦截报错。
 */
export function buildPatchPayload<T extends Record<string, unknown>>(
  id: string,
  initial: T,
  current: T,
  options: BuildPatchOptions<T> = {},
): Record<string, unknown> & { id: string } {
  const maskedSet = new Set<keyof T>(options.maskedFields ?? []);
  const nullableSet = new Set<keyof T>(options.nullableFields ?? []);
  const omitSet = new Set<keyof T>(options.omitFields ?? []);

  const payload: Record<string, unknown> & { id: string } = { id };
  const keys = new Set<keyof T>([
    ...(Object.keys(initial) as (keyof T)[]),
    ...(Object.keys(current) as (keyof T)[]),
  ]);

  for (const key of keys) {
    if (key === 'id' || omitSet.has(key)) {
      continue;
    }
    const isNullable = nullableSet.has(key);
    const rawInitial = initial[key];
    const rawCurrent = current[key];

    if (maskedSet.has(key) && containsAsterisk(rawCurrent)) {
      if (rawCurrent === rawInitial) {
        continue;
      }
      throw new MaskedFieldWriteError(String(key));
    }

    const normInitial = normalizeValue(rawInitial, isNullable);
    const normCurrent = normalizeValue(rawCurrent, isNullable);

    if (!areEqual(normInitial, normCurrent)) {
      payload[String(key)] = normCurrent;
    }
  }

  return payload;
}
