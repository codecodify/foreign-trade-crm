import { apiDelete, apiDownloadBlob, apiGet, apiPost, apiPut } from '@/core/api/client';
import type { IdResponse, MutationResponse, PageResponse } from '@/core/api/types';
import type { DedupCheckResponse } from '@/core/layout/GlobalDedupDialog';
import type {
  ContactItem,
  CustomerBlacklistItem,
  CustomerItem,
  CustomerOwnerRecordItem,
  CustomerPoolConfig,
  CustomerTeamMemberItem,
  PoolCustomerDetail,
} from './types';

export interface CustomerPageQueryParams {
  pageNo?: number;
  pageSize?: number;
  sceneType?: string;
  keyword?: string;
  level?: string;
  stage?: string;
  countryCode?: string;
  source?: string;
  ownerUserId?: string;
  deptId?: string;
  dealStatus?: boolean;
  lockStatus?: boolean;
}

export const customerApi = {
  // 客户档案
  pageCustomers: (params: CustomerPageQueryParams) =>
    apiGet<PageResponse<CustomerItem>>('/admin-api/customer/page', params),
  getCustomer: (id: string) =>
    apiGet<CustomerItem>('/admin-api/customer/get', { id }),
  createCustomer: (body: {
    name: string;
    website?: string;
    countryCode?: string;
    level?: string;
    stage?: string;
    source?: string;
    tags?: string;
    ownerUserId?: string;
    contactNextTime?: string;
    remark?: string;
    primaryContact?: {
      name: string;
      title?: string;
      email?: string;
      mobile?: string;
      whatsapp?: string;
      remark?: string;
    };
  }) => apiPost<IdResponse>('/admin-api/customer/create', body),
  updateCustomer: (body: Record<string, unknown> & { id: string }) =>
    apiPut<MutationResponse>('/admin-api/customer/update', body),
  deleteCustomer: (id: string) =>
    apiDelete<MutationResponse>(`/admin-api/customer/delete?id=${encodeURIComponent(id)}`),
  exportCustomersCsv: (params: Omit<CustomerPageQueryParams, 'pageNo' | 'pageSize'>) =>
    apiDownloadBlob('/admin-api/customer/export', params, 'customers.csv'),

  // 联系人
  listContactsByCustomer: (customerId: string) =>
    apiGet<ContactItem[]>('/admin-api/customer/contact/list-by-customer', { customerId }),
  getContact: (id: string) =>
    apiGet<ContactItem>('/admin-api/customer/contact/get', { id }),
  createContact: (body: {
    customerId: string;
    name: string;
    title?: string;
    email?: string;
    mobile?: string;
    whatsapp?: string;
    primaryContact?: boolean;
    remark?: string;
  }) => apiPost<IdResponse>('/admin-api/customer/contact/create', body),
  updateContact: (body: Record<string, unknown> & { id: string }) =>
    apiPut<MutationResponse>('/admin-api/customer/contact/update', body),
  deleteContact: (id: string) =>
    apiDelete<MutationResponse>(
      `/admin-api/customer/contact/delete?id=${encodeURIComponent(id)}`,
    ),
  setPrimaryContact: (body: { id: string; customerId: string }) =>
    apiPut<MutationResponse>('/admin-api/customer/contact/set-primary', {
      id: body.id,
      contactId: body.id,
      customerId: body.customerId,
    }),

  // 查重与黑名单
  checkDedup: (body: {
    companyName?: string;
    name?: string;
    website?: string;
    email?: string;
    mobile?: string;
    phone?: string;
    whatsapp?: string;
    excludeCustomerId?: string;
    excludeContactId?: string;
  }) => apiPost<DedupCheckResponse>('/admin-api/customer/dedup/check', body),
  pageBlacklist: (params: {
    pageNo?: number;
    pageSize?: number;
    matchType?: number;
    status?: number;
    keyword?: string;
  }) => apiGet<PageResponse<CustomerBlacklistItem>>('/admin-api/customer/blacklist/page', params),
  createBlacklist: (body: {
    matchType: number;
    matchValue: string;
    reason?: string;
    status?: number;
  }) => apiPost<IdResponse>('/admin-api/customer/blacklist/create', body),
  updateBlacklistStatus: (id: string, status: number) =>
    apiPut<MutationResponse>('/admin-api/customer/blacklist/update-status', { id, status }),
  deleteBlacklist: (id: string) =>
    apiDelete<MutationResponse>(
      `/admin-api/customer/blacklist/delete?id=${encodeURIComponent(id)}`,
    ),

  // 公海与流转
  pagePool: (params: {
    pageNo?: number;
    pageSize?: number;
    keyword?: string;
    level?: string;
    stage?: string;
    countryCode?: string;
    source?: string;
  }) => apiGet<PageResponse<CustomerItem>>('/admin-api/customer/pool/page', params),
  getPoolDetail: (id: string) =>
    apiGet<PoolCustomerDetail>('/admin-api/customer/pool/get', { id }),
  claimPoolCustomer: (customerId: string) =>
    apiPost<MutationResponse>('/admin-api/customer/pool/claim', { customerId }),
  assignPoolCustomer: (body: {
    customerId: string;
    targetOwnerUserId: string;
    reason?: string;
  }) => apiPost<MutationResponse>('/admin-api/customer/pool/assign', body),
  putBackToPool: (body: { customerId: string; reason?: string }) =>
    apiPost<MutationResponse>('/admin-api/customer/pool/put-back', body),
  lockCustomer: (customerId: string) =>
    apiPut<MutationResponse>('/admin-api/customer/lock', { customerId }),
  unlockCustomer: (customerId: string) =>
    apiPut<MutationResponse>('/admin-api/customer/unlock', { customerId }),
  pageExpiringPool: (params: {
    pageNo?: number;
    pageSize?: number;
    keyword?: string;
    level?: string;
    stage?: string;
    countryCode?: string;
    source?: string;
  }) => apiGet<PageResponse<CustomerItem>>('/admin-api/customer/pool/expiring-page', params),
  listOwnerRecords: (customerId: string) =>
    apiGet<CustomerOwnerRecordItem[]>('/admin-api/customer/owner-record/list', { customerId }),

  // 公海配置
  getPoolConfig: () =>
    apiGet<CustomerPoolConfig>('/admin-api/customer/pool-config/get'),
  updatePoolConfig: (body: Omit<CustomerPoolConfig, 'id' | 'updateTime'>) =>
    apiPut<MutationResponse>('/admin-api/customer/pool-config/update', body),
  recycleExpiredPoolNow: () =>
    apiPost<{ recycledCount: number }>('/admin-api/customer/pool/recycle-now'),

  // 团队协作、转移与合并
  listTeamMembers: (customerId: string) =>
    apiGet<CustomerTeamMemberItem[]>('/admin-api/customer/team/list', { customerId }),
  addTeamMember: (body: {
    customerId: string;
    userId: string;
    permissionLevel: number;
  }) => apiPost<MutationResponse>('/admin-api/customer/team/add', body),
  removeTeamMember: (customerId: string, userId: string) =>
    apiDelete<MutationResponse>(
      `/admin-api/customer/team/remove?customerId=${encodeURIComponent(customerId)}&userId=${encodeURIComponent(userId)}`,
    ),
  transferCustomers: (body: {
    customerIds: string[];
    targetOwnerUserId: string;
    oldOwnerPermissionStrategy?: string;
    cascadeBizTypes?: string[];
    reason?: string;
  }) => apiPost<MutationResponse>('/admin-api/customer/transfer', body),
  mergeCustomers: (body: {
    sourceCustomerId: string;
    targetCustomerId: string;
    reason?: string;
  }) => apiPost<MutationResponse>('/admin-api/customer/merge', body),
};
