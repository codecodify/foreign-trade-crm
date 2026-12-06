import { apiDelete, apiGet, apiPost } from '@/core/api/client';
import type { IdResponse, MutationResponse, PageResponse } from '@/core/api/types';
import type { InquiryItem } from './types';

export const inquiryApi = {
  pageInquiries: (params: {
    pageNo?: number;
    pageSize?: number;
    status?: number;
    grade?: string;
    source?: string;
    ownerUserId?: string;
    pendingPool?: boolean;
    keyword?: string;
  }) => apiGet<PageResponse<InquiryItem>>('/admin-api/inquiry/page', params),
  getInquiry: (id: string) =>
    apiGet<InquiryItem>('/admin-api/inquiry/get', { id }),
  createInquiry: (body: {
    source?: string;
    subject: string;
    content: string;
    companyName?: string;
    contactName?: string;
    email?: string;
    mobile?: string;
    whatsapp?: string;
    website?: string;
    countryCode?: string;
    productId?: string;
    productCategoryId?: string;
    expectedQuantity?: number;
    ownerUserId?: string;
  }) => apiPost<IdResponse>('/admin-api/inquiry/create', body),
  classifyInquiry: (body: { id: string; grade: string; gradeReason?: string }) =>
    apiPost<MutationResponse>('/admin-api/inquiry/classify', body),
  assignInquiry: (body: { id: string; targetOwnerUserId: string }) =>
    apiPost<MutationResponse>('/admin-api/inquiry/assign', body),
  claimInquiry: (id: string) =>
    apiPost<MutationResponse>('/admin-api/inquiry/claim', { id }),
  replyInquiry: (id: string) =>
    apiPost<MutationResponse>('/admin-api/inquiry/reply', { id }),
  convertToLead: (id: string) =>
    apiPost<{ inquiryId: string; leadId: string }>('/admin-api/inquiry/convert-to-lead', { id }),
  linkCustomer: (body: { id: string; customerId: string }) =>
    apiPost<MutationResponse>('/admin-api/inquiry/link-customer', body),
  unlinkInquiry: (id: string) =>
    apiPost<MutationResponse>('/admin-api/inquiry/unlink', { id }),
  ignoreInquiry: (body: { id: string; ignoreReason?: string }) =>
    apiPost<MutationResponse>('/admin-api/inquiry/ignore', body),
  restoreInquiry: (id: string) =>
    apiPost<MutationResponse>('/admin-api/inquiry/restore', { id }),
  deleteInquiry: (id: string) =>
    apiDelete<MutationResponse>(`/admin-api/inquiry/delete?id=${encodeURIComponent(id)}`),
};
