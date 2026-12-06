import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { ColumnDef } from '@tanstack/react-table';
import dayjs from 'dayjs';
import {
  ArrowRight,
  Building2,
  CalendarClock,
  Eye,
  Pencil,
  Plus,
  Trash2,
  Wallet,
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
import { formatCurrency, formatDate, formatDateTime } from '@/core/utils/format';
import { orderApi } from '@/modules/order/api';
import { receiptApi } from './api';
import {
  canEditReceiptPlan,
  getPaymentTypeLabel,
  getReceiptPlanStatusMeta,
  isReceiptPlanDueSoon,
  isReceiptPlanOverdue,
} from './receipt-helpers';
import {
  RECEIPT_PAYMENT_TYPES,
  RECEIPT_PLAN_STATUS_LIST,
  type ReceiptPlanItem,
} from './types';

interface PlanFormState {
  orderId: string;
  periodNo: string;
  paymentType: string;
  plannedAmount: string;
  plannedDate: string;
  remindDays: string;
  ownerUserId: string | null;
  remark: string;
}

function makeDefaultPlanFormState(orderId = ''): PlanFormState {
  return {
    orderId,
    periodNo: '1',
    paymentType: 'DEPOSIT',
    plannedAmount: '',
    plannedDate: dayjs().add(7, 'day').format('YYYY-MM-DD'),
    remindDays: '3',
    ownerUserId: null,
    remark: '',
  };
}

export function ReceiptPlanPage() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [searchParams, setSearchParams] = useSearchParams();
  const perms = useAuthStore((s) => s.userInfo?.permissions);

  const canCreate = hasPermission(perms, 'receipt:plan:create');
  const canUpdate = hasPermission(perms, 'receipt:plan:update');
  const canDelete = hasPermission(perms, 'receipt:plan:delete');
  const canCreateReceipt = hasPermission(perms, 'receipt:receipt:create');
  const canQueryOrder = hasPermission(perms, 'order:order:query');

  const [statusTab, setStatusTab] = useState<string>('ALL');
  const [pageNo, setPageNo] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [orderFilter, setOrderFilter] = useState<string>('ALL');
  const [ownerFilter, setOwnerFilter] = useState<string | null>(null);

  const [detailId, setDetailId] = useState<string | null>(null);
  const [formOpen, setFormOpen] = useState(false);
  const [editingPlan, setEditingPlan] = useState<ReceiptPlanItem | null>(null);
  const [formState, setFormState] = useState<PlanFormState>(() => makeDefaultPlanFormState());
  const [periodTouched, setPeriodTouched] = useState(false);
  const [paymentTypeTouched, setPaymentTypeTouched] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<ReceiptPlanItem | null>(null);

  const pageQuery = useQuery({
    queryKey: [
      'receipt',
      'plan',
      'page',
      { pageNo, pageSize, statusTab, orderFilter, ownerFilter },
    ],
    queryFn: () =>
      receiptApi.pagePlans({
        pageNo,
        pageSize,
        status: statusTab === 'ALL' ? undefined : Number(statusTab),
        orderId: orderFilter === 'ALL' ? undefined : orderFilter,
        ownerUserId: ownerFilter || undefined,
      }),
  });

  const detailQuery = useQuery({
    queryKey: ['receipt', 'plan', 'detail', detailId],
    queryFn: () => receiptApi.getPlan(detailId!),
    enabled: Boolean(detailId),
  });

  const approvedOrdersQuery = useQuery({
    queryKey: ['order', 'lookup-approved-active'],
    queryFn: () => orderApi.pageOrders({ pageNo: 1, pageSize: 100, approvalStatus: 2 }),
    enabled: canQueryOrder,
  });

  const activeOrders = useMemo(
    () => (approvedOrdersQuery.data?.list ?? []).filter((o) => o.fulfillmentStatus !== 6),
    [approvedOrdersQuery.data],
  );

  const orderMap = useMemo(
    () => new Map(activeOrders.map((o) => [o.id, o])),
    [activeOrders],
  );

  const activeOrderId = editingPlan
    ? editingPlan.orderId
    : formOpen
      ? formState.orderId
      : '';

  const selectedOrderDetailQuery = useQuery({
    queryKey: ['order', 'detail', activeOrderId],
    queryFn: () => orderApi.getOrder(activeOrderId),
    enabled: Boolean(activeOrderId) && canQueryOrder,
  });

  const orderPlansQuery = useQuery({
    queryKey: ['receipt', 'plan', 'by-order', activeOrderId],
    queryFn: () =>
      receiptApi.pagePlans({ pageNo: 1, pageSize: 100, orderId: activeOrderId }),
    enabled: Boolean(activeOrderId) && formOpen,
  });

  // URL 参数联动：?planId= / ?action=create&orderId=
  useEffect(() => {
    const queryPlanId = searchParams.get('planId');
    if (queryPlanId) {
      setDetailId(queryPlanId);
    }
    const action = searchParams.get('action');
    if (action === 'create') {
      const orderId = searchParams.get('orderId') ?? '';
      setEditingPlan(null);
      setPeriodTouched(false);
      setPaymentTypeTouched(false);
      setFormState(makeDefaultPlanFormState(orderId));
      setFormOpen(true);

      const next = new URLSearchParams(searchParams);
      next.delete('action');
      next.delete('orderId');
      setSearchParams(next, { replace: true });
    }
  }, [searchParams, setSearchParams]);

  // 选中订单或打开编辑时计算剩余可排期额度
  const orderPlanStats = useMemo(() => {
    const orderObj =
      selectedOrderDetailQuery.data ?? orderMap.get(activeOrderId) ?? null;
    const orderTotal = Number(orderObj?.totalAmount ?? 0);
    const currency = orderObj?.currency ?? editingPlan?.currency ?? 'USD';
    const existingPlans = (orderPlansQuery.data?.list ?? []).filter(
      (p) => !editingPlan || p.id !== editingPlan.id,
    );
    const otherPlannedSum = existingPlans.reduce(
      (sum, p) => sum + Number(p.plannedAmount || 0),
      0,
    );
    const remainingPlannable = Math.max(
      0,
      Math.round((orderTotal - otherPlannedSum) * 10000) / 10000,
    );
    const maxPeriod = existingPlans.reduce((m, p) => Math.max(m, p.periodNo), 0);
    return {
      orderObj,
      orderTotal,
      currency,
      otherPlannedSum,
      remainingPlannable,
      nextPeriodNo: maxPeriod + 1,
    };
  }, [
    selectedOrderDetailQuery.data,
    orderMap,
    activeOrderId,
    orderPlansQuery.data,
    editingPlan,
  ]);

  // 选中订单且加载完已有计划后，自动填充下一期期数与默认款项类型
  useEffect(() => {
    if (!formOpen || editingPlan || !activeOrderId || !orderPlansQuery.data) {
      return;
    }
    const maxPeriod = (orderPlansQuery.data.list ?? []).reduce(
      (m, p) => Math.max(m, p.periodNo),
      0,
    );
    const nextPeriod = maxPeriod + 1;
    setFormState((s) => ({
      ...s,
      periodNo: periodTouched ? s.periodNo : String(nextPeriod),
      paymentType: paymentTypeTouched
        ? s.paymentType
        : nextPeriod > 1
          ? 'BALANCE'
          : 'DEPOSIT',
    }));
  }, [
    formOpen,
    editingPlan,
    activeOrderId,
    orderPlansQuery.data,
    periodTouched,
    paymentTypeTouched,
  ]);

  const invalidatePlans = () => {
    void queryClient.invalidateQueries({ queryKey: ['receipt', 'plan'] });
    void queryClient.invalidateQueries({ queryKey: ['order'] });
    void queryClient.invalidateQueries({ queryKey: ['activity', 'reminder'] });
  };

  const saveMutation = useMutation({
    mutationFn: async () => {
      const periodNo = Number(formState.periodNo);
      if (!Number.isInteger(periodNo) || periodNo < 1) {
        throw new Error('回款期数必须为 >= 1 的整数');
      }
      const plannedAmount = Number(formState.plannedAmount);
      if (!Number.isFinite(plannedAmount) || plannedAmount <= 0) {
        throw new Error('计划回款金额必须大于 0');
      }
      if (!formState.plannedDate) {
        throw new Error('请选择计划回款日期');
      }
      const remindDays = Number(formState.remindDays || 3);
      if (!Number.isInteger(remindDays) || remindDays < 0 || remindDays > 90) {
        throw new Error('提前提醒天数需为 0~90 的整数');
      }

      if (editingPlan) {
        return receiptApi.updatePlan({
          id: editingPlan.id,
          periodNo,
          paymentType: formState.paymentType,
          plannedAmount,
          plannedDate: formState.plannedDate,
          remindDays,
          remark: formState.remark.trim() || undefined,
        });
      }

      if (!formState.orderId) {
        throw new Error('请选择已审批通过的销售订单');
      }
      const targetOrder =
        selectedOrderDetailQuery.data ?? orderMap.get(formState.orderId);
      if (!targetOrder) {
        throw new Error('正在读取订单信息，请稍后再试');
      }

      return receiptApi.createPlan({
        customerId: targetOrder.customerId,
        orderId: targetOrder.id,
        periodNo,
        paymentType: formState.paymentType,
        currency: targetOrder.currency,
        plannedAmount,
        plannedDate: formState.plannedDate,
        remindDays,
        ownerUserId: formState.ownerUserId || undefined,
        remark: formState.remark.trim() || undefined,
      });
    },
    onSuccess: () => {
      toast.success(editingPlan ? '回款计划已更新' : '分期回款计划已创建');
      setFormOpen(false);
      invalidatePlans();
    },
    onError: (err) => {
      if (err instanceof Error) toast.error(err.message);
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => receiptApi.deletePlan(id),
    onSuccess: () => {
      toast.success('回款计划已删除');
      if (deleteTarget && detailId === deleteTarget.id) {
        setDetailId(null);
      }
      setDeleteTarget(null);
      invalidatePlans();
    },
  });

  const openCreateModal = () => {
    setEditingPlan(null);
    setPeriodTouched(false);
    setPaymentTypeTouched(false);
    setFormState(makeDefaultPlanFormState(orderFilter !== 'ALL' ? orderFilter : ''));
    setFormOpen(true);
  };

  const openEditModal = (plan: ReceiptPlanItem) => {
    setEditingPlan(plan);
    setFormState({
      orderId: plan.orderId,
      periodNo: String(plan.periodNo),
      paymentType: plan.paymentType,
      plannedAmount: String(plan.plannedAmount),
      plannedDate: plan.plannedDate,
      remindDays: String(plan.remindDays),
      ownerUserId: plan.ownerUserId,
      remark: plan.remark ?? '',
    });
    setFormOpen(true);
  };

  const handleCloseDetail = (open: boolean) => {
    if (!open) {
      setDetailId(null);
      if (searchParams.has('planId')) {
        const next = new URLSearchParams(searchParams);
        next.delete('planId');
        setSearchParams(next, { replace: true });
      }
    }
  };

  const columns = useMemo<ColumnDef<ReceiptPlanItem>[]>(
    () => [
      {
        accessorKey: 'periodNo',
        header: '期数 / 款项类型',
        cell: ({ row }) => {
          const plan = row.original;
          const ord = orderMap.get(plan.orderId);
          return (
            <div className="space-y-0.5">
              <div className="font-medium text-foreground">
                第 {plan.periodNo} 期 · {getPaymentTypeLabel(plan.paymentType)}
              </div>
              <div className="text-xs text-foreground-subtle">
                {ord ? `订单：${ord.orderNo}` : `订单 #${plan.orderId}`}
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
        accessorKey: 'plannedAmount',
        header: '计划回款金额',
        cell: ({ row }) => (
          <span className="font-semibold tabular-nums text-foreground">
            {formatCurrency(row.original.plannedAmount, row.original.currency)}
          </span>
        ),
      },
      {
        accessorKey: 'plannedDate',
        header: '计划日期 / 预警',
        cell: ({ row }) => {
          const p = row.original;
          const overdue = isReceiptPlanOverdue(p.plannedDate, p.status);
          const dueSoon =
            !overdue && isReceiptPlanDueSoon(p.plannedDate, p.status, p.remindDays);
          return (
            <div className="flex items-center gap-2 text-xs tabular-nums">
              <span className="text-foreground-muted">{formatDate(p.plannedDate)}</span>
              {overdue && <StatusBadge tone="danger" label="已逾期" className="text-[10px]" />}
              {dueSoon && <StatusBadge tone="warning" label="即将到期" className="text-[10px]" />}
            </div>
          );
        },
      },
      {
        accessorKey: 'status',
        header: '状态 / 关联回款',
        cell: ({ row }) => {
          const p = row.original;
          const meta = getReceiptPlanStatusMeta(p.status);
          return (
            <div className="flex items-center gap-2">
              <StatusBadge tone={meta.tone} label={meta.label} />
              {p.receiptId && (
                <button
                  type="button"
                  onClick={(e) => {
                    e.stopPropagation();
                    navigate(`/receipt?receiptId=${encodeURIComponent(p.receiptId!)}`);
                  }}
                  className="text-xs text-primary-text hover:underline cursor-pointer"
                >
                  查看回款单
                </button>
              )}
            </div>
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
          const p = row.original;
          const editable = canEditReceiptPlan(p);
          return (
            <div
              className="flex items-center gap-1"
              onClick={(e) => e.stopPropagation()}
            >
              <Button
                variant="ghost"
                size="sm"
                className="h-7 px-2 text-xs"
                onClick={() => setDetailId(p.id)}
              >
                <Eye className="h-3.5 w-3.5" />
                详情
              </Button>
              {editable && canCreateReceipt && (
                <Button
                  variant="ghost"
                  size="sm"
                  className="h-7 px-2 text-xs text-primary-text"
                  onClick={() =>
                    navigate(
                      `/receipt?action=create&orderId=${encodeURIComponent(p.orderId)}&planId=${encodeURIComponent(p.id)}`,
                    )
                  }
                >
                  <Wallet className="h-3.5 w-3.5" />
                  登记回款
                </Button>
              )}
              {editable && canUpdate && (
                <Button
                  variant="ghost"
                  size="sm"
                  className="h-7 px-2 text-xs"
                  onClick={() => openEditModal(p)}
                >
                  <Pencil className="h-3.5 w-3.5" />
                </Button>
              )}
              {editable && canDelete && (
                <Button
                  variant="ghost"
                  size="sm"
                  className="h-7 px-2 text-xs text-danger"
                  onClick={() => setDeleteTarget(p)}
                >
                  <Trash2 className="h-3.5 w-3.5" />
                </Button>
              )}
            </div>
          );
        },
      },
    ],
    [canCreateReceipt, canDelete, canUpdate, navigate, orderMap],
  );

  const detailPlan = detailQuery.data;
  const detailEditable = detailPlan ? canEditReceiptPlan(detailPlan) : false;
  const exceedsRemaining =
    formState.plannedAmount.trim() !== '' &&
    orderPlanStats.orderTotal > 0 &&
    Number(formState.plannedAmount) > orderPlanStats.remainingPlannable;

  return (
    <div className="space-y-4">
      <PageHeader
        title="分期回款计划"
        description="针对已审批通过的销售订单制定定金/中期款/尾款收款计划，并自动触发到期提醒"
        actions={
          canCreate && (
            <Button size="sm" onClick={openCreateModal}>
              <Plus className="h-4 w-4" />
              新建回款计划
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
          <TabsTrigger value="ALL">全部计划</TabsTrigger>
          {RECEIPT_PLAN_STATUS_LIST.map((st) => (
            <TabsTrigger key={st.code} value={String(st.code)}>
              {st.label}
            </TabsTrigger>
          ))}
        </TabsList>
      </Tabs>

      <FilterBar
        onReset={() => {
          setStatusTab('ALL');
          setOrderFilter('ALL');
          setOwnerFilter(null);
          setPageNo(1);
        }}
      >
        {canQueryOrder && (
          <Select
            value={orderFilter}
            onValueChange={(val) => {
              setOrderFilter(val);
              setPageNo(1);
            }}
          >
            <SelectTrigger className="h-8 w-[240px] text-xs">
              <SelectValue placeholder="按关联订单筛选" />
            </SelectTrigger>
            <SelectContent>
              <SelectItem value="ALL">全部已审批订单</SelectItem>
              {activeOrders.map((o) => (
                <SelectItem key={o.id} value={o.id}>
                  {o.orderNo} · {o.customerName || `客户#${o.customerId}`}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        )}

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
        emptyTitle="暂无分期回款计划"
        emptyDescription="对已审批通过的销售订单制定定金或尾款收款计划，方便逾期预警与水单核销。"
      />

      {/* 回款计划详情抽屉 */}
      <DetailDrawer
        open={Boolean(detailId)}
        onOpenChange={handleCloseDetail}
        title={
          detailPlan
            ? `第 ${detailPlan.periodNo} 期 · ${getPaymentTypeLabel(detailPlan.paymentType)}`
            : '回款计划详情'
        }
        subtitle={
          detailPlan
            ? `${detailPlan.customerName || `客户 #${detailPlan.customerId}`} · 订单 #${detailPlan.orderId}`
            : undefined
        }
        badges={
          detailPlan && (
            <>
              <StatusBadge
                tone={getReceiptPlanStatusMeta(detailPlan.status).tone}
                label={getReceiptPlanStatusMeta(detailPlan.status).label}
              />
              {isReceiptPlanOverdue(detailPlan.plannedDate, detailPlan.status) && (
                <StatusBadge tone="danger" label="已逾期" />
              )}
            </>
          )
        }
        actions={
          detailPlan && (
            <div className="flex flex-wrap items-center gap-1.5">
              {detailEditable && canCreateReceipt && (
                <Button
                  size="sm"
                  onClick={() =>
                    navigate(
                      `/receipt?action=create&orderId=${encodeURIComponent(detailPlan.orderId)}&planId=${encodeURIComponent(detailPlan.id)}`,
                    )
                  }
                >
                  <Wallet className="h-3.5 w-3.5" />
                  登记回款
                </Button>
              )}
              {detailPlan.receiptId && (
                <Button
                  size="sm"
                  variant="outline"
                  onClick={() =>
                    navigate(`/receipt?receiptId=${encodeURIComponent(detailPlan.receiptId!)}`)
                  }
                >
                  查看关联回款单
                  <ArrowRight className="h-3.5 w-3.5" />
                </Button>
              )}
              {detailEditable && canUpdate && (
                <Button
                  size="sm"
                  variant="outline"
                  onClick={() => openEditModal(detailPlan)}
                >
                  <Pencil className="h-3.5 w-3.5" />
                  编辑
                </Button>
              )}
              {detailEditable && canDelete && (
                <Button
                  size="sm"
                  variant="ghost"
                  className="text-danger"
                  onClick={() => setDeleteTarget(detailPlan)}
                >
                  <Trash2 className="h-3.5 w-3.5" />
                </Button>
              )}
            </div>
          )
        }
      >
        {detailQuery.isLoading ? (
          <Skeleton className="h-32 w-full" />
        ) : detailPlan ? (
          <div className="space-y-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="rounded-lg border border-border bg-surface-subtle/40 p-3">
                <div className="text-xs text-foreground-muted">计划回款金额</div>
                <div className="mt-1 text-lg font-bold tabular-nums text-primary-text">
                  {formatCurrency(detailPlan.plannedAmount, detailPlan.currency)}
                </div>
              </div>
              <div className="rounded-lg border border-border bg-surface-subtle/40 p-3">
                <div className="text-xs text-foreground-muted">计划日期 / 提前预警</div>
                <div className="mt-1 text-sm font-medium tabular-nums text-foreground">
                  {formatDate(detailPlan.plannedDate)}（提前 {detailPlan.remindDays} 天）
                </div>
              </div>
            </div>

            <div className="grid grid-cols-1 gap-2 rounded-xl border border-border bg-surface p-4 text-xs sm:grid-cols-2">
              <div>
                <span className="text-foreground-muted">负责人：</span>
                <span className="font-medium text-foreground">
                  {detailPlan.ownerUserName || `用户 #${detailPlan.ownerUserId}`}
                </span>
              </div>
              <div>
                <span className="text-foreground-muted">创建时间：</span>
                <span className="text-foreground">{formatDateTime(detailPlan.createTime)}</span>
              </div>
              <div className="sm:col-span-2">
                <span className="text-foreground-muted">关联订单：</span>
                <button
                  type="button"
                  onClick={() =>
                    navigate(`/order?orderId=${encodeURIComponent(detailPlan.orderId)}`)
                  }
                  className="text-primary-text hover:underline cursor-pointer"
                >
                  查看订单 #{detailPlan.orderId}
                </button>
              </div>
              {detailPlan.remark && (
                <div className="sm:col-span-2">
                  <span className="text-foreground-muted">备注：</span>
                  <span className="whitespace-pre-wrap text-foreground">
                    {detailPlan.remark}
                  </span>
                </div>
              )}
            </div>
          </div>
        ) : (
          <EmptyState title="未找到回款计划" />
        )}
      </DetailDrawer>

      {/* 新建 / 编辑回款计划弹窗 */}
      <Dialog open={formOpen} onOpenChange={setFormOpen}>
        <DialogContent className="sm:max-w-lg max-h-[90vh] overflow-y-auto">
          <DialogHeader>
            <DialogTitle className="flex items-center gap-2">
              <CalendarClock className="h-4 w-4 text-primary-text" />
              {editingPlan ? `修改第 ${editingPlan.periodNo} 期回款计划` : '新建分期回款计划'}
            </DialogTitle>
            <DialogDescription>
              同一订单下所有分期计划总额不可超过订单总金额；一个回款计划只能绑定一笔回款单。
            </DialogDescription>
          </DialogHeader>

          <div className="space-y-3.5 py-2">
            <div className="space-y-1.5">
              <Label>关联销售订单 *（仅已审批且未取消订单）</Label>
              <Select
                disabled={Boolean(editingPlan)}
                value={formState.orderId || '__NONE__'}
                onValueChange={(val) => {
                  const nextOrderId = val === '__NONE__' ? '' : val;
                  setPeriodTouched(false);
                  setPaymentTypeTouched(false);
                  setFormState((s) => ({
                    ...s,
                    orderId: nextOrderId,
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

            {activeOrderId && orderPlanStats.orderTotal > 0 && (
              <div className="rounded-lg border border-border bg-surface-subtle/40 p-3 text-xs space-y-1">
                <div className="flex justify-between tabular-nums">
                  <span className="text-foreground-muted">订单总金额：</span>
                  <span className="font-semibold text-foreground">
                    {formatCurrency(orderPlanStats.orderTotal, orderPlanStats.currency)}
                  </span>
                </div>
                <div className="flex justify-between tabular-nums">
                  <span className="text-foreground-muted">其他期已排期：</span>
                  <span className="text-foreground">
                    {formatCurrency(orderPlanStats.otherPlannedSum, orderPlanStats.currency)}
                  </span>
                </div>
                <div className="flex justify-between tabular-nums">
                  <span className="text-foreground-muted">剩余可排期额度：</span>
                  <span className="font-semibold text-primary-text">
                    {formatCurrency(orderPlanStats.remainingPlannable, orderPlanStats.currency)}
                  </span>
                </div>
              </div>
            )}

            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1.5">
                <Label>
                  期数 *
                  {!editingPlan && activeOrderId && (
                    <span className="ml-1 text-[11px] font-normal text-foreground-subtle">
                      (建议第 {orderPlanStats.nextPeriodNo} 期)
                    </span>
                  )}
                </Label>
                <Input
                  type="number"
                  min={1}
                  value={formState.periodNo}
                  onChange={(e) => {
                    setPeriodTouched(true);
                    setFormState((s) => ({ ...s, periodNo: e.target.value }));
                  }}
                />
              </div>

              <div className="space-y-1.5">
                <Label>款项类型 *</Label>
                <Select
                  value={formState.paymentType}
                  onValueChange={(val) => {
                    setPaymentTypeTouched(true);
                    setFormState((s) => ({ ...s, paymentType: val }));
                  }}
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
                <Label>计划回款金额 ({orderPlanStats.currency}) *</Label>
                <Input
                  type="number"
                  min={0.01}
                  step="0.01"
                  value={formState.plannedAmount}
                  onChange={(e) =>
                    setFormState((s) => ({ ...s, plannedAmount: e.target.value }))
                  }
                  placeholder={
                    orderPlanStats.remainingPlannable > 0
                      ? `最多 ${orderPlanStats.remainingPlannable}`
                      : '0.00'
                  }
                />
                {exceedsRemaining && (
                  <p className="text-[11px] text-danger">
                    已超过当前订单剩余可排期额度（{orderPlanStats.remainingPlannable}）
                  </p>
                )}
              </div>

              <div className="space-y-1.5">
                <Label>计划回款日期 *</Label>
                <Input
                  type="date"
                  value={formState.plannedDate}
                  onChange={(e) =>
                    setFormState((s) => ({ ...s, plannedDate: e.target.value }))
                  }
                />
              </div>

              <div className="space-y-1.5">
                <Label>到期提前提醒天数</Label>
                <Input
                  type="number"
                  min={0}
                  max={90}
                  value={formState.remindDays}
                  onChange={(e) =>
                    setFormState((s) => ({ ...s, remindDays: e.target.value }))
                  }
                />
              </div>

              {!editingPlan && (
                <div className="space-y-1.5">
                  <Label>负责人（留空默认自己）</Label>
                  <UserSelect
                    value={formState.ownerUserId}
                    onChange={(id) =>
                      setFormState((s) => ({ ...s, ownerUserId: id }))
                    }
                    placeholder="默认当前登录用户"
                  />
                </div>
              )}
            </div>

            <div className="space-y-1.5">
              <Label>备注</Label>
              <Textarea
                rows={2}
                value={formState.remark}
                onChange={(e) => setFormState((s) => ({ ...s, remark: e.target.value }))}
                placeholder="例如：合同签订后 5 个工作日内支付 30% 定金"
              />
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
              {saveMutation.isPending ? '保存中...' : '保存回款计划'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => {
          if (!open) setDeleteTarget(null);
        }}
        title="确认删除回款计划"
        description={`删除第 ${deleteTarget?.periodNo ?? ''} 期计划后不可恢复（已绑定回款单或已完成的计划禁止删除）。`}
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
