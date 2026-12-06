import { useQuery } from '@tanstack/react-query';
import { Printer, X } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Dialog, DialogContent, DialogTitle } from '@/components/ui/dialog';
import { Skeleton } from '@/components/ui/skeleton';
import { formatDate, formatDecimal } from '@/core/utils/format';
import { useAuthenticatedFileUrl } from '@/modules/infra/fileApi';
import { companyApi, selectBankAccountForCurrency } from '@/modules/system/companyApi';
import { quotationApi } from './api';
import { calcQuotationTotals } from './pricing';

interface QuotationPrintModalProps {
  quotationId: string | null;
  onClose: () => void;
}

export function QuotationPrintModal({ quotationId, onClose }: QuotationPrintModalProps) {
  const detailQuery = useQuery({
    queryKey: ['quotation', 'detail', quotationId],
    queryFn: () => quotationApi.getQuotation(quotationId!),
    enabled: Boolean(quotationId),
  });

  const companyQuery = useQuery({
    queryKey: ['system', 'company-profile', 'print'],
    queryFn: () => companyApi.getCompanyProfile(),
    enabled: Boolean(quotationId),
    staleTime: 60_000,
  });

  const q = detailQuery.data;
  const companyProfile = companyQuery.data;
  const logoUrl = useAuthenticatedFileUrl(quotationId ? companyProfile?.logoFileId : null);
  const isPi = Boolean(q?.piNo);
  const bankAccount = q
    ? selectBankAccountForCurrency(companyProfile?.bankAccounts, q.currency)
    : null;

  const summary = q
    ? calcQuotationTotals({
        lineTotals: q.items.map((item) => Number(item.totalPrice ?? 0)),
        discountPercent: Number(q.discountPercent ?? 0),
        freightAmount: Number(q.freightAmount ?? 0),
        insuranceAmount: Number(q.insuranceAmount ?? 0),
      })
    : null;

  return (
    <Dialog
      open={Boolean(quotationId)}
      onOpenChange={(open) => {
        if (!open) onClose();
      }}
    >
      <DialogContent
        hideClose
        className="print-sheet max-h-[92vh] w-[calc(100%-2rem)] max-w-4xl overflow-hidden p-0 print:static print:left-0 print:top-0 print:max-h-none print:w-full print:max-w-none print:translate-x-0 print:translate-y-0 print:border-0 print:shadow-none"
      >
        <DialogTitle className="sr-only">
          {isPi ? '形式发票 (Proforma Invoice) 打印预览' : '外贸报价单 (Quotation) 打印预览'}
        </DialogTitle>

        {/* 顶部工具栏（打印时自动隐藏） */}
        <div className="no-print flex items-center justify-between border-b border-border bg-surface-subtle/60 px-5 py-3">
          <div className="text-sm font-medium text-foreground">
            {isPi ? `形式发票 A4 预览 · ${q?.piNo}` : `正式报价单 A4 预览 · ${q?.quoteNo ?? ''}`}
          </div>
          <div className="flex items-center gap-2">
            <Button
              size="sm"
              disabled={!q}
              onClick={() => window.print()}
            >
              <Printer className="h-4 w-4" />
              打印 / 导出 PDF (A4)
            </Button>
            <Button size="sm" variant="ghost" onClick={onClose}>
              <X className="h-4 w-4" />
              关闭
            </Button>
          </div>
        </div>

        {/* 可打印 A4 纸张区 */}
        <div className="max-h-[calc(92vh-56px)] overflow-y-auto bg-neutral-100 p-6 dark:bg-neutral-900 print:max-h-none print:overflow-visible print:bg-white print:p-0">
          {detailQuery.isLoading || !q || !summary ? (
            <div className="mx-auto max-w-[794px] rounded-lg bg-white p-8 shadow-sm">
              <Skeleton className="h-8 w-56" />
              <Skeleton className="mt-6 h-48 w-full" />
            </div>
          ) : (
            <div className="mx-auto max-w-[794px] rounded-md border border-slate-200 bg-white p-10 text-slate-900 shadow-sm print:max-w-none print:border-0 print:p-0 print:shadow-none">
              {/* 企业抬头（已配置时展示） */}
              {(companyProfile?.companyNameEn || companyProfile?.companyName || logoUrl) && (
                <div className="mb-4 flex items-start justify-between gap-4 border-b border-slate-200 pb-3">
                  <div>
                    {(companyProfile?.companyNameEn || companyProfile?.companyName) && (
                      <div className="text-lg font-bold tracking-tight text-slate-900">
                        {companyProfile.companyNameEn || companyProfile.companyName}
                      </div>
                    )}
                    {companyProfile?.companyName &&
                      companyProfile?.companyNameEn &&
                      companyProfile.companyName !== companyProfile.companyNameEn && (
                        <div className="text-xs font-medium text-slate-600">
                          {companyProfile.companyName}
                        </div>
                      )}
                    {(companyProfile?.addressEn || companyProfile?.address) && (
                      <div className="mt-1 text-[11px] text-slate-500">
                        {companyProfile.addressEn || companyProfile.address}
                      </div>
                    )}
                    <div className="mt-1 flex flex-wrap gap-x-4 gap-y-0.5 text-[11px] text-slate-500">
                      {companyProfile?.phone && <span>Tel: {companyProfile.phone}</span>}
                      {companyProfile?.email && <span>Email: {companyProfile.email}</span>}
                      {companyProfile?.website && <span>Web: {companyProfile.website}</span>}
                      {companyProfile?.taxNo && <span>Tax/Reg No.: {companyProfile.taxNo}</span>}
                    </div>
                  </div>
                  {logoUrl && (
                    <img
                      src={logoUrl}
                      alt="Company Logo"
                      className="h-14 max-w-[160px] shrink-0 object-contain"
                    />
                  )}
                </div>
              )}

              {/* 单据页眉 */}
              <div className="flex items-start justify-between border-b-2 border-slate-900 pb-5">
                <div>
                  <div className="text-xs font-semibold uppercase tracking-[0.2em] text-emerald-800">
                    International Trade Document
                  </div>
                  <h2 className="mt-1 text-2xl font-bold tracking-tight text-slate-900">
                    {isPi ? 'PROFORMA INVOICE' : 'COMMERCIAL QUOTATION'}
                  </h2>
                  <p className="text-xs text-slate-500">
                    {isPi ? '外贸形式发票 (PI)' : '外贸正式报价单'}
                  </p>
                </div>

                <div className="text-right text-xs leading-relaxed">
                  {isPi && (
                    <div>
                      <span className="font-medium text-slate-500">PI No. / 发票号：</span>
                      <span className="font-mono font-semibold text-slate-900">{q.piNo}</span>
                    </div>
                  )}
                  <div>
                    <span className="font-medium text-slate-500">Quote No. / 报价单号：</span>
                    <span className="font-mono font-semibold text-slate-900">{q.quoteNo}</span>
                  </div>
                  <div>
                    <span className="font-medium text-slate-500">Issue Date / 制单日期：</span>
                    <span className="tabular-nums">
                      {formatDate(isPi && q.piTime ? q.piTime : q.createTime)}
                    </span>
                  </div>
                  <div>
                    <span className="font-medium text-slate-500">Valid Until / 有效期至：</span>
                    <span className="tabular-nums font-medium">{formatDate(q.validUntil)}</span>
                  </div>
                </div>
              </div>

              {/* 买卖双方与贸易条款 */}
              <div className="mt-6 grid grid-cols-2 gap-6 rounded-md border border-slate-200 bg-slate-50/70 p-4 text-xs">
                <div className="space-y-1.5">
                  <div className="font-semibold uppercase tracking-wider text-slate-500">
                    Buyer / 买方信息
                  </div>
                  <div className="text-sm font-semibold text-slate-900">
                    {q.customerName || `Customer #${q.customerId}`}
                  </div>
                  <div className="text-slate-600">
                    Sales Owner / 业务对接人：{q.ownerUserName || `User #${q.ownerUserId}`}
                  </div>
                </div>

                <div className="space-y-1.5">
                  <div className="font-semibold uppercase tracking-wider text-slate-500">
                    Trade Terms / 贸易条件
                  </div>
                  <div className="grid grid-cols-2 gap-y-1">
                    <span className="text-slate-500">Incoterm 贸易术语：</span>
                    <span className="font-semibold text-slate-900">{q.incoterm}</span>
                    <span className="text-slate-500">Currency 报价币种：</span>
                    <span className="font-semibold text-slate-900">{q.currency}</span>
                    <span className="text-slate-500">FX Rate 建单汇率：</span>
                    <span className="tabular-nums text-slate-900">
                      {formatDecimal(q.exchangeRate, 4)}
                    </span>
                  </div>
                </div>
              </div>

              {/* 产品明细表 */}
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
                        Unit Price ({q.currency})
                      </th>
                      <th className="px-3 py-2.5 text-right font-semibold">
                        Amount ({q.currency})
                      </th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-200">
                    {q.items.map((item, idx) => (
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

              {/* 费用与总价汇总 */}
              <div className="mt-5 flex justify-end">
                <div className="w-full max-w-xs space-y-1.5 text-xs">
                  <div className="flex justify-between text-slate-600">
                    <span>Items Subtotal / 货值小计</span>
                    <span className="tabular-nums font-medium">
                      {q.currency} {formatDecimal(q.itemsTotalAmount, 2)}
                    </span>
                  </div>
                  {Number(q.discountPercent) > 0 && (
                    <div className="flex justify-between text-slate-600">
                      <span>Discount ({formatDecimal(q.discountPercent, 2)}%) / 整单折扣</span>
                      <span className="tabular-nums text-emerald-700">
                        - {q.currency} {formatDecimal(summary.discountDeductionAmount, 2)}
                      </span>
                    </div>
                  )}
                  <div className="flex justify-between text-slate-600">
                    <span>Freight / 国际运费</span>
                    <span className="tabular-nums">
                      {q.currency} {formatDecimal(q.freightAmount, 2)}
                    </span>
                  </div>
                  <div className="flex justify-between text-slate-600">
                    <span>Insurance / 货运保险费</span>
                    <span className="tabular-nums">
                      {q.currency} {formatDecimal(q.insuranceAmount, 2)}
                    </span>
                  </div>
                  <div className="flex justify-between border-t-2 border-slate-900 pt-2 text-sm font-bold text-slate-900">
                    <span>TOTAL AMOUNT ({q.incoterm})</span>
                    <span className="tabular-nums">
                      {q.currency} {formatDecimal(q.totalAmount, 2)}
                    </span>
                  </div>
                </div>
              </div>

              {/* 收款银行信息（按报价币种自动匹配企业收款账户） */}
              {bankAccount && (
                <div className="mt-6 rounded-md border border-slate-200 bg-slate-50/60 p-4 text-xs">
                  <div className="mb-2 font-semibold uppercase tracking-wider text-slate-700">
                    Bank Information / 卖方收款银行信息 ({bankAccount.currency})
                  </div>
                  <div className="grid grid-cols-2 gap-x-6 gap-y-1 text-slate-700">
                    <div>
                      <span className="text-slate-500">Beneficiary / 受益人：</span>
                      <span className="font-medium text-slate-900">
                        {bankAccount.beneficiaryName}
                      </span>
                    </div>
                    <div>
                      <span className="text-slate-500">Bank Name / 开户行：</span>
                      <span className="font-medium text-slate-900">{bankAccount.bankName}</span>
                    </div>
                    <div>
                      <span className="text-slate-500">Account No. / 账号：</span>
                      <span className="font-mono font-semibold text-slate-900">
                        {bankAccount.accountNo}
                      </span>
                    </div>
                    {bankAccount.swiftCode && (
                      <div>
                        <span className="text-slate-500">SWIFT / BIC：</span>
                        <span className="font-mono font-medium text-slate-900">
                          {bankAccount.swiftCode}
                        </span>
                      </div>
                    )}
                    {bankAccount.iban && (
                      <div>
                        <span className="text-slate-500">IBAN：</span>
                        <span className="font-mono font-medium text-slate-900">
                          {bankAccount.iban}
                        </span>
                      </div>
                    )}
                    {bankAccount.bankAddress && (
                      <div className="col-span-2">
                        <span className="text-slate-500">Bank Address / 银行地址：</span>
                        <span>{bankAccount.bankAddress}</span>
                      </div>
                    )}
                  </div>
                </div>
              )}

              {/* 备注与条款 */}
              <div className="mt-8 space-y-3 border-t border-slate-200 pt-5 text-xs text-slate-600">
                {q.remark && (
                  <div>
                    <div className="font-semibold text-slate-800">Remarks / 特别说明：</div>
                    <p className="mt-1 whitespace-pre-wrap">{q.remark}</p>
                  </div>
                )}
                {companyProfile?.defaultPiTerms && (
                  <div>
                    <div className="font-semibold text-slate-800">
                      Standard Trade Terms / 企业标准商业条款：
                    </div>
                    <p className="mt-1 whitespace-pre-wrap text-slate-700">
                      {companyProfile.defaultPiTerms}
                    </p>
                  </div>
                )}
                <div>
                  <div className="font-semibold text-slate-800">
                    Terms &amp; Conditions / 条款与声明：
                  </div>
                  <ul className="mt-1 list-disc space-y-0.5 pl-4">
                    <li>
                      Price Term / 价格术语：{q.incoterm}，报价单及形式发票货币以 {q.currency} 为准。
                    </li>
                    <li>
                      Validity / 报价有效期：本单据有效期至 {formatDate(q.validUntil)}，逾期需重新确认单价与排期。
                    </li>
                    <li>
                      {isPi
                        ? 'Payment & Shipment / 凭此形式发票安排定金支付与备货出运，最终以正式合同与提单为准。'
                        : 'Order Confirmation / 客户确认本报价后将据此签发正式 Proforma Invoice (PI) 安排生产与收汇。'}
                    </li>
                  </ul>
                </div>

                <div className="mt-8 grid grid-cols-2 gap-10 pt-6">
                  <div>
                    <div className="text-slate-500">Prepared By / 制单确认</div>
                    <div className="mt-8 border-b border-slate-300 pb-1 font-medium text-slate-900">
                      {q.ownerUserName || `User #${q.ownerUserId}`}
                    </div>
                  </div>
                  <div>
                    <div className="text-slate-500">Accepted By Buyer / 买方签章</div>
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
