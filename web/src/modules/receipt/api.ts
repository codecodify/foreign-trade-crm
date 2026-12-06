import { apiDelete, apiGet, apiPost, apiPut } from '@/core/api/client';
import type { IdResponse, MutationResponse, PageResponse } from '@/core/api/types';
import type { ReceiptItem, ReceiptPlanItem } from './types';

export const receiptApi = {
  // 分期回款计划
  pagePlans: (params: {
    pageNo?: number;
    pageSize?: number;
    customerId?: string;
    orderId?: string;
    status?: number;
    ownerUserId?: string;
  }) => apiGet<PageResponse<ReceiptPlanItem>>('/admin-api/receipt/plan/page', params),

  getPlan: (id: string) =>
    apiGet<ReceiptPlanItem>('/admin-api/receipt/plan/get', { id }),

  createPlan: (body: {
    customerId: string;
    orderId: string;
    periodNo: number;
    paymentType?: string;
    currency?: string;
    plannedAmount: number;
    plannedDate: string;
    remindDays?: number;
    ownerUserId?: string;
    remark?: string;
  }) => apiPost<IdResponse>('/admin-api/receipt/plan/create', body),

  updatePlan: (body: {
    id: string;
    periodNo: number;
    paymentType?: string;
    plannedAmount: number;
    plannedDate: string;
    remindDays?: number;
    remark?: string;
  }) => apiPut<MutationResponse>('/admin-api/receipt/plan/update', body),

  deletePlan: (id: string) =>
    apiDelete<MutationResponse>(`/admin-api/receipt/plan/delete?id=${encodeURIComponent(id)}`),

  // 销售回款单
  pageReceipts: (params: {
    pageNo?: number;
    pageSize?: number;
    customerId?: string;
    orderId?: string;
    planId?: string;
    status?: number;
    ownerUserId?: string;
    keyword?: string;
  }) => apiGet<PageResponse<ReceiptItem>>('/admin-api/receipt/page', params),

  getReceipt: (id: string) =>
    apiGet<ReceiptItem>('/admin-api/receipt/get', { id }),

  createReceipt: (body: {
    receiptNo?: string;
    customerId: string;
    orderId: string;
    planId?: string;
    paymentType?: string;
    paymentMethod?: string;
    currency?: string;
    exchangeRate?: number;
    amount: number;
    bankFeeAmount?: number;
    receiptDate?: string;
    bankReference?: string;
    ownerUserId?: string;
    remark?: string;
  }) => apiPost<IdResponse>('/admin-api/receipt/create', body),

  updateReceipt: (body: {
    id: string;
    planId?: string | null;
    paymentType?: string;
    paymentMethod?: string;
    currency?: string;
    exchangeRate?: number;
    amount: number;
    bankFeeAmount?: number;
    receiptDate?: string;
    bankReference?: string;
    remark?: string;
  }) => apiPut<MutationResponse>('/admin-api/receipt/update', body),

  submitReceipt: (id: string) =>
    apiPost<MutationResponse>('/admin-api/receipt/submit', { id }),

  approveReceipt: (id: string) =>
    apiPost<MutationResponse>('/admin-api/receipt/approve', { id }),

  rejectReceipt: (body: { id: string; rejectReason: string }) =>
    apiPost<MutationResponse>('/admin-api/receipt/reject', body),

  withdrawReceipt: (id: string) =>
    apiPost<MutationResponse>('/admin-api/receipt/withdraw', { id }),

  deleteReceipt: (id: string) =>
    apiDelete<MutationResponse>(`/admin-api/receipt/delete?id=${encodeURIComponent(id)}`),
};
