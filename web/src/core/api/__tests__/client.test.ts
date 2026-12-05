import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { useAuthStore } from '@/core/auth/auth-store';
import {
  apiGet,
  apiPost,
  FORCE_PASSWORD_MESSAGE,
  setAuthRedirectHandler,
} from '../client';
import { ApiError } from '../types';

describe('apiClient', () => {
  const fetchMock = vi.fn<typeof fetch>();

  beforeEach(() => {
    window.localStorage.clear();
    useAuthStore.getState().clearSession();
    vi.stubGlobal('fetch', fetchMock);
    setAuthRedirectHandler(null);
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    vi.clearAllMocks();
  });

  it('injects Authorization Bearer header and serializes non-empty query params', async () => {
    useAuthStore.getState().setSession({
      token: 'tok-abc-123',
      expireTime: '2026-12-31T00:00:00Z',
      passwordChangeRequired: false,
      userInfo: {
        id: '1',
        deptId: '100',
        permissions: ['customer:customer:query'],
        roleCodes: ['SALES'],
        passwordChangeRequired: false,
      },
    });

    fetchMock.mockResolvedValueOnce(
      new Response(JSON.stringify({ total: 0, list: [] }), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      }),
    );

    const res = await apiGet<{ total: number; list: unknown[] }>(
      '/admin-api/customer/page',
      { pageNo: 1, pageSize: 10, keyword: '', deptId: undefined, level: 'A' },
    );

    expect(res.total).toBe(0);
    expect(fetchMock).toHaveBeenCalledTimes(1);
    const [url, init] = fetchMock.mock.calls[0]!;
    expect(url).toBe('/admin-api/customer/page?pageNo=1&pageSize=10&level=A');
    expect((init?.headers as Record<string, string>).Authorization).toBe('Bearer tok-abc-123');
  });

  it('clears session and invokes unauthorized redirect on 401', async () => {
    const redirectSpy = vi.fn();
    setAuthRedirectHandler(redirectSpy);
    useAuthStore.getState().setSession({
      token: 'expired-tok',
      expireTime: '2026-12-31T00:00:00Z',
      passwordChangeRequired: false,
      userInfo: {
        id: '1',
        deptId: '100',
        permissions: [],
        roleCodes: ['SALES'],
        passwordChangeRequired: false,
      },
    });

    fetchMock.mockResolvedValueOnce(
      new Response(JSON.stringify({ code: 401, message: '未登录或会话已过期' }), {
        status: 401,
      }),
    );

    await expect(
      apiGet('/admin-api/customer/page', undefined, { suppressErrorToast: true }),
    ).rejects.toMatchObject({ status: 401, code: 401 });

    expect(useAuthStore.getState().token).toBeNull();
    expect(redirectSpy).toHaveBeenCalledWith('unauthorized');
  });

  it('marks passwordChangeRequired and invokes force-password redirect on 403 guard message', async () => {
    const redirectSpy = vi.fn();
    setAuthRedirectHandler(redirectSpy);
    useAuthStore.getState().setSession({
      token: 'temp-tok',
      expireTime: '2026-12-31T00:00:00Z',
      passwordChangeRequired: false,
      userInfo: {
        id: '1',
        deptId: '100',
        permissions: [],
        roleCodes: ['BOSS'],
        passwordChangeRequired: false,
      },
    });

    fetchMock.mockResolvedValueOnce(
      new Response(JSON.stringify({ code: 403, message: FORCE_PASSWORD_MESSAGE }), {
        status: 403,
      }),
    );

    await expect(
      apiGet('/admin-api/system/user/page', undefined, { suppressErrorToast: true }),
    ).rejects.toBeInstanceOf(ApiError);

    expect(useAuthStore.getState().userInfo?.passwordChangeRequired).toBe(true);
    expect(redirectSpy).toHaveBeenCalledWith('force-password');
  });

  it('parses business ErrorBody code and message on 400 response', async () => {
    fetchMock.mockResolvedValueOnce(
      new Response(
        JSON.stringify({ code: 1003002001, message: '命中建档黑名单，禁止创建' }),
        { status: 400 },
      ),
    );

    await expect(
      apiPost('/admin-api/customer/create', { name: 'Bad Co' }, { suppressErrorToast: true }),
    ).rejects.toMatchObject({
      status: 400,
      code: 1003002001,
      message: '命中建档黑名单，禁止创建',
    });
  });
});
