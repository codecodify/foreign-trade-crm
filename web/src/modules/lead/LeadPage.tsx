import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { ColumnDef } from '@tanstack/react-table';
import {
  AlertTriangle,
  ArrowLeftRight,
  ArrowRight,
  Ban,
  CheckCircle2,
  Eye,
  Pencil,
  Plus,
  RotateCcw,
  Sparkles,
  Trash2,
  Upload,
} from 'lucide-react';
import { useEffect, useState } from 'react';
import { Controller, useForm } from 'react-hook-form';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { toast } from 'sonner';
import { z } from 'zod';
import { ConfirmDialog } from '@/components/common/ConfirmDialog';
import { CsvImportDialog } from '@/components/common/CsvImportDialog';
import { DataTable } from '@/components/common/DataTable';
import { DetailDrawer } from '@/components/common/DetailDrawer';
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
import { ScrollArea } from '@/components/ui/scroll-area';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Skeleton } from '@/components/ui/skeleton';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Textarea } from '@/components/ui/textarea';
import { buildPatchPayload } from '@/core/api/patch';
import { useAuthStore } from '@/core/auth/auth-store';
import { hasPermission } from '@/core/auth/permission';
import {
  COMMON_COUNTRIES,
  formatDateTime,
  getCountryLabel,
  toLocalDateTimeInput,
  toUtcIso,
} from '@/core/utils/format';
import { FollowUpTimelinePanel } from '@/modules/activity/FollowUpTimelinePanel';
import { CUSTOMER_LEVELS, CUSTOMER_STAGES } from '@/modules/customer/types';
import { leadApi } from './api';
import { LEAD_STATUS_LABELS, type LeadItem } from './types';

const STATUS_TONE: Record<number, StatusTone> = {
  0: 'warning',
  1: 'info',
  2: 'success',
  3: 'default',
};

const leadSchema = z.object({
  name: z.string().trim().min(1, '请输入线索名称').max(255),
  contactName: z.string().max(128).optional().or(z.literal('')),
  contactTitle: z.string().max(128).optional().or(z.literal('')),
  email: z.string().max(255).optional().or(z.literal('')),
  mobile: z.string().max(64).optional().or(z.literal('')),
  whatsapp: z.string().max(64).optional().or(z.literal('')),
  website: z.string().max(255).optional().or(z.literal('')),
  countryCode: z.string().max(16).optional().or(z.literal('')),
  source: z.string().max(64).optional().or(z.literal('')),
  productIntent: z.string().max(500).optional().or(z.literal('')),
  ownerUserId: z.string().nullable(),
  contactNextTime: z.string().optional().or(z.literal('')),
  remark: z.string().max(1000).optional().or(z.literal('')),
});

type LeadFormValues = z.infer<typeof leadSchema>;

export function LeadPage() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [searchParams, setSearchParams] = useSearchParams();
  const perms = useAuthStore((s) => s.userInfo?.permissions);

  const canCreate = hasPermission(perms, 'lead:lead:create');
  const canUpdate = hasPermission(perms, 'lead:lead:update');
  const canDelete = hasPermission(perms, 'lead:lead:delete');
  const canTransform = hasPermission(perms, 'lead:lead:transform');
  const canDisqualify = hasPermission(perms, 'lead:lead:disqualify');
  const canReopen = hasPermission(perms, 'lead:lead:reopen');
  const canTransfer = hasPermission(perms, 'lead:lead:transfer');
  const canImport = hasPermission(perms, 'lead:lead:import');

  const [importOpen, setImportOpen] = useState(false);

  const [statusTab, setStatusTab] = useState('ALL');
  const [pageNo, setPageNo] = useState(1);
  const [pageSize, setPageSize] = useState(10);
  const [ownerFilter, setOwnerFilter] = useState<string | null>(null);
  const [keyword, setKeyword] = useState('');

  const [drawerId, setDrawerId] = useState<string | null>(searchParams.get('leadId'));
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<LeadItem | null>(null);
  const [initialPatchSnapshot, setInitialPatchSnapshot] = useState<Record<
    string,
    unknown
  > | null>(null);

  // 转客户向导
  const [transformTarget, setTransformTarget] = useState<LeadItem | null>(null);
  const [txCustomerName, setTxCustomerName] = useState('');
  const [txLevel, setTxLevel] = useState('C');
  const [txStage, setTxStage] = useState('INQUIRY');
  const [txTags, setTxTags] = useState('');

  // 标记无效 / 转移 / 删除
  const [disqualifyTarget, setDisqualifyTarget] = useState<LeadItem | null>(null);
  const [transferTarget, setTransferTarget] = useState<LeadItem | null>(null);
  const [transferUserId, setTransferUserId] = useState<string | null>(null);
  const [deleting, setDeleting] = useState<LeadItem | null>(null);

  useEffect(() => {
    const id = searchParams.get('leadId');
    if (id) setDrawerId(id);
  }, [searchParams]);

  const { data: leadPage, isLoading } = useQuery({
    queryKey: ['lead', 'page', statusTab, pageNo, pageSize, ownerFilter, keyword],
    queryFn: () =>
      leadApi.pageLeads({
        pageNo,
        pageSize,
        status: statusTab === 'ALL' ? undefined : Number(statusTab),
        ownerUserId: ownerFilter ?? undefined,
        keyword: keyword.trim() || undefined,
      }),
  });

  const { data: drawerDetail, isLoading: loadingDrawer } = useQuery({
    queryKey: ['lead', 'detail', drawerId],
    queryFn: () => leadApi.getLead(drawerId!),
    enabled: Boolean(drawerId),
  });

  const { data: dupMatches = [], isLoading: loadingDups } = useQuery({
    queryKey: ['lead', 'duplicates', transformTarget?.id],
    queryFn: () => leadApi.checkDuplicates(transformTarget!.id),
    enabled: Boolean(transformTarget),
  });

  const form = useForm<LeadFormValues>({
    resolver: zodResolver(leadSchema),
    defaultValues: {
      name: '',
      contactName: '',
      contactTitle: '',
      email: '',
      mobile: '',
      whatsapp: '',
      website: '',
      countryCode: '',
      source: '',
      productIntent: '',
      ownerUserId: null,
      contactNextTime: '',
      remark: '',
    },
  });

  const invalidateAll = () => {
    void queryClient.invalidateQueries({ queryKey: ['lead'] });
    void queryClient.invalidateQueries({ queryKey: ['customer'] });
    void queryClient.invalidateQueries({ queryKey: ['activity'] });
    void queryClient.invalidateQueries({ queryKey: ['workspace'] });
  };

  const createMutation = useMutation({
    mutationFn: (vals: LeadFormValues) =>
      leadApi.createLead({
        name: vals.name,
        contactName: vals.contactName?.trim() || undefined,
        contactTitle: vals.contactTitle?.trim() || undefined,
        email: vals.email?.trim() || undefined,
        mobile: vals.mobile?.trim() || undefined,
        whatsapp: vals.whatsapp?.trim() || undefined,
        website: vals.website?.trim() || undefined,
        countryCode: vals.countryCode?.trim() || undefined,
        source: vals.source?.trim() || undefined,
        productIntent: vals.productIntent?.trim() || undefined,
        ownerUserId: vals.ownerUserId || undefined,
        contactNextTime: toUtcIso(vals.contactNextTime),
        remark: vals.remark?.trim() || undefined,
      }),
    onSuccess: (res) => {
      toast.success('线索建档成功');
      setDialogOpen(false);
      setDrawerId(res.id);
      invalidateAll();
    },
  });

  const updateMutation = useMutation({
    mutationFn: (payload: Record<string, unknown> & { id: string }) =>
      leadApi.updateLead(payload),
    onSuccess: (res) => {
      toast.success(res.success ? '线索资料已更新' : '未检测到字段变更');
      setDialogOpen(false);
      setEditing(null);
      setInitialPatchSnapshot(null);
      invalidateAll();
    },
  });

  const transformMutation = useMutation({
    mutationFn: () =>
      leadApi.transformLead({
        leadId: transformTarget!.id,
        customerName: txCustomerName.trim() || undefined,
        level: txLevel,
        stage: txStage,
        tags: txTags.trim() || undefined,
      }),
    onSuccess: (res) => {
      toast.success(
        `转化成功！已创建私海客户并迁移 ${res.migratedFollowUpCount} 条历史跟进记录`,
      );
      setTransformTarget(null);
      setDrawerId(null);
      invalidateAll();
      navigate(`/customer/profile?customerId=${res.customerId}`);
    },
  });

  const disqualifyMutation = useMutation({
    mutationFn: (reason: string) =>
      leadApi.disqualifyLead({
        id: disqualifyTarget!.id,
        disqualifyReason: reason,
      }),
    onSuccess: () => {
      toast.success('已标记为无效线索');
      setDisqualifyTarget(null);
      invalidateAll();
    },
  });

  const reopenMutation = useMutation({
    mutationFn: (id: string) => leadApi.reopenLead(id),
    onSuccess: () => {
      toast.success('已重新恢复该线索');
      invalidateAll();
    },
  });

  const transferMutation = useMutation({
    mutationFn: () =>
      leadApi.transferLead({
        id: transferTarget!.id,
        targetOwnerUserId: transferUserId!,
      }),
    onSuccess: () => {
      toast.success('线索负责人已转移');
      setTransferTarget(null);
      setTransferUserId(null);
      invalidateAll();
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => leadApi.deleteLead(id),
    onSuccess: () => {
      toast.success('线索已删除');
      setDeleting(null);
      if (drawerId === deleting?.id) setDrawerId(null);
      invalidateAll();
    },
  });

  const openCreate = () => {
    setEditing(null);
    setInitialPatchSnapshot(null);
    form.reset({
      name: '',
      contactName: '',
      contactTitle: '',
      email: '',
      mobile: '',
      whatsapp: '',
      website: '',
      countryCode: '',
      source: 'EXHIBITION',
      productIntent: '',
      ownerUserId: null,
      contactNextTime: '',
      remark: '',
    });
    setDialogOpen(true);
  };

  const openEdit = (lead: LeadItem) => {
    const nextLocal = toLocalDateTimeInput(lead.contactNextTime);
    setEditing(lead);
    setInitialPatchSnapshot({
      name: lead.name,
      contactName: lead.contactName ?? '',
      contactTitle: lead.contactTitle ?? '',
      email: lead.email ?? '',
      mobile: lead.mobile ?? '',
      whatsapp: lead.whatsapp ?? '',
      website: lead.website ?? '',
      countryCode: lead.countryCode ?? '',
      source: lead.source ?? '',
      productIntent: lead.productIntent ?? '',
      contactNextTime: toUtcIso(nextLocal) ?? null,
      remark: lead.remark ?? '',
    });
    form.reset({
      name: lead.name,
      contactName: lead.contactName ?? '',
      contactTitle: lead.contactTitle ?? '',
      email: lead.email ?? '',
      mobile: lead.mobile ?? '',
      whatsapp: lead.whatsapp ?? '',
      website: lead.website ?? '',
      countryCode: lead.countryCode ?? '',
      source: lead.source ?? '',
      productIntent: lead.productIntent ?? '',
      ownerUserId: lead.ownerUserId,
      contactNextTime: nextLocal,
      remark: lead.remark ?? '',
    });
    setDialogOpen(true);
  };

  const openTransformModal = (lead: LeadItem) => {
    setTransformTarget(lead);
    setTxCustomerName(lead.name);
    setTxLevel('C');
    setTxStage('INQUIRY');
    setTxTags('');
  };

  const onSubmit = (vals: LeadFormValues) => {
    if (!editing || !initialPatchSnapshot) {
      createMutation.mutate(vals);
      return;
    }

    const currentPatch: Record<string, unknown> = {
      name: vals.name.trim(),
      contactName: vals.contactName?.trim() ?? '',
      contactTitle: vals.contactTitle?.trim() ?? '',
      email: vals.email?.trim() ?? '',
      mobile: vals.mobile?.trim() ?? '',
      whatsapp: vals.whatsapp?.trim() ?? '',
      website: vals.website?.trim() ?? '',
      countryCode: vals.countryCode?.trim().toUpperCase() ?? '',
      source: vals.source?.trim() ?? '',
      productIntent: vals.productIntent?.trim() ?? '',
      contactNextTime: toUtcIso(vals.contactNextTime) ?? null,
      remark: vals.remark?.trim() ?? '',
    };

    const payload = buildPatchPayload(editing.id, initialPatchSnapshot, currentPatch, {
      nullableFields: [
        'contactName',
        'contactTitle',
        'email',
        'mobile',
        'whatsapp',
        'website',
        'countryCode',
        'source',
        'productIntent',
        'contactNextTime',
        'remark',
      ],
    });
    if (Object.keys(payload).length <= 1) {
      toast.info('未修改任何字段');
      setDialogOpen(false);
      return;
    }
    updateMutation.mutate(payload);
  };

  const columns: ColumnDef<LeadItem, unknown>[] = [
    {
      accessorKey: 'name',
      header: '线索名称 / 来源',
      cell: ({ row }) => (
        <div className="max-w-[230px]">
          <div className="font-medium text-foreground truncate">{row.original.name}</div>
          <div className="text-xs text-foreground-subtle truncate">
            {getCountryLabel(row.original.countryCode)}
            {row.original.source ? ` · ${row.original.source}` : ''}
          </div>
        </div>
      ),
    },
    {
      id: 'contact',
      header: '联系人 / 邮箱',
      cell: ({ row }) => (
        <div className="text-xs">
          <div className="font-medium text-foreground">
            {row.original.contactName || '—'}
          </div>
          <div className="font-mono text-foreground-muted truncate max-w-[180px]">
            {row.original.email || row.original.whatsapp || row.original.mobile || '—'}
          </div>
        </div>
      ),
    },
    {
      accessorKey: 'productIntent',
      header: '采购意向',
      cell: ({ row }) => (
        <span className="text-xs text-foreground-muted line-clamp-1 max-w-[200px]">
          {row.original.productIntent || '—'}
        </span>
      ),
    },
    {
      accessorKey: 'status',
      header: '状态',
      cell: ({ row }) => (
        <StatusBadge
          label={LEAD_STATUS_LABELS[row.original.status] ?? String(row.original.status)}
          tone={STATUS_TONE[row.original.status] ?? 'default'}
        />
      ),
    },
    {
      accessorKey: 'ownerUserName',
      header: '负责人',
      cell: ({ row }) => row.original.ownerUserName || `#${row.original.ownerUserId}`,
    },
    {
      accessorKey: 'createTime',
      header: '创建时间',
      cell: ({ row }) => (
        <span className="text-xs tabular-nums text-foreground-muted whitespace-nowrap">
          {formatDateTime(row.original.createTime)}
        </span>
      ),
    },
    {
      id: 'actions',
      header: () => <div className="text-right">操作</div>,
      cell: ({ row }) => {
        const l = row.original;
        const canEditRow = l.status === 0 || l.status === 1;
        return (
          <div
            className="flex items-center justify-end gap-1 whitespace-nowrap"
            onClick={(e) => e.stopPropagation()}
          >
            <Button variant="ghost" size="sm" onClick={() => setDrawerId(l.id)}>
              <Eye className="h-3.5 w-3.5" />
              详情
            </Button>
            {canTransform && canEditRow && (
              <Button
                variant="outline"
                size="sm"
                onClick={() => openTransformModal(l)}
              >
                <Sparkles className="h-3.5 w-3.5" />
                转客户
              </Button>
            )}
            {canUpdate && canEditRow && (
              <Button variant="ghost" size="iconSm" onClick={() => openEdit(l)}>
                <Pencil className="h-3.5 w-3.5" />
              </Button>
            )}
            {canDelete && (
              <Button
                variant="ghost"
                size="iconSm"
                className="text-danger hover:text-danger"
                onClick={() => setDeleting(l)}
              >
                <Trash2 className="h-3.5 w-3.5" />
              </Button>
            )}
          </div>
        );
      },
    },
  ];

  const exactDupCount = dupMatches.filter((m) => m.exactMatch).length;

  return (
    <div className="space-y-4">
      <PageHeader
        title="线索管理"
        description="管理初筛后的潜在外贸客户；写首条跟进自动变为「跟进中」，查重后可一键转为正式客户并迁移历史跟进"
        actions={
          <div className="flex items-center gap-2">
            {canImport && (
              <Button variant="outline" onClick={() => setImportOpen(true)}>
                <Upload className="h-4 w-4" />
                批量导入
              </Button>
            )}
            {canCreate && (
              <Button onClick={openCreate}>
                <Plus className="h-4 w-4" />
                新建线索
              </Button>
            )}
          </div>
        }
      />

      <Tabs
        value={statusTab}
        onValueChange={(v) => {
          setStatusTab(v);
          setPageNo(1);
        }}
      >
        <TabsList>
          <TabsTrigger value="ALL">全部线索</TabsTrigger>
          <TabsTrigger value="0">未跟进</TabsTrigger>
          <TabsTrigger value="1">跟进中</TabsTrigger>
          <TabsTrigger value="2">已转化</TabsTrigger>
          <TabsTrigger value="3">无效线索</TabsTrigger>
        </TabsList>
      </Tabs>

      <FilterBar
        keyword={keyword}
        onKeywordChange={(v) => {
          setKeyword(v);
          setPageNo(1);
        }}
        keywordPlaceholder="搜索线索名称、联系人、邮箱或意向..."
        onReset={() => {
          setKeyword('');
          setOwnerFilter(null);
          setPageNo(1);
        }}
      >
        <div className="w-44">
          <UserSelect
            value={ownerFilter}
            onChange={(id) => {
              setOwnerFilter(id);
              setPageNo(1);
            }}
            placeholder="按负责人筛选"
            className="h-8 text-xs"
          />
        </div>
      </FilterBar>

      <DataTable
        data={leadPage?.list ?? []}
        columns={columns}
        total={leadPage?.total}
        pageNo={pageNo}
        pageSize={pageSize}
        onPageChange={setPageNo}
        onPageSizeChange={(s) => {
          setPageSize(s);
          setPageNo(1);
        }}
        loading={isLoading}
        getRowId={(r) => r.id}
        onRowClick={(r) => setDrawerId(r.id)}
      />

      {/* 线索详情抽屉 */}
      <DetailDrawer
        open={Boolean(drawerId)}
        onOpenChange={(open) => {
          if (!open) {
            setDrawerId(null);
            if (searchParams.has('leadId')) {
              const next = new URLSearchParams(searchParams);
              next.delete('leadId');
              setSearchParams(next, { replace: true });
            }
          }
        }}
        title={drawerDetail?.name ?? '线索详情'}
        subtitle={
          drawerDetail
            ? `${getCountryLabel(drawerDetail.countryCode)} · 负责人：${drawerDetail.ownerUserName || `#${drawerDetail.ownerUserId}`}`
            : undefined
        }
        badges={
          drawerDetail && (
            <StatusBadge
              label={
                LEAD_STATUS_LABELS[drawerDetail.status] ?? String(drawerDetail.status)
              }
              tone={STATUS_TONE[drawerDetail.status] ?? 'default'}
            />
          )
        }
        actions={
          drawerDetail && (
            <>
              {canTransform && (drawerDetail.status === 0 || drawerDetail.status === 1) && (
                <Button size="sm" onClick={() => openTransformModal(drawerDetail)}>
                  <Sparkles className="h-3.5 w-3.5" />
                  查重并转客户
                </Button>
              )}
              {canUpdate && (drawerDetail.status === 0 || drawerDetail.status === 1) && (
                <Button
                  size="sm"
                  variant="outline"
                  onClick={() => openEdit(drawerDetail)}
                >
                  <Pencil className="h-3.5 w-3.5" />
                  编辑
                </Button>
              )}
              {canTransfer && (drawerDetail.status === 0 || drawerDetail.status === 1) && (
                <Button
                  size="sm"
                  variant="outline"
                  onClick={() => setTransferTarget(drawerDetail)}
                >
                  <ArrowLeftRight className="h-3.5 w-3.5" />
                  转移
                </Button>
              )}
              {canDisqualify && (drawerDetail.status === 0 || drawerDetail.status === 1) && (
                <Button
                  size="sm"
                  variant="softDanger"
                  onClick={() => setDisqualifyTarget(drawerDetail)}
                >
                  <Ban className="h-3.5 w-3.5" />
                  标记无效
                </Button>
              )}
              {canReopen && drawerDetail.status === 3 && (
                <Button
                  size="sm"
                  variant="outline"
                  disabled={reopenMutation.isPending}
                  onClick={() => reopenMutation.mutate(drawerDetail.id)}
                >
                  <RotateCcw className="h-3.5 w-3.5" />
                  主管恢复
                </Button>
              )}
            </>
          )
        }
      >
        {loadingDrawer || !drawerDetail ? (
          <div className="space-y-3">
            <Skeleton className="h-24 w-full rounded-xl" />
            <Skeleton className="h-44 w-full rounded-xl" />
          </div>
        ) : (
          <Tabs defaultValue="overview" className="space-y-4">
            <TabsList>
              <TabsTrigger value="overview">线索概览</TabsTrigger>
              <TabsTrigger value="follow-ups">跟进记录</TabsTrigger>
            </TabsList>

            <TabsContent value="overview" className="space-y-4">
              {drawerDetail.status === 2 && drawerDetail.customerId && (
                <div className="flex items-center justify-between rounded-xl border border-success/30 bg-success-soft px-4 py-2.5 text-xs text-success">
                  <span>
                    该线索已于 {formatDateTime(drawerDetail.transformTime)} 转化为正式客户
                  </span>
                  <Button
                    size="sm"
                    variant="outline"
                    onClick={() =>
                      navigate(`/customer/profile?customerId=${drawerDetail.customerId}`)
                    }
                  >
                    打开客户 360° <ArrowRight className="h-3.5 w-3.5" />
                  </Button>
                </div>
              )}

              {drawerDetail.status === 3 && (
                <div className="rounded-xl border border-danger/30 bg-danger-soft px-4 py-2.5 text-xs text-danger">
                  无效原因：{drawerDetail.disqualifyReason || '—'}
                </div>
              )}

              <div className="grid grid-cols-2 gap-3 rounded-xl border border-border bg-surface-subtle/40 p-4 text-xs sm:grid-cols-3">
                <div>
                  <div className="text-foreground-subtle">联系人 / 职位</div>
                  <div className="mt-1 font-medium text-foreground">
                    {drawerDetail.contactName || '—'}
                    {drawerDetail.contactTitle ? `（${drawerDetail.contactTitle}）` : ''}
                  </div>
                </div>
                <div>
                  <div className="text-foreground-subtle">邮箱</div>
                  <div className="mt-1 font-mono text-foreground break-all">
                    {drawerDetail.email || '—'}
                  </div>
                </div>
                <div>
                  <div className="text-foreground-subtle">电话 / WhatsApp</div>
                  <div className="mt-1 font-mono text-foreground">
                    {drawerDetail.mobile || drawerDetail.whatsapp || '—'}
                  </div>
                </div>
                <div>
                  <div className="text-foreground-subtle">网址</div>
                  <div className="mt-1 text-foreground">{drawerDetail.website || '—'}</div>
                </div>
                <div>
                  <div className="text-foreground-subtle">来源渠道</div>
                  <div className="mt-1 text-foreground">{drawerDetail.source || '—'}</div>
                </div>
                <div>
                  <div className="text-foreground-subtle">最近跟进</div>
                  <div className="mt-1 tabular-nums text-foreground">
                    {formatDateTime(drawerDetail.contactLastTime)}
                  </div>
                </div>
              </div>

              <div className="rounded-xl border border-border p-4 space-y-1.5">
                <div className="text-xs font-semibold text-foreground">采购意向产品与需求</div>
                <p className="text-xs leading-relaxed text-foreground-muted whitespace-pre-wrap">
                  {drawerDetail.productIntent || '暂无说明'}
                </p>
              </div>

              {drawerDetail.remark && (
                <div className="rounded-xl border border-border p-4 space-y-1.5">
                  <div className="text-xs font-semibold text-foreground">备注</div>
                  <p className="text-xs leading-relaxed text-foreground-muted whitespace-pre-wrap">
                    {drawerDetail.remark}
                  </p>
                </div>
              )}
            </TabsContent>

            <TabsContent value="follow-ups">
              <FollowUpTimelinePanel
                bizType="lead"
                bizId={drawerDetail.id}
                customerId={drawerDetail.customerId}
                customerName={drawerDetail.name}
                readOnly={drawerDetail.status === 2 || drawerDetail.status === 3}
              />
            </TabsContent>
          </Tabs>
        )}
      </DetailDrawer>

      {/* 新建 / 编辑线索弹窗 */}
      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
        <DialogContent className="max-w-xl p-0">
          <DialogHeader>
            <DialogTitle>{editing ? '编辑线索' : '新建外贸线索'}</DialogTitle>
            <DialogDescription>
              先录入潜在线索并持续跟进，核实采购意向后再转化为正式客户档案。
            </DialogDescription>
          </DialogHeader>

          <ScrollArea className="max-h-[72vh]">
            <form onSubmit={form.handleSubmit(onSubmit)} className="space-y-4 px-5 py-4">
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <div className="space-y-1.5 sm:col-span-2">
                  <Label htmlFor="l-name">线索公司 / 名称 *</Label>
                  <Input
                    id="l-name"
                    placeholder="例如：GreenGrid Energy Inc."
                    {...form.register('name')}
                  />
                  {form.formState.errors.name && (
                    <p className="text-xs text-danger">{form.formState.errors.name.message}</p>
                  )}
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="l-cn">联系人姓名</Label>
                  <Input id="l-cn" {...form.register('contactName')} />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="l-ct">职位</Label>
                  <Input id="l-ct" {...form.register('contactTitle')} />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="l-email">邮箱</Label>
                  <Input id="l-email" {...form.register('email')} />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="l-wa">WhatsApp</Label>
                  <Input id="l-wa" {...form.register('whatsapp')} />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="l-mobile">联系电话</Label>
                  <Input id="l-mobile" {...form.register('mobile')} />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="l-web">网址</Label>
                  <Input id="l-web" {...form.register('website')} />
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
                  <Label htmlFor="l-source">来源渠道</Label>
                  <Input id="l-source" placeholder="展会名片 / 独立站" {...form.register('source')} />
                </div>
                {!editing && (
                  <div className="space-y-1.5">
                    <Label>负责人（默认本人）</Label>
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
                  <Label htmlFor="l-next">下次联系时间</Label>
                  <Input
                    id="l-next"
                    type="datetime-local"
                    {...form.register('contactNextTime')}
                  />
                </div>
                <div className="space-y-1.5 sm:col-span-2">
                  <Label htmlFor="l-intent">采购意向说明</Label>
                  <Textarea id="l-intent" rows={2} {...form.register('productIntent')} />
                </div>
                <div className="space-y-1.5 sm:col-span-2">
                  <Label htmlFor="l-remark">备注</Label>
                  <Textarea id="l-remark" rows={2} {...form.register('remark')} />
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
          </ScrollArea>
        </DialogContent>
      </Dialog>

      {/* 一键转客户弹窗（含查重提示） */}
      <Dialog
        open={Boolean(transformTarget)}
        onOpenChange={(open) => !open && setTransformTarget(null)}
      >
        <DialogContent className="max-w-lg p-0">
          <DialogHeader>
            <DialogTitle className="flex items-center gap-2">
              <Sparkles className="h-4 w-4 text-primary-text" />
              线索一键转客户 · {transformTarget?.name}
            </DialogTitle>
            <DialogDescription>
              将在同一事务中新建私海客户与首位主联系人，并自动迁移本线索下的全部历史跟进记录。
            </DialogDescription>
          </DialogHeader>

          <div className="space-y-4 px-5 py-4">
            {/* 自动查重面板 */}
            <div className="space-y-2">
              <div className="text-xs font-semibold text-foreground">转化前防撞单查重</div>
              {loadingDups ? (
                <Skeleton className="h-12 w-full rounded-lg" />
              ) : dupMatches.length === 0 ? (
                <div className="flex items-center gap-2 rounded-xl border border-success/25 bg-success-soft px-3.5 py-2.5 text-xs text-success">
                  <CheckCircle2 className="h-4 w-4 shrink-0" />
                  <span>未检测到重复客户，可安全转化建档。</span>
                </div>
              ) : (
                <div className="space-y-1.5 rounded-xl border border-warning/30 bg-warning-soft/50 p-3 text-xs">
                  <div className="flex items-center gap-1.5 font-semibold text-danger">
                    <AlertTriangle className="h-4 w-4 shrink-0" />
                    命中 {dupMatches.length} 条疑似重复记录（其中精确命中 {exactDupCount} 条）
                  </div>
                  {dupMatches.map((m, idx) => (
                    <div
                      key={`${m.customerId}-${idx}`}
                      className="rounded-lg bg-surface/80 px-2.5 py-1.5 text-foreground-muted"
                    >
                      <span className="font-medium text-foreground">{m.customerName}</span> ·{' '}
                      {m.ownershipState === 'POOL'
                        ? '在公海（请去公海领取）'
                        : `负责人：${m.ownerNickname ?? '同事'}`}
                      {' · '}
                      <span className="font-mono">{m.maskedMatchedValue}</span>
                    </div>
                  ))}
                </div>
              )}
            </div>

            <div className="space-y-1.5">
              <Label>转化后客户名称</Label>
              <Input
                value={txCustomerName}
                onChange={(e) => setTxCustomerName(e.target.value)}
                placeholder="默认沿用线索名称"
              />
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1.5">
                <Label>初始客户等级</Label>
                <Select value={txLevel} onValueChange={setTxLevel}>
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
              </div>
              <div className="space-y-1.5">
                <Label>初始客户阶段</Label>
                <Select value={txStage} onValueChange={setTxStage}>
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
              </div>
            </div>

            <div className="space-y-1.5">
              <Label>初始客户标签（逗号分隔，可选）</Label>
              <Input
                value={txTags}
                onChange={(e) => setTxTags(e.target.value)}
                placeholder="例如：德国进口商,太阳能"
              />
            </div>
          </div>

          <DialogFooter>
            <Button variant="outline" onClick={() => setTransformTarget(null)}>
              取消
            </Button>
            <Button
              disabled={transformMutation.isPending || exactDupCount > 0}
              onClick={() => transformMutation.mutate()}
            >
              {transformMutation.isPending ? '转化中...' : '确认转化为客户'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 转移线索负责人 */}
      <Dialog
        open={Boolean(transferTarget)}
        onOpenChange={(open) => !open && setTransferTarget(null)}
      >
        <DialogContent className="max-w-md p-0">
          <DialogHeader>
            <DialogTitle>转移线索负责人 · {transferTarget?.name}</DialogTitle>
            <DialogDescription>将未转化的线索分配给其他同事继续跟进。</DialogDescription>
          </DialogHeader>
          <div className="space-y-2 px-5 py-4">
            <Label>目标负责人 *</Label>
            <UserSelect
              value={transferUserId}
              onChange={setTransferUserId}
              placeholder="请选择接收员工"
            />
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setTransferTarget(null)}>
              取消
            </Button>
            <Button
              disabled={!transferUserId || transferMutation.isPending}
              onClick={() => transferMutation.mutate()}
            >
              确认转移
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={Boolean(disqualifyTarget)}
        onOpenChange={(open) => !open && setDisqualifyTarget(null)}
        title="标记线索为无效"
        description={`标记「${disqualifyTarget?.name}」为无效线索（仅主管后续可恢复）。`}
        confirmLabel="确认标记无效"
        destructive
        withReason
        reasonRequired
        reasonLabel="无效原因"
        reasonPlaceholder="例如：非目标采购商 / 联系方式无效"
        loading={disqualifyMutation.isPending}
        onConfirm={(reason) => disqualifyMutation.mutate(reason)}
      />

      <ConfirmDialog
        open={Boolean(deleting)}
        onOpenChange={(open) => !open && setDeleting(null)}
        title="确认删除线索"
        description={`确定要删除线索「${deleting?.name}」吗？`}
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
        title="批量导入外贸线索"
        description="适合批量导入展会名片、海关线索或表单名单；若命中系统已有客户会给出温和查重提示，默认不阻断线索入库"
        templateUrl="/admin-api/lead/import/template"
        templateFilename="lead-import-template.csv"
        previewUrl="/admin-api/lead/import/preview"
        commitUrl="/admin-api/lead/import/commit"
        columns={[
          { key: 'name', label: '公司/线索名' },
          { key: 'contactName', label: '联系人' },
          { key: 'contactEmail', label: '邮箱' },
          { key: 'countryCode', label: '国家' },
          { key: 'source', label: '来源' },
        ]}
        onImported={invalidateAll}
      />
    </div>
  );
}
