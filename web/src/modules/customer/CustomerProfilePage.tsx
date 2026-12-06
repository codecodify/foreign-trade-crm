import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { ColumnDef, RowSelectionState } from '@tanstack/react-table';
import {
  AlertTriangle,
  ArrowLeftRight,
  CheckCircle2,
  Download,
  Eye,
  GitMerge,
  Lock,
  Pencil,
  Plus,
  Search,
  ShieldAlert,
  Trash2,
  Unlock,
  Upload,
} from 'lucide-react';
import { useEffect, useMemo, useState } from 'react';
import { Controller, useForm } from 'react-hook-form';
import { useSearchParams } from 'react-router-dom';
import { toast } from 'sonner';
import { z } from 'zod';
import { ConfirmDialog } from '@/components/common/ConfirmDialog';
import { CsvImportDialog } from '@/components/common/CsvImportDialog';
import { DataTable } from '@/components/common/DataTable';
import { FilterBar } from '@/components/common/FilterBar';
import { MaskedValue } from '@/components/common/MaskedValue';
import { PageHeader } from '@/components/common/PageHeader';
import { StatusBadge, type StatusTone } from '@/components/common/StatusBadge';
import { TreeSelect } from '@/components/common/TreeSelect';
import { UserSelect } from '@/components/common/UserSelect';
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
import { Tabs, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Textarea } from '@/components/ui/textarea';
import { useSimpleDeptTree, useSimpleUserList } from '@/core/api/lookups';
import { buildPatchPayload } from '@/core/api/patch';
import { useAuthStore } from '@/core/auth/auth-store';
import { hasPermission } from '@/core/auth/permission';
import type { DedupCheckResponse } from '@/core/layout/GlobalDedupDialog';
import {
  COMMON_COUNTRIES,
  formatDateTime,
  getCountryLabel,
  toLocalDateTimeInput,
  toUtcIso,
} from '@/core/utils/format';
import { customerApi } from './api';
import { Customer360Drawer } from './Customer360Drawer';
import {
  CASCADE_BIZ_OPTIONS,
  CUSTOMER_LEVELS,
  CUSTOMER_STAGES,
  type CustomerItem,
} from './types';

const STAGE_LABEL_MAP = new Map(CUSTOMER_STAGES.map((s) => [s.value, s.label]));

const customerFormSchema = z.object({
  name: z.string().trim().min(1, '请输入客户公司名称').max(128),
  website: z.string().max(255).optional().or(z.literal('')),
  countryCode: z.string().max(16).optional().or(z.literal('')),
  level: z.string().min(1),
  stage: z.string().min(1),
  source: z.string().max(64).optional().or(z.literal('')),
  tags: z.string().max(500).optional().or(z.literal('')),
  ownerUserId: z.string().nullable(),
  contactNextTime: z.string().optional().or(z.literal('')),
  remark: z.string().max(1000).optional().or(z.literal('')),
  // 首位主联系人（仅新建时可选附带）
  contactName: z.string().max(64).optional().or(z.literal('')),
  contactTitle: z.string().max(64).optional().or(z.literal('')),
  contactEmail: z.string().max(128).optional().or(z.literal('')),
  contactMobile: z.string().max(32).optional().or(z.literal('')),
  contactWhatsapp: z.string().max(32).optional().or(z.literal('')),
});

type CustomerFormValues = z.infer<typeof customerFormSchema>;

export function CustomerProfilePage() {
  const queryClient = useQueryClient();
  const [searchParams, setSearchParams] = useSearchParams();
  const perms = useAuthStore((s) => s.userInfo?.permissions);

  const canCreate = hasPermission(perms, 'customer:customer:create');
  const canUpdate = hasPermission(perms, 'customer:customer:update');
  const canDelete = hasPermission(perms, 'customer:customer:delete');
  const canLock = hasPermission(perms, 'customer:customer:lock');
  const canTransfer = hasPermission(perms, 'customer:customer:transfer');
  const canMerge = hasPermission(perms, 'customer:customer:merge');
  const canExport = hasPermission(perms, 'customer:customer:export');
  const canImport = hasPermission(perms, 'customer:customer:import');

  const [importOpen, setImportOpen] = useState(false);

  const [sceneType, setSceneType] = useState('ALL');
  const [expiringOnly, setExpiringOnly] = useState(
    searchParams.get('expiring') === '1',
  );
  const [pageNo, setPageNo] = useState(1);
  const [pageSize, setPageSize] = useState(10);
  const [keyword, setKeyword] = useState('');
  const [levelFilter, setLevelFilter] = useState('ALL');
  const [stageFilter, setStageFilter] = useState('ALL');
  const [countryFilter, setCountryFilter] = useState('ALL');
  const [dealFilter, setDealFilter] = useState('ALL');
  const [lockFilter, setLockFilter] = useState('ALL');
  const [ownerFilter, setOwnerFilter] = useState<string | null>(null);
  const [deptFilter, setDeptFilter] = useState<string | null>(null);

  const [rowSelection, setRowSelection] = useState<RowSelectionState>({});
  const [drawerCustomerId, setDrawerCustomerId] = useState<string | null>(
    searchParams.get('customerId'),
  );

  // 新建 / 编辑弹窗
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<CustomerItem | null>(null);
  const [initialPatchSnapshot, setInitialPatchSnapshot] = useState<Record<
    string,
    unknown
  > | null>(null);
  const [preSaveDedup, setPreSaveDedup] = useState<DedupCheckResponse | null>(null);

  // 转移弹窗
  const [transferIds, setTransferIds] = useState<string[]>([]);
  const [transferTargetUserId, setTransferTargetUserId] = useState<string | null>(null);
  const [transferStrategy, setTransferStrategy] = useState('REMOVE');
  const [transferCascades, setTransferCascades] = useState<string[]>([
    'activity',
    'opportunity',
    'quotation',
    'order',
    'receipt',
  ]);
  const [transferReason, setTransferReason] = useState('');

  // 合并弹窗
  const [mergeOpen, setMergeOpen] = useState(false);
  const [mergeSourceId, setMergeSourceId] = useState<string>('');
  const [mergeTargetId, setMergeTargetId] = useState<string>('');
  const [mergeReason, setMergeReason] = useState('');

  // 删除确认
  const [deleting, setDeleting] = useState<CustomerItem | null>(null);

  const { data: simpleUsers = [] } = useSimpleUserList();
  const { data: deptTree = [] } = useSimpleDeptTree();
  const userNameMap = useMemo(
    () => new Map(simpleUsers.map((u) => [u.id, u.nickname])),
    [simpleUsers],
  );

  const queryParams = {
    pageNo,
    pageSize,
    sceneType,
    keyword: keyword.trim() || undefined,
    level: levelFilter === 'ALL' ? undefined : levelFilter,
    stage: stageFilter === 'ALL' ? undefined : stageFilter,
    countryCode: countryFilter === 'ALL' ? undefined : countryFilter,
    dealStatus: dealFilter === 'ALL' ? undefined : dealFilter === 'true',
    lockStatus: lockFilter === 'ALL' ? undefined : lockFilter === 'true',
    ownerUserId: ownerFilter ?? undefined,
    deptId: deptFilter ?? undefined,
  };

  const { data: customerPage, isLoading } = useQuery({
    queryKey: ['customer', 'profile', expiringOnly ? 'expiring' : 'normal', queryParams],
    queryFn: () =>
      expiringOnly
        ? customerApi.pageExpiringPool({
            pageNo,
            pageSize,
            keyword: queryParams.keyword,
            level: queryParams.level,
            stage: queryParams.stage,
            countryCode: queryParams.countryCode,
          })
        : customerApi.pageCustomers(queryParams),
  });

  const { data: mergeCandidates } = useQuery({
    queryKey: ['customer', 'merge-candidates'],
    queryFn: () => customerApi.pageCustomers({ pageNo: 1, pageSize: 100, sceneType: 'ALL' }),
    enabled: mergeOpen,
  });

  const form = useForm<CustomerFormValues>({
    resolver: zodResolver(customerFormSchema),
    defaultValues: {
      name: '',
      website: '',
      countryCode: '',
      level: 'C',
      stage: 'POTENTIAL',
      source: '',
      tags: '',
      ownerUserId: null,
      contactNextTime: '',
      remark: '',
      contactName: '',
      contactTitle: '',
      contactEmail: '',
      contactMobile: '',
      contactWhatsapp: '',
    },
  });

  const invalidateAll = () => {
    void queryClient.invalidateQueries({ queryKey: ['customer'] });
    void queryClient.invalidateQueries({ queryKey: ['workspace'] });
    void queryClient.invalidateQueries({ queryKey: ['activity', 'reminder'] });
  };

  const openCreate = () => {
    setEditing(null);
    setInitialPatchSnapshot(null);
    setPreSaveDedup(null);
    form.reset({
      name: '',
      website: '',
      countryCode: '',
      level: 'C',
      stage: 'POTENTIAL',
      source: '',
      tags: '',
      ownerUserId: null,
      contactNextTime: '',
      remark: '',
      contactName: '',
      contactTitle: '',
      contactEmail: '',
      contactMobile: '',
      contactWhatsapp: '',
    });
    setDialogOpen(true);
  };

  useEffect(() => {
    const cid = searchParams.get('customerId');
    if (cid) {
      setDrawerCustomerId(cid);
    }
    if (searchParams.get('action') === 'create' && canCreate) {
      openCreate();
      const next = new URLSearchParams(searchParams);
      next.delete('action');
      setSearchParams(next, { replace: true });
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [searchParams]);

  const dedupCheckMutation = useMutation({
    mutationFn: () => {
      const v = form.getValues();
      return customerApi.checkDedup({
        companyName: v.name.trim() || undefined,
        website: v.website?.trim() || undefined,
        email: v.contactEmail?.trim() || undefined,
        mobile: v.contactMobile?.trim() || undefined,
        whatsapp: v.contactWhatsapp?.trim() || undefined,
      });
    },
    onSuccess: (res) => setPreSaveDedup(res),
  });

  const createMutation = useMutation({
    mutationFn: (vals: CustomerFormValues) =>
      customerApi.createCustomer({
        name: vals.name,
        website: vals.website?.trim() || undefined,
        countryCode: vals.countryCode?.trim() || undefined,
        level: vals.level,
        stage: vals.stage,
        source: vals.source?.trim() || undefined,
        tags: vals.tags?.trim() || undefined,
        ownerUserId: vals.ownerUserId || undefined,
        contactNextTime: toUtcIso(vals.contactNextTime),
        remark: vals.remark?.trim() || undefined,
        primaryContact: vals.contactName?.trim()
          ? {
              name: vals.contactName.trim(),
              title: vals.contactTitle?.trim() || undefined,
              email: vals.contactEmail?.trim() || undefined,
              mobile: vals.contactMobile?.trim() || undefined,
              whatsapp: vals.contactWhatsapp?.trim() || undefined,
            }
          : undefined,
      }),
    onSuccess: () => {
      toast.success('客户建档成功');
      setDialogOpen(false);
      invalidateAll();
    },
  });

  const updateMutation = useMutation({
    mutationFn: (payload: Record<string, unknown> & { id: string }) =>
      customerApi.updateCustomer(payload),
    onSuccess: (res) => {
      toast.success(res.success ? '客户资料已更新' : '未检测到字段变更');
      setDialogOpen(false);
      setEditing(null);
      setInitialPatchSnapshot(null);
      invalidateAll();
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => customerApi.deleteCustomer(id),
    onSuccess: () => {
      toast.success('客户已删除');
      setDeleting(null);
      invalidateAll();
    },
  });

  const lockMutation = useMutation({
    mutationFn: (c: CustomerItem) =>
      c.lockStatus
        ? customerApi.unlockCustomer(c.id)
        : customerApi.lockCustomer(c.id),
    onSuccess: (_, c) => {
      toast.success(c.lockStatus ? '已解锁客户' : '已锁定客户');
      invalidateAll();
    },
  });

  const transferMutation = useMutation({
    mutationFn: () =>
      customerApi.transferCustomers({
        customerIds: transferIds,
        targetOwnerUserId: transferTargetUserId!,
        oldOwnerPermissionStrategy: transferStrategy,
        cascadeBizTypes: transferCascades,
        reason: transferReason.trim() || undefined,
      }),
    onSuccess: () => {
      toast.success(`已成功转移 ${transferIds.length} 位客户及其勾选的关联单据`);
      setTransferIds([]);
      setRowSelection({});
      setTransferTargetUserId(null);
      setTransferReason('');
      invalidateAll();
    },
  });

  const mergeMutation = useMutation({
    mutationFn: () =>
      customerApi.mergeCustomers({
        sourceCustomerId: mergeSourceId,
        targetCustomerId: mergeTargetId,
        reason: mergeReason.trim() || undefined,
      }),
    onSuccess: () => {
      toast.success('客户合并完成，源客户资料与记录已归并至主客户');
      setMergeOpen(false);
      setMergeSourceId('');
      setMergeTargetId('');
      setMergeReason('');
      invalidateAll();
    },
  });

  const openEdit = async (item: CustomerItem) => {
    try {
      const detail = await customerApi.getCustomer(item.id);
      const nextLocal = toLocalDateTimeInput(detail.contactNextTime);
      setEditing(detail);
      setInitialPatchSnapshot({
        name: detail.name,
        website: detail.website ?? '',
        countryCode: detail.countryCode ?? '',
        level: detail.level,
        stage: detail.stage,
        source: detail.source ?? '',
        tags: detail.tags ?? '',
        contactNextTime: toUtcIso(nextLocal) ?? null,
        remark: detail.remark ?? '',
      });
      form.reset({
        name: detail.name,
        website: detail.website ?? '',
        countryCode: detail.countryCode ?? '',
        level: detail.level,
        stage: detail.stage,
        source: detail.source ?? '',
        tags: detail.tags ?? '',
        ownerUserId: detail.ownerUserId,
        contactNextTime: nextLocal,
        remark: detail.remark ?? '',
        contactName: '',
        contactTitle: '',
        contactEmail: '',
        contactMobile: '',
        contactWhatsapp: '',
      });
      setPreSaveDedup(null);
      setDialogOpen(true);
    } catch {
      // handled globally
    }
  };

  const onSubmit = (vals: CustomerFormValues) => {
    if (!editing || !initialPatchSnapshot) {
      createMutation.mutate(vals);
      return;
    }

    const currentPatch = {
      name: vals.name.trim(),
      website: vals.website?.trim() ?? '',
      countryCode: vals.countryCode?.trim().toUpperCase() ?? '',
      level: vals.level,
      stage: vals.stage,
      source: vals.source?.trim() ?? '',
      tags: vals.tags?.trim() ?? '',
      contactNextTime: toUtcIso(vals.contactNextTime) ?? null,
      remark: vals.remark?.trim() ?? '',
    };

    const payload = buildPatchPayload(editing.id, initialPatchSnapshot, currentPatch, {
      nullableFields: ['website', 'countryCode', 'source', 'tags', 'contactNextTime', 'remark'],
    });
    if (Object.keys(payload).length <= 1) {
      toast.info('未修改任何字段');
      setDialogOpen(false);
      return;
    }
    updateMutation.mutate(payload);
  };

  const handleExport = async () => {
    try {
      await customerApi.exportCustomersCsv({
        sceneType,
        keyword: queryParams.keyword,
        level: queryParams.level,
        stage: queryParams.stage,
        countryCode: queryParams.countryCode,
        dealStatus: queryParams.dealStatus,
        lockStatus: queryParams.lockStatus,
        ownerUserId: queryParams.ownerUserId,
        deptId: queryParams.deptId,
      });
      toast.success('客户导出任务已触发（敏感联系方式已脱敏处理）');
    } catch {
      // handled globally
    }
  };

  const selectedIds = Object.keys(rowSelection).filter((id) => rowSelection[id]);

  const columns: ColumnDef<CustomerItem, unknown>[] = [
    {
      accessorKey: 'name',
      header: '客户公司 / 域名',
      cell: ({ row }) => (
        <div className="max-w-[230px]">
          <div className="flex items-center gap-1.5">
            <span className="font-medium text-foreground truncate">{row.original.name}</span>
            {row.original.lockStatus && (
              <Lock className="h-3 w-3 text-warning shrink-0" />
            )}
          </div>
          <div className="font-mono text-xs text-foreground-subtle truncate">
            {row.original.domain || row.original.website || '未填域名'}
          </div>
        </div>
      ),
    },
    {
      id: 'levelStage',
      header: '等级 / 阶段',
      cell: ({ row }) => {
        const levelTone: StatusTone =
          row.original.level === 'A'
            ? 'primary'
            : row.original.level === 'B'
              ? 'info'
              : 'default';
        return (
          <div className="flex flex-wrap items-center gap-1.5">
            <StatusBadge label={`${row.original.level} 级`} tone={levelTone} withDot={false} />
            <StatusBadge
              label={STAGE_LABEL_MAP.get(row.original.stage as never) ?? row.original.stage}
              tone="default"
              withDot={false}
            />
            {row.original.dealStatus && (
              <StatusBadge label="已成交" tone="success" />
            )}
          </div>
        );
      },
    },
    {
      accessorKey: 'countryCode',
      header: '国家 / 地区',
      cell: ({ row }) => (
        <span className="text-xs text-foreground-muted">
          {getCountryLabel(row.original.countryCode)}
        </span>
      ),
    },
    {
      id: 'primaryContact',
      header: '主联系人',
      cell: ({ row }) => {
        const pc = row.original.primaryContact;
        if (!pc) return <span className="text-xs text-foreground-subtle">—</span>;
        return (
          <div className="space-y-0.5">
            <div className="text-xs font-medium text-foreground">{pc.name}</div>
            <MaskedValue value={pc.email || pc.mobile || pc.whatsapp} />
          </div>
        );
      },
    },
    {
      accessorKey: 'ownerUserId',
      header: '负责人',
      cell: ({ row }) =>
        row.original.ownerUserId
          ? userNameMap.get(row.original.ownerUserId) ?? `#${row.original.ownerUserId}`
          : '公海',
    },
    {
      accessorKey: 'contactLastTime',
      header: '最近跟进',
      cell: ({ row }) => (
        <span className="text-xs tabular-nums text-foreground-muted">
          {row.original.contactLastTime
            ? formatDateTime(row.original.contactLastTime)
            : '从未跟进'}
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
            <Button
              variant="ghost"
              size="sm"
              onClick={() => setDrawerCustomerId(c.id)}
            >
              <Eye className="h-3.5 w-3.5" />
              360°
            </Button>
            {canUpdate && (
              <Button variant="ghost" size="iconSm" onClick={() => void openEdit(c)}>
                <Pencil className="h-3.5 w-3.5" />
              </Button>
            )}
            {canLock && (
              <Button
                variant="ghost"
                size="iconSm"
                title={c.lockStatus ? '解锁客户' : '锁定客户'}
                onClick={() => lockMutation.mutate(c)}
              >
                {c.lockStatus ? (
                  <Unlock className="h-3.5 w-3.5 text-warning" />
                ) : (
                  <Lock className="h-3.5 w-3.5 text-foreground-muted" />
                )}
              </Button>
            )}
            {canTransfer && (
              <Button
                variant="ghost"
                size="iconSm"
                title="转移负责人"
                onClick={() => setTransferIds([c.id])}
              >
                <ArrowLeftRight className="h-3.5 w-3.5" />
              </Button>
            )}
            {canDelete && (
              <Button
                variant="ghost"
                size="iconSm"
                disabled={c.dealStatus || c.lockStatus}
                title={
                  c.dealStatus || c.lockStatus
                    ? '已成交或已锁定客户不允许删除'
                    : '删除客户'
                }
                className="text-danger hover:text-danger"
                onClick={() => setDeleting(c)}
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
        title="客户档案"
        description="私海客户管理、防撞单建档查重、客户 360° 视图、离职交接转移与主管合并"
        actions={
          <>
            {canMerge && (
              <Button variant="outline" onClick={() => setMergeOpen(true)}>
                <GitMerge className="h-4 w-4" />
                合并重复客户
              </Button>
            )}
            {canTransfer && selectedIds.length > 0 && (
              <Button
                variant="outline"
                onClick={() => setTransferIds(selectedIds)}
              >
                <ArrowLeftRight className="h-4 w-4" />
                批量转移 ({selectedIds.length})
              </Button>
            )}
            {canExport && !expiringOnly && (
              <Button variant="outline" onClick={() => void handleExport()}>
                <Download className="h-4 w-4" />
                导出 CSV
              </Button>
            )}
            {canImport && (
              <Button variant="outline" onClick={() => setImportOpen(true)}>
                <Upload className="h-4 w-4" />
                批量导入
              </Button>
            )}
            {canCreate && (
              <Button onClick={openCreate}>
                <Plus className="h-4 w-4" />
                新建客户
              </Button>
            )}
          </>
        }
      />

      {/* 场景 Tabs + 公海预警切换 */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <Tabs
          value={expiringOnly ? '__EXPIRING__' : sceneType}
          onValueChange={(v) => {
            setPageNo(1);
            setRowSelection({});
            if (v === '__EXPIRING__') {
              setExpiringOnly(true);
            } else {
              setExpiringOnly(false);
              setSceneType(v);
            }
          }}
        >
          <TabsList>
            <TabsTrigger value="ALL">全部私海</TabsTrigger>
            <TabsTrigger value="OWNED_BY_ME">我负责的</TabsTrigger>
            <TabsTrigger value="PARTICIPATED_BY_ME">我参与的</TabsTrigger>
            <TabsTrigger value="SUBORDINATE">下属负责</TabsTrigger>
            <TabsTrigger value="__EXPIRING__">即将进公海预警</TabsTrigger>
          </TabsList>
        </Tabs>
      </div>

      <FilterBar
        keyword={keyword}
        onKeywordChange={(v) => {
          setKeyword(v);
          setPageNo(1);
        }}
        keywordPlaceholder="搜索公司名、域名、网址或标签..."
        onReset={() => {
          setKeyword('');
          setLevelFilter('ALL');
          setStageFilter('ALL');
          setCountryFilter('ALL');
          setDealFilter('ALL');
          setLockFilter('ALL');
          setOwnerFilter(null);
          setDeptFilter(null);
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

        {!expiringOnly && (
          <>
            <Select
              value={dealFilter}
              onValueChange={(v) => {
                setDealFilter(v);
                setPageNo(1);
              }}
            >
              <SelectTrigger className="h-8 w-28 text-xs">
                <SelectValue placeholder="成交状态" />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="ALL">全部成交态</SelectItem>
                <SelectItem value="true">已成交</SelectItem>
                <SelectItem value="false">未成交</SelectItem>
              </SelectContent>
            </Select>

            <Select
              value={lockFilter}
              onValueChange={(v) => {
                setLockFilter(v);
                setPageNo(1);
              }}
            >
              <SelectTrigger className="h-8 w-28 text-xs">
                <SelectValue placeholder="锁定状态" />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="ALL">全部锁定态</SelectItem>
                <SelectItem value="true">已锁定</SelectItem>
                <SelectItem value="false">未锁定</SelectItem>
              </SelectContent>
            </Select>

            <div className="w-40">
              <UserSelect
                value={ownerFilter}
                onChange={(id) => {
                  setOwnerFilter(id);
                  setPageNo(1);
                }}
                placeholder="负责人"
                className="h-8 text-xs"
              />
            </div>

            <div className="w-40">
              <TreeSelect
                nodes={deptTree}
                value={deptFilter}
                onChange={(id) => {
                  setDeptFilter(id);
                  setPageNo(1);
                }}
                placeholder="所属部门"
                className="h-8 text-xs"
              />
            </div>
          </>
        )}
      </FilterBar>

      <DataTable
        data={customerPage?.list ?? []}
        columns={columns}
        total={customerPage?.total}
        pageNo={pageNo}
        pageSize={pageSize}
        onPageChange={setPageNo}
        onPageSizeChange={(s) => {
          setPageSize(s);
          setPageNo(1);
        }}
        loading={isLoading}
        getRowId={(r) => r.id}
        onRowClick={(r) => setDrawerCustomerId(r.id)}
        enableSelection={canTransfer}
        rowSelection={rowSelection}
        onRowSelectionChange={setRowSelection}
      />

      {/* 客户 360° 详情抽屉 */}
      <Customer360Drawer
        customerId={drawerCustomerId}
        onClose={() => {
          setDrawerCustomerId(null);
          if (searchParams.has('customerId')) {
            const next = new URLSearchParams(searchParams);
            next.delete('customerId');
            setSearchParams(next, { replace: true });
          }
        }}
        onEditCustomer={(c) => void openEdit(c)}
        onTransferCustomer={(c) => setTransferIds([c.id])}
      />

      {/* 新建 / 编辑客户弹窗 */}
      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
        <DialogContent className="max-w-2xl p-0">
          <DialogHeader>
            <DialogTitle>{editing ? '编辑客户资料' : '新建私海客户'}</DialogTitle>
            <DialogDescription>
              {editing
                ? '仅提交本次实际修改的字段；联系人资料请在客户 360° 抽屉维护。'
                : '建档前可点击「保存前查重」，系统将实时校验黑名单与私海/公海撞单情况。'}
            </DialogDescription>
          </DialogHeader>

          <ScrollArea className="max-h-[72vh]">
            <form onSubmit={form.handleSubmit(onSubmit)} className="space-y-4 px-5 py-4">
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <div className="space-y-1.5 sm:col-span-2">
                  <Label htmlFor="c-name">客户公司名称 *</Label>
                  <Input
                    id="c-name"
                    placeholder="例如：Nordic Solar Equipment GmbH"
                    {...form.register('name')}
                  />
                  {form.formState.errors.name && (
                    <p className="text-xs text-danger">{form.formState.errors.name.message}</p>
                  )}
                </div>

                <div className="space-y-1.5">
                  <Label htmlFor="c-website">公司网址</Label>
                  <Input
                    id="c-website"
                    placeholder="https://www.nordic-solar.de"
                    {...form.register('website')}
                  />
                </div>

                <div className="space-y-1.5">
                  <Label>国家 / 地区</Label>
                  <Controller
                    control={form.control}
                    name="countryCode"
                    render={({ field }) => (
                      <Select
                        value={field.value || '__NONE__'}
                        onValueChange={(v) => field.onChange(v === '__NONE__' ? '' : v)}
                      >
                        <SelectTrigger>
                          <SelectValue placeholder="请选择国家/地区" />
                        </SelectTrigger>
                        <SelectContent>
                          <SelectItem value="__NONE__">未指定</SelectItem>
                          {COMMON_COUNTRIES.map((c) => (
                            <SelectItem key={c.code} value={c.code}>
                              {c.label}
                            </SelectItem>
                          ))}
                        </SelectContent>
                      </Select>
                    )}
                  />
                </div>

                <div className="space-y-1.5">
                  <Label>客户等级</Label>
                  <Controller
                    control={form.control}
                    name="level"
                    render={({ field }) => (
                      <Select value={field.value} onValueChange={field.onChange}>
                        <SelectTrigger>
                          <SelectValue />
                        </SelectTrigger>
                        <SelectContent>
                          {CUSTOMER_LEVELS.map((l) => (
                            <SelectItem key={l.value} value={l.value}>
                              {l.label}
                            </SelectItem>
                          ))}
                        </SelectContent>
                      </Select>
                    )}
                  />
                </div>

                <div className="space-y-1.5">
                  <Label>客户阶段</Label>
                  <Controller
                    control={form.control}
                    name="stage"
                    render={({ field }) => (
                      <Select value={field.value} onValueChange={field.onChange}>
                        <SelectTrigger>
                          <SelectValue />
                        </SelectTrigger>
                        <SelectContent>
                          {CUSTOMER_STAGES.map((s) => (
                            <SelectItem key={s.value} value={s.value}>
                              {s.label}
                            </SelectItem>
                          ))}
                        </SelectContent>
                      </Select>
                    )}
                  />
                </div>

                <div className="space-y-1.5">
                  <Label htmlFor="c-source">客户来源</Label>
                  <Input
                    id="c-source"
                    placeholder="例如：独立站表单 / 广交会"
                    {...form.register('source')}
                  />
                </div>

                <div className="space-y-1.5">
                  <Label htmlFor="c-tags">标签（逗号分隔）</Label>
                  <Input
                    id="c-tags"
                    placeholder="例如：光伏逆变器,OEM"
                    {...form.register('tags')}
                  />
                </div>

                {!editing && (
                  <div className="space-y-1.5">
                    <Label>负责人（默认当前登录人）</Label>
                    <Controller
                      control={form.control}
                      name="ownerUserId"
                      render={({ field }) => (
                        <UserSelect
                          value={field.value}
                          onChange={field.onChange}
                          placeholder="默认分配给自己"
                        />
                      )}
                    />
                  </div>
                )}

                <div className="space-y-1.5">
                  <Label htmlFor="c-next">计划下次联系时间</Label>
                  <Input
                    id="c-next"
                    type="datetime-local"
                    {...form.register('contactNextTime')}
                  />
                </div>
              </div>

              {!editing && (
                <div className="space-y-3 rounded-xl border border-border bg-surface-subtle/40 p-4">
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-semibold text-foreground">
                      首位主联系人（可选，填写姓名即同步建档）
                    </span>
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      disabled={dedupCheckMutation.isPending}
                      onClick={() => dedupCheckMutation.mutate()}
                    >
                      <Search className="h-3.5 w-3.5" />
                      {dedupCheckMutation.isPending ? '查重中...' : '保存前查重'}
                    </Button>
                  </div>
                  <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                    <div className="space-y-1">
                      <Label htmlFor="c-cname">联系人姓名</Label>
                      <Input
                        id="c-cname"
                        placeholder="例如：Lukas Weber"
                        {...form.register('contactName')}
                      />
                    </div>
                    <div className="space-y-1">
                      <Label htmlFor="c-ctitle">职位</Label>
                      <Input
                        id="c-ctitle"
                        placeholder="Head of Procurement"
                        {...form.register('contactTitle')}
                      />
                    </div>
                    <div className="space-y-1">
                      <Label htmlFor="c-cemail">邮箱</Label>
                      <Input
                        id="c-cemail"
                        placeholder="lukas@nordic-solar.de"
                        {...form.register('contactEmail')}
                      />
                    </div>
                    <div className="space-y-1">
                      <Label htmlFor="c-cmobile">电话 / WhatsApp</Label>
                      <Input
                        id="c-cmobile"
                        placeholder="+49 30 987654"
                        {...form.register('contactMobile')}
                      />
                    </div>
                  </div>

                  {preSaveDedup && (
                    <div className="pt-1">
                      {preSaveDedup.blacklistHits.length === 0 &&
                      preSaveDedup.exactMatches.length === 0 &&
                      preSaveDedup.fuzzyMatches.length === 0 ? (
                        <div className="flex items-center gap-2 rounded-lg border border-success/25 bg-success-soft px-3 py-2 text-xs text-success">
                          <CheckCircle2 className="h-3.5 w-3.5 shrink-0" />
                          <span>查重通过，未命中黑名单或重复客户。</span>
                        </div>
                      ) : (
                        <div className="space-y-1.5 rounded-lg border border-danger/30 bg-danger-soft px-3 py-2 text-xs text-danger">
                          {preSaveDedup.blacklistHits.length > 0 && (
                            <div className="flex items-center gap-1.5 font-medium">
                              <ShieldAlert className="h-3.5 w-3.5 shrink-0" />
                              命中黑名单（{preSaveDedup.blacklistHits.length} 条），禁止建档！
                            </div>
                          )}
                          {preSaveDedup.exactMatches.map((m, idx) => (
                            <div key={idx} className="flex items-center gap-1.5">
                              <AlertTriangle className="h-3.5 w-3.5 shrink-0" />
                              精确撞单：{m.customerName}（
                              {m.ownershipState === 'POOL'
                                ? '当前在公海，请直接前往公海领取'
                                : `负责人：${m.ownerNickname ?? '同事'}`}
                              ）
                            </div>
                          ))}
                          {preSaveDedup.fuzzyMatches.map((m, idx) => (
                            <div key={`f-${idx}`} className="text-warning">
                              相似提醒：{m.customerName}（{m.maskedMatchedValue}）
                            </div>
                          ))}
                        </div>
                      )}
                    </div>
                  )}
                </div>
              )}

              <div className="space-y-1.5">
                <Label htmlFor="c-remark">备注</Label>
                <Textarea id="c-remark" rows={2} {...form.register('remark')} />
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
          </ScrollArea>
        </DialogContent>
      </Dialog>

      {/* 客户转移 / 离职交接弹窗 */}
      <Dialog
        open={transferIds.length > 0}
        onOpenChange={(open) => !open && setTransferIds([])}
      >
        <DialogContent className="max-w-lg p-0">
          <DialogHeader>
            <DialogTitle>客户转移与业务交接（共 {transferIds.length} 家）</DialogTitle>
            <DialogDescription>
              支持单客户或批量离职交接；可同时指定原负责人保留权限及需要级联转移的下游业务单据。
            </DialogDescription>
          </DialogHeader>

          <div className="space-y-4 px-5 py-4">
            <div className="space-y-1.5">
              <Label>接收负责人 *</Label>
              <UserSelect
                value={transferTargetUserId}
                onChange={setTransferTargetUserId}
                placeholder="请选择接收该批客户的在职员工"
              />
            </div>

            <div className="space-y-1.5">
              <Label>原负责人权限保留策略</Label>
              <Select value={transferStrategy} onValueChange={setTransferStrategy}>
                <SelectTrigger>
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="REMOVE">移除原负责人权限（彻底交接）</SelectItem>
                  <SelectItem value="READ_ONLY">保留只读协作权限</SelectItem>
                  <SelectItem value="READ_WRITE">保留读写协作权限</SelectItem>
                </SelectContent>
              </Select>
            </div>

            <div className="space-y-2">
              <Label>同步级联转移以下关联业务</Label>
              <div className="space-y-2 rounded-xl border border-border p-3">
                {CASCADE_BIZ_OPTIONS.map((opt) => {
                  const checked = transferCascades.includes(opt.value);
                  return (
                    <label
                      key={opt.value}
                      className="flex items-center gap-2 text-xs text-foreground cursor-pointer"
                    >
                      <Checkbox
                        checked={checked}
                        onCheckedChange={(val) =>
                          setTransferCascades((prev) =>
                            val
                              ? [...prev, opt.value]
                              : prev.filter((item) => item !== opt.value),
                          )
                        }
                      />
                      <span>{opt.label}</span>
                    </label>
                  );
                })}
              </div>
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="tr-reason">交接 / 转移原因</Label>
              <Textarea
                id="tr-reason"
                rows={2}
                maxLength={255}
                value={transferReason}
                onChange={(e) => setTransferReason(e.target.value)}
                placeholder="例如：人员调岗交接 / 离职一键移交"
              />
            </div>
          </div>

          <DialogFooter>
            <Button variant="outline" onClick={() => setTransferIds([])}>
              取消
            </Button>
            <Button
              disabled={!transferTargetUserId || transferMutation.isPending}
              onClick={() => transferMutation.mutate()}
            >
              {transferMutation.isPending ? '移交中...' : '确认转移'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 主管合并重复客户弹窗 */}
      <Dialog open={mergeOpen} onOpenChange={setMergeOpen}>
        <DialogContent className="max-w-lg p-0">
          <DialogHeader>
            <DialogTitle className="flex items-center gap-2 text-danger">
              <GitMerge className="h-4 w-4" />
              合并重复客户（不可逆）
            </DialogTitle>
            <DialogDescription>
              将「被合并源客户」的全部联系人、跟进、待办、商机、报价、订单与回款记录归并到「保留主客户」并删除源客户。
            </DialogDescription>
          </DialogHeader>

          <div className="space-y-4 px-5 py-4">
            <div className="space-y-1.5">
              <Label>被合并源客户（将被归并删除） *</Label>
              <Select
                value={mergeSourceId || '__NONE__'}
                onValueChange={(v) => setMergeSourceId(v === '__NONE__' ? '' : v)}
              >
                <SelectTrigger>
                  <SelectValue placeholder="选择被合并的重复客户" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="__NONE__">请选择...</SelectItem>
                  {(mergeCandidates?.list ?? []).map((c) => (
                    <SelectItem key={c.id} value={c.id}>
                      {c.name} (#{c.id})
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>

            <div className="space-y-1.5">
              <Label>保留主客户 *</Label>
              <Select
                value={mergeTargetId || '__NONE__'}
                onValueChange={(v) => setMergeTargetId(v === '__NONE__' ? '' : v)}
              >
                <SelectTrigger>
                  <SelectValue placeholder="选择要保留的主客户" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="__NONE__">请选择...</SelectItem>
                  {(mergeCandidates?.list ?? []).map((c) => (
                    <SelectItem key={c.id} value={c.id}>
                      {c.name} (#{c.id})
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="mg-reason">合并说明</Label>
              <Textarea
                id="mg-reason"
                rows={2}
                value={mergeReason}
                onChange={(e) => setMergeReason(e.target.value)}
                placeholder="例如：同域名重复建档，保留最早客户"
              />
            </div>
          </div>

          <DialogFooter>
            <Button variant="outline" onClick={() => setMergeOpen(false)}>
              取消
            </Button>
            <Button
              variant="destructive"
              disabled={
                !mergeSourceId ||
                !mergeTargetId ||
                mergeSourceId === mergeTargetId ||
                mergeMutation.isPending
              }
              onClick={() => mergeMutation.mutate()}
            >
              {mergeMutation.isPending ? '合并中...' : '确认永久合并'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={Boolean(deleting)}
        onOpenChange={(open) => !open && setDeleting(null)}
        title="确认删除客户"
        description={`确定要删除客户「${deleting?.name}」吗？若名下仍有联系人、商机或订单将被系统拒绝。`}
        confirmLabel="确认删除"
        destructive
        loading={deleteMutation.isPending}
        onConfirm={() => {
          if (deleting) deleteMutation.mutate(deleting.id);
        }}
      />

      <CsvImportDialog
        open={importOpen}
        onOpenChange={setImportOpen}
        title="批量导入客户与主联系人"
        description="支持按 CSV 批量导入私海客户与首位主联系人，提交前自动进行黑名单拦截、全公司查重与私海名额提示"
        templateUrl="/admin-api/customer/import/template"
        templateFilename="customer-import-template.csv"
        previewUrl="/admin-api/customer/import/preview"
        commitUrl="/admin-api/customer/import/commit"
        columns={[
          { key: 'name', label: '客户名称' },
          { key: 'countryCode', label: '国家' },
          { key: 'level', label: '等级' },
          { key: 'contactName', label: '主联系人' },
          { key: 'contactEmail', label: '邮箱' },
        ]}
        onImported={invalidateAll}
      />
    </div>
  );
}
