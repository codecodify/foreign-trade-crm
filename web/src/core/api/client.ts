import { toast } from 'sonner';
import { useAuthStore } from '@/core/auth/auth-store';
import { ApiError, type ErrorBody } from './types';

export const FORCE_PASSWORD_MESSAGE = '请先修改初始密码';

type AuthRedirectReason = 'unauthorized' | 'force-password';
type AuthRedirectHandler = (reason: AuthRedirectReason) => void;

let authRedirectHandler: AuthRedirectHandler | null = null;

export function setAuthRedirectHandler(handler: AuthRedirectHandler | null): void {
  authRedirectHandler = handler;
}

function buildUrl(path: string, query?: object): string {
  if (!query) {
    return path;
  }
  const params = new URLSearchParams();
  for (const [key, rawValue] of Object.entries(query as Record<string, unknown>)) {
    if (rawValue === undefined || rawValue === null || rawValue === '') {
      continue;
    }
    if (Array.isArray(rawValue)) {
      for (const item of rawValue) {
        if (item !== undefined && item !== null && item !== '') {
          params.append(key, String(item));
        }
      }
      continue;
    }
    params.set(key, String(rawValue));
  }
  const qs = params.toString();
  return qs ? `${path}?${qs}` : path;
}

async function parseErrorBody(response: Response): Promise<ErrorBody> {
  const fallback: ErrorBody = {
    code: response.status,
    message: response.statusText || '请求失败',
  };
  try {
    const text = await response.text();
    if (!text) {
      return fallback;
    }
    const parsed = JSON.parse(text) as Partial<ErrorBody>;
    return {
      code: typeof parsed.code === 'number' ? parsed.code : response.status,
      message: typeof parsed.message === 'string' && parsed.message ? parsed.message : fallback.message,
    };
  } catch {
    return fallback;
  }
}

export interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'DELETE' | 'PATCH';
  query?: object;
  body?: unknown;
  headers?: Record<string, string>;
  skipAuth?: boolean;
  suppressErrorToast?: boolean;
  signal?: AbortSignal;
}

function handleAuthFailure(
  status: number,
  errorBody: ErrorBody,
  isLoginEndpoint: boolean,
): void {
  const store = useAuthStore.getState();
  if (status === 401) {
    const hadSession = Boolean(store.token);
    store.clearSession();
    if (!isLoginEndpoint) {
      if (hadSession) {
        toast.error('登录状态已失效，请重新登录');
      }
      authRedirectHandler?.('unauthorized');
    }
    return;
  }
  if (status === 403 && errorBody.message === FORCE_PASSWORD_MESSAGE) {
    store.markPasswordChangeRequired();
    authRedirectHandler?.('force-password');
  }
}

export async function apiRequest<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const {
    method = 'GET',
    query,
    body,
    headers = {},
    skipAuth = false,
    suppressErrorToast = false,
    signal,
  } = options;

  const token = useAuthStore.getState().token;
  const requestHeaders: Record<string, string> = {
    Accept: 'application/json',
    ...headers,
  };

  if (!skipAuth && token) {
    requestHeaders.Authorization = `Bearer ${token}`;
  }

  let serializedBody: string | undefined;
  if (body !== undefined) {
    requestHeaders['Content-Type'] = 'application/json';
    serializedBody = JSON.stringify(body);
  }

  const url = buildUrl(path, query);
  const response = await fetch(url, {
    method,
    headers: requestHeaders,
    body: serializedBody,
    signal,
  });

  if (!response.ok) {
    const errorBody = await parseErrorBody(response);
    const isLoginEndpoint = path.endsWith('/auth/login');
    handleAuthFailure(response.status, errorBody, isLoginEndpoint);
    if (!suppressErrorToast && response.status !== 401) {
      toast.error(errorBody.message);
    }
    throw new ApiError(response.status, errorBody.code, errorBody.message);
  }

  if (response.status === 204) {
    return undefined as T;
  }

  const text = await response.text();
  if (!text) {
    return undefined as T;
  }
  return JSON.parse(text) as T;
}

export function apiGet<T>(
  path: string,
  query?: object,
  options?: Omit<RequestOptions, 'method' | 'query' | 'body'>,
): Promise<T> {
  return apiRequest<T>(path, { ...options, method: 'GET', query });
}

export function apiPost<T>(
  path: string,
  body?: unknown,
  options?: Omit<RequestOptions, 'method' | 'body'>,
): Promise<T> {
  return apiRequest<T>(path, { ...options, method: 'POST', body });
}

export function apiPut<T>(
  path: string,
  body?: unknown,
  options?: Omit<RequestOptions, 'method' | 'body'>,
): Promise<T> {
  return apiRequest<T>(path, { ...options, method: 'PUT', body });
}

export function apiDelete<T>(
  path: string,
  options?: Omit<RequestOptions, 'method'>,
): Promise<T> {
  return apiRequest<T>(path, { ...options, method: 'DELETE' });
}

export async function apiPostFormData<T>(
  path: string,
  formData: FormData,
  options?: Omit<RequestOptions, 'method' | 'body'>,
): Promise<T> {
  const {
    query,
    headers = {},
    skipAuth = false,
    suppressErrorToast = false,
    signal,
  } = options ?? {};

  const token = useAuthStore.getState().token;
  const requestHeaders: Record<string, string> = {
    Accept: 'application/json',
    ...headers,
  };
  if (!skipAuth && token) {
    requestHeaders.Authorization = `Bearer ${token}`;
  }

  const url = buildUrl(path, query);
  const response = await fetch(url, {
    method: 'POST',
    headers: requestHeaders,
    body: formData,
    signal,
  });

  if (!response.ok) {
    const errorBody = await parseErrorBody(response);
    handleAuthFailure(response.status, errorBody, false);
    if (!suppressErrorToast && response.status !== 401) {
      toast.error(errorBody.message);
    }
    throw new ApiError(response.status, errorBody.code, errorBody.message);
  }

  if (response.status === 204) {
    return undefined as T;
  }
  const text = await response.text();
  if (!text) {
    return undefined as T;
  }
  return JSON.parse(text) as T;
}

function parseDownloadFilename(contentDisposition: string | null, fallback: string): string {
  if (!contentDisposition) {
    return fallback;
  }
  const utf8Match = /filename\*=UTF-8''([^;\s]+)/i.exec(contentDisposition);
  if (utf8Match?.[1]) {
    try {
      return decodeURIComponent(utf8Match[1]);
    } catch {
      return utf8Match[1];
    }
  }
  const plainMatch = /filename="?([^";\s]+)"?/i.exec(contentDisposition);
  return plainMatch?.[1] || fallback;
}

export async function apiDownloadBlob(
  path: string,
  query?: object,
  fallbackFilename = 'export.csv',
): Promise<void> {
  const token = useAuthStore.getState().token;
  const headers: Record<string, string> = {};
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }
  const url = buildUrl(path, query);
  const response = await fetch(url, { method: 'GET', headers });

  if (!response.ok) {
    const errorBody = await parseErrorBody(response);
    handleAuthFailure(response.status, errorBody, false);
    toast.error(errorBody.message);
    throw new ApiError(response.status, errorBody.code, errorBody.message);
  }

  const blob = await response.blob();
  const filename = parseDownloadFilename(
    response.headers.get('Content-Disposition'),
    fallbackFilename,
  );

  const objectUrl = window.URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = objectUrl;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  link.remove();
  window.URL.revokeObjectURL(objectUrl);
}
