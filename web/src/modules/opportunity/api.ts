import { apiDelete, apiGet, apiPost, apiPut } from '@/core/api/client';
import type { IdResponse, MutationResponse, PageResponse } from '@/core/api/types';
import type { OpportunityItem, OpportunityItemEntry } from './types';

export const opportunityApi = {
  pageOpportunities: (params: {
    pageNo?: number;
    pageSize?: number;
    customerId?: string;
    stage?: string;
    ownerUserId?: string;
    keyword?: string;
  }) => apiGet<PageResponse<OpportunityItem>>('/admin-api/opportunity/page', params),

  getOpportunity: (id: string) =>
    apiGet<OpportunityItem>('/admin-api/opportunity/get', { id }),

  createOpportunity: (body: {
    name: string;
    customerId: string;
    contactId?: string;
    stage?: string;
    winRate?: number;
    currency?: string;
    expectedAmount?: number;
    expectedCloseDate?: string;
    ownerUserId?: string;
    remark?: string;
    items?: OpportunityItemEntry[];
  }) => apiPost<IdResponse>('/admin-api/opportunity/create', body),

  updateOpportunity: (body: Record<string, unknown> & { id: string }) =>
    apiPut<MutationResponse>('/admin-api/opportunity/update', body),

  replaceItems: (body: { opportunityId: string; items: OpportunityItemEntry[] }) =>
    apiPut<MutationResponse>('/admin-api/opportunity/replace-items', body),

  advanceStage: (body: {
    id: string;
    targetStage: string;
    winRate?: number;
    loseReason?: string;
  }) => apiPost<MutationResponse>('/admin-api/opportunity/advance-stage', body),

  reopenOpportunity: (id: string) =>
    apiPost<MutationResponse>('/admin-api/opportunity/reopen', { id }),

  transferOpportunity: (body: { id: string; targetOwnerUserId: string }) =>
    apiPost<MutationResponse>('/admin-api/opportunity/transfer', body),

  deleteOpportunity: (id: string) =>
    apiDelete<MutationResponse>(`/admin-api/opportunity/delete?id=${encodeURIComponent(id)}`),
};
