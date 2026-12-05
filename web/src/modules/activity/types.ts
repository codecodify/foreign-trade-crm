export type FollowUpWay =
  | 'EMAIL'
  | 'PHONE'
  | 'WHATSAPP'
  | 'MEETING'
  | 'EXHIBITION'
  | 'OTHER';

export interface FollowUpItem {
  id: string;
  bizType: string;
  bizId: string;
  customerId: string | null;
  contactId: string | null;
  contactName: string | null;
  followUpWay: FollowUpWay | string;
  content: string;
  followUpTime: string;
  nextContactTime: string | null;
  ownerUserId: string;
  ownerUserName: string | null;
  deptId: string | null;
  createTime: string;
}

export type TaskType = 'FOLLOW_UP' | 'QUOTE' | 'SAMPLE' | 'PAYMENT' | 'OTHER';

export interface ActivityTaskItem {
  id: string;
  title: string;
  content: string | null;
  taskType: TaskType | string;
  priority: number; // 1低 2中 3高 4紧急
  status: number; // 0待处理 1已完成 2已取消
  dueTime: string;
  completedTime: string | null;
  bizType: string | null;
  bizId: string | null;
  customerId: string | null;
  customerName: string | null;
  contactId: string | null;
  contactName: string | null;
  sourceFollowUpId: string | null;
  assigneeUserId: string;
  assigneeUserName: string | null;
  deptId: string | null;
  createTime: string;
}

export interface ReminderSummary {
  totalCount: number;
  countsByType: Record<string, number>;
}

export interface ReminderItem {
  reminderType: string;
  bizType: string | null;
  bizId: string | null;
  customerId: string | null;
  title: string;
  subtitle: string | null;
  referenceTime: string | null;
}

export const FOLLOW_UP_WAYS: { value: FollowUpWay; label: string }[] = [
  { value: 'EMAIL', label: '邮件' },
  { value: 'PHONE', label: '电话' },
  { value: 'WHATSAPP', label: 'WhatsApp' },
  { value: 'MEETING', label: '线上会议' },
  { value: 'EXHIBITION', label: '展会面谈' },
  { value: 'OTHER', label: '其他' },
];

export const TASK_TYPES: { value: TaskType; label: string }[] = [
  { value: 'FOLLOW_UP', label: '客户跟进' },
  { value: 'QUOTE', label: '制作报价' },
  { value: 'SAMPLE', label: '寄送样品' },
  { value: 'PAYMENT', label: '催收货款' },
  { value: 'OTHER', label: '其他待办' },
];
