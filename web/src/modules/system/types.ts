export interface DeptItem {
  id: string;
  parentId: string;
  name: string;
  leaderUserId: string | null;
  sort: number;
  status: number;
  createTime: string;
}

export interface DeptCreatePayload {
  name: string;
  parentId: string;
  leaderUserId?: string | null;
  sort?: number;
  status?: number;
}

export interface UserItem {
  id: string;
  username: string;
  nickname: string;
  deptId: string | null;
  email: string | null;
  mobile: string | null;
  workStartTime: string | null;
  workEndTime: string | null;
  passwordChangeRequired: boolean;
  status: number;
  remark: string | null;
  createTime: string;
}

export interface UserCreatePayload {
  username: string;
  password?: string;
  nickname: string;
  deptId?: string | null;
  email?: string;
  mobile?: string;
  workStartTime?: string;
  workEndTime?: string;
  status?: number;
  remark?: string;
}

export interface UserCreateResponse {
  id: string;
  password: string | null;
}

export interface RoleItem {
  id: string;
  code: string;
  name: string;
  dataScope: number;
  sort: number;
  status: number;
  remark: string | null;
}

export interface RoleDetail extends RoleItem {
  menuIds: string[];
  deptIds: string[];
}

export interface MenuItem {
  id: string;
  parentId: string;
  name: string;
  type: number; // 1目录 2菜单 3按钮
  perms: string | null;
  sort: number;
  status: number;
}

export interface LoginLogItem {
  id: string;
  username: string;
  success: boolean;
  ip: string | null;
  userAgent: string | null;
  message: string | null;
  createTime: string;
}

export interface FixedRateItem {
  currency: string;
  rate: number;
}

export interface CurrencyConfig {
  mainCurrency: string | null;
  fixedRates: FixedRateItem[];
}
