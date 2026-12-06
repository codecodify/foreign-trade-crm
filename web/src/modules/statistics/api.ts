import { apiGet } from '@/core/api/client';
import type { DashboardResponse } from './types';

export const statisticsApi = {
  getDashboard: (params?: {
    startTime?: string;
    endTime?: string;
    rankingLimit?: number;
  }) => apiGet<DashboardResponse>('/admin-api/statistics/dashboard', params),
};
