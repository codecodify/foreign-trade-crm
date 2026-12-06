import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  AlertTriangle,
  ArrowRight,
  BarChart3,
  Bell,
  Building2,
  CheckCircle2,
  Clock,
  Plus,
  Search,
  Waves,
} from 'lucide-react';
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { EmptyState } from '@/components/common/EmptyState';
import { PageHeader } from '@/components/common/PageHeader';
import { StatusBadge, type StatusTone } from '@/components/common/StatusBadge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Skeleton } from '@/components/ui/skeleton';
import { apiGet, apiPut } from '@/core/api/client';
import type { MutationResponse, PageResponse } from '@/core/api/types';
import { useAuthStore } from '@/core/auth/auth-store';
import { hasPermission } from '@/core/auth/permission';
import { GlobalDedupDialog } from '@/core/layout/GlobalDedupDialog';
import { formatRoleLabel } from '@/core/layout/navigation';
import { formatDateTime, formatRelative, getCountryLabel } from '@/core/utils/format';

interface ReminderSummary {
  totalCount: number;
  countsByType: Record<string, number>;
}

interface TaskItem {
  id: string;
  title: string;
  taskType: string;
  priority: number;
  status: number;
  dueTime: string;
  customerId: string | null;
  customerName: string | null;
}

interface ExpiringCustomer {
  id: string;
  name: string;
  countryCode: string | null;
  level: string;
  contactLastTime: string | null;
  ownerTime: string | null;
}

const REMINDER_CARDS: { key: string; label: string; tone: StatusTone }[] = [
  { key: 'OVERDUE_TASK', label: '逾期未完成任务', tone: 'danger' },
  { key: 'TODAY_TASK', label: '今日到期任务', tone: 'warning' },
  { key: 'TODAY_CONTACT_CUSTOMER', label: '今日待跟进客户', tone: 'primary' },
  { key: 'NEVER_FOLLOWED_CUSTOMER', label: '分配后从未跟进', tone: 'info' },
  { key: 'POOL_EXPIRING_CUSTOMER', label: '即将进公海预警', tone: 'warning' },
  { key: 'RECEIPT_PLAN_DUE', label: '回款计划到期', tone: 'info' },
];

const PRIORITY_META: Record<number, { label: string; tone: StatusTone }> = {
  1: { label: '低', tone: 'default' },
  2: { label: '中', tone: 'info' },
  3: { label: '高', tone: 'warning' },
  4: { label: '紧急', tone: 'danger' },
};

export function WorkspacePage() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const userInfo = useAuthStore((s) => s.userInfo);
  const username = useAuthStore((s) => s.username);
  const [dedupOpen, setDedupOpen] = useState(false);

  const perms = userInfo?.permissions;
  const canReminder = hasPermission(perms, 'activity:reminder:query');
  const canTask = hasPermission(perms, 'activity:task:query');
  const canTaskUpdate = hasPermission(perms, 'activity:task:update');
  const canCustomer = hasPermission(perms, 'customer:customer:query');
  const canCustomerCreate = hasPermission(perms, 'customer:customer:create');
  const canPool = hasPermission(perms, 'customer:pool:query');
  const canStatistics = hasPermission(perms, 'statistics:dashboard:query');

  const { data: reminderSummary, isLoading: loadingReminders } = useQuery({
    queryKey: ['activity', 'reminder', 'summary'],
    queryFn: () => apiGet<ReminderSummary>('/admin-api/activity/reminder/summary'),
    enabled: canReminder,
  });

  const { data: overdueTasks, isLoading: loadingOverdue } = useQuery({
    queryKey: ['workspace', 'tasks', 'overdue'],
    queryFn: () =>
      apiGet<PageResponse<TaskItem>>('/admin-api/activity/task/page', {
        sceneType: 'OVERDUE',
        status: 0,
        pageNo: 1,
        pageSize: 6,
      }),
    enabled: canTask,
  });

  const { data: todayTasks, isLoading: loadingToday } = useQuery({
    queryKey: ['workspace', 'tasks', 'today'],
    queryFn: () =>
      apiGet<PageResponse<TaskItem>>('/admin-api/activity/task/page', {
        sceneType: 'TODAY',
        status: 0,
        pageNo: 1,
        pageSize: 6,
      }),
    enabled: canTask,
  });

  const { data: expiringCustomers, isLoading: loadingExpiring } = useQuery({
    queryKey: ['workspace', 'customer', 'expiring'],
    queryFn: () =>
      apiGet<PageResponse<ExpiringCustomer>>('/admin-api/customer/pool/expiring-page', {
        pageNo: 1,
        pageSize: 6,
      }),
    enabled: canCustomer,
  });

  const completeMutation = useMutation({
    mutationFn: (id: string) =>
      apiPut<MutationResponse>('/admin-api/activity/task/complete', { id }),
    onSuccess: () => {
      toast.success('待办已完成');
      void queryClient.invalidateQueries({ queryKey: ['workspace', 'tasks'] });
      void queryClient.invalidateQueries({ queryKey: ['activity', 'reminder'] });
      void queryClient.invalidateQueries({ queryKey: ['activity', 'task'] });
    },
  });

  const roleLabels = userInfo?.roleCodes.map(formatRoleLabel).join(' · ') || '成员';

  return (
    <div className="space-y-6">
      <PageHeader
        title={`欢迎回来，${username || `员工 #${userInfo?.id}`}`}
        description={`当前角色：${roleLabels} · 聚焦今日外贸跟进优先级与公海防回收预警`}
        actions={
          <>
            {canStatistics && (
              <Button variant="outline" onClick={() => navigate('/statistics')}>
                <BarChart3 className="h-4 w-4" />
                经营数据看板
              </Button>
            )}
            {canCustomer && (
              <Button variant="outline" onClick={() => setDedupOpen(true)}>
                <Search className="h-4 w-4" />
                防撞单查重
              </Button>
            )}
            {canPool && (
              <Button variant="outline" onClick={() => navigate('/customer/pool')}>
                <Waves className="h-4 w-4" />
                公海客户池
              </Button>
            )}
            {canCustomerCreate && (
              <Button onClick={() => navigate('/customer/profile?action=create')}>
                <Plus className="h-4 w-4" />
                新建客户
              </Button>
            )}
          </>
        }
      />

      {/* 提醒汇总卡片 */}
      {canReminder && (
        <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 xl:grid-cols-6">
          {REMINDER_CARDS.map((card) => {
            const count = reminderSummary?.countsByType?.[card.key] ?? 0;
            return (
              <button
                key={card.key}
                type="button"
                onClick={() => navigate(`/activity/reminder?type=${card.key}`)}
                className="group rounded-xl border border-border bg-surface p-4 text-left transition-colors hover:border-primary/40 hover:bg-surface-subtle/50 cursor-pointer"
              >
                <div className="flex items-center justify-between gap-2">
                  <span className="text-xs font-medium text-foreground-muted">
                    {card.label}
                  </span>
                  <Bell className="h-3.5 w-3.5 text-foreground-subtle group-hover:text-primary-text" />
                </div>
                <div className="mt-2.5 flex items-baseline justify-between">
                  {loadingReminders ? (
                    <Skeleton className="h-7 w-12" />
                  ) : (
                    <span className="text-2xl font-semibold tabular-nums text-foreground">
                      {count}
                    </span>
                  )}
                  <StatusBadge
                    label={count > 0 ? '待处理' : '已清零'}
                    tone={count > 0 ? card.tone : 'default'}
                  />
                </div>
              </button>
            );
          })}
        </div>
      )}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        {/* 左侧：逾期 & 今日待办 */}
        <div className="space-y-6 lg:col-span-7">
          <Card>
            <CardHeader className="flex-row items-center justify-between">
              <div>
                <CardTitle className="flex items-center gap-2">
                  <Clock className="h-4 w-4 text-primary-text" />
                  逾期与今日待办任务
                </CardTitle>
              </div>
              {canTask && (
                <Button
                  variant="ghost"
                  size="sm"
                  onClick={() => navigate('/activity/task')}
                  className="text-xs"
                >
                  全部待办
                  <ArrowRight className="h-3.5 w-3.5" />
                </Button>
              )}
            </CardHeader>
            <CardContent className="space-y-4">
              {!canTask ? (
                <EmptyState
                  title="当前角色未配置待办查询权限"
                  description="可通过顶部导航访问已授权模块。"
                  className="border-none py-6"
                />
              ) : loadingOverdue || loadingToday ? (
                <div className="space-y-2">
                  <Skeleton className="h-12 w-full" />
                  <Skeleton className="h-12 w-full" />
                </div>
              ) : (overdueTasks?.list.length ?? 0) === 0 &&
                (todayTasks?.list.length ?? 0) === 0 ? (
                <EmptyState
                  icon={<CheckCircle2 className="h-5 w-5 text-success" />}
                  title="今日与逾期任务已全部完成"
                  description="保持节奏，可在客户档案或待办任务页继续安排下一步跟进。"
                  className="border-none py-6"
                />
              ) : (
                <div className="space-y-2.5">
                  {overdueTasks?.list.map((task) => {
                    const p = PRIORITY_META[task.priority] ?? { label: '中', tone: 'info' as StatusTone };
                    return (
                      <div
                        key={`overdue-${task.id}`}
                        className="flex items-center justify-between gap-3 rounded-xl border border-danger/30 bg-danger-soft/40 px-3.5 py-2.5"
                      >
                        <div className="min-w-0 space-y-1">
                          <div className="flex flex-wrap items-center gap-2">
                            <StatusBadge label="已逾期" tone="danger" />
                            <StatusBadge label={`优先级：${p.label}`} tone={p.tone} withDot={false} />
                            <span className="truncate text-sm font-medium text-foreground">
                              {task.title}
                            </span>
                          </div>
                          <div className="flex flex-wrap items-center gap-3 text-xs text-foreground-muted">
                            <span className="tabular-nums">
                              截止：{formatDateTime(task.dueTime)}（{formatRelative(task.dueTime)}）
                            </span>
                            {task.customerName && (
                              <button
                                type="button"
                                onClick={() =>
                                  navigate(`/customer/profile?customerId=${task.customerId}`)
                                }
                                className="text-primary-text hover:underline cursor-pointer"
                              >
                                客户：{task.customerName}
                              </button>
                            )}
                          </div>
                        </div>
                        {canTaskUpdate && (
                          <Button
                            size="sm"
                            variant="outline"
                            disabled={completeMutation.isPending}
                            onClick={() => completeMutation.mutate(task.id)}
                          >
                            完成
                          </Button>
                        )}
                      </div>
                    );
                  })}

                  {todayTasks?.list.map((task) => {
                    const p = PRIORITY_META[task.priority] ?? { label: '中', tone: 'info' as StatusTone };
                    return (
                      <div
                        key={`today-${task.id}`}
                        className="flex items-center justify-between gap-3 rounded-xl border border-border bg-surface-subtle/40 px-3.5 py-2.5"
                      >
                        <div className="min-w-0 space-y-1">
                          <div className="flex flex-wrap items-center gap-2">
                            <StatusBadge label="今日到期" tone="warning" />
                            <StatusBadge label={`优先级：${p.label}`} tone={p.tone} withDot={false} />
                            <span className="truncate text-sm font-medium text-foreground">
                              {task.title}
                            </span>
                          </div>
                          <div className="flex flex-wrap items-center gap-3 text-xs text-foreground-muted">
                            <span className="tabular-nums">
                              截止：{formatDateTime(task.dueTime)}
                            </span>
                            {task.customerName && (
                              <button
                                type="button"
                                onClick={() =>
                                  navigate(`/customer/profile?customerId=${task.customerId}`)
                                }
                                className="text-primary-text hover:underline cursor-pointer"
                              >
                                客户：{task.customerName}
                              </button>
                            )}
                          </div>
                        </div>
                        {canTaskUpdate && (
                          <Button
                            size="sm"
                            variant="outline"
                            disabled={completeMutation.isPending}
                            onClick={() => completeMutation.mutate(task.id)}
                          >
                            完成
                          </Button>
                        )}
                      </div>
                    );
                  })}
                </div>
              )}
            </CardContent>
          </Card>
        </div>

        {/* 右侧：即将进公海预警客户 */}
        <div className="space-y-6 lg:col-span-5">
          <Card>
            <CardHeader className="flex-row items-center justify-between">
              <CardTitle className="flex items-center gap-2">
                <AlertTriangle className="h-4 w-4 text-warning" />
                即将进公海预警客户
              </CardTitle>
              {canCustomer && (
                <Button
                  variant="ghost"
                  size="sm"
                  onClick={() => navigate('/customer/profile?expiring=1')}
                  className="text-xs"
                >
                  查看全部
                  <ArrowRight className="h-3.5 w-3.5" />
                </Button>
              )}
            </CardHeader>
            <CardContent>
              {!canCustomer ? (
                <EmptyState
                  title="当前角色无私海客户查询权限"
                  className="border-none py-6"
                />
              ) : loadingExpiring ? (
                <div className="space-y-2">
                  <Skeleton className="h-12 w-full" />
                  <Skeleton className="h-12 w-full" />
                </div>
              ) : (expiringCustomers?.list.length ?? 0) === 0 ? (
                <EmptyState
                  icon={<Building2 className="h-5 w-5" />}
                  title="暂无即将被回收的客户"
                  description="私海客户均处于有效跟进保护期内。"
                  className="border-none py-6"
                />
              ) : (
                <div className="space-y-2.5">
                  {expiringCustomers!.list.map((c) => (
                    <div
                      key={c.id}
                      onClick={() => navigate(`/customer/profile?customerId=${c.id}`)}
                      className="flex items-center justify-between gap-3 rounded-xl border border-border p-3 transition-colors hover:border-warning/40 hover:bg-warning-soft/30 cursor-pointer"
                    >
                      <div className="min-w-0 space-y-1">
                        <div className="flex items-center gap-2">
                          <span className="truncate text-sm font-medium text-foreground">
                            {c.name}
                          </span>
                          <StatusBadge label={`${c.level} 级`} tone="warning" withDot={false} />
                        </div>
                        <div className="flex flex-wrap gap-3 text-xs text-foreground-muted tabular-nums">
                          <span>{getCountryLabel(c.countryCode)}</span>
                          <span>
                            最近跟进：{c.contactLastTime ? formatRelative(c.contactLastTime) : '从未跟进'}
                          </span>
                        </div>
                      </div>
                      <ArrowRight className="h-4 w-4 text-foreground-subtle shrink-0" />
                    </div>
                  ))}
                </div>
              )}
            </CardContent>
          </Card>
        </div>
      </div>

      <GlobalDedupDialog open={dedupOpen} onOpenChange={setDedupOpen} />
    </div>
  );
}
