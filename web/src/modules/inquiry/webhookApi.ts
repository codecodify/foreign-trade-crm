import { apiDelete, apiGet, apiPost, apiPut } from '@/core/api/client';
import type { MutationResponse } from '@/core/api/types';

export interface WebhookChannelItem {
  id: string;
  name: string;
  channelKey: string;
  secretPreview: string;
  defaultSource: 'WEBSITE_FORM' | 'PLATFORM' | 'EMAIL' | string;
  defaultProductCategoryId: string | null;
  rateLimitPerMin: number;
  enabled: boolean;
  remark: string | null;
  createTime: string;
  updateTime: string;
}

export interface WebhookChannelSecretResult {
  id: string;
  channelKey: string;
  signingSecret: string;
  webhookPath: string;
}

export const webhookApi = {
  listChannels: () =>
    apiGet<WebhookChannelItem[]>('/admin-api/inquiry/webhook-channel/list'),

  createChannel: (body: {
    name: string;
    channelKey: string;
    defaultSource?: string;
    defaultProductCategoryId?: string | null;
    rateLimitPerMin?: number;
    remark?: string;
  }) =>
    apiPost<WebhookChannelSecretResult>('/admin-api/inquiry/webhook-channel/create', body),

  updateChannel: (body: {
    id: string;
    name: string;
    defaultSource?: string;
    defaultProductCategoryId?: string | null;
    rateLimitPerMin?: number;
    remark?: string;
  }) =>
    apiPut<MutationResponse>('/admin-api/inquiry/webhook-channel/update', body),

  toggleChannel: (body: { id: string; enabled: boolean }) =>
    apiPost<MutationResponse>('/admin-api/inquiry/webhook-channel/toggle', body),

  rotateSecret: (id: string) =>
    apiPost<WebhookChannelSecretResult>('/admin-api/inquiry/webhook-channel/rotate-secret', { id }),

  deleteChannel: (id: string) =>
    apiDelete<MutationResponse>(
      `/admin-api/inquiry/webhook-channel/delete?id=${encodeURIComponent(id)}`,
    ),
};
