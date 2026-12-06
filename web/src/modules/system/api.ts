import { apiDelete, apiGet, apiPost, apiPut } from '@/core/api/client';
import type { IdResponse, MutationResponse, PageResponse } from '@/core/api/types';
import type {
  CurrencyConfig,
  DeptCreatePayload,
  DeptItem,
  FixedRateItem,
  LoginLogItem,
  MenuItem,
  RoleDetail,
  RoleItem,
  UserCreatePayload,
  UserCreateResponse,
  UserItem,
} from './types';

export const systemApi = {
  // 部门管理
  listDepts: (params?: { name?: string; status?: number }) =>
    apiGet<DeptItem[]>('/admin-api/system/dept/list', params),
  createDept: (body: DeptCreatePayload) =>
    apiPost<IdResponse>('/admin-api/system/dept/create', body),
  updateDept: (body: Record<string, unknown> & { id: string }) =>
    apiPut<MutationResponse>('/admin-api/system/dept/update', body),
  deleteDept: (id: string) =>
    apiDelete<MutationResponse>(`/admin-api/system/dept/delete?id=${encodeURIComponent(id)}`),

  // 用户管理
  pageUsers: (params: {
    pageNo?: number;
    pageSize?: number;
    deptId?: string;
    status?: number;
    keyword?: string;
  }) => apiGet<PageResponse<UserItem>>('/admin-api/system/user/page', params),
  getUser: (id: string) =>
    apiGet<UserItem>('/admin-api/system/user/get', { id }),
  createUser: (body: UserCreatePayload) =>
    apiPost<UserCreateResponse>('/admin-api/system/user/create', body),
  updateUser: (body: Record<string, unknown> & { id: string }) =>
    apiPut<MutationResponse>('/admin-api/system/user/update', body),
  updateUserStatus: (id: string, status: number) =>
    apiPut<MutationResponse>('/admin-api/system/user/update-status', { id, status }),
  deleteUser: (id: string) =>
    apiDelete<MutationResponse>(`/admin-api/system/user/delete?id=${encodeURIComponent(id)}`),
  revokeUserTokens: (userId: string) =>
    apiDelete<MutationResponse>(
      `/admin-api/system/user/delete-token?userId=${encodeURIComponent(userId)}`,
    ),

  // 角色与授权
  pageRoles: (params: {
    pageNo?: number;
    pageSize?: number;
    status?: number;
    keyword?: string;
  }) => apiGet<PageResponse<RoleItem>>('/admin-api/system/role/page', params),
  getRole: (id: string) =>
    apiGet<RoleDetail>('/admin-api/system/role/get', { id }),
  createRole: (body: { code: string; name: string; sort?: number; remark?: string }) =>
    apiPost<IdResponse>('/admin-api/system/role/create', body),
  updateRole: (body: { id: string; name: string; sort: number; status: number; remark?: string }) =>
    apiPut<MutationResponse>('/admin-api/system/role/update', body),
  deleteRole: (id: string) =>
    apiDelete<MutationResponse>(`/admin-api/system/role/delete?id=${encodeURIComponent(id)}`),
  assignRoleMenu: (body: {
    roleId: string;
    expectedMenuIds: string[];
    menuIds: string[];
  }) => apiPut<MutationResponse>('/admin-api/system/role/assign-menu', body),
  assignRoleDataScope: (body: {
    roleId: string;
    dataScope: number;
    deptIds?: string[];
  }) => apiPut<MutationResponse>('/admin-api/system/role/assign-data-scope-dept', body),

  listUserRoles: (userId: string) =>
    apiGet<{ userId: string; roleIds: string[] }>(
      '/admin-api/system/permission/list-user-roles',
      { userId },
    ),
  assignUserRole: (body: {
    userId: string;
    expectedRoleIds: string[];
    roleIds: string[];
  }) => apiPut<MutationResponse>('/admin-api/system/permission/assign-user-role', body),

  // 菜单管理
  listMenus: () => apiGet<MenuItem[]>('/admin-api/system/menu/list'),
  createMenu: (body: {
    parentId: string;
    name: string;
    type: number;
    perms?: string;
    path?: string;
    icon?: string;
    sort: number;
    status: number;
  }) => apiPost<IdResponse>('/admin-api/system/menu/create', body),
  updateMenu: (body: {
    id: string;
    parentId: string;
    name: string;
    type: number;
    perms?: string;
    path?: string;
    icon?: string;
    sort: number;
    status: number;
  }) => apiPut<MutationResponse>('/admin-api/system/menu/update', body),
  deleteMenu: (id: string) =>
    apiDelete<MutationResponse>(`/admin-api/system/menu/delete?id=${encodeURIComponent(id)}`),

  // 登录日志
  pageLoginLogs: (params: {
    pageNo?: number;
    pageSize?: number;
    username?: string;
    ip?: string;
    success?: boolean;
    startTime?: string;
    endTime?: string;
  }) => apiGet<PageResponse<LoginLogItem>>('/admin-api/system/login-log/page', params),

  // 币种与汇率
  getCurrencyConfig: () =>
    apiGet<CurrencyConfig>('/admin-api/system/currency-config/get'),
  updateCurrencyConfig: (body: {
    mainCurrency?: string;
    fixedRates?: FixedRateItem[];
  }) => apiPut<CurrencyConfig>('/admin-api/system/currency-config/update', body),

  // 员工离职一键交接
  previewUserHandover: (fromUserId: string) =>
    apiGet<{
      fromUserId: string;
      fromNickname: string;
      userStatus: number;
      totalPendingCount: number;
      items: { bizType: string; displayName: string; pendingCount: number }[];
    }>('/admin-api/system/user/handover/preview', { fromUserId }),
  executeUserHandover: (body: {
    fromUserId: string;
    targetUserId: string;
    customerStrategy: 'TRANSFER_TO_USER' | 'RETURN_TO_POOL';
    disableSourceUser: boolean;
    reason?: string;
  }) =>
    apiPost<{
      fromUserId: string;
      targetUserId: string;
      sourceUserDisabled: boolean;
      totalTransferredCount: number;
      items: { bizType: string; displayName: string; transferredCount: number }[];
    }>('/admin-api/system/user/handover/execute', body),
};
