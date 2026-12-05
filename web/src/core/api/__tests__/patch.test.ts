import { describe, expect, it } from 'vitest';
import { buildPatchPayload, MaskedFieldWriteError } from '../patch';

describe('buildPatchPayload', () => {
  it('omits unchanged fields and includes only changed ones', () => {
    const initial = {
      id: '100',
      name: '外贸一部',
      parentId: '1',
      leaderUserId: '10',
      sort: 5,
      status: 0,
    };
    const current = {
      ...initial,
      name: '欧美外贸一部',
      parentId: '999',
    };

    const payload = buildPatchPayload('100', initial, current, {
      nullableFields: ['leaderUserId'],
      omitFields: ['parentId'],
    });

    expect(payload).toEqual({
      id: '100',
      name: '欧美外贸一部',
    });
  });

  it('converts empty strings to null only when field is in nullableFields and changed', () => {
    const initial = {
      name: 'Acme GmbH',
      website: 'https://acme.de',
      remark: null as string | null,
    };
    const current = {
      name: 'Acme GmbH',
      website: '',
      remark: '',
    };

    const payload = buildPatchPayload('200', initial, current, {
      nullableFields: ['website', 'remark'],
    });

    expect(payload).toEqual({
      id: '200',
      website: null,
    });
  });

  it('skips unchanged masked fields containing asterisks without throwing', () => {
    const initial = {
      name: 'John Meyer',
      email: 'j***@acme.de',
      mobile: '+49***5678',
      whatsapp: '+49***9999',
    };
    const current = {
      ...initial,
      name: 'John M. Meyer',
    };

    const payload = buildPatchPayload('300', initial, current, {
      maskedFields: ['email', 'mobile', 'whatsapp'],
    });

    expect(payload).toEqual({
      id: '300',
      name: 'John M. Meyer',
    });
  });

  it('throws MaskedFieldWriteError when user enters or modifies a masked field to contain asterisk', () => {
    const initial = {
      email: 'j***@acme.de',
      mobile: '138****0000',
    };
    const current = {
      email: 'new***@acme.de',
      mobile: '13811112222',
    };

    expect(() =>
      buildPatchPayload('301', initial, current, {
        maskedFields: ['email', 'mobile'],
      }),
    ).toThrow(MaskedFieldWriteError);
  });

  it('includes modified non-masked contact values cleanly', () => {
    const initial = {
      email: 'j***@acme.de',
      mobile: '138****0000',
    };
    const current = {
      email: 'j***@acme.de',
      mobile: '13812345678',
    };

    const payload = buildPatchPayload('302', initial, current, {
      maskedFields: ['email', 'mobile'],
    });

    expect(payload).toEqual({
      id: '302',
      mobile: '13812345678',
    });
  });
});
