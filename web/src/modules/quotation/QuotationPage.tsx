import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { ColumnDef } from '@tanstack/react-table';
import dayjs from 'dayjs';
import {
  AlertTriangle,
  Building2,
  Check,
  CheckCircle2,
  ClipboardCheck,
  Eye,
  FileCheck2,
  Pencil,
  Plus,
  Printer,
  RotateCcw,
  Send,
  ShieldAlert,
  Sparkles,
  Trash2,
  XCircle,
} from 'lucide-react';
import { useCallback, useEffect, useMemo, useState } from 'react';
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
import { Tabs, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Textarea } from '@/components/ui/textarea';
import { useAuthStore } from '@/core/auth/auth-store';
import { hasPermission } from '@/core/auth/permission';
import {
  COMMON_CURRENCIES,
  formatCurrency,
  formatDate,
  formatDateTime,
  formatDecimal,
} from '@/core/utils/format';
import { customerApi } from '@/modules/customer/api';
import { BizAttachmentPanel } from '@/modules/infra/BizAttachmentPanel';
import { opportunityApi } from '@/modules/opportunity/api';
import { productApi } from '@/modules/product/api';
import type { ProductItem, QuotePriceEvaluation } from '@/modules/product/types';
import { systemApi } from '@/modules/system/api';
import { QuotationPrintModal } from './QuotationPrintModal';
import { quotationApi } from './api';
import {
  calcLineTotal,
  calcQuotationTotals,
  needsQuotationApproval,
  resolveDefaultExchangeRate,
} from './pricing';
import {
  INCOTERMS,
  QUOTATION_STATUS_LIST,
  getQuotationStatusMeta,
  type QuotationItem,
  type QuotationItemEntry,
} from './types';

interface DraftQuotationLine {
  key: string;
  productId: string;
  quantity: number;
  unitPrice: string;
  remark: string;
  evaluation: QuotePriceEvaluation | null;
  evaluating: boolean;
}

interface QuotationFormState {
  quoteNo: string;
  customerId: string;
  opportunityId: string;
  contactId: string;
  currency: string;
  exchangeRate: string;
  incoterm: string;
  validUntil: string;
  discountPercent: string;
  freightAmount: string;
  insuranceAmount: string;
  ownerUserId: string | null;
  remark: string;
}

function makeRowKey(): string {
  return `${Date.now()}_${Math.random().toString(36).slice(2, 8)}`;
}

function makeDefaultFormState(): QuotationFormState {
  return {
    quoteNo: '',
    customerId: '',
    opportunityId: '',
    contactId: '',
    currency: 'USD',
    exchangeRate: '1',
    incoterm: 'FOB',
    validUntil: dayjs().add(30, 'day').format('YYYY-MM-DD'),
    discountPercent: '0',
    freightAmount: '0',
    insuranceAmount: '0',
    ownerUserId: null,
    remark: '',
  };
}

function createEmptyLine(): DraftQuotationLine {
  return {
    key: makeRowKey(),
    productId: '',
    quantity: 1,
    unitPrice: '',
    remark: '',
    evaluation: null,
    evaluating: false,
  };
}

export function QuotationPage() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [searchParams, setSearchParams] = useSearchParams();
  const perms = useAuthStore((s) => s.userInfo?.permissions);

  const canCreate = hasPermission(perms, 'quotation:quotation:create');
  const canUpdate = hasPermission(perms, 'quotation:quotation:update');
  const canDelete = hasPermission(perms, 'quotation:quotation:delete');
  const canSubmit = hasPermission(perms, 'quotation:quotation:submit');
  const canApprove = hasPermission(perms, 'quotation:quotation:approve');
  const canSend = hasPermission(perms, 'quotation:quotation:send');
  const canConfirm = hasPermission(perms, 'quotation:quotation:confirm');
  const canConvertPi = hasPermission(perms, 'quotation:quotation:convert-pi');
  const canCreateOrder = hasPermission(perms, 'order:order:create');
  const canQueryCurrency = hasPermission(perms, 'system:currency:query');

  // 列表与筛选状态
  const [statusTab, setStatusTab] = useState<string>('ALL');
  const [pageNo, setPageNo] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [keyword, setKeyword] = useState('');
  const [ownerFilter, setOwnerFilter] = useState<string | null>(null);
  const [customerFilter, setCustomerFilter] = useState<string>(
    () => searchParams.get('customerId') ?? '',
  );

  // 详情抽屉与打印弹窗
  const [detailId, setDetailId] = useState<string | null>(null);
  const [printQuotationId, setPrintQuotationId] = useState<string | null>(null);

  // 新建 / 编辑弹窗
  const [formOpen, setFormOpen] = useState(false);
  const [editingQuotation, setEditingQuotation] = useState<QuotationItem | null>(null);
  const [formState, setFormState] = useState<QuotationFormState>(makeDefaultFormState);
  const [lineItems, setLineItems] = useState<DraftQuotationLine[]>([createEmptyLine()]);

  // 流转操作弹窗
  const [submitTarget, setSubmitTarget] = useState<QuotationItem | null>(null);
  const [approveTarget, setApproveTarget] = useState<QuotationItem | null>(null);
  const [rejectTarget, setRejectTarget] = useState<QuotationItem | null>(null);
  const [withdrawTarget, setWithdrawTarget] = useState<QuotationItem | null>(null);
  const [sendTarget, setSendTarget] = useState<QuotationItem | null>(null);
  const [confirmTarget, setConfirmTarget] = useState<QuotationItem | null>(null);
  const [convertPiTarget, setConvertPiTarget] = useState<QuotationItem | null>(null);
  const [customPiNo, setCustomPiNo] = useState('');
  const [deleteTarget, setDeleteTarget] = useState<QuotationItem | null>(null);

  // 基础数据查询
  const pageQuery = useQuery({
    queryKey: [
      'quotation',
      'page',
      { pageNo, pageSize, statusTab, keyword, ownerFilter, customerFilter },
    ],
    queryFn: () =>
      quotationApi.pageQuotations({
        pageNo,
        pageSize,
        customerId: customerFilter.trim() || undefined,
        status: statusTab === 'ALL' ? undefined : Number(statusTab),
        ownerUserId: ownerFilter || undefined,
        keyword: keyword.trim() || undefined,
      }),
  });

  const detailQuery = useQuery({
    queryKey: ['quotation', 'detail', detailId],
    queryFn: () => quotationApi.getQuotation(detailId!),
    enabled: Boolean(detailId),
  });

  const currencyConfigQuery = useQuery({
    queryKey: ['system', 'currency-config'],
    queryFn: () => systemApi.getCurrencyConfig(),
    enabled: canQueryCurrency,
  });

  const customersQuery = useQuery({
    queryKey: ['customer', 'lookup-private'],
    queryFn: () => customerApi.pageCustomers({ pageNo: 1, pageSize: 100, sceneType: 'ALL' }),
    enabled: formOpen,
  });

  const productsQuery = useQuery({
    queryKey: ['product', 'lookup-active'],
    queryFn: () => productApi.pageProducts({ pageNo: 1, pageSize: 100, status: 0 }),
    enabled: formOpen,
  });

  const activeCustomerId = editingQuotation
    ? editingQuotation.customerId
    : formOpen
      ? formState.customerId
      : '';

  const contactsQuery = useQuery({
    queryKey: ['customer', 'contacts', activeCustomerId],
    queryFn: () => customerApi.listContactsByCustomer(activeCustomerId),
    enabled: Boolean(activeCustomerId),
  });

  const customerOpportunitiesQuery = useQuery({
    queryKey: ['opportunity', 'lookup-by-customer', activeCustomerId],
    queryFn: () =>
      opportunityApi.pageOpportunities({
        customerId: activeCustomerId,
        pageNo: 1,
        pageSize: 50,
      }),
    enabled: Boolean(activeCustomerId),
  });

  const productMap = useMemo(() => {
    const map = new Map<string, ProductItem>();
    for (const p of productsQuery.data?.list ?? []) {
      map.set(p.id, p);
    }
    return map;
  }, [productsQuery.data]);

  const runLineEvaluation = useCallback(
    async (
      rowKey: string,
      productId: string,
      quantity: number,
      quotedPrice: number,
      autoSyncRecommended = false,
    ) => {
      if (!productId || !Number.isFinite(quantity) || quantity < 1) {
        return;
      }
      setLineItems((rows) =>
        rows.map((r) => (r.key === rowKey ? { ...r, evaluating: true } : r)),
      );
      try {
        const firstEval = await productApi.evaluatePrice({
          productId,
          quantity: Math.floor(quantity),
          quotedUnitPrice: Math.max(0, Number.isFinite(quotedPrice) ? quotedPrice : 0),
        });

        let finalEval = firstEval;
        if (
          autoSyncRecommended &&
          Number.isFinite(firstEval.recommendedUnitPrice) &&
          firstEval.recommendedUnitPrice !== quotedPrice
        ) {
          finalEval = await productApi.evaluatePrice({
            productId,
            quantity: Math.floor(quantity),
            quotedUnitPrice: firstEval.recommendedUnitPrice,
          });
        }

        setLineItems((rows) =>
          rows.map((r) => {
            if (r.key !== rowKey || r.productId !== productId) {
              return r;
            }
            return {
              ...r,
              evaluating: false,
              evaluation: finalEval,
              unitPrice: autoSyncRecommended
                ? String(finalEval.recommendedUnitPrice)
                : r.unitPrice,
            };
          }),
        );
      } catch {
        setLineItems((rows) =>
          rows.map((r) => (r.key === rowKey ? { ...r, evaluating: false } : r)),
        );
      }
    },
    [],
  );

  // URL 参数联动：打开详情 / 从商机一键带入开单
  useEffect(() => {
    const queryCustomerId = searchParams.get('customerId');
    const action = searchParams.get('action');
    if (queryCustomerId && action !== 'create') {
      setCustomerFilter(queryCustomerId);
      setPageNo(1);
    }

    const queryId = searchParams.get('quotationId');
    if (queryId) {
      setDetailId(queryId);
    }

    if (action === 'create') {
      const paramCustomerId = searchParams.get('customerId') ?? '';
      const paramOppId = searchParams.get('opportunityId') ?? '';
      setEditingQuotation(null);
      setFormState({
        ...makeDefaultFormState(),
        customerId: paramCustomerId,
        opportunityId: paramOppId,
      });
      setLineItems([createEmptyLine()]);
      setFormOpen(true);

      const next = new URLSearchParams(searchParams);
      next.delete('action');
      next.delete('customerId');
      next.delete('opportunityId');
      setSearchParams(next, { replace: true });

      if (paramOppId) {
        void opportunityApi
          .getOpportunity(paramOppId)
          .then((opp) => {
            const currency = opp.currency || 'USD';
            const rate = resolveDefaultExchangeRate(currency, currencyConfigQuery.data);
            setFormState((s) => ({
              ...s,
              currency,
              exchangeRate: String(rate),
              contactId: opp.contactId ?? '',
            }));
            if (opp.items && opp.items.length > 0) {
              const imported: DraftQuotationLine[] = opp.items.map((item) => ({
                key: makeRowKey(),
                productId: item.productId,
                quantity: item.quantity,
                unitPrice: String(item.unitPrice),
                remark: item.remark ?? '',
                evaluation: null,
                evaluating: false,
              }));
              setLineItems(imported);
              for (const row of imported) {
                void runLineEvaluation(
                  row.key,
                  row.productId,
                  row.quantity,
                  Number(row.unitPrice || 0),
                  false,
                );
              }
            }
          })
          .catch(() => {
            // 商机拉取失败不阻断手工建单
          });
      }
    }
  }, [searchParams, setSearchParams, currencyConfigQuery.data, runLineEvaluation]);

  // 汇总与红线实时预览
  const liveTotals = useMemo(() => {
    const lineTotals = lineItems.map((row) =>
      calcLineTotal(Number(row.quantity), Number(row.unitPrice)),
    );
    return calcQuotationTotals({
      lineTotals,
      discountPercent: Number(formState.discountPercent || 0),
      freightAmount: Number(formState.freightAmount || 0),
      insuranceAmount: Number(formState.insuranceAmount || 0),
    });
  }, [
    lineItems,
    formState.discountPercent,
    formState.freightAmount,
    formState.insuranceAmount,
  ]);

  const hasAnyBelowFloor = useMemo(
    () => lineItems.some((row) => Boolean(row.evaluation?.belowFloorPrice)),
    [lineItems],
  );

  const liveApprovalRequired = useMemo(
    () =>
      needsQuotationApproval({
        discountPercent: Number(formState.discountPercent || 0),
        hasAnyBelowFloorPrice: hasAnyBelowFloor,
      }),
    [formState.discountPercent, hasAnyBelowFloor],
  );

  const invalidateQuotations = () => {
    void queryClient.invalidateQueries({ queryKey: ['quotation'] });
  };

  const buildValidatedEntries = (): QuotationItemEntry[] => {
    const valid = lineItems.filter((r) => r.productId && Number(r.quantity) > 0);
    if (valid.length === 0) {
      throw new Error('报价单至少需要包含一条有效的产品明细');
    }
    const seen = new Set<string>();
    for (const r of valid) {
      if (seen.has(r.productId)) {
        throw new Error('报价明细中存在重复产品，请合并数量后再保存');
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

  const saveMutation = useMutation({
    mutationFn: async () => {
      if (!formState.customerId) {
        throw new Error('请选择关联客户');
      }
      const exchangeRate = Number(formState.exchangeRate);
      if (!Number.isFinite(exchangeRate) || exchangeRate <= 0) {
        throw new Error('建单汇率必须大于 0');
      }
      const discountPercent = Number(formState.discountPercent || 0);
      if (!Number.isFinite(discountPercent) || discountPercent < 0 || discountPercent > 100) {
        throw new Error('整单折扣率需在 0.00 到 100.00 之间');
      }
      const freightAmount = Number(formState.freightAmount || 0);
      const insuranceAmount = Number(formState.insuranceAmount || 0);
      if (freightAmount < 0 || insuranceAmount < 0) {
        throw new Error('运费或保险费不能为负数');
      }
      const items = buildValidatedEntries();

      if (editingQuotation) {
        return quotationApi.updateQuotation({
          id: editingQuotation.id,
          opportunityId: formState.opportunityId ? formState.opportunityId : null,
          contactId: formState.contactId ? formState.contactId : null,
          currency: formState.currency,
          exchangeRate,
          incoterm: formState.incoterm,
          validUntil: formState.validUntil || undefined,
          discountPercent,
          freightAmount,
          insuranceAmount,
          remark: formState.remark.trim() || undefined,
          items,
        });
      }

      return quotationApi.createQuotation({
        quoteNo: formState.quoteNo.trim() || undefined,
        customerId: formState.customerId,
        opportunityId: formState.opportunityId || undefined,
        contactId: formState.contactId || undefined,
        currency: formState.currency,
        exchangeRate,
        incoterm: formState.incoterm,
        validUntil: formState.validUntil || undefined,
        discountPercent,
        freightAmount,
        insuranceAmount,
        ownerUserId: formState.ownerUserId || undefined,
        remark: formState.remark.trim() || undefined,
        items,
      });
    },
    onSuccess: (res) => {
      toast.success(editingQuotation ? '报价单已更新' : '报价单草稿已创建');
      setFormOpen(false);
      invalidateQuotations();
      if (!editingQuotation && 'id' in res && res.id) {
        setDetailId(res.id);
      }
    },
    onError: (err) => {
      if (err instanceof Error) toast.error(err.message);
    },
  });

  const submitMutation = useMutation({
    mutationFn: (id: string) => quotationApi.submitQuotation(id),
    onSuccess: () => {
      toast.success(
        submitTarget?.approvalRequired
          ? '已提交审批，等待主管审核'
          : '未触发底价/折扣红线，已自动批准',
      );
      setSubmitTarget(null);
      invalidateQuotations();
    },
  });

  const approveMutation = useMutation({
    mutationFn: (id: string) => quotationApi.approveQuotation(id),
    onSuccess: () => {
      toast.success('报价单已审批通过');
      setApproveTarget(null);
      invalidateQuotations();
    },
  });

  const rejectMutation = useMutation({
    mutationFn: ({ id, rejectReason }: { id: string; rejectReason: string }) =>
      quotationApi.rejectQuotation({ id, rejectReason }),
    onSuccess: () => {
      toast.success('报价单已驳回');
      setRejectTarget(null);
      invalidateQuotations();
    },
  });

  const withdrawMutation = useMutation({
    mutationFn: (id: string) => quotationApi.withdrawQuotation(id),
    onSuccess: () => {
      toast.success('报价单已撤回至草稿');
      setWithdrawTarget(null);
      invalidateQuotations();
    },
  });

  const sendMutation = useMutation({
    mutationFn: (id: string) => quotationApi.sendQuotation(id),
    onSuccess: () => {
      toast.success('已标记为已发送给客户');
      setSendTarget(null);
      invalidateQuotations();
    },
  });

  const confirmMutation = useMutation({
    mutationFn: (id: string) => quotationApi.confirmQuotation(id),
    onSuccess: () => {
      toast.success('已登记客户确认报价');
      setConfirmTarget(null);
      invalidateQuotations();
    },
  });

  const convertPiMutation = useMutation({
    mutationFn: () => {
      if (!convertPiTarget) {
        throw new Error('未选择报价单');
      }
      return quotationApi.convertToPi({
        id: convertPiTarget.id,
        piNo: customPiNo.trim() || undefined,
      });
    },
    onSuccess: (res) => {
      toast.success(`已成功转为形式发票：${res.piNo}`);
      setConvertPiTarget(null);
      setCustomPiNo('');
      invalidateQuotations();
    },
    onError: (err) => {
      if (err instanceof Error) toast.error(err.message);
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => quotationApi.deleteQuotation(id),
    onSuccess: () => {
      toast.success('报价单已删除');
      if (deleteTarget && detailId === deleteTarget.id) {
        setDetailId(null);
      }
      setDeleteTarget(null);
      invalidateQuotations();
    },
  });

  const openCreateModal = () => {
    setEditingQuotation(null);
    const defaultCurrency = 'USD';
    const rate = resolveDefaultExchangeRate(defaultCurrency, currencyConfigQuery.data);
    setFormState({
      ...makeDefaultFormState(),
      currency: defaultCurrency,
      exchangeRate: String(rate),
    });
    setLineItems([createEmptyLine()]);
    setFormOpen(true);
  };

  const openEditModal = async (quotation: QuotationItem) => {
    try {
      const full =
        quotation.items && quotation.items.length > 0
          ? quotation
          : await quotationApi.getQuotation(quotation.id);
      setEditingQuotation(full);
      setFormState({
        quoteNo: full.quoteNo,
        customerId: full.customerId,
        opportunityId: full.opportunityId ?? '',
        contactId: full.contactId ?? '',
        currency: full.currency,
        exchangeRate: String(full.exchangeRate),
        incoterm: full.incoterm || 'FOB',
        validUntil: full.validUntil || dayjs().add(30, 'day').format('YYYY-MM-DD'),
        discountPercent: String(full.discountPercent ?? 0),
        freightAmount: String(full.freightAmount ?? 0),
        insuranceAmount: String(full.insuranceAmount ?? 0),
        ownerUserId: full.ownerUserId,
        remark: full.remark ?? '',
      });
      const initialLines: DraftQuotationLine[] =
        full.items.length > 0
          ? full.items.map((item) => ({
              key: item.id || makeRowKey(),
              productId: item.productId,
              quantity: item.quantity,
              unitPrice: String(item.unitPrice),
              remark: item.remark ?? '',
              evaluation: {
                productId: item.productId,
                sku: item.sku,
                currency: full.currency,
                quantity: item.quantity,
                moq: item.quantity,
                belowMoq: item.belowMoq,
                recommendedUnitPrice: Number(item.recommendedUnitPrice),
                quotedUnitPrice: Number(item.unitPrice),
                belowFloorPrice: item.belowFloorPrice,
              },
              evaluating: false,
            }))
          : [createEmptyLine()];
      setLineItems(initialLines);
      setFormOpen(true);
    } catch {
      toast.error('加载报价单明细失败');
    }
  };

  const handleCurrencyChange = (currency: string) => {
    const rate = resolveDefaultExchangeRate(currency, currencyConfigQuery.data);
    setFormState((s) => ({
      ...s,
      currency,
      exchangeRate: editingQuotation ? s.exchangeRate : String(rate),
    }));
  };

  const handleImportOpportunityItems = async (opportunityId: string) => {
    if (!opportunityId) return;
    try {
      const opp = await opportunityApi.getOpportunity(opportunityId);
      if (opp.items.length === 0) {
        toast.info('该商机暂无意向产品明细');
        return;
      }
      const imported: DraftQuotationLine[] = opp.items.map((item) => ({
        key: makeRowKey(),
        productId: item.productId,
        quantity: item.quantity,
        unitPrice: String(item.unitPrice),
        remark: item.remark ?? '',
        evaluation: null,
        evaluating: false,
      }));
      setLineItems(imported);
      if (opp.currency) {
        handleCurrencyChange(opp.currency);
      }
      if (opp.contactId) {
        setFormState((s) => ({ ...s, contactId: opp.contactId ?? '' }));
      }
      for (const row of imported) {
        void runLineEvaluation(
          row.key,
          row.productId,
          row.quantity,
          Number(row.unitPrice || 0),
          false,
        );
      }
      toast.success(`已从商机带入 ${imported.length} 条产品明细`);
    } catch {
      toast.error('读取商机产品明细失败');
    }
  };

  const handleCloseDetail = (open: boolean) => {
    if (!open) {
      setDetailId(null);
      if (searchParams.has('quotationId')) {
        const next = new URLSearchParams(searchParams);
        next.delete('quotationId');
        setSearchParams(next, { replace: true });
      }
    }
  };

  const columns = useMemo<ColumnDef<QuotationItem>[]>(
    () => [
      {
        accessorKey: 'quoteNo',
        header: '报价单号 / PI号',
        cell: ({ row }) => {
          const q = row.original;
          return (
            <div className="space-y-0.5">
              <div className="flex items-center gap-1.5 font-mono text-xs font-semibold text-foreground">
                <span>{q.quoteNo}</span>
                {q.approvalRequired && (
                  <StatusBadge tone="warning" label="需审批" className="text-[10px]" />
                )}
              </div>
              {q.piNo && (
                <div className="font-mono text-[11px] font-medium text-emerald-700 dark:text-emerald-400">
                  PI: {q.piNo}
                </div>
              )}
            </div>
          );
        },
      },
      {
        accessorKey: 'customerName',
        header: '客户名称',
        cell: ({ row }) => (
          <div className="flex items-center gap-1.5 text-sm">
            <Building2 className="h-3.5 w-3.5 shrink-0 text-foreground-subtle" />
            <span className="truncate font-medium text-foreground">
              {row.original.customerName || `客户 #${row.original.customerId}`}
            </span>
          </div>
        ),
      },
      {
        accessorKey: 'status',
        header: '状态',
        cell: ({ row }) => {
          const meta = getQuotationStatusMeta(row.original.status);
          return <StatusBadge tone={meta.tone} label={meta.label} />;
        },
      },
      {
        accessorKey: 'incoterm',
        header: '贸易术语 / 币种',
        cell: ({ row }) => (
          <div className="text-xs text-foreground-muted">
            <span className="font-medium text-foreground">{row.original.incoterm}</span>
            <span> · {row.original.currency}</span>
          </div>
        ),
      },
      {
        accessorKey: 'totalAmount',
        header: '报价总额',
        cell: ({ row }) => {
          const q = row.original;
          return (
            <div className="space-y-0.5 text-xs tabular-nums">
              <div className="font-semibold text-foreground">
                {formatCurrency(q.totalAmount, q.currency)}
              </div>
              {Number(q.discountPercent) > 0 && (
                <div className="text-foreground-subtle">
                  折扣 {formatDecimal(q.discountPercent, 2)}%
                </div>
              )}
            </div>
          );
        },
      },
      {
        accessorKey: 'validUntil',
        header: '有效期至',
        cell: ({ row }) => {
          const q = row.original;
          const expired = dayjs(q.validUntil).isBefore(dayjs(), 'day');
          return (
            <span
              className={
                expired && q.status < 5
                  ? 'text-xs font-medium text-red-600 tabular-nums dark:text-red-400'
                  : 'text-xs text-foreground-muted tabular-nums'
              }
            >
              {formatDate(q.validUntil)}
            </span>
          );
        },
      },
      {
        accessorKey: 'ownerUserName',
        header: '负责人',
        cell: ({ row }) => (
          <span className="text-xs text-foreground-muted">
            {row.original.ownerUserName || `用户 #${row.original.ownerUserId}`}
          </span>
        ),
      },
      {
        id: 'actions',
        header: '操作',
        cell: ({ row }) => {
          const q = row.original;
          const editable = q.status === 0 || q.status === 3;
          return (
            <div
              className="flex items-center gap-1"
              onClick={(e) => e.stopPropagation()}
            >
              <Button
                variant="ghost"
                size="sm"
                className="h-7 px-2 text-xs"
                onClick={() => setDetailId(q.id)}
              >
                <Eye className="h-3.5 w-3.5" />
                详情
              </Button>
              <Button
                variant="ghost"
                size="sm"
                className="h-7 px-2 text-xs"
                onClick={() => setPrintQuotationId(q.id)}
              >
                <Printer className="h-3.5 w-3.5" />
              </Button>
              {editable && canSubmit && (
                <Button
                  variant="ghost"
                  size="sm"
                  className="h-7 px-2 text-xs text-primary-text"
                  onClick={() => setSubmitTarget(q)}
                >
                  提交
                </Button>
              )}
              {q.status === 1 && canApprove && (
                <Button
                  variant="ghost"
                  size="sm"
                  className="h-7 px-2 text-xs text-emerald-600"
                  onClick={() => setApproveTarget(q)}
                >
                  审批
                </Button>
              )}
              {editable && canUpdate && (
                <Button
                  variant="ghost"
                  size="sm"
                  className="h-7 px-2 text-xs"
                  onClick={() => void openEditModal(q)}
                >
                  <Pencil className="h-3.5 w-3.5" />
                </Button>
              )}
            </div>
          );
        },
      },
    ],
    [canApprove, canSubmit, canUpdate],
  );

  const detailQ = detailQuery.data;
  const detailEditable = detailQ ? detailQ.status === 0 || detailQ.status === 3 : false;
  const detailTotals = detailQ
    ? calcQuotationTotals({
        lineTotals: detailQ.items.map((i) => Number(i.totalPrice ?? 0)),
        discountPercent: Number(detailQ.discountPercent ?? 0),
        freightAmount: Number(detailQ.freightAmount ?? 0),
        insuranceAmount: Number(detailQ.insuranceAmount ?? 0),
      })
    : null;

  return (
    <div className="space-y-4">
      <PageHeader
        title="外贸报价单与形式发票 (PI)"
        description="基于产品阶梯价实时试算报价单与 MOQ/底价红线，支持底价审批流转及一键生成 A4 形式发票"
        actions={
          canCreate && (
            <Button size="sm" onClick={openCreateModal}>
              <Plus className="h-4 w-4" />
              新建报价单
            </Button>
          )
        }
      />

      {/* 状态分组 Tabs */}
      <Tabs
        value={statusTab}
        onValueChange={(val) => {
          setStatusTab(val);
          setPageNo(1);
        }}
      >
        <TabsList className="flex flex-wrap h-auto gap-1 p-1">
          <TabsTrigger value="ALL">全部</TabsTrigger>
          {QUOTATION_STATUS_LIST.map((st) => (
            <TabsTrigger key={st.code} value={String(st.code)}>
              {st.label}
            </TabsTrigger>
          ))}
        </TabsList>
      </Tabs>

      {/* 筛选栏 */}
      <FilterBar
        keyword={keyword}
        onKeywordChange={(val) => {
          setKeyword(val);
          setPageNo(1);
        }}
        keywordPlaceholder="搜索报价单号、PI号或备注..."
        onReset={() => {
          setKeyword('');
          setOwnerFilter(null);
          setStatusTab('ALL');
          setCustomerFilter('');
          setPageNo(1);
          if (searchParams.has('customerId')) {
            const next = new URLSearchParams(searchParams);
            next.delete('customerId');
            setSearchParams(next, { replace: true });
          }
        }}
      >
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

      {/* 分页表格 */}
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
        emptyTitle="暂无报价单"
        emptyDescription="点击右上角「新建报价单」，或在商机详情中一键带入产品创建报价。"
      />

      {/* 报价单详情抽屉 */}
      <DetailDrawer
        open={Boolean(detailId)}
        onOpenChange={handleCloseDetail}
        title={detailQ ? `${detailQ.quoteNo}${detailQ.piNo ? ` / ${detailQ.piNo}` : ''}` : '报价单详情'}
        subtitle={
          detailQ
            ? `${detailQ.customerName || `客户 #${detailQ.customerId}`} · ${detailQ.incoterm} · ${detailQ.currency}`
            : undefined
        }
        badges={
          detailQ && (
            <>
              <StatusBadge
                tone={getQuotationStatusMeta(detailQ.status).tone}
                label={getQuotationStatusMeta(detailQ.status).label}
              />
              {detailQ.approvalRequired && (
                <StatusBadge tone="warning" label="触发底价/折扣审批线" />
              )}
              {detailQ.piNo && (
                <StatusBadge tone="success" label={`PI: ${detailQ.piNo}`} />
              )}
            </>
          )
        }
        actions={
          detailQ && (
            <div className="flex flex-wrap items-center gap-1.5">
              <Button
                size="sm"
                variant="outline"
                onClick={() => setPrintQuotationId(detailQ.id)}
              >
                <Printer className="h-3.5 w-3.5" />
                {detailQ.piNo ? '打印 PI (A4)' : '打印预览'}
              </Button>
              {detailEditable && canSubmit && (
                <Button size="sm" onClick={() => setSubmitTarget(detailQ)}>
                  <Sparkles className="h-3.5 w-3.5" />
                  提交报价
                </Button>
              )}
              {detailQ.status === 1 && canApprove && (
                <>
                  <Button
                    size="sm"
                    className="bg-emerald-600 hover:bg-emerald-700 text-white"
                    onClick={() => setApproveTarget(detailQ)}
                  >
                    <Check className="h-3.5 w-3.5" />
                    审批通过
                  </Button>
                  <Button
                    size="sm"
                    variant="destructive"
                    onClick={() => setRejectTarget(detailQ)}
                  >
                    <XCircle className="h-3.5 w-3.5" />
                    驳回
                  </Button>
                </>
              )}
              {(detailQ.status === 1 || detailQ.status === 2) && canSubmit && (
                <Button
                  size="sm"
                  variant="outline"
                  onClick={() => setWithdrawTarget(detailQ)}
                >
                  <RotateCcw className="h-3.5 w-3.5" />
                  撤回草稿
                </Button>
              )}
              {detailQ.status === 2 && canSend && (
                <Button size="sm" onClick={() => setSendTarget(detailQ)}>
                  <Send className="h-3.5 w-3.5" />
                  标记已发送
                </Button>
              )}
              {(detailQ.status === 2 || detailQ.status === 4) && canConfirm && (
                <Button
                  size="sm"
                  variant="outline"
                  onClick={() => setConfirmTarget(detailQ)}
                >
                  <CheckCircle2 className="h-3.5 w-3.5" />
                  客户已确认
                </Button>
              )}
              {(detailQ.status === 2 || detailQ.status === 4 || detailQ.status === 5) &&
                canConvertPi && (
                  <Button
                    size="sm"
                    onClick={() => {
                      setConvertPiTarget(detailQ);
                      setCustomPiNo('');
                    }}
                  >
                    <FileCheck2 className="h-3.5 w-3.5" />
                    一键转 PI
                  </Button>
                )}
              {canCreateOrder && [2, 4, 5, 6].includes(detailQ.status) && (
                <Button
                  size="sm"
                  variant="outline"
                  onClick={() =>
                    navigate(
                      `/order?action=createFromQuotation&quotationId=${encodeURIComponent(detailQ.id)}`,
                    )
                  }
                >
                  <ClipboardCheck className="h-3.5 w-3.5" />
                  一键转订单
                </Button>
              )}
              {detailEditable && canUpdate && (
                <Button
                  size="sm"
                  variant="outline"
                  onClick={() => void openEditModal(detailQ)}
                >
                  <Pencil className="h-3.5 w-3.5" />
                  编辑
                </Button>
              )}
              {detailEditable && canDelete && (
                <Button
                  size="sm"
                  variant="ghost"
                  className="text-red-600 hover:text-red-700"
                  onClick={() => setDeleteTarget(detailQ)}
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
            <Skeleton className="h-44 w-full" />
          </div>
        ) : detailQ && detailTotals ? (
          <div className="space-y-6">
            {/* 驳回提示 */}
            {detailQ.status === 3 && detailQ.rejectReason && (
              <div className="rounded-lg border border-red-300 bg-red-50 px-4 py-3 text-xs text-red-800 dark:border-red-900/60 dark:bg-red-950/30 dark:text-red-300">
                <div className="font-semibold">审批驳回原因：</div>
                <div className="mt-1">{detailQ.rejectReason}</div>
              </div>
            )}

            {/* 摘要卡片 */}
            <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
              <div className="rounded-lg border border-border bg-surface-subtle/40 p-3">
                <div className="text-xs text-foreground-muted">产品货值小计</div>
                <div className="mt-1 text-base font-semibold tabular-nums text-foreground">
                  {formatCurrency(detailQ.itemsTotalAmount, detailQ.currency)}
                </div>
              </div>
              <div className="rounded-lg border border-border bg-surface-subtle/40 p-3">
                <div className="text-xs text-foreground-muted">
                  整单折扣 ({formatDecimal(detailQ.discountPercent, 2)}%)
                </div>
                <div className="mt-1 text-base font-semibold tabular-nums text-foreground">
                  -{formatCurrency(detailTotals.discountDeductionAmount, detailQ.currency)}
                </div>
              </div>
              <div className="rounded-lg border border-border bg-surface-subtle/40 p-3">
                <div className="text-xs text-foreground-muted">运保费 (运/保)</div>
                <div className="mt-1 text-sm font-medium tabular-nums text-foreground">
                  {formatDecimal(detailQ.freightAmount, 2)} /{' '}
                  {formatDecimal(detailQ.insuranceAmount, 2)}
                </div>
              </div>
              <div className="rounded-lg border border-border bg-surface-subtle/40 p-3">
                <div className="text-xs text-foreground-muted">最终报价总额</div>
                <div className="mt-1 text-base font-bold tabular-nums text-primary-text">
                  {formatCurrency(detailQ.totalAmount, detailQ.currency)}
                </div>
              </div>
            </div>

            {/* 条款与流转时间节点 */}
            <div className="grid grid-cols-1 gap-2.5 rounded-xl border border-border bg-surface p-4 text-xs sm:grid-cols-2">
              <div>
                <span className="text-foreground-muted">贸易术语 / 汇率：</span>
                <span className="font-medium text-foreground">
                  {detailQ.incoterm} · {detailQ.currency} (汇率 {formatDecimal(detailQ.exchangeRate, 4)})
                </span>
              </div>
              <div>
                <span className="text-foreground-muted">报价有效期：</span>
                <span className="font-medium text-foreground tabular-nums">
                  {formatDate(detailQ.validUntil)}
                </span>
              </div>
              <div>
                <span className="text-foreground-muted">业务负责人：</span>
                <span className="text-foreground">
                  {detailQ.ownerUserName || `用户 #${detailQ.ownerUserId}`}
                </span>
              </div>
              <div>
                <span className="text-foreground-muted">创建时间：</span>
                <span className="text-foreground">{formatDateTime(detailQ.createTime)}</span>
              </div>
              {detailQ.approveTime && (
                <div>
                  <span className="text-foreground-muted">审批时间：</span>
                  <span className="text-foreground">{formatDateTime(detailQ.approveTime)}</span>
                </div>
              )}
              {detailQ.sentTime && (
                <div>
                  <span className="text-foreground-muted">发送时间：</span>
                  <span className="text-foreground">{formatDateTime(detailQ.sentTime)}</span>
                </div>
              )}
              {detailQ.confirmTime && (
                <div>
                  <span className="text-foreground-muted">客户确认时间：</span>
                  <span className="text-foreground">{formatDateTime(detailQ.confirmTime)}</span>
                </div>
              )}
              {detailQ.piTime && (
                <div>
                  <span className="text-foreground-muted">转 PI 时间：</span>
                  <span className="text-emerald-700 dark:text-emerald-400">
                    {formatDateTime(detailQ.piTime)} ({detailQ.piNo})
                  </span>
                </div>
              )}
              {detailQ.remark && (
                <div className="sm:col-span-2">
                  <span className="text-foreground-muted">报价备注：</span>
                  <span className="text-foreground whitespace-pre-wrap">{detailQ.remark}</span>
                </div>
              )}
            </div>

            {/* 报价产品明细 */}
            <div className="space-y-2">
              <div className="text-sm font-semibold text-foreground">
                报价产品明细 ({detailQ.items.length})
              </div>
              <div className="overflow-x-auto rounded-lg border border-border">
                <table className="w-full text-xs">
                  <thead className="bg-surface-subtle/60 text-foreground-muted">
                    <tr>
                      <th className="px-3 py-2 text-left font-medium">SKU / 产品</th>
                      <th className="px-3 py-2 text-right font-medium">数量</th>
                      <th className="px-3 py-2 text-right font-medium">阶梯建议价</th>
                      <th className="px-3 py-2 text-right font-medium">实报单价</th>
                      <th className="px-3 py-2 text-right font-medium">小计</th>
                      <th className="px-3 py-2 text-left font-medium">校验标记</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-border">
                    {detailQ.items.map((item) => (
                      <tr key={item.id}>
                        <td className="px-3 py-2">
                          <div className="font-medium text-foreground">{item.productName}</div>
                          <div className="text-[11px] text-foreground-subtle">{item.sku}</div>
                          {item.remark && (
                            <div className="text-[11px] text-foreground-muted">{item.remark}</div>
                          )}
                        </td>
                        <td className="px-3 py-2 text-right tabular-nums">
                          {item.quantity} {item.unit ?? ''}
                        </td>
                        <td className="px-3 py-2 text-right tabular-nums text-foreground-muted">
                          {formatCurrency(item.recommendedUnitPrice, detailQ.currency)}
                        </td>
                        <td className="px-3 py-2 text-right font-medium tabular-nums">
                          {formatCurrency(item.unitPrice, detailQ.currency)}
                        </td>
                        <td className="px-3 py-2 text-right font-semibold tabular-nums">
                          {formatCurrency(item.totalPrice, detailQ.currency)}
                        </td>
                        <td className="px-3 py-2">
                          <div className="flex flex-wrap gap-1">
                            {item.belowFloorPrice && (
                              <StatusBadge tone="danger" label="低于底价" className="text-[10px]" />
                            )}
                            {item.belowMoq && (
                              <StatusBadge tone="warning" label="低于MOQ" className="text-[10px]" />
                            )}
                            {!item.belowFloorPrice && !item.belowMoq && (
                              <span className="text-foreground-subtle">正常</span>
                            )}
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>

            <BizAttachmentPanel
              bizType="quotation"
              bizId={detailQ.id}
              canUpload={canUpdate}
              canDelete={canUpdate}
            />
          </div>
        ) : (
          <EmptyState title="未找到报价单" description="该报价单可能已被删除或您暂无查看权限。" />
        )}
      </DetailDrawer>

      {/* 新建 / 编辑报价单弹窗 */}
      <Dialog open={formOpen} onOpenChange={setFormOpen}>
        <DialogContent className="sm:max-w-4xl max-h-[92vh] overflow-y-auto">
          <DialogHeader>
            <DialogTitle>{editingQuotation ? `编辑报价单 · ${editingQuotation.quoteNo}` : '新建外贸报价单'}</DialogTitle>
            <DialogDescription>
              自动依据产品阶梯价与系统固定汇率进行试算；提交时若低于底价红线或折扣大于 5% 将进入主管审批。
            </DialogDescription>
          </DialogHeader>

          <div className="space-y-5 py-2">
            {/* 基础与条款字段 */}
            <div className="grid grid-cols-1 gap-3.5 sm:grid-cols-3">
              {!editingQuotation && (
                <div className="space-y-1.5">
                  <Label>报价单号（留空自动生成）</Label>
                  <Input
                    value={formState.quoteNo}
                    onChange={(e) => setFormState((s) => ({ ...s, quoteNo: e.target.value }))}
                    placeholder="例如：QT-20261206-001"
                  />
                </div>
              )}

              <div className="space-y-1.5">
                <Label>关联私海客户 *</Label>
                <Select
                  disabled={Boolean(editingQuotation)}
                  value={formState.customerId || '__NONE__'}
                  onValueChange={(val) =>
                    setFormState((s) => ({
                      ...s,
                      customerId: val === '__NONE__' ? '' : val,
                      contactId: '',
                      opportunityId: '',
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
                        {c.name}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>

              <div className="space-y-1.5">
                <Label>关联商机（可选）</Label>
                <Select
                  value={formState.opportunityId || '__NONE__'}
                  onValueChange={(val) => {
                    const oppId = val === '__NONE__' ? '' : val;
                    setFormState((s) => ({ ...s, opportunityId: oppId }));
                    if (oppId && !editingQuotation) {
                      void handleImportOpportunityItems(oppId);
                    }
                  }}
                  disabled={!activeCustomerId}
                >
                  <SelectTrigger>
                    <SelectValue placeholder="不关联商机" />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="__NONE__">不关联商机</SelectItem>
                    {(customerOpportunitiesQuery.data?.list ?? []).map((opp) => (
                      <SelectItem key={opp.id} value={opp.id}>
                        {opp.name} ({opp.currency})
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>

              <div className="space-y-1.5">
                <Label>关联联系人（可选）</Label>
                <Select
                  value={formState.contactId || '__NONE__'}
                  onValueChange={(val) =>
                    setFormState((s) => ({ ...s, contactId: val === '__NONE__' ? '' : val }))
                  }
                  disabled={!activeCustomerId}
                >
                  <SelectTrigger>
                    <SelectValue placeholder="不指定联系人" />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="__NONE__">不指定联系人</SelectItem>
                    {(contactsQuery.data ?? []).map((ct) => (
                      <SelectItem key={ct.id} value={ct.id}>
                        {ct.name}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>

              <div className="space-y-1.5">
                <Label>贸易术语 (Incoterm)</Label>
                <Select
                  value={formState.incoterm}
                  onValueChange={(val) => setFormState((s) => ({ ...s, incoterm: val }))}
                >
                  <SelectTrigger>
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    {INCOTERMS.map((term) => (
                      <SelectItem key={term.code} value={term.code}>
                        {term.label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>

              <div className="space-y-1.5">
                <Label>报价币种</Label>
                <Select
                  value={formState.currency}
                  onValueChange={handleCurrencyChange}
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
                  建单锁定汇率
                  {currencyConfigQuery.data?.mainCurrency &&
                    ` (本位币 ${currencyConfigQuery.data.mainCurrency})`}
                </Label>
                <Input
                  type="number"
                  min={0.000001}
                  step="0.0001"
                  value={formState.exchangeRate}
                  onChange={(e) =>
                    setFormState((s) => ({ ...s, exchangeRate: e.target.value }))
                  }
                />
              </div>

              <div className="space-y-1.5">
                <Label>报价有效期至 *</Label>
                <Input
                  type="date"
                  value={formState.validUntil}
                  onChange={(e) =>
                    setFormState((s) => ({ ...s, validUntil: e.target.value }))
                  }
                />
              </div>

              {!editingQuotation && (
                <div className="space-y-1.5">
                  <Label>负责人（留空默认自己）</Label>
                  <UserSelect
                    value={formState.ownerUserId}
                    onChange={(id) => setFormState((s) => ({ ...s, ownerUserId: id }))}
                    placeholder="默认当前登录用户"
                  />
                </div>
              )}
            </div>

            {/* 产品明细智能编辑器 */}
            <div className="space-y-2.5 rounded-xl border border-border bg-surface-subtle/30 p-4">
              <div className="flex items-center justify-between">
                <div>
                  <h4 className="text-sm font-semibold text-foreground">
                    报价产品明细 *
                  </h4>
                  <p className="text-xs text-foreground-muted">
                    修改产品、采购数量或单价时会自动调用阶梯价试算（检查 MOQ 与底价红线）。
                  </p>
                </div>
                <Button
                  type="button"
                  size="sm"
                  variant="outline"
                  onClick={() => setLineItems((rows) => [...rows, createEmptyLine()])}
                >
                  <Plus className="h-3.5 w-3.5" />
                  添加明细行
                </Button>
              </div>

              <div className="space-y-2.5">
                {lineItems.map((row, idx) => {
                  const selectedProduct = row.productId ? productMap.get(row.productId) : undefined;
                  const lineTotal = calcLineTotal(Number(row.quantity), Number(row.unitPrice));
                  return (
                    <div
                      key={row.key}
                      className="rounded-lg border border-border bg-surface p-3 space-y-2"
                    >
                      <div className="grid grid-cols-12 items-end gap-2.5">
                        <div className="col-span-12 sm:col-span-4 space-y-1">
                          <Label className="text-xs">产品 #{idx + 1}</Label>
                          <Select
                            value={row.productId || '__NONE__'}
                            onValueChange={(val) => {
                              const pid = val === '__NONE__' ? '' : val;
                              const prod = pid ? productMap.get(pid) : undefined;
                              const initialQty = prod?.moq && prod.moq > 1 ? Math.max(row.quantity, prod.moq) : row.quantity;
                              const initialPrice = prod ? prod.basePrice : 0;
                              setLineItems((rows) =>
                                rows.map((r) =>
                                  r.key === row.key
                                    ? {
                                        ...r,
                                        productId: pid,
                                        quantity: initialQty,
                                        unitPrice: prod ? String(prod.basePrice) : '',
                                        evaluation: null,
                                      }
                                    : r,
                                ),
                              );
                              if (pid) {
                                void runLineEvaluation(
                                  row.key,
                                  pid,
                                  initialQty,
                                  initialPrice,
                                  true,
                                );
                              }
                            }}
                          >
                            <SelectTrigger className="h-8 text-xs">
                              <SelectValue placeholder="请选择在架产品" />
                            </SelectTrigger>
                            <SelectContent>
                              <SelectItem value="__NONE__">请选择产品</SelectItem>
                              {(productsQuery.data?.list ?? []).map((p) => (
                                <SelectItem key={p.id} value={p.id}>
                                  {p.sku} · {p.name} (MOQ {p.moq})
                                </SelectItem>
                              ))}
                            </SelectContent>
                          </Select>
                        </div>

                        <div className="col-span-4 sm:col-span-2 space-y-1">
                          <Label className="text-xs">数量</Label>
                          <Input
                            type="number"
                            min={1}
                            className="h-8 text-xs"
                            value={row.quantity}
                            onChange={(e) => {
                              const qty = Math.max(1, Math.floor(Number(e.target.value) || 1));
                              setLineItems((rows) =>
                                rows.map((r) => (r.key === row.key ? { ...r, quantity: qty } : r)),
                              );
                              if (row.productId) {
                                void runLineEvaluation(
                                  row.key,
                                  row.productId,
                                  qty,
                                  Number(row.unitPrice || selectedProduct?.basePrice || 0),
                                  false,
                                );
                              }
                            }}
                          />
                        </div>

                        <div className="col-span-4 sm:col-span-2 space-y-1">
                          <Label className="text-xs">实报单价 ({formState.currency})</Label>
                          <Input
                            type="number"
                            min={0}
                            step="0.01"
                            className="h-8 text-xs"
                            value={row.unitPrice}
                            onChange={(e) => {
                              const val = e.target.value;
                              setLineItems((rows) =>
                                rows.map((r) => (r.key === row.key ? { ...r, unitPrice: val } : r)),
                              );
                              if (row.productId && val.trim() !== '') {
                                void runLineEvaluation(
                                  row.key,
                                  row.productId,
                                  row.quantity,
                                  Number(val),
                                  false,
                                );
                              }
                            }}
                          />
                        </div>

                        <div className="col-span-4 sm:col-span-2 space-y-1">
                          <Label className="text-xs">行小计</Label>
                          <div className="flex h-8 items-center rounded-md border border-border/60 bg-surface-subtle/40 px-2.5 text-xs font-semibold tabular-nums">
                            {formatDecimal(lineTotal, 2)}
                          </div>
                        </div>

                        <div className="col-span-10 sm:col-span-1 space-y-1">
                          <Label className="text-xs sm:sr-only">删除</Label>
                          <Button
                            type="button"
                            variant="ghost"
                            size="sm"
                            disabled={lineItems.length <= 1}
                            className="h-8 w-full text-red-600"
                            onClick={() =>
                              setLineItems((rows) => rows.filter((r) => r.key !== row.key))
                            }
                          >
                            <Trash2 className="h-3.5 w-3.5" />
                          </Button>
                        </div>

                        <div className="col-span-12 space-y-1">
                          <Input
                            className="h-7 text-xs"
                            placeholder="行备注（包装要求、定制颜色等，可选）"
                            value={row.remark}
                            onChange={(e) =>
                              setLineItems((rows) =>
                                rows.map((r) =>
                                  r.key === row.key ? { ...r, remark: e.target.value } : r,
                                ),
                              )
                            }
                          />
                        </div>
                      </div>

                      {/* 实时试算与红线提示条 */}
                      {row.productId && (
                        <div className="flex flex-wrap items-center justify-between gap-2 border-t border-border/50 pt-2 text-[11px]">
                          <div className="flex flex-wrap items-center gap-2">
                            {row.evaluating && (
                              <span className="text-foreground-subtle">正在试算阶梯价...</span>
                            )}
                            {row.evaluation && (
                              <>
                                <span className="text-foreground-muted">
                                  阶梯建议价：
                                  <strong className="tabular-nums text-foreground">
                                    {row.evaluation.recommendedUnitPrice} {row.evaluation.currency}
                                  </strong>
                                </span>
                                {Number(row.unitPrice) !== row.evaluation.recommendedUnitPrice && (
                                  <Button
                                    type="button"
                                    variant="link"
                                    size="sm"
                                    className="h-auto p-0 text-[11px] text-primary-text"
                                    onClick={() => {
                                      const rec = row.evaluation!.recommendedUnitPrice;
                                      setLineItems((rows) =>
                                        rows.map((r) =>
                                          r.key === row.key
                                            ? { ...r, unitPrice: String(rec) }
                                            : r,
                                        ),
                                      );
                                      void runLineEvaluation(
                                        row.key,
                                        row.productId,
                                        row.quantity,
                                        rec,
                                        false,
                                      );
                                    }}
                                  >
                                    一键应用建议价
                                  </Button>
                                )}
                                {row.evaluation.belowMoq && (
                                  <StatusBadge
                                    tone="warning"
                                    className="text-[10px]"
                                    label={
                                      <span className="inline-flex items-center gap-1">
                                        <AlertTriangle className="h-3 w-3" />
                                        低于 MOQ ({row.evaluation.moq})
                                      </span>
                                    }
                                  />
                                )}
                                {row.evaluation.belowFloorPrice && (
                                  <StatusBadge
                                    tone="danger"
                                    className="text-[10px]"
                                    label={
                                      <span className="inline-flex items-center gap-1">
                                        <ShieldAlert className="h-3 w-3" />
                                        低于底价红线（需审批）
                                      </span>
                                    }
                                  />
                                )}
                              </>
                            )}
                          </div>
                        </div>
                      )}
                    </div>
                  );
                })}
              </div>
            </div>

            {/* 费用、折扣与汇总 */}
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
              <div className="space-y-3">
                <div className="grid grid-cols-3 gap-2.5">
                  <div className="space-y-1">
                    <Label className="text-xs">整单折扣 (%)</Label>
                    <Input
                      type="number"
                      min={0}
                      max={100}
                      step="0.1"
                      value={formState.discountPercent}
                      onChange={(e) =>
                        setFormState((s) => ({ ...s, discountPercent: e.target.value }))
                      }
                    />
                  </div>
                  <div className="space-y-1">
                    <Label className="text-xs">运费 ({formState.currency})</Label>
                    <Input
                      type="number"
                      min={0}
                      step="0.01"
                      value={formState.freightAmount}
                      onChange={(e) =>
                        setFormState((s) => ({ ...s, freightAmount: e.target.value }))
                      }
                    />
                  </div>
                  <div className="space-y-1">
                    <Label className="text-xs">保险费 ({formState.currency})</Label>
                    <Input
                      type="number"
                      min={0}
                      step="0.01"
                      value={formState.insuranceAmount}
                      onChange={(e) =>
                        setFormState((s) => ({ ...s, insuranceAmount: e.target.value }))
                      }
                    />
                  </div>
                </div>

                <div className="space-y-1">
                  <Label className="text-xs">整单备注 / 付款说明</Label>
                  <Textarea
                    rows={2}
                    value={formState.remark}
                    onChange={(e) => setFormState((s) => ({ ...s, remark: e.target.value }))}
                    placeholder="例如：30% T/T deposit in advance, 70% against copy of B/L"
                  />
                </div>
              </div>

              <div className="flex flex-col justify-between rounded-xl border border-border bg-surface-subtle/40 p-4 text-xs space-y-2">
                <div className="space-y-1.5">
                  <div className="flex justify-between text-foreground-muted">
                    <span>产品货值小计</span>
                    <span className="tabular-nums font-medium text-foreground">
                      {formatCurrency(liveTotals.itemsTotalAmount, formState.currency)}
                    </span>
                  </div>
                  <div className="flex justify-between text-foreground-muted">
                    <span>整单折扣减免 ({liveTotals.discountPercent}%)</span>
                    <span className="tabular-nums text-emerald-700 dark:text-emerald-400">
                      -{formatCurrency(liveTotals.discountDeductionAmount, formState.currency)}
                    </span>
                  </div>
                  <div className="flex justify-between text-foreground-muted">
                    <span>国际运费 + 保险费</span>
                    <span className="tabular-nums">
                      +{formatCurrency(liveTotals.freightAmount + liveTotals.insuranceAmount, formState.currency)}
                    </span>
                  </div>
                  <div className="flex justify-between border-t border-border pt-2 text-sm font-bold text-foreground">
                    <span>报价总金额</span>
                    <span className="tabular-nums text-primary-text">
                      {formatCurrency(liveTotals.totalAmount, formState.currency)}
                    </span>
                  </div>
                </div>

                {liveApprovalRequired ? (
                  <div className="rounded-lg border border-amber-300 bg-amber-50/80 px-3 py-2 text-[11px] text-amber-800 dark:border-amber-900/60 dark:bg-amber-950/30 dark:text-amber-300">
                    触发审批红线（存在低于底价产品或整单折扣 &gt; 5%），提交后需主管审批。
                  </div>
                ) : (
                  <div className="rounded-lg border border-emerald-300/70 bg-emerald-50/70 px-3 py-2 text-[11px] text-emerald-800 dark:border-emerald-900/60 dark:bg-emerald-950/30 dark:text-emerald-300">
                    未触及底价或大额折扣红线，提交后将自动免审批准。
                  </div>
                )}
              </div>
            </div>
          </div>

          <DialogFooter>
            <Button variant="outline" onClick={() => setFormOpen(false)}>
              取消
            </Button>
            <Button
              disabled={saveMutation.isPending}
              onClick={() => saveMutation.mutate()}
            >
              {saveMutation.isPending ? '保存中...' : '保存报价单草稿'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 打印预览弹窗 */}
      <QuotationPrintModal
        quotationId={printQuotationId}
        onClose={() => setPrintQuotationId(null)}
      />

      {/* 提交确认 */}
      <ConfirmDialog
        open={Boolean(submitTarget)}
        onOpenChange={(open) => {
          if (!open) setSubmitTarget(null);
        }}
        title="确认提交报价单"
        description={
          submitTarget?.approvalRequired
            ? `报价单「${submitTarget.quoteNo}」已触发底价或折扣红线，提交后将进入「待审批」等待主管审核。`
            : `报价单「${submitTarget?.quoteNo ?? ''}」未触发审批红线，提交后将直接免审批准。`
        }
        confirmLabel="确认提交"
        loading={submitMutation.isPending}
        onConfirm={() => {
          if (submitTarget) submitMutation.mutate(submitTarget.id);
        }}
      />

      {/* 审批通过 */}
      <ConfirmDialog
        open={Boolean(approveTarget)}
        onOpenChange={(open) => {
          if (!open) setApproveTarget(null);
        }}
        title="审批通过报价单"
        description={`确认批准报价单「${approveTarget?.quoteNo ?? ''}」？批准后报价内容锁定，可直接发送客户或转为 PI。`}
        confirmLabel="审批通过"
        loading={approveMutation.isPending}
        onConfirm={() => {
          if (approveTarget) approveMutation.mutate(approveTarget.id);
        }}
      />

      {/* 审批驳回 */}
      <ConfirmDialog
        open={Boolean(rejectTarget)}
        onOpenChange={(open) => {
          if (!open) setRejectTarget(null);
        }}
        title="驳回报价单"
        description={`驳回后「${rejectTarget?.quoteNo ?? ''}」将退回业务员修改重提。请填写驳回原因。`}
        confirmLabel="确认驳回"
        destructive
        withReason
        reasonLabel="驳回原因"
        reasonRequired
        reasonPlaceholder="例如：PV 组件单价低于区域底价红线，请核对客户阶梯数量..."
        loading={rejectMutation.isPending}
        onConfirm={(reason) => {
          if (rejectTarget) {
            rejectMutation.mutate({ id: rejectTarget.id, rejectReason: reason });
          }
        }}
      />

      {/* 撤回草稿 */}
      <ConfirmDialog
        open={Boolean(withdrawTarget)}
        onOpenChange={(open) => {
          if (!open) setWithdrawTarget(null);
        }}
        title="撤回报价单至草稿"
        description={`确认将「${withdrawTarget?.quoteNo ?? ''}」撤回至草稿状态以便重新编辑？`}
        confirmLabel="确认撤回"
        loading={withdrawMutation.isPending}
        onConfirm={() => {
          if (withdrawTarget) withdrawMutation.mutate(withdrawTarget.id);
        }}
      />

      {/* 标记已发送 */}
      <ConfirmDialog
        open={Boolean(sendTarget)}
        onOpenChange={(open) => {
          if (!open) setSendTarget(null);
        }}
        title="标记报价单已发送"
        description={`确认将「${sendTarget?.quoteNo ?? ''}」标记为已发送给客户？`}
        confirmLabel="确认已发送"
        loading={sendMutation.isPending}
        onConfirm={() => {
          if (sendTarget) sendMutation.mutate(sendTarget.id);
        }}
      />

      {/* 登记客户确认 */}
      <ConfirmDialog
        open={Boolean(confirmTarget)}
        onOpenChange={(open) => {
          if (!open) setConfirmTarget(null);
        }}
        title="登记客户已确认报价"
        description={`确认客户已认可「${confirmTarget?.quoteNo ?? ''}」条款与总价？`}
        confirmLabel="确认已回签"
        loading={confirmMutation.isPending}
        onConfirm={() => {
          if (confirmTarget) confirmMutation.mutate(confirmTarget.id);
        }}
      />

      {/* 一键转 PI 弹窗 */}
      <Dialog
        open={Boolean(convertPiTarget)}
        onOpenChange={(open) => {
          if (!open) setConvertPiTarget(null);
        }}
      >
        <DialogContent className="sm:max-w-md">
          <DialogHeader>
            <DialogTitle>一键生成形式发票 (PI)</DialogTitle>
            <DialogDescription>
              基于已批准报价单「{convertPiTarget?.quoteNo}」生成形式发票，状态将变更为「已转PI」。
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-2 py-2">
            <Label>PI 编号（留空则由系统自动生成）</Label>
            <Input
              value={customPiNo}
              onChange={(e) => setCustomPiNo(e.target.value)}
              placeholder="例如：PI-20261206-001（可选）"
            />
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setConvertPiTarget(null)}>
              取消
            </Button>
            <Button
              disabled={convertPiMutation.isPending}
              onClick={() => convertPiMutation.mutate()}
            >
              {convertPiMutation.isPending ? '生成中...' : '生成 PI'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 删除确认 */}
      <ConfirmDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => {
          if (!open) setDeleteTarget(null);
        }}
        title="确认删除报价单"
        description={`删除「${deleteTarget?.quoteNo ?? ''}」后不可恢复（仅草稿与已驳回报价单支持删除）。`}
        confirmLabel="确认删除"
        destructive
        loading={deleteMutation.isPending}
        onConfirm={() => {
          if (deleteTarget) deleteMutation.mutate(deleteTarget.id);
        }}
      />
    </div>
  );
}
