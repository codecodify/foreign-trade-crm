import { useMutation } from '@tanstack/react-query';
import { AlertTriangle, CheckCircle2, Search, ShieldAlert, Waves } from 'lucide-react';
import { useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { StatusBadge } from '@/components/common/StatusBadge';
import { Button } from '@/components/ui/button';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { ScrollArea } from '@/components/ui/scroll-area';
import { apiPost } from '@/core/api/client';

export interface BlacklistHit {
  matchType: number;
  maskedValue: string;
  reason: string | null;
}

export interface DuplicateMatchItem {
  customerId: string;
  customerName: string;
  ownershipState: 'PRIVATE' | 'POOL' | string;
  ownerNickname: string | null;
  deptName: string | null;
  matchedDimension: string;
  maskedMatchedValue: string;
}

export interface DedupCheckResponse {
  blocked: boolean;
  blacklistHits: BlacklistHit[];
  exactMatches: DuplicateMatchItem[];
  fuzzyMatches: DuplicateMatchItem[];
}

const MATCH_TYPE_LABELS: Record<number, string> = {
  1: '邮箱',
  2: '域名',
  3: '公司名',
};

const DIMENSION_LABELS: Record<string, string> = {
  COMPANY_NAME: '公司名',
  DOMAIN: '企业域名',
  EMAIL: '联系人邮箱',
  PHONE: '联系电话',
  WHATSAPP: 'WhatsApp',
};

interface GlobalDedupDialogProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
}

export function GlobalDedupDialog({ open, onOpenChange }: GlobalDedupDialogProps) {
  const navigate = useNavigate();
  const [companyName, setCompanyName] = useState('');
  const [website, setWebsite] = useState('');
  const [email, setEmail] = useState('');
  const [mobile, setMobile] = useState('');
  const [whatsapp, setWhatsapp] = useState('');
  const [result, setResult] = useState<DedupCheckResponse | null>(null);

  const mutation = useMutation({
    mutationFn: () =>
      apiPost<DedupCheckResponse>('/admin-api/customer/dedup/check', {
        companyName: companyName.trim() || undefined,
        website: website.trim() || undefined,
        email: email.trim() || undefined,
        mobile: mobile.trim() || undefined,
        whatsapp: whatsapp.trim() || undefined,
      }),
    onSuccess: (data) => {
      setResult(data);
    },
  });

  const hasAnyInput = Boolean(
    companyName.trim() || website.trim() || email.trim() || mobile.trim() || whatsapp.trim(),
  );

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (!hasAnyInput) return;
    mutation.mutate();
  };

  const handleReset = () => {
    setCompanyName('');
    setWebsite('');
    setEmail('');
    setMobile('');
    setWhatsapp('');
    setResult(null);
  };

  const hasHits =
    result &&
    (result.blacklistHits.length > 0 ||
      result.exactMatches.length > 0 ||
      result.fuzzyMatches.length > 0);

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-2xl p-0">
        <DialogHeader>
          <DialogTitle className="flex items-center gap-2">
            <Search className="h-4 w-4 text-primary-text" />
            防撞单快速查重
          </DialogTitle>
          <DialogDescription>
            输入公司名、官网域名、邮箱、电话或 WhatsApp（任一即可），系统自动排除公共邮箱后缀并脱敏比对私海、公海与黑名单。
          </DialogDescription>
        </DialogHeader>

        <form onSubmit={handleSubmit} className="space-y-4 px-5 py-4">
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <div className="space-y-1.5 sm:col-span-2">
              <Label>客户公司名称</Label>
              <Input
                value={companyName}
                onChange={(e) => setCompanyName(e.target.value)}
                placeholder="例如：Acme Industrial GmbH"
              />
            </div>
            <div className="space-y-1.5">
              <Label>公司网址 / 域名</Label>
              <Input
                value={website}
                onChange={(e) => setWebsite(e.target.value)}
                placeholder="例如：https://www.acme.de"
              />
            </div>
            <div className="space-y-1.5">
              <Label>联系人邮箱</Label>
              <Input
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="例如：buyer@acme.de"
              />
            </div>
            <div className="space-y-1.5">
              <Label>联系电话</Label>
              <Input
                value={mobile}
                onChange={(e) => setMobile(e.target.value)}
                placeholder="例如：+49 30 123456"
              />
            </div>
            <div className="space-y-1.5">
              <Label>WhatsApp</Label>
              <Input
                value={whatsapp}
                onChange={(e) => setWhatsapp(e.target.value)}
                placeholder="例如：+49 170 1234567"
              />
            </div>
          </div>

          <div className="flex items-center justify-end gap-2">
            <Button type="button" variant="ghost" onClick={handleReset}>
              清空
            </Button>
            <Button type="submit" disabled={!hasAnyInput || mutation.isPending}>
              <Search className="h-4 w-4" />
              {mutation.isPending ? '比对中...' : '立即查重'}
            </Button>
          </div>
        </form>

        {result && (
          <div className="border-t border-border bg-surface-subtle/40 px-5 py-4">
            <ScrollArea className="max-h-72">
              {!hasHits ? (
                <div className="flex items-center gap-2.5 rounded-xl border border-success/25 bg-success-soft p-3.5 text-sm text-success">
                  <CheckCircle2 className="h-4 w-4 shrink-0" />
                  <span>未命中黑名单或任何重复客户，可安全建档跟进。</span>
                </div>
              ) : (
                <div className="space-y-3 pr-2">
                  {result.blacklistHits.length > 0 && (
                    <div className="space-y-2 rounded-xl border border-danger/30 bg-danger-soft p-3.5">
                      <div className="flex items-center gap-2 text-xs font-semibold text-danger">
                        <ShieldAlert className="h-4 w-4" />
                        命中建档黑名单（严禁建档）
                      </div>
                      {result.blacklistHits.map((hit, idx) => (
                        <div
                          key={idx}
                          className="flex flex-wrap items-center justify-between gap-2 rounded-lg bg-surface/80 px-3 py-2 text-xs"
                        >
                          <div className="flex items-center gap-2">
                            <StatusBadge
                              label={MATCH_TYPE_LABELS[hit.matchType] ?? '黑名单'}
                              tone="danger"
                            />
                            <span className="font-mono text-foreground">{hit.maskedValue}</span>
                          </div>
                          {hit.reason && (
                            <span className="text-foreground-muted">原因：{hit.reason}</span>
                          )}
                        </div>
                      ))}
                    </div>
                  )}

                  {result.exactMatches.length > 0 && (
                    <div className="space-y-2">
                      <div className="flex items-center gap-2 text-xs font-semibold text-danger">
                        <AlertTriangle className="h-4 w-4" />
                        精确重复客户（{result.exactMatches.length}）
                      </div>
                      {result.exactMatches.map((item, idx) => {
                        const isPool = item.ownershipState === 'POOL';
                        return (
                          <div
                            key={`${item.customerId}-${idx}`}
                            className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-border bg-surface p-3 text-xs"
                          >
                            <div className="space-y-1">
                              <div className="flex flex-wrap items-center gap-2">
                                <span className="font-semibold text-foreground">
                                  {item.customerName}
                                </span>
                                <StatusBadge
                                  label={isPool ? '公海客户' : '他人私海'}
                                  tone={isPool ? 'info' : 'danger'}
                                />
                                <StatusBadge
                                  label={`命中：${DIMENSION_LABELS[item.matchedDimension] ?? item.matchedDimension}`}
                                  tone="default"
                                  withDot={false}
                                />
                              </div>
                              <div className="text-foreground-muted flex flex-wrap gap-3">
                                <span className="font-mono">{item.maskedMatchedValue}</span>
                                {!isPool && (
                                  <span>
                                    负责人：{item.ownerNickname ?? '未知'}
                                    {item.deptName ? `（${item.deptName}）` : ''}
                                  </span>
                                )}
                              </div>
                            </div>
                            {isPool && (
                              <Button
                                size="sm"
                                variant="outline"
                                onClick={() => {
                                  onOpenChange(false);
                                  navigate('/customer/pool');
                                }}
                              >
                                <Waves className="h-3.5 w-3.5" />
                                去公海领取
                              </Button>
                            )}
                          </div>
                        );
                      })}
                    </div>
                  )}

                  {result.fuzzyMatches.length > 0 && (
                    <div className="space-y-2">
                      <div className="flex items-center gap-2 text-xs font-semibold text-warning">
                        <AlertTriangle className="h-4 w-4" />
                        模糊相似客户（{result.fuzzyMatches.length}，请核实是否撞单）
                      </div>
                      {result.fuzzyMatches.map((item, idx) => {
                        const isPool = item.ownershipState === 'POOL';
                        return (
                          <div
                            key={`${item.customerId}-fuzzy-${idx}`}
                            className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-warning/30 bg-warning-soft/50 p-3 text-xs"
                          >
                            <div className="space-y-1">
                              <div className="flex items-center gap-2">
                                <span className="font-medium text-foreground">
                                  {item.customerName}
                                </span>
                                <StatusBadge
                                  label={isPool ? '公海' : '私海'}
                                  tone={isPool ? 'info' : 'warning'}
                                />
                              </div>
                              <div className="text-foreground-muted">
                                {DIMENSION_LABELS[item.matchedDimension] ?? item.matchedDimension}：
                                <span className="font-mono ml-1">{item.maskedMatchedValue}</span>
                                {!isPool && item.ownerNickname && (
                                  <span className="ml-3">
                                    负责人：{item.ownerNickname}
                                    {item.deptName ? `（${item.deptName}）` : ''}
                                  </span>
                                )}
                              </div>
                            </div>
                          </div>
                        );
                      })}
                    </div>
                  )}
                </div>
              )}
            </ScrollArea>
          </div>
        )}
      </DialogContent>
    </Dialog>
  );
}
