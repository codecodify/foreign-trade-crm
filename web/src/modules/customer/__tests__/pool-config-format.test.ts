import { describe, expect, it } from 'vitest';
import { parseLevelFollowDays, serializeLevelFollowDays } from '../pool-config-format';

describe('pool-config levelFollowDaysJson formatter', () => {
  it('parses JSON and colon-delimited formats into ordered A-E map', () => {
    expect(parseLevelFollowDays('{"A":60,"B":30,"C":15,"D":20,"E":45}')).toEqual({
      A: 60,
      B: 30,
      C: 15,
      D: 20,
      E: 45,
    });

    expect(parseLevelFollowDays('a:90, b:45, c:10')).toEqual({
      A: 90,
      B: 45,
      C: 10,
      D: 15,
      E: 30,
    });
  });

  it('serializes ordered A-E map cleanly to compact JSON', () => {
    const serialized = serializeLevelFollowDays({
      A: 60,
      B: 30,
      C: 15,
      D: 15,
      E: 30,
    });
    expect(serialized).toBe('{"A":60,"B":30,"C":15,"D":15,"E":30}');
  });

  it('rejects empty strings, unknown levels, and out-of-range days', () => {
    expect(() => parseLevelFollowDays('')).toThrow();
    expect(() => parseLevelFollowDays('Z:30')).toThrow();
    expect(() => parseLevelFollowDays('A:0')).toThrow();
    expect(() => parseLevelFollowDays('A:5000')).toThrow();
    expect(() =>
      serializeLevelFollowDays({ A: 0, B: 30, C: 15, D: 15, E: 30 }),
    ).toThrow();
  });
});
