import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { RefreshCw, Save, Settings2 } from 'lucide-react';
import { useEffect, useState } from 'react';
import { toast } from 'sonner';
import { ConfirmDialog } from '@/components/common/ConfirmDialog';
import { PageHeader } from '@/components/common/PageHeader';
import { StatusBadge } from '@/components/common/StatusBadge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Skeleton } from '@/components/ui/skeleton';
import { Switch } from '@/components/ui/switch';
import { useAuthStore } from '@/core/auth/auth-store';
import { hasBossPermission, hasPermission } from '@/core/auth/permission';
import { customerApi } from './api';
import {
  DEFAULT_LEVEL_FOLLOW_DAYS,
  ORDERED_LEVELS,
  parseLevelFollowDays,
  serializeLevelFollowDays,
  type LevelFollowDaysMap,
} from './pool-config-format';

export function PoolConfigPage() {
  const queryClient = useQueryClient();
  const userInfo = useAuthStore((s) => s.userInfo);
  const canEdit = hasBossPermission(
    userInfo?.roleCodes,
    userInfo?.permissions,
    'customer:pool-config:update',
  );
  const canManualRecycle = hasPermission(
    userInfo?.permissions,
    'customer:pool-config:update',
  );
  const [recycleConfirmOpen, setRecycleConfirmOpen] = useState(false);

  const { data: config, isLoading } = useQuery({
    queryKey: ['customer', 'pool-config'],
    queryFn: () => customerApi.getPoolConfig(),
  });

  const [enabled, setEnabled] = useState(true);
  const [defaultFollowExpireDays, setDefaultFollowExpireDays] = useState(30);
  const [defaultDealExpireDays, setDefaultDealExpireDays] = useState(90);
  const [levelDays, setLevelDays] = useState<LevelFollowDaysMap>(DEFAULT_LEVEL_FOLLOW_DAYS);
  const [notifyDays, setNotifyDays] = useState(3);
  const [cooldownDays, setCooldownDays] = useState(15);
  const [maxOwnerCount, setMaxOwnerCount] = useState(300);
  const [dealCountInLimit, setDealCountInLimit] = useState(false);
  const [maxLockCount, setMaxLockCount] = useState(20);
  const [maxClaimPerMonth, setMaxClaimPerMonth] = useState(50);

  useEffect(() => {
    if (!config) return;
    setEnabled(config.enabled);
    setDefaultFollowExpireDays(config.defaultFollowExpireDays);
    setDefaultDealExpireDays(config.defaultDealExpireDays);
    try {
      setLevelDays(parseLevelFollowDays(config.levelFollowDaysJson));
    } catch {
      setLevelDays(DEFAULT_LEVEL_FOLLOW_DAYS);
    }
    setNotifyDays(config.notifyDays);
    setCooldownDays(config.cooldownDays);
    setMaxOwnerCount(config.maxOwnerCount);
    setDealCountInLimit(config.dealCountInLimit);
    setMaxLockCount(config.maxLockCount);
    setMaxClaimPerMonth(config.maxClaimPerMonth);
  }, [config]);

  const saveMutation = useMutation({
    mutationFn: () =>
      customerApi.updatePoolConfig({
        enabled,
        defaultFollowExpireDays,
        defaultDealExpireDays,
        levelFollowDaysJson: serializeLevelFollowDays(levelDays),
        notifyDays,
        cooldownDays,
        maxOwnerCount,
        dealCountInLimit,
        maxLockCount,
        maxClaimPerMonth,
      }),
    onSuccess: () => {
      toast.success('公海流转规则已保存');
      void queryClient.invalidateQueries({ queryKey: ['customer', 'pool-config'] });
    },
  });

  const recycleNowMutation = useMutation({
    mutationFn: () => customerApi.recycleExpiredPoolNow(),
    onSuccess: (res) => {
      setRecycleConfirmOpen(false);
      toast.success(`本次共回收 ${res.recycledCount} 位超期客户`);
      void queryClient.invalidateQueries({ queryKey: ['customer'] });
    },
  });

  const handleSave = () => {
    try {
      serializeLevelFollowDays(levelDays);
      saveMutation.mutate();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '配置参数不合法');
    }
  };

  return (
    <div className="space-y-6">
      <PageHeader
        title="公海规则配置"
        description="全局控制公海开关、未跟进/未成交自动回收周期、客户等级差异化周期、原负责人冷却期与私海持有上限"
        badge={
          !canEdit && (
            <StatusBadge label="当前角色仅只读查看（需 BOSS 保存）" tone="default" withDot={false} />
          )
        }
        actions={
          <div className="flex items-center gap-2">
            {canManualRecycle && (
              <Button
                variant="outline"
                onClick={() => setRecycleConfirmOpen(true)}
                disabled={isLoading || recycleNowMutation.isPending}
              >
                <RefreshCw className="h-4 w-4" />
                立即执行回收
              </Button>
            )}
            {canEdit && (
              <Button onClick={handleSave} disabled={isLoading || saveMutation.isPending}>
                <Save className="h-4 w-4" />
                {saveMutation.isPending ? '保存中...' : '保存规则'}
              </Button>
            )}
          </div>
        }
      />

      {isLoading ? (
        <div className="space-y-4">
          <Skeleton className="h-32 w-full rounded-xl" />
          <Skeleton className="h-56 w-full rounded-xl" />
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
          {/* 总开关与回收周期 */}
          <Card>
            <CardHeader>
              <CardTitle className="flex items-center gap-2">
                <Settings2 className="h-4 w-4 text-primary-text" />
                总开关与自动回收周期
              </CardTitle>
              <CardDescription>
                SOHO/极小团队可关闭公海；外贸工厂建议 30 天未跟进 / 90 天未成交。
              </CardDescription>
            </CardHeader>
            <CardContent className="space-y-5">
              <div className="flex items-center justify-between rounded-xl border border-border bg-surface-subtle/50 px-4 py-3">
                <div>
                  <div className="text-sm font-medium text-foreground">启用公海自动回收</div>
                  <div className="text-xs text-foreground-muted">
                    关闭后不再自动回收私海客户，已成交或已锁定客户始终豁免
                  </div>
                </div>
                <Switch
                  checked={enabled}
                  disabled={!canEdit}
                  onCheckedChange={setEnabled}
                />
              </div>

              <div className="grid grid-cols-2 gap-4">
                <div className="space-y-1.5">
                  <Label>默认未跟进回收天数 (1–3650)</Label>
                  <Input
                    type="number"
                    min={1}
                    max={3650}
                    disabled={!canEdit}
                    value={defaultFollowExpireDays}
                    onChange={(e) => setDefaultFollowExpireDays(Number(e.target.value))}
                    className="tabular-nums"
                  />
                </div>
                <div className="space-y-1.5">
                  <Label>默认未成交回收天数 (1–3650)</Label>
                  <Input
                    type="number"
                    min={1}
                    max={3650}
                    disabled={!canEdit}
                    value={defaultDealExpireDays}
                    onChange={(e) => setDefaultDealExpireDays(Number(e.target.value))}
                    className="tabular-nums"
                  />
                </div>
              </div>

              <div className="space-y-2">
                <Label>按客户等级覆盖未跟进回收天数 (A–E)</Label>
                <div className="grid grid-cols-5 gap-2">
                  {ORDERED_LEVELS.map((lvl) => (
                    <div
                      key={lvl}
                      className="rounded-xl border border-border bg-surface-subtle/30 p-2.5 text-center space-y-1.5"
                    >
                      <div className="text-xs font-semibold text-primary-text">{lvl} 级</div>
                      <Input
                        type="number"
                        min={1}
                        max={3650}
                        disabled={!canEdit}
                        value={levelDays[lvl]}
                        onChange={(e) =>
                          setLevelDays((prev) => ({
                            ...prev,
                            [lvl]: Number(e.target.value),
                          }))
                        }
                        className="h-8 text-center text-xs tabular-nums"
                      />
                    </div>
                  ))}
                </div>
              </div>
            </CardContent>
          </Card>

          {/* 预警、冷却期与持有上限 */}
          <Card>
            <CardHeader>
              <CardTitle>预警、冷却期与库容上限</CardTitle>
              <CardDescription>
                防止个别业务员囤积客户不跟进，以及刚被回收立即自己领回。
              </CardDescription>
            </CardHeader>
            <CardContent className="space-y-5">
              <div className="grid grid-cols-2 gap-4">
                <div className="space-y-1.5">
                  <Label>回收预警提前天数 (1–90)</Label>
                  <Input
                    type="number"
                    min={1}
                    max={90}
                    disabled={!canEdit}
                    value={notifyDays}
                    onChange={(e) => setNotifyDays(Number(e.target.value))}
                    className="tabular-nums"
                  />
                </div>
                <div className="space-y-1.5">
                  <Label>原负责人冷却期天数 (0–365)</Label>
                  <Input
                    type="number"
                    min={0}
                    max={365}
                    disabled={!canEdit}
                    value={cooldownDays}
                    onChange={(e) => setCooldownDays(Number(e.target.value))}
                    className="tabular-nums"
                  />
                </div>
                <div className="space-y-1.5">
                  <Label>每人私海最大持有数 (1–100000)</Label>
                  <Input
                    type="number"
                    min={1}
                    max={100000}
                    disabled={!canEdit}
                    value={maxOwnerCount}
                    onChange={(e) => setMaxOwnerCount(Number(e.target.value))}
                    className="tabular-nums"
                  />
                </div>
                <div className="space-y-1.5">
                  <Label>每人自然月领取上限 (1–100000)</Label>
                  <Input
                    type="number"
                    min={1}
                    max={100000}
                    disabled={!canEdit}
                    value={maxClaimPerMonth}
                    onChange={(e) => setMaxClaimPerMonth(Number(e.target.value))}
                    className="tabular-nums"
                  />
                </div>
                <div className="space-y-1.5">
                  <Label>每人最大锁定客户数 (0–10000)</Label>
                  <Input
                    type="number"
                    min={0}
                    max={10000}
                    disabled={!canEdit}
                    value={maxLockCount}
                    onChange={(e) => setMaxLockCount(Number(e.target.value))}
                    className="tabular-nums"
                  />
                </div>
              </div>

              <div className="flex items-center justify-between rounded-xl border border-border bg-surface-subtle/50 px-4 py-3">
                <div>
                  <div className="text-sm font-medium text-foreground">
                    已成交客户计入私海持有上限
                  </div>
                  <div className="text-xs text-foreground-muted">
                    默认关闭（老客户成单后不占用新人开发新客的私海名额）
                  </div>
                </div>
                <Switch
                  checked={dealCountInLimit}
                  disabled={!canEdit}
                  onCheckedChange={setDealCountInLimit}
                />
              </div>
            </CardContent>
          </Card>
        </div>
      )}

      <ConfirmDialog
        open={recycleConfirmOpen}
        onOpenChange={setRecycleConfirmOpen}
        title="立即扫描并回收超期私海客户"
        description="系统将按当前保存的未跟进/未成交天数规则，立即扫描并回收已超期且未锁定的私海客户进入公海池（单批最多 100 条）。确认立即执行吗？"
        confirmLabel="立即执行回收"
        loading={recycleNowMutation.isPending}
        onConfirm={() => {
          recycleNowMutation.mutate();
        }}
      />
    </div>
  );
}
