import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  ChevronDown,
  ChevronRight,
  FolderKanban,
  Pencil,
  Plus,
  Trash2,
} from 'lucide-react';
import { useMemo, useState } from 'react';
import { Controller, useForm } from 'react-hook-form';
import { toast } from 'sonner';
import { z } from 'zod';
import { ConfirmDialog } from '@/components/common/ConfirmDialog';
import { EmptyState } from '@/components/common/EmptyState';
import { FilterBar } from '@/components/common/FilterBar';
import { PageHeader } from '@/components/common/PageHeader';
import { StatusBadge } from '@/components/common/StatusBadge';
import { TreeSelect } from '@/components/common/TreeSelect';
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
import { Skeleton } from '@/components/ui/skeleton';
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table';
import {
  sharedLookupKeys,
  useSimpleDeptTree,
  useSimpleUserList,
} from '@/core/api/lookups';
import { buildPatchPayload } from '@/core/api/patch';
import { useAuthStore } from '@/core/auth/auth-store';
import { hasPermission } from '@/core/auth/permission';
import { formatDateTime } from '@/core/utils/format';
import { buildTree, type TreeNode } from '@/core/utils/tree';
import { systemApi } from './api';
import type { DeptItem } from './types';

const deptSchema = z.object({
  name: z.string().trim().min(1, '请输入部门名称').max(64, '名称最多 64 个字符'),
  parentId: z.string().min(1, '请选择上级部门'),
  leaderUserId: z.string().nullable(),
  sort: z.coerce.number().int().min(0, '排序不能为负数').max(99999),
  status: z.coerce.number().int(),
});

type DeptFormValues = z.infer<typeof deptSchema>;

export function DeptPage() {
  const queryClient = useQueryClient();
  const perms = useAuthStore((s) => s.userInfo?.permissions);
  const canCreate = hasPermission(perms, 'system:dept:create');
  const canUpdate = hasPermission(perms, 'system:dept:update');
  const canDelete = hasPermission(perms, 'system:dept:delete');

  const [nameFilter, setNameFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState<'ALL' | '0' | '1'>('ALL');
  const [expandedIds, setExpandedIds] = useState<Set<string>>(new Set(['100']));

  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<DeptItem | null>(null);
  const [deleting, setDeleting] = useState<DeptItem | null>(null);

  const { data: depts = [], isLoading } = useQuery({
    queryKey: ['system', 'dept', 'list', nameFilter, statusFilter],
    queryFn: () =>
      systemApi.listDepts({
        name: nameFilter.trim() || undefined,
        status: statusFilter === 'ALL' ? undefined : Number(statusFilter),
      }),
  });

  const { data: deptTreeOptions = [] } = useSimpleDeptTree();
  const { data: simpleUsers = [] } = useSimpleUserList();

  const userNameMap = useMemo(
    () => new Map(simpleUsers.map((u) => [u.id, u.nickname])),
    [simpleUsers],
  );

  const treeRows = useMemo(() => buildTree(depts, '0'), [depts]);

  const form = useForm<DeptFormValues>({
    resolver: zodResolver(deptSchema),
    defaultValues: {
      name: '',
      parentId: '100',
      leaderUserId: null,
      sort: 0,
      status: 0,
    },
  });

  const refreshDepts = () => {
    void queryClient.invalidateQueries({ queryKey: ['system', 'dept'] });
    void queryClient.invalidateQueries({ queryKey: sharedLookupKeys.deptTree });
  };

  const createMutation = useMutation({
    mutationFn: (vals: DeptFormValues) =>
      systemApi.createDept({
        name: vals.name,
        parentId: vals.parentId,
        leaderUserId: vals.leaderUserId || undefined,
        sort: vals.sort,
        status: vals.status,
      }),
    onSuccess: () => {
      toast.success('部门创建成功');
      setDialogOpen(false);
      refreshDepts();
    },
  });

  const updateMutation = useMutation({
    mutationFn: (payload: Record<string, unknown> & { id: string }) =>
      systemApi.updateDept(payload),
    onSuccess: (res) => {
      toast.success(res.success ? '部门信息已更新' : '未检测到字段变更');
      setDialogOpen(false);
      setEditing(null);
      refreshDepts();
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => systemApi.deleteDept(id),
    onSuccess: () => {
      toast.success('部门已删除');
      setDeleting(null);
      refreshDepts();
    },
  });

  const openCreate = (parentId = '100') => {
    setEditing(null);
    form.reset({
      name: '',
      parentId,
      leaderUserId: null,
      sort: 0,
      status: 0,
    });
    setDialogOpen(true);
  };

  const openEdit = (dept: DeptItem) => {
    setEditing(dept);
    form.reset({
      name: dept.name,
      parentId: dept.parentId,
      leaderUserId: dept.leaderUserId,
      sort: dept.sort,
      status: dept.status,
    });
    setDialogOpen(true);
  };

  const onSubmit = (values: DeptFormValues) => {
    if (!editing) {
      createMutation.mutate(values);
      return;
    }
    const initial: DeptFormValues = {
      name: editing.name,
      parentId: editing.parentId,
      leaderUserId: editing.leaderUserId,
      sort: editing.sort,
      status: editing.status,
    };
    const payload = buildPatchPayload(editing.id, initial, values, {
      nullableFields: ['leaderUserId'],
      omitFields: ['parentId'],
    });
    if (Object.keys(payload).length <= 1) {
      toast.info('未修改任何字段');
      setDialogOpen(false);
      return;
    }
    updateMutation.mutate(payload);
  };

  const toggleExpand = (id: string) => {
    setExpandedIds((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  };

  const expandAll = () => {
    setExpandedIds(new Set(depts.map((d) => d.id)));
  };

  const collapseAll = () => {
    setExpandedIds(new Set());
  };

  const renderRows = (nodes: TreeNode<DeptItem>[], depth = 0): React.ReactNode[] => {
    const rows: React.ReactNode[] = [];
    for (const node of nodes) {
      const hasChildren = node.children.length > 0;
      const isExpanded = expandedIds.has(node.id) || Boolean(nameFilter.trim());
      rows.push(
        <TableRow key={node.id}>
          <TableCell>
            <div
              className="flex items-center gap-1.5"
              style={{ paddingLeft: `${depth * 20}px` }}
            >
              {hasChildren ? (
                <button
                  type="button"
                  onClick={() => toggleExpand(node.id)}
                  className="rounded p-0.5 text-foreground-subtle hover:bg-surface-hover hover:text-foreground cursor-pointer"
                  aria-label={isExpanded ? '收起' : '展开'}
                >
                  {isExpanded ? (
                    <ChevronDown className="h-3.5 w-3.5" />
                  ) : (
                    <ChevronRight className="h-3.5 w-3.5" />
                  )}
                </button>
              ) : (
                <span className="inline-block w-4.5" />
              )}
              <FolderKanban className="h-3.5 w-3.5 text-primary-text shrink-0" />
              <span className="font-medium text-foreground">{node.name}</span>
              {node.parentId === '0' && (
                <StatusBadge label="根部门" tone="primary" withDot={false} />
              )}
            </div>
          </TableCell>
          <TableCell className="text-foreground-muted">
            {node.leaderUserId ? userNameMap.get(node.leaderUserId) ?? `#${node.leaderUserId}` : '—'}
          </TableCell>
          <TableCell className="tabular-nums text-foreground-muted">{node.sort}</TableCell>
          <TableCell>
            <StatusBadge
              label={node.status === 0 ? '启用' : '停用'}
              tone={node.status === 0 ? 'success' : 'default'}
            />
          </TableCell>
          <TableCell className="tabular-nums text-xs text-foreground-muted">
            {formatDateTime(node.createTime)}
          </TableCell>
          <TableCell className="text-right">
            <div className="inline-flex items-center justify-end gap-1">
              {canCreate && (
                <Button
                  variant="ghost"
                  size="sm"
                  onClick={() => openCreate(node.id)}
                >
                  <Plus className="h-3.5 w-3.5" />
                  新增子部门
                </Button>
              )}
              {canUpdate && (
                <Button variant="ghost" size="sm" onClick={() => openEdit(node)}>
                  <Pencil className="h-3.5 w-3.5" />
                  编辑
                </Button>
              )}
              {canDelete && (
                <Button
                  variant="ghost"
                  size="sm"
                  disabled={node.parentId === '0'}
                  onClick={() => setDeleting(node)}
                  className="text-danger hover:text-danger"
                >
                  <Trash2 className="h-3.5 w-3.5" />
                  删除
                </Button>
              )}
            </div>
          </TableCell>
        </TableRow>,
      );

      if (hasChildren && isExpanded) {
        rows.push(...renderRows(node.children, depth + 1));
      }
    }
    return rows;
  };

  return (
    <div className="space-y-4">
      <PageHeader
        title="部门管理"
        description="维护企业组织架构树、部门负责人及启停状态，用于员工归属与部门数据权限边界"
        actions={
          <>
            <Button variant="outline" size="sm" onClick={expandAll}>
              全部展开
            </Button>
            <Button variant="outline" size="sm" onClick={collapseAll}>
              全部收起
            </Button>
            {canCreate && (
              <Button onClick={() => openCreate('100')}>
                <Plus className="h-4 w-4" />
                新建部门
              </Button>
            )}
          </>
        }
      />

      <FilterBar
        keyword={nameFilter}
        onKeywordChange={setNameFilter}
        keywordPlaceholder="搜索部门名称..."
        onReset={() => {
          setNameFilter('');
          setStatusFilter('ALL');
        }}
      >
        <Select
          value={statusFilter}
          onValueChange={(v) => setStatusFilter(v as 'ALL' | '0' | '1')}
        >
          <SelectTrigger className="h-8 w-32 text-xs">
            <SelectValue placeholder="部门状态" />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">全部状态</SelectItem>
            <SelectItem value="0">启用</SelectItem>
            <SelectItem value="1">停用</SelectItem>
          </SelectContent>
        </Select>
      </FilterBar>

      <div className="rounded-xl border border-border bg-surface overflow-hidden">
        {isLoading ? (
          <div className="space-y-2.5 p-4">
            {Array.from({ length: 5 }).map((_, i) => (
              <Skeleton key={i} className="h-10 w-full" />
            ))}
          </div>
        ) : treeRows.length === 0 ? (
          <EmptyState title="暂无匹配部门" className="border-none py-12" />
        ) : (
          <Table>
            <TableHeader>
              <TableRow className="hover:bg-transparent">
                <TableHead>部门名称</TableHead>
                <TableHead>负责人</TableHead>
                <TableHead>排序</TableHead>
                <TableHead>状态</TableHead>
                <TableHead>创建时间</TableHead>
                <TableHead className="text-right">操作</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>{renderRows(treeRows)}</TableBody>
          </Table>
        )}
      </div>

      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
        <DialogContent className="max-w-md p-0">
          <DialogHeader>
            <DialogTitle>{editing ? '编辑部门' : '新建部门'}</DialogTitle>
            <DialogDescription>
              {editing
                ? 'M1 阶段不支持调整上级部门；清空负责人将解除绑定。'
                : '选择上级部门并设置部门基本信息。'}
            </DialogDescription>
          </DialogHeader>

          <form onSubmit={form.handleSubmit(onSubmit)} className="space-y-4 px-5 py-4">
            <div className="space-y-1.5">
              <Label>上级部门</Label>
              <Controller
                control={form.control}
                name="parentId"
                render={({ field }) => (
                  <TreeSelect
                    nodes={deptTreeOptions}
                    value={field.value}
                    onChange={(v) => field.onChange(v ?? '0')}
                    clearable={false}
                    disabled={Boolean(editing)}
                    includeRootOption={{ id: '0', label: '顶级节点 (0)' }}
                  />
                )}
              />
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="dept-name">部门名称 *</Label>
              <Input id="dept-name" placeholder="例如：欧美外贸部" {...form.register('name')} />
              {form.formState.errors.name && (
                <p className="text-xs text-danger">{form.formState.errors.name.message}</p>
              )}
            </div>

            <div className="space-y-1.5">
              <Label>部门负责人</Label>
              <Controller
                control={form.control}
                name="leaderUserId"
                render={({ field }) => (
                  <UserSelect
                    value={field.value}
                    onChange={field.onChange}
                    placeholder="暂不指定负责人"
                  />
                )}
              />
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1.5">
                <Label htmlFor="dept-sort">排序权重</Label>
                <Input id="dept-sort" type="number" {...form.register('sort')} />
              </div>
              <div className="space-y-1.5">
                <Label>状态</Label>
                <Controller
                  control={form.control}
                  name="status"
                  render={({ field }) => (
                    <Select
                      value={String(field.value)}
                      onValueChange={(v) => field.onChange(Number(v))}
                    >
                      <SelectTrigger>
                        <SelectValue />
                      </SelectTrigger>
                      <SelectContent>
                        <SelectItem value="0">启用</SelectItem>
                        <SelectItem value="1">停用</SelectItem>
                      </SelectContent>
                    </Select>
                  )}
                />
              </div>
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

      <ConfirmDialog
        open={Boolean(deleting)}
        onOpenChange={(open) => !open && setDeleting(null)}
        title="确认删除部门"
        description={`确定要逻辑删除部门「${deleting?.name}」吗？若存在下级部门或员工引用将被系统拦截。`}
        confirmLabel="确认删除"
        destructive
        loading={deleteMutation.isPending}
        onConfirm={() => {
          if (deleting) {
            deleteMutation.mutate(deleting.id);
          }
        }}
      />
    </div>
  );
}
