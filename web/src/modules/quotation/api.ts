import { apiDelete, apiGet, apiPost, apiPut } from '@/core/api/client';
import type { IdResponse, MutationResponse, PageResponse } from '@/core/api/types';
import type {
  QuotationConvertToPiResponse,
  QuotationItem,
  QuotationItemEntry,
} from './types';

export const quotationApi = {
  pageQuotations: (params: {
    pageNo?: number;
    pageSize?: number;
    customerId?: string;
    opportunityId?: string;
    status?: number;
    ownerUserId?: string;
    keyword?: string;
  }) => apiGet<PageResponse<QuotationItem>>('/admin-api/quotation/page', params),

  getQuotation: (id: string) =>
    apiGet<QuotationItem>('/admin-api/quotation/get', { id }),

  createQuotation: (body: {
    quoteNo?: string;
    customerId: string;
    opportunityId?: string;
    contactId?: string;
    currency?: string;
    exchangeRate?: number;
    incoterm?: string;
    validUntil?: string;
    discountPercent?: number;
    freightAmount?: number;
    insuranceAmount?: number;
    ownerUserId?: string;
    remark?: string;
    items: QuotationItemEntry[];
  }) => apiPost<IdResponse>('/admin-api/quotation/create', body),

  updateQuotation: (body: {
    id: string;
    opportunityId?: string | null;
    contactId?: string | null;
    currency?: string;
    exchangeRate?: number;
    incoterm?: string;
    validUntil?: string;
    discountPercent?: number;
    freightAmount?: number;
    insuranceAmount?: number;
    remark?: string;
    items: QuotationItemEntry[];
  }) => apiPut<MutationResponse>('/admin-api/quotation/update', body),

  submitQuotation: (id: string) =>
    apiPost<MutationResponse>('/admin-api/quotation/submit', { id }),

  approveQuotation: (id: string) =>
    apiPost<MutationResponse>('/admin-api/quotation/approve', { id }),

  rejectQuotation: (body: { id: string; rejectReason: string }) =>
    apiPost<MutationResponse>('/admin-api/quotation/reject', body),

  withdrawQuotation: (id: string) =>
    apiPost<MutationResponse>('/admin-api/quotation/withdraw', { id }),

  sendQuotation: (id: string) =>
    apiPost<MutationResponse>('/admin-api/quotation/send', { id }),

  confirmQuotation: (id: string) =>
    apiPost<MutationResponse>('/admin-api/quotation/confirm', { id }),

  convertToPi: (body: { id: string; piNo?: string }) =>
    apiPost<QuotationConvertToPiResponse>('/admin-api/quotation/convert-to-pi', body),

  deleteQuotation: (id: string) =>
    apiDelete<MutationResponse>(`/admin-api/quotation/delete?id=${encodeURIComponent(id)}`),
};
