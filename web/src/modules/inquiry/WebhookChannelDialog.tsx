import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Copy,
  KeyRound,
  Pencil,
  Plus,
  Power,
  RefreshCw,
  Trash2,
  Webhook,
} from 'lucide-react';
import { useState } from 'react';
import { toast } from 'sonner';
import { ConfirmDialog } from '@/components/common/ConfirmDialog';
import { StatusBadge } from '@/components/common/StatusBadge';
import { TreeSelect, type TreeSelectNode } from '@/components/common/TreeSelect';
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
import {
  webhookApi,
  type WebhookChannelItem,
  type WebhookChannelSecretResult,
} from './webhookApi';

interface WebhookChannelDialogProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  categoryTree: readonly TreeSelectNode[];
}

interface FormState {
  id: string | null;
  name: string;
  channelKey: string;
  defaultSource: 'WEBSITE_FORM' | 'PLATFORM' | 'EMAIL';
  defaultProductCategoryId: string | null;
  rateLimitPerMin: string;
  remark: string;
}

const DEFAULT_FORM: FormState = {
  id: null,
  name: '',
  channelKey: '',
  defaultSource: 'WEBSITE_FORM',
  defaultProductCategoryId: null,
  rateLimitPerMin: '60',
  remark: '',
};

const SOURCE_LABELS: Record<string, string> = {
  WEBSITE_FORM: '独立站表单',
  PLATFORM: '电商平台',
  EMAIL: '企业邮箱网关',
};

function buildCurlExample(secretResult: WebhookChannelSecretResult): string {
  const endpoint = `${window.location.origin}${secretResult.webhookPath}`;
  return [
    `TS=$(date +%s)`,
    `BODY='{"subject":"Inquiry for 500pcs 10kWh Battery","content":"Please quote CIF Hamburg.","companyName":"Nordic Solar GmbH","contactName":"Lars","email":"lars@nordicsolar.de","countryCode":"DE","expectedQuantity":500}'`,
    `SIG=$(printf "%s.%s" "$TS" "$BODY" | openssl dgst -sha256 -hmac "${secretResult.signingSecret}" -hex | awk '{print $NF}')`,
    `curl -X POST "${endpoint}" \\`,
    `  -H "Content-Type: application/json" \\`,
    `  -H "X-Webhook-Key: ${secretResult.channelKey}" \\`,
    `  -H "X-Webhook-Timestamp: $TS" \\`,
    `  -H "X-Webhook-Signature: sha256=$SIG" \\`,
    `  -d "$BODY"`,
  ].join('\n');
}

export function WebhookChannelDialog({
  open,
  onOpenChange,
  categoryTree,
}: WebhookChannelDialogProps) {
  const queryClient = useQueryClient();
  const [formOpen, setFormOpen] = useState(false);
  const [form, setForm] = useState<FormState>(DEFAULT_FORM);
  const [secretResult, setSecretResult] = useState<WebhookChannelSecretResult | null>(null);
  const [rotateTarget, setRotateTarget] = useState<WebhookChannelItem | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<WebhookChannelItem | null>(null);

  const { data: channels = [], isLoading } = useQuery({
    queryKey: ['inquiry', 'webhook-channels'],
    queryFn: () => webhookApi.listChannels(),
    enabled: open,
  });

  const invalidate = () => {
    void queryClient.invalidateQueries({ queryKey: ['inquiry', 'webhook-channels'] });
  };

  const createMutation = useMutation({
    mutationFn: () =>
      webhookApi.createChannel({
        name: form.name.trim(),
        channelKey: form.channelKey.trim(),
        defaultSource: form.defaultSource,
        defaultProductCategoryId: form.defaultProductCategoryId,
        rateLimitPerMin: Number(form.rateLimitPerMin) || 60,
        remark: form.remark.trim() || undefined,
      }),
    onSuccess: (res) => {
      toast.success('Webhook 渠道创建成功，请立即保存签名密钥');
      setFormOpen(false);
      setSecretResult(res);
      invalidate();
    },
  });

  const updateMutation = useMutation({
    mutationFn: () =>
      webhookApi.updateChannel({
        id: form.id!,
        name: form.name.trim(),
        defaultSource: form.defaultSource,
        defaultProductCategoryId: form.defaultProductCategoryId,
        rateLimitPerMin: Number(form.rateLimitPerMin) || 60,
        remark: form.remark.trim() || undefined,
      }),
    onSuccess: () => {
      toast.success('Webhook 渠道配置已更新');
      setFormOpen(false);
      invalidate();
    },
  });

  const toggleMutation = useMutation({
    mutationFn: (payload: { id: string; enabled: boolean }) =>
      webhookApi.toggleChannel(payload),
    onSuccess: (_res, vars) => {
      toast.success(vars.enabled ? '渠道已启用' : '渠道已停用');
      invalidate();
    },
  });

  const rotateMutation = useMutation({
    mutationFn: (id: string) => webhookApi.rotateSecret(id),
    onSuccess: (res) => {
      toast.success('签名密钥已轮换，旧密钥立即失效');
      setRotateTarget(null);
      setSecretResult(res);
      invalidate();
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => webhookApi.deleteChannel(id),
    onSuccess: () => {
      toast.success('Webhook 渠道已删除');
      setDeleteTarget(null);
      invalidate();
    },
  });

  const openCreate = () => {
    setForm(DEFAULT_FORM);
    setFormOpen(true);
  };

  const openEdit = (ch: WebhookChannelItem) => {
    const normalizedSource =
      ch.defaultSource === 'PLATFORM' || ch.defaultSource === 'EMAIL'
        ? ch.defaultSource
        : 'WEBSITE_FORM';
    setForm({
      id: ch.id,
      name: ch.name,
      channelKey: ch.channelKey,
      defaultSource: normalizedSource,
      defaultProductCategoryId: ch.defaultProductCategoryId,
      rateLimitPerMin: String(ch.rateLimitPerMin),
      remark: ch.remark ?? '',
    });
    setFormOpen(true);
  };

  const handleSaveForm = (e: React.FormEvent) => {
    e.preventDefault();
    if (!form.name.trim()) {
      toast.error('请输入渠道名称');
      return;
    }
    const rate = Number(form.rateLimitPerMin);
    if (!Number.isInteger(rate) || rate < 1 || rate > 1000) {
      toast.error('每分钟限流次数须为 1 至 1000 的整数');
      return;
    }
    if (form.id) {
      updateMutation.mutate();
      return;
    }
    if (!/^[a-zA-Z0-9_-]{2,64}$/.test(form.channelKey.trim())) {
      toast.error('channelKey 仅支持 2-64 位字母、数字、下划线或中划线');
      return;
    }
    createMutation.mutate();
  };

  const copyText = async (text: string, label: string) => {
    try {
      await navigator.clipboard.writeText(text);
      toast.success(`已复制${label}`);
    } catch {
      toast.error('剪贴板写入失败，请手动选中复制');
    }
  };

  return (
    <>
      <Dialog open={open} onOpenChange={onOpenChange}>
        <DialogContent className="max-w-4xl p-0">
          <DialogHeader>
            <div className="flex flex-wrap items-center justify-between gap-2 pr-6">
              <div>
                <DialogTitle className="flex items-center gap-2">
                  <Webhook className="h-4 w-4 text-primary-text" />
                  独立站 / 外部表单 Webhook 接入渠道
                </DialogTitle>
                <DialogDescription className="mt-1">
                  接收地址：<code className="rounded bg-surface-subtle px-1.5 py-0.5 text-xs">POST /public-api/inquiry/webhook</code>，
                  请求经 HMAC-SHA256 签名与 5 分钟有效期校验后自动进入询盘箱，并按老客与产品线规则分配
                </DialogDescription>
              </div>
              <Button size="sm" onClick={openCreate}>
                <Plus className="h-4 w-4" />
                新增渠道
              </Button>
            </div>
          </DialogHeader>

          <ScrollArea className="max-h-[65vh] px-6 py-4">
            {isLoading ? (
              <div className="space-y-3">
                <Skeleton className="h-20 w-full rounded-xl" />
                <Skeleton className="h-20 w-full rounded-xl" />
              </div>
            ) : channels.length === 0 ? (
              <div className="rounded-xl border border-dashed border-border py-10 text-center text-sm text-foreground-muted">
                暂未配置 Webhook 渠道。点击右上角「新增渠道」生成签名密钥，即可接入 Shopify、WordPress 或独立站留资表单。
              </div>
            ) : (
              <div className="space-y-3">
                {channels.map((ch) => (
                  <div
                    key={ch.id}
                    className="rounded-xl border border-border bg-surface-subtle/25 p-4 text-xs"
                  >
                    <div className="flex flex-wrap items-start justify-between gap-2">
                      <div className="space-y-1">
                        <div className="flex flex-wrap items-center gap-2">
                          <span className="text-sm font-semibold text-foreground">{ch.name}</span>
                          <StatusBadge
                            label={ch.enabled ? '已启用' : '已停用'}
                            tone={ch.enabled ? 'success' : 'default'}
                          />
                          <StatusBadge
                            label={SOURCE_LABELS[ch.defaultSource] ?? ch.defaultSource}
                            tone="info"
                            withDot={false}
                          />
                        </div>
                        <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-foreground-muted">
                          <span>
                            Key：<code className="font-mono text-foreground">{ch.channelKey}</code>
                          </span>
                          <span>
                            Secret：<code className="font-mono">{ch.secretPreview}</code>
                          </span>
                          <span>限流：{ch.rateLimitPerMin} 次/分/IP</span>
                          {ch.remark && <span>备注：{ch.remark}</span>}
                        </div>
                      </div>

                      <div className="flex flex-wrap items-center gap-1">
                        <Button
                          size="sm"
                          variant="outline"
                          className="h-7 px-2.5"
                          onClick={() => openEdit(ch)}
                        >
                          <Pencil className="h-3 w-3" />
                          编辑
                        </Button>
                        <Button
                          size="sm"
                          variant="outline"
                          className="h-7 px-2.5"
                          disabled={toggleMutation.isPending}
                          onClick={() =>
                            toggleMutation.mutate({ id: ch.id, enabled: !ch.enabled })
                          }
                        >
                          <Power className="h-3 w-3" />
                          {ch.enabled ? '停用' : '启用'}
                        </Button>
                        <Button
                          size="sm"
                          variant="outline"
                          className="h-7 px-2.5"
                          onClick={() => setRotateTarget(ch)}
                        >
                          <RefreshCw className="h-3 w-3" />
                          轮换密钥
                        </Button>
                        <Button
                          size="sm"
                          variant="ghost"
                          className="h-7 px-2 text-danger hover:text-danger"
                          onClick={() => setDeleteTarget(ch)}
                        >
                          <Trash2 className="h-3 w-3" />
                          删除
                        </Button>
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </ScrollArea>

          <DialogFooter className="border-t border-border px-6 py-3">
            <Button variant="outline" onClick={() => onOpenChange(false)}>
              关闭
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建 / 编辑渠道弹窗 */}
      <Dialog open={formOpen} onOpenChange={setFormOpen}>
        <DialogContent className="max-w-lg">
          <DialogHeader>
            <DialogTitle>{form.id ? '编辑 Webhook 渠道' : '新增 Webhook 接收渠道'}</DialogTitle>
            <DialogDescription>
              创建后会生成一次性 HMAC-SHA256 签名密钥，请妥善保存到独立站服务端或表单集成脚本中。
            </DialogDescription>
          </DialogHeader>

          <form onSubmit={handleSaveForm} className="space-y-3">
            <div className="space-y-1.5">
              <Label htmlFor="wh-name">渠道名称 *</Label>
              <Input
                id="wh-name"
                value={form.name}
                onChange={(e) => setForm((prev) => ({ ...prev, name: e.target.value }))}
                placeholder="例如：英文官网 Contact Us 表单"
                maxLength={100}
              />
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="wh-key">渠道标识 (X-Webhook-Key) *</Label>
              <Input
                id="wh-key"
                disabled={Boolean(form.id)}
                value={form.channelKey}
                onChange={(e) => setForm((prev) => ({ ...prev, channelKey: e.target.value }))}
                placeholder="仅含字母/数字/_/-，如 site-contact-us"
                maxLength={64}
              />
            </div>

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              <div className="space-y-1.5">
                <Label>默认询盘来源</Label>
                <Select
                  value={form.defaultSource}
                  onValueChange={(v) =>
                    setForm((prev) => ({
                      ...prev,
                      defaultSource: v as FormState['defaultSource'],
                    }))
                  }
                >
                  <SelectTrigger>
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="WEBSITE_FORM">独立站表单 (WEBSITE_FORM)</SelectItem>
                    <SelectItem value="PLATFORM">电商平台 (PLATFORM)</SelectItem>
                    <SelectItem value="EMAIL">企业邮箱网关 (EMAIL)</SelectItem>
                  </SelectContent>
                </Select>
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="wh-rate">单 IP 每分钟限流 *</Label>
                <Input
                  id="wh-rate"
                  type="number"
                  min={1}
                  max={1000}
                  value={form.rateLimitPerMin}
                  onChange={(e) =>
                    setForm((prev) => ({ ...prev, rateLimitPerMin: e.target.value }))
                  }
                />
              </div>
            </div>

            <div className="space-y-1.5">
              <Label>默认意向产品线（入站未传产品分类时自动套用）</Label>
              <TreeSelect
                nodes={categoryTree}
                value={form.defaultProductCategoryId}
                onChange={(id) =>
                  setForm((prev) => ({ ...prev, defaultProductCategoryId: id }))
                }
                placeholder="不限默认分类"
              />
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="wh-remark">备注说明</Label>
              <Input
                id="wh-remark"
                value={form.remark}
                onChange={(e) => setForm((prev) => ({ ...prev, remark: e.target.value }))}
                placeholder="可选，填写对接站点或负责人说明"
                maxLength={255}
              />
            </div>

            <DialogFooter className="pt-2">
              <Button type="button" variant="outline" onClick={() => setFormOpen(false)}>
                取消
              </Button>
              <Button
                type="submit"
                disabled={createMutation.isPending || updateMutation.isPending}
              >
                {form.id ? '保存修改' : '生成渠道与密钥'}
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      {/* 一次性密钥与集成示例弹窗 */}
      <Dialog
        open={Boolean(secretResult)}
        onOpenChange={(isOpen) => {
          if (!isOpen) setSecretResult(null);
        }}
      >
        <DialogContent className="max-w-2xl">
          <DialogHeader>
            <DialogTitle className="flex items-center gap-2">
              <KeyRound className="h-4 w-4 text-primary-text" />
              保存 Webhook 签名密钥（仅展示一次）
            </DialogTitle>
            <DialogDescription>
              关闭本窗口后系统仅保留密钥末 6 位预览；请立即复制签名密钥或下方的 HMAC-SHA256 调用示例。
            </DialogDescription>
          </DialogHeader>

          {secretResult && (
            <div className="space-y-3 text-xs">
              <div className="space-y-1.5 rounded-lg border border-warning/40 bg-warning-soft/50 p-3">
                <div className="font-medium text-foreground">X-Webhook-Key：{secretResult.channelKey}</div>
                <div className="flex items-center justify-between gap-2">
                  <code className="break-all font-mono text-xs font-semibold text-foreground">
                    {secretResult.signingSecret}
                  </code>
                  <Button
                    type="button"
                    size="sm"
                    variant="outline"
                    onClick={() => void copyText(secretResult.signingSecret, '签名密钥')}
                  >
                    <Copy className="h-3.5 w-3.5" />
                    复制密钥
                  </Button>
                </div>
              </div>

              <div className="space-y-1.5">
                <div className="flex items-center justify-between">
                  <span className="font-medium text-foreground">cURL + OpenSSL HMAC-SHA256 调用示例</span>
                  <Button
                    type="button"
                    size="sm"
                    variant="outline"
                    onClick={() => void copyText(buildCurlExample(secretResult), '示例命令')}
                  >
                    <Copy className="h-3.5 w-3.5" />
                    复制命令
                  </Button>
                </div>
                <pre className="max-h-60 overflow-auto rounded-lg border border-border bg-surface-subtle p-3 font-mono text-[11px] leading-relaxed text-foreground">
                  {buildCurlExample(secretResult)}
                </pre>
              </div>
            </div>
          )}

          <DialogFooter>
            <Button onClick={() => setSecretResult(null)}>我已妥善保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={Boolean(rotateTarget)}
        onOpenChange={(isOpen) => {
          if (!isOpen) setRotateTarget(null);
        }}
        title="轮换 Webhook 签名密钥"
        description={`轮换后「${rotateTarget?.name ?? ''}」的旧密钥会立即失效，正在对接的独立站需同步更新密钥。`}
        confirmLabel="确认轮换"
        destructive
        loading={rotateMutation.isPending}
        onConfirm={() => {
          if (rotateTarget) rotateMutation.mutate(rotateTarget.id);
        }}
      />

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(isOpen) => {
          if (!isOpen) setDeleteTarget(null);
        }}
        title="确认删除 Webhook 渠道"
        description={`确定要删除渠道「${deleteTarget?.name ?? ''}」吗？删除后该渠道的所有入站推送将被拒绝。`}
        confirmLabel="确认删除"
        destructive
        loading={deleteMutation.isPending}
        onConfirm={() => {
          if (deleteTarget) deleteMutation.mutate(deleteTarget.id);
        }}
      />
    </>
  );
}
