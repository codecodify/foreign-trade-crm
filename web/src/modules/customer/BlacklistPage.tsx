import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { ColumnDef } from '@tanstack/react-table';
import { Plus, Power, Trash2 } from 'lucide-react';
import { useState } from 'react';
import { Controller, useForm } from 'react-hook-form';
import { toast } from 'sonner';
import { z } from 'zod';
import { ConfirmDialog } from '@/components/common/ConfirmDialog';
import { DataTable } from '@/components/common/DataTable';
import { FilterBar } from '@/components/common/FilterBar';
import { PageHeader } from '@/components/common/PageHeader';
import { StatusBadge } from '@/components/common/StatusBadge';
import { Button } from '@/components/ui/button';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Textarea } from '@/components/ui/textarea';
import { useAuthStore } from '@/core/auth/auth-store';
import { hasPermission } from '@/core/auth/permission';
import { formatDateTime } from '@/core/utils/format';
import { customerApi } from './api';
import { BLACKLIST_MATCH_TYPES, type CustomerBlacklistItem } from './types';

const MATCH_TYPE_MAP = new Map(BLACKLIST_MATCH_TYPES.map((m) => [m.value, m.label]));

const blacklistSchema = z.object({
  matchType: z.coerce.number().int().min(1).max(3),
  matchValue: z.string().trim().min(1, '请输入匹配值').max(128),
  reason: z.string().max(255).optional().or(z.literal('')),
});

type BlacklistFormValues = z.infer<typeof blacklistSchema>;

export function BlacklistPage() {
  const queryClient = useQueryClient();
  const perms = useAuthStore((s) => s.userInfo?.permissions);

  const canCreate = hasPermission(perms, 'customer:blacklist:create');
  const canUpdate = hasPermission(perms, 'customer:blacklist:update');
  const canDelete = hasPermission(perms, 'customer:blacklist:delete');

  const [pageNo, setPageNo] = useState(1);
  const [pageSize, setPageSize] = useState(10);
  const [matchTypeFilter, setMatchTypeFilter] = useState('ALL');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [keyword, setKeyword] = useState('');

  const [dialogOpen, setDialogOpen] = useState(false);
  const [deleting, setDeleting] = useState<CustomerBlacklistItem | null>(null);

  const { data: blPage, isLoading } = useQuery({
    queryKey: [
      'customer',
      'blacklist',
      'page',
      pageNo,
      pageSize,
      matchTypeFilter,
      statusFilter,
      keyword,
    ],
    queryFn: () =>
      customerApi.pageBlacklist({
        pageNo,
        pageSize,
        matchType: matchTypeFilter === 'ALL' ? undefined : Number(matchTypeFilter),
        status: statusFilter === 'ALL' ? undefined : Number(statusFilter),
        keyword: keyword.trim() || undefined,
      }),
  });

  const form = useForm<BlacklistFormValues>({
    resolver: zodResolver(blacklistSchema),
    defaultValues: { matchType: 2, matchValue: '', reason: '' },
  });

  const invalidate = () => {
    void queryClient.invalidateQueries({ queryKey: ['customer', 'blacklist'] });
  };

  const createMutation = useMutation({
    mutationFn: (vals: BlacklistFormValues) =>
      customerApi.createBlacklist({
        matchType: vals.matchType,
        matchValue: vals.matchValue,
        reason: vals.reason?.trim() || undefined,
        status: 0,
      }),
    onSuccess: () => {
      toast.success('黑名单条目已添加');
      setDialogOpen(false);
      form.reset({ matchType: 2, matchValue: '', reason: '' });
      invalidate();
    },
  });

  const statusMutation = useMutation({
    mutationFn: ({ id, status }: { id: string; status: number }) =>
      customerApi.updateBlacklistStatus(id, status),
    onSuccess: () => {
      toast.success('黑名单状态已切换');
      invalidate();
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => customerApi.deleteBlacklist(id),
    onSuccess: () => {
      toast.success('黑名单条目已删除');
      setDeleting(null);
      invalidate();
    },
  });

  const columns: ColumnDef<CustomerBlacklistItem, unknown>[] = [
    {
      accessorKey: 'matchType',
      header: '匹配维度',
      cell: ({ row }) => (
        <StatusBadge
          label={MATCH_TYPE_MAP.get(row.original.matchType) ?? `类型 ${row.original.matchType}`}
          tone="info"
          withDot={false}
        />
      ),
    },
    {
      accessorKey: 'matchValue',
      header: '原始值 / 规范化值',
      cell: ({ row }) => (
        <div>
          <div className="font-mono text-xs font-medium text-foreground">
            {row.original.matchValue}
          </div>
          <div className="font-mono text-[11px] text-foreground-subtle">
            规范化：{row.original.normalizedValue}
          </div>
        </div>
      ),
    },
    {
      accessorKey: 'reason',
      header: '拉黑原因',
      cell: ({ row }) => (
        <span className="text-xs text-foreground-muted">
          {row.original.reason || '—'}
        </span>
      ),
    },
    {
      accessorKey: 'status',
      header: '状态',
      cell: ({ row }) => (
        <StatusBadge
          label={row.original.status === 0 ? '拦截中' : '已停用'}
          tone={row.original.status === 0 ? 'danger' : 'default'}
        />
      ),
    },
    {
      accessorKey: 'createTime',
      header: '创建时间',
      cell: ({ row }) => (
        <span className="text-xs tabular-nums text-foreground-muted">
          {formatDateTime(row.original.createTime)}
        </span>
      ),
    },
    {
      id: 'actions',
      header: () => <div className="text-right">操作</div>,
      cell: ({ row }) => {
        const b = row.original;
        return (
          <div className="flex items-center justify-end gap-1">
            {canUpdate && (
              <Button
                variant="ghost"
                size="sm"
                onClick={() =>
                  statusMutation.mutate({ id: b.id, status: b.status === 0 ? 1 : 0 })
                }
              >
                <Power className="h-3.5 w-3.5" />
                {b.status === 0 ? '停用' : '启用'}
              </Button>
            )}
            {canDelete && (
              <Button
                variant="ghost"
                size="iconSm"
                className="text-danger hover:text-danger"
                onClick={() => setDeleting(b)}
              >
                <Trash2 className="h-3.5 w-3.5" />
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
        title="建档黑名单"
        description="按邮箱、企业域名或公司名设置建档拦截黑名单（系统自动拒绝把 gmail.com 等公共邮箱域名加入域名黑名单）"
        actions={
          canCreate && (
            <Button onClick={() => setDialogOpen(true)}>
              <Plus className="h-4 w-4" />
              新增黑名单
            </Button>
          )
        }
      />

      <FilterBar
        keyword={keyword}
        onKeywordChange={(v) => {
          setKeyword(v);
          setPageNo(1);
        }}
        keywordPlaceholder="搜索值或拉黑原因..."
        onReset={() => {
          setKeyword('');
          setMatchTypeFilter('ALL');
          setStatusFilter('ALL');
          setPageNo(1);
        }}
      >
        <Select
          value={matchTypeFilter}
          onValueChange={(v) => {
            setMatchTypeFilter(v);
            setPageNo(1);
          }}
        >
          <SelectTrigger className="h-8 w-32 text-xs">
            <SelectValue placeholder="匹配维度" />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">全部维度</SelectItem>
            {BLACKLIST_MATCH_TYPES.map((t) => (
              <SelectItem key={t.value} value={String(t.value)}>
                {t.label}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>

        <Select
          value={statusFilter}
          onValueChange={(v) => {
            setStatusFilter(v);
            setPageNo(1);
          }}
        >
          <SelectTrigger className="h-8 w-28 text-xs">
            <SelectValue placeholder="状态" />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">全部状态</SelectItem>
            <SelectItem value="0">拦截中</SelectItem>
            <SelectItem value="1">已停用</SelectItem>
          </SelectContent>
        </Select>
      </FilterBar>

      <DataTable
        data={blPage?.list ?? []}
        columns={columns}
        total={blPage?.total}
        pageNo={pageNo}
        pageSize={pageSize}
        onPageChange={setPageNo}
        onPageSizeChange={(s) => {
          setPageSize(s);
          setPageNo(1);
        }}
        loading={isLoading}
        getRowId={(r) => r.id}
      />

      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
        <DialogContent className="max-w-md p-0">
          <DialogHeader>
            <DialogTitle>新增建档黑名单</DialogTitle>
            <DialogDescription>
              命中启用中的黑名单条目时，客户建档、线索转客户与查重将直接拦截。
            </DialogDescription>
          </DialogHeader>

          <form
            onSubmit={form.handleSubmit((vals) => createMutation.mutate(vals))}
            className="space-y-4 px-5 py-4"
          >
            <div className="space-y-1.5">
              <Label>匹配类型 *</Label>
              <Controller
                control={form.control}
                name="matchType"
                render={({ field }) => (
                  <Select
                    value={String(field.value)}
                    onValueChange={(v) => field.onChange(Number(v))}
                  >
                    <SelectTrigger>
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      {BLACKLIST_MATCH_TYPES.map((t) => (
                        <SelectItem key={t.value} value={String(t.value)}>
                          {t.label}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                )}
              />
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="bl-val">匹配值 *</Label>
              <Input
                id="bl-val"
                placeholder="例如：spam-buyer.com 或 fraud@example.com"
                {...form.register('matchValue')}
              />
              {form.formState.errors.matchValue && (
                <p className="text-xs text-danger">
                  {form.formState.errors.matchValue.message}
                </p>
              )}
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="bl-reason">拉黑原因</Label>
              <Textarea
                id="bl-reason"
                rows={2}
                maxLength={255}
                placeholder="例如：恶意询盘 / 历史拒付违约客户"
                {...form.register('reason')}
              />
            </div>

            <DialogFooter className="-mx-5 -mb-4 mt-4">
              <Button type="button" variant="outline" onClick={() => setDialogOpen(false)}>
                取消
              </Button>
              <Button type="submit" disabled={createMutation.isPending}>
                {createMutation.isPending ? '保存中...' : '保存'}
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={Boolean(deleting)}
        onOpenChange={(open) => !open && setDeleting(null)}
        title="确认删除黑名单"
        description={`确定删除黑名单条目「${deleting?.matchValue}」吗？`}
        confirmLabel="确认删除"
        destructive
        loading={deleteMutation.isPending}
        onConfirm={() => {
          if (deleting) deleteMutation.mutate(deleting.id);
        }}
      />
    </div>
  );
}
