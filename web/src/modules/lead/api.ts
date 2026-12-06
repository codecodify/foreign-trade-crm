import { apiDelete, apiGet, apiPost, apiPut } from '@/core/api/client';
import type { IdResponse, MutationResponse, PageResponse } from '@/core/api/types';
import type { LeadDuplicateMatch, LeadItem, LeadTransformResponse } from './types';

export const leadApi = {
  pageLeads: (params: {
    pageNo?: number;
    pageSize?: number;
    status?: number;
    source?: string;
    ownerUserId?: string;
    keyword?: string;
  }) => apiGet<PageResponse<LeadItem>>('/admin-api/lead/page', params),
  getLead: (id: string) => apiGet<LeadItem>('/admin-api/lead/get', { id }),
  createLead: (body: {
    name: string;
    contactName?: string;
    contactTitle?: string;
    email?: string;
    mobile?: string;
    whatsapp?: string;
    website?: string;
    countryCode?: string;
    source?: string;
    productIntent?: string;
    ownerUserId?: string;
    contactNextTime?: string;
    remark?: string;
  }) => apiPost<IdResponse>('/admin-api/lead/create', body),
  updateLead: (body: Record<string, unknown> & { id: string }) =>
    apiPut<MutationResponse>('/admin-api/lead/update', body),
  deleteLead: (id: string) =>
    apiDelete<MutationResponse>(`/admin-api/lead/delete?id=${encodeURIComponent(id)}`),
  checkDuplicates: (id: string) =>
    apiGet<LeadDuplicateMatch[]>('/admin-api/lead/check-duplicates', { id }),
  transformLead: (body: {
    leadId: string;
    customerName?: string;
    level?: string;
    stage?: string;
    tags?: string;
  }) => apiPost<LeadTransformResponse>('/admin-api/lead/transform', body),
  disqualifyLead: (body: { id: string; disqualifyReason?: string }) =>
    apiPost<MutationResponse>('/admin-api/lead/disqualify', body),
  reopenLead: (id: string) =>
    apiPost<MutationResponse>('/admin-api/lead/reopen', { id }),
  transferLead: (body: { id: string; targetOwnerUserId: string }) =>
    apiPost<MutationResponse>('/admin-api/lead/transfer', body),
};
