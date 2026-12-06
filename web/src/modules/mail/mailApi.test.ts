import { describe, expect, it } from 'vitest';
import {
  buildMailSrcDoc,
  isSingleEmailValid,
  MAIL_PROVIDER_PRESETS,
  parseCcAddresses,
} from './mailApi';

describe('mailApi helpers', () => {
  it('provides presets for common foreign-trade email providers', () => {
    const ids = MAIL_PROVIDER_PRESETS.map((p) => p.id);
    expect(ids).toContain('aliyun');
    expect(ids).toContain('qq_exmail');
    expect(ids).toContain('netease_ym');
    expect(ids).toContain('m365');
    expect(ids).toContain('gmail');
  });

  it('rejects bulk comma/semicolon recipients in single-recipient check', () => {
    expect(isSingleEmailValid('buyer@acme.de')).toBe(true);
    expect(isSingleEmailValid('a@acme.de,b@acme.de')).toBe(false);
    expect(isSingleEmailValid('a@acme.de;b@acme.de')).toBe(false);
    expect(isSingleEmailValid('invalid-email')).toBe(false);
  });

  it('deduplicates cc addresses, excludes primary recipient, and flags >5', () => {
    const res = parseCcAddresses(
      'a@x.com, b@x.com; BUYER@acme.de a@x.com c@x.com d@x.com e@x.com f@x.com',
      'buyer@acme.de',
    );
    expect(res.invalid).toHaveLength(0);
    expect(res.exceeded).toBe(true);
    expect(res.valid).toEqual(['a@x.com', 'b@x.com', 'c@x.com', 'd@x.com', 'e@x.com']);
  });

  it('escapes plain text fallback safely inside srcDoc', () => {
    const doc = buildMailSrcDoc(null, 'Hello <script>alert(1)</script>');
    expect(doc).toContain('Hello &lt;script&gt;alert(1)&lt;/script&gt;');
    expect(doc).not.toContain('Hello <script>');
  });
});
