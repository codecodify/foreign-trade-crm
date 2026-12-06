import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { ColumnDef } from '@tanstack/react-table';
import {
  AlertTriangle,
  ArrowLeftRight,
  ArrowRight,
  Building2,
  Eye,
  FileText,
  Kanban,
  ListFilter,
  Package,
  Pencil,
  Plus,
  RotateCcw,
  Trash2,
  TrendingUp,
} from 'lucide-react';
import { useEffect, useMemo, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { toast } from 'sonner';
import { ConfirmDialog } from '@/components/common/ConfirmDialog';
import { DataTable } from '@/components/common/DataTable';
import { DetailDrawer } from '@/components/common/DetailDrawer';
import { EmptyState } from '@/components/common/EmptyState';
import { FilterBar } from '@/components/common/FilterBar';
import { PageHeader } from '@/components/common/PageHeader';
import { StatusBadge } from '@/components/common/StatusBadge';
import { UserSelect } from '@/components/common/UserSelect';
import { Badge } from '@/components/ui/badge';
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
import { Textarea } from '@/components/ui/textarea';
import { buildPatchPayload } from '@/core/api/patch';
import { useAuthStore } from '@/core/auth/auth-store';
import { hasPermission } from '@/core/auth/permission';
import {
  COMMON_CURRENCIES,
  formatCurrency,
  formatDate,
  formatDateTime,
  formatRelative,
} from '@/core/utils/format';
import { cn } from '@/lib/utils';
import { FollowUpTimelinePanel } from '@/modules/activity/FollowUpTimelinePanel';
import { customerApi } from '@/modules/customer/api';
import { productApi } from '@/modules/product/api';
import { opportunityApi } from './api';
import {
  OPPORTUNITY_STAGES,
  calcWeightedAmount,
  getStageMeta,
  getStagnantDays,
  isLoseReasonRequired,
  isOpportunityStagnant,
  isStageClosed,
} from './stage-helpers';
import type { OpportunityItem, OpportunityItemEntry } from './types';

interface DraftLineItem {
  key: string;
  productId: string;
  quantity: number;
  unitPrice: string;
  remark: string;
}

interface OpportunityFormState {
  name: string;
  customerId: string;
  contactId: string;
  stage: string;
  winRate: string;
  currency: string;
  expectedAmount: string;
  expectedCloseDate: string;
  ownerUserId: string | null;
  remark: string;
}

const DEFAULT_FORM_STATE: OpportunityFormState = {
  name: '',
  customerId: '',
  contactId: '',
  stage: 'REQUIREMENT_CONFIRM',
  winRate: '10',
  currency: 'USD',
  expectedAmount: '',
  expectedCloseDate: '',
  ownerUserId: null,
  remark: '',
};

function createDraftRowKey(): string {
  return `${Date.now()}_${Math.random().toString(36).slice(2, 8)}`;
}

export function OpportunityPage() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [searchParams, setSearchParams] = useSearchParams();
  const perms = useAuthStore((s) => s.userInfo?.permissions);

  const canCreate = hasPermission(perms, 'opportunity:opportunity:create');
  const canUpdate = hasPermission(perms, 'opportunity:opportunity:update');
  const canAdvance = hasPermission(perms, 'opportunity:opportunity:advance-stage');
  const canReopen = hasPermission(perms, 'opportunity:opportunity:reopen');
  const canTransfer = hasPermission(perms, 'opportunity:opportunity:transfer');
  const canDelete = hasPermission(perms, 'opportunity:opportunity:delete');
  const canCreateQuotation = hasPermission(perms, 'quotation:quotation:create');

  // 视图模式与筛选
  const [viewMode, setViewMode] = useState<'kanban' | 'table'>('kanban');
  const [pageNo, setPageNo] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [keyword, setKeyword] = useState('');
  const [stageFilter, setStageFilter] = useState<string>('ALL');
  const [ownerFilter, setOwnerFilter] = useState<string | null>(null);
  const [customerFilter, setCustomerFilter] = useState<string>(
    () => searchParams.get('customerId') ?? '',
  );

  // 详情抽屉
  const [detailId, setDetailId] = useState<string | null>(null);

  // 新建 / 编辑资料弹窗
  const [formOpen, setFormOpen] = useState(false);
  const [editingOpp, setEditingOpp] = useState<OpportunityItem | null>(null);
  const [formState, setFormState] = useState<OpportunityFormState>(DEFAULT_FORM_STATE);
  const [createItems, setCreateItems] = useState<DraftLineItem[]>([]);

  // 替换产品明细弹窗
  const [itemsModalOpp, setItemsModalOpp] = useState<OpportunityItem | null>(null);
  const [replaceDraftItems, setReplaceDraftItems] = useState<DraftLineItem[]>([]);

  // 阶段推进弹窗
  const [advanceOpp, setAdvanceOpp] = useState<OpportunityItem | null>(null);
  const [targetStage, setTargetStage] = useState<string>('QUOTED');
  const [advanceWinRate, setAdvanceWinRate] = useState<string>('30');
  const [loseReason, setLoseReason] = useState('');

  // 重开 / 转移 / 删除
  const [reopenOpp, setReopenOpp] = useState<OpportunityItem | null>(null);
  const [transferOpp, setTransferOpp] = useState<OpportunityItem | null>(null);
  const [transferUserId, setTransferUserId] = useState<string | null>(null);
  const [deleteOpp, setDeleteOpp] = useState<OpportunityItem | null>(null);

  useEffect(() => {
    const queryOppId = searchParams.get('opportunityId');
    if (queryOppId) {
      setDetailId(queryOppId);
    }
  }, [searchParams]);

  // 主分页/看板查询
  const effectivePageNo = viewMode === 'kanban' ? 1 : pageNo;
  const effectivePageSize = viewMode === 'kanban' ? 100 : pageSize;

  const pageQuery = useQuery({
    queryKey: [
      'opportunity',
      'page',
      {
        viewMode,
        pageNo: effectivePageNo,
        pageSize: effectivePageSize,
        keyword,
        stageFilter,
        ownerFilter,
        customerFilter,
      },
    ],
    queryFn: () =>
      opportunityApi.pageOpportunities({
        pageNo: effectivePageNo,
        pageSize: effectivePageSize,
        keyword: keyword.trim() || undefined,
        stage: stageFilter === 'ALL' ? undefined : stageFilter,
        ownerUserId: ownerFilter || undefined,
        customerId: customerFilter.trim() || undefined,
      }),
  });

  // 详情查询
  const detailQuery = useQuery({
    queryKey: ['opportunity', 'detail', detailId],
    queryFn: () => opportunityApi.getOpportunity(detailId!),
    enabled: Boolean(detailId),
  });

  // 下拉基础数据：私海客户、启用产品、当前客户联系人
  const customersQuery = useQuery({
    queryKey: ['customer', 'lookup-private'],
    queryFn: () => customerApi.pageCustomers({ pageNo: 1, pageSize: 100, sceneType: 'ALL' }),
    enabled: formOpen,
  });

  const productsQuery = useQuery({
    queryKey: ['product', 'lookup-active'],
    queryFn: () => productApi.pageProducts({ pageNo: 1, pageSize: 100, status: 0 }),
    enabled: formOpen || Boolean(itemsModalOpp),
  });

  const activeCustomerIdForContacts = editingOpp
    ? editingOpp.customerId
    : formOpen
      ? formState.customerId
      : '';

  const contactsQuery = useQuery({
    queryKey: ['customer', 'contacts', activeCustomerIdForContacts],
    queryFn: () => customerApi.listContactsByCustomer(activeCustomerIdForContacts),
    enabled: Boolean(activeCustomerIdForContacts),
  });

  const invalidateOpportunities = () => {
    void queryClient.invalidateQueries({ queryKey: ['opportunity'] });
  };

  // KPI 汇总（基于当前返回列表）
  const kpiSummary = useMemo(() => {
    const list = pageQuery.data?.list ?? [];
    const active = list.filter((item) => !isStageClosed(item.stage));
    const won = list.filter((item) => item.stage === 'WON');
    const stagnant = list.filter((item) =>
      isOpportunityStagnant(item.lastActivityTime, item.stage),
    );
    const totalExpected = active.reduce((acc, item) => acc + Number(item.expectedAmount || 0), 0);
    const totalWeighted = active.reduce((acc, item) => acc + Number(item.weightedAmount || 0), 0);
    return {
      totalCount: pageQuery.data?.total ?? list.length,
      activeCount: active.length,
      wonCount: won.length,
      stagnantCount: stagnant.length,
      totalExpected,
      totalWeighted,
    };
  }, [pageQuery.data]);

  // 看板按阶段分组
  const kanbanBuckets = useMemo(() => {
    const list = pageQuery.data?.list ?? [];
    const map = new Map<string, OpportunityItem[]>();
    for (const s of OPPORTUNITY_STAGES) {
      map.set(s.code, []);
    }
    for (const item of list) {
      const bucket = map.get(item.stage);
      if (bucket) {
        bucket.push(item);
      } else {
        map.get('REQUIREMENT_CONFIRM')?.push(item);
      }
    }
    return map;
  }, [pageQuery.data]);

  const productMap = useMemo(() => {
    const map = new Map<string, { sku: string; name: string; basePrice: number; unit: string | null }>();
    for (const p of productsQuery.data?.list ?? []) {
      map.set(p.id, {
        sku: p.sku,
        name: p.name,
        basePrice: Number(p.basePrice ?? 0),
        unit: p.unit,
      });
    }
    return map;
  }, [productsQuery.data]);

  const calcDraftTotal = (rows: DraftLineItem[]): number => {
    return rows.reduce((sum, row) => {
      if (!row.productId || !Number.isFinite(row.quantity) || row.quantity <= 0) {
        return sum;
      }
      const fallbackPrice = productMap.get(row.productId)?.basePrice ?? 0;
      const unitPrice =
        row.unitPrice.trim() !== '' && Number.isFinite(Number(row.unitPrice))
          ? Number(row.unitPrice)
          : fallbackPrice;
      return sum + row.quantity * unitPrice;
    }, 0);
  };

  const toItemEntries = (rows: DraftLineItem[]): OpportunityItemEntry[] => {
    const valid = rows.filter((r) => r.productId && Number(r.quantity) > 0);
    const seen = new Set<string>();
    for (const r of valid) {
      if (seen.has(r.productId)) {
        throw new Error('意向产品明细中存在重复产品，请合并数量后再保存');
      }
      seen.add(r.productId);
    }
    return valid.map((r) => ({
      productId: r.productId,
      quantity: Math.floor(Number(r.quantity)),
      unitPrice: r.unitPrice.trim() ? Number(r.unitPrice) : undefined,
      remark: r.remark.trim() || undefined,
    }));
  };

  const createMutation = useMutation({
    mutationFn: async () => {
      if (!formState.name.trim()) {
        throw new Error('请输入商机名称');
      }
      if (!formState.customerId) {
        throw new Error('请选择关联客户');
      }
      const items = toItemEntries(createItems);
      const parsedWinRate =
        formState.winRate.trim() !== '' ? Number(formState.winRate) : undefined;
      if (
        parsedWinRate !== undefined &&
        (!Number.isInteger(parsedWinRate) || parsedWinRate < 0 || parsedWinRate > 100)
      ) {
        throw new Error('赢率需为 0~100 整数');
      }
      const parsedExpected =
        formState.expectedAmount.trim() !== '' ? Number(formState.expectedAmount) : undefined;
      if (parsedExpected !== undefined && (!Number.isFinite(parsedExpected) || parsedExpected < 0)) {
        throw new Error('预计金额不能为负数');
      }
      return opportunityApi.createOpportunity({
        name: formState.name.trim(),
        customerId: formState.customerId,
        contactId: formState.contactId || undefined,
        stage: formState.stage || 'REQUIREMENT_CONFIRM',
        winRate: parsedWinRate,
        currency: formState.currency || 'USD',
        expectedAmount: parsedExpected,
        expectedCloseDate: formState.expectedCloseDate || undefined,
        ownerUserId: formState.ownerUserId || undefined,
        remark: formState.remark.trim() || undefined,
        items: items.length > 0 ? items : undefined,
      });
    },
    onSuccess: () => {
      toast.success('商机已创建');
      setFormOpen(false);
      invalidateOpportunities();
    },
    onError: (err) => {
      if (err instanceof Error) toast.error(err.message);
    },
  });

  const updateMutation = useMutation({
    mutationFn: async () => {
      if (!editingOpp) return;
      if (!formState.name.trim()) {
        throw new Error('请输入商机名称');
      }
      const parsedWinRate = Number(formState.winRate);
      if (!Number.isInteger(parsedWinRate) || parsedWinRate < 0 || parsedWinRate > 100) {
        throw new Error('赢率需为 0~100 整数');
      }
      const parsedAmount = Number(formState.expectedAmount);
      if (!Number.isFinite(parsedAmount) || parsedAmount < 0) {
        throw new Error('预计金额需为非负数字');
      }
      const initial = {
        name: editingOpp.name,
        contactId: editingOpp.contactId ?? '',
        currency: editingOpp.currency,
        expectedAmount: Number(editingOpp.expectedAmount ?? 0),
        winRate: Number(editingOpp.winRate ?? 0),
        expectedCloseDate: editingOpp.expectedCloseDate ?? '',
        remark: editingOpp.remark ?? '',
      };
      const current = {
        name: formState.name.trim(),
        contactId: formState.contactId,
        currency: formState.currency || 'USD',
        expectedAmount: parsedAmount,
        winRate: parsedWinRate,
        expectedCloseDate: formState.expectedCloseDate,
        remark: formState.remark.trim(),
      };
      const patch = buildPatchPayload(editingOpp.id, initial, current, {
        nullableFields: ['contactId', 'expectedCloseDate', 'remark'],
      });
      if (Object.keys(patch).length <= 1) {
        return;
      }
      return opportunityApi.updateOpportunity(patch);
    },
    onSuccess: () => {
      toast.success('商机资料已更新');
      setFormOpen(false);
      invalidateOpportunities();
    },
    onError: (err) => {
      if (err instanceof Error) toast.error(err.message);
    },
  });

  const replaceItemsMutation = useMutation({
    mutationFn: async () => {
      if (!itemsModalOpp) return;
      const items = toItemEntries(replaceDraftItems);
      return opportunityApi.replaceItems({
        opportunityId: itemsModalOpp.id,
        items,
      });
    },
    onSuccess: () => {
      toast.success('意向产品明细已更新并同步预计金额');
      setItemsModalOpp(null);
      invalidateOpportunities();
    },
    onError: (err) => {
      if (err instanceof Error) toast.error(err.message);
    },
  });

  const advanceMutation = useMutation({
    mutationFn: async () => {
      if (!advanceOpp) return;
      if (isLoseReasonRequired(targetStage) && !loseReason.trim()) {
        throw new Error('输单或无效原因不能为空');
      }
      const targetMeta = getStageMeta(targetStage);
      const parsedWinRate =
        !targetMeta.closed && advanceWinRate.trim() !== '' ? Number(advanceWinRate) : undefined;
      if (
        parsedWinRate !== undefined &&
        (!Number.isInteger(parsedWinRate) || parsedWinRate < 0 || parsedWinRate > 100)
      ) {
        throw new Error('赢率需为 0~100 整数');
      }
      return opportunityApi.advanceStage({
        id: advanceOpp.id,
        targetStage,
        winRate: parsedWinRate,
        loseReason: isLoseReasonRequired(targetStage) ? loseReason.trim() : undefined,
      });
    },
    onSuccess: () => {
      toast.success('商机阶段已推进');
      setAdvanceOpp(null);
      invalidateOpportunities();
    },
    onError: (err) => {
      if (err instanceof Error) toast.error(err.message);
    },
  });

  const reopenMutation = useMutation({
    mutationFn: (id: string) => opportunityApi.reopenOpportunity(id),
    onSuccess: () => {
      toast.success('商机已重开至谈判阶段');
      setReopenOpp(null);
      invalidateOpportunities();
    },
  });

  const transferMutation = useMutation({
    mutationFn: () => {
      if (!transferOpp || !transferUserId) {
        throw new Error('请选择目标负责人');
      }
      return opportunityApi.transferOpportunity({
        id: transferOpp.id,
        targetOwnerUserId: transferUserId,
      });
    },
    onSuccess: () => {
      toast.success('商机负责人已转移');
      setTransferOpp(null);
      setTransferUserId(null);
      invalidateOpportunities();
    },
    onError: (err) => {
      if (err instanceof Error) toast.error(err.message);
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => opportunityApi.deleteOpportunity(id),
    onSuccess: () => {
      toast.success('商机已删除');
      if (deleteOpp && detailId === deleteOpp.id) {
        setDetailId(null);
      }
      setDeleteOpp(null);
      invalidateOpportunities();
    },
  });

  const openCreateDialog = () => {
    setEditingOpp(null);
    setFormState({
      ...DEFAULT_FORM_STATE,
      customerId: customerFilter || '',
    });
    setCreateItems([]);
    setFormOpen(true);
  };

  const openEditDialog = (opp: OpportunityItem) => {
    setEditingOpp(opp);
    setFormState({
      name: opp.name,
      customerId: opp.customerId,
      contactId: opp.contactId ?? '',
      stage: opp.stage,
      winRate: String(opp.winRate),
      currency: opp.currency || 'USD',
      expectedAmount: String(opp.expectedAmount ?? 0),
      expectedCloseDate: opp.expectedCloseDate ?? '',
      ownerUserId: opp.ownerUserId,
      remark: opp.remark ?? '',
    });
    setCreateItems([]);
    setFormOpen(true);
  };

  const openReplaceItemsDialog = (opp: OpportunityItem) => {
    setItemsModalOpp(opp);
    setReplaceDraftItems(
      (opp.items ?? []).map((item) => ({
        key: item.id || createDraftRowKey(),
        productId: item.productId,
        quantity: item.quantity,
        unitPrice: String(item.unitPrice),
        remark: item.remark ?? '',
      })),
    );
  };

  const openAdvanceDialog = (opp: OpportunityItem) => {
    const candidates = OPPORTUNITY_STAGES.filter((s) => s.code !== opp.stage);
    const currentIdx = OPPORTUNITY_STAGES.findIndex((s) => s.code === opp.stage);
    const byIndex = currentIdx >= 0 ? OPPORTUNITY_STAGES[currentIdx + 1] : undefined;
    const nextCandidate =
      byIndex && byIndex.code !== opp.stage ? byIndex : candidates[0];
    if (!nextCandidate) return;
    setAdvanceOpp(opp);
    setTargetStage(nextCandidate.code);
    setAdvanceWinRate(String(nextCandidate.defaultWinRate));
    setLoseReason('');
  };

  const handleCloseDetail = (open: boolean) => {
    if (!open) {
      setDetailId(null);
      if (searchParams.has('opportunityId')) {
        const next = new URLSearchParams(searchParams);
        next.delete('opportunityId');
        setSearchParams(next, { replace: true });
      }
    }
  };

  const columns = useMemo<ColumnDef<OpportunityItem>[]>(
    () => [
      {
        accessorKey: 'name',
        header: '商机名称 / 客户',
        cell: ({ row }) => {
          const opp = row.original;
          const stagnant = isOpportunityStagnant(opp.lastActivityTime, opp.stage);
          const days = getStagnantDays(opp.lastActivityTime);
          return (
            <div className="min-w-[200px] space-y-0.5">
              <div className="flex items-center gap-1.5">
                <span className="font-medium text-foreground">{opp.name}</span>
                {stagnant && (
                  <StatusBadge
                    tone="warning"
                    label={`停滞 ${days ?? 0}天`}
                    className="text-[10px]"
                  />
                )}
              </div>
              <div className="flex items-center gap-1.5 text-xs text-foreground-muted">
                <Building2 className="h-3 w-3 shrink-0" />
                <span className="truncate">{opp.customerName || `客户 #${opp.customerId}`}</span>
                {opp.contactName && <span>· {opp.contactName}</span>}
              </div>
            </div>
          );
        },
      },
      {
        accessorKey: 'stage',
        header: '阶段 / 赢率',
        cell: ({ row }) => {
          const opp = row.original;
          const meta = getStageMeta(opp.stage);
          return (
            <div className="flex items-center gap-2">
              <StatusBadge tone={meta.tone} label={meta.label} />
              <span className="text-xs font-medium tabular-nums text-foreground-muted">
                {opp.winRate}%
              </span>
            </div>
          );
        },
      },
      {
        accessorKey: 'expectedAmount',
        header: '预计金额 / 加权预测',
        cell: ({ row }) => {
          const opp = row.original;
          return (
            <div className="space-y-0.5 text-xs tabular-nums">
              <div className="font-medium text-foreground">
                {formatCurrency(opp.expectedAmount, opp.currency)}
              </div>
              <div className="text-foreground-muted">
                加权 {formatCurrency(opp.weightedAmount, opp.currency)}
              </div>
            </div>
          );
        },
      },
      {
        accessorKey: 'expectedCloseDate',
        header: '预计成交日',
        cell: ({ row }) => (
          <span className="text-xs text-foreground-muted tabular-nums">
            {formatDate(row.original.expectedCloseDate)}
          </span>
        ),
      },
      {
        accessorKey: 'ownerUserName',
        header: '负责人 / 最近活动',
        cell: ({ row }) => {
          const opp = row.original;
          return (
            <div className="space-y-0.5 text-xs">
              <div className="text-foreground">{opp.ownerUserName || `用户 #${opp.ownerUserId}`}</div>
              <div className="text-foreground-subtle">{formatRelative(opp.lastActivityTime)}</div>
            </div>
          );
        },
      },
      {
        id: 'actions',
        header: '操作',
        cell: ({ row }) => {
          const opp = row.original;
          const closed = isStageClosed(opp.stage);
          return (
            <div
              className="flex items-center gap-1"
              onClick={(e) => e.stopPropagation()}
            >
              <Button
                variant="ghost"
                size="sm"
                className="h-7 px-2 text-xs"
                onClick={() => setDetailId(opp.id)}
              >
                <Eye className="h-3.5 w-3.5" />
                详情
              </Button>
              {!closed && canAdvance && (
                <Button
                  variant="ghost"
                  size="sm"
                  className="h-7 px-2 text-xs text-primary-text"
                  onClick={() => openAdvanceDialog(opp)}
                >
                  <ArrowRight className="h-3.5 w-3.5" />
                  推进
                </Button>
              )}
              {!closed && canUpdate && (
                <Button
                  variant="ghost"
                  size="sm"
                  className="h-7 px-2 text-xs"
                  onClick={() => openEditDialog(opp)}
                >
                  <Pencil className="h-3.5 w-3.5" />
                </Button>
              )}
              {closed && canReopen && (
                <Button
                  variant="ghost"
                  size="sm"
                  className="h-7 px-2 text-xs"
                  onClick={() => setReopenOpp(opp)}
                >
                  <RotateCcw className="h-3.5 w-3.5" />
                  重开
                </Button>
              )}
            </div>
          );
        },
      },
    ],
    [canAdvance, canReopen, canUpdate],
  );

  const detailOpp = detailQuery.data;
  const detailClosed = detailOpp ? isStageClosed(detailOpp.stage) : false;

  return (
    <div className="space-y-4">
      <PageHeader
        title="外贸商机与销售漏斗"
        description="按阶段推进外贸项目、跟踪加权业绩预测与 14 天停滞预警，并支持直接发起正式报价"
        actions={
          <div className="flex items-center gap-2">
            <div className="inline-flex rounded-lg border border-border bg-surface p-0.5">
              <Button
                variant={viewMode === 'kanban' ? 'default' : 'ghost'}
                size="sm"
                className="h-7 px-2.5 text-xs"
                onClick={() => setViewMode('kanban')}
              >
                <Kanban className="h-3.5 w-3.5" />
                漏斗看板
              </Button>
              <Button
                variant={viewMode === 'table' ? 'default' : 'ghost'}
                size="sm"
                className="h-7 px-2.5 text-xs"
                onClick={() => setViewMode('table')}
              >
                <ListFilter className="h-3.5 w-3.5" />
                列表视图
              </Button>
            </div>
            {canCreate && (
              <Button size="sm" onClick={openCreateDialog}>
                <Plus className="h-4 w-4" />
                新建商机
              </Button>
            )}
          </div>
        }
      />

      {/* 漏斗 KPI 摘要 */}
      <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
        <div className="rounded-xl border border-border bg-surface px-4 py-3">
          <div className="flex items-center justify-between text-xs text-foreground-muted">
            <span>进行中商机（当前列表）</span>
            <TrendingUp className="h-3.5 w-3.5 text-primary-text" />
          </div>
          <div className="mt-1 flex items-baseline gap-2">
            <span className="text-xl font-semibold tabular-nums text-foreground">
              {kpiSummary.activeCount}
            </span>
            <span className="text-xs text-foreground-subtle">/ 共 {kpiSummary.totalCount} 条</span>
          </div>
          <div className="mt-1 text-xs tabular-nums text-foreground-muted">
            预计金额合计：{kpiSummary.totalExpected.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
          </div>
        </div>

        <div className="rounded-xl border border-border bg-surface px-4 py-3">
          <div className="text-xs text-foreground-muted">加权预测金额（当前列表）</div>
          <div className="mt-1 text-xl font-semibold tabular-nums text-primary-text">
            {kpiSummary.totalWeighted.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
          </div>
          <div className="mt-1 text-xs text-foreground-subtle">按阶段赢率折算后的有效预期</div>
        </div>

        <div className="rounded-xl border border-border bg-surface px-4 py-3">
          <div className="text-xs text-foreground-muted">已赢单（当前列表）</div>
          <div className="mt-1 text-xl font-semibold tabular-nums text-emerald-600 dark:text-emerald-400">
            {kpiSummary.wonCount}
          </div>
          <div className="mt-1 text-xs text-foreground-subtle">100% 赢率已成交转化</div>
        </div>

        <div className="rounded-xl border border-border bg-surface px-4 py-3">
          <div className="flex items-center justify-between text-xs text-foreground-muted">
            <span>14 天停滞预警</span>
            <AlertTriangle className="h-3.5 w-3.5 text-amber-500" />
          </div>
          <div
            className={cn(
              'mt-1 text-xl font-semibold tabular-nums',
              kpiSummary.stagnantCount > 0
                ? 'text-amber-600 dark:text-amber-400'
                : 'text-foreground',
            )}
          >
            {kpiSummary.stagnantCount}
          </div>
          <div className="mt-1 text-xs text-foreground-subtle">超过 14 天未更新有效跟进</div>
        </div>
      </div>

      {/* 筛选栏 */}
      <FilterBar
        keyword={keyword}
        onKeywordChange={(val) => {
          setKeyword(val);
          setPageNo(1);
        }}
        keywordPlaceholder="搜索商机名称或备注..."
        onReset={() => {
          setKeyword('');
          setStageFilter('ALL');
          setOwnerFilter(null);
          setCustomerFilter('');
          setPageNo(1);
        }}
      >
        <Select
          value={stageFilter}
          onValueChange={(val) => {
            setStageFilter(val);
            setPageNo(1);
          }}
        >
          <SelectTrigger className="h-8 w-[140px] text-xs">
            <SelectValue placeholder="阶段" />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">全部阶段</SelectItem>
            {OPPORTUNITY_STAGES.map((s) => (
              <SelectItem key={s.code} value={s.code}>
                {s.label} ({s.defaultWinRate}%)
              </SelectItem>
            ))}
          </SelectContent>
        </Select>

        <div className="w-[180px]">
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

      {/* 主体：漏斗看板 vs 列表 */}
      {viewMode === 'kanban' ? (
        pageQuery.isLoading ? (
          <div className="grid grid-cols-1 gap-3 md:grid-cols-3 lg:grid-cols-5">
            {Array.from({ length: 5 }).map((_, i) => (
              <Skeleton key={i} className="h-[420px] w-full rounded-xl" />
            ))}
          </div>
        ) : (pageQuery.data?.list ?? []).length === 0 ? (
          <EmptyState
            title="暂无符合条件的商机"
            description="点击右上角「新建商机」，将线索推进为具体产品采购项目。"
            action={
              canCreate ? (
                <Button size="sm" onClick={openCreateDialog}>
                  <Plus className="h-4 w-4" />
                  新建商机
                </Button>
              ) : undefined
            }
          />
        ) : (
          <div className="flex gap-3 overflow-x-auto pb-2">
            {OPPORTUNITY_STAGES.map((stage) => {
              const items = kanbanBuckets.get(stage.code) ?? [];
              const stageExpected = items.reduce(
                (acc, item) => acc + Number(item.expectedAmount || 0),
                0,
              );
              const stageWeighted = items.reduce(
                (acc, item) => acc + Number(item.weightedAmount || 0),
                0,
              );
              return (
                <div
                  key={stage.code}
                  className="flex w-[285px] shrink-0 flex-col rounded-xl border border-border bg-surface-subtle/50"
                >
                  <div className="border-b border-border px-3.5 py-2.5">
                    <div className="flex items-center justify-between gap-2">
                      <div className="flex items-center gap-2">
                        <StatusBadge tone={stage.tone} label={stage.label} />
                        <span className="text-xs text-foreground-subtle tabular-nums">
                          {stage.defaultWinRate}%
                        </span>
                      </div>
                      <Badge variant="outline" className="text-[11px] tabular-nums">
                        {items.length}
                      </Badge>
                    </div>
                    <div className="mt-1.5 flex items-center justify-between text-[11px] text-foreground-muted tabular-nums">
                      <span>预计 {stageExpected.toLocaleString('zh-CN', { maximumFractionDigits: 0 })}</span>
                      <span>加权 {stageWeighted.toLocaleString('zh-CN', { maximumFractionDigits: 0 })}</span>
                    </div>
                  </div>

                  <ScrollArea className="max-h-[560px] flex-1 p-2.5">
                    <div className="space-y-2.5">
                      {items.length === 0 ? (
                        <div className="rounded-lg border border-dashed border-border/70 px-3 py-6 text-center text-xs text-foreground-subtle">
                          暂无商机
                        </div>
                      ) : (
                        items.map((opp) => {
                          const stagnant = isOpportunityStagnant(
                            opp.lastActivityTime,
                            opp.stage,
                          );
                          const days = getStagnantDays(opp.lastActivityTime);
                          return (
                            <div
                              key={opp.id}
                              onClick={() => setDetailId(opp.id)}
                              className="cursor-pointer rounded-lg border border-border bg-surface p-3 shadow-xs transition-colors hover:border-primary/50"
                            >
                              <div className="flex items-start justify-between gap-2">
                                <h4 className="line-clamp-2 text-sm font-medium text-foreground">
                                  {opp.name}
                                </h4>
                                <span className="shrink-0 text-xs font-semibold tabular-nums text-primary-text">
                                  {opp.winRate}%
                                </span>
                              </div>
                              <div className="mt-1.5 flex items-center gap-1 text-xs text-foreground-muted">
                                <Building2 className="h-3 w-3 shrink-0" />
                                <span className="truncate">
                                  {opp.customerName || `客户 #${opp.customerId}`}
                                </span>
                              </div>
                              <div className="mt-2 flex items-baseline justify-between text-xs tabular-nums">
                                <span className="font-semibold text-foreground">
                                  {formatCurrency(opp.expectedAmount, opp.currency)}
                                </span>
                                <span className="text-foreground-subtle">
                                  成交 {formatDate(opp.expectedCloseDate)}
                                </span>
                              </div>
                              <div className="mt-2.5 flex items-center justify-between gap-2 border-t border-border/60 pt-2">
                                <div className="flex items-center gap-1.5 text-[11px] text-foreground-subtle">
                                  <span className="truncate max-w-[90px]">
                                    {opp.ownerUserName || `#${opp.ownerUserId}`}
                                  </span>
                                  {stagnant && (
                                    <StatusBadge
                                      tone="warning"
                                      label={`停滞 ${days ?? 0}d`}
                                      className="text-[10px] px-1.5 py-0"
                                    />
                                  )}
                                </div>
                                {!stage.closed && canAdvance && (
                                  <Button
                                    variant="ghost"
                                    size="sm"
                                    className="h-6 px-2 text-[11px] text-primary-text"
                                    onClick={(e) => {
                                      e.stopPropagation();
                                      openAdvanceDialog(opp);
                                    }}
                                  >
                                    推进
                                  </Button>
                                )}
                              </div>
                            </div>
                          );
                        })
                      )}
                    </div>
                  </ScrollArea>
                </div>
              );
            })}
          </div>
        )
      ) : (
        <DataTable
          data={pageQuery.data?.list ?? []}
          columns={columns}
          total={pageQuery.data?.total ?? 0}
          pageNo={pageNo}
          pageSize={pageSize}
          onPageChange={setPageNo}
          onPageSizeChange={(nextSize) => {
            setPageSize(nextSize);
            setPageNo(1);
          }}
          loading={pageQuery.isLoading}
          getRowId={(row) => row.id}
          onRowClick={(row) => setDetailId(row.id)}
          emptyTitle="暂无商机"
          emptyDescription="点击「新建商机」创建跟进中的销售项目。"
        />
      )}

      {/* 商机详情抽屉 */}
      <DetailDrawer
        open={Boolean(detailId)}
        onOpenChange={handleCloseDetail}
        title={detailOpp?.name ?? '商机详情'}
        subtitle={
          detailOpp
            ? `${detailOpp.customerName || `客户 #${detailOpp.customerId}`}${detailOpp.contactName ? ` · 联系人：${detailOpp.contactName}` : ''}`
            : undefined
        }
        badges={
          detailOpp && (
            <>
              <StatusBadge
                tone={getStageMeta(detailOpp.stage).tone}
                label={`${getStageMeta(detailOpp.stage).label} (${detailOpp.winRate}%)`}
              />
              {isOpportunityStagnant(detailOpp.lastActivityTime, detailOpp.stage) && (
                <StatusBadge
                  tone="warning"
                  label={`停滞 ${getStagnantDays(detailOpp.lastActivityTime) ?? 0} 天`}
                />
              )}
            </>
          )
        }
        actions={
          detailOpp && (
            <div className="flex flex-wrap items-center gap-1.5">
              {canCreateQuotation && (
                <Button
                  size="sm"
                  variant="outline"
                  onClick={() =>
                    navigate(
                      `/quotation?action=create&customerId=${encodeURIComponent(detailOpp.customerId)}&opportunityId=${encodeURIComponent(detailOpp.id)}`,
                    )
                  }
                >
                  <FileText className="h-3.5 w-3.5" />
                  去开报价单
                </Button>
              )}
              {!detailClosed && canAdvance && (
                <Button size="sm" onClick={() => openAdvanceDialog(detailOpp)}>
                  <ArrowRight className="h-3.5 w-3.5" />
                  推进阶段
                </Button>
              )}
              {detailClosed && canReopen && (
                <Button
                  size="sm"
                  variant="outline"
                  onClick={() => setReopenOpp(detailOpp)}
                >
                  <RotateCcw className="h-3.5 w-3.5" />
                  主管重开
                </Button>
              )}
              {!detailClosed && canUpdate && (
                <Button
                  size="sm"
                  variant="outline"
                  onClick={() => openEditDialog(detailOpp)}
                >
                  <Pencil className="h-3.5 w-3.5" />
                  编辑
                </Button>
              )}
              {!detailClosed && canTransfer && (
                <Button
                  size="sm"
                  variant="outline"
                  onClick={() => {
                    setTransferOpp(detailOpp);
                    setTransferUserId(null);
                  }}
                >
                  <ArrowLeftRight className="h-3.5 w-3.5" />
                  转移
                </Button>
              )}
              {canDelete && (
                <Button
                  size="sm"
                  variant="ghost"
                  className="text-red-600 hover:text-red-700"
                  onClick={() => setDeleteOpp(detailOpp)}
                >
                  <Trash2 className="h-3.5 w-3.5" />
                </Button>
              )}
            </div>
          )
        }
      >
        {detailQuery.isLoading ? (
          <div className="space-y-3">
            <Skeleton className="h-24 w-full" />
            <Skeleton className="h-40 w-full" />
          </div>
        ) : detailOpp ? (
          <div className="space-y-6">
            {/* 核心预测指标 */}
            <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
              <div className="rounded-lg border border-border bg-surface-subtle/40 p-3">
                <div className="text-xs text-foreground-muted">预计金额</div>
                <div className="mt-1 text-base font-semibold tabular-nums text-foreground">
                  {formatCurrency(detailOpp.expectedAmount, detailOpp.currency)}
                </div>
              </div>
              <div className="rounded-lg border border-border bg-surface-subtle/40 p-3">
                <div className="text-xs text-foreground-muted">加权预测</div>
                <div className="mt-1 text-base font-semibold tabular-nums text-primary-text">
                  {formatCurrency(detailOpp.weightedAmount, detailOpp.currency)}
                </div>
              </div>
              <div className="rounded-lg border border-border bg-surface-subtle/40 p-3">
                <div className="text-xs text-foreground-muted">预计成交日期</div>
                <div className="mt-1 text-sm font-medium text-foreground tabular-nums">
                  {formatDate(detailOpp.expectedCloseDate)}
                </div>
              </div>
              <div className="rounded-lg border border-border bg-surface-subtle/40 p-3">
                <div className="text-xs text-foreground-muted">最近有效活动</div>
                <div className="mt-1 text-sm font-medium text-foreground">
                  {formatDateTime(detailOpp.lastActivityTime)}
                </div>
              </div>
            </div>

            <div className="grid grid-cols-1 gap-3 rounded-xl border border-border bg-surface p-4 text-sm sm:grid-cols-2">
              <div>
                <span className="text-foreground-muted">负责人：</span>
                <span className="font-medium text-foreground">
                  {detailOpp.ownerUserName || `用户 #${detailOpp.ownerUserId}`}
                </span>
              </div>
              <div>
                <span className="text-foreground-muted">创建时间：</span>
                <span className="text-foreground">{formatDateTime(detailOpp.createTime)}</span>
              </div>
              {detailOpp.closeTime && (
                <div>
                  <span className="text-foreground-muted">关闭时间：</span>
                  <span className="text-foreground">{formatDateTime(detailOpp.closeTime)}</span>
                </div>
              )}
              {detailOpp.loseReason && (
                <div className="sm:col-span-2">
                  <span className="text-foreground-muted">输单 / 无效原因：</span>
                  <span className="text-red-600 dark:text-red-400">{detailOpp.loseReason}</span>
                </div>
              )}
              {detailOpp.remark && (
                <div className="sm:col-span-2">
                  <span className="text-foreground-muted">备注：</span>
                  <span className="text-foreground whitespace-pre-wrap">{detailOpp.remark}</span>
                </div>
              )}
            </div>

            {/* 意向产品明细 */}
            <div className="space-y-2.5">
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-2 text-sm font-semibold text-foreground">
                  <Package className="h-4 w-4 text-primary-text" />
                  意向产品明细 ({detailOpp.items.length})
                </div>
                {!detailClosed && canUpdate && (
                  <Button
                    size="sm"
                    variant="outline"
                    className="h-7 text-xs"
                    onClick={() => openReplaceItemsDialog(detailOpp)}
                  >
                    <Pencil className="h-3 w-3" />
                    编辑产品明细
                  </Button>
                )}
              </div>
              {detailOpp.items.length === 0 ? (
                <div className="rounded-lg border border-dashed border-border p-4 text-center text-xs text-foreground-subtle">
                  尚未关联意向产品明细
                </div>
              ) : (
                <div className="overflow-x-auto rounded-lg border border-border">
                  <table className="w-full text-xs">
                    <thead className="bg-surface-subtle/60 text-foreground-muted">
                      <tr>
                        <th className="px-3 py-2 text-left font-medium">SKU / 产品名</th>
                        <th className="px-3 py-2 text-right font-medium">数量</th>
                        <th className="px-3 py-2 text-right font-medium">单价</th>
                        <th className="px-3 py-2 text-right font-medium">小计</th>
                        <th className="px-3 py-2 text-left font-medium">行备注</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-border">
                      {detailOpp.items.map((item) => (
                        <tr key={item.id}>
                          <td className="px-3 py-2">
                            <div className="font-medium text-foreground">{item.productName}</div>
                            <div className="text-[11px] text-foreground-subtle">{item.sku}</div>
                          </td>
                          <td className="px-3 py-2 text-right tabular-nums">
                            {item.quantity} {item.unit ?? ''}
                          </td>
                          <td className="px-3 py-2 text-right tabular-nums">
                            {formatCurrency(item.unitPrice, detailOpp.currency)}
                          </td>
                          <td className="px-3 py-2 text-right font-medium tabular-nums">
                            {formatCurrency(item.totalPrice, detailOpp.currency)}
                          </td>
                          <td className="px-3 py-2 text-foreground-muted">
                            {item.remark || '—'}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>

            {/* 关联跟进时间线 */}
            <FollowUpTimelinePanel
              bizType="opportunity"
              bizId={detailOpp.id}
              customerId={detailOpp.customerId}
              customerName={detailOpp.customerName ?? undefined}
              readOnly={detailClosed}
            />
          </div>
        ) : (
          <EmptyState title="未找到商机详情" description="该商机可能已被删除或您暂无查看权限。" />
        )}
      </DetailDrawer>

      {/* 新建 / 编辑商机弹窗 */}
      <Dialog open={formOpen} onOpenChange={setFormOpen}>
        <DialogContent className="sm:max-w-2xl max-h-[90vh] overflow-y-auto">
          <DialogHeader>
            <DialogTitle>{editingOpp ? '编辑商机资料' : '新建外贸商机'}</DialogTitle>
            <DialogDescription>
              {editingOpp
                ? '更新进行中商机的名称、联系人、预计成交日或预测金额。阶段推进请使用「推进阶段」。'
                : '选择私海客户并填写商机阶段与预计采购意向，支持同时附带意向产品明细。'}
            </DialogDescription>
          </DialogHeader>

          <div className="space-y-4 py-2">
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
              <div className="space-y-1.5 sm:col-span-2">
                <Label>商机名称 *</Label>
                <Input
                  value={formState.name}
                  onChange={(e) => setFormState((s) => ({ ...s, name: e.target.value }))}
                  placeholder="例如：Acme Solar 5MW 光伏组件 Q3 采购"
                />
              </div>

              {!editingOpp && (
                <div className="space-y-1.5">
                  <Label>关联私海客户 *</Label>
                  <Select
                    value={formState.customerId || '__NONE__'}
                    onValueChange={(val) =>
                      setFormState((s) => ({
                        ...s,
                        customerId: val === '__NONE__' ? '' : val,
                        contactId: '',
                      }))
                    }
                  >
                    <SelectTrigger>
                      <SelectValue placeholder="请选择客户" />
                    </SelectTrigger>
                    <SelectContent>
                      <SelectItem value="__NONE__">请选择客户</SelectItem>
                      {(customersQuery.data?.list ?? []).map((c) => (
                        <SelectItem key={c.id} value={c.id}>
                          {c.name} {c.countryCode ? `(${c.countryCode})` : ''}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                </div>
              )}

              <div className="space-y-1.5">
                <Label>关联联系人（可选）</Label>
                <Select
                  value={formState.contactId || '__NONE__'}
                  onValueChange={(val) =>
                    setFormState((s) => ({ ...s, contactId: val === '__NONE__' ? '' : val }))
                  }
                  disabled={!activeCustomerIdForContacts}
                >
                  <SelectTrigger>
                    <SelectValue placeholder="不指定联系人" />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="__NONE__">不指定联系人</SelectItem>
                    {(contactsQuery.data ?? []).map((ct) => (
                      <SelectItem key={ct.id} value={ct.id}>
                        {ct.name} {ct.title ? `· ${ct.title}` : ''}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>

              {!editingOpp && (
                <div className="space-y-1.5">
                  <Label>初始阶段</Label>
                  <Select
                    value={formState.stage}
                    onValueChange={(val) => {
                      const meta = getStageMeta(val);
                      setFormState((s) => ({
                        ...s,
                        stage: val,
                        winRate: String(meta.defaultWinRate),
                      }));
                    }}
                  >
                    <SelectTrigger>
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      {OPPORTUNITY_STAGES.filter((s) => !s.closed).map((s) => (
                        <SelectItem key={s.code} value={s.code}>
                          {s.label} (默认 {s.defaultWinRate}%)
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                </div>
              )}

              <div className="space-y-1.5">
                <Label>赢率 (%)</Label>
                <Input
                  type="number"
                  min={0}
                  max={100}
                  value={formState.winRate}
                  onChange={(e) => setFormState((s) => ({ ...s, winRate: e.target.value }))}
                />
              </div>

              <div className="space-y-1.5">
                <Label>币种</Label>
                <Select
                  value={formState.currency}
                  onValueChange={(val) => setFormState((s) => ({ ...s, currency: val }))}
                >
                  <SelectTrigger>
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    {COMMON_CURRENCIES.map((c) => (
                      <SelectItem key={c.code} value={c.code}>
                        {c.label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>

              <div className="space-y-1.5">
                <Label>
                  预计金额
                  {!editingOpp && createItems.length > 0 && '（留空则按产品明细自动汇总）'}
                </Label>
                <Input
                  type="number"
                  min={0}
                  step="0.01"
                  value={formState.expectedAmount}
                  onChange={(e) =>
                    setFormState((s) => ({ ...s, expectedAmount: e.target.value }))
                  }
                  placeholder={
                    !editingOpp && createItems.length > 0
                      ? `产品汇总约 ${calcDraftTotal(createItems).toFixed(2)}`
                      : '0.00'
                  }
                />
                {formState.expectedAmount.trim() !== '' && (
                  <p className="text-[11px] text-foreground-subtle">
                    预计加权预测：
                    {formatCurrency(
                      calcWeightedAmount(
                        Number(formState.expectedAmount || 0),
                        Number(formState.winRate || 0),
                      ),
                      formState.currency,
                    )}
                  </p>
                )}
              </div>

              <div className="space-y-1.5">
                <Label>预计成交日期</Label>
                <Input
                  type="date"
                  value={formState.expectedCloseDate}
                  onChange={(e) =>
                    setFormState((s) => ({ ...s, expectedCloseDate: e.target.value }))
                  }
                />
              </div>

              {!editingOpp && (
                <div className="space-y-1.5">
                  <Label>负责人（留空默认自己）</Label>
                  <UserSelect
                    value={formState.ownerUserId}
                    onChange={(id) => setFormState((s) => ({ ...s, ownerUserId: id }))}
                    placeholder="默认当前登录用户"
                  />
                </div>
              )}

              <div className="space-y-1.5 sm:col-span-2">
                <Label>备注</Label>
                <Textarea
                  rows={2}
                  value={formState.remark}
                  onChange={(e) => setFormState((s) => ({ ...s, remark: e.target.value }))}
                  placeholder="补充交期、认证或报价策略要点..."
                />
              </div>
            </div>

            {!editingOpp && (
              <div className="space-y-2.5 rounded-xl border border-border bg-surface-subtle/30 p-3.5">
                <div className="flex items-center justify-between">
                  <span className="text-xs font-medium text-foreground">
                    意向产品明细（可选）
                  </span>
                  <Button
                    type="button"
                    size="sm"
                    variant="outline"
                    className="h-7 text-xs"
                    onClick={() =>
                      setCreateItems((rows) => [
                        ...rows,
                        {
                          key: createDraftRowKey(),
                          productId: '',
                          quantity: 1,
                          unitPrice: '',
                          remark: '',
                        },
                      ])
                    }
                  >
                    <Plus className="h-3 w-3" />
                    添加产品
                  </Button>
                </div>

                {createItems.map((row) => (
                  <div
                    key={row.key}
                    className="grid grid-cols-12 items-center gap-2 rounded-lg border border-border bg-surface p-2"
                  >
                    <div className="col-span-5">
                      <Select
                        value={row.productId || '__NONE__'}
                        onValueChange={(val) => {
                          const pid = val === '__NONE__' ? '' : val;
                          const prod = productMap.get(pid);
                          setCreateItems((list) =>
                            list.map((r) =>
                              r.key === row.key
                                ? {
                                    ...r,
                                    productId: pid,
                                    unitPrice: prod ? String(prod.basePrice) : r.unitPrice,
                                  }
                                : r,
                            ),
                          );
                        }}
                      >
                        <SelectTrigger className="h-8 text-xs">
                          <SelectValue placeholder="选择产品" />
                        </SelectTrigger>
                        <SelectContent>
                          <SelectItem value="__NONE__">选择产品</SelectItem>
                          {(productsQuery.data?.list ?? []).map((p) => (
                            <SelectItem key={p.id} value={p.id}>
                              {p.sku} · {p.name}
                            </SelectItem>
                          ))}
                        </SelectContent>
                      </Select>
                    </div>
                    <div className="col-span-2">
                      <Input
                        type="number"
                        min={1}
                        className="h-8 text-xs"
                        placeholder="数量"
                        value={row.quantity}
                        onChange={(e) => {
                          const qty = Math.max(1, Number(e.target.value) || 1);
                          setCreateItems((list) =>
                            list.map((r) => (r.key === row.key ? { ...r, quantity: qty } : r)),
                          );
                        }}
                      />
                    </div>
                    <div className="col-span-2">
                      <Input
                        type="number"
                        min={0}
                        step="0.01"
                        className="h-8 text-xs"
                        placeholder="单价"
                        value={row.unitPrice}
                        onChange={(e) =>
                          setCreateItems((list) =>
                            list.map((r) =>
                              r.key === row.key ? { ...r, unitPrice: e.target.value } : r,
                            ),
                          )
                        }
                      />
                    </div>
                    <div className="col-span-2">
                      <Input
                        className="h-8 text-xs"
                        placeholder="备注"
                        value={row.remark}
                        onChange={(e) =>
                          setCreateItems((list) =>
                            list.map((r) =>
                              r.key === row.key ? { ...r, remark: e.target.value } : r,
                            ),
                          )
                        }
                      />
                    </div>
                    <div className="col-span-1 flex justify-end">
                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        className="h-7 w-7 p-0 text-red-600"
                        onClick={() =>
                          setCreateItems((list) => list.filter((r) => r.key !== row.key))
                        }
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </Button>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>

          <DialogFooter>
            <Button variant="outline" onClick={() => setFormOpen(false)}>
              取消
            </Button>
            <Button
              disabled={createMutation.isPending || updateMutation.isPending}
              onClick={() => {
                if (editingOpp) {
                  updateMutation.mutate();
                } else {
                  createMutation.mutate();
                }
              }}
            >
              {createMutation.isPending || updateMutation.isPending ? '保存中...' : '保存'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 编辑产品明细弹窗（独立 replace-items） */}
      <Dialog
        open={Boolean(itemsModalOpp)}
        onOpenChange={(open) => {
          if (!open) setItemsModalOpp(null);
        }}
      >
        <DialogContent className="sm:max-w-2xl max-h-[85vh] overflow-y-auto">
          <DialogHeader>
            <DialogTitle>编辑意向产品明细</DialogTitle>
            <DialogDescription>
              保存后会整组替换该商机下的意向产品明细，并按产品明细合计自动同步商机预计金额。
            </DialogDescription>
          </DialogHeader>

          <div className="space-y-3 py-2">
            <div className="flex items-center justify-between">
              <span className="text-xs text-foreground-muted">
                当前明细汇总：{calcDraftTotal(replaceDraftItems).toFixed(2)}{' '}
                {itemsModalOpp?.currency ?? 'USD'}
              </span>
              <Button
                type="button"
                size="sm"
                variant="outline"
                className="h-7 text-xs"
                onClick={() =>
                  setReplaceDraftItems((rows) => [
                    ...rows,
                    {
                      key: createDraftRowKey(),
                      productId: '',
                      quantity: 1,
                      unitPrice: '',
                      remark: '',
                    },
                  ])
                }
              >
                <Plus className="h-3 w-3" />
                添加产品行
              </Button>
            </div>

            {replaceDraftItems.length === 0 ? (
              <div className="rounded-lg border border-dashed border-border p-6 text-center text-xs text-foreground-subtle">
                当前明细为空，保存将清空意向产品并将预计金额归零。
              </div>
            ) : (
              replaceDraftItems.map((row) => (
                <div
                  key={row.key}
                  className="grid grid-cols-12 items-center gap-2 rounded-lg border border-border bg-surface p-2"
                >
                  <div className="col-span-5">
                    <Select
                      value={row.productId || '__NONE__'}
                      onValueChange={(val) => {
                        const pid = val === '__NONE__' ? '' : val;
                        const prod = productMap.get(pid);
                        setReplaceDraftItems((list) =>
                          list.map((r) =>
                            r.key === row.key
                              ? {
                                  ...r,
                                  productId: pid,
                                  unitPrice: prod ? String(prod.basePrice) : r.unitPrice,
                                }
                              : r,
                          ),
                        );
                      }}
                    >
                      <SelectTrigger className="h-8 text-xs">
                        <SelectValue placeholder="选择产品" />
                      </SelectTrigger>
                      <SelectContent>
                        <SelectItem value="__NONE__">选择产品</SelectItem>
                        {(productsQuery.data?.list ?? []).map((p) => (
                          <SelectItem key={p.id} value={p.id}>
                            {p.sku} · {p.name}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  </div>
                  <div className="col-span-2">
                    <Input
                      type="number"
                      min={1}
                      className="h-8 text-xs"
                      value={row.quantity}
                      onChange={(e) => {
                        const qty = Math.max(1, Number(e.target.value) || 1);
                        setReplaceDraftItems((list) =>
                          list.map((r) => (r.key === row.key ? { ...r, quantity: qty } : r)),
                        );
                      }}
                    />
                  </div>
                  <div className="col-span-2">
                    <Input
                      type="number"
                      min={0}
                      step="0.01"
                      className="h-8 text-xs"
                      placeholder="单价"
                      value={row.unitPrice}
                      onChange={(e) =>
                        setReplaceDraftItems((list) =>
                          list.map((r) =>
                            r.key === row.key ? { ...r, unitPrice: e.target.value } : r,
                          ),
                        )
                      }
                    />
                  </div>
                  <div className="col-span-2">
                    <Input
                      className="h-8 text-xs"
                      placeholder="行备注"
                      value={row.remark}
                      onChange={(e) =>
                        setReplaceDraftItems((list) =>
                          list.map((r) =>
                            r.key === row.key ? { ...r, remark: e.target.value } : r,
                          ),
                        )
                      }
                    />
                  </div>
                  <div className="col-span-1 flex justify-end">
                    <Button
                      type="button"
                      variant="ghost"
                      size="sm"
                      className="h-7 w-7 p-0 text-red-600"
                      onClick={() =>
                        setReplaceDraftItems((list) => list.filter((r) => r.key !== row.key))
                      }
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </Button>
                  </div>
                </div>
              ))
            )}
          </div>

          <DialogFooter>
            <Button variant="outline" onClick={() => setItemsModalOpp(null)}>
              取消
            </Button>
            <Button
              disabled={replaceItemsMutation.isPending}
              onClick={() => replaceItemsMutation.mutate()}
            >
              {replaceItemsMutation.isPending ? '保存中...' : '保存产品明细'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 推进商机阶段弹窗 */}
      <Dialog
        open={Boolean(advanceOpp)}
        onOpenChange={(open) => {
          if (!open) setAdvanceOpp(null);
        }}
      >
        <DialogContent className="sm:max-w-md">
          <DialogHeader>
            <DialogTitle>推进商机阶段</DialogTitle>
            <DialogDescription>
              当前商机「{advanceOpp?.name}」处于「
              {getStageMeta(advanceOpp?.stage).label}」。请选择目标阶段并确认赢率。
            </DialogDescription>
          </DialogHeader>

          <div className="space-y-4 py-2">
            <div className="space-y-1.5">
              <Label>目标阶段 *</Label>
              <Select
                value={targetStage}
                onValueChange={(val) => {
                  setTargetStage(val);
                  setAdvanceWinRate(String(getStageMeta(val).defaultWinRate));
                }}
              >
                <SelectTrigger>
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  {OPPORTUNITY_STAGES.filter((s) => s.code !== advanceOpp?.stage).map((s) => (
                    <SelectItem key={s.code} value={s.code}>
                      {s.label} ({s.defaultWinRate}%)
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>

            <div className="space-y-1.5">
              <Label>
                目标赢率 (%)
                {isStageClosed(targetStage) && '（已结束阶段自动锁定）'}
              </Label>
              <Input
                type="number"
                min={0}
                max={100}
                disabled={isStageClosed(targetStage)}
                value={advanceWinRate}
                onChange={(e) => setAdvanceWinRate(e.target.value)}
              />
            </div>

            {isLoseReasonRequired(targetStage) && (
              <div className="space-y-1.5">
                <Label>输单 / 无效原因 *</Label>
                <Textarea
                  rows={3}
                  maxLength={255}
                  value={loseReason}
                  onChange={(e) => setLoseReason(e.target.value)}
                  placeholder="请填写价格竞争、交期原因或客户项目取消等具体说明..."
                />
              </div>
            )}
          </div>

          <DialogFooter>
            <Button variant="outline" onClick={() => setAdvanceOpp(null)}>
              取消
            </Button>
            <Button
              disabled={
                advanceMutation.isPending ||
                (isLoseReasonRequired(targetStage) && !loseReason.trim())
              }
              onClick={() => advanceMutation.mutate()}
            >
              {advanceMutation.isPending ? '提交中...' : '确认推进'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 转移负责人弹窗 */}
      <Dialog
        open={Boolean(transferOpp)}
        onOpenChange={(open) => {
          if (!open) setTransferOpp(null);
        }}
      >
        <DialogContent className="sm:max-w-md">
          <DialogHeader>
            <DialogTitle>转移商机负责人</DialogTitle>
            <DialogDescription>
              将商机「{transferOpp?.name}」分配给团队中的新负责人跟进。
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-2 py-2">
            <Label>目标负责人 *</Label>
            <UserSelect
              value={transferUserId}
              onChange={setTransferUserId}
              excludeUserIds={transferOpp ? [transferOpp.ownerUserId] : undefined}
              placeholder="选择新负责人"
            />
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setTransferOpp(null)}>
              取消
            </Button>
            <Button
              disabled={transferMutation.isPending || !transferUserId}
              onClick={() => transferMutation.mutate()}
            >
              {transferMutation.isPending ? '转移中...' : '确认转移'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 主管重开确认 */}
      <ConfirmDialog
        open={Boolean(reopenOpp)}
        onOpenChange={(open) => {
          if (!open) setReopenOpp(null);
        }}
        title="确认主管重开商机"
        description={`重开后，「${reopenOpp?.name ?? ''}」将从已结束状态恢复至「谈判 (70%)」阶段，可继续编辑与推进报价。`}
        confirmLabel="确认重开"
        loading={reopenMutation.isPending}
        onConfirm={() => {
          if (reopenOpp) reopenMutation.mutate(reopenOpp.id);
        }}
      />

      {/* 删除商机确认 */}
      <ConfirmDialog
        open={Boolean(deleteOpp)}
        onOpenChange={(open) => {
          if (!open) setDeleteOpp(null);
        }}
        title="确认删除商机"
        description={`删除「${deleteOpp?.name ?? ''}」后不可恢复（若已关联报价单将被系统拦截）。`}
        confirmLabel="确认删除"
        destructive
        loading={deleteMutation.isPending}
        onConfirm={() => {
          if (deleteOpp) deleteMutation.mutate(deleteOpp.id);
        }}
      />
    </div>
  );
}
