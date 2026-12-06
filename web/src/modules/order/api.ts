import { apiDelete, apiGet, apiPost, apiPut } from '@/core/api/client';
import type { IdResponse, MutationResponse, PageResponse } from '@/core/api/types';
import type { OrderItem, OrderItemEntry } from './types';

export const orderApi = {
  pageOrders: (params: {
    pageNo?: number;
    pageSize?: number;
    customerId?: string;
    opportunityId?: string;
    quotationId?: string;
    approvalStatus?: number;
    fulfillmentStatus?: number;
    ownerUserId?: string;
    keyword?: string;
  }) => apiGet<PageResponse<OrderItem>>('/admin-api/order/page', params),

  getOrder: (id: string) =>
    apiGet<OrderItem>('/admin-api/order/get', { id }),

  createOrder: (body: {
    orderNo?: string;
    title: string;
    customerId: string;
    opportunityId?: string;
    quotationId?: string;
    contactId?: string;
    currency?: string;
    exchangeRate?: number;
    incoterm?: string;
    paymentTerms?: string;
    orderDate?: string;
    deliveryDate?: string;
    discountPercent?: number;
    freightAmount?: number;
    insuranceAmount?: number;
    ownerUserId?: string;
    performanceOwnerUserId?: string;
    remark?: string;
    items: OrderItemEntry[];
  }) => apiPost<IdResponse>('/admin-api/order/create', body),

  createOrderFromQuotation: (body: {
    quotationId: string;
    orderNo?: string;
    title?: string;
    paymentTerms?: string;
    orderDate?: string;
    deliveryDate?: string;
    performanceOwnerUserId?: string;
    remark?: string;
  }) => apiPost<IdResponse>('/admin-api/order/create-from-quotation', body),

  updateOrder: (body: {
    id: string;
    title: string;
    opportunityId?: string | null;
    quotationId?: string | null;
    contactId?: string | null;
    currency?: string;
    exchangeRate?: number;
    incoterm?: string;
    paymentTerms?: string;
    orderDate?: string;
    deliveryDate?: string;
    discountPercent?: number;
    freightAmount?: number;
    insuranceAmount?: number;
    remark?: string;
    items: OrderItemEntry[];
  }) => apiPut<MutationResponse>('/admin-api/order/update', body),

  submitOrder: (id: string) =>
    apiPost<MutationResponse>('/admin-api/order/submit', { id }),

  approveOrder: (id: string) =>
    apiPost<MutationResponse>('/admin-api/order/approve', { id }),

  rejectOrder: (body: { id: string; rejectReason: string }) =>
    apiPost<MutationResponse>('/admin-api/order/reject', body),

  withdrawOrder: (id: string) =>
    apiPost<MutationResponse>('/admin-api/order/withdraw', { id }),

  confirmOrder: (id: string) =>
    apiPost<MutationResponse>('/admin-api/order/confirm', { id }),

  advanceFulfillmentStatus: (body: { id: string; targetFulfillmentStatus: string }) =>
    apiPost<MutationResponse>('/admin-api/order/advance-status', body),

  cancelOrder: (body: { id: string; cancelReason: string }) =>
    apiPost<MutationResponse>('/admin-api/order/cancel', body),

  transferOrder: (body: {
    id: string;
    targetOwnerUserId: string;
    alsoTransferPerformance?: boolean;
  }) => apiPost<MutationResponse>('/admin-api/order/transfer', body),

  deleteOrder: (id: string) =>
    apiDelete<MutationResponse>(`/admin-api/order/delete?id=${encodeURIComponent(id)}`),
};
