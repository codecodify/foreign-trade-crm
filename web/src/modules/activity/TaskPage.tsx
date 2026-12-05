import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { ColumnDef } from '@tanstack/react-table';
import { CheckCircle2, Pencil, Plus, Trash2, XCircle } from 'lucide-react';
import { useState } from 'react';
import { Controller, useForm } from 'react-hook-form';
import { useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { z } from 'zod';
import { ConfirmDialog } from '@/components/common/ConfirmDialog';
import { DataTable } from '@/components/common/DataTable';
import { FilterBar } from '@/components/common/FilterBar';
import { PageHeader } from '@/components/common/PageHeader';
import { StatusBadge, type StatusTone } from '@/components/common/StatusBadge';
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
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Tabs, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Textarea } from '@/components/ui/textarea';
import { buildPatchPayload } from '@/core/api/patch';
import { useAuthStore } from '@/core/auth/auth-store';
import { hasPermission } from '@/core/auth/permission';
import { formatDateTime, toLocalDateTimeInput, toUtcIso } from '@/core/utils/format';
import { customerApi } from '@/modules/customer/api';
import { activityApi } from './api';
import { TASK_TYPES, type ActivityTaskItem } from './types';

const TASK_TYPE_MAP = new Map(TASK_TYPES.map((t) => [t.value, t.label]));

const PRIORITY_META: Record<number, { label: string; tone: StatusTone }> = {
  1: { label: '低', tone: 'default' },
  2: { label: '中', tone: 'info' },
  3: { label: '高', tone: 'warning' },
  4: { label: '紧急', tone: 'danger' },
};

const STATUS_META: Record<number, { label: string; tone: StatusTone }> = {
  0: { label: '待处理', tone: 'warning' },
  1: { label: '已完成', tone: 'success' },
  2: { label: '已取消', tone: 'default' },
};

const taskSchema = z.object({
  title: z.string().trim().min(1, '请输入任务标题').max(128),
  content: z.string().max(1000).optional().or(z.literal('')),
  taskType: z.string().min(1),
  priority: z.coerce.number().int().min(1).max(4),
  dueTime: z.string().min(1, '请选择计划截止时间'),
  customerId: z.string().nullable(),
  assigneeUserId: z.string().nullable(),
});

type TaskFormValues = z.infer<typeof taskSchema>;

export function TaskPage() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const perms = useAuthStore((s) => s.userInfo?.permissions);

  const canCreate = hasPermission(perms, 'activity:task:create');
  const canUpdate = hasPermission(perms, 'activity:task:update');
  const canDelete = hasPermission(perms, 'activity:task:delete');

  const [sceneType, setSceneType] = useState('ALL');
  const [pageNo, setPageNo] = useState(1);
  const [pageSize, setPageSize] = useState(10);
  const [statusFilter, setStatusFilter] = useState<string>('ALL');
  const [priorityFilter, setPriorityFilter] = useState<string>('ALL');
  const [taskTypeFilter, setTaskTypeFilter] = useState<string>('ALL');
  const [assigneeFilter, setAssigneeFilter] = useState<string | null>(null);
  const [keyword, setKeyword] = useState('');

  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<ActivityTaskItem | null>(null);
  const [initialPatchSnapshot, setInitialPatchSnapshot] = useState<Record<
    string,
    unknown
  > | null>(null);
  const [deleting, setDeleting] = useState<ActivityTaskItem | null>(null);

  const { data: taskPage, isLoading } = useQuery({
    queryKey: [
      'activity',
      'task',
      'page',
      sceneType,
      pageNo,
      pageSize,
      statusFilter,
      priorityFilter,
      taskTypeFilter,
      assigneeFilter,
      keyword,
    ],
    queryFn: () =>
      activityApi.pageTasks({
        pageNo,
        pageSize,
        sceneType,
        status: statusFilter === 'ALL' ? undefined : Number(statusFilter),
        priority: priorityFilter === 'ALL' ? undefined : Number(priorityFilter),
        taskType: taskTypeFilter === 'ALL' ? undefined : taskTypeFilter,
        assigneeUserId: assigneeFilter ?? undefined,
        keyword: keyword.trim() || undefined,
      }),
  });

  const { data: customerOptions } = useQuery({
    queryKey: ['customer', 'simple-options'],
    queryFn: () =>
      customerApi.pageCustomers({ pageNo: 1, pageSize: 100, sceneType: 'ALL' }),
    enabled: dialogOpen && !editing,
  });

  const form = useForm<TaskFormValues>({
    resolver: zodResolver(taskSchema),
    defaultValues: {
      title: '',
      content: '',
      taskType: 'FOLLOW_UP',
      priority: 2,
      dueTime: '',
      customerId: null,
      assigneeUserId: null,
    },
  });

  const invalidateAll = () => {
    void queryClient.invalidateQueries({ queryKey: ['activity', 'task'] });
    void queryClient.invalidateQueries({ queryKey: ['activity', 'reminder'] });
    void queryClient.invalidateQueries({ queryKey: ['workspace'] });
  };

  const createMutation = useMutation({
    mutationFn: (vals: TaskFormValues) =>
      activityApi.createTask({
        title: vals.title,
        content: vals.content?.trim() || undefined,
        taskType: vals.taskType,
        priority: vals.priority,
        dueTime: toUtcIso(vals.dueTime)!,
        bizType: vals.customerId ? 'customer' : undefined,
        bizId: vals.customerId ?? undefined,
        customerId: vals.customerId ?? undefined,
        assigneeUserId: vals.assigneeUserId ?? undefined,
      }),
    onSuccess: () => {
      toast.success('待办任务创建成功');
      setDialogOpen(false);
      invalidateAll();
    },
  });

  const updateMutation = useMutation({
    mutationFn: (payload: Record<string, unknown> & { id: string }) =>
      activityApi.updateTask(payload),
    onSuccess: (res) => {
      toast.success(res.success ? '待办任务已更新' : '未修改任何字段');
      setDialogOpen(false);
      setEditing(null);
      setInitialPatchSnapshot(null);
      invalidateAll();
    },
  });

  const completeMutation = useMutation({
    mutationFn: (id: string) => activityApi.completeTask(id),
    onSuccess: () => {
      toast.success('待办已标记完成');
      invalidateAll();
    },
  });

  const cancelMutation = useMutation({
    mutationFn: (id: string) => activityApi.cancelTask(id),
    onSuccess: () => {
      toast.success('待办已取消');
      invalidateAll();
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => activityApi.deleteTask(id),
    onSuccess: () => {
      toast.success('待办任务已删除');
      setDeleting(null);
      invalidateAll();
    },
  });

  const openCreate = () => {
    setEditing(null);
    setInitialPatchSnapshot(null);
    const defaultDue = new Date(Date.now() + 24 * 3600 * 1000).toISOString();
    form.reset({
      title: '',
      content: '',
      taskType: 'FOLLOW_UP',
      priority: 2,
      dueTime: toLocalDateTimeInput(defaultDue),
      customerId: null,
      assigneeUserId: null,
    });
    setDialogOpen(true);
  };

  const openEdit = (task: ActivityTaskItem) => {
    const dueLocal = toLocalDateTimeInput(task.dueTime);
    setEditing(task);
    setInitialPatchSnapshot({
      title: task.title,
      content: task.content ?? '',
      taskType: task.taskType,
      priority: task.priority,
      dueTime: toUtcIso(dueLocal) ?? task.dueTime,
    });
    form.reset({
      title: task.title,
      content: task.content ?? '',
      taskType: task.taskType,
      priority: task.priority,
      dueTime: dueLocal,
      customerId: task.customerId,
      assigneeUserId: task.assigneeUserId,
    });
    setDialogOpen(true);
  };

  const onSubmit = (vals: TaskFormValues) => {
    if (!editing || !initialPatchSnapshot) {
      createMutation.mutate(vals);
      return;
    }

    const currentPatch = {
      title: vals.title.trim(),
      content: vals.content?.trim() ?? '',
      taskType: vals.taskType,
      priority: vals.priority,
      dueTime: toUtcIso(vals.dueTime),
    };
    const payload = buildPatchPayload(editing.id, initialPatchSnapshot, currentPatch, {
      nullableFields: ['content'],
    });
    if (Object.keys(payload).length <= 1) {
      toast.info('未修改任何字段');
      setDialogOpen(false);
      return;
    }
    updateMutation.mutate(payload);
  };

  const columns: ColumnDef<ActivityTaskItem, unknown>[] = [
    {
      accessorKey: 'title',
      header: '任务标题 / 关联客户',
      cell: ({ row }) => (
        <div className="space-y-0.5 max-w-xs">
          <div className="font-medium text-foreground truncate">{row.original.title}</div>
          {row.original.customerName && (
            <button
              type="button"
              onClick={() =>
                navigate(`/customer/profile?customerId=${row.original.customerId}`)
              }
              className="text-xs text-primary-text hover:underline cursor-pointer"
            >
              客户：{row.original.customerName}
            </button>
          )}
        </div>
      ),
    },
    {
      accessorKey: 'taskType',
      header: '类型',
      cell: ({ row }) => (
        <StatusBadge
          label={TASK_TYPE_MAP.get(row.original.taskType as never) ?? row.original.taskType}
          tone="default"
          withDot={false}
        />
      ),
    },
    {
      accessorKey: 'priority',
      header: '优先级',
      cell: ({ row }) => {
        const meta = PRIORITY_META[row.original.priority] ?? {
          label: '中',
          tone: 'info' as StatusTone,
        };
        return <StatusBadge label={meta.label} tone={meta.tone} />;
      },
    },
    {
      accessorKey: 'status',
      header: '状态',
      cell: ({ row }) => {
        const meta = STATUS_META[row.original.status] ?? {
          label: '未知',
          tone: 'default' as StatusTone,
        };
        return <StatusBadge label={meta.label} tone={meta.tone} />;
      },
    },
    {
      accessorKey: 'dueTime',
      header: '截止时间',
      cell: ({ row }) => (
        <span className="text-xs tabular-nums text-foreground-muted">
          {formatDateTime(row.original.dueTime)}
        </span>
      ),
    },
    {
      accessorKey: 'assigneeUserName',
      header: '执行人',
      cell: ({ row }) => row.original.assigneeUserName || `#${row.original.assigneeUserId}`,
    },
    {
      id: 'actions',
      header: () => <div className="text-right">操作</div>,
      cell: ({ row }) => {
        const t = row.original;
        const isPending = t.status === 0;
        return (
          <div className="flex items-center justify-end gap-1">
            {canUpdate && isPending && (
              <>
                <Button
                  variant="ghost"
                  size="sm"
                  onClick={() => completeMutation.mutate(t.id)}
                  className="text-success hover:text-success"
                >
                  <CheckCircle2 className="h-3.5 w-3.5" />
                  完成
                </Button>
                <Button
                  variant="ghost"
                  size="sm"
                  onClick={() => cancelMutation.mutate(t.id)}
                >
                  <XCircle className="h-3.5 w-3.5" />
                  取消
                </Button>
                <Button variant="ghost" size="iconSm" onClick={() => openEdit(t)}>
                  <Pencil className="h-3.5 w-3.5" />
                </Button>
              </>
            )}
            {canDelete && (
              <Button
                variant="ghost"
                size="iconSm"
                className="text-danger hover:text-danger"
                onClick={() => setDeleting(t)}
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
        title="待办任务"
        description="管理外贸跟进、报价、寄样、催款等销售待办，支持今日与逾期视图筛选"
        actions={
          canCreate && (
            <Button onClick={openCreate}>
              <Plus className="h-4 w-4" />
              新建待办
            </Button>
          )
        }
      />

      <Tabs
        value={sceneType}
        onValueChange={(v) => {
          setSceneType(v);
          setPageNo(1);
        }}
      >
        <TabsList>
          <TabsTrigger value="ALL">全部任务</TabsTrigger>
          <TabsTrigger value="OWNED_BY_ME">我负责的</TabsTrigger>
          <TabsTrigger value="SUBORDINATE">下属待办</TabsTrigger>
          <TabsTrigger value="TODAY">今日到期</TabsTrigger>
          <TabsTrigger value="OVERDUE">已逾期</TabsTrigger>
        </TabsList>
      </Tabs>

      <FilterBar
        keyword={keyword}
        onKeywordChange={(v) => {
          setKeyword(v);
          setPageNo(1);
        }}
        keywordPlaceholder="搜索任务标题或备注..."
        onReset={() => {
          setKeyword('');
          setStatusFilter('ALL');
          setPriorityFilter('ALL');
          setTaskTypeFilter('ALL');
          setAssigneeFilter(null);
          setPageNo(1);
        }}
      >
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
            <SelectItem value="0">待处理</SelectItem>
            <SelectItem value="1">已完成</SelectItem>
            <SelectItem value="2">已取消</SelectItem>
          </SelectContent>
        </Select>

        <Select
          value={priorityFilter}
          onValueChange={(v) => {
            setPriorityFilter(v);
            setPageNo(1);
          }}
        >
          <SelectTrigger className="h-8 w-28 text-xs">
            <SelectValue placeholder="优先级" />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">全部优先级</SelectItem>
            <SelectItem value="4">紧急</SelectItem>
            <SelectItem value="3">高</SelectItem>
            <SelectItem value="2">中</SelectItem>
            <SelectItem value="1">低</SelectItem>
          </SelectContent>
        </Select>

        <Select
          value={taskTypeFilter}
          onValueChange={(v) => {
            setTaskTypeFilter(v);
            setPageNo(1);
          }}
        >
          <SelectTrigger className="h-8 w-28 text-xs">
            <SelectValue placeholder="类型" />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">全部类型</SelectItem>
            {TASK_TYPES.map((t) => (
              <SelectItem key={t.value} value={t.value}>
                {t.label}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>

        <div className="w-44">
          <UserSelect
            value={assigneeFilter}
            onChange={(id) => {
              setAssigneeFilter(id);
              setPageNo(1);
            }}
            placeholder="按执行人筛选"
            className="h-8 text-xs"
          />
        </div>
      </FilterBar>

      <DataTable
        data={taskPage?.list ?? []}
        columns={columns}
        total={taskPage?.total}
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
        <DialogContent className="max-w-lg p-0">
          <DialogHeader>
            <DialogTitle>{editing ? '编辑待办任务' : '新建待办任务'}</DialogTitle>
            <DialogDescription>
              支持关联客户、设置任务类型与优先级。
            </DialogDescription>
          </DialogHeader>

          <form onSubmit={form.handleSubmit(onSubmit)} className="space-y-4 px-5 py-4">
            <div className="space-y-1.5">
              <Label htmlFor="t-title">任务标题 *</Label>
              <Input
                id="t-title"
                placeholder="例如：向客户发送 FOB Ningbo 阶梯报价单"
                {...form.register('title')}
              />
              {form.formState.errors.title && (
                <p className="text-xs text-danger">{form.formState.errors.title.message}</p>
              )}
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1.5">
                <Label>任务类型</Label>
                <Controller
                  control={form.control}
                  name="taskType"
                  render={({ field }) => (
                    <Select value={field.value} onValueChange={field.onChange}>
                      <SelectTrigger>
                        <SelectValue />
                      </SelectTrigger>
                      <SelectContent>
                        {TASK_TYPES.map((t) => (
                          <SelectItem key={t.value} value={t.value}>
                            {t.label}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  )}
                />
              </div>
              <div className="space-y-1.5">
                <Label>优先级</Label>
                <Controller
                  control={form.control}
                  name="priority"
                  render={({ field }) => (
                    <Select
                      value={String(field.value)}
                      onValueChange={(v) => field.onChange(Number(v))}
                    >
                      <SelectTrigger>
                        <SelectValue />
                      </SelectTrigger>
                      <SelectContent>
                        <SelectItem value="1">1 · 低</SelectItem>
                        <SelectItem value="2">2 · 中</SelectItem>
                        <SelectItem value="3">3 · 高</SelectItem>
                        <SelectItem value="4">4 · 紧急</SelectItem>
                      </SelectContent>
                    </Select>
                  )}
                />
              </div>
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="t-due">计划截止时间 *</Label>
              <Input id="t-due" type="datetime-local" {...form.register('dueTime')} />
              {form.formState.errors.dueTime && (
                <p className="text-xs text-danger">{form.formState.errors.dueTime.message}</p>
              )}
            </div>

            {!editing && (
              <div className="grid grid-cols-2 gap-3">
                <div className="space-y-1.5">
                  <Label>关联私海客户</Label>
                  <Controller
                    control={form.control}
                    name="customerId"
                    render={({ field }) => (
                      <Select
                        value={field.value ?? '__NONE__'}
                        onValueChange={(v) => field.onChange(v === '__NONE__' ? null : v)}
                      >
                        <SelectTrigger>
                          <SelectValue placeholder="不关联客户" />
                        </SelectTrigger>
                        <SelectContent>
                          <SelectItem value="__NONE__">不关联客户</SelectItem>
                          {(customerOptions?.list ?? []).map((c) => (
                            <SelectItem key={c.id} value={c.id}>
                              {c.name}
                            </SelectItem>
                          ))}
                        </SelectContent>
                      </Select>
                    )}
                  />
                </div>
                <div className="space-y-1.5">
                  <Label>执行人（默认本人）</Label>
                  <Controller
                    control={form.control}
                    name="assigneeUserId"
                    render={({ field }) => (
                      <UserSelect
                        value={field.value}
                        onChange={field.onChange}
                        placeholder="默认指派给自己"
                      />
                    )}
                  />
                </div>
              </div>
            )}

            <div className="space-y-1.5">
              <Label htmlFor="t-content">任务说明</Label>
              <Textarea id="t-content" rows={3} {...form.register('content')} />
            </div>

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
        title="确认删除待办任务"
        description={`确定要删除待办任务「${deleting?.title}」吗？`}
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
