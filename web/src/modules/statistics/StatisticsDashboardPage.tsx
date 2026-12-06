import { useQuery } from '@tanstack/react-query';
import {
  AlertTriangle,
  Award,
  BarChart3,
  Briefcase,
  Building2,
  CheckCircle2,
  ClipboardCheck,
  Coins,
  Inbox,
  Lock,
  RefreshCw,
  TrendingUp,
  Wallet,
  Waves,
} from 'lucide-react';
import { useMemo, useState, type ReactNode } from 'react';
import { useNavigate } from 'react-router-dom';
import { PageHeader } from '@/components/common/PageHeader';
import { StatusBadge } from '@/components/common/StatusBadge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Skeleton } from '@/components/ui/skeleton';
import { useAuthStore } from '@/core/auth/auth-store';
import { hasPermission } from '@/core/auth/permission';
import {
  formatCurrency,
  formatDateTime,
  getCountryLabel,
} from '@/core/utils/format';
import { cn } from '@/lib/utils';
import { getStageMeta } from '@/modules/opportunity/stage-helpers';
import { statisticsApi } from './api';
import {
  DASHBOARD_PRESETS,
  buildCustomDayRange,
  buildDashboardDateRange,
  formatMainAmount,
  formatPercent,
  formatResponseHours,
  type DashboardPreset,
} from './dashboard-helpers';
import type { DashboardCard } from './types';

function LockedCardBody({ permissionHint }: { permissionHint: string }) {
  return (
    <div className="flex flex-col items-center justify-center rounded-lg border border-dashed border-border bg-surface-subtle/30 py-8 text-center">
      <Lock className="mb-2 h-5 w-5 text-foreground-subtle" />
      <div className="text-xs font-medium text-foreground-muted">暂无查看权限</div>
      <div className="mt-1 text-[11px] text-foreground-subtle">需要权限：{permissionHint}</div>
    </div>
  );
}

function CardShell<T>({
  title,
  icon,
  card,
  loading,
  permissionHint,
  extra,
  children,
}: {
  title: string;
  icon: ReactNode;
  card?: DashboardCard<T>;
  loading: boolean;
  permissionHint: string;
  extra?: ReactNode;
  children: (data: T) => ReactNode;
}) {
  return (
    <Card className="h-full">
      <CardHeader className="flex-row items-center justify-between gap-2 pb-3">
        <CardTitle className="flex items-center gap-2 text-sm font-semibold">
          {icon}
          <span>{title}</span>
        </CardTitle>
        {extra}
      </CardHeader>
      <CardContent>
        {loading ? (
          <div className="space-y-2.5">
            <Skeleton className="h-12 w-full" />
            <Skeleton className="h-20 w-full" />
          </div>
        ) : !card || !card.permitted || !card.data ? (
          <LockedCardBody permissionHint={permissionHint} />
        ) : (
          children(card.data)
        )}
      </CardContent>
    </Card>
  );
}

export function StatisticsDashboardPage() {
  const navigate = useNavigate();
  const perms = useAuthStore((s) => s.userInfo?.permissions);
  const canCurrencyConfig = hasPermission(perms, 'system:currency:query');

  const [preset, setPreset] = useState<DashboardPreset | 'custom'>('30d');
  const [customStart, setCustomStart] = useState('');
  const [customEnd, setCustomEnd] = useState('');
  const [rankingLimit, setRankingLimit] = useState<string>('10');

  const queryParams = useMemo(() => {
    const limit = Number(rankingLimit) || 10;
    if (preset === 'custom') {
      const range = buildCustomDayRange(customStart, customEnd);
      if (range) {
        return { ...range, rankingLimit: limit };
      }
      return { ...buildDashboardDateRange('30d'), rankingLimit: limit };
    }
    return { ...buildDashboardDateRange(preset), rankingLimit: limit };
  }, [preset, customStart, customEnd, rankingLimit]);

  const dashboardQuery = useQuery({
    queryKey: ['statistics', 'dashboard', queryParams],
    queryFn: () => statisticsApi.getDashboard(queryParams),
  });

  const data = dashboardQuery.data;
  const mainCurrency = data?.mainCurrency ?? null;

  return (
    <div className="space-y-5">
      <PageHeader
        title="外贸经营数据看板"
        description="基于各业务域当前角色数据范围实时汇总：询盘响应、商机漏斗、订单业绩、实收回款、应收账款与公海周转。"
        badge={
          mainCurrency ? (
            <StatusBadge tone="primary" label={`本位币：${mainCurrency}`} />
          ) : (
            <StatusBadge tone="warning" label="未设置本位币" />
          )
        }
        actions={
          <div className="flex flex-wrap items-center gap-2">
            {!mainCurrency && canCurrencyConfig && (
              <Button
                variant="outline"
                size="sm"
                onClick={() => navigate('/system/currency')}
              >
                <Coins className="h-4 w-4" />
                去配置本位币与汇率
              </Button>
            )}
            <Button
              variant="outline"
              size="sm"
              disabled={dashboardQuery.isFetching}
              onClick={() => void dashboardQuery.refetch()}
            >
              <RefreshCw
                className={cn('h-3.5 w-3.5', dashboardQuery.isFetching && 'animate-spin')}
              />
              刷新统计
            </Button>
          </div>
        }
      />

      {/* 时间区间与排行 Top N 控制栏 */}
      <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-border bg-surface p-3">
        <div className="flex flex-wrap items-center gap-1.5">
          {DASHBOARD_PRESETS.map((p) => (
            <Button
              key={p.key}
              variant={preset === p.key ? 'default' : 'ghost'}
              size="sm"
              className="h-8 px-3 text-xs"
              onClick={() => setPreset(p.key)}
            >
              {p.label}
            </Button>
          ))}
          <Button
            variant={preset === 'custom' ? 'default' : 'ghost'}
            size="sm"
            className="h-8 px-3 text-xs"
            onClick={() => setPreset('custom')}
          >
            自定义日期
          </Button>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          {preset === 'custom' && (
            <div className="flex items-center gap-1.5">
              <Input
                type="date"
                className="h-8 w-[140px] text-xs"
                value={customStart}
                onChange={(e) => setCustomStart(e.target.value)}
              />
              <span className="text-xs text-foreground-subtle">至</span>
              <Input
                type="date"
                className="h-8 w-[140px] text-xs"
                value={customEnd}
                onChange={(e) => setCustomEnd(e.target.value)}
              />
            </div>
          )}

          <Select value={rankingLimit} onValueChange={setRankingLimit}>
            <SelectTrigger className="h-8 w-[136px] text-xs">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              <SelectItem value="5">排行 Top 5</SelectItem>
              <SelectItem value="10">排行 Top 10</SelectItem>
              <SelectItem value="20">排行 Top 20</SelectItem>
            </SelectContent>
          </Select>

          {data && (
            <span className="text-[11px] text-foreground-subtle tabular-nums">
              区间：{formatDateTime(data.startTime)} ~ {formatDateTime(data.endTime)}
            </span>
          )}
        </div>
      </div>

      {/* 顶部四张核心经营 KPI */}
      <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <div className="rounded-xl border border-border bg-surface p-4">
          <div className="flex items-center justify-between text-xs text-foreground-muted">
            <span>期内审批订单业绩</span>
            <ClipboardCheck className="h-4 w-4 text-primary-text" />
          </div>
          <div className="mt-2 text-2xl font-bold tabular-nums text-foreground">
            {dashboardQuery.isLoading ? (
              <Skeleton className="h-8 w-28" />
            ) : data?.orderPerformance.permitted && data.orderPerformance.data ? (
              formatMainAmount(data.orderPerformance.data.mainCurrencyTotalAmount, mainCurrency)
            ) : (
              '无权限'
            )}
          </div>
          <div className="mt-1 text-xs text-foreground-subtle">
            按各订单签约锁汇折算本位币
          </div>
        </div>

        <div className="rounded-xl border border-border bg-surface p-4">
          <div className="flex items-center justify-between text-xs text-foreground-muted">
            <span>期内已审批实收回款</span>
            <Wallet className="h-4 w-4 text-success" />
          </div>
          <div className="mt-2 text-2xl font-bold tabular-nums text-success">
            {dashboardQuery.isLoading ? (
              <Skeleton className="h-8 w-28" />
            ) : data?.receipt.permitted && data.receipt.data ? (
              formatMainAmount(data.receipt.data.mainCurrencyTotalAmount, mainCurrency)
            ) : (
              '无权限'
            )}
          </div>
          <div className="mt-1 text-xs text-foreground-subtle">按水单到账锁汇折算本位币</div>
        </div>

        <div className="rounded-xl border border-border bg-surface p-4">
          <div className="flex items-center justify-between text-xs text-foreground-muted">
            <span>期末应收账款余额</span>
            <Coins className="h-4 w-4 text-warning" />
          </div>
          <div className="mt-2 text-2xl font-bold tabular-nums text-warning">
            {dashboardQuery.isLoading ? (
              <Skeleton className="h-8 w-28" />
            ) : data?.receivable.permitted && data.receivable.data ? (
              formatMainAmount(data.receivable.data.mainCurrencyTotalAmount, mainCurrency)
            ) : (
              '无权限'
            )}
          </div>
          <div className="mt-1 text-xs text-foreground-subtle">未结订单总额 - 累计实收</div>
        </div>

        <div className="rounded-xl border border-border bg-surface p-4">
          <div className="flex items-center justify-between text-xs text-foreground-muted">
            <span>进行中商机加权预测</span>
            <TrendingUp className="h-4 w-4 text-info" />
          </div>
          <div className="mt-2 text-2xl font-bold tabular-nums text-primary-text">
            {dashboardQuery.isLoading ? (
              <Skeleton className="h-8 w-28" />
            ) : data?.opportunity.permitted && data.opportunity.data ? (
              formatMainAmount(data.opportunity.data.mainCurrencyWeightedAmount, mainCurrency)
            ) : (
              '无权限'
            )}
          </div>
          <div className="mt-1 text-xs text-foreground-subtle">
            期内赢单 {data?.opportunity.data?.wonCount ?? 0} · 赢单率{' '}
            {formatPercent(data?.opportunity.data?.winRate)}
          </div>
        </div>
      </div>

      {/* 八张业务统计卡片 */}
      <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
        {/* 1. 询盘概览 */}
        <CardShell
          title="询盘概览与首次响应效率"
          icon={<Inbox className="h-4 w-4 text-primary-text" />}
          card={data?.inquiry}
          loading={dashboardQuery.isLoading}
          permissionHint="inquiry:inquiry:query"
        >
          {(inq) => (
            <div className="space-y-4">
              <div className="grid grid-cols-3 gap-2.5 text-center sm:grid-cols-5">
                <div className="rounded-lg bg-surface-subtle/50 p-2.5">
                  <div className="text-[11px] text-foreground-muted">新建询盘</div>
                  <div className="mt-1 text-lg font-bold tabular-nums">{inq.createdCount}</div>
                </div>
                <div className="rounded-lg bg-surface-subtle/50 p-2.5">
                  <div className="text-[11px] text-foreground-muted">有效询盘</div>
                  <div className="mt-1 text-lg font-bold tabular-nums text-primary-text">
                    {inq.validCount}
                  </div>
                </div>
                <div className="rounded-lg bg-surface-subtle/50 p-2.5">
                  <div className="text-[11px] text-foreground-muted">已忽略</div>
                  <div className="mt-1 text-lg font-bold tabular-nums text-foreground-subtle">
                    {inq.ignoredCount}
                  </div>
                </div>
                <div className="rounded-lg bg-surface-subtle/50 p-2.5">
                  <div className="text-[11px] text-foreground-muted">已回复</div>
                  <div className="mt-1 text-lg font-bold tabular-nums">{inq.repliedCount}</div>
                </div>
                <div className="rounded-lg bg-surface-subtle/50 p-2.5">
                  <div className="text-[11px] text-foreground-muted">转线索/商机</div>
                  <div className="mt-1 text-lg font-bold tabular-nums text-success">
                    {inq.convertedCount}
                  </div>
                </div>
              </div>

              <div className="grid grid-cols-2 gap-3 text-xs">
                <div className="space-y-1.5 rounded-lg border border-border p-3">
                  <div className="flex justify-between">
                    <span className="text-foreground-muted">有效询盘率</span>
                    <span className="font-semibold tabular-nums">
                      {formatPercent(inq.validRate)}
                    </span>
                  </div>
                  <div className="h-1.5 w-full overflow-hidden rounded-full bg-surface-subtle">
                    <div
                      className="h-full rounded-full bg-primary"
                      style={{ width: `${Math.min(100, Number(inq.validRate ?? 0))}%` }}
                    />
                  </div>
                </div>

                <div className="space-y-1.5 rounded-lg border border-border p-3">
                  <div className="flex justify-between">
                    <span className="text-foreground-muted">询盘转化率</span>
                    <span className="font-semibold tabular-nums">
                      {formatPercent(inq.conversionRate)}
                    </span>
                  </div>
                  <div className="h-1.5 w-full overflow-hidden rounded-full bg-surface-subtle">
                    <div
                      className="h-full rounded-full bg-success"
                      style={{ width: `${Math.min(100, Number(inq.conversionRate ?? 0))}%` }}
                    />
                  </div>
                </div>
              </div>

              <div className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-border bg-surface-subtle/30 px-3 py-2.5 text-xs">
                <div>
                  <span className="text-foreground-muted">平均首次响应（工作时间）：</span>
                  <strong className="text-foreground">
                    {formatResponseHours(inq.avgFirstReplyWorkingHours)}
                  </strong>
                </div>
                <div>
                  <span className="text-foreground-muted">自然时间对照：</span>
                  <span className="text-foreground">
                    {formatResponseHours(inq.avgFirstReplyHours)}
                  </span>
                </div>
                <span className="text-foreground-subtle">
                  样本 {inq.avgFirstReplySampleCount} 条
                </span>
              </div>
            </div>
          )}
        </CardShell>

        {/* 2. 商机漏斗 */}
        <CardShell
          title="商机销售漏斗"
          icon={<Briefcase className="h-4 w-4 text-primary-text" />}
          card={data?.opportunity}
          loading={dashboardQuery.isLoading}
          permissionHint="opportunity:opportunity:query"
          extra={
            data?.opportunity.data && (
              <span className="text-xs text-foreground-muted tabular-nums">
                赢 {data.opportunity.data.wonCount} / 输 {data.opportunity.data.lostCount} · 赢单率{' '}
                {formatPercent(data.opportunity.data.winRate)}
              </span>
            )
          }
        >
          {(opp) => {
            const maxExpected = Math.max(
              1,
              ...opp.stages.map((s) => Number(s.expectedAmount || 0)),
            );
            return (
              <div className="space-y-3">
                {opp.unconvertedCurrencies.length > 0 && (
                  <div className="flex items-center gap-2 rounded-lg border border-warning/35 bg-warning-soft/50 px-3 py-2 text-xs text-warning">
                    <AlertTriangle className="h-3.5 w-3.5 shrink-0" />
                    <span>
                      币种 {opp.unconvertedCurrencies.join(', ')} 暂未配置固定汇率，未计入主币种合计。
                    </span>
                  </div>
                )}

                {opp.stages.length === 0 ? (
                  <div className="py-6 text-center text-xs text-foreground-subtle">
                    暂无进行中商机数据
                  </div>
                ) : (
                  <div className="space-y-2.5">
                    {opp.stages.map((item) => {
                      const stageMeta = getStageMeta(item.stage);
                      const pct = Math.min(
                        100,
                        Math.max(6, (Number(item.expectedAmount || 0) / maxExpected) * 100),
                      );
                      return (
                        <div key={`${item.stage}-${item.currency}`} className="space-y-1 text-xs">
                          <div className="flex items-center justify-between gap-2">
                            <div className="flex items-center gap-2">
                              <StatusBadge tone={stageMeta.tone} label={stageMeta.label} />
                              <span className="text-foreground-subtle">
                                {item.opportunityCount} 个 · {item.currency}
                              </span>
                            </div>
                            <div className="text-right tabular-nums">
                              <span className="font-semibold text-foreground">
                                {formatCurrency(item.expectedAmount, item.currency)}
                              </span>
                              <span className="ml-2 text-foreground-muted">
                                (加权 {formatCurrency(item.weightedAmount, item.currency)})
                              </span>
                            </div>
                          </div>
                          <div className="h-2 w-full overflow-hidden rounded-full bg-surface-subtle">
                            <div
                              className="h-full rounded-full bg-primary transition-all"
                              style={{ width: `${pct}%` }}
                            />
                          </div>
                        </div>
                      );
                    })}
                  </div>
                )}

                <div className="flex items-center justify-between border-t border-border pt-2.5 text-xs tabular-nums">
                  <span className="text-foreground-muted">进行中预计总额（折算）：</span>
                  <span className="font-semibold text-foreground">
                    {formatMainAmount(opp.mainCurrencyExpectedAmount, mainCurrency)}
                  </span>
                </div>
              </div>
            );
          }}
        </CardShell>

        {/* 3. 订单业绩 */}
        <CardShell
          title="订单业绩汇总与排行"
          icon={<Award className="h-4 w-4 text-primary-text" />}
          card={data?.orderPerformance}
          loading={dashboardQuery.isLoading}
          permissionHint="order:order:query"
          extra={
            data?.orderPerformance.data && (
              <span className="text-xs font-semibold tabular-nums text-primary-text">
                {formatMainAmount(data.orderPerformance.data.mainCurrencyTotalAmount, mainCurrency)}
              </span>
            )
          }
        >
          {(ord) => (
            <div className="space-y-4 text-xs">
              {ord.periodApprovedOrders.length > 0 ? (
                <div className="overflow-x-auto rounded-lg border border-border">
                  <table className="w-full">
                    <thead className="bg-surface-subtle/60 text-foreground-muted">
                      <tr>
                        <th className="px-3 py-2 text-left font-medium">币种</th>
                        <th className="px-3 py-2 text-right font-medium">审批通过单数</th>
                        <th className="px-3 py-2 text-right font-medium">原币金额</th>
                        <th className="px-3 py-2 text-right font-medium">折算本位币</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-border tabular-nums">
                      {ord.periodApprovedOrders.map((row) => (
                        <tr key={row.currency}>
                          <td className="px-3 py-2 font-medium">{row.currency}</td>
                          <td className="px-3 py-2 text-right">{row.count}</td>
                          <td className="px-3 py-2 text-right font-medium">
                            {formatCurrency(row.amount, row.currency)}
                          </td>
                          <td className="px-3 py-2 text-right text-foreground-muted">
                            {formatMainAmount(row.mainCurrencyAmount, mainCurrency)}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              ) : (
                <div className="py-3 text-center text-foreground-subtle">期内暂无审批通过订单</div>
              )}

              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                <div className="space-y-2">
                  <div className="font-medium text-foreground-muted">业绩归属人排行</div>
                  {ord.orderAmountRanking.length === 0 ? (
                    <div className="text-foreground-subtle">暂无排行数据</div>
                  ) : (
                    ord.orderAmountRanking.map((r, idx) => (
                      <div key={r.ownerUserId} className="flex items-center justify-between gap-2">
                        <span className="truncate">
                          {idx + 1}. {r.ownerUserName || `用户 #${r.ownerUserId}`} ({r.count}单)
                        </span>
                        <span className="font-semibold tabular-nums">
                          {formatMainAmount(r.amount, mainCurrency)}
                        </span>
                      </div>
                    ))
                  )}
                </div>

                <div className="space-y-2">
                  <div className="font-medium text-foreground-muted">业绩归属部门排行</div>
                  {ord.deptAmountRanking.length === 0 ? (
                    <div className="text-foreground-subtle">暂无部门排行</div>
                  ) : (
                    ord.deptAmountRanking.map((d, idx) => (
                      <div
                        key={d.deptId ?? `none-${idx}`}
                        className="flex items-center justify-between gap-2"
                      >
                        <span className="truncate">
                          {idx + 1}. {d.deptName || '未分配部门'} ({d.count}单)
                        </span>
                        <span className="font-semibold tabular-nums">
                          {formatMainAmount(d.amount, mainCurrency)}
                        </span>
                      </div>
                    ))
                  )}
                </div>
              </div>
            </div>
          )}
        </CardShell>

        {/* 4. 回款汇总 & 5. 应收合并列 / 各自卡片 */}
        <CardShell
          title="回款汇总与收款排行"
          icon={<Wallet className="h-4 w-4 text-success" />}
          card={data?.receipt}
          loading={dashboardQuery.isLoading}
          permissionHint="receipt:receipt:query"
          extra={
            data?.receipt.data && (
              <span className="text-xs font-semibold tabular-nums text-success">
                {formatMainAmount(data.receipt.data.mainCurrencyTotalAmount, mainCurrency)}
              </span>
            )
          }
        >
          {(rec) => (
            <div className="space-y-4 text-xs">
              {rec.periodApprovedReceipts.length > 0 ? (
                <div className="overflow-x-auto rounded-lg border border-border">
                  <table className="w-full">
                    <thead className="bg-surface-subtle/60 text-foreground-muted">
                      <tr>
                        <th className="px-3 py-2 text-left font-medium">币种</th>
                        <th className="px-3 py-2 text-right font-medium">回款笔数</th>
                        <th className="px-3 py-2 text-right font-medium">原币金额</th>
                        <th className="px-3 py-2 text-right font-medium">折算本位币</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-border tabular-nums">
                      {rec.periodApprovedReceipts.map((row) => (
                        <tr key={row.currency}>
                          <td className="px-3 py-2 font-medium">{row.currency}</td>
                          <td className="px-3 py-2 text-right">{row.count}</td>
                          <td className="px-3 py-2 text-right font-medium">
                            {formatCurrency(row.amount, row.currency)}
                          </td>
                          <td className="px-3 py-2 text-right text-foreground-muted">
                            {formatMainAmount(row.mainCurrencyAmount, mainCurrency)}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              ) : (
                <div className="py-3 text-center text-foreground-subtle">期内暂无审批通过回款</div>
              )}

              <div className="space-y-2">
                <div className="font-medium text-foreground-muted">负责人回款排行</div>
                {rec.receiptAmountRanking.length === 0 ? (
                  <div className="text-foreground-subtle">暂无回款排行数据</div>
                ) : (
                  rec.receiptAmountRanking.map((r, idx) => (
                    <div key={r.ownerUserId} className="flex items-center justify-between gap-2">
                      <span className="truncate">
                        {idx + 1}. {r.ownerUserName || `用户 #${r.ownerUserId}`} ({r.count}笔)
                      </span>
                      <span className="font-semibold tabular-nums text-success">
                        {formatMainAmount(r.amount, mainCurrency)}
                      </span>
                    </div>
                  ))
                )}
              </div>
            </div>
          )}
        </CardShell>

        {/* 5. 应收账款明细 */}
        <CardShell
          title="期末应收账款结构"
          icon={<BarChart3 className="h-4 w-4 text-warning" />}
          card={data?.receivable}
          loading={dashboardQuery.isLoading}
          permissionHint="order:order:query & receipt:receipt:query"
          extra={
            data?.receivable.data && (
              <span className="text-xs font-semibold tabular-nums text-warning">
                合计 {formatMainAmount(data.receivable.data.mainCurrencyTotalAmount, mainCurrency)}
              </span>
            )
          }
        >
          {(ar) =>
            ar.items.length === 0 ? (
              <div className="py-6 text-center text-xs text-foreground-subtle">
                当前期末无未结订单应收账款
              </div>
            ) : (
              <div className="overflow-x-auto rounded-lg border border-border text-xs">
                <table className="w-full">
                  <thead className="bg-surface-subtle/60 text-foreground-muted">
                    <tr>
                      <th className="px-3 py-2 text-left font-medium">币种</th>
                      <th className="px-3 py-2 text-right font-medium">未结订单额</th>
                      <th className="px-3 py-2 text-right font-medium">累计已收</th>
                      <th className="px-3 py-2 text-right font-medium">应收余额</th>
                      <th className="px-3 py-2 text-right font-medium">折算本位币</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-border tabular-nums">
                    {ar.items.map((row) => (
                      <tr key={row.currency}>
                        <td className="px-3 py-2 font-medium">{row.currency}</td>
                        <td className="px-3 py-2 text-right">
                          {formatCurrency(row.outstandingOrderAmount, row.currency)}
                        </td>
                        <td className="px-3 py-2 text-right text-success">
                          {formatCurrency(row.receivedAmount, row.currency)}
                        </td>
                        <td className="px-3 py-2 text-right font-semibold text-warning">
                          {formatCurrency(row.receivableAmount, row.currency)}
                        </td>
                        <td className="px-3 py-2 text-right text-foreground-muted">
                          {formatMainAmount(row.mainCurrencyReceivableAmount, mainCurrency)}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )
          }
        </CardShell>

        {/* 6. 客户画像与新增排行 */}
        <CardShell
          title="客户画像与新增分布"
          icon={<Building2 className="h-4 w-4 text-primary-text" />}
          card={data?.customer}
          loading={dashboardQuery.isLoading}
          permissionHint="customer:customer:query"
          extra={
            data?.customer.data && (
              <span className="text-xs font-medium text-foreground-muted">
                期内新增 {data.customer.data.newCustomerCount} 家
              </span>
            )
          }
        >
          {(cust) => (
            <div className="space-y-4 text-xs">
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
                <div className="space-y-1.5 rounded-lg border border-border p-3">
                  <div className="font-medium text-foreground-muted">客户等级分布</div>
                  {cust.levelDistribution.length === 0 ? (
                    <div className="text-foreground-subtle">暂无</div>
                  ) : (
                    cust.levelDistribution.map((lvl) => (
                      <div key={lvl.level} className="flex justify-between tabular-nums">
                        <span>{lvl.level} 级</span>
                        <span className="font-semibold">{lvl.count}</span>
                      </div>
                    ))
                  )}
                </div>

                <div className="space-y-1.5 rounded-lg border border-border p-3">
                  <div className="font-medium text-foreground-muted">国家 / 地区分布</div>
                  {cust.countryDistribution.length === 0 ? (
                    <div className="text-foreground-subtle">暂无</div>
                  ) : (
                    cust.countryDistribution.slice(0, 5).map((ct, i) => (
                      <div
                        key={ct.label ?? `country-${i}`}
                        className="flex justify-between gap-2 tabular-nums"
                      >
                        <span className="truncate">
                          {ct.label ? getCountryLabel(ct.label) : '未填写'}
                        </span>
                        <span className="font-semibold">{ct.count}</span>
                      </div>
                    ))
                  )}
                </div>

                <div className="space-y-1.5 rounded-lg border border-border p-3">
                  <div className="font-medium text-foreground-muted">客户来源分布</div>
                  {cust.sourceDistribution.length === 0 ? (
                    <div className="text-foreground-subtle">暂无</div>
                  ) : (
                    cust.sourceDistribution.slice(0, 5).map((src, i) => (
                      <div
                        key={src.label ?? `src-${i}`}
                        className="flex justify-between gap-2 tabular-nums"
                      >
                        <span className="truncate">{src.label || '未填写'}</span>
                        <span className="font-semibold">{src.count}</span>
                      </div>
                    ))
                  )}
                </div>
              </div>

              {cust.newCustomerRanking.length > 0 && (
                <div className="space-y-1.5">
                  <div className="font-medium text-foreground-muted">新增客户排行</div>
                  <div className="grid grid-cols-1 gap-1.5 sm:grid-cols-2">
                    {cust.newCustomerRanking.map((r, idx) => (
                      <div
                        key={r.ownerUserId}
                        className="flex items-center justify-between rounded-md bg-surface-subtle/40 px-2.5 py-1.5"
                      >
                        <span>
                          {idx + 1}. {r.ownerUserName || `用户 #${r.ownerUserId}`}
                        </span>
                        <span className="font-semibold tabular-nums">{r.count} 家</span>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </div>
          )}
        </CardShell>

        {/* 7. 公海周转 */}
        <CardShell
          title="公海周转效率"
          icon={<Waves className="h-4 w-4 text-info" />}
          card={data?.poolTurnover}
          loading={dashboardQuery.isLoading}
          permissionHint="customer:customer:query"
        >
          {(pool) => (
            <div className="grid grid-cols-2 gap-3 sm:grid-cols-4 text-center">
              <div className="rounded-lg border border-border bg-surface-subtle/40 p-3">
                <div className="text-[11px] text-foreground-muted">公海回收总数</div>
                <div className="mt-1 text-xl font-bold tabular-nums text-foreground">
                  {pool.recycledCount}
                </div>
                <div className="mt-0.5 text-[10px] text-foreground-subtle">
                  自动 {pool.autoRecycledCount} / 手动 {pool.putBackCount}
                </div>
              </div>
              <div className="rounded-lg border border-border bg-surface-subtle/40 p-3">
                <div className="text-[11px] text-foreground-muted">从公海领取</div>
                <div className="mt-1 text-xl font-bold tabular-nums text-primary-text">
                  {pool.claimedCount}
                </div>
                <div className="mt-0.5 text-[10px] text-foreground-subtle">次认领操作</div>
              </div>
              <div className="rounded-lg border border-border bg-surface-subtle/40 p-3 col-span-2">
                <div className="text-[11px] text-foreground-muted">领取后已成交客户数</div>
                <div className="mt-1 text-xl font-bold tabular-nums text-success">
                  {pool.claimedThenDealtCount}
                </div>
                <div className="mt-0.5 text-[10px] text-foreground-subtle">
                  公海激活最终成单客户数（去重）
                </div>
              </div>
            </div>
          )}
        </CardShell>

        {/* 8. 跟进完成率 */}
        <CardShell
          title="跟进计划执行完成率"
          icon={<CheckCircle2 className="h-4 w-4 text-success" />}
          card={data?.followUpCompletion}
          loading={dashboardQuery.isLoading}
          permissionHint="activity:follow-up:query"
        >
          {(fu) => {
            const pct = Math.min(100, Math.max(0, Number(fu.completionRate ?? 0)));
            return (
              <div className="space-y-4">
                <div className="flex items-baseline justify-between">
                  <div>
                    <div className="text-3xl font-bold tabular-nums text-foreground">
                      {formatPercent(fu.completionRate)}
                    </div>
                    <div className="mt-1 text-xs text-foreground-muted">
                      覆盖客户、线索及商机的到期计划履约情况
                    </div>
                  </div>
                  <div className="text-right text-xs tabular-nums">
                    <div>
                      到期计划：<strong className="text-foreground">{fu.dueCount}</strong> 条
                    </div>
                    <div className="mt-0.5">
                      按时完成：<strong className="text-success">{fu.doneCount}</strong> 条
                    </div>
                  </div>
                </div>
                <div className="h-2.5 w-full overflow-hidden rounded-full bg-surface-subtle">
                  <div
                    className="h-full rounded-full bg-success transition-all"
                    style={{ width: `${pct}%` }}
                  />
                </div>
              </div>
            );
          }}
        </CardShell>
      </div>
    </div>
  );
}
