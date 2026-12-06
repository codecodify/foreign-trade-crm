export type InquirySource = 'WEBSITE_FORM' | 'EMAIL' | 'PLATFORM' | 'MANUAL';
export type InquiryGrade = 'A' | 'B' | 'C' | 'SPAM';

export interface InquiryItem {
  id: string;
  source: InquirySource | string;
  subject: string;
  content: string;
  companyName: string | null;
  contactName: string | null;
  email: string | null;
  mobile: string | null;
  whatsapp: string | null;
  website: string | null;
  countryCode: string | null;
  productId: string | null;
  productCategoryId: string | null;
  expectedQuantity: number | null;
  grade: InquiryGrade | string;
  gradeReason: string | null;
  status: number; // 1已分级 2待分配 3已分配 4已回复 5已转化 6已忽略
  ownerUserId: string | null;
  ownerUserName: string | null;
  deptId: string | null;
  assignRule: string | null;
  assignTime: string | null;
  slaDeadlineTime: string | null;
  firstReplyAt: string | null;
  leadId: string | null;
  customerId: string | null;
  convertTime: string | null;
  ignoreReason: string | null;
  createTime: string;
}

export const INQUIRY_SOURCES: { value: InquirySource; label: string }[] = [
  { value: 'WEBSITE_FORM', label: '独立站表单' },
  { value: 'EMAIL', label: '企业邮箱' },
  { value: 'PLATFORM', label: '平台询盘' },
  { value: 'MANUAL', label: '手动录入' },
];

export const INQUIRY_GRADES: { value: InquiryGrade; label: string }[] = [
  { value: 'A', label: 'A · 高意向' },
  { value: 'B', label: 'B · 普通询盘' },
  { value: 'C', label: 'C · 待核实' },
  { value: 'SPAM', label: 'SPAM · 垃圾/推销' },
];

export const INQUIRY_STATUS_LABELS: Record<number, string> = {
  1: '已分级',
  2: '待分配（抢单池）',
  3: '已分配',
  4: '已回复',
  5: '已转化',
  6: '已忽略',
};
