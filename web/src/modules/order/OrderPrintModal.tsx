import { useQuery } from '@tanstack/react-query';
import { Printer, X } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Dialog, DialogContent, DialogTitle } from '@/components/ui/dialog';
import { Skeleton } from '@/components/ui/skeleton';
import { formatDate, formatDecimal } from '@/core/utils/format';
import { calcQuotationTotals } from '@/modules/quotation/pricing';
import { orderApi } from './api';
import { getOrderFulfillmentMeta } from './order-helpers';

interface OrderPrintModalProps {
  orderId: string | null;
  onClose: () => void;
}

export function OrderPrintModal({ orderId, onClose }: OrderPrintModalProps) {
  const detailQuery = useQuery({
    queryKey: ['order', 'detail', orderId],
    queryFn: () => orderApi.getOrder(orderId!),
    enabled: Boolean(orderId),
  });

  const o = detailQuery.data;
  const summary = o
    ? calcQuotationTotals({
        lineTotals: o.items.map((item) => Number(item.totalPrice ?? 0)),
        discountPercent: Number(o.discountPercent ?? 0),
        freightAmount: Number(o.freightAmount ?? 0),
        insuranceAmount: Number(o.insuranceAmount ?? 0),
      })
    : null;

  return (
    <Dialog
      open={Boolean(orderId)}
      onOpenChange={(open) => {
        if (!open) onClose();
      }}
    >
      <DialogContent
        hideClose
        className="print-sheet max-h-[92vh] w-[calc(100%-2rem)] max-w-4xl overflow-hidden p-0 print:static print:left-0 print:top-0 print:max-h-none print:w-full print:max-w-none print:translate-x-0 print:translate-y-0 print:border-0 print:shadow-none"
      >
        <DialogTitle className="sr-only">销售合同与订单 (Sales Contract) 打印预览</DialogTitle>

        <div className="no-print flex items-center justify-between border-b border-border bg-surface-subtle/60 px-5 py-3">
          <div className="text-sm font-medium text-foreground">
            销售合同 / 订单 A4 预览 · {o?.orderNo ?? ''}
          </div>
          <div className="flex items-center gap-2">
            <Button size="sm" disabled={!o} onClick={() => window.print()}>
              <Printer className="h-4 w-4" />
              打印 / 导出 PDF (A4)
            </Button>
            <Button size="sm" variant="ghost" onClick={onClose}>
              <X className="h-4 w-4" />
              关闭
            </Button>
          </div>
        </div>

        <div className="max-h-[calc(92vh-56px)] overflow-y-auto bg-neutral-100 p-6 dark:bg-neutral-900 print:max-h-none print:overflow-visible print:bg-white print:p-0">
          {detailQuery.isLoading || !o || !summary ? (
            <div className="mx-auto max-w-[794px] rounded-lg bg-white p-8 shadow-sm">
              <Skeleton className="h-8 w-56" />
              <Skeleton className="mt-6 h-48 w-full" />
            </div>
          ) : (
            <div className="mx-auto max-w-[794px] rounded-md border border-slate-200 bg-white p-10 text-slate-900 shadow-sm print:max-w-none print:border-0 print:p-0 print:shadow-none">
              <div className="flex items-start justify-between border-b-2 border-slate-900 pb-5">
                <div>
                  <div className="text-xs font-semibold uppercase tracking-[0.2em] text-emerald-800">
                    International Trade Contract
                  </div>
                  <h2 className="mt-1 text-2xl font-bold tracking-tight text-slate-900">
                    SALES CONTRACT / ORDER
                  </h2>
                  <p className="text-xs text-slate-500">外贸销售合同与履约订单</p>
                </div>

                <div className="text-right text-xs leading-relaxed">
                  <div>
                    <span className="font-medium text-slate-500">Contract / Order No.：</span>
                    <span className="font-mono font-semibold text-slate-900">{o.orderNo}</span>
                  </div>
                  <div>
                    <span className="font-medium text-slate-500">Order Date / 签约日期：</span>
                    <span className="tabular-nums">{formatDate(o.orderDate ?? o.createTime)}</span>
                  </div>
                  <div>
                    <span className="font-medium text-slate-500">Delivery Date / 约定交期：</span>
                    <span className="tabular-nums font-medium">{formatDate(o.deliveryDate)}</span>
                  </div>
                  <div>
                    <span className="font-medium text-slate-500">Status / 履约状态：</span>
                    <span className="font-medium text-slate-900">
                      {getOrderFulfillmentMeta(o.fulfillmentStatus).label}
                      {o.locked ? ' (已确认锁定)' : ''}
                    </span>
                  </div>
                </div>
              </div>

              <div className="mt-6 grid grid-cols-2 gap-6 rounded-md border border-slate-200 bg-slate-50/70 p-4 text-xs">
                <div className="space-y-1.5">
                  <div className="font-semibold uppercase tracking-wider text-slate-500">
                    Buyer &amp; Subject / 买方与合同标的
                  </div>
                  <div className="text-sm font-semibold text-slate-900">
                    {o.customerName || `Customer #${o.customerId}`}
                  </div>
                  <div className="text-slate-700 font-medium">{o.title}</div>
                  <div className="text-slate-600">
                    Sales Owner / 业务跟单：{o.ownerUserName || `User #${o.ownerUserId}`}
                  </div>
                </div>

                <div className="space-y-1.5">
                  <div className="font-semibold uppercase tracking-wider text-slate-500">
                    Trade &amp; Settlement / 贸易与付款条件
                  </div>
                  <div className="grid grid-cols-2 gap-y-1">
                    <span className="text-slate-500">Incoterm 贸易术语：</span>
                    <span className="font-semibold text-slate-900">{o.incoterm}</span>
                    <span className="text-slate-500">Currency 合同币种：</span>
                    <span className="font-semibold text-slate-900">{o.currency}</span>
                    <span className="text-slate-500">FX Rate 建单汇率：</span>
                    <span className="tabular-nums text-slate-900">
                      {formatDecimal(o.exchangeRate, 4)}
                    </span>
                    <span className="text-slate-500">Payment 付款条件：</span>
                    <span className="font-medium text-slate-900">{o.paymentTerms || '—'}</span>
                  </div>
                </div>
              </div>

              <div className="mt-6 overflow-hidden rounded-md border border-slate-200">
                <table className="w-full border-collapse text-xs">
                  <thead>
                    <tr className="border-b border-slate-200 bg-slate-100 text-slate-700">
                      <th className="px-3 py-2.5 text-left font-semibold">#</th>
                      <th className="px-3 py-2.5 text-left font-semibold">SKU / 货号</th>
                      <th className="px-3 py-2.5 text-left font-semibold">
                        Description / 产品名称
                      </th>
                      <th className="px-3 py-2.5 text-right font-semibold">Qty / 数量</th>
                      <th className="px-3 py-2.5 text-right font-semibold">
                        Unit Price ({o.currency})
                      </th>
                      <th className="px-3 py-2.5 text-right font-semibold">
                        Amount ({o.currency})
                      </th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-200">
                    {o.items.map((item, idx) => (
                      <tr key={item.id}>
                        <td className="px-3 py-2.5 text-slate-500 tabular-nums">{idx + 1}</td>
                        <td className="px-3 py-2.5 font-mono text-slate-700">{item.sku}</td>
                        <td className="px-3 py-2.5">
                          <div className="font-medium text-slate-900">{item.productName}</div>
                          {item.remark && (
                            <div className="mt-0.5 text-[11px] text-slate-500">{item.remark}</div>
                          )}
                        </td>
                        <td className="px-3 py-2.5 text-right tabular-nums">
                          {item.quantity} {item.unit ?? ''}
                        </td>
                        <td className="px-3 py-2.5 text-right tabular-nums">
                          {formatDecimal(item.unitPrice, 2)}
                        </td>
                        <td className="px-3 py-2.5 text-right font-medium tabular-nums">
                          {formatDecimal(item.totalPrice, 2)}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              <div className="mt-5 flex justify-end">
                <div className="w-full max-w-xs space-y-1.5 text-xs">
                  <div className="flex justify-between text-slate-600">
                    <span>Items Subtotal / 货值小计</span>
                    <span className="tabular-nums font-medium">
                      {o.currency} {formatDecimal(o.itemsTotalAmount, 2)}
                    </span>
                  </div>
                  {Number(o.discountPercent) > 0 && (
                    <div className="flex justify-between text-slate-600">
                      <span>Discount ({formatDecimal(o.discountPercent, 2)}%) / 整单折扣</span>
                      <span className="tabular-nums text-emerald-700">
                        - {o.currency} {formatDecimal(summary.discountDeductionAmount, 2)}
                      </span>
                    </div>
                  )}
                  <div className="flex justify-between text-slate-600">
                    <span>Freight / 国际运费</span>
                    <span className="tabular-nums">
                      {o.currency} {formatDecimal(o.freightAmount, 2)}
                    </span>
                  </div>
                  <div className="flex justify-between text-slate-600">
                    <span>Insurance / 货运保险费</span>
                    <span className="tabular-nums">
                      {o.currency} {formatDecimal(o.insuranceAmount, 2)}
                    </span>
                  </div>
                  <div className="flex justify-between border-t-2 border-slate-900 pt-2 text-sm font-bold text-slate-900">
                    <span>CONTRACT TOTAL ({o.incoterm})</span>
                    <span className="tabular-nums">
                      {o.currency} {formatDecimal(o.totalAmount, 2)}
                    </span>
                  </div>
                </div>
              </div>

              <div className="mt-8 space-y-3 border-t border-slate-200 pt-5 text-xs text-slate-600">
                {o.remark && (
                  <div>
                    <div className="font-semibold text-slate-800">Remarks / 合同补充说明：</div>
                    <p className="mt-1 whitespace-pre-wrap">{o.remark}</p>
                  </div>
                )}

                <div className="mt-8 grid grid-cols-2 gap-10 pt-6">
                  <div>
                    <div className="text-slate-500">Seller Authorized Signature / 卖方签章</div>
                    <div className="mt-8 border-b border-slate-300 pb-1 font-medium text-slate-900">
                      {o.ownerUserName || `User #${o.ownerUserId}`}
                    </div>
                  </div>
                  <div>
                    <div className="text-slate-500">Buyer Accepted By / 买方签章</div>
                    <div className="mt-8 border-b border-slate-300 pb-1 text-slate-400">
                      Signature &amp; Company Stamp
                    </div>
                  </div>
                </div>
              </div>
            </div>
          )}
        </div>
      </DialogContent>
    </Dialog>
  );
}
