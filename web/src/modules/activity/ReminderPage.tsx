import { useQuery } from '@tanstack/react-query';
import type { ColumnDef } from '@tanstack/react-table';
import { ArrowRight } from 'lucide-react';
import { useMemo, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { DataTable } from '@/components/common/DataTable';
import { PageHeader } from '@/components/common/PageHeader';
import { StatusBadge, type StatusTone } from '@/components/common/StatusBadge';
import { Button } from '@/components/ui/button';
import { Skeleton } from '@/components/ui/skeleton';
import { formatDateTime, formatRelative } from '@/core/utils/format';
import { cn } from '@/lib/utils';
import { activityApi } from './api';
import type { ReminderItem } from './types';

const REMINDER_TYPE_META: Record<string, { label: string; tone: StatusTone }> = {
  OVERDUE_TASK: { label: '逾期未完成任务', tone: 'danger' },
  TODAY_TASK: { label: '今日待办任务', tone: 'warning' },
  TODAY_CONTACT_CUSTOMER: { label: '今日待跟进客户', tone: 'primary' },
  NEVER_FOLLOWED_CUSTOMER: { label: '从未跟进客户', tone: 'info' },
  POOL_EXPIRING_CUSTOMER: { label: '即将进公海预警', tone: 'warning' },
  INQUIRY_SLA_WARNING: { label: '询盘首响 SLA 提醒', tone: 'danger' },
  OPPORTUNITY_STAGNANT: { label: '商机停滞提醒', tone: 'warning' },
  QUOTATION_EXPIRING: { label: '报价单到期提醒', tone: 'warning' },
  RECEIPT_PLAN_DUE: { label: '回款计划到期提醒', tone: 'info' },
};

export function ReminderPage() {
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const urlType = searchParams.get('type');
  const [pageNo, setPageNo] = useState(1);
  const [pageSize, setPageSize] = useState(10);

  const { data: summary, isLoading: loadingSummary } = useQuery({
    queryKey: ['activity', 'reminder', 'summary'],
    queryFn: () => activityApi.getReminderSummary(),
  });

  const summaryEntries = useMemo(
    () => Object.entries(summary?.countsByType ?? {}),
    [summary],
  );

  const effectiveType = useMemo(() => {
    if (urlType && REMINDER_TYPE_META[urlType]) {
      return urlType;
    }
    const firstNonZero = summaryEntries.find(([, count]) => count > 0)?.[0];
    return firstNonZero ?? summaryEntries[0]?.[0] ?? 'OVERDUE_TASK';
  }, [urlType, summaryEntries]);

  const { data: reminderPage, isLoading: loadingPage } = useQuery({
    queryKey: ['activity', 'reminder', 'page', effectiveType, pageNo, pageSize],
    queryFn: () =>
      activityApi.pageReminders({
        type: effectiveType,
        pageNo,
        pageSize,
      }),
    enabled: Boolean(urlType || summary),
  });

  const handleSelectType = (type: string) => {
    setPageNo(1);
    setSearchParams({ type });
  };

  const handleJump = (item: ReminderItem) => {
    if (item.reminderType === 'INQUIRY_SLA_WARNING' && item.bizId) {
      navigate(`/inquiry?inquiryId=${item.bizId}`);
      return;
    }
    if (item.reminderType === 'OPPORTUNITY_STAGNANT' && item.bizId) {
      navigate(`/opportunity?opportunityId=${item.bizId}`);
      return;
    }
    if (item.reminderType === 'QUOTATION_EXPIRING' && item.bizId) {
      navigate(`/quotation?quotationId=${item.bizId}`);
      return;
    }
    if (item.reminderType === 'RECEIPT_PLAN_DUE' && item.bizId) {
      navigate(`/receipt/plan?planId=${item.bizId}`);
      return;
    }
    if (item.customerId) {
      navigate(`/customer/profile?customerId=${item.customerId}`);
      return;
    }
    if (item.reminderType.includes('TASK')) {
      navigate('/activity/task');
      return;
    }
    navigate('/workspace');
  };

  const columns: ColumnDef<ReminderItem, unknown>[] = [
    {
      accessorKey: 'reminderType',
      header: '提醒类型',
      cell: ({ row }) => {
        const meta = REMINDER_TYPE_META[row.original.reminderType] ?? {
          label: row.original.reminderType,
          tone: 'default' as StatusTone,
        };
        return <StatusBadge label={meta.label} tone={meta.tone} />;
      },
    },
    {
      accessorKey: 'title',
      header: '提醒事项',
      cell: ({ row }) => (
        <div className="space-y-0.5">
          <div className="font-medium text-foreground">{row.original.title}</div>
          {row.original.subtitle && (
            <div className="text-xs text-foreground-muted">{row.original.subtitle}</div>
          )}
        </div>
      ),
    },
    {
      accessorKey: 'referenceTime',
      header: '参考时刻',
      cell: ({ row }) =>
        row.original.referenceTime ? (
          <div className="text-xs tabular-nums text-foreground-muted">
            <div>{formatDateTime(row.original.referenceTime)}</div>
            <div className="text-foreground-subtle">
              {formatRelative(row.original.referenceTime)}
            </div>
          </div>
        ) : (
          '—'
        ),
    },
    {
      id: 'actions',
      header: () => <div className="text-right">操作</div>,
      cell: ({ row }) => (
        <div className="text-right">
          <Button
            variant="ghost"
            size="sm"
            onClick={() => handleJump(row.original)}
          >
            立即处理
            <ArrowRight className="h-3.5 w-3.5" />
          </Button>
        </div>
      ),
    },
  ];

  return (
    <div className="space-y-5">
      <PageHeader
        title="提醒中心"
        description="集中展示本人名下的逾期任务、今日待办、客户跟进、询盘首响、商机停滞、报价及回款到期提醒"
        badge={
          <StatusBadge
            label={`待处理总计 ${summary?.totalCount ?? 0} 条`}
            tone={(summary?.totalCount ?? 0) > 0 ? 'warning' : 'default'}
          />
        }
      />

      {/* 等宽汇总切换卡片组 */}
      {loadingSummary ? (
        <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-5">
          {Array.from({ length: 5 }).map((_, i) => (
            <Skeleton key={i} className="h-24 rounded-xl" />
          ))}
        </div>
      ) : (
        <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-5">
          {summaryEntries.map(([type, count]) => {
            const meta = REMINDER_TYPE_META[type] ?? {
              label: type,
              tone: 'default' as StatusTone,
            };
            const active = effectiveType === type;
            return (
              <button
                key={type}
                type="button"
                onClick={() => handleSelectType(type)}
                className={cn(
                  'flex flex-col justify-between rounded-xl border p-3.5 text-left transition-colors cursor-pointer',
                  active
                    ? 'border-primary/45 bg-primary-soft/60'
                    : 'border-border bg-surface hover:bg-surface-subtle',
                )}
              >
                <div className="flex items-center justify-between gap-2">
                  <StatusBadge label={meta.label} tone={meta.tone} />
                </div>
                <div className="mt-2.5 text-2xl font-semibold tabular-nums text-foreground">
                  {count}
                </div>
              </button>
            );
          })}
        </div>
      )}

      <DataTable
        data={reminderPage?.list ?? []}
        columns={columns}
        total={reminderPage?.total}
        pageNo={pageNo}
        pageSize={pageSize}
        onPageChange={setPageNo}
        onPageSizeChange={(s) => {
          setPageSize(s);
          setPageNo(1);
        }}
        loading={loadingPage || loadingSummary}
        emptyTitle="当前分类下暂无提醒"
        emptyDescription="所有待跟进与待办事项处理完毕。"
      />
    </div>
  );
}
