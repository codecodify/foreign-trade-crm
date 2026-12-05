import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { ColumnDef } from '@tanstack/react-table';
import { Eye, HandHelping, UserCheck } from 'lucide-react';
import { useState } from 'react';
import { toast } from 'sonner';
import { DataTable } from '@/components/common/DataTable';
import { DetailDrawer } from '@/components/common/DetailDrawer';
import { FilterBar } from '@/components/common/FilterBar';
import { PageHeader } from '@/components/common/PageHeader';
import { StatusBadge } from '@/components/common/StatusBadge';
import { UserSelect } from '@/components/common/UserSelect';
import { Button } from '@/components/ui/button';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Label } from '@/components/ui/label';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Skeleton } from '@/components/ui/skeleton';
import { Textarea } from '@/components/ui/textarea';
import { useAuthStore } from '@/core/auth/auth-store';
import { hasPermission } from '@/core/auth/permission';
import { COMMON_COUNTRIES, formatDateTime, getCountryLabel } from '@/core/utils/format';
import { customerApi } from './api';
import { ContactPanel } from './ContactPanel';
import {
  CUSTOMER_LEVELS,
  CUSTOMER_STAGES,
  OWNER_ACTION_LABELS,
  type CustomerItem,
} from './types';

const STAGE_LABEL_MAP = new Map(CUSTOMER_STAGES.map((s) => [s.value, s.label]));

export function PoolPage() {
  const queryClient = useQueryClient();
  const perms = useAuthStore((s) => s.userInfo?.permissions);

  const canClaim = hasPermission(perms, 'customer:pool:claim');
  const canAssign = hasPermission(perms, 'customer:pool:assign');

  const [pageNo, setPageNo] = useState(1);
  const [pageSize, setPageSize] = useState(10);
  const [keyword, setKeyword] = useState('');
  const [levelFilter, setLevelFilter] = useState('ALL');
  const [stageFilter, setStageFilter] = useState('ALL');
  const [countryFilter, setCountryFilter] = useState('ALL');

  const [detailId, setDetailId] = useState<string | null>(null);
  const [assignCustomer, setAssignCustomer] = useState<CustomerItem | null>(null);
  const [assignUserId, setAssignUserId] = useState<string | null>(null);
  const [assignReason, setAssignReason] = useState('');

  const { data: poolPage, isLoading } = useQuery({
    queryKey: [
      'customer',
      'pool',
      'page',
      pageNo,
      pageSize,
      keyword,
      levelFilter,
      stageFilter,
      countryFilter,
    ],
    queryFn: () =>
      customerApi.pagePool({
        pageNo,
        pageSize,
        keyword: keyword.trim() || undefined,
        level: levelFilter === 'ALL' ? undefined : levelFilter,
        stage: stageFilter === 'ALL' ? undefined : stageFilter,
        countryCode: countryFilter === 'ALL' ? undefined : countryFilter,
      }),
  });

  const { data: poolDetail, isLoading: loadingDetail } = useQuery({
    queryKey: ['customer', 'pool', 'detail', detailId],
    queryFn: () => customerApi.getPoolDetail(detailId!),
    enabled: Boolean(detailId),
  });

  const invalidateAll = () => {
    void queryClient.invalidateQueries({ queryKey: ['customer'] });
    void queryClient.invalidateQueries({ queryKey: ['workspace'] });
  };

  const claimMutation = useMutation({
    mutationFn: (id: string) => customerApi.claimPoolCustomer(id),
    onSuccess: () => {
      toast.success('领取成功，客户已进入您的私海档案');
      setDetailId(null);
      invalidateAll();
    },
  });

  const assignMutation = useMutation({
    mutationFn: () =>
      customerApi.assignPoolCustomer({
        customerId: assignCustomer!.id,
        targetOwnerUserId: assignUserId!,
        reason: assignReason.trim() || undefined,
      }),
    onSuccess: () => {
      toast.success('主管分配成功');
      setAssignCustomer(null);
      setAssignUserId(null);
      setAssignReason('');
      setDetailId(null);
      invalidateAll();
    },
  });

  const columns: ColumnDef<CustomerItem, unknown>[] = [
    {
      accessorKey: 'name',
      header: '客户名称 / 域名',
      cell: ({ row }) => (
        <div>
          <div className="font-medium text-foreground">{row.original.name}</div>
          <div className="font-mono text-xs text-foreground-subtle">
            {row.original.domain || row.original.website || '—'}
          </div>
        </div>
      ),
    },
    {
      id: 'levelStage',
      header: '等级 / 阶段',
      cell: ({ row }) => (
        <div className="flex items-center gap-1.5">
          <StatusBadge label={`${row.original.level} 级`} tone="info" withDot={false} />
          <StatusBadge
            label={STAGE_LABEL_MAP.get(row.original.stage as never) ?? row.original.stage}
            tone="default"
            withDot={false}
          />
        </div>
      ),
    },
    {
      accessorKey: 'countryCode',
      header: '国家 / 地区',
      cell: ({ row }) => getCountryLabel(row.original.countryCode),
    },
    {
      accessorKey: 'poolEnteredTime',
      header: '进入公海时间',
      cell: ({ row }) => (
        <span className="text-xs tabular-nums text-foreground-muted">
          {formatDateTime(row.original.poolEnteredTime)}
        </span>
      ),
    },
    {
      accessorKey: 'poolReason',
      header: '进入原因',
      cell: ({ row }) => (
        <span className="text-xs text-foreground-muted line-clamp-1">
          {row.original.poolReason || '—'}
        </span>
      ),
    },
    {
      id: 'actions',
      header: () => <div className="text-right">操作</div>,
      cell: ({ row }) => {
        const c = row.original;
        return (
          <div
            className="flex items-center justify-end gap-1"
            onClick={(e) => e.stopPropagation()}
          >
            <Button variant="ghost" size="sm" onClick={() => setDetailId(c.id)}>
              <Eye className="h-3.5 w-3.5" />
              详情
            </Button>
            {canClaim && (
              <Button
                size="sm"
                variant="outline"
                disabled={claimMutation.isPending}
                onClick={() => claimMutation.mutate(c.id)}
              >
                <HandHelping className="h-3.5 w-3.5" />
                领取
              </Button>
            )}
            {canAssign && (
              <Button
                size="sm"
                variant="ghost"
                onClick={() => setAssignCustomer(c)}
              >
                <UserCheck className="h-3.5 w-3.5" />
                分配
              </Button>
            )}
          </div>
        );
      },
    },
  ];

  return (
    <div className="space-y-4">
      <PageHeader
        title="公海客户"
        description="盘活沉睡或超时回收客户资源；领取受持有上限、月领取额度与原负责人冷却期保护限制"
      />

      <FilterBar
        keyword={keyword}
        onKeywordChange={(v) => {
          setKeyword(v);
          setPageNo(1);
        }}
        keywordPlaceholder="搜索公海客户名称或域名..."
        onReset={() => {
          setKeyword('');
          setLevelFilter('ALL');
          setStageFilter('ALL');
          setCountryFilter('ALL');
          setPageNo(1);
        }}
      >
        <Select
          value={levelFilter}
          onValueChange={(v) => {
            setLevelFilter(v);
            setPageNo(1);
          }}
        >
          <SelectTrigger className="h-8 w-28 text-xs">
            <SelectValue placeholder="等级" />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">全部等级</SelectItem>
            {CUSTOMER_LEVELS.map((l) => (
              <SelectItem key={l.value} value={l.value}>
                {l.value} 级
              </SelectItem>
            ))}
          </SelectContent>
        </Select>

        <Select
          value={stageFilter}
          onValueChange={(v) => {
            setStageFilter(v);
            setPageNo(1);
          }}
        >
          <SelectTrigger className="h-8 w-32 text-xs">
            <SelectValue placeholder="阶段" />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">全部阶段</SelectItem>
            {CUSTOMER_STAGES.map((s) => (
              <SelectItem key={s.value} value={s.value}>
                {s.label}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>

        <Select
          value={countryFilter}
          onValueChange={(v) => {
            setCountryFilter(v);
            setPageNo(1);
          }}
        >
          <SelectTrigger className="h-8 w-36 text-xs">
            <SelectValue placeholder="国家/地区" />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">全部国家/地区</SelectItem>
            {COMMON_COUNTRIES.map((c) => (
              <SelectItem key={c.code} value={c.code}>
                {c.label}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
      </FilterBar>

      <DataTable
        data={poolPage?.list ?? []}
        columns={columns}
        total={poolPage?.total}
        pageNo={pageNo}
        pageSize={pageSize}
        onPageChange={setPageNo}
        onPageSizeChange={(s) => {
          setPageSize(s);
          setPageNo(1);
        }}
        loading={isLoading}
        getRowId={(r) => r.id}
        onRowClick={(r) => setDetailId(r.id)}
      />

      {/* 公海客户详情抽屉 */}
      <DetailDrawer
        open={Boolean(detailId)}
        onOpenChange={(open) => !open && setDetailId(null)}
        title={poolDetail?.customer.name ?? '公海客户详情'}
        subtitle={
          poolDetail
            ? `${getCountryLabel(poolDetail.customer.countryCode)} · 进公海原因：${poolDetail.customer.poolReason || '—'}`
            : undefined
        }
        actions={
          poolDetail && (
            <>
              {canClaim && (
                <Button
                  size="sm"
                  disabled={claimMutation.isPending}
                  onClick={() => claimMutation.mutate(poolDetail.customer.id)}
                >
                  <HandHelping className="h-3.5 w-3.5" />
                  立即领取
                </Button>
              )}
              {canAssign && (
                <Button
                  size="sm"
                  variant="outline"
                  onClick={() => setAssignCustomer(poolDetail.customer)}
                >
                  <UserCheck className="h-3.5 w-3.5" />
                  主管分配
                </Button>
              )}
            </>
          )
        }
      >
        {loadingDetail || !poolDetail ? (
          <div className="space-y-4">
            <Skeleton className="h-32 w-full rounded-xl" />
            <Skeleton className="h-32 w-full rounded-xl" />
          </div>
        ) : (
          <div className="space-y-6">
            <div className="grid grid-cols-2 gap-3 rounded-xl border border-border bg-surface-subtle/40 p-4 text-xs sm:grid-cols-3">
              <div>
                <div className="text-foreground-subtle">等级 / 阶段</div>
                <div className="mt-1 font-medium">
                  {poolDetail.customer.level} 级 ·{' '}
                  {STAGE_LABEL_MAP.get(poolDetail.customer.stage as never) ??
                    poolDetail.customer.stage}
                </div>
              </div>
              <div>
                <div className="text-foreground-subtle">进入公海时刻</div>
                <div className="mt-1 tabular-nums">
                  {formatDateTime(poolDetail.customer.poolEnteredTime)}
                </div>
              </div>
              <div>
                <div className="text-foreground-subtle">最近跟进时刻</div>
                <div className="mt-1 tabular-nums">
                  {formatDateTime(poolDetail.customer.contactLastTime)}
                </div>
              </div>
            </div>

            <div className="space-y-2">
              <h4 className="text-sm font-semibold text-foreground">
                历史联系人（公海强制脱敏，领取后按权限查看）
              </h4>
              <ContactPanel
                customerId={poolDetail.customer.id}
                readOnly
                preloadedContacts={poolDetail.contacts}
              />
            </div>

            <div className="space-y-2">
              <h4 className="text-sm font-semibold text-foreground">归属流转历史</h4>
              <div className="space-y-2">
                {poolDetail.ownerRecords.map((rec) => (
                  <div
                    key={rec.id}
                    className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-border px-3.5 py-2.5 text-xs"
                  >
                    <div className="space-y-0.5">
                      <div className="flex items-center gap-2">
                        <StatusBadge
                          label={OWNER_ACTION_LABELS[rec.actionType] ?? `#${rec.actionType}`}
                          tone="default"
                          withDot={false}
                        />
                        <span>
                          {rec.fromUserName || '公海'} → {rec.toUserName || '公海'}
                        </span>
                      </div>
                      {rec.reason && (
                        <div className="text-foreground-muted">原因：{rec.reason}</div>
                      )}
                    </div>
                    <span className="tabular-nums text-foreground-subtle">
                      {formatDateTime(rec.createTime)}
                    </span>
                  </div>
                ))}
              </div>
            </div>
          </div>
        )}
      </DetailDrawer>

      {/* 主管分配弹窗 */}
      <Dialog
        open={Boolean(assignCustomer)}
        onOpenChange={(open) => !open && setAssignCustomer(null)}
      >
        <DialogContent className="max-w-md p-0">
          <DialogHeader>
            <DialogTitle>主管分配公海客户 · {assignCustomer?.name}</DialogTitle>
            <DialogDescription>
              主管分配不受原负责人冷却期限制，仍受目标员工私海持有上限约束。
            </DialogDescription>
          </DialogHeader>

          <div className="space-y-4 px-5 py-4">
            <div className="space-y-1.5">
              <Label>分配给员工 *</Label>
              <UserSelect
                value={assignUserId}
                onChange={setAssignUserId}
                placeholder="请选择接收员工"
              />
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="pa-reason">分配原因</Label>
              <Textarea
                id="pa-reason"
                rows={2}
                maxLength={255}
                value={assignReason}
                onChange={(e) => setAssignReason(e.target.value)}
                placeholder="例如：熟悉欧美光伏市场，指定跟进"
              />
            </div>
          </div>

          <DialogFooter>
            <Button variant="outline" onClick={() => setAssignCustomer(null)}>
              取消
            </Button>
            <Button
              disabled={!assignUserId || assignMutation.isPending}
              onClick={() => assignMutation.mutate()}
            >
              {assignMutation.isPending ? '分配中...' : '确认分配'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
