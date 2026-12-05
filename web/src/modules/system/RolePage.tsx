import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { ColumnDef } from '@tanstack/react-table';
import { Database, KeyRound, Pencil, Plus, Trash2 } from 'lucide-react';
import { useMemo, useState } from 'react';
import { Controller, useForm } from 'react-hook-form';
import { toast } from 'sonner';
import { z } from 'zod';
import { ConfirmDialog } from '@/components/common/ConfirmDialog';
import { DataTable } from '@/components/common/DataTable';
import { DetailDrawer } from '@/components/common/DetailDrawer';
import { FilterBar } from '@/components/common/FilterBar';
import { PageHeader } from '@/components/common/PageHeader';
import { StatusBadge, type StatusTone } from '@/components/common/StatusBadge';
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
import { ScrollArea } from '@/components/ui/scroll-area';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Textarea } from '@/components/ui/textarea';
import { useSimpleDeptTree, type SimpleDeptTreeNode } from '@/core/api/lookups';
import { useAuthStore } from '@/core/auth/auth-store';
import { hasBossPermission } from '@/core/auth/permission';
import { buildTree, collectDescendantIds, flattenTree, type TreeNode } from '@/core/utils/tree';
import { systemApi } from './api';
import type { MenuItem, RoleItem } from './types';

const DATA_SCOPE_META: Record<number, { label: string; tone: StatusTone }> = {
  1: { label: '全部数据', tone: 'primary' },
  2: { label: '自定义部门', tone: 'info' },
  3: { label: '本部门数据', tone: 'default' },
  4: { label: '本部门及以下', tone: 'warning' },
  5: { label: '仅本人数据', tone: 'default' },
};

const roleSchema = z.object({
  code: z.string().trim().min(1, '请输入角色编码').max(64),
  name: z.string().trim().min(1, '请输入角色名称').max(64),
  sort: z.coerce.number().int().min(0).max(99999),
  status: z.coerce.number().int(),
  remark: z.string().max(500).optional().or(z.literal('')),
});

type RoleFormValues = z.infer<typeof roleSchema>;

export function RolePage() {
  const queryClient = useQueryClient();
  const userInfo = useAuthStore((s) => s.userInfo);
  const perms = userInfo?.permissions;
  const roles = userInfo?.roleCodes;

  const canCreate = hasBossPermission(roles, perms, 'system:role:create');
  const canUpdate = hasBossPermission(roles, perms, 'system:role:update');
  const canDelete = hasBossPermission(roles, perms, 'system:role:delete');
  const canAssignMenu = hasBossPermission(roles, perms, 'system:role:assign-menu');

  const [pageNo, setPageNo] = useState(1);
  const [pageSize, setPageSize] = useState(10);
  const [keyword, setKeyword] = useState('');
  const [statusFilter, setStatusFilter] = useState<'ALL' | '0' | '1'>('ALL');

  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<RoleItem | null>(null);
  const [deleting, setDeleting] = useState<RoleItem | null>(null);

  // 菜单授权抽屉
  const [menuRole, setMenuRole] = useState<RoleItem | null>(null);
  const [expectedMenuIds, setExpectedMenuIds] = useState<string[]>([]);
  const [selectedMenuIds, setSelectedMenuIds] = useState<string[]>([]);

  // 数据权限弹窗
  const [scopeRole, setScopeRole] = useState<RoleItem | null>(null);
  const [scopeValue, setScopeValue] = useState<number>(5);
  const [scopeDeptIds, setScopeDeptIds] = useState<string[]>([]);

  const { data: rolePage, isLoading } = useQuery({
    queryKey: ['system', 'role', 'page', pageNo, pageSize, keyword, statusFilter],
    queryFn: () =>
      systemApi.pageRoles({
        pageNo,
        pageSize,
        keyword: keyword.trim() || undefined,
        status: statusFilter === 'ALL' ? undefined : Number(statusFilter),
      }),
  });

  const { data: menuList = [] } = useQuery({
    queryKey: ['system', 'menu', 'list'],
    queryFn: () => systemApi.listMenus(),
    enabled: canAssignMenu,
  });

  const { data: deptTree = [] } = useSimpleDeptTree(Boolean(scopeRole));
  const flatDepts = useMemo(() => flattenTree<SimpleDeptTreeNode>(deptTree), [deptTree]);
  const menuTree = useMemo(() => buildTree(menuList, '0'), [menuList]);

  const form = useForm<RoleFormValues>({
    resolver: zodResolver(roleSchema),
    defaultValues: { code: '', name: '', sort: 0, status: 0, remark: '' },
  });

  const refreshRoles = () => {
    void queryClient.invalidateQueries({ queryKey: ['system', 'role'] });
  };

  const createMutation = useMutation({
    mutationFn: (vals: RoleFormValues) =>
      systemApi.createRole({
        code: vals.code,
        name: vals.name,
        sort: vals.sort,
        remark: vals.remark?.trim() || undefined,
      }),
    onSuccess: () => {
      toast.success('角色创建成功');
      setDialogOpen(false);
      refreshRoles();
    },
  });

  const updateMutation = useMutation({
    mutationFn: (vals: RoleFormValues) =>
      systemApi.updateRole({
        id: editing!.id,
        name: vals.name,
        sort: vals.sort,
        status: vals.status,
        remark: vals.remark?.trim() || undefined,
      }),
    onSuccess: () => {
      toast.success('角色信息已更新');
      setDialogOpen(false);
      setEditing(null);
      refreshRoles();
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => systemApi.deleteRole(id),
    onSuccess: () => {
      toast.success('角色已删除');
      setDeleting(null);
      refreshRoles();
    },
  });

  const assignMenuMutation = useMutation({
    mutationFn: () =>
      systemApi.assignRoleMenu({
        roleId: menuRole!.id,
        expectedMenuIds,
        menuIds: selectedMenuIds,
      }),
    onSuccess: () => {
      toast.success('菜单与按钮权限已保存');
      setMenuRole(null);
      refreshRoles();
    },
  });

  const assignScopeMutation = useMutation({
    mutationFn: () =>
      systemApi.assignRoleDataScope({
        roleId: scopeRole!.id,
        dataScope: scopeValue,
        deptIds: scopeValue === 2 ? scopeDeptIds : [],
      }),
    onSuccess: () => {
      toast.success('角色数据权限已保存');
      setScopeRole(null);
      refreshRoles();
    },
  });

  const openCreate = () => {
    setEditing(null);
    form.reset({ code: '', name: '', sort: 0, status: 0, remark: '' });
    setDialogOpen(true);
  };

  const openEdit = (role: RoleItem) => {
    setEditing(role);
    form.reset({
      code: role.code,
      name: role.name,
      sort: role.sort,
      status: role.status,
      remark: role.remark ?? '',
    });
    setDialogOpen(true);
  };

  const openMenuDrawer = async (role: RoleItem) => {
    try {
      const detail = await systemApi.getRole(role.id);
      setExpectedMenuIds(detail.menuIds);
      setSelectedMenuIds(detail.menuIds);
      setMenuRole(role);
    } catch {
      // handled globally
    }
  };

  const openScopeDialog = async (role: RoleItem) => {
    try {
      const detail = await systemApi.getRole(role.id);
      setScopeValue(detail.dataScope);
      setScopeDeptIds(detail.deptIds);
      setScopeRole(role);
    } catch {
      // handled globally
    }
  };

  const toggleMenuNode = (node: TreeNode<MenuItem>, checked: boolean) => {
    const targetIds = collectDescendantIds(node, true);
    setSelectedMenuIds((prev) => {
      const set = new Set(prev);
      for (const id of targetIds) {
        if (checked) set.add(id);
        else set.delete(id);
      }
      return Array.from(set);
    });
  };

  const renderMenuNodes = (nodes: TreeNode<MenuItem>[], depth = 0): React.ReactNode =>
    nodes.map((node) => {
      const checked = selectedMenuIds.includes(node.id);
      const typeLabel = node.type === 1 ? '目录' : node.type === 2 ? '菜单' : '按钮';
      return (
        <div key={node.id} className="space-y-1">
          <label
            style={{ paddingLeft: `${8 + depth * 18}px` }}
            className="flex items-center justify-between gap-2 rounded-lg py-1.5 pr-2 text-xs hover:bg-surface-subtle cursor-pointer"
          >
            <div className="flex items-center gap-2 min-w-0">
              <Checkbox
                checked={checked}
                onCheckedChange={(val) => toggleMenuNode(node, Boolean(val))}
              />
              <span className="truncate font-medium text-foreground">{node.name}</span>
              <StatusBadge label={typeLabel} tone="default" withDot={false} />
            </div>
            {node.perms && (
              <span className="font-mono text-[11px] text-foreground-subtle shrink-0">
                {node.perms}
              </span>
            )}
          </label>
          {node.children.length > 0 && renderMenuNodes(node.children, depth + 1)}
        </div>
      );
    });

  const columns: ColumnDef<RoleItem, unknown>[] = [
    {
      accessorKey: 'name',
      header: '角色名称 / 编码',
      cell: ({ row }) => (
        <div>
          <div className="font-medium text-foreground">{row.original.name}</div>
          <div className="font-mono text-xs text-foreground-subtle">{row.original.code}</div>
        </div>
      ),
    },
    {
      accessorKey: 'dataScope',
      header: '数据范围',
      cell: ({ row }) => {
        const meta = DATA_SCOPE_META[row.original.dataScope] ?? {
          label: `未知(${row.original.dataScope})`,
          tone: 'default' as StatusTone,
        };
        return <StatusBadge label={meta.label} tone={meta.tone} />;
      },
    },
    {
      accessorKey: 'sort',
      header: '排序',
      cell: ({ row }) => <span className="tabular-nums">{row.original.sort}</span>,
    },
    {
      accessorKey: 'status',
      header: '状态',
      cell: ({ row }) => (
        <StatusBadge
          label={row.original.status === 0 ? '启用' : '停用'}
          tone={row.original.status === 0 ? 'success' : 'default'}
        />
      ),
    },
    {
      accessorKey: 'remark',
      header: '说明',
      cell: ({ row }) => (
        <span className="text-xs text-foreground-muted line-clamp-1">
          {row.original.remark || '—'}
        </span>
      ),
    },
    {
      id: 'actions',
      header: () => <div className="text-right">操作</div>,
      cell: ({ row }) => {
        const r = row.original;
        return (
          <div className="flex items-center justify-end gap-1">
            {canAssignMenu && (
              <Button variant="ghost" size="sm" onClick={() => void openMenuDrawer(r)}>
                <KeyRound className="h-3.5 w-3.5" />
                菜单权限
              </Button>
            )}
            {canUpdate && (
              <Button variant="ghost" size="sm" onClick={() => void openScopeDialog(r)}>
                <Database className="h-3.5 w-3.5" />
                数据范围
              </Button>
            )}
            {canUpdate && (
              <Button variant="ghost" size="sm" onClick={() => openEdit(r)}>
                <Pencil className="h-3.5 w-3.5" />
                编辑
              </Button>
            )}
            {canDelete && (
              <Button
                variant="ghost"
                size="iconSm"
                disabled={r.code === 'BOSS'}
                onClick={() => setDeleting(r)}
                className="text-danger hover:text-danger"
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
        title="角色与权限"
        description="配置企业角色的功能菜单按钮权限及行级数据范围（全部 / 自定义部门 / 本部门 / 本部门及以下 / 仅本人）"
        actions={
          canCreate && (
            <Button onClick={openCreate}>
              <Plus className="h-4 w-4" />
              新建角色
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
        keywordPlaceholder="搜索角色名称或编码..."
        onReset={() => {
          setKeyword('');
          setStatusFilter('ALL');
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
            <SelectValue placeholder="角色状态" />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">全部状态</SelectItem>
            <SelectItem value="0">启用</SelectItem>
            <SelectItem value="1">停用</SelectItem>
          </SelectContent>
        </Select>
      </FilterBar>

      <DataTable
        data={rolePage?.list ?? []}
        columns={columns}
        total={rolePage?.total}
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

      {/* 新建 / 编辑角色 */}
      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
        <DialogContent className="max-w-md p-0">
          <DialogHeader>
            <DialogTitle>{editing ? '编辑角色' : '新建角色'}</DialogTitle>
            <DialogDescription>
              角色编码创建后不可变更；菜单与数据范围请通过对应操作配置。
            </DialogDescription>
          </DialogHeader>
          <form
            onSubmit={form.handleSubmit((vals) =>
              editing ? updateMutation.mutate(vals) : createMutation.mutate(vals),
            )}
            className="space-y-4 px-5 py-4"
          >
            <div className="space-y-1.5">
              <Label htmlFor="r-code">角色编码 *</Label>
              <Input
                id="r-code"
                disabled={Boolean(editing)}
                placeholder="例如：EXPORT_SUPERVISOR"
                {...form.register('code')}
              />
              {form.formState.errors.code && (
                <p className="text-xs text-danger">{form.formState.errors.code.message}</p>
              )}
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="r-name">角色名称 *</Label>
              <Input id="r-name" placeholder="例如：外贸主管" {...form.register('name')} />
              {form.formState.errors.name && (
                <p className="text-xs text-danger">{form.formState.errors.name.message}</p>
              )}
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1.5">
                <Label htmlFor="r-sort">排序</Label>
                <Input id="r-sort" type="number" {...form.register('sort')} />
              </div>
              {editing && (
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
              )}
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="r-remark">备注</Label>
              <Textarea id="r-remark" rows={2} {...form.register('remark')} />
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

      {/* 菜单权限分配抽屉 */}
      <DetailDrawer
        open={Boolean(menuRole)}
        onOpenChange={(open) => !open && setMenuRole(null)}
        title={`配置菜单权限 · ${menuRole?.name ?? ''}`}
        subtitle={`角色编码：${menuRole?.code ?? ''} · 已选 ${selectedMenuIds.length} 项权限`}
        actions={
          <>
            <Button
              variant="outline"
              size="sm"
              onClick={() => setSelectedMenuIds(menuList.map((m) => m.id))}
            >
              全选
            </Button>
            <Button
              variant="outline"
              size="sm"
              onClick={() => setSelectedMenuIds([])}
            >
              清空
            </Button>
            <Button
              size="sm"
              disabled={assignMenuMutation.isPending}
              onClick={() => assignMenuMutation.mutate()}
            >
              {assignMenuMutation.isPending ? '保存中...' : '保存权限'}
            </Button>
          </>
        }
      >
        <div className="space-y-1">{renderMenuNodes(menuTree)}</div>
      </DetailDrawer>

      {/* 数据范围配置弹窗 */}
      <Dialog
        open={Boolean(scopeRole)}
        onOpenChange={(open) => !open && setScopeRole(null)}
      >
        <DialogContent className="max-w-md p-0">
          <DialogHeader>
            <DialogTitle>配置数据权限 · {scopeRole?.name}</DialogTitle>
            <DialogDescription>
              控制该角色查询客户、待办与业务单据时的行级可见范围。
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-4 px-5 py-4">
            <div className="space-y-1.5">
              <Label>数据范围类型</Label>
              <Select
                value={String(scopeValue)}
                onValueChange={(v) => setScopeValue(Number(v))}
              >
                <SelectTrigger>
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="1">1 · 全部数据（全公司）</SelectItem>
                  <SelectItem value="2">2 · 自定义部门数据</SelectItem>
                  <SelectItem value="3">3 · 仅本部门数据</SelectItem>
                  <SelectItem value="4">4 · 本部门及以下部门数据</SelectItem>
                  <SelectItem value="5">5 · 仅本人负责/参与数据</SelectItem>
                </SelectContent>
              </Select>
            </div>

            {scopeValue === 2 && (
              <div className="space-y-2">
                <Label>选择授权部门（已选 {scopeDeptIds.length} 个）</Label>
                <ScrollArea className="h-56 rounded-xl border border-border p-2">
                  <div className="space-y-1">
                    {flatDepts.map(({ node, depth }) => {
                      const checked = scopeDeptIds.includes(node.id);
                      return (
                        <label
                          key={node.id}
                          style={{ paddingLeft: `${8 + depth * 16}px` }}
                          className="flex items-center gap-2 rounded-md py-1.5 pr-2 text-xs hover:bg-surface-subtle cursor-pointer"
                        >
                          <Checkbox
                            checked={checked}
                            onCheckedChange={(val) =>
                              setScopeDeptIds((prev) =>
                                val
                                  ? [...prev, node.id]
                                  : prev.filter((id) => id !== node.id),
                              )
                            }
                          />
                          <span>{node.name}</span>
                        </label>
                      );
                    })}
                  </div>
                </ScrollArea>
              </div>
            )}
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setScopeRole(null)}>
              取消
            </Button>
            <Button
              disabled={assignScopeMutation.isPending}
              onClick={() => assignScopeMutation.mutate()}
            >
              {assignScopeMutation.isPending ? '保存中...' : '确认保存'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={Boolean(deleting)}
        onOpenChange={(open) => !open && setDeleting(null)}
        title="确认删除角色"
        description={`确定要删除角色「${deleting?.name}」吗？若仍有员工绑定该角色将无法删除。`}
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
