import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { ColumnDef } from '@tanstack/react-table';
import {
  ArrowRightLeft,
  Copy,
  KeyRound,
  LogOut,
  MoreHorizontal,
  Pencil,
  Plus,
  ShieldCheck,
  Trash2,
  UserCheck,
  UserX,
} from 'lucide-react';
import { useMemo, useState } from 'react';
import { Controller, useForm } from 'react-hook-form';
import { toast } from 'sonner';
import { z } from 'zod';
import { ConfirmDialog } from '@/components/common/ConfirmDialog';
import { DataTable } from '@/components/common/DataTable';
import { FilterBar } from '@/components/common/FilterBar';
import { MaskedValue } from '@/components/common/MaskedValue';
import { PageHeader } from '@/components/common/PageHeader';
import { StatusBadge } from '@/components/common/StatusBadge';
import { TreeSelect } from '@/components/common/TreeSelect';
import { Button } from '@/components/ui/button';
import { Card, CardContent } from '@/components/ui/card';
import { Checkbox } from '@/components/ui/checkbox';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from '@/components/ui/dropdown-menu';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { ScrollArea } from '@/components/ui/scroll-area';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Textarea } from '@/components/ui/textarea';
import { Tooltip, TooltipContent, TooltipTrigger } from '@/components/ui/tooltip';
import {
  sharedLookupKeys,
  useSimpleDeptTree,
  type SimpleDeptTreeNode,
} from '@/core/api/lookups';
import { buildPatchPayload, MaskedFieldWriteError } from '@/core/api/patch';
import { useAuthStore } from '@/core/auth/auth-store';
import { hasBossPermission, hasPermission } from '@/core/auth/permission';
import { formatDate, formatDateTime, formatTime } from '@/core/utils/format';
import { flattenTree } from '@/core/utils/tree';
import { cn } from '@/lib/utils';
import { systemApi } from './api';
import type { UserItem } from './types';
import { UserHandoverDialog } from './UserHandoverDialog';

const userSchema = z
  .object({
    username: z.string().trim().min(1, '请输入登录账号').max(64),
    password: z.string().optional(),
    nickname: z.string().trim().min(1, '请输入姓名/昵称').max(64),
    deptId: z.string().nullable(),
    email: z.string().max(128).optional().or(z.literal('')),
    mobile: z.string().max(32).optional().or(z.literal('')),
    workStartTime: z.string().optional().or(z.literal('')),
    workEndTime: z.string().optional().or(z.literal('')),
    status: z.coerce.number().int(),
    remark: z.string().max(500).optional().or(z.literal('')),
  })
  .superRefine((vals, ctx) => {
    const pwd = vals.password ?? '';
    if (pwd.length > 0 && (pwd.length < 6 || new TextEncoder().encode(pwd).length > 72)) {
      ctx.addIssue({
        code: z.ZodIssueCode.custom,
        path: ['password'],
        message: '密码长度需在 6–72 字节之间',
      });
    }
    const hasStart = Boolean(vals.workStartTime?.trim());
    const hasEnd = Boolean(vals.workEndTime?.trim());
    if (hasStart !== hasEnd) {
      ctx.addIssue({
        code: z.ZodIssueCode.custom,
        path: ['workEndTime'],
        message: '上班与下班时间须同时填写或同时留空',
      });
    }
  });

type UserFormValues = z.infer<typeof userSchema>;

export function UserPage() {
  const queryClient = useQueryClient();
  const userInfo = useAuthStore((s) => s.userInfo);
  const perms = userInfo?.permissions;
  const roles = userInfo?.roleCodes;

  const canCreate = hasPermission(perms, 'system:user:create');
  const canUpdate = hasPermission(perms, 'system:user:update');
  const canDelete = hasPermission(perms, 'system:user:delete');
  const canRevoke = hasPermission(perms, 'system:user:delete-token');
  const canHandover = hasPermission(perms, 'system:user:handover');
  const canAssignRoles = hasBossPermission(
    roles,
    perms,
    'system:permission:assign-user-role',
  );

  const [pageNo, setPageNo] = useState(1);
  const [pageSize, setPageSize] = useState(10);
  const [selectedDeptId, setSelectedDeptId] = useState<string | null>(null);
  const [statusFilter, setStatusFilter] = useState<'ALL' | '0' | '1'>('ALL');
  const [keyword, setKeyword] = useState('');

  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<UserItem | null>(null);
  const [initialFormSnapshot, setInitialFormSnapshot] = useState<UserFormValues | null>(null);
  const [generatedPasswordModal, setGeneratedPasswordModal] = useState<{
    username: string;
    password: string;
  } | null>(null);
  const [deleting, setDeleting] = useState<UserItem | null>(null);
  const [revokingUser, setRevokingUser] = useState<UserItem | null>(null);
  const [handoverTarget, setHandoverTarget] = useState<UserItem | null>(null);

  // 分配角色状态
  const [roleDialogUser, setRoleDialogUser] = useState<UserItem | null>(null);
  const [expectedRoleIds, setExpectedRoleIds] = useState<string[]>([]);
  const [selectedRoleIds, setSelectedRoleIds] = useState<string[]>([]);

  const { data: deptTree = [] } = useSimpleDeptTree();
  const flatDepts = useMemo(() => flattenTree<SimpleDeptTreeNode>(deptTree), [deptTree]);
  const deptNameMap = useMemo(
    () => new Map(flatDepts.map(({ node }) => [node.id, node.name])),
    [flatDepts],
  );

  const { data: usersPage, isLoading } = useQuery({
    queryKey: ['system', 'user', 'page', pageNo, pageSize, selectedDeptId, statusFilter, keyword],
    queryFn: () =>
      systemApi.pageUsers({
        pageNo,
        pageSize,
        deptId: selectedDeptId ?? undefined,
        status: statusFilter === 'ALL' ? undefined : Number(statusFilter),
        keyword: keyword.trim() || undefined,
      }),
  });

  const { data: allRolesPage } = useQuery({
    queryKey: ['system', 'role', 'all-for-assign'],
    queryFn: () => systemApi.pageRoles({ pageNo: 1, pageSize: 100 }),
    enabled: canAssignRoles,
  });

  const form = useForm<UserFormValues>({
    resolver: zodResolver(userSchema),
    defaultValues: {
      username: '',
      password: '',
      nickname: '',
      deptId: null,
      email: '',
      mobile: '',
      workStartTime: '',
      workEndTime: '',
      status: 0,
      remark: '',
    },
  });

  const invalidateUsers = () => {
    void queryClient.invalidateQueries({ queryKey: ['system', 'user'] });
    void queryClient.invalidateQueries({ queryKey: sharedLookupKeys.users });
  };

  const createMutation = useMutation({
    mutationFn: (vals: UserFormValues) =>
      systemApi.createUser({
        username: vals.username,
        password: vals.password?.trim() ? vals.password : undefined,
        nickname: vals.nickname,
        deptId: vals.deptId || undefined,
        email: vals.email?.trim() || undefined,
        mobile: vals.mobile?.trim() || undefined,
        workStartTime: vals.workStartTime?.trim() || undefined,
        workEndTime: vals.workEndTime?.trim() || undefined,
        status: vals.status,
        remark: vals.remark?.trim() || undefined,
      }),
    onSuccess: (res, vars) => {
      setDialogOpen(false);
      invalidateUsers();
      if (res.password) {
        setGeneratedPasswordModal({
          username: vars.username,
          password: res.password,
        });
      } else {
        toast.success('员工创建成功');
      }
    },
  });

  const updateMutation = useMutation({
    mutationFn: (payload: Record<string, unknown> & { id: string }) =>
      systemApi.updateUser(payload),
    onSuccess: (res) => {
      toast.success(res.success ? '员工资料已更新' : '未检测到字段变更');
      setDialogOpen(false);
      setEditing(null);
      setInitialFormSnapshot(null);
      invalidateUsers();
    },
  });

  const statusMutation = useMutation({
    mutationFn: ({ id, status }: { id: string; status: number }) =>
      systemApi.updateUserStatus(id, status),
    onSuccess: () => {
      toast.success('员工状态已更新');
      invalidateUsers();
    },
  });

  const revokeMutation = useMutation({
    mutationFn: (userId: string) => systemApi.revokeUserTokens(userId),
    onSuccess: () => {
      toast.success('已吊销该员工的全部登录令牌');
      setRevokingUser(null);
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => systemApi.deleteUser(id),
    onSuccess: () => {
      toast.success('员工已删除');
      setDeleting(null);
      invalidateUsers();
    },
  });

  const assignRoleMutation = useMutation({
    mutationFn: () =>
      systemApi.assignUserRole({
        userId: roleDialogUser!.id,
        expectedRoleIds,
        roleIds: selectedRoleIds,
      }),
    onSuccess: () => {
      toast.success('员工角色授权已更新');
      setRoleDialogUser(null);
    },
  });

  const openCreate = () => {
    setEditing(null);
    setInitialFormSnapshot(null);
    form.reset({
      username: '',
      password: '',
      nickname: '',
      deptId: selectedDeptId,
      email: '',
      mobile: '',
      workStartTime: '',
      workEndTime: '',
      status: 0,
      remark: '',
    });
    setDialogOpen(true);
  };

  const openEdit = async (row: UserItem) => {
    try {
      const detail = await systemApi.getUser(row.id);
      const snapshot: UserFormValues = {
        username: detail.username,
        password: '',
        nickname: detail.nickname,
        deptId: detail.deptId,
        email: detail.email ?? '',
        mobile: detail.mobile ?? '',
        workStartTime: detail.workStartTime ? formatTime(detail.workStartTime) : '',
        workEndTime: detail.workEndTime ? formatTime(detail.workEndTime) : '',
        status: detail.status,
        remark: detail.remark ?? '',
      };
      setEditing(detail);
      setInitialFormSnapshot(snapshot);
      form.reset(snapshot);
      setDialogOpen(true);
    } catch {
      // handled globally
    }
  };

  const openAssignRoles = async (row: UserItem) => {
    try {
      const res = await systemApi.listUserRoles(row.id);
      setExpectedRoleIds(res.roleIds);
      setSelectedRoleIds(res.roleIds);
      setRoleDialogUser(row);
    } catch {
      // handled globally
    }
  };

  const onSubmit = (values: UserFormValues) => {
    if (!editing || !initialFormSnapshot) {
      createMutation.mutate(values);
      return;
    }

    try {
      const payload = buildPatchPayload(editing.id, initialFormSnapshot, values, {
        maskedFields: ['email', 'mobile'],
        nullableFields: [
          'deptId',
          'email',
          'mobile',
          'workStartTime',
          'workEndTime',
          'remark',
        ],
        omitFields: ['username', 'password', 'status'],
      });
      if (Object.keys(payload).length <= 1) {
        toast.info('未修改任何资料字段');
        setDialogOpen(false);
        return;
      }
      updateMutation.mutate(payload);
    } catch (err) {
      if (err instanceof MaskedFieldWriteError) {
        form.setError(err.field as keyof UserFormValues, { message: err.message });
        toast.error(err.message);
        return;
      }
      throw err;
    }
  };

  const columns: ColumnDef<UserItem, unknown>[] = [
    {
      accessorKey: 'nickname',
      header: '员工姓名 / 账号',
      cell: ({ row }) => (
        <div>
          <div className="font-medium text-foreground">{row.original.nickname}</div>
          <div className="font-mono text-xs text-foreground-subtle">
            @{row.original.username}
          </div>
        </div>
      ),
    },
    {
      accessorKey: 'deptId',
      header: '所属部门',
      cell: ({ row }) => (
        <span className="whitespace-nowrap text-xs text-foreground-muted">
          {row.original.deptId
            ? deptNameMap.get(row.original.deptId) ?? `部门 #${row.original.deptId}`
            : '—'}
        </span>
      ),
    },
    {
      id: 'contact',
      header: '联系方式',
      cell: ({ row }) => (
        <div className="space-y-0.5 text-xs">
          <div>
            <MaskedValue value={row.original.email} />
          </div>
          {row.original.mobile && (
            <div className="text-foreground-muted">
              <MaskedValue value={row.original.mobile} />
            </div>
          )}
        </div>
      ),
    },
    {
      id: 'workTime',
      header: '班次作息',
      cell: ({ row }) =>
        row.original.workStartTime && row.original.workEndTime ? (
          <span className="whitespace-nowrap font-mono text-xs tabular-nums text-foreground-muted">
            {formatTime(row.original.workStartTime)} - {formatTime(row.original.workEndTime)}
          </span>
        ) : (
          <span className="whitespace-nowrap text-xs text-foreground-subtle">默认班次</span>
        ),
    },
    {
      accessorKey: 'status',
      header: '状态',
      cell: ({ row }) => (
        <div className="flex items-center gap-1.5 whitespace-nowrap">
          <StatusBadge
            label={row.original.status === 0 ? '启用' : '已冻结'}
            tone={row.original.status === 0 ? 'success' : 'danger'}
          />
          {row.original.passwordChangeRequired && (
            <StatusBadge label="待改密" tone="warning" withDot={false} />
          )}
        </div>
      ),
    },
    {
      accessorKey: 'createTime',
      header: '创建时间',
      cell: ({ row }) => (
        <Tooltip>
          <TooltipTrigger asChild>
            <span className="whitespace-nowrap text-xs tabular-nums text-foreground-muted">
              {formatDate(row.original.createTime)}
            </span>
          </TooltipTrigger>
          <TooltipContent>{formatDateTime(row.original.createTime)}</TooltipContent>
        </Tooltip>
      ),
    },
    {
      id: 'actions',
      header: () => <div className="text-right">操作</div>,
      cell: ({ row }) => {
        const u = row.original;
        const hasMore = canUpdate || canRevoke || canHandover || canDelete;
        return (
          <div className="flex items-center justify-end gap-1 whitespace-nowrap">
            {canUpdate && (
              <Button variant="ghost" size="sm" onClick={() => void openEdit(u)}>
                <Pencil className="h-3.5 w-3.5" />
                编辑
              </Button>
            )}
            {canAssignRoles && (
              <Button variant="ghost" size="sm" onClick={() => void openAssignRoles(u)}>
                <ShieldCheck className="h-3.5 w-3.5" />
                角色
              </Button>
            )}
            {hasMore && (
              <DropdownMenu>
                <DropdownMenuTrigger asChild>
                  <Button
                    variant="ghost"
                    size="iconSm"
                    aria-label="更多操作"
                  >
                    <MoreHorizontal className="h-4 w-4" />
                  </Button>
                </DropdownMenuTrigger>
                <DropdownMenuContent align="end" className="w-40">
                  {canUpdate && (
                    <DropdownMenuItem
                      onClick={() =>
                        statusMutation.mutate({ id: u.id, status: u.status === 0 ? 1 : 0 })
                      }
                    >
                      {u.status === 0 ? (
                        <>
                          <UserX className="h-4 w-4 text-warning" />
                          冻结账号
                        </>
                      ) : (
                        <>
                          <UserCheck className="h-4 w-4 text-success" />
                          启用账号
                        </>
                      )}
                    </DropdownMenuItem>
                  )}
                  {canRevoke && (
                    <DropdownMenuItem onClick={() => setRevokingUser(u)}>
                      <LogOut className="h-4 w-4 text-foreground-muted" />
                      强制下线
                    </DropdownMenuItem>
                  )}
                  {canHandover && (
                    <DropdownMenuItem onClick={() => setHandoverTarget(u)}>
                      <ArrowRightLeft className="h-4 w-4 text-primary-text" />
                      离职交接
                    </DropdownMenuItem>
                  )}
                  {canDelete && (
                    <>
                      <DropdownMenuSeparator />
                      <DropdownMenuItem
                        onClick={() => setDeleting(u)}
                        className="text-danger focus:text-danger"
                      >
                        <Trash2 className="h-4 w-4" />
                        删除员工
                      </DropdownMenuItem>
                    </>
                  )}
                </DropdownMenuContent>
              </DropdownMenu>
            )}
          </div>
        );
      },
    },
  ];

  return (
    <div className="space-y-4">
      <PageHeader
        title="用户管理"
        description="按部门维护外贸团队员工账号、个人班次作息、离职冻结与角色授权"
        actions={
          canCreate && (
            <Button onClick={openCreate}>
              <Plus className="h-4 w-4" />
              新建员工
            </Button>
          )
        }
      />

      <div className="grid grid-cols-1 gap-4 lg:grid-cols-[220px_minmax(0,1fr)]">
        {/* 左侧部门筛选树 */}
        <Card className="h-fit">
          <CardContent className="p-3">
            <div className="mb-2 px-2 text-xs font-semibold text-foreground-muted">
              按部门筛选
            </div>
            <ScrollArea className="max-h-[520px]">
              <div className="space-y-0.5">
                <button
                  type="button"
                  onClick={() => {
                    setSelectedDeptId(null);
                    setPageNo(1);
                  }}
                  className={cn(
                    'flex w-full items-center rounded-lg px-2.5 py-1.5 text-left text-xs transition-colors cursor-pointer',
                    selectedDeptId === null
                      ? 'bg-primary-soft text-primary-text font-medium'
                      : 'text-foreground-muted hover:bg-surface-subtle',
                  )}
                >
                  全部部门
                </button>
                {flatDepts.map(({ node, depth }) => (
                  <button
                    key={node.id}
                    type="button"
                    onClick={() => {
                      setSelectedDeptId(node.id);
                      setPageNo(1);
                    }}
                    style={{ paddingLeft: `${10 + depth * 14}px` }}
                    className={cn(
                      'flex w-full items-center rounded-lg pr-2.5 py-1.5 text-left text-xs transition-colors cursor-pointer truncate',
                      selectedDeptId === node.id
                        ? 'bg-primary-soft text-primary-text font-medium'
                        : 'text-foreground-muted hover:bg-surface-subtle',
                    )}
                  >
                    <span className="truncate">{node.name}</span>
                  </button>
                ))}
              </div>
            </ScrollArea>
          </CardContent>
        </Card>

        {/* 右侧员工列表 */}
        <div className="min-w-0 space-y-3">
          <FilterBar
            keyword={keyword}
            onKeywordChange={(v) => {
              setKeyword(v);
              setPageNo(1);
            }}
            keywordPlaceholder="搜索姓名或登录账号..."
            onReset={() => {
              setKeyword('');
              setStatusFilter('ALL');
              setSelectedDeptId(null);
              setPageNo(1);
            }}
          >
            <Select
              value={statusFilter}
              onValueChange={(v) => {
                setStatusFilter(v as 'ALL' | '0' | '1');
                setPageNo(1);
              }}
            >
              <SelectTrigger className="h-8 w-32 text-xs">
                <SelectValue placeholder="账号状态" />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="ALL">全部状态</SelectItem>
                <SelectItem value="0">启用</SelectItem>
                <SelectItem value="1">已冻结</SelectItem>
              </SelectContent>
            </Select>
          </FilterBar>

          <DataTable
            data={usersPage?.list ?? []}
            columns={columns}
            total={usersPage?.total}
            pageNo={pageNo}
            pageSize={pageSize}
            onPageChange={setPageNo}
            onPageSizeChange={(size) => {
              setPageSize(size);
              setPageNo(1);
            }}
            loading={isLoading}
            getRowId={(r) => r.id}
          />
        </div>
      </div>

      {/* 新建 / 编辑员工弹窗 */}
      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
        <DialogContent className="max-w-lg p-0">
          <DialogHeader>
            <DialogTitle>{editing ? '编辑员工资料' : '新建员工'}</DialogTitle>
            <DialogDescription>
              {editing
                ? '如邮箱或手机当前为带 * 号的脱敏串且未调整，将保持原值不覆盖。'
                : '密码留空时由系统自动生成随机初始密码并在创建后展示一次。'}
            </DialogDescription>
          </DialogHeader>

          <form onSubmit={form.handleSubmit(onSubmit)} className="space-y-4 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1.5">
                <Label htmlFor="u-username">登录账号 *</Label>
                <Input
                  id="u-username"
                  disabled={Boolean(editing)}
                  placeholder="例如：alice"
                  {...form.register('username')}
                />
                {form.formState.errors.username && (
                  <p className="text-xs text-danger">
                    {form.formState.errors.username.message}
                  </p>
                )}
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="u-nickname">员工姓名 *</Label>
                <Input id="u-nickname" placeholder="例如：Alice Chen" {...form.register('nickname')} />
                {form.formState.errors.nickname && (
                  <p className="text-xs text-danger">
                    {form.formState.errors.nickname.message}
                  </p>
                )}
              </div>
            </div>

            {!editing && (
              <div className="space-y-1.5">
                <Label htmlFor="u-password">初始密码（可选，6–72 字符）</Label>
                <Input
                  id="u-password"
                  type="password"
                  placeholder="留空则由系统自动生成"
                  {...form.register('password')}
                />
                {form.formState.errors.password && (
                  <p className="text-xs text-danger">
                    {form.formState.errors.password.message}
                  </p>
                )}
              </div>
            )}

            <div className="space-y-1.5">
              <Label>所属部门</Label>
              <Controller
                control={form.control}
                name="deptId"
                render={({ field }) => (
                  <TreeSelect
                    nodes={deptTree}
                    value={field.value}
                    onChange={field.onChange}
                    placeholder="请选择所属部门"
                  />
                )}
              />
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1.5">
                <Label htmlFor="u-email">工作邮箱</Label>
                <Input id="u-email" placeholder="alice@company.com" {...form.register('email')} />
                {form.formState.errors.email && (
                  <p className="text-xs text-danger">{form.formState.errors.email.message}</p>
                )}
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="u-mobile">手机号</Label>
                <Input id="u-mobile" placeholder="13800000000" {...form.register('mobile')} />
                {form.formState.errors.mobile && (
                  <p className="text-xs text-danger">{form.formState.errors.mobile.message}</p>
                )}
              </div>
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1.5">
                <Label htmlFor="u-start">个人上班时间</Label>
                <Input id="u-start" type="time" {...form.register('workStartTime')} />
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="u-end">个人下班时间</Label>
                <Input id="u-end" type="time" {...form.register('workEndTime')} />
                {form.formState.errors.workEndTime && (
                  <p className="text-xs text-danger">
                    {form.formState.errors.workEndTime.message}
                  </p>
                )}
              </div>
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="u-remark">备注</Label>
              <Textarea id="u-remark" rows={2} {...form.register('remark')} />
            </div>

            <DialogFooter className="-mx-5 -mb-4 mt-4">
              <Button type="button" variant="outline" onClick={() => setDialogOpen(false)}>
                取消
              </Button>
              <Button
                type="submit"
                disabled={createMutation.isPending || updateMutation.isPending}
              >
                {createMutation.isPending || updateMutation.isPending ? '保存中...' : '保存'}
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      {/* 一次性随机初始密码弹窗 */}
      <Dialog
        open={Boolean(generatedPasswordModal)}
        onOpenChange={(open) => !open && setGeneratedPasswordModal(null)}
      >
        <DialogContent className="max-w-md p-0">
          <DialogHeader>
            <DialogTitle className="flex items-center gap-2">
              <KeyRound className="h-4 w-4 text-primary-text" />
              员工已创建 · 请保存一次性初始密码
            </DialogTitle>
            <DialogDescription>
              系统已为账号「{generatedPasswordModal?.username}」生成随机初始密码，关闭后将不再展示明文。
            </DialogDescription>
          </DialogHeader>
          <div className="px-5 py-4">
            <div className="flex items-center justify-between gap-2 rounded-xl border border-border bg-surface-subtle px-4 py-3">
              <code className="font-mono text-base font-semibold text-foreground select-all">
                {generatedPasswordModal?.password}
              </code>
              <Button
                variant="outline"
                size="sm"
                onClick={() => {
                  if (generatedPasswordModal?.password) {
                    void navigator.clipboard.writeText(generatedPasswordModal.password);
                    toast.success('初始密码已复制到剪贴板');
                  }
                }}
              >
                <Copy className="h-3.5 w-3.5" />
                复制
              </Button>
            </div>
          </div>
          <DialogFooter>
            <Button onClick={() => setGeneratedPasswordModal(null)}>我已保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 分配角色弹窗 */}
      <Dialog
        open={Boolean(roleDialogUser)}
        onOpenChange={(open) => !open && setRoleDialogUser(null)}
      >
        <DialogContent className="max-w-md p-0">
          <DialogHeader>
            <DialogTitle>分配员工角色 · {roleDialogUser?.nickname}</DialogTitle>
            <DialogDescription>
              仅老板（BOSS）可调整员工角色授权；多角色的功能权限与数据范围将叠加生效。
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-2 px-5 py-4">
            {(allRolesPage?.list ?? []).map((role) => {
              const checked = selectedRoleIds.includes(role.id);
              return (
                <label
                  key={role.id}
                  className="flex items-start gap-3 rounded-xl border border-border p-3 transition-colors hover:bg-surface-subtle cursor-pointer"
                >
                  <Checkbox
                    checked={checked}
                    onCheckedChange={(val) => {
                      setSelectedRoleIds((prev) =>
                        val
                          ? [...prev, role.id]
                          : prev.filter((id) => id !== role.id),
                      );
                    }}
                    className="mt-0.5"
                  />
                  <div className="min-w-0 flex-1">
                    <div className="flex items-center gap-2">
                      <span className="text-sm font-medium text-foreground">{role.name}</span>
                      <span className="font-mono text-[11px] text-foreground-subtle">
                        {role.code}
                      </span>
                    </div>
                    {role.remark && (
                      <p className="mt-0.5 text-xs text-foreground-muted">{role.remark}</p>
                    )}
                  </div>
                </label>
              );
            })}
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setRoleDialogUser(null)}>
              取消
            </Button>
            <Button
              disabled={assignRoleMutation.isPending}
              onClick={() => assignRoleMutation.mutate()}
            >
              {assignRoleMutation.isPending ? '保存中...' : '确认授权'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={Boolean(revokingUser)}
        onOpenChange={(open) => !open && setRevokingUser(null)}
        title="强制员工下线"
        description={`确定要立即吊销「${revokingUser?.nickname}」的全部登录令牌吗？对方需重新登录。`}
        confirmLabel="强制下线"
        destructive
        loading={revokeMutation.isPending}
        onConfirm={() => {
          if (revokingUser) revokeMutation.mutate(revokingUser.id);
        }}
      />

      <ConfirmDialog
        open={Boolean(deleting)}
        onOpenChange={(open) => !open && setDeleting(null)}
        title="确认删除员工"
        description={`确定要删除员工「${deleting?.nickname}（@${deleting?.username}）」吗？`}
        confirmLabel="确认删除"
        destructive
        loading={deleteMutation.isPending}
        onConfirm={() => {
          if (deleting) deleteMutation.mutate(deleting.id);
        }}
      />

      <UserHandoverDialog
        user={handoverTarget}
        onOpenChange={(open) => {
          if (!open) setHandoverTarget(null);
        }}
        onHandoverCompleted={invalidateUsers}
      />
    </div>
  );
}
