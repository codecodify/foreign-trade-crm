import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ChevronDown, ChevronRight, Pencil, Plus, Trash2 } from 'lucide-react';
import { useMemo, useState } from 'react';
import { Controller, useForm } from 'react-hook-form';
import { toast } from 'sonner';
import { z } from 'zod';
import { ConfirmDialog } from '@/components/common/ConfirmDialog';
import { EmptyState } from '@/components/common/EmptyState';
import { PageHeader } from '@/components/common/PageHeader';
import { StatusBadge, type StatusTone } from '@/components/common/StatusBadge';
import { TreeSelect } from '@/components/common/TreeSelect';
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
import { useAuthStore } from '@/core/auth/auth-store';
import { hasBossPermission } from '@/core/auth/permission';
import { buildTree, type TreeNode } from '@/core/utils/tree';
import { systemApi } from './api';
import type { MenuItem } from './types';

const PERM_REGEX = /^[a-z][a-z0-9-]*:[a-z][a-z0-9-]*:[a-z][a-z0-9-]*$/;

const menuSchema = z
  .object({
    parentId: z.string(),
    name: z.string().trim().min(1, '请输入菜单名称').max(64),
    type: z.coerce.number().int().min(1).max(3),
    perms: z.string().max(128).optional().or(z.literal('')),
    path: z.string().max(255).optional().or(z.literal('')),
    icon: z.string().max(64).optional().or(z.literal('')),
    sort: z.coerce.number().int().min(0).max(99999),
    status: z.coerce.number().int(),
  })
  .superRefine((vals, ctx) => {
    const perms = vals.perms?.trim() ?? '';
    if (vals.type !== 1 && perms.length > 0 && !PERM_REGEX.test(perms)) {
      ctx.addIssue({
        code: z.ZodIssueCode.custom,
        path: ['perms'],
        message: '权限串格式须为 模块:资源:动作，例如 customer:customer:query',
      });
    }
  });

type MenuFormValues = z.infer<typeof menuSchema>;

const TYPE_META: Record<number, { label: string; tone: StatusTone }> = {
  1: { label: '目录', tone: 'info' },
  2: { label: '菜单', tone: 'primary' },
  3: { label: '按钮', tone: 'default' },
};

export function MenuPage() {
  const queryClient = useQueryClient();
  const userInfo = useAuthStore((s) => s.userInfo);
  const roles = userInfo?.roleCodes;
  const perms = userInfo?.permissions;

  const canCreate = hasBossPermission(roles, perms, 'system:menu:create');
  const canUpdate = hasBossPermission(roles, perms, 'system:menu:update');
  const canDelete = hasBossPermission(roles, perms, 'system:menu:delete');

  const [expandedIds, setExpandedIds] = useState<Set<string>>(new Set());
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<MenuItem | null>(null);
  const [deleting, setDeleting] = useState<MenuItem | null>(null);

  const { data: menus = [], isLoading } = useQuery({
    queryKey: ['system', 'menu', 'list'],
    queryFn: () => systemApi.listMenus(),
  });

  const menuTree = useMemo(() => buildTree(menus, '0'), [menus]);
  const nonButtonTree = useMemo(
    () => buildTree(menus.filter((m) => m.type !== 3), '0'),
    [menus],
  );

  const form = useForm<MenuFormValues>({
    resolver: zodResolver(menuSchema),
    defaultValues: {
      parentId: '0',
      name: '',
      type: 2,
      perms: '',
      path: '',
      icon: '',
      sort: 0,
      status: 0,
    },
  });

  const invalidateMenus = () => {
    void queryClient.invalidateQueries({ queryKey: ['system', 'menu'] });
  };

  const createMutation = useMutation({
    mutationFn: (vals: MenuFormValues) =>
      systemApi.createMenu({
        parentId: vals.parentId || '0',
        name: vals.name,
        type: vals.type,
        perms: vals.type === 1 ? undefined : vals.perms?.trim() || undefined,
        path: vals.path?.trim() || undefined,
        icon: vals.icon?.trim() || undefined,
        sort: vals.sort,
        status: vals.status,
      }),
    onSuccess: () => {
      toast.success('菜单已创建');
      setDialogOpen(false);
      invalidateMenus();
    },
  });

  const updateMutation = useMutation({
    mutationFn: (vals: MenuFormValues) =>
      systemApi.updateMenu({
        id: editing!.id,
        parentId: vals.parentId || '0',
        name: vals.name,
        type: vals.type,
        perms: vals.type === 1 ? undefined : vals.perms?.trim() || undefined,
        path: vals.path?.trim() || undefined,
        icon: vals.icon?.trim() || undefined,
        sort: vals.sort,
        status: vals.status,
      }),
    onSuccess: () => {
      toast.success('菜单已更新');
      setDialogOpen(false);
      setEditing(null);
      invalidateMenus();
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => systemApi.deleteMenu(id),
    onSuccess: () => {
      toast.success('菜单已删除');
      setDeleting(null);
      invalidateMenus();
    },
  });

  const openCreate = (parentId = '0', defaultType = 2) => {
    setEditing(null);
    form.reset({
      parentId,
      name: '',
      type: defaultType,
      perms: '',
      path: '',
      icon: '',
      sort: 0,
      status: 0,
    });
    setDialogOpen(true);
  };

  const openEdit = (item: MenuItem) => {
    setEditing(item);
    form.reset({
      parentId: item.parentId,
      name: item.name,
      type: item.type,
      perms: item.perms ?? '',
      path: '',
      icon: '',
      sort: item.sort,
      status: item.status,
    });
    setDialogOpen(true);
  };

  const toggleExpand = (id: string) => {
    setExpandedIds((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  };

  const renderRows = (nodes: TreeNode<MenuItem>[], depth = 0): React.ReactNode[] => {
    const rows: React.ReactNode[] = [];
    for (const node of nodes) {
      const hasChildren = node.children.length > 0;
      const expanded = expandedIds.has(node.id);
      const typeMeta = TYPE_META[node.type] ?? { label: '菜单', tone: 'default' as StatusTone };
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
                >
                  {expanded ? (
                    <ChevronDown className="h-3.5 w-3.5" />
                  ) : (
                    <ChevronRight className="h-3.5 w-3.5" />
                  )}
                </button>
              ) : (
                <span className="inline-block w-4.5" />
              )}
              <span className="font-medium text-foreground">{node.name}</span>
            </div>
          </TableCell>
          <TableCell>
            <StatusBadge label={typeMeta.label} tone={typeMeta.tone} withDot={false} />
          </TableCell>
          <TableCell>
            {node.perms ? (
              <code className="rounded bg-surface-subtle px-1.5 py-0.5 font-mono text-xs text-foreground-muted">
                {node.perms}
              </code>
            ) : (
              <span className="text-foreground-subtle">—</span>
            )}
          </TableCell>
          <TableCell className="tabular-nums text-foreground-muted">{node.sort}</TableCell>
          <TableCell>
            <StatusBadge
              label={node.status === 0 ? '启用' : '停用'}
              tone={node.status === 0 ? 'success' : 'default'}
            />
          </TableCell>
          <TableCell className="text-right">
            <div className="inline-flex items-center gap-1">
              {canCreate && node.type !== 3 && (
                <Button
                  variant="ghost"
                  size="sm"
                  onClick={() => openCreate(node.id, node.type === 1 ? 2 : 3)}
                >
                  <Plus className="h-3.5 w-3.5" />
                  新增子项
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
                  size="iconSm"
                  onClick={() => setDeleting(node)}
                  className="text-danger hover:text-danger"
                >
                  <Trash2 className="h-3.5 w-3.5" />
                </Button>
              )}
            </div>
          </TableCell>
        </TableRow>,
      );

      if (hasChildren && expanded) {
        rows.push(...renderRows(node.children, depth + 1));
      }
    }
    return rows;
  };

  const watchType = form.watch('type');

  return (
    <div className="space-y-4">
      <PageHeader
        title="菜单管理"
        description="查看与维护系统目录、菜单及按钮权限标识（仅 BOSS 可做增删改）"
        actions={
          <>
            <Button
              variant="outline"
              size="sm"
              onClick={() => setExpandedIds(new Set(menus.map((m) => m.id)))}
            >
              全部展开
            </Button>
            <Button
              variant="outline"
              size="sm"
              onClick={() => setExpandedIds(new Set())}
            >
              全部收起
            </Button>
            {canCreate && (
              <Button onClick={() => openCreate('0', 1)}>
                <Plus className="h-4 w-4" />
                新建菜单
              </Button>
            )}
          </>
        }
      />

      <div className="rounded-xl border border-border bg-surface overflow-hidden">
        {isLoading ? (
          <div className="space-y-2.5 p-4">
            {Array.from({ length: 6 }).map((_, i) => (
              <Skeleton key={i} className="h-10 w-full" />
            ))}
          </div>
        ) : menuTree.length === 0 ? (
          <EmptyState title="暂无菜单配置" className="border-none py-12" />
        ) : (
          <Table>
            <TableHeader>
              <TableRow className="hover:bg-transparent">
                <TableHead>菜单名称</TableHead>
                <TableHead>类型</TableHead>
                <TableHead>权限标识 (perms)</TableHead>
                <TableHead>排序</TableHead>
                <TableHead>状态</TableHead>
                <TableHead className="text-right">操作</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>{renderRows(menuTree)}</TableBody>
          </Table>
        )}
      </div>

      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
        <DialogContent className="max-w-md p-0">
          <DialogHeader>
            <DialogTitle>{editing ? '编辑菜单' : '新建菜单'}</DialogTitle>
            <DialogDescription>
              按钮级权限（type = 3）不可作为父级菜单；目录类型不填写权限串。
            </DialogDescription>
          </DialogHeader>
          <form
            onSubmit={form.handleSubmit((vals) =>
              editing ? updateMutation.mutate(vals) : createMutation.mutate(vals),
            )}
            className="space-y-4 px-5 py-4"
          >
            <div className="space-y-1.5">
              <Label>上级菜单</Label>
              <Controller
                control={form.control}
                name="parentId"
                render={({ field }) => (
                  <TreeSelect
                    nodes={nonButtonTree}
                    value={field.value}
                    onChange={(v) => field.onChange(v ?? '0')}
                    clearable={false}
                    includeRootOption={{ id: '0', label: '根目录 (0)' }}
                  />
                )}
              />
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1.5">
                <Label>类型</Label>
                <Controller
                  control={form.control}
                  name="type"
                  render={({ field }) => (
                    <Select
                      value={String(field.value)}
                      onValueChange={(v) => field.onChange(Number(v))}
                    >
                      <SelectTrigger>
                        <SelectValue />
                      </SelectTrigger>
                      <SelectContent>
                        <SelectItem value="1">1 · 目录</SelectItem>
                        <SelectItem value="2">2 · 菜单</SelectItem>
                        <SelectItem value="3">3 · 按钮</SelectItem>
                      </SelectContent>
                    </Select>
                  )}
                />
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="m-name">名称 *</Label>
                <Input id="m-name" placeholder="例如：导出客户" {...form.register('name')} />
                {form.formState.errors.name && (
                  <p className="text-xs text-danger">{form.formState.errors.name.message}</p>
                )}
              </div>
            </div>

            {watchType !== 1 && (
              <div className="space-y-1.5">
                <Label htmlFor="m-perms">权限标识（perms）</Label>
                <Input
                  id="m-perms"
                  placeholder="例如：customer:customer:export"
                  {...form.register('perms')}
                />
                {form.formState.errors.perms && (
                  <p className="text-xs text-danger">{form.formState.errors.perms.message}</p>
                )}
              </div>
            )}

            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1.5">
                <Label htmlFor="m-sort">排序</Label>
                <Input id="m-sort" type="number" {...form.register('sort')} />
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
                保存
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={Boolean(deleting)}
        onOpenChange={(open) => !open && setDeleting(null)}
        title="确认删除菜单"
        description={`确定要删除菜单「${deleting?.name}」吗？存在子菜单或历史角色授权引用时请谨慎操作。`}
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
