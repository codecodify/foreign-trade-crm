import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Coins, Lock, Plus, Save, ShieldAlert, Trash2 } from 'lucide-react';
import { useEffect, useState } from 'react';
import { toast } from 'sonner';
import { PageHeader } from '@/components/common/PageHeader';
import { StatusBadge } from '@/components/common/StatusBadge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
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
import { useAuthStore } from '@/core/auth/auth-store';
import { hasPermission } from '@/core/auth/permission';
import { COMMON_CURRENCIES } from '@/core/utils/format';
import { systemApi } from './api';

interface RateDraftRow {
  currency: string;
  rate: string;
}

export function CurrencyPage() {
  const queryClient = useQueryClient();
  const perms = useAuthStore((s) => s.userInfo?.permissions);
  const canUpdate = hasPermission(perms, 'system:currency:update');

  const { data: config, isLoading } = useQuery({
    queryKey: ['system', 'currency-config'],
    queryFn: () => systemApi.getCurrencyConfig(),
  });

  const [mainCurrencyDraft, setMainCurrencyDraft] = useState<string>('');
  const [ratesDraft, setRatesDraft] = useState<RateDraftRow[]>([]);

  useEffect(() => {
    if (!config) return;
    setMainCurrencyDraft(config.mainCurrency ?? '');
    setRatesDraft(
      config.fixedRates.map((item) => ({
        currency: item.currency,
        rate: String(item.rate),
      })),
    );
  }, [config]);

  const isMainLocked = Boolean(config?.mainCurrency);
  const effectiveMain = (config?.mainCurrency ?? mainCurrencyDraft).trim().toUpperCase();

  const saveMutation = useMutation({
    mutationFn: () => {
      const normalizedRates = ratesDraft
        .filter((r) => r.currency.trim() || r.rate.trim())
        .map((r) => ({
          currency: r.currency.trim().toUpperCase(),
          rate: Number(r.rate),
        }));

      return systemApi.updateCurrencyConfig({
        mainCurrency: isMainLocked ? undefined : effectiveMain || undefined,
        fixedRates: normalizedRates,
      });
    },
    onSuccess: (updated) => {
      toast.success('企业币种与固定汇率设置已保存');
      queryClient.setQueryData(['system', 'currency-config'], updated);
    },
  });

  const handleSave = () => {
    if (!isMainLocked && !/^[A-Z]{3}$/.test(effectiveMain)) {
      toast.error('请先选择或输入 3 位 ISO 4217 主币种代码（如 USD、CNY）');
      return;
    }
    const seen = new Set<string>();
    for (const row of ratesDraft) {
      const code = row.currency.trim().toUpperCase();
      if (!/^[A-Z]{3}$/.test(code)) {
        toast.error(`币种代码「${row.currency || '空'}」须为 3 位字母（如 EUR）`);
        return;
      }
      if (code === effectiveMain) {
        toast.error(`固定汇率列表中不能包含主币种 ${effectiveMain} 自身（主币种汇率恒为 1）`);
        return;
      }
      if (seen.has(code)) {
        toast.error(`币种 ${code} 重复，请合并后再保存`);
        return;
      }
      seen.add(code);
      const num = Number(row.rate);
      if (!Number.isFinite(num) || num <= 0) {
        toast.error(`币种 ${code} 的汇率必须为大于 0 的数字`);
        return;
      }
    }
    saveMutation.mutate();
  };

  return (
    <div className="space-y-6">
      <PageHeader
        title="币种与汇率"
        description="设置企业全局主币种与各外贸结算币种相对主币种的固定汇率，供商机预测与经营看板折算"
        actions={
          canUpdate && (
            <Button onClick={handleSave} disabled={isLoading || saveMutation.isPending}>
              <Save className="h-4 w-4" />
              {saveMutation.isPending ? '保存中...' : '保存配置'}
            </Button>
          )
        }
      />

      {isLoading ? (
        <div className="space-y-4">
          <Skeleton className="h-36 w-full rounded-xl" />
          <Skeleton className="h-64 w-full rounded-xl" />
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
          {/* 主币种卡片 */}
          <Card className="lg:col-span-5 h-fit">
            <CardHeader>
              <CardTitle className="flex items-center gap-2">
                <Coins className="h-4 w-4 text-primary-text" />
                企业主币种
              </CardTitle>
              <CardDescription>
                全公司统计看板与折算基准币种。设定后将不可更改，以保证历史单据汇率快照口径一致。
              </CardDescription>
            </CardHeader>
            <CardContent className="space-y-4">
              {isMainLocked ? (
                <div className="flex items-center justify-between rounded-xl border border-primary/25 bg-primary-soft/60 px-4 py-3.5">
                  <div>
                    <div className="text-xs text-foreground-muted">已锁定主币种</div>
                    <div className="mt-0.5 font-mono text-2xl font-semibold text-primary-text">
                      {config?.mainCurrency}
                    </div>
                  </div>
                  <StatusBadge
                    label={
                      <span className="inline-flex items-center gap-1">
                        <Lock className="h-3 w-3" /> 不可变更
                      </span>
                    }
                    tone="primary"
                    withDot={false}
                  />
                </div>
              ) : (
                <div className="space-y-3">
                  <div className="flex items-start gap-2.5 rounded-xl border border-warning/30 bg-warning-soft p-3 text-xs text-warning">
                    <ShieldAlert className="mt-0.5 h-4 w-4 shrink-0" />
                    <span>
                      尚未设置企业主币种。主币种一经保存即永久锁定，贸易公司建议 USD，工厂内销+出口可选 CNY 或 USD。
                    </span>
                  </div>
                  <div className="space-y-1.5">
                    <Label>选择主币种</Label>
                    <Select
                      value={mainCurrencyDraft || '__NONE__'}
                      onValueChange={(v) =>
                        setMainCurrencyDraft(v === '__NONE__' ? '' : v)
                      }
                      disabled={!canUpdate}
                    >
                      <SelectTrigger>
                        <SelectValue placeholder="请选择主币种" />
                      </SelectTrigger>
                      <SelectContent>
                        <SelectItem value="__NONE__">请选择主币种...</SelectItem>
                        {COMMON_CURRENCIES.map((c) => (
                          <SelectItem key={c.code} value={c.code}>
                            {c.label}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  </div>
                  <div className="space-y-1.5">
                    <Label htmlFor="cur-custom">或手动输入 3 位 ISO 4217 代码</Label>
                    <Input
                      id="cur-custom"
                      maxLength={3}
                      value={mainCurrencyDraft}
                      disabled={!canUpdate}
                      onChange={(e) =>
                        setMainCurrencyDraft(e.target.value.toUpperCase())
                      }
                      placeholder="例如：USD"
                      className="font-mono uppercase"
                    />
                  </div>
                </div>
              )}
            </CardContent>
          </Card>

          {/* 固定汇率表 */}
          <Card className="lg:col-span-7">
            <CardHeader className="flex-row items-center justify-between">
              <div>
                <CardTitle>固定汇率表</CardTitle>
                <CardDescription>
                  折算公式：1 单位外币 = rate 单位主币种（{effectiveMain || '未定主币种'}）
                </CardDescription>
              </div>
              {canUpdate && (
                <Button
                  variant="outline"
                  size="sm"
                  disabled={!effectiveMain}
                  onClick={() =>
                    setRatesDraft((prev) => [...prev, { currency: '', rate: '' }])
                  }
                >
                  <Plus className="h-3.5 w-3.5" />
                  新增汇率
                </Button>
              )}
            </CardHeader>
            <CardContent className="space-y-3">
              {!effectiveMain ? (
                <p className="py-8 text-center text-xs text-foreground-subtle">
                  请先在左侧选择企业主币种后再维护固定汇率
                </p>
              ) : ratesDraft.length === 0 ? (
                <p className="py-8 text-center text-xs text-foreground-subtle">
                  当前未配置外币固定汇率，点击右上角「新增汇率」添加
                </p>
              ) : (
                <div className="space-y-2.5">
                  {ratesDraft.map((row, idx) => (
                    <div
                      key={idx}
                      className="flex flex-wrap items-center gap-2.5 rounded-xl border border-border bg-surface-subtle/40 p-3"
                    >
                      <div className="w-28 space-y-1">
                        <Label className="text-[11px]">币种代码</Label>
                        <Input
                          maxLength={3}
                          disabled={!canUpdate}
                          value={row.currency}
                          onChange={(e) => {
                            const val = e.target.value.toUpperCase();
                            setRatesDraft((prev) =>
                              prev.map((item, i) =>
                                i === idx ? { ...item, currency: val } : item,
                              ),
                            );
                          }}
                          placeholder="EUR"
                          className="h-8 font-mono text-xs uppercase"
                        />
                      </div>
                      <div className="flex items-end pb-1.5 text-xs text-foreground-subtle">
                        1 {row.currency || '???'} =
                      </div>
                      <div className="min-w-[140px] flex-1 space-y-1">
                        <Label className="text-[11px]">
                          固定汇率（折合 {effectiveMain}）
                        </Label>
                        <Input
                          type="number"
                          step="0.000001"
                          min="0"
                          disabled={!canUpdate}
                          value={row.rate}
                          onChange={(e) => {
                            const val = e.target.value;
                            setRatesDraft((prev) =>
                              prev.map((item, i) =>
                                i === idx ? { ...item, rate: val } : item,
                              ),
                            );
                          }}
                          placeholder="例如：1.085000"
                          className="h-8 font-mono text-xs tabular-nums"
                        />
                      </div>
                      <div className="flex items-end pb-1.5 text-xs font-mono text-foreground-muted">
                        {effectiveMain}
                      </div>
                      {canUpdate && (
                        <Button
                          variant="ghost"
                          size="iconSm"
                          onClick={() =>
                            setRatesDraft((prev) => prev.filter((_, i) => i !== idx))
                          }
                          className="mt-4 text-danger hover:text-danger"
                          aria-label="删除汇率行"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </Button>
                      )}
                    </div>
                  ))}
                </div>
              )}
            </CardContent>
          </Card>
        </div>
      )}
    </div>
  );
}
