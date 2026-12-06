import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ChevronDown, ChevronRight, FolderTree, Pencil, Plus, Trash2 } from 'lucide-react';
import { useState } from 'react';
import { Controller, useForm } from 'react-hook-form';
import { toast } from 'sonner';
import { z } from 'zod';
import { ConfirmDialog } from '@/components/common/ConfirmDialog';
import { EmptyState } from '@/components/common/EmptyState';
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
import { buildPatchPayload } from '@/core/api/patch';
import { useAuthStore } from '@/core/auth/auth-store';
import { hasPermission } from '@/core/auth/permission';
import { productApi } from './api';
import type { ProductCategoryTreeNode } from './types';

const categorySchema = z.object({
  parentId: z.string(),
  name: z.string().trim().min(1, '请输入分类名称').max(64),
  code: z.string().trim().min(1, '请输入分类编码').max(64),
  ownerUserId: z.string().nullable(),
  sort: z.coerce.number().int().min(0).max(99999),
  status: z.coerce.number().int(),
});

type CategoryFormValues = z.infer<typeof categorySchema>;

export function ProductCategoryPage() {
  const queryClient = useQueryClient();
  const perms = useAuthStore((s) => s.userInfo?.permissions);
  const canCreate = hasPermission(perms, 'product:category:create');
  const canUpdate = hasPermission(perms, 'product:category:update');
  const canDelete = hasPermission(perms, 'product:category:delete');

  const [statusFilter, setStatusFilter] = useState<'ALL' | '0' | '1'>('ALL');
  const [expandedIds, setExpandedIds] = useState<Set<string>>(new Set());
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<ProductCategoryTreeNode | null>(null);
  const [deleting, setDeleting] = useState<ProductCategoryTreeNode | null>(null);

  const { data: treeNodes = [], isLoading } = useQuery({
    queryKey: ['product', 'category', 'tree', statusFilter],
    queryFn: () =>
      productApi.getCategoryTree({
        status: statusFilter === 'ALL' ? undefined : Number(statusFilter),
      }),
  });

  const { data: allTreeNodes = [] } = useQuery({
    queryKey: ['product', 'category', 'tree', 'ALL'],
    queryFn: () => productApi.getCategoryTree(),
    enabled: dialogOpen,
  });

  const form = useForm<CategoryFormValues>({
    resolver: zodResolver(categorySchema),
    defaultValues: {
      parentId: '0',
      name: '',
      code: '',
      ownerUserId: null,
      sort: 0,
      status: 0,
    },
  });

  const invalidate = () => {
    void queryClient.invalidateQueries({ queryKey: ['product', 'category'] });
    void queryClient.invalidateQueries({ queryKey: ['product', 'catalog'] });
  };

  const createMutation = useMutation({
    mutationFn: (vals: CategoryFormValues) =>
      productApi.createCategory({
        parentId: vals.parentId || '0',
        name: vals.name,
        code: vals.code.trim().toUpperCase(),
        ownerUserId: vals.ownerUserId || undefined,
        sort: vals.sort,
        status: vals.status,
      }),
    onSuccess: () => {
      toast.success('产品分类创建成功');
      setDialogOpen(false);
      invalidate();
    },
  });

  const updateMutation = useMutation({
    mutationFn: (payload: Record<string, unknown> & { id: string }) =>
      productApi.updateCategory(payload),
    onSuccess: (res) => {
      toast.success(res.success ? '产品分类已更新' : '未检测到字段变更');
      setDialogOpen(false);
      setEditing(null);
      invalidate();
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => productApi.deleteCategory(id),
    onSuccess: () => {
      toast.success('产品分类已删除');
      setDeleting(null);
      invalidate();
    },
  });

  const openCreate = (parentId = '0') => {
    setEditing(null);
    form.reset({
      parentId,
      name: '',
      code: '',
      ownerUserId: null,
      sort: 0,
      status: 0,
    });
    setDialogOpen(true);
  };

  const openEdit = (node: ProductCategoryTreeNode) => {
    setEditing(node);
    form.reset({
      parentId: node.parentId,
      name: node.name,
      code: node.code,
      ownerUserId: node.ownerUserId,
      sort: node.sort,
      status: node.status,
    });
    setDialogOpen(true);
  };

  const onSubmit = (vals: CategoryFormValues) => {
    const normalized: CategoryFormValues = {
      ...vals,
      code: vals.code.trim().toUpperCase(),
    };
    if (!editing) {
      createMutation.mutate(normalized);
      return;
    }
    const initial: CategoryFormValues = {
      parentId: editing.parentId,
      name: editing.name,
      code: editing.code,
      ownerUserId: editing.ownerUserId,
      sort: editing.sort,
      status: editing.status,
    };
    const payload = buildPatchPayload(editing.id, initial, normalized, {
      nullableFields: ['ownerUserId'],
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

  const collectAllIds = (nodes: ProductCategoryTreeNode[]): string[] =>
    nodes.flatMap((n) => [n.id, ...collectAllIds(n.children)]);

  const renderRows = (nodes: ProductCategoryTreeNode[], depth = 0): React.ReactNode[] => {
    const rows: React.ReactNode[] = [];
    for (const node of nodes) {
      const hasChildren = node.children.length > 0;
      const expanded = expandedIds.has(node.id);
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
                  className="rounded p-0.5 text-foreground-subtle hover:bg-surface-hover cursor-pointer"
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
              <FolderTree className="h-3.5 w-3.5 text-primary-text shrink-0" />
              <span className="font-medium text-foreground">{node.name}</span>
            </div>
          </TableCell>
          <TableCell>
            <code className="rounded bg-surface-subtle px-1.5 py-0.5 font-mono text-xs text-foreground-muted">
              {node.code}
            </code>
          </TableCell>
          <TableCell className="text-foreground-muted text-xs">
            {node.ownerUserName || '未指定（沿用上级产品线）'}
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
              {canCreate && (
                <Button variant="ghost" size="sm" onClick={() => openCreate(node.id)}>
                  <Plus className="h-3.5 w-3.5" />
                  新增子分类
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
                  className="text-danger hover:text-danger"
                  onClick={() => setDeleting(node)}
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

  return (
    <div className="space-y-4">
      <PageHeader
        title="产品分类"
        description="维护多级产品线分类树及产品线默认负责人（询盘接入后将按产品线回溯分配给对应产品负责人）"
        actions={
          <>
            <Select
              value={statusFilter}
              onValueChange={(v) => setStatusFilter(v as 'ALL' | '0' | '1')}
            >
              <SelectTrigger className="h-9 w-28 text-xs">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="ALL">全部状态</SelectItem>
                <SelectItem value="0">启用</SelectItem>
                <SelectItem value="1">停用</SelectItem>
              </SelectContent>
            </Select>
            <Button
              variant="outline"
              size="sm"
              onClick={() => setExpandedIds(new Set(collectAllIds(treeNodes)))}
            >
              全部展开
            </Button>
            <Button variant="outline" size="sm" onClick={() => setExpandedIds(new Set())}>
              全部收起
            </Button>
            {canCreate && (
              <Button onClick={() => openCreate('0')}>
                <Plus className="h-4 w-4" />
                新建一级分类
              </Button>
            )}
          </>
        }
      />

      <div className="rounded-xl border border-border bg-surface overflow-hidden">
        {isLoading ? (
          <div className="space-y-2.5 p-4">
            {Array.from({ length: 5 }).map((_, i) => (
              <Skeleton key={i} className="h-10 w-full" />
            ))}
          </div>
        ) : treeNodes.length === 0 ? (
          <EmptyState
            title="暂无产品分类"
            description="先建立外贸产品线分类（如光伏组件、逆变器），便于后续产品归档与询盘自动分配。"
            action={
              canCreate && (
                <Button size="sm" onClick={() => openCreate('0')}>
                  <Plus className="h-3.5 w-3.5" />
                  新建首个分类
                </Button>
              )
            }
            className="border-none py-12"
          />
        ) : (
          <Table>
            <TableHeader>
              <TableRow className="hover:bg-transparent">
                <TableHead>分类名称</TableHead>
                <TableHead>分类编码</TableHead>
                <TableHead>产品线默认负责人</TableHead>
                <TableHead>排序</TableHead>
                <TableHead>状态</TableHead>
                <TableHead className="text-right">操作</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>{renderRows(treeNodes)}</TableBody>
          </Table>
        )}
      </div>

      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
        <DialogContent className="max-w-md p-0">
          <DialogHeader>
            <DialogTitle>{editing ? '编辑产品分类' : '新建产品分类'}</DialogTitle>
            <DialogDescription>
              分类编码全公司唯一（建议大写英文与连字符）；产品线负责人用于询盘自动路由。
            </DialogDescription>
          </DialogHeader>

          <form onSubmit={form.handleSubmit(onSubmit)} className="space-y-4 px-5 py-4">
            <div className="space-y-1.5">
              <Label>上级分类</Label>
              <Controller
                control={form.control}
                name="parentId"
                render={({ field }) => (
                  <TreeSelect
                    nodes={allTreeNodes}
                    value={field.value}
                    onChange={(v) => field.onChange(v ?? '0')}
                    clearable={false}
                    includeRootOption={{ id: '0', label: '顶级分类 (0)' }}
                  />
                )}
              />
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1.5">
                <Label htmlFor="pc-name">分类名称 *</Label>
                <Input id="pc-name" placeholder="例如：光伏组件" {...form.register('name')} />
                {form.formState.errors.name && (
                  <p className="text-xs text-danger">{form.formState.errors.name.message}</p>
                )}
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="pc-code">分类编码 *</Label>
                <Input
                  id="pc-code"
                  placeholder="SOLAR-PANEL"
                  className="font-mono uppercase"
                  {...form.register('code')}
                />
                {form.formState.errors.code && (
                  <p className="text-xs text-danger">{form.formState.errors.code.message}</p>
                )}
              </div>
            </div>

            <div className="space-y-1.5">
              <Label>产品线默认负责人</Label>
              <Controller
                control={form.control}
                name="ownerUserId"
                render={({ field }) => (
                  <UserSelect
                    value={field.value}
                    onChange={field.onChange}
                    placeholder="不指定（回溯父分类）"
                  />
                )}
              />
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1.5">
                <Label htmlFor="pc-sort">排序</Label>
                <Input id="pc-sort" type="number" {...form.register('sort')} />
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
        title="确认删除产品分类"
        description={`确定要删除分类「${deleting?.name}」吗？若存在子分类或产品引用将被系统拦截。`}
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
