import { apiDelete, apiGet, apiPost, apiPut } from '@/core/api/client';
import type { IdResponse, MutationResponse, PageResponse } from '@/core/api/types';

export interface MailAccountItem {
  id: string;
  ownerUserId: string;
  displayName: string;
  emailAddress: string;
  smtpHost: string;
  smtpPort: number;
  smtpSsl: boolean;
  imapHost: string;
  imapPort: number;
  imapSsl: boolean;
  username: string;
  signatureHtml: string | null;
  enabled: boolean;
  syncEnabled: boolean;
  lastSyncUid: string | null;
  lastSyncTime: string | null;
  lastSyncError: string | null;
  createTime: string;
}

export interface MailMessageItem {
  id: string;
  accountId: string;
  ownerUserId: string;
  direction: 'INBOUND' | 'OUTBOUND' | string;
  messageUid: string | null;
  rfcMessageId: string | null;
  inReplyTo: string | null;
  subject: string;
  fromAddress: string;
  fromName: string | null;
  toAddresses: string;
  ccAddresses: string | null;
  bodyText: string | null;
  bodyHtml: string | null;
  sentAt: string;
  customerId: string | null;
  customerName: string | null;
  contactId: string | null;
  inquiryId: string | null;
  readFlag: boolean;
  createTime: string;
}

export interface MailTestResult {
  smtpOk: boolean;
  imapOk: boolean;
  message: string;
}

export interface MailSyncResult {
  accountId: string;
  emailAddress: string;
  fetchedCount: number;
  matchedCustomerCount: number;
  syncTime: string;
  errorMessage: string | null;
}

export interface MailProviderPreset {
  id: string;
  label: string;
  smtpHost: string;
  smtpPort: number;
  smtpSsl: boolean;
  imapHost: string;
  imapPort: number;
  imapSsl: boolean;
  tip: string;
}

export const MAIL_PROVIDER_PRESETS: MailProviderPreset[] = [
  {
    id: 'aliyun',
    label: '阿里企业邮箱',
    smtpHost: 'smtp.qiye.aliyun.com',
    smtpPort: 465,
    smtpSsl: true,
    imapHost: 'imap.qiye.aliyun.com',
    imapPort: 993,
    imapSsl: true,
    tip: '请使用阿里企业邮箱三方客户端安全密码或账号密码。',
  },
  {
    id: 'qq_exmail',
    label: '腾讯企业邮箱',
    smtpHost: 'smtp.exmail.qq.com',
    smtpPort: 465,
    smtpSsl: true,
    imapHost: 'imap.exmail.qq.com',
    imapPort: 993,
    imapSsl: true,
    tip: '请先在腾讯企业邮开启 IMAP/SMTP 服务，并填写客户端专用授权码。',
  },
  {
    id: 'netease_ym',
    label: '网易企业邮箱',
    smtpHost: 'smtp.ym.163.com',
    smtpPort: 465,
    smtpSsl: true,
    imapHost: 'imap.ym.163.com',
    imapPort: 993,
    imapSsl: true,
    tip: '如启用客户端授权码，请在密码栏填写授权码。',
  },
  {
    id: 'm365',
    label: 'Microsoft 365 / Outlook',
    smtpHost: 'smtp.office365.com',
    smtpPort: 587,
    smtpSsl: false,
    imapHost: 'outlook.office365.com',
    imapPort: 993,
    imapSsl: true,
    tip: 'SMTP 使用 587 端口与 STARTTLS，IMAP 使用 993 SSL。',
  },
  {
    id: 'gmail',
    label: 'Gmail / Google Workspace',
    smtpHost: 'smtp.gmail.com',
    smtpPort: 465,
    smtpSsl: true,
    imapHost: 'imap.gmail.com',
    imapPort: 993,
    imapSsl: true,
    tip: '开启两步验证后需在 Google 账号安全中心生成 16 位应用专用密码。',
  },
  {
    id: 'custom',
    label: '自定义自建邮局',
    smtpHost: '',
    smtpPort: 465,
    smtpSsl: true,
    imapHost: '',
    imapPort: 993,
    imapSsl: true,
    tip: '填写企业自建邮局或海外主机提供的 SMTP / IMAP 端口与凭据。',
  },
];

const SIMPLE_EMAIL_RE = /^[^\s,;<>@]+@[^\s,;<>@]+\.[^\s,;<>@]+$/;

export function isSingleEmailValid(raw: string): boolean {
  const trimmed = raw.trim();
  if (!trimmed || trimmed.includes(',') || trimmed.includes(';')) {
    return false;
  }
  return SIMPLE_EMAIL_RE.test(trimmed);
}

export function parseCcAddresses(
  raw: string,
  primaryTo = '',
): { valid: string[]; invalid: string[]; exceeded: boolean } {
  if (!raw.trim()) {
    return { valid: [], invalid: [], exceeded: false };
  }
  const primary = primaryTo.trim().toLowerCase();
  const parts = raw
    .split(/[,;\s]+/)
    .map((p) => p.trim().toLowerCase())
    .filter(Boolean);
  const unique = new Set<string>();
  const invalid: string[] = [];
  for (const item of parts) {
    if (!SIMPLE_EMAIL_RE.test(item)) {
      invalid.push(item);
      continue;
    }
    if (item !== primary) {
      unique.add(item);
    }
  }
  const valid = [...unique];
  return {
    valid: valid.slice(0, 5),
    invalid,
    exceeded: valid.length > 5,
  };
}

export function escapeHtml(raw: string): string {
  return raw
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#39;');
}

export function buildMailSrcDoc(bodyHtml?: string | null, bodyText?: string | null): string {
  const content =
    bodyHtml && bodyHtml.trim().length > 0
      ? bodyHtml
      : `<pre style="white-space:pre-wrap;margin:0;font-family:inherit;">${escapeHtml(bodyText ?? '（无邮件正文内容）')}</pre>`;

  return `<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8" />
<style>
  body {
    margin: 0;
    padding: 14px;
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif;
    font-size: 13px;
    line-height: 1.65;
    color: #1e293b;
    background: #ffffff;
    word-break: break-word;
  }
  a { color: #2563eb; text-decoration: underline; }
  blockquote {
    margin: 10px 0;
    padding: 4px 12px;
    border-left: 3px solid #cbd5e1;
    color: #475569;
  }
  pre { white-space: pre-wrap; }
  table { border-collapse: collapse; max-width: 100%; }
  td, th { border: 1px solid #e2e8f0; padding: 6px 8px; }
</style>
</head>
<body>${content}</body>
</html>`;
}

export const mailApi = {
  listAccounts: () => apiGet<MailAccountItem[]>('/admin-api/mail/account/list'),
  createAccount: (body: {
    displayName: string;
    emailAddress: string;
    smtpHost: string;
    smtpPort: number;
    smtpSsl: boolean;
    imapHost: string;
    imapPort: number;
    imapSsl: boolean;
    username: string;
    password: string;
    signatureHtml?: string;
    enabled: boolean;
    syncEnabled: boolean;
  }) => apiPost<IdResponse>('/admin-api/mail/account/create', body),
  updateAccount: (body: {
    id: string;
    displayName: string;
    emailAddress: string;
    smtpHost: string;
    smtpPort: number;
    smtpSsl: boolean;
    imapHost: string;
    imapPort: number;
    imapSsl: boolean;
    username: string;
    password?: string;
    signatureHtml?: string;
    enabled: boolean;
    syncEnabled: boolean;
  }) => apiPut<MutationResponse>('/admin-api/mail/account/update', body),
  testAccount: (body: {
    accountId?: string;
    emailAddress?: string;
    smtpHost?: string;
    smtpPort?: number;
    smtpSsl?: boolean;
    imapHost?: string;
    imapPort?: number;
    imapSsl?: boolean;
    username?: string;
    password?: string;
  }) => apiPost<MailTestResult>('/admin-api/mail/account/test', body),
  deleteAccount: (id: string) =>
    apiDelete<MutationResponse>(`/admin-api/mail/account/delete?id=${encodeURIComponent(id)}`),

  pageMessages: (params: {
    pageNo?: number;
    pageSize?: number;
    accountId?: string;
    direction?: string;
    keyword?: string;
  }) => apiGet<PageResponse<MailMessageItem>>('/admin-api/mail/message/page', params),
  getMessage: (id: string) =>
    apiGet<MailMessageItem>('/admin-api/mail/message/get', { id }),
  listMessagesByCustomer: (customerId: string) =>
    apiGet<MailMessageItem[]>('/admin-api/mail/message/list-by-customer', { customerId }),
  listMessagesByInquiry: (inquiryId: string) =>
    apiGet<MailMessageItem[]>('/admin-api/mail/message/list-by-inquiry', { inquiryId }),
  syncAccount: (accountId: string) =>
    apiPost<MailSyncResult>('/admin-api/mail/message/sync', { accountId }),
  sendSingleEmail: (body: {
    accountId: string;
    toAddress: string;
    ccAddresses?: string[];
    subject: string;
    bodyText?: string;
    bodyHtml?: string;
    inReplyTo?: string;
    customerId?: string;
    contactId?: string;
    inquiryId?: string;
  }) => apiPost<MailMessageItem>('/admin-api/mail/message/send', body),
};
