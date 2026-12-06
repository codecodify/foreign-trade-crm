import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { ColumnDef } from '@tanstack/react-table';
import dayjs from 'dayjs';
import {
  ArrowLeftRight,
  ArrowRight,
  Ban,
  Building2,
  CalendarClock,
  Check,
  CheckCircle2,
  ClipboardCheck,
  Eye,
  FileInput,
  Lock,
  Pencil,
  Plus,
  Printer,
  RotateCcw,
  Sparkles,
  Trash2,
  Wallet,
  XCircle,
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
import { cn } from '@/lib/utils';
import { customerApi } from '@/modules/customer/api';
import { BizAttachmentPanel } from '@/modules/infra/BizAttachmentPanel';
import { opportunityApi } from '@/modules/opportunity/api';
import { productApi } from '@/modules/product/api';
import type { ProductItem } from '@/modules/product/types';
import { quotationApi } from '@/modules/quotation/api';
import {
  calcLineTotal,
  calcQuotationTotals,
  resolveDefaultExchangeRate,
} from '@/modules/quotation/pricing';
import { INCOTERMS } from '@/modules/quotation/types';
import { receiptApi } from '@/modules/receipt/api';
import {
  calcOrderReceiptProgress,
  getPaymentTypeLabel,
  getReceiptPlanStatusMeta,
  getReceiptStatusMeta,
} from '@/modules/receipt/receipt-helpers';
import { systemApi } from '@/modules/system/api';
import { OrderPrintModal } from './OrderPrintModal';
import { orderApi } from './api';
import {
  ORDER_FULFILLMENT_STEPS,
  canAdvanceFulfillment,
  canCancelOrder,
  canConfirmOrder,
  canCreateReceiptForOrder,
  canDeleteOrder,
  canEditOrder,
  canSubmitOrder,
  canWithdrawOrder,
  getAllowedNextFulfillmentStatuses,
  getOrderApprovalMeta,
  getOrderFulfillmentMeta,
} from './order-helpers';
import {
  ORDER_APPROVAL_STATUS_LIST,
  ORDER_FULFILLMENT_STATUS_LIST,
  type OrderItem,
  type OrderItemEntry,
} from './types';

interface DraftOrderLine {
  key: string;
  productId: string;
  quantity: number;
  unitPrice: string;
  remark: string;
}

interface OrderFormState {
  orderNo: string;
  title: string;
  customerId: string;
  opportunityId: string;
  quotationId: string;
  contactId: string;
  currency: string;
  exchangeRate: string;
  incoterm: string;
  paymentTerms: string;
  orderDate: string;
  deliveryDate: string;
  discountPercent: string;
  freightAmount: string;
  insuranceAmount: string;
  ownerUserId: string | null;
  performanceOwnerUserId: string | null;
  remark: string;
}

interface FromQuotationFormState {
  quotationId: string;
  orderNo: string;
  title: string;
  paymentTerms: string;
  orderDate: string;
  deliveryDate: string;
  performanceOwnerUserId: string | null;
  remark: string;
}

function makeRowKey(): string {
  return `${Date.now()}_${Math.random().toString(36).slice(2, 8)}`;
}

function makeDefaultOrderFormState(): OrderFormState {
  return {
    orderNo: '',
    title: '',
    customerId: '',
    opportunityId: '',
    quotationId: '',
    contactId: '',
    currency: 'USD',
    exchangeRate: '1',
    incoterm: 'FOB',
    paymentTerms: '',
    orderDate: dayjs().format('YYYY-MM-DD'),
    deliveryDate: dayjs().add(30, 'day').format('YYYY-MM-DD'),
    discountPercent: '0',
    freightAmount: '0',
    insuranceAmount: '0',
    ownerUserId: null,
    performanceOwnerUserId: null,
    remark: '',
  };
}

function makeEmptyOrderLine(): DraftOrderLine {
  return {
    key: makeRowKey(),
    productId: '',
    quantity: 1,
    unitPrice: '',
    remark: '',
  };
}

function makeDefaultFromQuotationState(quotationId = ''): FromQuotationFormState {
  return {
    quotationId,
    orderNo: '',
    title: '',
    paymentTerms: '30% T/T deposit in advance, 70% against copy of B/L',
    orderDate: dayjs().format('YYYY-MM-DD'),
    deliveryDate: dayjs().add(30, 'day').format('YYYY-MM-DD'),
    performanceOwnerUserId: null,
    remark: '',
  };
}

export function OrderPage() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [searchParams, setSearchParams] = useSearchParams();
  const perms = useAuthStore((s) => s.userInfo?.permissions);

  const canCreate = hasPermission(perms, 'order:order:create');
  const canUpdate = hasPermission(perms, 'order:order:update');
  const canDelete = hasPermission(perms, 'order:order:delete');
  const canSubmit = hasPermission(perms, 'order:order:submit');
  const canApprove = hasPermission(perms, 'order:order:approve');
  const canConfirm = hasPermission(perms, 'order:order:confirm');
  const canAdvanceStatus = hasPermission(perms, 'order:order:advance-status');
  const canCancel = hasPermission(perms, 'order:order:cancel');
  const canTransfer = hasPermission(perms, 'order:order:transfer');
  const canQueryCurrency = hasPermission(perms, 'system:currency:query');
  const canQueryPlan = hasPermission(perms, 'receipt:plan:query');
  const canCreatePlan = hasPermission(perms, 'receipt:plan:create');
  const canQueryReceipt = hasPermission(perms, 'receipt:receipt:query');
  const canCreateReceipt = hasPermission(perms, 'receipt:receipt:create');

  // 列表与筛选
  const [approvalTab, setApprovalTab] = useState<string>('ALL');
  const [fulfillmentFilter, setFulfillmentFilter] = useState<string>('ALL');
  const [pageNo, setPageNo] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [keyword, setKeyword] = useState('');
  const [ownerFilter, setOwnerFilter] = useState<string | null>(null);
  const [customerFilter, setCustomerFilter] = useState<string>(
    () => searchParams.get('customerId') ?? '',
  );

  // 详情抽屉与合同打印弹窗
  const [detailId, setDetailId] = useState<string | null>(null);
  const [printOrderId, setPrintOrderId] = useState<string | null>(null);

  // 直接新建 / 编辑弹窗
  const [formOpen, setFormOpen] = useState(false);
  const [editingOrder, setEditingOrder] = useState<OrderItem | null>(null);
  const [formState, setFormState] = useState<OrderFormState>(makeDefaultOrderFormState);
  const [lineItems, setLineItems] = useState<DraftOrderLine[]>([makeEmptyOrderLine()]);

  // 从报价单/PI 一键转订单弹窗
  const [fromQuoteOpen, setFromQuoteOpen] = useState(false);
  const [fromQuoteState, setFromQuoteState] = useState<FromQuotationFormState>(() =>
    makeDefaultFromQuotationState(),
  );

  // 状态流转弹窗
  const [submitTarget, setSubmitTarget] = useState<OrderItem | null>(null);
  const [approveTarget, setApproveTarget] = useState<OrderItem | null>(null);
  const [rejectTarget, setRejectTarget] = useState<OrderItem | null>(null);
  const [withdrawTarget, setWithdrawTarget] = useState<OrderItem | null>(null);
  const [confirmTarget, setConfirmTarget] = useState<OrderItem | null>(null);
  const [advanceTarget, setAdvanceTarget] = useState<OrderItem | null>(null);
  const [nextFulfillmentName, setNextFulfillmentName] = useState<string>('');
  const [cancelTarget, setCancelTarget] = useState<OrderItem | null>(null);
  const [transferTarget, setTransferTarget] = useState<OrderItem | null>(null);
  const [transferUserId, setTransferUserId] = useState<string | null>(null);
  const [transferPerf, setTransferPerf] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<OrderItem | null>(null);

  // 主列表查询
  const pageQuery = useQuery({
    queryKey: [
      'order',
      'page',
      { pageNo, pageSize, approvalTab, fulfillmentFilter, keyword, ownerFilter, customerFilter },
    ],
    queryFn: () =>
      orderApi.pageOrders({
        pageNo,
        pageSize,
        customerId: customerFilter.trim() || undefined,
        approvalStatus: approvalTab === 'ALL' ? undefined : Number(approvalTab),
        fulfillmentStatus:
          fulfillmentFilter === 'ALL' ? undefined : Number(fulfillmentFilter),
        ownerUserId: ownerFilter || undefined,
        keyword: keyword.trim() || undefined,
      }),
  });

  // 详情查询
  const detailQuery = useQuery({
    queryKey: ['order', 'detail', detailId],
    queryFn: () => orderApi.getOrder(detailId!),
    enabled: Boolean(detailId),
  });

  // 详情内的关联回款计划 & 回款单进度
  const detailPlansQuery = useQuery({
    queryKey: ['receipt', 'plan', 'by-order', detailId],
    queryFn: () =>
      receiptApi.pagePlans({ pageNo: 1, pageSize: 50, orderId: detailId! }),
    enabled: Boolean(detailId) && canQueryPlan,
  });

  const detailReceiptsQuery = useQuery({
    queryKey: ['receipt', 'by-order', detailId],
    queryFn: () =>
      receiptApi.pageReceipts({ pageNo: 1, pageSize: 50, orderId: detailId! }),
    enabled: Boolean(detailId) && canQueryReceipt,
  });

  // 基础数据下拉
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

  const convertibleQuotesQuery = useQuery({
    queryKey: ['quotation', 'lookup-convertible'],
    queryFn: () => quotationApi.pageQuotations({ pageNo: 1, pageSize: 100 }),
    enabled: fromQuoteOpen,
  });

  const selectedFromQuoteDetail = useQuery({
    queryKey: ['quotation', 'detail', fromQuoteState.quotationId],
    queryFn: () => quotationApi.getQuotation(fromQuoteState.quotationId),
    enabled: fromQuoteOpen && Boolean(fromQuoteState.quotationId),
  });

  const activeCustomerId = editingOrder
    ? editingOrder.customerId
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

  const customerQuotationsQuery = useQuery({
    queryKey: ['quotation', 'lookup-by-customer', activeCustomerId],
    queryFn: () =>
      quotationApi.pageQuotations({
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

  const convertibleQuotations = useMemo(
    () =>
      (convertibleQuotesQuery.data?.list ?? []).filter((q) =>
        [2, 4, 5, 6].includes(q.status),
      ),
    [convertibleQuotesQuery.data],
  );

  // URL 参数联动：?customerId= / ?orderId= / ?action=createFromQuotation&quotationId=
  useEffect(() => {
    const queryCustomerId = searchParams.get('customerId');
    const action = searchParams.get('action');
    if (queryCustomerId && action !== 'createFromQuotation') {
      setCustomerFilter(queryCustomerId);
      setPageNo(1);
    }

    const queryOrderId = searchParams.get('orderId');
    if (queryOrderId) {
      setDetailId(queryOrderId);
    }
    if (action === 'createFromQuotation') {
      const qId = searchParams.get('quotationId') ?? '';
      setFromQuoteState(makeDefaultFromQuotationState(qId));
      setFromQuoteOpen(true);

      const next = new URLSearchParams(searchParams);
      next.delete('action');
      next.delete('quotationId');
      setSearchParams(next, { replace: true });
    }
  }, [searchParams, setSearchParams]);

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

  const invalidateOrders = () => {
    void queryClient.invalidateQueries({ queryKey: ['order'] });
    void queryClient.invalidateQueries({ queryKey: ['statistics'] });
  };

  const buildValidatedEntries = (): OrderItemEntry[] => {
    const valid = lineItems.filter((r) => r.productId && Number(r.quantity) > 0);
    if (valid.length === 0) {
      throw new Error('销售订单至少需要包含一条有效的产品明细');
    }
    const seen = new Set<string>();
    for (const r of valid) {
      if (seen.has(r.productId)) {
        throw new Error('订单产品明细中存在重复产品，请合并数量后再保存');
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

  const saveOrderMutation = useMutation({
    mutationFn: async () => {
      if (!formState.title.trim()) {
        throw new Error('请输入销售订单名称');
      }
      if (!formState.customerId) {
        throw new Error('请选择关联私海客户');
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

      if (editingOrder) {
        return orderApi.updateOrder({
          id: editingOrder.id,
          title: formState.title.trim(),
          opportunityId: formState.opportunityId ? formState.opportunityId : null,
          quotationId: formState.quotationId ? formState.quotationId : null,
          contactId: formState.contactId ? formState.contactId : null,
          currency: formState.currency,
          exchangeRate,
          incoterm: formState.incoterm,
          paymentTerms: formState.paymentTerms.trim() || undefined,
          orderDate: formState.orderDate || undefined,
          deliveryDate: formState.deliveryDate || undefined,
          discountPercent,
          freightAmount,
          insuranceAmount,
          remark: formState.remark.trim() || undefined,
          items,
        });
      }

      return orderApi.createOrder({
        orderNo: formState.orderNo.trim() || undefined,
        title: formState.title.trim(),
        customerId: formState.customerId,
        opportunityId: formState.opportunityId || undefined,
        quotationId: formState.quotationId || undefined,
        contactId: formState.contactId || undefined,
        currency: formState.currency,
        exchangeRate,
        incoterm: formState.incoterm,
        paymentTerms: formState.paymentTerms.trim() || undefined,
        orderDate: formState.orderDate || undefined,
        deliveryDate: formState.deliveryDate || undefined,
        discountPercent,
        freightAmount,
        insuranceAmount,
        ownerUserId: formState.ownerUserId || undefined,
        performanceOwnerUserId: formState.performanceOwnerUserId || undefined,
        remark: formState.remark.trim() || undefined,
        items,
      });
    },
    onSuccess: (res) => {
      toast.success(editingOrder ? '销售订单已更新' : '销售订单草稿已创建');
      setFormOpen(false);
      invalidateOrders();
      if (!editingOrder && 'id' in res && res.id) {
        setDetailId(res.id);
      }
    },
    onError: (err) => {
      if (err instanceof Error) toast.error(err.message);
    },
  });

  const createFromQuoteMutation = useMutation({
    mutationFn: () => {
      if (!fromQuoteState.quotationId) {
        throw new Error('请选择来源报价单或 PI');
      }
      return orderApi.createOrderFromQuotation({
        quotationId: fromQuoteState.quotationId,
        orderNo: fromQuoteState.orderNo.trim() || undefined,
        title: fromQuoteState.title.trim() || undefined,
        paymentTerms: fromQuoteState.paymentTerms.trim() || undefined,
        orderDate: fromQuoteState.orderDate || undefined,
        deliveryDate: fromQuoteState.deliveryDate || undefined,
        performanceOwnerUserId: fromQuoteState.performanceOwnerUserId || undefined,
        remark: fromQuoteState.remark.trim() || undefined,
      });
    },
    onSuccess: (res) => {
      toast.success('已从报价单成功生成销售订单草稿');
      setFromQuoteOpen(false);
      invalidateOrders();
      if (res.id) {
        setDetailId(res.id);
      }
    },
    onError: (err) => {
      if (err instanceof Error) toast.error(err.message);
    },
  });

  const submitMutation = useMutation({
    mutationFn: (id: string) => orderApi.submitOrder(id),
    onSuccess: () => {
      toast.success('销售订单已提交审批');
      setSubmitTarget(null);
      invalidateOrders();
    },
  });

  const approveMutation = useMutation({
    mutationFn: (id: string) => orderApi.approveOrder(id),
    onSuccess: () => {
      toast.success('订单已审批通过（客户已自动标记成交、关联商机已赢单）');
      setApproveTarget(null);
      invalidateOrders();
      void queryClient.invalidateQueries({ queryKey: ['customer'] });
      void queryClient.invalidateQueries({ queryKey: ['opportunity'] });
    },
  });

  const rejectMutation = useMutation({
    mutationFn: ({ id, rejectReason }: { id: string; rejectReason: string }) =>
      orderApi.rejectOrder({ id, rejectReason }),
    onSuccess: () => {
      toast.success('订单已驳回');
      setRejectTarget(null);
      invalidateOrders();
    },
  });

  const withdrawMutation = useMutation({
    mutationFn: (id: string) => orderApi.withdrawOrder(id),
    onSuccess: () => {
      toast.success('订单已撤回至草稿');
      setWithdrawTarget(null);
      invalidateOrders();
    },
  });

  const confirmMutation = useMutation({
    mutationFn: (id: string) => orderApi.confirmOrder(id),
    onSuccess: () => {
      toast.success('订单已确认并锁定');
      setConfirmTarget(null);
      invalidateOrders();
    },
  });

  const advanceMutation = useMutation({
    mutationFn: () => {
      if (!advanceTarget || !nextFulfillmentName) {
        throw new Error('请选择目标履约状态');
      }
      return orderApi.advanceFulfillmentStatus({
        id: advanceTarget.id,
        targetFulfillmentStatus: nextFulfillmentName,
      });
    },
    onSuccess: () => {
      toast.success('订单履约状态已推进');
      setAdvanceTarget(null);
      invalidateOrders();
    },
    onError: (err) => {
      if (err instanceof Error) toast.error(err.message);
    },
  });

  const cancelMutation = useMutation({
    mutationFn: ({ id, cancelReason }: { id: string; cancelReason: string }) =>
      orderApi.cancelOrder({ id, cancelReason }),
    onSuccess: () => {
      toast.success('销售订单已取消');
      setCancelTarget(null);
      invalidateOrders();
    },
  });

  const transferMutation = useMutation({
    mutationFn: () => {
      if (!transferTarget || !transferUserId) {
        throw new Error('请选择目标负责人');
      }
      return orderApi.transferOrder({
        id: transferTarget.id,
        targetOwnerUserId: transferUserId,
        alsoTransferPerformance: transferPerf,
      });
    },
    onSuccess: () => {
      toast.success('销售订单负责人已转移');
      setTransferTarget(null);
      setTransferUserId(null);
      setTransferPerf(false);
      invalidateOrders();
    },
    onError: (err) => {
      if (err instanceof Error) toast.error(err.message);
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => orderApi.deleteOrder(id),
    onSuccess: () => {
      toast.success('销售订单已删除');
      if (deleteTarget && detailId === deleteTarget.id) {
        setDetailId(null);
      }
      setDeleteTarget(null);
      invalidateOrders();
    },
  });

  const openCreateModal = () => {
    setEditingOrder(null);
    const rate = resolveDefaultExchangeRate('USD', currencyConfigQuery.data);
    setFormState({
      ...makeDefaultOrderFormState(),
      exchangeRate: String(rate),
    });
    setLineItems([makeEmptyOrderLine()]);
    setFormOpen(true);
  };

  const openEditModal = async (order: OrderItem) => {
    try {
      const full =
        order.items && order.items.length > 0 ? order : await orderApi.getOrder(order.id);
      setEditingOrder(full);
      setFormState({
        orderNo: full.orderNo,
        title: full.title,
        customerId: full.customerId,
        opportunityId: full.opportunityId ?? '',
        quotationId: full.quotationId ?? '',
        contactId: full.contactId ?? '',
        currency: full.currency,
        exchangeRate: String(full.exchangeRate),
        incoterm: full.incoterm || 'FOB',
        paymentTerms: full.paymentTerms ?? '',
        orderDate: full.orderDate ?? dayjs().format('YYYY-MM-DD'),
        deliveryDate: full.deliveryDate ?? '',
        discountPercent: String(full.discountPercent ?? 0),
        freightAmount: String(full.freightAmount ?? 0),
        insuranceAmount: String(full.insuranceAmount ?? 0),
        ownerUserId: full.ownerUserId,
        performanceOwnerUserId: full.performanceOwnerUserId,
        remark: full.remark ?? '',
      });
      setLineItems(
        full.items.length > 0
          ? full.items.map((item) => ({
              key: item.id || makeRowKey(),
              productId: item.productId,
              quantity: item.quantity,
              unitPrice: String(item.unitPrice),
              remark: item.remark ?? '',
            }))
          : [makeEmptyOrderLine()],
      );
      setFormOpen(true);
    } catch {
      toast.error('加载订单明细失败');
    }
  };

  const openAdvanceModal = (order: OrderItem) => {
    const allowed = getAllowedNextFulfillmentStatuses(order.fulfillmentStatus);
    if (allowed.length === 0) return;
    setAdvanceTarget(order);
    setNextFulfillmentName(allowed[0]!.codeName);
  };

  const handleCloseDetail = (open: boolean) => {
    if (!open) {
      setDetailId(null);
      if (searchParams.has('orderId')) {
        const next = new URLSearchParams(searchParams);
        next.delete('orderId');
        setSearchParams(next, { replace: true });
      }
    }
  };

  const columns = useMemo<ColumnDef<OrderItem>[]>(
    () => [
      {
        accessorKey: 'orderNo',
        header: '订单编号 / 标题',
        cell: ({ row }) => {
          const o = row.original;
          return (
            <div className="min-w-[210px] space-y-0.5">
              <div className="flex items-center gap-1.5 font-mono text-xs font-semibold text-foreground">
                <span>{o.orderNo}</span>
                {o.locked && (
                  <StatusBadge
                    tone="info"
                    className="text-[10px]"
                    label={
                      <span className="inline-flex items-center gap-1">
                        <Lock className="h-2.5 w-2.5" />
                        已锁定
                      </span>
                    }
                  />
                )}
              </div>
              <div className="truncate text-xs text-foreground-muted">{o.title}</div>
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
        accessorKey: 'approvalStatus',
        header: '审批 / 履约状态',
        cell: ({ row }) => {
          const o = row.original;
          const appMeta = getOrderApprovalMeta(o.approvalStatus);
          const fulMeta = getOrderFulfillmentMeta(o.fulfillmentStatus);
          return (
            <div className="flex flex-wrap items-center gap-1.5">
              <StatusBadge tone={appMeta.tone} label={appMeta.label} />
              <StatusBadge tone={fulMeta.tone} label={fulMeta.label} />
            </div>
          );
        },
      },
      {
        accessorKey: 'totalAmount',
        header: '合同总金额',
        cell: ({ row }) => {
          const o = row.original;
          return (
            <div className="space-y-0.5 text-xs tabular-nums">
              <div className="font-semibold text-foreground">
                {formatCurrency(o.totalAmount, o.currency)}
              </div>
              <div className="text-foreground-subtle">
                {o.incoterm} · 汇率 {formatDecimal(o.exchangeRate, 4)}
              </div>
            </div>
          );
        },
      },
      {
        accessorKey: 'deliveryDate',
        header: '签约 / 约定交期',
        cell: ({ row }) => (
          <div className="space-y-0.5 text-xs text-foreground-muted tabular-nums">
            <div>签约：{formatDate(row.original.orderDate)}</div>
            <div>交期：{formatDate(row.original.deliveryDate)}</div>
          </div>
        ),
      },
      {
        accessorKey: 'ownerUserName',
        header: '处理人 / 业绩归属',
        cell: ({ row }) => {
          const o = row.original;
          return (
            <div className="space-y-0.5 text-xs">
              <div className="text-foreground">
                处理：{o.ownerUserName || `用户 #${o.ownerUserId}`}
              </div>
              <div className="text-foreground-subtle">
                业绩：{o.performanceOwnerUserName || `用户 #${o.performanceOwnerUserId}`}
              </div>
            </div>
          );
        },
      },
      {
        id: 'actions',
        header: '操作',
        cell: ({ row }) => {
          const o = row.original;
          return (
            <div
              className="flex items-center gap-1"
              onClick={(e) => e.stopPropagation()}
            >
              <Button
                variant="ghost"
                size="sm"
                className="h-7 px-2 text-xs"
                onClick={() => setDetailId(o.id)}
              >
                <Eye className="h-3.5 w-3.5" />
                详情
              </Button>
              <Button
                variant="ghost"
                size="sm"
                className="h-7 px-2 text-xs"
                onClick={() => setPrintOrderId(o.id)}
              >
                <Printer className="h-3.5 w-3.5" />
              </Button>
              {canSubmitOrder(o) && canSubmit && (
                <Button
                  variant="ghost"
                  size="sm"
                  className="h-7 px-2 text-xs text-primary-text"
                  onClick={() => setSubmitTarget(o)}
                >
                  提交
                </Button>
              )}
              {o.approvalStatus === 1 && canApprove && (
                <Button
                  variant="ghost"
                  size="sm"
                  className="h-7 px-2 text-xs text-success"
                  onClick={() => setApproveTarget(o)}
                >
                  审批
                </Button>
              )}
              {canConfirmOrder(o) && canConfirm && (
                <Button
                  variant="ghost"
                  size="sm"
                  className="h-7 px-2 text-xs text-primary-text"
                  onClick={() => setConfirmTarget(o)}
                >
                  确认锁定
                </Button>
              )}
              {canAdvanceFulfillment(o) && canAdvanceStatus && (
                <Button
                  variant="ghost"
                  size="sm"
                  className="h-7 px-2 text-xs text-primary-text"
                  onClick={() => openAdvanceModal(o)}
                >
                  推进
                </Button>
              )}
              {canEditOrder(o) && canUpdate && (
                <Button
                  variant="ghost"
                  size="sm"
                  className="h-7 px-2 text-xs"
                  onClick={() => void openEditModal(o)}
                >
                  <Pencil className="h-3.5 w-3.5" />
                </Button>
              )}
            </div>
          );
        },
      },
    ],
    [canAdvanceStatus, canApprove, canConfirm, canSubmit, canUpdate],
  );

  const detailOrder = detailQuery.data;
  const detailProgress = useMemo(() => {
    if (!detailOrder) return null;
    return calcOrderReceiptProgress(
      Number(detailOrder.totalAmount ?? 0),
      detailReceiptsQuery.data?.list ?? [],
    );
  }, [detailOrder, detailReceiptsQuery.data]);

  const activeFulfillmentAllowed = advanceTarget
    ? getAllowedNextFulfillmentStatuses(advanceTarget.fulfillmentStatus)
    : [];

  return (
    <div className="space-y-4">
      <PageHeader
        title="外贸销售订单与合同"
        description="管理报价单/PI 转正式合同订单、主管审批（同步标记客户成交与商机赢单）、确认锁定与生产出运跟踪"
        actions={
          canCreate && (
            <div className="flex flex-wrap items-center gap-2">
              <Button
                variant="outline"
                size="sm"
                onClick={() => {
                  setFromQuoteState(makeDefaultFromQuotationState());
                  setFromQuoteOpen(true);
                }}
              >
                <FileInput className="h-4 w-4" />
                从报价单转订单
              </Button>
              <Button size="sm" onClick={openCreateModal}>
                <Plus className="h-4 w-4" />
                新建销售订单
              </Button>
            </div>
          )
        }
      />

      {/* 审批状态 Tabs */}
      <Tabs
        value={approvalTab}
        onValueChange={(val) => {
          setApprovalTab(val);
          setPageNo(1);
        }}
      >
        <TabsList className="flex h-auto flex-wrap gap-1 p-1">
          <TabsTrigger value="ALL">全部订单</TabsTrigger>
          {ORDER_APPROVAL_STATUS_LIST.map((st) => (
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
        keywordPlaceholder="搜索订单号、标题、付款条件或备注..."
        onReset={() => {
          setKeyword('');
          setApprovalTab('ALL');
          setFulfillmentFilter('ALL');
          setOwnerFilter(null);
          setCustomerFilter('');
          setPageNo(1);
          if (searchParams.has('customerId')) {
            const next = new URLSearchParams(searchParams);
            next.delete('customerId');
            setSearchParams(next, { replace: true });
          }
        }}
      >
        <Select
          value={fulfillmentFilter}
          onValueChange={(val) => {
            setFulfillmentFilter(val);
            setPageNo(1);
          }}
        >
          <SelectTrigger className="h-8 w-[145px] text-xs">
            <SelectValue placeholder="履约状态" />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">全部履约状态</SelectItem>
            {ORDER_FULFILLMENT_STATUS_LIST.map((st) => (
              <SelectItem key={st.code} value={String(st.code)}>
                {st.label}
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
            placeholder="按跟单人筛选"
            className="h-8 text-xs"
          />
        </div>
      </FilterBar>

      {/* 列表表格 */}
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
        emptyTitle="暂无销售订单"
        emptyDescription="可从已批准报价单或 PI 一键生成，或点击右上角直接新建销售订单。"
      />

      {/* 订单详情抽屉 */}
      <DetailDrawer
        open={Boolean(detailId)}
        onOpenChange={handleCloseDetail}
        title={detailOrder ? `${detailOrder.orderNo} · ${detailOrder.title}` : '销售订单详情'}
        subtitle={
          detailOrder
            ? `${detailOrder.customerName || `客户 #${detailOrder.customerId}`} · ${detailOrder.incoterm} · ${detailOrder.currency}`
            : undefined
        }
        badges={
          detailOrder && (
            <>
              <StatusBadge
                tone={getOrderApprovalMeta(detailOrder.approvalStatus).tone}
                label={getOrderApprovalMeta(detailOrder.approvalStatus).label}
              />
              <StatusBadge
                tone={getOrderFulfillmentMeta(detailOrder.fulfillmentStatus).tone}
                label={getOrderFulfillmentMeta(detailOrder.fulfillmentStatus).label}
              />
              {detailOrder.locked && (
                <StatusBadge
                  tone="info"
                  label={
                    <span className="inline-flex items-center gap-1">
                      <Lock className="h-3 w-3" />
                      合同已锁定
                    </span>
                  }
                />
              )}
            </>
          )
        }
        actions={
          detailOrder && (
            <div className="flex flex-wrap items-center gap-1.5">
              <Button
                size="sm"
                variant="outline"
                onClick={() => setPrintOrderId(detailOrder.id)}
              >
                <Printer className="h-3.5 w-3.5" />
                打印合同 (A4)
              </Button>
              {canSubmitOrder(detailOrder) && canSubmit && (
                <Button size="sm" onClick={() => setSubmitTarget(detailOrder)}>
                  <Sparkles className="h-3.5 w-3.5" />
                  提交审批
                </Button>
              )}
              {detailOrder.approvalStatus === 1 && canApprove && (
                <>
                  <Button
                    size="sm"
                    className="bg-emerald-600 text-white hover:bg-emerald-700"
                    onClick={() => setApproveTarget(detailOrder)}
                  >
                    <Check className="h-3.5 w-3.5" />
                    审批通过
                  </Button>
                  <Button
                    size="sm"
                    variant="destructive"
                    onClick={() => setRejectTarget(detailOrder)}
                  >
                    <XCircle className="h-3.5 w-3.5" />
                    驳回
                  </Button>
                </>
              )}
              {canWithdrawOrder(detailOrder) && canSubmit && (
                <Button
                  size="sm"
                  variant="outline"
                  onClick={() => setWithdrawTarget(detailOrder)}
                >
                  <RotateCcw className="h-3.5 w-3.5" />
                  撤回草稿
                </Button>
              )}
              {canConfirmOrder(detailOrder) && canConfirm && (
                <Button size="sm" onClick={() => setConfirmTarget(detailOrder)}>
                  <Lock className="h-3.5 w-3.5" />
                  确认并锁定
                </Button>
              )}
              {canAdvanceFulfillment(detailOrder) && canAdvanceStatus && (
                <Button size="sm" onClick={() => openAdvanceModal(detailOrder)}>
                  <ArrowRight className="h-3.5 w-3.5" />
                  推进履约
                </Button>
              )}
              {canEditOrder(detailOrder) && canUpdate && (
                <Button
                  size="sm"
                  variant="outline"
                  onClick={() => void openEditModal(detailOrder)}
                >
                  <Pencil className="h-3.5 w-3.5" />
                  编辑
                </Button>
              )}
              {!getOrderFulfillmentMeta(detailOrder.fulfillmentStatus).codeName.includes(
                'COMPLETED',
              ) &&
                detailOrder.fulfillmentStatus !== 6 &&
                canTransfer && (
                  <Button
                    size="sm"
                    variant="outline"
                    onClick={() => {
                      setTransferTarget(detailOrder);
                      setTransferUserId(null);
                      setTransferPerf(false);
                    }}
                  >
                    <ArrowLeftRight className="h-3.5 w-3.5" />
                    转移
                  </Button>
                )}
              {canCancelOrder(detailOrder) && canCancel && (
                <Button
                  size="sm"
                  variant="outline"
                  className="text-danger hover:text-danger"
                  onClick={() => setCancelTarget(detailOrder)}
                >
                  <Ban className="h-3.5 w-3.5" />
                  取消订单
                </Button>
              )}
              {canDeleteOrder(detailOrder) && canDelete && (
                <Button
                  size="sm"
                  variant="ghost"
                  className="text-danger hover:text-danger"
                  onClick={() => setDeleteTarget(detailOrder)}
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
        ) : detailOrder ? (
          <div className="space-y-6">
            {/* 异常 / 已取消提示 */}
            {detailOrder.approvalStatus === 3 && detailOrder.rejectReason && (
              <div className="rounded-lg border border-danger/35 bg-danger-soft/50 px-4 py-3 text-xs text-danger">
                <div className="font-semibold">审批驳回原因：</div>
                <div className="mt-1">{detailOrder.rejectReason}</div>
              </div>
            )}

            {detailOrder.fulfillmentStatus === 6 ? (
              <div className="rounded-lg border border-danger/35 bg-danger-soft/50 px-4 py-3 text-xs text-danger">
                <div className="font-semibold">订单已取消</div>
                <div className="mt-1">
                  原因：{detailOrder.cancelReason || '—'} · 取消时间：
                  {formatDateTime(detailOrder.cancelTime)}
                </div>
              </div>
            ) : (
              /* 6 步外贸履约进度条 */
              <div className="rounded-xl border border-border bg-surface p-4">
                <div className="mb-3 flex items-center justify-between text-xs">
                  <span className="font-semibold text-foreground">外贸履约阶段进度</span>
                  {detailOrder.locked && (
                    <span className="inline-flex items-center gap-1 text-info">
                      <Lock className="h-3 w-3" />
                      已确认锁定，条款与金额不可修改
                    </span>
                  )}
                </div>
                <div className="grid grid-cols-3 gap-2 sm:grid-cols-6">
                  {ORDER_FULFILLMENT_STEPS.map((step) => {
                    const reached = detailOrder.fulfillmentStatus >= step.code;
                    const current = detailOrder.fulfillmentStatus === step.code;
                    return (
                      <div
                        key={step.code}
                        className={cn(
                          'flex flex-col items-center rounded-lg border px-2 py-2 text-center text-[11px] transition-colors',
                          current
                            ? 'border-primary bg-primary-soft/60 font-semibold text-primary-text'
                            : reached
                              ? 'border-success/30 bg-success-soft/40 text-success'
                              : 'border-border bg-surface-subtle/40 text-foreground-subtle',
                        )}
                      >
                        <CheckCircle2 className="mb-1 h-3.5 w-3.5" />
                        <span>{step.label}</span>
                      </div>
                    );
                  })}
                </div>
              </div>
            )}

            {/* 金额摘要卡片 */}
            <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
              <div className="rounded-lg border border-border bg-surface-subtle/40 p-3">
                <div className="text-xs text-foreground-muted">产品货值小计</div>
                <div className="mt-1 text-base font-semibold tabular-nums text-foreground">
                  {formatCurrency(detailOrder.itemsTotalAmount, detailOrder.currency)}
                </div>
              </div>
              <div className="rounded-lg border border-border bg-surface-subtle/40 p-3">
                <div className="text-xs text-foreground-muted">
                  整单折扣 ({formatDecimal(detailOrder.discountPercent, 2)}%)
                </div>
                <div className="mt-1 text-sm font-medium tabular-nums text-foreground">
                  运 {formatDecimal(detailOrder.freightAmount, 2)} / 保{' '}
                  {formatDecimal(detailOrder.insuranceAmount, 2)}
                </div>
              </div>
              <div className="rounded-lg border border-border bg-surface-subtle/40 p-3">
                <div className="text-xs text-foreground-muted">合同总金额</div>
                <div className="mt-1 text-base font-bold tabular-nums text-primary-text">
                  {formatCurrency(detailOrder.totalAmount, detailOrder.currency)}
                </div>
              </div>
              <div className="rounded-lg border border-border bg-surface-subtle/40 p-3">
                <div className="text-xs text-foreground-muted">签约 / 交货日期</div>
                <div className="mt-1 text-xs font-medium tabular-nums text-foreground">
                  <div>签约：{formatDate(detailOrder.orderDate)}</div>
                  <div className="mt-0.5">交期：{formatDate(detailOrder.deliveryDate)}</div>
                </div>
              </div>
            </div>

            {/* 归属人与交易条款 */}
            <div className="grid grid-cols-1 gap-2.5 rounded-xl border border-border bg-surface p-4 text-xs sm:grid-cols-2">
              <div>
                <span className="text-foreground-muted">日常跟单人：</span>
                <span className="font-medium text-foreground">
                  {detailOrder.ownerUserName || `用户 #${detailOrder.ownerUserId}`}
                </span>
              </div>
              <div>
                <span className="text-foreground-muted">业绩归属人：</span>
                <span className="font-medium text-foreground">
                  {detailOrder.performanceOwnerUserName ||
                    `用户 #${detailOrder.performanceOwnerUserId}`}
                </span>
              </div>
              <div>
                <span className="text-foreground-muted">贸易术语 / 汇率：</span>
                <span className="text-foreground">
                  {detailOrder.incoterm} · {detailOrder.currency} (
                  {formatDecimal(detailOrder.exchangeRate, 4)})
                </span>
              </div>
              <div>
                <span className="text-foreground-muted">付款条件：</span>
                <span className="text-foreground">{detailOrder.paymentTerms || '—'}</span>
              </div>
              {detailOrder.approveTime && (
                <div>
                  <span className="text-foreground-muted">审批时间：</span>
                  <span className="text-foreground">
                    {formatDateTime(detailOrder.approveTime)}
                  </span>
                </div>
              )}
              {detailOrder.confirmTime && (
                <div>
                  <span className="text-foreground-muted">确认锁定时间：</span>
                  <span className="text-foreground">
                    {formatDateTime(detailOrder.confirmTime)}
                  </span>
                </div>
              )}
              {detailOrder.completeTime && (
                <div>
                  <span className="text-foreground-muted">完成时间：</span>
                  <span className="text-foreground">
                    {formatDateTime(detailOrder.completeTime)}
                  </span>
                </div>
              )}
              {detailOrder.remark && (
                <div className="sm:col-span-2">
                  <span className="text-foreground-muted">备注：</span>
                  <span className="whitespace-pre-wrap text-foreground">
                    {detailOrder.remark}
                  </span>
                </div>
              )}
            </div>

            {/* 订单产品明细 */}
            <div className="space-y-2">
              <div className="flex items-center gap-2 text-sm font-semibold text-foreground">
                <ClipboardCheck className="h-4 w-4 text-primary-text" />
                订单产品明细 ({detailOrder.items.length})
              </div>
              <div className="overflow-x-auto rounded-lg border border-border">
                <table className="w-full text-xs">
                  <thead className="bg-surface-subtle/60 text-foreground-muted">
                    <tr>
                      <th className="px-3 py-2 text-left font-medium">SKU / 产品</th>
                      <th className="px-3 py-2 text-right font-medium">数量</th>
                      <th className="px-3 py-2 text-right font-medium">合同单价</th>
                      <th className="px-3 py-2 text-right font-medium">小计</th>
                      <th className="px-3 py-2 text-left font-medium">行备注</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-border">
                    {detailOrder.items.map((item) => (
                      <tr key={item.id}>
                        <td className="px-3 py-2">
                          <div className="font-medium text-foreground">{item.productName}</div>
                          <div className="text-[11px] text-foreground-subtle">{item.sku}</div>
                        </td>
                        <td className="px-3 py-2 text-right tabular-nums">
                          {item.quantity} {item.unit ?? ''}
                        </td>
                        <td className="px-3 py-2 text-right tabular-nums">
                          {formatCurrency(item.unitPrice, detailOrder.currency)}
                        </td>
                        <td className="px-3 py-2 text-right font-semibold tabular-nums">
                          {formatCurrency(item.totalPrice, detailOrder.currency)}
                        </td>
                        <td className="px-3 py-2 text-foreground-muted">
                          {item.remark || '—'}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>

            {/* 关联回款计划与回款进度 */}
            {(canQueryPlan || canQueryReceipt) && (
              <div className="space-y-3 rounded-xl border border-border bg-surface p-4">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="flex items-center gap-2 text-sm font-semibold text-foreground">
                    <Wallet className="h-4 w-4 text-primary-text" />
                    回款计划与资金进度
                  </div>
                  {canCreateReceiptForOrder(detailOrder) && (
                    <div className="flex flex-wrap items-center gap-1.5">
                      {canCreatePlan && (
                        <Button
                          size="sm"
                          variant="outline"
                          className="h-7 text-xs"
                          onClick={() =>
                            navigate(
                              `/receipt/plan?action=create&orderId=${encodeURIComponent(detailOrder.id)}`,
                            )
                          }
                        >
                          <CalendarClock className="h-3.5 w-3.5" />
                          制定回款计划
                        </Button>
                      )}
                      {canCreateReceipt && (
                        <Button
                          size="sm"
                          className="h-7 text-xs"
                          onClick={() =>
                            navigate(
                              `/receipt?action=create&orderId=${encodeURIComponent(detailOrder.id)}`,
                            )
                          }
                        >
                          <Plus className="h-3.5 w-3.5" />
                          登记回款单
                        </Button>
                      )}
                    </div>
                  )}
                </div>

                {detailProgress && canQueryReceipt && (
                  <div className="space-y-2 rounded-lg border border-border bg-surface-subtle/40 p-3 text-xs">
                    <div className="flex flex-wrap items-center justify-between gap-2 tabular-nums">
                      <span>
                        已审批实收：
                        <strong className="text-success">
                          {formatCurrency(detailProgress.approvedAmount, detailOrder.currency)}
                        </strong>{' '}
                        ({detailProgress.approvedPercent}%)
                      </span>
                      <span className="text-foreground-muted">
                        已占回款额度（含审批中/草稿）：
                        {formatCurrency(detailProgress.occupiedAmount, detailOrder.currency)} ·
                        剩余可登记：
                        <strong className="text-foreground">
                          {formatCurrency(detailProgress.remainingAmount, detailOrder.currency)}
                        </strong>
                      </span>
                    </div>
                    <div className="h-2 w-full overflow-hidden rounded-full bg-surface-subtle">
                      <div
                        className="h-full rounded-full bg-primary transition-all"
                        style={{ width: `${detailProgress.approvedPercent}%` }}
                      />
                    </div>
                  </div>
                )}

                {canQueryPlan && (
                  <div className="space-y-1.5">
                    <div className="text-xs font-medium text-foreground-muted">
                      分期回款计划 ({detailPlansQuery.data?.list.length ?? 0})
                    </div>
                    {(detailPlansQuery.data?.list.length ?? 0) === 0 ? (
                      <div className="rounded-lg border border-dashed border-border p-3 text-center text-xs text-foreground-subtle">
                        暂未制定分期回款计划
                      </div>
                    ) : (
                      <div className="space-y-1.5">
                        {detailPlansQuery.data!.list.map((plan) => {
                          const meta = getReceiptPlanStatusMeta(plan.status);
                          return (
                            <div
                              key={plan.id}
                              className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-border px-3 py-2 text-xs"
                            >
                              <div className="flex items-center gap-2">
                                <span className="font-medium text-foreground">
                                  第 {plan.periodNo} 期 · {getPaymentTypeLabel(plan.paymentType)}
                                </span>
                                <StatusBadge tone={meta.tone} label={meta.label} />
                              </div>
                              <div className="flex items-center gap-3 tabular-nums text-foreground-muted">
                                <span className="font-semibold text-foreground">
                                  {formatCurrency(plan.plannedAmount, plan.currency)}
                                </span>
                                <span>计划日：{formatDate(plan.plannedDate)}</span>
                              </div>
                            </div>
                          );
                        })}
                      </div>
                    )}
                  </div>
                )}

                {canQueryReceipt && (detailReceiptsQuery.data?.list.length ?? 0) > 0 && (
                  <div className="space-y-1.5">
                    <div className="text-xs font-medium text-foreground-muted">
                      回款单记录 ({detailReceiptsQuery.data!.list.length})
                    </div>
                    <div className="space-y-1.5">
                      {detailReceiptsQuery.data!.list.map((rec) => {
                        const rMeta = getReceiptStatusMeta(rec.status);
                        return (
                          <div
                            key={rec.id}
                            onClick={() =>
                              navigate(`/receipt?receiptId=${encodeURIComponent(rec.id)}`)
                            }
                            className="flex cursor-pointer flex-wrap items-center justify-between gap-2 rounded-lg border border-border px-3 py-2 text-xs hover:border-primary/45"
                          >
                            <div className="flex items-center gap-2">
                              <span className="font-mono font-semibold text-foreground">
                                {rec.receiptNo}
                              </span>
                              <StatusBadge tone={rMeta.tone} label={rMeta.label} />
                            </div>
                            <div className="flex items-center gap-3 tabular-nums text-foreground-muted">
                              <span className="font-semibold text-foreground">
                                {formatCurrency(rec.amount, rec.currency)}
                              </span>
                              <span>实收：{formatDecimal(rec.netReceivedAmount, 2)}</span>
                              <span>{formatDate(rec.receiptDate)}</span>
                            </div>
                          </div>
                        );
                      })}
                    </div>
                  </div>
                )}
              </div>
            )}

            <BizAttachmentPanel
              bizType="order"
              bizId={detailOrder.id}
              canUpload={canUpdate}
              canDelete={canUpdate}
            />
          </div>
        ) : (
          <EmptyState title="未找到销售订单" description="该订单可能已被删除或您暂无查看权限。" />
        )}
      </DetailDrawer>

      {/* 从报价单/PI 一键转订单弹窗 */}
      <Dialog open={fromQuoteOpen} onOpenChange={setFromQuoteOpen}>
        <DialogContent className="sm:max-w-lg max-h-[90vh] overflow-y-auto">
          <DialogHeader>
            <DialogTitle>从报价单 / PI 一键转销售订单</DialogTitle>
            <DialogDescription>
              自动继承原报价单客户、币种、建单汇率、贸易条款及全部产品明细，生成销售订单草稿。
            </DialogDescription>
          </DialogHeader>

          <div className="space-y-3.5 py-2">
            <div className="space-y-1.5">
              <Label>来源报价单 / PI *（仅支持已批准、已发送、已确认或已转 PI）</Label>
              <Select
                value={fromQuoteState.quotationId || '__NONE__'}
                onValueChange={(val) =>
                  setFromQuoteState((s) => ({
                    ...s,
                    quotationId: val === '__NONE__' ? '' : val,
                  }))
                }
              >
                <SelectTrigger>
                  <SelectValue placeholder="请选择可转化报价单" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="__NONE__">请选择报价单</SelectItem>
                  {convertibleQuotations.map((q) => (
                    <SelectItem key={q.id} value={q.id}>
                      {q.quoteNo}
                      {q.piNo ? ` / ${q.piNo}` : ''} · {q.customerName || `客户#${q.customerId}`} (
                      {formatCurrency(q.totalAmount, q.currency)})
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>

            {selectedFromQuoteDetail.data && (
              <div className="rounded-lg border border-border bg-surface-subtle/40 p-3 text-xs space-y-1">
                <div className="font-medium text-foreground">
                  客户：{selectedFromQuoteDetail.data.customerName} · 总额：
                  {formatCurrency(
                    selectedFromQuoteDetail.data.totalAmount,
                    selectedFromQuoteDetail.data.currency,
                  )}
                </div>
                <div className="text-foreground-muted">
                  术语：{selectedFromQuoteDetail.data.incoterm} · 明细行数：
                  {selectedFromQuoteDetail.data.items.length} 条
                </div>
              </div>
            )}

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              <div className="space-y-1.5">
                <Label>订单编号（留空自动生成）</Label>
                <Input
                  value={fromQuoteState.orderNo}
                  onChange={(e) =>
                    setFromQuoteState((s) => ({ ...s, orderNo: e.target.value }))
                  }
                  placeholder="例如：SO-20261206-001"
                />
              </div>
              <div className="space-y-1.5">
                <Label>订单名称（留空自动生成）</Label>
                <Input
                  value={fromQuoteState.title}
                  onChange={(e) =>
                    setFromQuoteState((s) => ({ ...s, title: e.target.value }))
                  }
                  placeholder={
                    selectedFromQuoteDetail.data
                      ? `${selectedFromQuoteDetail.data.customerName ?? '客户'} 销售订单 (${selectedFromQuoteDetail.data.quoteNo})`
                      : '销售订单标题'
                  }
                />
              </div>
              <div className="space-y-1.5">
                <Label>签约日期</Label>
                <Input
                  type="date"
                  value={fromQuoteState.orderDate}
                  onChange={(e) =>
                    setFromQuoteState((s) => ({ ...s, orderDate: e.target.value }))
                  }
                />
              </div>
              <div className="space-y-1.5">
                <Label>约定交货日期</Label>
                <Input
                  type="date"
                  value={fromQuoteState.deliveryDate}
                  onChange={(e) =>
                    setFromQuoteState((s) => ({ ...s, deliveryDate: e.target.value }))
                  }
                />
              </div>
            </div>

            <div className="space-y-1.5">
              <Label>付款条件</Label>
              <Input
                value={fromQuoteState.paymentTerms}
                onChange={(e) =>
                  setFromQuoteState((s) => ({ ...s, paymentTerms: e.target.value }))
                }
                placeholder="例如：30% T/T deposit in advance, 70% against B/L"
              />
            </div>

            <div className="space-y-1.5">
              <Label>独立业绩归属人（留空默认同业务负责人）</Label>
              <UserSelect
                value={fromQuoteState.performanceOwnerUserId}
                onChange={(id) =>
                  setFromQuoteState((s) => ({ ...s, performanceOwnerUserId: id }))
                }
                placeholder="默认同订单日常负责人"
              />
            </div>

            <div className="space-y-1.5">
              <Label>合同备注（留空继承报价单备注）</Label>
              <Textarea
                rows={2}
                value={fromQuoteState.remark}
                onChange={(e) =>
                  setFromQuoteState((s) => ({ ...s, remark: e.target.value }))
                }
              />
            </div>
          </div>

          <DialogFooter>
            <Button variant="outline" onClick={() => setFromQuoteOpen(false)}>
              取消
            </Button>
            <Button
              disabled={createFromQuoteMutation.isPending || !fromQuoteState.quotationId}
              onClick={() => createFromQuoteMutation.mutate()}
            >
              {createFromQuoteMutation.isPending ? '生成中...' : '生成销售订单'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 直接新建 / 编辑销售订单弹窗 */}
      <Dialog open={formOpen} onOpenChange={setFormOpen}>
        <DialogContent className="sm:max-w-4xl max-h-[92vh] overflow-y-auto">
          <DialogHeader>
            <DialogTitle>
              {editingOrder ? `编辑销售订单 · ${editingOrder.orderNo}` : '新建外贸销售订单'}
            </DialogTitle>
            <DialogDescription>
              锁定签约币种与建单汇率，支持分别指定日常跟单处理人与独立业绩归属人。
            </DialogDescription>
          </DialogHeader>

          <div className="space-y-5 py-2">
            <div className="grid grid-cols-1 gap-3.5 sm:grid-cols-3">
              {!editingOrder && (
                <div className="space-y-1.5">
                  <Label>订单编号（留空自动生成）</Label>
                  <Input
                    value={formState.orderNo}
                    onChange={(e) => setFormState((s) => ({ ...s, orderNo: e.target.value }))}
                    placeholder="SO-..."
                  />
                </div>
              )}

              <div className={cn('space-y-1.5', editingOrder ? 'sm:col-span-2' : 'sm:col-span-2')}>
                <Label>订单名称 / 合同标题 *</Label>
                <Input
                  value={formState.title}
                  onChange={(e) => setFormState((s) => ({ ...s, title: e.target.value }))}
                  placeholder="例如：Nordic Solar 550W 组件采购合同"
                />
              </div>

              <div className="space-y-1.5">
                <Label>关联私海客户 *</Label>
                <Select
                  disabled={Boolean(editingOrder)}
                  value={formState.customerId || '__NONE__'}
                  onValueChange={(val) =>
                    setFormState((s) => ({
                      ...s,
                      customerId: val === '__NONE__' ? '' : val,
                      contactId: '',
                      opportunityId: '',
                      quotationId: '',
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
                  disabled={!activeCustomerId}
                  value={formState.opportunityId || '__NONE__'}
                  onValueChange={(val) =>
                    setFormState((s) => ({
                      ...s,
                      opportunityId: val === '__NONE__' ? '' : val,
                    }))
                  }
                >
                  <SelectTrigger>
                    <SelectValue placeholder="不关联商机" />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="__NONE__">不关联商机</SelectItem>
                    {(customerOpportunitiesQuery.data?.list ?? []).map((opp) => (
                      <SelectItem key={opp.id} value={opp.id}>
                        {opp.name}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>

              <div className="space-y-1.5">
                <Label>关联报价单（可选）</Label>
                <Select
                  disabled={!activeCustomerId}
                  value={formState.quotationId || '__NONE__'}
                  onValueChange={(val) =>
                    setFormState((s) => ({
                      ...s,
                      quotationId: val === '__NONE__' ? '' : val,
                    }))
                  }
                >
                  <SelectTrigger>
                    <SelectValue placeholder="不关联报价单" />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="__NONE__">不关联报价单</SelectItem>
                    {(customerQuotationsQuery.data?.list ?? []).map((q) => (
                      <SelectItem key={q.id} value={q.id}>
                        {q.quoteNo} {q.piNo ? `/ ${q.piNo}` : ''}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>

              <div className="space-y-1.5">
                <Label>关联联系人（可选）</Label>
                <Select
                  disabled={!activeCustomerId}
                  value={formState.contactId || '__NONE__'}
                  onValueChange={(val) =>
                    setFormState((s) => ({
                      ...s,
                      contactId: val === '__NONE__' ? '' : val,
                    }))
                  }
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
                <Label>签约币种</Label>
                <Select
                  value={formState.currency}
                  onValueChange={(currency) => {
                    const rate = resolveDefaultExchangeRate(
                      currency,
                      currencyConfigQuery.data,
                    );
                    setFormState((s) => ({
                      ...s,
                      currency,
                      exchangeRate: editingOrder ? s.exchangeRate : String(rate),
                    }));
                  }}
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
                <Label>建单锁定汇率</Label>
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
                <Label>签约日期</Label>
                <Input
                  type="date"
                  value={formState.orderDate}
                  onChange={(e) =>
                    setFormState((s) => ({ ...s, orderDate: e.target.value }))
                  }
                />
              </div>

              <div className="space-y-1.5">
                <Label>约定交货日期</Label>
                <Input
                  type="date"
                  value={formState.deliveryDate}
                  onChange={(e) =>
                    setFormState((s) => ({ ...s, deliveryDate: e.target.value }))
                  }
                />
              </div>

              <div className="space-y-1.5 sm:col-span-3">
                <Label>付款条件 (Payment Terms)</Label>
                <Input
                  value={formState.paymentTerms}
                  onChange={(e) =>
                    setFormState((s) => ({ ...s, paymentTerms: e.target.value }))
                  }
                  placeholder="例如：30% T/T deposit in advance, 70% against copy of B/L"
                />
              </div>

              {!editingOrder && (
                <>
                  <div className="space-y-1.5">
                    <Label>日常跟单人（留空默认自己）</Label>
                    <UserSelect
                      value={formState.ownerUserId}
                      onChange={(id) =>
                        setFormState((s) => ({ ...s, ownerUserId: id }))
                      }
                      placeholder="默认当前登录用户"
                    />
                  </div>
                  <div className="space-y-1.5">
                    <Label>独立业绩归属人（留空同跟单人）</Label>
                    <UserSelect
                      value={formState.performanceOwnerUserId}
                      onChange={(id) =>
                        setFormState((s) => ({ ...s, performanceOwnerUserId: id }))
                      }
                      placeholder="默认同日常跟单人"
                    />
                  </div>
                </>
              )}
            </div>

            {/* 订单产品明细 */}
            <div className="space-y-2.5 rounded-xl border border-border bg-surface-subtle/30 p-4">
              <div className="flex items-center justify-between">
                <h4 className="text-sm font-semibold text-foreground">订单产品明细 *</h4>
                <Button
                  type="button"
                  size="sm"
                  variant="outline"
                  onClick={() => setLineItems((rows) => [...rows, makeEmptyOrderLine()])}
                >
                  <Plus className="h-3.5 w-3.5" />
                  添加产品行
                </Button>
              </div>

              <div className="space-y-2">
                {lineItems.map((row, idx) => {
                  const lineTotal = calcLineTotal(Number(row.quantity), Number(row.unitPrice));
                  return (
                    <div
                      key={row.key}
                      className="grid grid-cols-12 items-end gap-2 rounded-lg border border-border bg-surface p-2.5"
                    >
                      <div className="col-span-12 sm:col-span-4 space-y-1">
                        <Label className="text-xs">产品 #{idx + 1}</Label>
                        <Select
                          value={row.productId || '__NONE__'}
                          onValueChange={(val) => {
                            const pid = val === '__NONE__' ? '' : val;
                            const prod = pid ? productMap.get(pid) : undefined;
                            setLineItems((rows) =>
                              rows.map((r) =>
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
                            <SelectValue placeholder="请选择产品" />
                          </SelectTrigger>
                          <SelectContent>
                            <SelectItem value="__NONE__">请选择产品</SelectItem>
                            {(productsQuery.data?.list ?? []).map((p) => (
                              <SelectItem key={p.id} value={p.id}>
                                {p.sku} · {p.name}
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
                          }}
                        />
                      </div>
                      <div className="col-span-4 sm:col-span-2 space-y-1">
                        <Label className="text-xs">单价</Label>
                        <Input
                          type="number"
                          min={0}
                          step="0.01"
                          className="h-8 text-xs"
                          value={row.unitPrice}
                          onChange={(e) =>
                            setLineItems((rows) =>
                              rows.map((r) =>
                                r.key === row.key ? { ...r, unitPrice: e.target.value } : r,
                              ),
                            )
                          }
                        />
                      </div>
                      <div className="col-span-4 sm:col-span-2 space-y-1">
                        <Label className="text-xs">行小计</Label>
                        <div className="flex h-8 items-center rounded-md border border-border/60 bg-surface-subtle/40 px-2.5 text-xs font-semibold tabular-nums">
                          {formatDecimal(lineTotal, 2)}
                        </div>
                      </div>
                      <div className="col-span-10 sm:col-span-1 space-y-1">
                        <Input
                          className="h-8 text-xs"
                          placeholder="备注"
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
                      <div className="col-span-2 sm:col-span-1 flex justify-end">
                        <Button
                          type="button"
                          variant="ghost"
                          size="sm"
                          disabled={lineItems.length <= 1}
                          className="h-8 text-danger"
                          onClick={() =>
                            setLineItems((rows) => rows.filter((r) => r.key !== row.key))
                          }
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </Button>
                      </div>
                    </div>
                  );
                })}
              </div>
            </div>

            {/* 费用与汇总 */}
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
                    <Label className="text-xs">运费</Label>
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
                    <Label className="text-xs">保险费</Label>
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
                  <Label className="text-xs">合同备注</Label>
                  <Textarea
                    rows={2}
                    value={formState.remark}
                    onChange={(e) => setFormState((s) => ({ ...s, remark: e.target.value }))}
                  />
                </div>
              </div>

              <div className="rounded-xl border border-border bg-surface-subtle/40 p-4 text-xs space-y-1.5">
                <div className="flex justify-between text-foreground-muted">
                  <span>产品货值小计</span>
                  <span className="tabular-nums font-medium text-foreground">
                    {formatCurrency(liveTotals.itemsTotalAmount, formState.currency)}
                  </span>
                </div>
                <div className="flex justify-between text-foreground-muted">
                  <span>整单折扣减免 ({liveTotals.discountPercent}%)</span>
                  <span className="tabular-nums text-success">
                    -{formatCurrency(liveTotals.discountDeductionAmount, formState.currency)}
                  </span>
                </div>
                <div className="flex justify-between text-foreground-muted">
                  <span>运费 + 保险费</span>
                  <span className="tabular-nums">
                    +
                    {formatCurrency(
                      liveTotals.freightAmount + liveTotals.insuranceAmount,
                      formState.currency,
                    )}
                  </span>
                </div>
                <div className="flex justify-between border-t border-border pt-2 text-sm font-bold text-foreground">
                  <span>合同总金额</span>
                  <span className="tabular-nums text-primary-text">
                    {formatCurrency(liveTotals.totalAmount, formState.currency)}
                  </span>
                </div>
              </div>
            </div>
          </div>

          <DialogFooter>
            <Button variant="outline" onClick={() => setFormOpen(false)}>
              取消
            </Button>
            <Button
              disabled={saveOrderMutation.isPending}
              onClick={() => saveOrderMutation.mutate()}
            >
              {saveOrderMutation.isPending ? '保存中...' : '保存销售订单草稿'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 打印合同弹窗 */}
      <OrderPrintModal orderId={printOrderId} onClose={() => setPrintOrderId(null)} />

      {/* 提交审批 */}
      <ConfirmDialog
        open={Boolean(submitTarget)}
        onOpenChange={(open) => {
          if (!open) setSubmitTarget(null);
        }}
        title="确认提交订单审批"
        description={`提交「${submitTarget?.orderNo ?? ''}」后将进入「审批中」，等待主管或老板审核。`}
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
        title="确认审批通过销售订单"
        description={`审批通过「${approveTarget?.orderNo ?? ''}」后，系统将自动标记客户为「已成交」（低等级自动升至 B 级并豁免公海回收）、关联进行中商机推进为赢单，并开放回款登记。`}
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
        title="驳回销售订单"
        description={`驳回后「${rejectTarget?.orderNo ?? ''}」将退回业务员修改重提，请填写驳回原因。`}
        confirmLabel="确认驳回"
        destructive
        withReason
        reasonLabel="驳回原因"
        reasonRequired
        reasonPlaceholder="例如：交货期与工厂排产冲突，请调整交货日期或补充付款保函说明..."
        loading={rejectMutation.isPending}
        onConfirm={(reason) => {
          if (rejectTarget) rejectMutation.mutate({ id: rejectTarget.id, rejectReason: reason });
        }}
      />

      {/* 撤回草稿 */}
      <ConfirmDialog
        open={Boolean(withdrawTarget)}
        onOpenChange={(open) => {
          if (!open) setWithdrawTarget(null);
        }}
        title="撤回订单至草稿"
        description={`确认将「${withdrawTarget?.orderNo ?? ''}」撤回至草稿（若已确认锁定或已有下游回款将被拦截）？`}
        confirmLabel="确认撤回"
        loading={withdrawMutation.isPending}
        onConfirm={() => {
          if (withdrawTarget) withdrawMutation.mutate(withdrawTarget.id);
        }}
      />

      {/* 确认并锁定 */}
      <ConfirmDialog
        open={Boolean(confirmTarget)}
        onOpenChange={(open) => {
          if (!open) setConfirmTarget(null);
        }}
        title="确认并锁定销售订单"
        description={`确认锁定「${confirmTarget?.orderNo ?? ''}」后，订单将进入「已确认」状态，严禁再编辑、撤回或删除，后续可按生产、出运节点推进履约。`}
        confirmLabel="确认锁定"
        loading={confirmMutation.isPending}
        onConfirm={() => {
          if (confirmTarget) confirmMutation.mutate(confirmTarget.id);
        }}
      />

      {/* 推进履约状态弹窗 */}
      <Dialog
        open={Boolean(advanceTarget)}
        onOpenChange={(open) => {
          if (!open) setAdvanceTarget(null);
        }}
      >
        <DialogContent className="sm:max-w-md">
          <DialogHeader>
            <DialogTitle>推进订单履约状态</DialogTitle>
            <DialogDescription>
              订单「{advanceTarget?.orderNo}」当前处于「
              {getOrderFulfillmentMeta(advanceTarget?.fulfillmentStatus).label}」。
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-2 py-2">
            <Label>目标履约状态 *</Label>
            <Select value={nextFulfillmentName} onValueChange={setNextFulfillmentName}>
              <SelectTrigger>
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                {activeFulfillmentAllowed.map((st) => (
                  <SelectItem key={st.codeName} value={st.codeName}>
                    {st.label} ({st.codeName})
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setAdvanceTarget(null)}>
              取消
            </Button>
            <Button
              disabled={advanceMutation.isPending || !nextFulfillmentName}
              onClick={() => advanceMutation.mutate()}
            >
              {advanceMutation.isPending ? '提交中...' : '确认推进'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 取消订单 */}
      <ConfirmDialog
        open={Boolean(cancelTarget)}
        onOpenChange={(open) => {
          if (!open) setCancelTarget(null);
        }}
        title="取消销售订单"
        description={`取消「${cancelTarget?.orderNo ?? ''}」后不可恢复（若名下已存在回款计划或回款单将被系统拦截）。`}
        confirmLabel="确认取消订单"
        destructive
        withReason
        reasonLabel="取消原因"
        reasonRequired
        reasonPlaceholder="请输入客户取消合同或变更贸易方式的原因..."
        loading={cancelMutation.isPending}
        onConfirm={(reason) => {
          if (cancelTarget) cancelMutation.mutate({ id: cancelTarget.id, cancelReason: reason });
        }}
      />

      {/* 转移订单负责人 */}
      <Dialog
        open={Boolean(transferTarget)}
        onOpenChange={(open) => {
          if (!open) setTransferTarget(null);
        }}
      >
        <DialogContent className="sm:max-w-md">
          <DialogHeader>
            <DialogTitle>转移销售订单负责人</DialogTitle>
            <DialogDescription>
              将订单「{transferTarget?.orderNo}」的日常跟单处理权移交给团队其他成员。
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-4 py-2">
            <div className="space-y-1.5">
              <Label>目标负责人 *</Label>
              <UserSelect
                value={transferUserId}
                onChange={setTransferUserId}
                excludeUserIds={transferTarget ? [transferTarget.ownerUserId] : undefined}
                placeholder="选择新跟单负责人"
              />
            </div>
            <label className="flex items-start gap-2 rounded-lg border border-border bg-surface-subtle/40 p-3 text-xs cursor-pointer">
              <Checkbox
                checked={transferPerf}
                onCheckedChange={(checked) => setTransferPerf(Boolean(checked))}
                className="mt-0.5"
              />
              <div>
                <div className="font-medium text-foreground">同步转移独立业绩归属人</div>
                <div className="text-foreground-muted">
                  注：已审批通过的进行中订单通常保留原业绩归属人，未勾选时仅移交日常处理人。
                </div>
              </div>
            </label>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setTransferTarget(null)}>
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

      {/* 删除草稿确认 */}
      <ConfirmDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => {
          if (!open) setDeleteTarget(null);
        }}
        title="确认删除销售订单"
        description={`删除「${deleteTarget?.orderNo ?? ''}」后不可恢复（仅草稿或已驳回且未锁定的订单允许删除）。`}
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
