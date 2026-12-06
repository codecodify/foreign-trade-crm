export interface LeadItem {
  id: string;
  name: string;
  contactName: string | null;
  contactTitle: string | null;
  email: string | null;
  mobile: string | null;
  whatsapp: string | null;
  website: string | null;
  countryCode: string | null;
  source: string | null;
  productIntent: string | null;
  status: number; // 0未跟进 1跟进中 2已转化 3无效
  disqualifyReason: string | null;
  customerId: string | null;
  transformTime: string | null;
  ownerUserId: string;
  ownerUserName: string | null;
  deptId: string | null;
  contactLastTime: string | null;
  contactNextTime: string | null;
  remark: string | null;
  createTime: string;
}

export interface LeadDuplicateMatch {
  customerId: string;
  customerName: string;
  ownershipState: 'PRIVATE' | 'POOL' | string;
  ownerUserId: string | null;
  ownerNickname: string | null;
  deptName: string | null;
  matchedDimension: string;
  maskedMatchedValue: string;
  exactMatch: boolean;
}

export interface LeadTransformResponse {
  leadId: string;
  customerId: string;
  migratedFollowUpCount: number;
}

export const LEAD_STATUS_LABELS: Record<number, string> = {
  0: '未跟进',
  1: '跟进中',
  2: '已转化',
  3: '无效',
};
