import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { ColumnDef } from '@tanstack/react-table';
import dayjs from 'dayjs';
import {
  AlertTriangle,
  Building2,
  Check,
  Eye,
  Lock,
  Pencil,
  Plus,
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
  formatCurrency,
  formatDate,
  formatDateTime,
  formatDecimal,
} from '@/core/utils/format';
import { orderApi } from '@/modules/order/api';
import { receiptApi } from './api';
import {
  calcNetReceivedAmount,
  calcOrderReceiptProgress,
  canDeleteReceipt,
  canEditReceipt,
  canSubmitReceipt,
  canWithdrawReceipt,
  getPaymentMethodLabel,
  getPaymentTypeLabel,
  getReceiptStatusMeta,
  isValidBankFee,
} from './receipt-helpers';
import {
  RECEIPT_PAYMENT_METHODS,
  RECEIPT_PAYMENT_TYPES,
  RECEIPT_STATUS_LIST,
  type ReceiptItem,
} from './types';

interface ReceiptFormState {
  receiptNo: string;
  orderId: string;
  planId: string;
  paymentType: string;
  paymentMethod: string;
  currency: string;
  exchangeRate: string;
  amount: string;
  bankFeeAmount: string;
  receiptDate: string;
  bankReference: string;
  ownerUserId: string | null;
  remark: string;
}

function makeDefaultReceiptForm(orderId = '', planId = ''): ReceiptFormState {
  return {
    receiptNo: '',
    orderId,
    planId,
    paymentType: 'DEPOSIT',
    paymentMethod: 'TT',
    currency: 'USD',
    exchangeRate: '1',
    amount: '',
    bankFeeAmount: '0',
    receiptDate: dayjs().format('YYYY-MM-DD'),
    bankReference: '',
    ownerUserId: null,
    remark: '',
  };
}

export function ReceiptPage() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [searchParams, setSearchParams] = useSearchParams();
  const perms = useAuthStore((s) => s.userInfo?.permissions);

  const canCreate = hasPermission(perms, 'receipt:receipt:create');
  const canUpdate = hasPermission(perms, 'receipt:receipt:update');
  const canDelete = hasPermission(perms, 'receipt:receipt:delete');
  const canSubmit = hasPermission(perms, 'receipt:receipt:submit');
  const canApprove = hasPermission(perms, 'receipt:receipt:approve');
  const canQueryOrder = hasPermission(perms, 'order:order:query');
  const canQueryPlan = hasPermission(perms, 'receipt:plan:query');

  const [statusTab, setStatusTab] = useState<string>('ALL');
  const [pageNo, setPageNo] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [keyword, setKeyword] = useState('');
  const [ownerFilter, setOwnerFilter] = useState<string | null>(null);

  const [detailId, setDetailId] = useState<string | null>(null);
  const [formOpen, setFormOpen] = useState(false);
  const [editingReceipt, setEditingReceipt] = useState<ReceiptItem | null>(null);
  const [formState, setFormState] = useState<ReceiptFormState>(() => makeDefaultReceiptForm());

  const [submitTarget, setSubmitTarget] = useState<ReceiptItem | null>(null);
  const [approveTarget, setApproveTarget] = useState<ReceiptItem | null>(null);
  const [rejectTarget, setRejectTarget] = useState<ReceiptItem | null>(null);
  const [withdrawTarget, setWithdrawTarget] = useState<ReceiptItem | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<ReceiptItem | null>(null);

  const pageQuery = useQuery({
    queryKey: [
      'receipt',
      'page',
      { pageNo, pageSize, statusTab, keyword, ownerFilter },
    ],
    queryFn: () =>
      receiptApi.pageReceipts({
        pageNo,
        pageSize,
        status: statusTab === 'ALL' ? undefined : Number(statusTab),
        ownerUserId: ownerFilter || undefined,
        keyword: keyword.trim() || undefined,
      }),
  });

  const detailQuery = useQuery({
    queryKey: ['receipt', 'detail', detailId],
    queryFn: () => receiptApi.getReceipt(detailId!),
    enabled: Boolean(detailId),
  });

  const approvedOrdersQuery = useQuery({
    queryKey: ['order', 'lookup-approved-active'],
    queryFn: () => orderApi.pageOrders({ pageNo: 1, pageSize: 100, approvalStatus: 2 }),
    enabled: formOpen && canQueryOrder,
  });

  const activeOrders = useMemo(
    () => (approvedOrdersQuery.data?.list ?? []).filter((o) => o.fulfillmentStatus !== 6),
    [approvedOrdersQuery.data],
  );

  const activeOrderId = editingReceipt
    ? editingReceipt.orderId
    : formOpen
      ? formState.orderId
      : '';

  const selectedOrderQuery = useQuery({
    queryKey: ['order', 'detail', activeOrderId],
    queryFn: () => orderApi.getOrder(activeOrderId),
    enabled: Boolean(activeOrderId) && formOpen && canQueryOrder,
  });

  const orderReceiptsQuery = useQuery({
    queryKey: ['receipt', 'by-order', activeOrderId],
    queryFn: () =>
      receiptApi.pageReceipts({ pageNo: 1, pageSize: 100, orderId: activeOrderId }),
    enabled: Boolean(activeOrderId) && formOpen,
  });

  const orderPlansQuery = useQuery({
    queryKey: ['receipt', 'plan', 'by-order', activeOrderId],
    queryFn: () =>
      receiptApi.pagePlans({ pageNo: 1, pageSize: 100, orderId: activeOrderId }),
    enabled: Boolean(activeOrderId) && formOpen && canQueryPlan,
  });

  // URL 参数联动：?receiptId= / ?action=create&orderId=&planId=
  useEffect(() => {
    const queryReceiptId = searchParams.get('receiptId');
    if (queryReceiptId) {
      setDetailId(queryReceiptId);
    }

    const action = searchParams.get('action');
    if (action === 'create') {
      const paramOrderId = searchParams.get('orderId') ?? '';
      const paramPlanId = searchParams.get('planId') ?? '';
      setEditingReceipt(null);
      setFormState(makeDefaultReceiptForm(paramOrderId, paramPlanId));
      setFormOpen(true);

      const next = new URLSearchParams(searchParams);
      next.delete('action');
      next.delete('orderId');
      next.delete('planId');
      setSearchParams(next, { replace: true });

      if (paramOrderId && canQueryOrder) {
        void orderApi
          .getOrder(paramOrderId)
          .then((ord) => {
            setFormState((s) => ({
              ...s,
              currency: ord.currency,
              exchangeRate: String(ord.exchangeRate),
            }));
          })
          .catch(() => {
            // 订单详情读取失败时不阻断打开弹窗
          });
      }
      if (paramPlanId && canQueryPlan) {
        void receiptApi
          .getPlan(paramPlanId)
          .then((plan) => {
            setFormState((s) => ({
              ...s,
              paymentType: plan.paymentType,
              amount: String(plan.plannedAmount),
              currency: plan.currency,
            }));
          })
          .catch(() => {
            // 计划详情读取失败时不阻断手工填写
          });
      }
    }
  }, [searchParams, setSearchParams, canQueryOrder, canQueryPlan]);

  // 当前订单已占用回款额度与可选计划列表
  const orderQuota = useMemo(() => {
    const ord = selectedOrderQuery.data;
    const orderTotal = Number(ord?.totalAmount ?? 0);
    const currency = ord?.currency ?? editingReceipt?.currency ?? formState.currency;
    const progress = calcOrderReceiptProgress(
      orderTotal,
      orderReceiptsQuery.data?.list ?? [],
      editingReceipt?.id,
    );
    const selectablePlans = (orderPlansQuery.data?.list ?? []).filter(
      (p) =>
        p.status === 0 &&
        (!p.receiptId || (editingReceipt && p.id === editingReceipt.planId)),
    );
    return {
      order: ord,
      currency,
      progress,
      selectablePlans,
    };
  }, [
    selectedOrderQuery.data,
    orderReceiptsQuery.data,
    orderPlansQuery.data,
    editingReceipt,
    formState.currency,
  ]);

  const parsedAmount = Number(formState.amount || 0);
  const parsedBankFee = Number(formState.bankFeeAmount || 0);
  const netReceivedPreview = calcNetReceivedAmount(parsedAmount, parsedBankFee);
  const bankFeeInvalid =
    formState.amount.trim() !== '' &&
    parsedAmount > 0 &&
    !isValidBankFee(parsedAmount, parsedBankFee);
  const exceedsRemaining =
    formState.amount.trim() !== '' &&
    orderQuota.progress.orderTotal > 0 &&
    parsedAmount > orderQuota.progress.remainingAmount;

  const invalidateReceipts = () => {
    void queryClient.invalidateQueries({ queryKey: ['receipt'] });
    void queryClient.invalidateQueries({ queryKey: ['order'] });
    void queryClient.invalidateQueries({ queryKey: ['statistics'] });
    void queryClient.invalidateQueries({ queryKey: ['activity', 'reminder'] });
  };

  const saveMutation = useMutation({
    mutationFn: async () => {
      const amount = Number(formState.amount);
      if (!Number.isFinite(amount) || amount <= 0) {
        throw new Error('回款金额必须大于 0');
      }
      const bankFeeAmount = Number(formState.bankFeeAmount || 0);
      if (!isValidBankFee(amount, bankFeeAmount)) {
        throw new Error('银行手续费需 >= 0 且必须严格小于回款金额');
      }
      const exchangeRate = Number(formState.exchangeRate);
      if (!Number.isFinite(exchangeRate) || exchangeRate <= 0) {
        throw new Error('到账汇率必须大于 0');
      }

      if (editingReceipt) {
        return receiptApi.updateReceipt({
          id: editingReceipt.id,
          planId: formState.planId ? formState.planId : null,
          paymentType: formState.paymentType,
          paymentMethod: formState.paymentMethod,
          currency: formState.currency,
          exchangeRate,
          amount,
          bankFeeAmount,
          receiptDate: formState.receiptDate || undefined,
          bankReference: formState.bankReference.trim() || undefined,
          remark: formState.remark.trim() || undefined,
        });
      }

      if (!formState.orderId) {
        throw new Error('请选择已审批通过且未取消的销售订单');
      }
      const ord = selectedOrderQuery.data;
      if (!ord) {
        throw new Error('正在读取订单信息，请稍后再试');
      }

      return receiptApi.createReceipt({
        receiptNo: formState.receiptNo.trim() || undefined,
        customerId: ord.customerId,
        orderId: ord.id,
        planId: formState.planId || undefined,
        paymentType: formState.paymentType,
        paymentMethod: formState.paymentMethod,
        currency: ord.currency,
        exchangeRate,
        amount,
        bankFeeAmount,
        receiptDate: formState.receiptDate || undefined,
        bankReference: formState.bankReference.trim() || undefined,
        ownerUserId: formState.ownerUserId || undefined,
        remark: formState.remark.trim() || undefined,
      });
    },
    onSuccess: (res) => {
      toast.success(editingReceipt ? '回款单已更新' : '回款单草稿已登记');
      setFormOpen(false);
      invalidateReceipts();
      if (!editingReceipt && 'id' in res && res.id) {
        setDetailId(res.id);
      }
    },
    onError: (err) => {
      if (err instanceof Error) toast.error(err.message);
    },
  });

  const submitMutation = useMutation({
    mutationFn: (id: string) => receiptApi.submitReceipt(id),
    onSuccess: () => {
      toast.success('回款单已提交财务/主管审批');
      setSubmitTarget(null);
      invalidateReceipts();
    },
  });

  const approveMutation = useMutation({
    mutationFn: (id: string) => receiptApi.approveReceipt(id),
    onSuccess: () => {
      toast.success('回款单已审批通过并锁定');
      setApproveTarget(null);
      invalidateReceipts();
    },
  });

  const rejectMutation = useMutation({
    mutationFn: ({ id, rejectReason }: { id: string; rejectReason: string }) =>
      receiptApi.rejectReceipt({ id, rejectReason }),
    onSuccess: () => {
      toast.success('回款单已驳回（绑定计划已释放可重新关联）');
      setRejectTarget(null);
      invalidateReceipts();
    },
  });

  const withdrawMutation = useMutation({
    mutationFn: (id: string) => receiptApi.withdrawReceipt(id),
    onSuccess: () => {
      toast.success('回款单已撤回至草稿');
      setWithdrawTarget(null);
      invalidateReceipts();
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => receiptApi.deleteReceipt(id),
    onSuccess: () => {
      toast.success('回款单已删除');
      if (deleteTarget && detailId === deleteTarget.id) {
        setDetailId(null);
      }
      setDeleteTarget(null);
      invalidateReceipts();
    },
  });

  const openCreateModal = () => {
    setEditingReceipt(null);
    setFormState(makeDefaultReceiptForm());
    setFormOpen(true);
  };

  const openEditModal = (receipt: ReceiptItem) => {
    setEditingReceipt(receipt);
    setFormState({
      receiptNo: receipt.receiptNo,
      orderId: receipt.orderId,
      planId: receipt.planId ?? '',
      paymentType: receipt.paymentType,
      paymentMethod: receipt.paymentMethod,
      currency: receipt.currency,
      exchangeRate: String(receipt.exchangeRate),
      amount: String(receipt.amount),
      bankFeeAmount: String(receipt.bankFeeAmount ?? 0),
      receiptDate: receipt.receiptDate ?? dayjs().format('YYYY-MM-DD'),
      bankReference: receipt.bankReference ?? '',
      ownerUserId: receipt.ownerUserId,
      remark: receipt.remark ?? '',
    });
    setFormOpen(true);
  };

  const handleCloseDetail = (open: boolean) => {
    if (!open) {
      setDetailId(null);
      if (searchParams.has('receiptId')) {
        const next = new URLSearchParams(searchParams);
        next.delete('receiptId');
        setSearchParams(next, { replace: true });
      }
    }
  };

  const columns = useMemo<ColumnDef<ReceiptItem>[]>(
    () => [
      {
        accessorKey: 'receiptNo',
        header: '回款单号 / 水单参考',
        cell: ({ row }) => {
          const r = row.original;
          return (
            <div className="space-y-0.5">
              <div className="flex items-center gap-1.5 font-mono text-xs font-semibold text-foreground">
                <span>{r.receiptNo}</span>
                {r.status === 2 && (
                  <StatusBadge
                    tone="success"
                    className="text-[10px]"
                    label={
                      <span className="inline-flex items-center gap-1">
                        <Lock className="h-2.5 w-2.5" />
                        已锁账
                      </span>
                    }
                  />
                )}
              </div>
              <div className="text-[11px] text-foreground-subtle">
                {r.bankReference ? `水单：${r.bankReference}` : `订单 #${r.orderId}`}
              </div>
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
        accessorKey: 'paymentType',
        header: '款项 / 收款方式',
        cell: ({ row }) => {
          const r = row.original;
          return (
            <div className="space-y-0.5 text-xs">
              <div className="font-medium text-foreground">
                {getPaymentTypeLabel(r.paymentType)}
              </div>
              <div className="text-foreground-subtle">
                {getPaymentMethodLabel(r.paymentMethod)} · 汇率 {formatDecimal(r.exchangeRate, 4)}
              </div>
            </div>
          );
        },
      },
      {
        accessorKey: 'amount',
        header: '冲抵金额 / 手续费 / 净额',
        cell: ({ row }) => {
          const r = row.original;
          return (
            <div className="space-y-0.5 text-xs tabular-nums">
              <div className="font-semibold text-foreground">
                {formatCurrency(r.amount, r.currency)}
              </div>
              <div className="text-foreground-subtle">
                扣费 {formatDecimal(r.bankFeeAmount, 2)} → 净额{' '}
                {formatDecimal(r.netReceivedAmount, 2)}
              </div>
            </div>
          );
        },
      },
      {
        accessorKey: 'status',
        header: '审批状态',
        cell: ({ row }) => {
          const meta = getReceiptStatusMeta(row.original.status);
          return <StatusBadge tone={meta.tone} label={meta.label} />;
        },
      },
      {
        accessorKey: 'receiptDate',
        header: '到账日期 / 登记人',
        cell: ({ row }) => {
          const r = row.original;
          return (
            <div className="space-y-0.5 text-xs">
              <div className="tabular-nums text-foreground">{formatDate(r.receiptDate)}</div>
              <div className="text-foreground-subtle">
                {r.ownerUserName || `用户 #${r.ownerUserId}`}
              </div>
            </div>
          );
        },
      },
      {
        id: 'actions',
        header: '操作',
        cell: ({ row }) => {
          const r = row.original;
          return (
            <div
              className="flex items-center gap-1"
              onClick={(e) => e.stopPropagation()}
            >
              <Button
                variant="ghost"
                size="sm"
                className="h-7 px-2 text-xs"
                onClick={() => setDetailId(r.id)}
              >
                <Eye className="h-3.5 w-3.5" />
                详情
              </Button>
              {canSubmitReceipt(r) && canSubmit && (
                <Button
                  variant="ghost"
                  size="sm"
                  className="h-7 px-2 text-xs text-primary-text"
                  onClick={() => setSubmitTarget(r)}
                >
                  提交
                </Button>
              )}
              {r.status === 1 && canApprove && (
                <Button
                  variant="ghost"
                  size="sm"
                  className="h-7 px-2 text-xs text-success"
                  onClick={() => setApproveTarget(r)}
                >
                  审批
                </Button>
              )}
              {canEditReceipt(r) && canUpdate && (
                <Button
                  variant="ghost"
                  size="sm"
                  className="h-7 px-2 text-xs"
                  onClick={() => openEditModal(r)}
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

  const detailRec = detailQuery.data;

  return (
    <div className="space-y-4">
      <PageHeader
        title="外贸回款单管理"
        description="登记客户实际到账水单、到账汇率与银行手续费，自动校验避免超收，财务审批通过后锁定不可修改"
        actions={
          canCreate && (
            <Button size="sm" onClick={openCreateModal}>
              <Plus className="h-4 w-4" />
              登记回款单
            </Button>
          )
        }
      />

      <Tabs
        value={statusTab}
        onValueChange={(val) => {
          setStatusTab(val);
          setPageNo(1);
        }}
      >
        <TabsList>
          <TabsTrigger value="ALL">全部回款单</TabsTrigger>
          {RECEIPT_STATUS_LIST.map((st) => (
            <TabsTrigger key={st.code} value={String(st.code)}>
              {st.label}
            </TabsTrigger>
          ))}
        </TabsList>
      </Tabs>

      <FilterBar
        keyword={keyword}
        onKeywordChange={(val) => {
          setKeyword(val);
          setPageNo(1);
        }}
        keywordPlaceholder="搜索回款单号、银行水单号或备注..."
        onReset={() => {
          setKeyword('');
          setStatusTab('ALL');
          setOwnerFilter(null);
          setPageNo(1);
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
        emptyTitle="暂无回款记录"
        emptyDescription="对已审批通过的销售订单点击「登记回款单」录入水单金额与手续费。"
      />

      {/* 回款单详情抽屉 */}
      <DetailDrawer
        open={Boolean(detailId)}
        onOpenChange={handleCloseDetail}
        title={detailRec ? `${detailRec.receiptNo} · ${getPaymentTypeLabel(detailRec.paymentType)}` : '回款单详情'}
        subtitle={
          detailRec
            ? `${detailRec.customerName || `客户 #${detailRec.customerId}`} · ${getPaymentMethodLabel(detailRec.paymentMethod)} · ${detailRec.currency}`
            : undefined
        }
        badges={
          detailRec && (
            <>
              <StatusBadge
                tone={getReceiptStatusMeta(detailRec.status).tone}
                label={getReceiptStatusMeta(detailRec.status).label}
              />
              {detailRec.status === 2 && (
                <StatusBadge
                  tone="success"
                  label={
                    <span className="inline-flex items-center gap-1">
                      <Lock className="h-3 w-3" />
                      审批通过 · 已审批锁账，不可修改或删除
                    </span>
                  }
                />
              )}
            </>
          )
        }
        actions={
          detailRec && (
            <div className="flex flex-wrap items-center gap-1.5">
              {canSubmitReceipt(detailRec) && canSubmit && (
                <Button size="sm" onClick={() => setSubmitTarget(detailRec)}>
                  <Sparkles className="h-3.5 w-3.5" />
                  提交审批
                </Button>
              )}
              {detailRec.status === 1 && canApprove && (
                <>
                  <Button
                    size="sm"
                    className="bg-emerald-600 text-white hover:bg-emerald-700"
                    onClick={() => setApproveTarget(detailRec)}
                  >
                    <Check className="h-3.5 w-3.5" />
                    审批通过
                  </Button>
                  <Button
                    size="sm"
                    variant="destructive"
                    onClick={() => setRejectTarget(detailRec)}
                  >
                    <XCircle className="h-3.5 w-3.5" />
                    驳回
                  </Button>
                </>
              )}
              {canWithdrawReceipt(detailRec) && canSubmit && (
                <Button
                  size="sm"
                  variant="outline"
                  onClick={() => setWithdrawTarget(detailRec)}
                >
                  <RotateCcw className="h-3.5 w-3.5" />
                  撤回草稿
                </Button>
              )}
              {canEditReceipt(detailRec) && canUpdate && (
                <Button
                  size="sm"
                  variant="outline"
                  onClick={() => openEditModal(detailRec)}
                >
                  <Pencil className="h-3.5 w-3.5" />
                  编辑
                </Button>
              )}
              {canDeleteReceipt(detailRec) && canDelete && (
                <Button
                  size="sm"
                  variant="ghost"
                  className="text-danger"
                  onClick={() => setDeleteTarget(detailRec)}
                >
                  <Trash2 className="h-3.5 w-3.5" />
                </Button>
              )}
            </div>
          )
        }
      >
        {detailQuery.isLoading ? (
          <Skeleton className="h-36 w-full" />
        ) : detailRec ? (
          <div className="space-y-5">
            {detailRec.status === 3 && detailRec.rejectReason && (
              <div className="rounded-lg border border-danger/35 bg-danger-soft/50 px-4 py-3 text-xs text-danger">
                <div className="font-semibold">审批驳回原因：</div>
                <div className="mt-1">{detailRec.rejectReason}</div>
              </div>
            )}

            <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
              <div className="rounded-lg border border-border bg-surface-subtle/40 p-3">
                <div className="text-xs text-foreground-muted">冲抵订单金额</div>
                <div className="mt-1 text-base font-bold tabular-nums text-foreground">
                  {formatCurrency(detailRec.amount, detailRec.currency)}
                </div>
              </div>
              <div className="rounded-lg border border-border bg-surface-subtle/40 p-3">
                <div className="text-xs text-foreground-muted">银行扣费</div>
                <div className="mt-1 text-sm font-medium tabular-nums text-foreground">
                  {formatCurrency(detailRec.bankFeeAmount, detailRec.currency)}
                </div>
              </div>
              <div className="rounded-lg border border-border bg-surface-subtle/40 p-3">
                <div className="text-xs text-foreground-muted">实收净额</div>
                <div className="mt-1 text-base font-bold tabular-nums text-success">
                  {formatCurrency(detailRec.netReceivedAmount, detailRec.currency)}
                </div>
              </div>
              <div className="rounded-lg border border-border bg-surface-subtle/40 p-3">
                <div className="text-xs text-foreground-muted">到账锁定汇率</div>
                <div className="mt-1 text-sm font-medium tabular-nums text-foreground">
                  {formatDecimal(detailRec.exchangeRate, 4)}
                </div>
              </div>
            </div>

            <div className="grid grid-cols-1 gap-2.5 rounded-xl border border-border bg-surface p-4 text-xs sm:grid-cols-2">
              <div>
                <span className="text-foreground-muted">到账日期：</span>
                <span className="tabular-nums font-medium text-foreground">
                  {formatDate(detailRec.receiptDate)}
                </span>
              </div>
              <div>
                <span className="text-foreground-muted">银行水单参考号：</span>
                <span className="font-mono text-foreground">
                  {detailRec.bankReference || '—'}
                </span>
              </div>
              <div>
                <span className="text-foreground-muted">关联订单：</span>
                <button
                  type="button"
                  onClick={() =>
                    navigate(`/order?orderId=${encodeURIComponent(detailRec.orderId)}`)
                  }
                  className="text-primary-text hover:underline cursor-pointer"
                >
                  查看订单 #{detailRec.orderId}
                </button>
              </div>
              <div>
                <span className="text-foreground-muted">关联回款计划：</span>
                {detailRec.planId ? (
                  <button
                    type="button"
                    onClick={() =>
                      navigate(`/receipt/plan?planId=${encodeURIComponent(detailRec.planId!)}`)
                    }
                    className="text-primary-text hover:underline cursor-pointer"
                  >
                    计划 #{detailRec.planId}
                  </button>
                ) : (
                  <span className="text-foreground-subtle">未绑定分期计划</span>
                )}
              </div>
              <div>
                <span className="text-foreground-muted">登记人：</span>
                <span className="text-foreground">
                  {detailRec.ownerUserName || `用户 #${detailRec.ownerUserId}`}
                </span>
              </div>
              <div>
                <span className="text-foreground-muted">创建时间：</span>
                <span className="text-foreground">{formatDateTime(detailRec.createTime)}</span>
              </div>
              {detailRec.approveTime && (
                <div className="sm:col-span-2">
                  <span className="text-foreground-muted">财务审批时间：</span>
                  <span className="text-success">{formatDateTime(detailRec.approveTime)}</span>
                </div>
              )}
              {detailRec.remark && (
                <div className="sm:col-span-2">
                  <span className="text-foreground-muted">备注：</span>
                  <span className="whitespace-pre-wrap text-foreground">
                    {detailRec.remark}
                  </span>
                </div>
              )}
            </div>
          </div>
        ) : (
          <EmptyState title="未找到回款单" />
        )}
      </DetailDrawer>

      {/* 新建 / 编辑回款单弹窗 */}
      <Dialog open={formOpen} onOpenChange={setFormOpen}>
        <DialogContent className="sm:max-w-xl max-h-[92vh] overflow-y-auto">
          <DialogHeader>
            <DialogTitle className="flex items-center gap-2">
              <Wallet className="h-4 w-4 text-primary-text" />
              {editingReceipt ? `修改回款单 · ${editingReceipt.receiptNo}` : '登记外贸回款单'}
            </DialogTitle>
            <DialogDescription>
              同一订单累计有效回款金额（含草稿与审批中）不得超过订单总金额；币种与关联订单保持一致。
            </DialogDescription>
          </DialogHeader>

          <div className="space-y-4 py-2">
            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              {!editingReceipt && (
                <div className="space-y-1.5">
                  <Label>回款单号（留空自动生成）</Label>
                  <Input
                    value={formState.receiptNo}
                    onChange={(e) =>
                      setFormState((s) => ({ ...s, receiptNo: e.target.value }))
                    }
                    placeholder="RC-..."
                  />
                </div>
              )}

              <div className="space-y-1.5">
                <Label>关联销售订单 *（仅已审批且未取消）</Label>
                <Select
                  disabled={Boolean(editingReceipt)}
                  value={formState.orderId || '__NONE__'}
                  onValueChange={(val) => {
                    const ordId = val === '__NONE__' ? '' : val;
                    const ord = activeOrders.find((o) => o.id === ordId);
                    setFormState((s) => ({
                      ...s,
                      orderId: ordId,
                      planId: '',
                      currency: ord?.currency ?? s.currency,
                      exchangeRate: ord ? String(ord.exchangeRate) : s.exchangeRate,
                    }));
                  }}
                >
                  <SelectTrigger>
                    <SelectValue placeholder="请选择销售订单" />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="__NONE__">请选择销售订单</SelectItem>
                    {activeOrders.map((o) => (
                      <SelectItem key={o.id} value={o.id}>
                        {o.orderNo} · {o.customerName || `客户#${o.customerId}`} (
                        {formatCurrency(o.totalAmount, o.currency)})
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
            </div>

            {/* 剩余可收额度实时提示栏 */}
            {activeOrderId && orderQuota.progress.orderTotal > 0 && (
              <div className="rounded-lg border border-border bg-surface-subtle/50 p-3 text-xs space-y-1.5">
                <div className="flex flex-wrap items-center justify-between gap-2 tabular-nums">
                  <span className="text-foreground-muted">
                    订单总额：
                    <strong className="text-foreground">
                      {formatCurrency(orderQuota.progress.orderTotal, orderQuota.currency)}
                    </strong>
                  </span>
                  <span className="text-foreground-muted">
                    已占用回款：
                    {formatCurrency(orderQuota.progress.occupiedAmount, orderQuota.currency)}
                  </span>
                  <span className="font-semibold text-primary-text">
                    剩余可登记额度：
                    {formatCurrency(orderQuota.progress.remainingAmount, orderQuota.currency)}
                  </span>
                </div>
              </div>
            )}

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              {canQueryPlan && (
                <div className="space-y-1.5 sm:col-span-2">
                  <Label>绑定分期回款计划（可选，仅显示未完成且未绑定的计划）</Label>
                  <Select
                    disabled={!activeOrderId}
                    value={formState.planId || '__NONE__'}
                    onValueChange={(val) => {
                      const pid = val === '__NONE__' ? '' : val;
                      const matchedPlan = orderQuota.selectablePlans.find((p) => p.id === pid);
                      setFormState((s) => ({
                        ...s,
                        planId: pid,
                        paymentType: matchedPlan ? matchedPlan.paymentType : s.paymentType,
                        amount:
                          matchedPlan && !editingReceipt
                            ? String(matchedPlan.plannedAmount)
                            : s.amount,
                      }));
                    }}
                  >
                    <SelectTrigger>
                      <SelectValue placeholder="不绑定回款计划" />
                    </SelectTrigger>
                    <SelectContent>
                      <SelectItem value="__NONE__">不绑定具体分期计划</SelectItem>
                      {orderQuota.selectablePlans.map((p) => (
                        <SelectItem key={p.id} value={p.id}>
                          第 {p.periodNo} 期 · {getPaymentTypeLabel(p.paymentType)} (
                          {formatCurrency(p.plannedAmount, p.currency)} · 计划{' '}
                          {formatDate(p.plannedDate)})
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                </div>
              )}

              <div className="space-y-1.5">
                <Label>款项类型 *</Label>
                <Select
                  value={formState.paymentType}
                  onValueChange={(val) =>
                    setFormState((s) => ({ ...s, paymentType: val }))
                  }
                >
                  <SelectTrigger>
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    {RECEIPT_PAYMENT_TYPES.map((t) => (
                      <SelectItem key={t.code} value={t.code}>
                        {t.label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>

              <div className="space-y-1.5">
                <Label>收款方式 *</Label>
                <Select
                  value={formState.paymentMethod}
                  onValueChange={(val) =>
                    setFormState((s) => ({ ...s, paymentMethod: val }))
                  }
                >
                  <SelectTrigger>
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    {RECEIPT_PAYMENT_METHODS.map((m) => (
                      <SelectItem key={m.code} value={m.code}>
                        {m.label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>

              <div className="space-y-1.5">
                <Label>结算币种（锁定同订单）</Label>
                <Input value={orderQuota.currency} disabled />
              </div>

              <div className="space-y-1.5">
                <Label>到账锁定汇率 *</Label>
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
                <Label>本次冲抵订单金额 ({orderQuota.currency}) *</Label>
                <Input
                  type="number"
                  min={0.01}
                  step="0.01"
                  value={formState.amount}
                  onChange={(e) =>
                    setFormState((s) => ({ ...s, amount: e.target.value }))
                  }
                  placeholder="例如：2850.00"
                />
                {exceedsRemaining && (
                  <p className="flex items-center gap-1 text-[11px] text-danger">
                    <AlertTriangle className="h-3 w-3 shrink-0" />
                    超出当前订单剩余可收金额（{orderQuota.progress.remainingAmount}），保存时将被系统拦截
                  </p>
                )}
              </div>

              <div className="space-y-1.5">
                <Label>银行扣费 / 手续费 ({orderQuota.currency})</Label>
                <Input
                  type="number"
                  min={0}
                  step="0.01"
                  value={formState.bankFeeAmount}
                  onChange={(e) =>
                    setFormState((s) => ({ ...s, bankFeeAmount: e.target.value }))
                  }
                />
                {bankFeeInvalid ? (
                  <p className="text-[11px] text-danger">
                    手续费必须大于等于 0 且严格小于回款金额
                  </p>
                ) : (
                  formState.amount.trim() !== '' && (
                    <p className="text-[11px] text-success tabular-nums">
                      预计实收净额：{formatCurrency(netReceivedPreview, orderQuota.currency)}
                    </p>
                  )
                )}
              </div>

              <div className="space-y-1.5">
                <Label>实际到账日期</Label>
                <Input
                  type="date"
                  value={formState.receiptDate}
                  onChange={(e) =>
                    setFormState((s) => ({ ...s, receiptDate: e.target.value }))
                  }
                />
              </div>

              <div className="space-y-1.5">
                <Label>银行水单参考号 (SWIFT / Ref)</Label>
                <Input
                  value={formState.bankReference}
                  onChange={(e) =>
                    setFormState((s) => ({ ...s, bankReference: e.target.value }))
                  }
                  placeholder="例如：SWIFT-20261206-001"
                />
              </div>

              {!editingReceipt && (
                <div className="space-y-1.5 sm:col-span-2">
                  <Label>登记负责人（留空默认自己）</Label>
                  <UserSelect
                    value={formState.ownerUserId}
                    onChange={(id) =>
                      setFormState((s) => ({ ...s, ownerUserId: id }))
                    }
                    placeholder="默认当前登录用户"
                  />
                </div>
              )}

              <div className="space-y-1.5 sm:col-span-2">
                <Label>备注说明</Label>
                <Textarea
                  rows={2}
                  value={formState.remark}
                  onChange={(e) => setFormState((s) => ({ ...s, remark: e.target.value }))}
                  placeholder="记录汇款人抬头、中间行扣费情况等..."
                />
              </div>
            </div>
          </div>

          <DialogFooter>
            <Button variant="outline" onClick={() => setFormOpen(false)}>
              取消
            </Button>
            <Button
              disabled={saveMutation.isPending || bankFeeInvalid}
              onClick={() => saveMutation.mutate()}
            >
              {saveMutation.isPending ? '保存中...' : '保存回款单草稿'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 提交审批 */}
      <ConfirmDialog
        open={Boolean(submitTarget)}
        onOpenChange={(open) => {
          if (!open) setSubmitTarget(null);
        }}
        title="确认提交回款单审批"
        description={`确认将回款单「${submitTarget?.receiptNo ?? ''}」（${formatCurrency(submitTarget?.amount, submitTarget?.currency)}）提交给财务或主管审核？`}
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
        title="确认财务审批通过"
        description={`审批通过「${approveTarget?.receiptNo ?? ''}」后将锁定账目，不可再修改、撤回或删除；若绑定了分期回款计划将自动标记为「已完成」。`}
        confirmLabel="审批通过并锁账"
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
        title="驳回回款单"
        description={`驳回后「${rejectTarget?.receiptNo ?? ''}」将释放原绑定的回款计划，退回登记人修改。`}
        confirmLabel="确认驳回"
        destructive
        withReason
        reasonLabel="驳回原因"
        reasonRequired
        reasonPlaceholder="例如：银行水单实收金额或付款账户与合同约定不一致，请核对..."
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
        title="撤回回款单至草稿"
        description={`确认将审批中的「${withdrawTarget?.receiptNo ?? ''}」撤回至草稿重新修改？`}
        confirmLabel="确认撤回"
        loading={withdrawMutation.isPending}
        onConfirm={() => {
          if (withdrawTarget) withdrawMutation.mutate(withdrawTarget.id);
        }}
      />

      {/* 删除草稿 */}
      <ConfirmDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => {
          if (!open) setDeleteTarget(null);
        }}
        title="确认删除回款单"
        description={`删除「${deleteTarget?.receiptNo ?? ''}」后不可恢复（已审批通过的回款单严禁删除）。`}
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
