export type CustomerLevel = 'A' | 'B' | 'C' | 'D' | 'E';

export type CustomerStage =
  | 'POTENTIAL'
  | 'INQUIRY'
  | 'SAMPLE'
  | 'DEAL'
  | 'REPURCHASE';

export type CustomerSceneType =
  | 'ALL'
  | 'OWNED_BY_ME'
  | 'PARTICIPATED_BY_ME'
  | 'SUBORDINATE';

export interface ContactItem {
  id: string;
  customerId: string;
  name: string;
  title: string | null;
  email: string | null;
  mobile: string | null;
  whatsapp: string | null;
  primaryContact: boolean;
  remark: string | null;
  createTime: string;
}

export interface CustomerItem {
  id: string;
  name: string;
  website: string | null;
  domain: string | null;
  countryCode: string | null;
  level: CustomerLevel | string;
  stage: CustomerStage | string;
  source: string | null;
  tags: string | null;
  ownerUserId: string | null;
  deptId: string | null;
  ownerTime: string | null;
  preOwnerUserId: string | null;
  poolEnteredTime: string | null;
  poolReason: string | null;
  poolGroupId: string | null;
  dealStatus: boolean;
  lockStatus: boolean;
  contactLastTime: string | null;
  contactNextTime: string | null;
  remark: string | null;
  createTime: string;
  primaryContact: ContactItem | null;
  myPermissionLevel: number | null;
}

export interface CustomerOwnerRecordItem {
  id: string;
  customerId: string;
  actionType: number; // 1建档 2领取 3退回公海 4自动回收 5主管分配 6转移 7合并
  fromUserId: string | null;
  fromUserName: string | null;
  toUserId: string | null;
  toUserName: string | null;
  operatorUserId: string | null;
  operatorUserName: string | null;
  reason: string | null;
  createTime: string;
}

export interface PoolCustomerDetail {
  customer: CustomerItem;
  contacts: ContactItem[];
  ownerRecords: CustomerOwnerRecordItem[];
}

export interface CustomerTeamMemberItem {
  userId: string;
  username: string;
  nickname: string;
  deptId: string | null;
  deptName: string | null;
  permissionLevel: number; // 10读写 20只读
  owner: boolean;
}

export interface CustomerPoolConfig {
  id: string;
  enabled: boolean;
  defaultFollowExpireDays: number;
  defaultDealExpireDays: number;
  levelFollowDaysJson: string;
  notifyDays: number;
  cooldownDays: number;
  maxOwnerCount: number;
  dealCountInLimit: boolean;
  maxLockCount: number;
  maxClaimPerMonth: number;
  updateTime: string | null;
}

export interface CustomerBlacklistItem {
  id: string;
  matchType: number; // 1邮箱 2域名 3公司名
  matchValue: string;
  normalizedValue: string;
  reason: string | null;
  status: number; // 0启用 1停用
  createTime: string;
}

export const CUSTOMER_LEVELS: { value: CustomerLevel; label: string }[] = [
  { value: 'A', label: 'A · 成交大客户' },
  { value: 'B', label: 'B · 一般成交/重点' },
  { value: 'C', label: 'C · 销售推进中' },
  { value: 'D', label: 'D · 待培育开发' },
  { value: 'E', label: 'E · 初步建档' },
];

export const CUSTOMER_STAGES: { value: CustomerStage; label: string }[] = [
  { value: 'POTENTIAL', label: '潜在客户' },
  { value: 'INQUIRY', label: '询盘阶段' },
  { value: 'SAMPLE', label: '样品阶段' },
  { value: 'DEAL', label: '已成交' },
  { value: 'REPURCHASE', label: '复购阶段' },
];

export const OWNER_ACTION_LABELS: Record<number, string> = {
  1: '首次建档',
  2: '公海领取',
  3: '退回公海',
  4: '自动回收',
  5: '主管分配',
  6: '客户转移',
  7: '合并归属',
};

export const BLACKLIST_MATCH_TYPES: { value: number; label: string }[] = [
  { value: 1, label: '邮箱地址' },
  { value: 2, label: '企业域名' },
  { value: 3, label: '公司名称' },
];

export const CASCADE_BIZ_OPTIONS = [
  { value: 'activity', label: '未完成待办任务 (activity)' },
  { value: 'opportunity', label: '进行中商机 (opportunity)' },
  { value: 'quotation', label: '报价单 / PI (quotation)' },
  { value: 'order', label: '销售订单 (order)' },
  { value: 'receipt', label: '回款计划与回款单 (receipt)' },
] as const;
