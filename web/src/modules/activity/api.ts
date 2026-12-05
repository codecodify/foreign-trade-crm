import { apiDelete, apiGet, apiPost, apiPut } from '@/core/api/client';
import type { IdResponse, MutationResponse, PageResponse } from '@/core/api/types';
import type {
  ActivityTaskItem,
  FollowUpItem,
  ReminderItem,
  ReminderSummary,
} from './types';

export const activityApi = {
  // 跟进记录
  pageFollowUps: (params: {
    pageNo?: number;
    pageSize?: number;
    bizType?: string;
    bizId?: string;
    customerId?: string;
    contactId?: string;
    followUpWay?: string;
    keyword?: string;
  }) => apiGet<PageResponse<FollowUpItem>>('/admin-api/activity/follow-up/page', params),
  getFollowUp: (id: string) =>
    apiGet<FollowUpItem>('/admin-api/activity/follow-up/get', { id }),
  createFollowUp: (body: {
    bizType?: string;
    bizId: string;
    customerId?: string;
    contactId?: string;
    followUpWay: string;
    content: string;
    followUpTime?: string;
    nextContactTime?: string;
    createNextTask?: boolean;
    nextTaskTitle?: string;
  }) => apiPost<IdResponse>('/admin-api/activity/follow-up/create', body),
  updateFollowUp: (body: Record<string, unknown> & { id: string }) =>
    apiPut<MutationResponse>('/admin-api/activity/follow-up/update', body),
  deleteFollowUp: (id: string) =>
    apiDelete<MutationResponse>(
      `/admin-api/activity/follow-up/delete?id=${encodeURIComponent(id)}`,
    ),

  // 待办任务
  pageTasks: (params: {
    pageNo?: number;
    pageSize?: number;
    sceneType?: string;
    status?: number;
    priority?: number;
    taskType?: string;
    customerId?: string;
    assigneeUserId?: string;
    keyword?: string;
  }) => apiGet<PageResponse<ActivityTaskItem>>('/admin-api/activity/task/page', params),
  getTask: (id: string) =>
    apiGet<ActivityTaskItem>('/admin-api/activity/task/get', { id }),
  createTask: (body: {
    title: string;
    content?: string;
    taskType?: string;
    priority?: number;
    dueTime: string;
    bizType?: string;
    bizId?: string;
    customerId?: string;
    contactId?: string;
    assigneeUserId?: string;
  }) => apiPost<IdResponse>('/admin-api/activity/task/create', body),
  updateTask: (body: Record<string, unknown> & { id: string }) =>
    apiPut<MutationResponse>('/admin-api/activity/task/update', body),
  completeTask: (id: string) =>
    apiPut<MutationResponse>('/admin-api/activity/task/complete', { id }),
  cancelTask: (id: string) =>
    apiPut<MutationResponse>('/admin-api/activity/task/cancel', { id }),
  deleteTask: (id: string) =>
    apiDelete<MutationResponse>(
      `/admin-api/activity/task/delete?id=${encodeURIComponent(id)}`,
    ),

  // 提醒中心
  getReminderSummary: () =>
    apiGet<ReminderSummary>('/admin-api/activity/reminder/summary'),
  pageReminders: (params: { type?: string; pageNo?: number; pageSize?: number }) =>
    apiGet<PageResponse<ReminderItem>>('/admin-api/activity/reminder/page', params),
};
