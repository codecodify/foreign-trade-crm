import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  CalendarClock,
  Mail,
  MessageSquareText,
  Pencil,
  Phone,
  Plus,
  Trash2,
  User,
  Users,
} from 'lucide-react';
import { useState } from 'react';
import { Controller, useForm } from 'react-hook-form';
import { toast } from 'sonner';
import { z } from 'zod';
import { ConfirmDialog } from '@/components/common/ConfirmDialog';
import { EmptyState } from '@/components/common/EmptyState';
import { FilterBar } from '@/components/common/FilterBar';
import { StatusBadge } from '@/components/common/StatusBadge';
import { Button } from '@/components/ui/button';
import { Checkbox } from '@/components/ui/checkbox';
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
import { Skeleton } from '@/components/ui/skeleton';
import { Textarea } from '@/components/ui/textarea';
import { buildPatchPayload } from '@/core/api/patch';
import { useAuthStore } from '@/core/auth/auth-store';
import { hasPermission } from '@/core/auth/permission';
import { formatDateTime, toLocalDateTimeInput, toUtcIso } from '@/core/utils/format';
import { customerApi } from '@/modules/customer/api';
import { activityApi } from './api';
import { FOLLOW_UP_WAYS, type FollowUpItem } from './types';

const WAY_LABEL_MAP = new Map(FOLLOW_UP_WAYS.map((w) => [w.value, w.label]));

const WAY_ICON: Record<string, typeof Mail> = {
  EMAIL: Mail,
  PHONE: Phone,
  WHATSAPP: MessageSquareText,
  MEETING: Users,
  EXHIBITION: Users,
};

const followUpSchema = z
  .object({
    contactId: z.string().nullable(),
    followUpWay: z.string().min(1, '请选择跟进方式'),
    content: z.string().trim().min(1, '请输入跟进内容').max(2000, '最多 2000 个字符'),
    followUpTime: z.string().optional(),
    nextContactTime: z.string().optional(),
    createNextTask: z.boolean().optional(),
    nextTaskTitle: z.string().max(128).optional(),
  })
  .superRefine((vals, ctx) => {
    if (vals.createNextTask && !vals.nextContactTime?.trim()) {
      ctx.addIssue({
        code: z.ZodIssueCode.custom,
        path: ['nextContactTime'],
        message: '勾选自动派生待办时必须填写下次联系时间',
      });
    }
  });

type FollowUpFormValues = z.infer<typeof followUpSchema>;

interface FollowUpTimelinePanelProps {
  customerId?: string | null;
  customerName?: string;
  readOnly?: boolean;
  bizType?: string;
  bizId?: string;
}

export function FollowUpTimelinePanel({
  customerId,
  customerName,
  readOnly = false,
  bizType = 'customer',
  bizId,
}: FollowUpTimelinePanelProps) {
  const queryClient = useQueryClient();
  const perms = useAuthStore((s) => s.userInfo?.permissions);

  const canCreate = !readOnly && hasPermission(perms, 'activity:follow-up:create');
  const canUpdate = !readOnly && hasPermission(perms, 'activity:follow-up:update');
  const canDelete = !readOnly && hasPermission(perms, 'activity:follow-up:delete');

  const [pageNo, setPageNo] = useState(1);
  const [wayFilter, setWayFilter] = useState('ALL');
  const [keyword, setKeyword] = useState('');

  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<FollowUpItem | null>(null);
  const [initialPatchSnapshot, setInitialPatchSnapshot] = useState<Record<
    string,
    unknown
  > | null>(null);
  const [deleting, setDeleting] = useState<FollowUpItem | null>(null);

  const effectiveBizId = bizId ?? customerId ?? '';
  const hasTarget = Boolean(customerId || (bizType && effectiveBizId));

  const { data: followUpPage, isLoading } = useQuery({
    queryKey: ['activity', 'follow-up', 'page', customerId ?? null, bizType, effectiveBizId, pageNo, wayFilter, keyword],
    queryFn: () =>
      activityApi.pageFollowUps({
        pageNo,
        pageSize: 10,
        customerId: customerId ?? undefined,
        bizType: bizType !== 'customer' ? bizType : undefined,
        bizId: bizType !== 'customer' ? effectiveBizId : undefined,
        followUpWay: wayFilter === 'ALL' ? undefined : wayFilter,
        keyword: keyword.trim() || undefined,
      }),
    enabled: hasTarget,
  });

  const { data: contacts = [] } = useQuery({
    queryKey: ['customer', 'contacts', customerId],
    queryFn: () => customerApi.listContactsByCustomer(customerId!),
    enabled: Boolean(customerId) && dialogOpen,
  });

  const form = useForm<FollowUpFormValues>({
    resolver: zodResolver(followUpSchema),
    defaultValues: {
      contactId: null,
      followUpWay: 'EMAIL',
      content: '',
      followUpTime: '',
      nextContactTime: '',
      createNextTask: false,
      nextTaskTitle: '',
    },
  });

  const invalidateAll = () => {
    void queryClient.invalidateQueries({ queryKey: ['activity', 'follow-up'] });
    void queryClient.invalidateQueries({ queryKey: ['activity', 'task'] });
    void queryClient.invalidateQueries({ queryKey: ['activity', 'reminder'] });
    void queryClient.invalidateQueries({ queryKey: ['customer'] });
    void queryClient.invalidateQueries({ queryKey: ['lead'] });
    void queryClient.invalidateQueries({ queryKey: ['opportunity'] });
    void queryClient.invalidateQueries({ queryKey: ['workspace'] });
  };

  const createMutation = useMutation({
    mutationFn: (vals: FollowUpFormValues) =>
      activityApi.createFollowUp({
        bizType,
        bizId: effectiveBizId,
        customerId: customerId ?? undefined,
        contactId: customerId && vals.contactId ? vals.contactId : undefined,
        followUpWay: vals.followUpWay,
        content: vals.content,
        followUpTime: toUtcIso(vals.followUpTime),
        nextContactTime: toUtcIso(vals.nextContactTime),
        createNextTask: Boolean(vals.createNextTask),
        nextTaskTitle: vals.createNextTask ? vals.nextTaskTitle?.trim() || undefined : undefined,
      }),
    onSuccess: () => {
      toast.success(
        customerId
          ? '跟进记录已保存，客户最近联系时间已同步更新'
          : '跟进记录已保存',
      );
      setDialogOpen(false);
      invalidateAll();
    },
  });

  const updateMutation = useMutation({
    mutationFn: (payload: Record<string, unknown> & { id: string }) =>
      activityApi.updateFollowUp(payload),
    onSuccess: (res) => {
      toast.success(res.success ? '跟进记录已更新' : '未修改任何内容');
      setDialogOpen(false);
      setEditing(null);
      setInitialPatchSnapshot(null);
      invalidateAll();
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => activityApi.deleteFollowUp(id),
    onSuccess: () => {
      toast.success('跟进记录已删除');
      setDeleting(null);
      invalidateAll();
    },
  });

  const openCreate = () => {
    setEditing(null);
    setInitialPatchSnapshot(null);
    form.reset({
      contactId: null,
      followUpWay: 'EMAIL',
      content: '',
      followUpTime: toLocalDateTimeInput(new Date().toISOString()),
      nextContactTime: '',
      createNextTask: false,
      nextTaskTitle: '',
    });
    setDialogOpen(true);
  };

  const openEdit = (item: FollowUpItem) => {
    const nextLocal = toLocalDateTimeInput(item.nextContactTime);
    setEditing(item);
    setInitialPatchSnapshot({
      contactId: item.contactId,
      followUpWay: item.followUpWay,
      content: item.content,
      nextContactTime: toUtcIso(nextLocal) ?? null,
    });
    form.reset({
      contactId: item.contactId,
      followUpWay: item.followUpWay,
      content: item.content,
      followUpTime: toLocalDateTimeInput(item.followUpTime),
      nextContactTime: nextLocal,
      createNextTask: false,
      nextTaskTitle: '',
    });
    setDialogOpen(true);
  };

  const onSubmit = (vals: FollowUpFormValues) => {
    if (!editing || !initialPatchSnapshot) {
      createMutation.mutate(vals);
      return;
    }

    const currentPatch = {
      contactId: vals.contactId,
      followUpWay: vals.followUpWay,
      content: vals.content.trim(),
      nextContactTime: toUtcIso(vals.nextContactTime) ?? null,
    };

    const payload = buildPatchPayload(editing.id, initialPatchSnapshot, currentPatch, {
      nullableFields: ['contactId', 'nextContactTime'],
    });
    if (Object.keys(payload).length <= 1) {
      toast.info('未修改任何内容');
      setDialogOpen(false);
      return;
    }
    updateMutation.mutate(payload);
  };

  const createNextTask = form.watch('createNextTask');

  return (
    <div className="space-y-3">
      <FilterBar
        keyword={keyword}
        onKeywordChange={(v) => {
          setKeyword(v);
          setPageNo(1);
        }}
        keywordPlaceholder="搜索跟进纪要内容..."
        onReset={() => {
          setKeyword('');
          setWayFilter('ALL');
          setPageNo(1);
        }}
        rightSlot={
          canCreate && (
            <Button size="sm" onClick={openCreate}>
              <Plus className="h-3.5 w-3.5" />
              写跟进
            </Button>
          )
        }
      >
        <Select
          value={wayFilter}
          onValueChange={(v) => {
            setWayFilter(v);
            setPageNo(1);
          }}
        >
          <SelectTrigger className="h-8 w-32 text-xs">
            <SelectValue placeholder="跟进方式" />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">全部方式</SelectItem>
            {FOLLOW_UP_WAYS.map((w) => (
              <SelectItem key={w.value} value={w.value}>
                {w.label}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
      </FilterBar>

      {isLoading ? (
        <div className="space-y-3">
          <Skeleton className="h-24 w-full rounded-xl" />
          <Skeleton className="h-24 w-full rounded-xl" />
        </div>
      ) : (followUpPage?.list.length ?? 0) === 0 ? (
        <EmptyState
          icon={<MessageSquareText className="h-5 w-5" />}
          title="暂无跟进记录"
          description={
            readOnly
              ? '公海客户仅可查阅历史跟进；领取进入私海后可继续写跟进。'
              : '点击「写跟进」记录邮件、电话或 WhatsApp 沟通纪要，同步刷新公海保护倒计时。'
          }
          action={
            canCreate && (
              <Button size="sm" onClick={openCreate}>
                <Plus className="h-3.5 w-3.5" />
                新增首条跟进
              </Button>
            )
          }
        />
      ) : (
        <div className="space-y-3">
          {followUpPage!.list.map((item) => {
            const Icon = WAY_ICON[item.followUpWay] ?? MessageSquareText;
            const wayLabel = WAY_LABEL_MAP.get(item.followUpWay as never) ?? item.followUpWay;
            return (
              <div
                key={item.id}
                className="rounded-xl border border-border bg-surface p-4 transition-colors hover:border-border-strong"
              >
                <div className="flex flex-wrap items-center justify-between gap-2 pb-2 border-b border-border/70">
                  <div className="flex flex-wrap items-center gap-2">
                    <StatusBadge
                      label={
                        <span className="inline-flex items-center gap-1">
                          <Icon className="h-3 w-3" />
                          {wayLabel}
                        </span>
                      }
                      tone="primary"
                      withDot={false}
                    />
                    {item.contactName && (
                      <span className="inline-flex items-center gap-1 text-xs text-foreground-muted">
                        <User className="h-3 w-3" />
                        {item.contactName}
                      </span>
                    )}
                    <span className="text-xs text-foreground-subtle">
                      · 记录人：{item.ownerUserName || `#${item.ownerUserId}`}
                    </span>
                  </div>
                  <div className="flex items-center gap-2">
                    <span className="text-xs tabular-nums text-foreground-muted">
                      {formatDateTime(item.followUpTime)}
                    </span>
                    {canUpdate && (
                      <Button variant="ghost" size="iconSm" onClick={() => openEdit(item)}>
                        <Pencil className="h-3.5 w-3.5" />
                      </Button>
                    )}
                    {canDelete && (
                      <Button
                        variant="ghost"
                        size="iconSm"
                        className="text-danger hover:text-danger"
                        onClick={() => setDeleting(item)}
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </Button>
                    )}
                  </div>
                </div>

                <p className="mt-2.5 whitespace-pre-wrap text-sm leading-relaxed text-foreground">
                  {item.content}
                </p>

                {item.nextContactTime && (
                  <div className="mt-2.5 inline-flex items-center gap-1.5 rounded-md bg-surface-subtle px-2.5 py-1 text-xs text-foreground-muted tabular-nums">
                    <CalendarClock className="h-3.5 w-3.5 text-primary-text" />
                    计划下次联系：{formatDateTime(item.nextContactTime)}
                  </div>
                )}
              </div>
            );
          })}

          {(followUpPage?.total ?? 0) > 10 && (
            <div className="flex items-center justify-between pt-2 text-xs text-foreground-muted">
              <span className="tabular-nums">共 {followUpPage!.total} 条</span>
              <div className="flex items-center gap-2">
                <Button
                  variant="outline"
                  size="sm"
                  disabled={pageNo <= 1}
                  onClick={() => setPageNo((p) => p - 1)}
                >
                  上一页
                </Button>
                <Button
                  variant="outline"
                  size="sm"
                  disabled={pageNo * 10 >= followUpPage!.total}
                  onClick={() => setPageNo((p) => p + 1)}
                >
                  下一页
                </Button>
              </div>
            </div>
          )}
        </div>
      )}

      {/* 新增 / 编辑跟进弹窗 */}
      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
        <DialogContent className="max-w-lg p-0">
          <DialogHeader>
            <DialogTitle>
              {editing ? '编辑跟进记录' : `写跟进${customerName ? ` · ${customerName}` : ''}`}
            </DialogTitle>
            <DialogDescription>
              保存客户跟进后将同步更新客户最近跟进时间，重置公海未跟进回收倒计时。
            </DialogDescription>
          </DialogHeader>

          <form onSubmit={form.handleSubmit(onSubmit)} className="space-y-4 px-5 py-4">
            <div className={customerId ? 'grid grid-cols-2 gap-3' : 'space-y-4'}>
              <div className="space-y-1.5">
                <Label>跟进方式 *</Label>
                <Controller
                  control={form.control}
                  name="followUpWay"
                  render={({ field }) => (
                    <Select value={field.value} onValueChange={field.onChange}>
                      <SelectTrigger>
                        <SelectValue />
                      </SelectTrigger>
                      <SelectContent>
                        {FOLLOW_UP_WAYS.map((w) => (
                          <SelectItem key={w.value} value={w.value}>
                            {w.label}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  )}
                />
              </div>

              {customerId && (
                <div className="space-y-1.5">
                  <Label>沟通联系人</Label>
                  <Controller
                    control={form.control}
                    name="contactId"
                    render={({ field }) => (
                      <Select
                        value={field.value ?? '__NONE__'}
                        onValueChange={(v) => field.onChange(v === '__NONE__' ? null : v)}
                      >
                        <SelectTrigger>
                          <SelectValue placeholder="不指定联系人" />
                        </SelectTrigger>
                        <SelectContent>
                          <SelectItem value="__NONE__">不指定联系人</SelectItem>
                          {contacts.map((c) => (
                            <SelectItem key={c.id} value={c.id}>
                              {c.name}
                              {c.primaryContact ? '（主联系人）' : ''}
                            </SelectItem>
                          ))}
                        </SelectContent>
                      </Select>
                    )}
                  />
                </div>
              )}
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="fu-content">跟进纪要 *</Label>
              <Textarea
                id="fu-content"
                rows={4}
                maxLength={2000}
                placeholder="记录客户采购需求、报价反馈、样品进度等核心信息..."
                {...form.register('content')}
              />
              {form.formState.errors.content && (
                <p className="text-xs text-danger">{form.formState.errors.content.message}</p>
              )}
            </div>

            <div className="grid grid-cols-2 gap-3">
              {!editing && (
                <div className="space-y-1.5">
                  <Label htmlFor="fu-time">实际跟进时间</Label>
                  <Input
                    id="fu-time"
                    type="datetime-local"
                    {...form.register('followUpTime')}
                  />
                </div>
              )}
              <div className={editing ? 'col-span-2 space-y-1.5' : 'space-y-1.5'}>
                <Label htmlFor="fu-next">计划下次联系时间</Label>
                <Input
                  id="fu-next"
                  type="datetime-local"
                  {...form.register('nextContactTime')}
                />
                {form.formState.errors.nextContactTime && (
                  <p className="text-xs text-danger">
                    {form.formState.errors.nextContactTime.message}
                  </p>
                )}
              </div>
            </div>

            {!editing && (
              <div className="space-y-3 rounded-xl border border-border bg-surface-subtle/50 p-3">
                <label className="flex items-center gap-2 text-xs font-medium text-foreground cursor-pointer">
                  <Controller
                    control={form.control}
                    name="createNextTask"
                    render={({ field }) => (
                      <Checkbox
                        checked={Boolean(field.value)}
                        onCheckedChange={(v) => field.onChange(Boolean(v))}
                      />
                    )}
                  />
                  同步在「待办任务」中生成下次跟进提醒
                </label>
                {createNextTask && (
                  <div className="space-y-1.5">
                    <Label htmlFor="fu-task-title">任务标题（可选）</Label>
                    <Input
                      id="fu-task-title"
                      placeholder="留空则由系统自动生成跟进任务标题"
                      {...form.register('nextTaskTitle')}
                    />
                  </div>
                )}
              </div>
            )}

            <DialogFooter className="-mx-5 -mb-4 mt-4">
              <Button type="button" variant="outline" onClick={() => setDialogOpen(false)}>
                取消
              </Button>
              <Button
                type="submit"
                disabled={createMutation.isPending || updateMutation.isPending}
              >
                保存
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={Boolean(deleting)}
        onOpenChange={(open) => !open && setDeleting(null)}
        title="确认删除跟进记录"
        description="仅创建人或上级主管可删除该跟进记录，删除后不可恢复。"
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
