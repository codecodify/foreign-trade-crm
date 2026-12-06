import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  AlertCircle,
  CheckCircle2,
  Mail,
  Pencil,
  PlugZap,
  Plus,
  RefreshCw,
  Send,
  Settings2,
  Trash2,
} from 'lucide-react';
import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { toast } from 'sonner';
import { ConfirmDialog } from '@/components/common/ConfirmDialog';
import { EmptyState } from '@/components/common/EmptyState';
import { FilterBar } from '@/components/common/FilterBar';
import { PageHeader } from '@/components/common/PageHeader';
import { StatusBadge } from '@/components/common/StatusBadge';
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
import { Switch } from '@/components/ui/switch';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Textarea } from '@/components/ui/textarea';
import { useAuthStore } from '@/core/auth/auth-store';
import { hasPermission } from '@/core/auth/permission';
import { formatDateTime, formatRelative } from '@/core/utils/format';
import { cn } from '@/lib/utils';
import { MailComposeDialog } from './MailComposeDialog';
import { MailMessageViewer } from './MailMessageViewer';
import {
  MAIL_PROVIDER_PRESETS,
  mailApi,
  type MailAccountItem,
  type MailMessageItem,
  type MailProviderPreset,
  type MailTestResult,
} from './mailApi';

interface AccountFormState {
  id: string | null;
  presetId: string;
  displayName: string;
  emailAddress: string;
  smtpHost: string;
  smtpPort: string;
  smtpSsl: boolean;
  imapHost: string;
  imapPort: string;
  imapSsl: boolean;
  username: string;
  password: string;
  signatureHtml: string;
  enabled: boolean;
  syncEnabled: boolean;
}

const DEFAULT_ACCOUNT_FORM: AccountFormState = {
  id: null,
  presetId: 'aliyun',
  displayName: '',
  emailAddress: '',
  smtpHost: 'smtp.qiye.aliyun.com',
  smtpPort: '465',
  smtpSsl: true,
  imapHost: 'imap.qiye.aliyun.com',
  imapPort: '993',
  imapSsl: true,
  username: '',
  password: '',
  signatureHtml: '',
  enabled: true,
  syncEnabled: true,
};

export function MailPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const queryClient = useQueryClient();
  const perms = useAuthStore((s) => s.userInfo?.permissions);

  const canManageAccount = hasPermission(perms, 'mail:account:manage');
  const canQueryMessage = hasPermission(perms, 'mail:message:query');
  const canSendMessage = hasPermission(perms, 'mail:message:send');

  const initialTab = searchParams.get('tab') === 'accounts' ? 'accounts' : 'messages';
  const [activeTab, setActiveTab] = useState<'messages' | 'accounts'>(initialTab);
  const [directionFilter, setDirectionFilter] = useState<string>('ALL');
  const [accountFilter, setAccountFilter] = useState<string>('ALL');
  const [keyword, setKeyword] = useState('');
  const [pageNo, setPageNo] = useState(1);
  const [selectedId, setSelectedId] = useState<string | null>(searchParams.get('messageId'));

  const [composeOpen, setComposeOpen] = useState(false);
  const [replyDraft, setReplyDraft] = useState<{
    to: string;
    subject: string;
    inReplyTo?: string;
    customerId?: string;
    inquiryId?: string;
  }>({ to: '', subject: '' });

  const [accountDialogOpen, setAccountDialogOpen] = useState(false);
  const [accountForm, setAccountForm] = useState<AccountFormState>(DEFAULT_ACCOUNT_FORM);
  const [testResult, setTestResult] = useState<MailTestResult | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<MailAccountItem | null>(null);

  useEffect(() => {
    const paramTab = searchParams.get('tab');
    if (paramTab === 'accounts' || paramTab === 'messages') {
      setActiveTab(paramTab);
    }
  }, [searchParams]);

  const { data: accounts = [], isLoading: loadingAccounts } = useQuery({
    queryKey: ['mail', 'accounts'],
    queryFn: () => mailApi.listAccounts(),
  });

  const { data: messagePage, isLoading: loadingMessages } = useQuery({
    queryKey: ['mail', 'messages', { pageNo, directionFilter, accountFilter, keyword }],
    queryFn: () =>
      mailApi.pageMessages({
        pageNo,
        pageSize: 20,
        direction: directionFilter === 'ALL' ? undefined : directionFilter,
        accountId: accountFilter === 'ALL' ? undefined : accountFilter,
        keyword: keyword.trim() || undefined,
      }),
    enabled: canQueryMessage,
  });

  const { data: selectedMessage, isLoading: loadingDetail } = useQuery({
    queryKey: ['mail', 'detail', selectedId],
    queryFn: () => mailApi.getMessage(selectedId!),
    enabled: Boolean(selectedId) && canQueryMessage,
  });

  const invalidateAll = () => {
    void queryClient.invalidateQueries({ queryKey: ['mail'] });
  };

  const syncMutation = useMutation({
    mutationFn: (id: string) => mailApi.syncAccount(id),
    onSuccess: (res) => {
      if (res.errorMessage) {
        toast.error(`同步 ${res.emailAddress} 失败：${res.errorMessage}`);
      } else {
        toast.success(
          `同步 ${res.emailAddress} 完成：新收取 ${res.fetchedCount} 封，匹配客户 ${res.matchedCustomerCount} 封`,
        );
      }
      invalidateAll();
    },
  });

  const testMutation = useMutation({
    mutationFn: () =>
      mailApi.testAccount({
        accountId: accountForm.id || undefined,
        emailAddress: accountForm.emailAddress.trim() || undefined,
        smtpHost: accountForm.smtpHost.trim() || undefined,
        smtpPort: Number(accountForm.smtpPort) || undefined,
        smtpSsl: accountForm.smtpSsl,
        imapHost: accountForm.imapHost.trim() || undefined,
        imapPort: Number(accountForm.imapPort) || undefined,
        imapSsl: accountForm.imapSsl,
        username: accountForm.username.trim() || undefined,
        password: accountForm.password || undefined,
      }),
    onSuccess: (res) => {
      setTestResult(res);
      if (res.smtpOk && res.imapOk) {
        toast.success(res.message);
      } else {
        toast.error(res.message);
      }
    },
  });

  const saveAccountMutation = useMutation({
    mutationFn: async (): Promise<void> => {
      const payload = {
        displayName: accountForm.displayName.trim(),
        emailAddress: accountForm.emailAddress.trim(),
        smtpHost: accountForm.smtpHost.trim(),
        smtpPort: Number(accountForm.smtpPort) || 465,
        smtpSsl: accountForm.smtpSsl,
        imapHost: accountForm.imapHost.trim(),
        imapPort: Number(accountForm.imapPort) || 993,
        imapSsl: accountForm.imapSsl,
        username: accountForm.username.trim() || accountForm.emailAddress.trim(),
        signatureHtml: accountForm.signatureHtml.trim() || undefined,
        enabled: accountForm.enabled,
        syncEnabled: accountForm.syncEnabled,
      };
      if (accountForm.id) {
        await mailApi.updateAccount({
          id: accountForm.id,
          ...payload,
          password: accountForm.password || undefined,
        });
        return;
      }
      await mailApi.createAccount({
        ...payload,
        password: accountForm.password,
      });
    },
    onSuccess: () => {
      toast.success(accountForm.id ? '邮箱账号配置已更新' : '企业邮箱账号绑定成功');
      setAccountDialogOpen(false);
      invalidateAll();
    },
  });

  const deleteAccountMutation = useMutation({
    mutationFn: (id: string) => mailApi.deleteAccount(id),
    onSuccess: () => {
      toast.success('邮箱账号已删除');
      setDeleteTarget(null);
      invalidateAll();
    },
  });

  const handleApplyPreset = (preset: MailProviderPreset) => {
    setTestResult(null);
    setAccountForm((prev) => ({
      ...prev,
      presetId: preset.id,
      smtpHost: preset.smtpHost || prev.smtpHost,
      smtpPort: String(preset.smtpPort),
      smtpSsl: preset.smtpSsl,
      imapHost: preset.imapHost || prev.imapHost,
      imapPort: String(preset.imapPort),
      imapSsl: preset.imapSsl,
    }));
  };

  const openCreateAccount = () => {
    setTestResult(null);
    setAccountForm(DEFAULT_ACCOUNT_FORM);
    setAccountDialogOpen(true);
  };

  const openEditAccount = (acc: MailAccountItem) => {
    setTestResult(null);
    setAccountForm({
      id: acc.id,
      presetId: 'custom',
      displayName: acc.displayName,
      emailAddress: acc.emailAddress,
      smtpHost: acc.smtpHost,
      smtpPort: String(acc.smtpPort),
      smtpSsl: acc.smtpSsl,
      imapHost: acc.imapHost,
      imapPort: String(acc.imapPort),
      imapSsl: acc.imapSsl,
      username: acc.username,
      password: '',
      signatureHtml: acc.signatureHtml ?? '',
      enabled: acc.enabled,
      syncEnabled: acc.syncEnabled,
    });
    setAccountDialogOpen(true);
  };

  const handleSaveAccount = (e: React.FormEvent) => {
    e.preventDefault();
    if (!accountForm.displayName.trim() || !accountForm.emailAddress.trim()) {
      toast.error('请填写发件显示名称与邮箱地址');
      return;
    }
    if (!accountForm.smtpHost.trim() || !accountForm.imapHost.trim()) {
      toast.error('请填写完整的 SMTP 与 IMAP 服务器地址');
      return;
    }
    if (!accountForm.id && !accountForm.password) {
      toast.error('首次绑定必须输入邮箱密码或授权码');
      return;
    }
    saveAccountMutation.mutate();
  };

  const openComposeNew = () => {
    setReplyDraft({ to: '', subject: '' });
    setComposeOpen(true);
  };

  const openReply = (msg: MailMessageItem) => {
    const replyToAddress =
      msg.direction === 'INBOUND' ? msg.fromAddress : msg.toAddresses.split(',')[0] ?? '';
    const replySubject = msg.subject.toLowerCase().startsWith('re:')
      ? msg.subject
      : `Re: ${msg.subject}`;
    setReplyDraft({
      to: replyToAddress,
      subject: replySubject,
      inReplyTo: msg.rfcMessageId ?? undefined,
      customerId: msg.customerId ?? undefined,
      inquiryId: msg.inquiryId ?? undefined,
    });
    setComposeOpen(true);
  };

  const enabledAccounts = accounts.filter((a) => a.enabled);
  const defaultSyncAccountId =
    accountFilter !== 'ALL' ? accountFilter : enabledAccounts[0]?.id ?? '';
  const selectedPreset = MAIL_PROVIDER_PRESETS.find((p) => p.id === accountForm.presetId);

  return (
    <div className="space-y-4">
      <PageHeader
        title="企业邮箱"
        description="绑定销售个人企业邮箱（SMTP / IMAP），自动收取并按邮箱域名匹配客户档案，支持单封人工收发与回复"
        actions={
          <div className="flex flex-wrap items-center gap-2">
            {canQueryMessage && defaultSyncAccountId && (
              <Button
                variant="outline"
                disabled={syncMutation.isPending}
                onClick={() => syncMutation.mutate(defaultSyncAccountId)}
              >
                <RefreshCw
                  className={cn('h-4 w-4', syncMutation.isPending && 'animate-spin')}
                />
                立即同步收件
              </Button>
            )}
            {canManageAccount && (
              <Button variant="outline" onClick={openCreateAccount}>
                <Settings2 className="h-4 w-4" />
                绑定邮箱
              </Button>
            )}
            {canSendMessage && (
              <Button onClick={openComposeNew}>
                <Send className="h-4 w-4" />
                写邮件
              </Button>
            )}
          </div>
        }
      />

      <Tabs
        value={activeTab}
        onValueChange={(val) => {
          const next = val === 'accounts' ? 'accounts' : 'messages';
          setActiveTab(next);
          setSearchParams((prev) => {
            const p = new URLSearchParams(prev);
            p.set('tab', next);
            return p;
          });
        }}
        className="space-y-4"
      >
        <TabsList>
          {canQueryMessage && <TabsTrigger value="messages">业务邮件往来</TabsTrigger>}
          <TabsTrigger value="accounts">
            邮箱账号配置 ({accounts.length})
          </TabsTrigger>
        </TabsList>

        {canQueryMessage && (
          <TabsContent value="messages" className="space-y-4">
            <FilterBar
              keyword={keyword}
              onKeywordChange={(v) => {
                setKeyword(v);
                setPageNo(1);
              }}
              keywordPlaceholder="搜索主题、发件人或收件人邮箱..."
              onReset={() => {
                setKeyword('');
                setDirectionFilter('ALL');
                setAccountFilter('ALL');
                setPageNo(1);
              }}
            >
              <Select
                value={directionFilter}
                onValueChange={(v) => {
                  setDirectionFilter(v);
                  setPageNo(1);
                }}
              >
                <SelectTrigger className="h-8 w-32 text-xs">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ALL">全部方向</SelectItem>
                  <SelectItem value="INBOUND">收到来信</SelectItem>
                  <SelectItem value="OUTBOUND">发出邮件</SelectItem>
                </SelectContent>
              </Select>

              <Select
                value={accountFilter}
                onValueChange={(v) => {
                  setAccountFilter(v);
                  setPageNo(1);
                }}
              >
                <SelectTrigger className="h-8 w-48 text-xs">
                  <SelectValue placeholder="全部邮箱账号" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ALL">全部邮箱账号</SelectItem>
                  {accounts.map((acc) => (
                    <SelectItem key={acc.id} value={acc.id}>
                      {acc.emailAddress}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </FilterBar>

            <div className="grid grid-cols-1 gap-4 lg:grid-cols-[360px_minmax(0,1fr)]">
              <div className="flex flex-col rounded-xl border border-border bg-surface overflow-hidden">
                <ScrollArea className="h-[560px]">
                  {loadingMessages ? (
                    <div className="space-y-2 p-3">
                      {Array.from({ length: 6 }).map((_, i) => (
                        <Skeleton key={i} className="h-20 w-full rounded-xl" />
                      ))}
                    </div>
                  ) : (messagePage?.list.length ?? 0) === 0 ? (
                    <EmptyState
                      icon={<Mail className="h-5 w-5" />}
                      title="暂无往来邮件"
                      description="绑定邮箱后点击右上角「立即同步收件」，或点击「写邮件」向客户发信。"
                      className="border-none py-16"
                    />
                  ) : (
                    <div className="divide-y divide-border">
                      {messagePage!.list.map((item) => {
                        const active = item.id === selectedId;
                        const isInbound = item.direction === 'INBOUND';
                        return (
                          <button
                            key={item.id}
                            type="button"
                            onClick={() => {
                              setSelectedId(item.id);
                              void queryClient.invalidateQueries({
                                queryKey: ['mail', 'messages'],
                              });
                            }}
                            className={cn(
                              'w-full p-3.5 text-left transition-colors cursor-pointer',
                              active
                                ? 'bg-primary-soft/60'
                                : 'hover:bg-surface-subtle/60',
                            )}
                          >
                            <div className="flex items-center justify-between gap-2">
                              <div className="flex items-center gap-1.5 min-w-0">
                                <StatusBadge
                                  label={isInbound ? '收件' : '发件'}
                                  tone={isInbound ? 'info' : 'success'}
                                  withDot={false}
                                />
                                {!item.readFlag && (
                                  <span className="h-2 w-2 rounded-full bg-primary shrink-0" />
                                )}
                                {item.customerName && (
                                  <span className="truncate text-[11px] font-medium text-primary-text">
                                    {item.customerName}
                                  </span>
                                )}
                              </div>
                              <span className="text-[11px] tabular-nums text-foreground-subtle shrink-0">
                                {formatRelative(item.sentAt)}
                              </span>
                            </div>
                            <div className="mt-1.5 truncate text-sm font-medium text-foreground">
                              {item.subject}
                            </div>
                            <div className="mt-1 truncate text-xs text-foreground-muted">
                              {isInbound
                                ? item.fromName
                                  ? `${item.fromName} <${item.fromAddress}>`
                                  : item.fromAddress
                                : `至 ${item.toAddresses}`}
                            </div>
                          </button>
                        );
                      })}
                    </div>
                  )}
                </ScrollArea>

                {(messagePage?.total ?? 0) > 20 && (
                  <div className="flex items-center justify-between border-t border-border bg-surface-subtle/40 px-3 py-2 text-xs text-foreground-muted">
                    <span className="tabular-nums">共 {messagePage!.total} 封</span>
                    <div className="flex items-center gap-1">
                      <Button
                        variant="outline"
                        size="sm"
                        disabled={pageNo <= 1}
                        onClick={() => setPageNo((p) => p - 1)}
                      >
                        上一页
                      </Button>
                      <Button
                        variant="outline"
                        size="sm"
                        disabled={pageNo * 20 >= messagePage!.total}
                        onClick={() => setPageNo((p) => p + 1)}
                      >
                        下一页
                      </Button>
                    </div>
                  </div>
                )}
              </div>

              <div className="rounded-xl border border-border bg-surface p-5 min-h-[560px]">
                {!selectedId ? (
                  <EmptyState
                    icon={<Mail className="h-5 w-5" />}
                    title="请选择左侧邮件查看正文"
                    description="可安全查看邮件正文、跳转到关联客户档案，或直接回复邮件。"
                    className="border-none py-24"
                  />
                ) : loadingDetail || !selectedMessage ? (
                  <div className="space-y-4">
                    <Skeleton className="h-10 w-2/3" />
                    <Skeleton className="h-72 w-full rounded-xl" />
                  </div>
                ) : (
                  <MailMessageViewer
                    message={selectedMessage}
                    canReply={canSendMessage}
                    onReply={openReply}
                  />
                )}
              </div>
            </div>
          </TabsContent>
        )}

        <TabsContent value="accounts" className="space-y-4">
          <div className="rounded-xl border border-border bg-surface p-5 space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <h3 className="text-sm font-semibold text-foreground">
                  已绑定的企业邮箱账号
                </h3>
                <p className="text-xs text-foreground-muted mt-0.5">
                  凭据使用系统主密钥 CRM_SECRET_KEY 执行 AES-256-GCM 加密存储；启用自动同步后每 10 分钟增量拉取新来信。
                </p>
              </div>
              {canManageAccount && (
                <Button size="sm" onClick={openCreateAccount}>
                  <Plus className="h-3.5 w-3.5" />
                  新增邮箱配置
                </Button>
              )}
            </div>

            {loadingAccounts ? (
              <div className="space-y-3">
                <Skeleton className="h-24 w-full rounded-xl" />
                <Skeleton className="h-24 w-full rounded-xl" />
              </div>
            ) : accounts.length === 0 ? (
              <EmptyState
                icon={<Mail className="h-5 w-5" />}
                title="暂未绑定企业邮箱"
                description="点击右上角「新增邮箱配置」，选择阿里/腾讯/网易企业邮或自定义 IMAP/SMTP 即可开始同步。"
              />
            ) : (
              <div className="space-y-3">
                {accounts.map((acc) => (
                  <div
                    key={acc.id}
                    className="rounded-xl border border-border bg-surface-subtle/25 p-4 text-xs space-y-2"
                  >
                    <div className="flex flex-wrap items-start justify-between gap-3">
                      <div className="space-y-1">
                        <div className="flex flex-wrap items-center gap-2">
                          <span className="text-sm font-semibold text-foreground">
                            {acc.displayName}
                          </span>
                          <code className="font-mono text-xs text-primary-text">
                            {acc.emailAddress}
                          </code>
                          <StatusBadge
                            label={acc.enabled ? '已启用' : '已停用'}
                            tone={acc.enabled ? 'success' : 'default'}
                          />
                          {acc.enabled && (
                            <StatusBadge
                              label={acc.syncEnabled ? '自动收信同步' : '仅手动同步'}
                              tone={acc.syncEnabled ? 'info' : 'default'}
                              withDot={false}
                            />
                          )}
                        </div>
                        <div className="flex flex-wrap gap-x-4 gap-y-1 text-foreground-muted">
                          <span>
                            SMTP：{acc.smtpHost}:{acc.smtpPort}（{acc.smtpSsl ? 'SSL' : 'STARTTLS'}）
                          </span>
                          <span>
                            IMAP：{acc.imapHost}:{acc.imapPort}（{acc.imapSsl ? 'SSL' : '明文/STARTTLS'}）
                          </span>
                          <span>
                            上次同步：{acc.lastSyncTime ? formatDateTime(acc.lastSyncTime) : '尚未同步'}
                          </span>
                        </div>
                      </div>

                      <div className="flex flex-wrap items-center gap-1.5">
                        {canQueryMessage && acc.enabled && (
                          <Button
                            size="sm"
                            variant="outline"
                            disabled={syncMutation.isPending}
                            onClick={() => syncMutation.mutate(acc.id)}
                          >
                            <RefreshCw className="h-3 w-3" />
                            同步收件
                          </Button>
                        )}
                        {canManageAccount && (
                          <>
                            <Button
                              size="sm"
                              variant="outline"
                              onClick={() => openEditAccount(acc)}
                            >
                              <Pencil className="h-3 w-3" />
                              编辑
                            </Button>
                            <Button
                              size="sm"
                              variant="ghost"
                              className="text-danger hover:text-danger"
                              onClick={() => setDeleteTarget(acc)}
                            >
                              <Trash2 className="h-3 w-3" />
                              删除
                            </Button>
                          </>
                        )}
                      </div>
                    </div>

                    {acc.lastSyncError && (
                      <div className="flex items-center gap-1.5 rounded-lg border border-danger/30 bg-danger-soft px-3 py-1.5 text-danger">
                        <AlertCircle className="h-3.5 w-3.5 shrink-0" />
                        <span>最近同步报错：{acc.lastSyncError}</span>
                      </div>
                    )}
                  </div>
                ))}
              </div>
            )}
          </div>
        </TabsContent>
      </Tabs>

      {/* 新增/编辑邮箱账号配置弹窗 */}
      <Dialog open={accountDialogOpen} onOpenChange={setAccountDialogOpen}>
        <DialogContent className="max-w-2xl p-0">
          <DialogHeader>
            <DialogTitle>{accountForm.id ? '编辑企业邮箱配置' : '绑定企业邮箱账号'}</DialogTitle>
            <DialogDescription>
              密码或授权码保存后将以 AES-256-GCM 密文存储；系统仅支持人工单封收发与客户端邮箱同步。
            </DialogDescription>
          </DialogHeader>

          <ScrollArea className="max-h-[72vh]">
            <form onSubmit={handleSaveAccount} className="space-y-4 px-5 py-4">
              <div className="space-y-1.5">
                <Label>快速套用常见邮箱参数</Label>
                <div className="flex flex-wrap gap-1.5">
                  {MAIL_PROVIDER_PRESETS.map((preset) => (
                    <Button
                      key={preset.id}
                      type="button"
                      size="sm"
                      variant={accountForm.presetId === preset.id ? 'default' : 'outline'}
                      className="h-7 px-2.5 text-xs"
                      onClick={() => handleApplyPreset(preset)}
                    >
                      {preset.label}
                    </Button>
                  ))}
                </div>
                {selectedPreset && (
                  <p className="text-[11px] text-foreground-muted">{selectedPreset.tip}</p>
                )}
              </div>

              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <div className="space-y-1.5">
                  <Label htmlFor="acc-name">发件人显示名称 *</Label>
                  <Input
                    id="acc-name"
                    value={accountForm.displayName}
                    onChange={(e) =>
                      setAccountForm((p) => ({ ...p, displayName: e.target.value }))
                    }
                    placeholder="如 Alice Wang - Export Sales"
                    maxLength={100}
                  />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="acc-email">邮箱地址 *</Label>
                  <Input
                    id="acc-email"
                    value={accountForm.emailAddress}
                    onChange={(e) => {
                      const val = e.target.value;
                      setAccountForm((p) => ({
                        ...p,
                        emailAddress: val,
                        username: p.username === '' || p.username === p.emailAddress ? val : p.username,
                      }));
                    }}
                    placeholder="sales@yourcompany.com"
                    maxLength={255}
                  />
                </div>

                <div className="space-y-1.5">
                  <Label htmlFor="acc-user">登录用户名 *</Label>
                  <Input
                    id="acc-user"
                    value={accountForm.username}
                    onChange={(e) =>
                      setAccountForm((p) => ({ ...p, username: e.target.value }))
                    }
                    placeholder="通常与邮箱地址相同"
                    maxLength={255}
                  />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="acc-pass">
                    {accountForm.id ? '密码 / 授权码（留空保留原凭据）' : '密码 / 授权码 *'}
                  </Label>
                  <Input
                    id="acc-pass"
                    type="password"
                    value={accountForm.password}
                    onChange={(e) =>
                      setAccountForm((p) => ({ ...p, password: e.target.value }))
                    }
                    placeholder={
                      accountForm.id ? '不修改密码请留空' : '请填写邮箱密码或客户端授权码'
                    }
                  />
                </div>
              </div>

              <div className="grid grid-cols-1 gap-3 rounded-xl border border-border bg-surface-subtle/30 p-3 sm:grid-cols-2">
                <div className="space-y-2">
                  <div className="text-xs font-semibold text-foreground">发信服务（SMTP）</div>
                  <Input
                    value={accountForm.smtpHost}
                    onChange={(e) =>
                      setAccountForm((p) => ({ ...p, smtpHost: e.target.value }))
                    }
                    placeholder="smtp.qiye.aliyun.com"
                  />
                  <div className="flex items-center gap-3">
                    <Input
                      type="number"
                      className="w-24"
                      value={accountForm.smtpPort}
                      onChange={(e) =>
                        setAccountForm((p) => ({ ...p, smtpPort: e.target.value }))
                      }
                    />
                    <label className="flex items-center gap-2 text-xs text-foreground">
                      <Switch
                        checked={accountForm.smtpSsl}
                        onCheckedChange={(v) =>
                          setAccountForm((p) => ({ ...p, smtpSsl: v }))
                        }
                      />
                      启用 SSL/TLS
                    </label>
                  </div>
                </div>

                <div className="space-y-2">
                  <div className="text-xs font-semibold text-foreground">收信服务（IMAP）</div>
                  <Input
                    value={accountForm.imapHost}
                    onChange={(e) =>
                      setAccountForm((p) => ({ ...p, imapHost: e.target.value }))
                    }
                    placeholder="imap.qiye.aliyun.com"
                  />
                  <div className="flex items-center gap-3">
                    <Input
                      type="number"
                      className="w-24"
                      value={accountForm.imapPort}
                      onChange={(e) =>
                        setAccountForm((p) => ({ ...p, imapPort: e.target.value }))
                      }
                    />
                    <label className="flex items-center gap-2 text-xs text-foreground">
                      <Switch
                        checked={accountForm.imapSsl}
                        onCheckedChange={(v) =>
                          setAccountForm((p) => ({ ...p, imapSsl: v }))
                        }
                      />
                      启用 SSL/TLS
                    </label>
                  </div>
                </div>
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="acc-sig">发件签名档（选填，支持基础 HTML）</Label>
                <Textarea
                  id="acc-sig"
                  rows={3}
                  value={accountForm.signatureHtml}
                  onChange={(e) =>
                    setAccountForm((p) => ({ ...p, signatureHtml: e.target.value }))
                  }
                  placeholder="如：<p>Best Regards,<br/>Alice Wang | Export Dept.</p>"
                />
              </div>

              <div className="flex flex-wrap items-center gap-6">
                <label className="flex items-center gap-2 text-xs text-foreground">
                  <Switch
                    checked={accountForm.enabled}
                    onCheckedChange={(v) =>
                      setAccountForm((p) => ({ ...p, enabled: v }))
                    }
                  />
                  启用该邮箱账号
                </label>
                <label className="flex items-center gap-2 text-xs text-foreground">
                  <Switch
                    checked={accountForm.syncEnabled}
                    onCheckedChange={(v) =>
                      setAccountForm((p) => ({ ...p, syncEnabled: v }))
                    }
                  />
                  参与后台定时收件同步
                </label>
              </div>

              {testResult && (
                <div
                  className={cn(
                    'flex items-center gap-2 rounded-lg border px-3 py-2 text-xs',
                    testResult.smtpOk && testResult.imapOk
                      ? 'border-success/40 bg-success-soft text-success'
                      : 'border-danger/40 bg-danger-soft text-danger',
                  )}
                >
                  {testResult.smtpOk && testResult.imapOk ? (
                    <CheckCircle2 className="h-4 w-4 shrink-0" />
                  ) : (
                    <AlertCircle className="h-4 w-4 shrink-0" />
                  )}
                  <span>{testResult.message}</span>
                </div>
              )}

              <DialogFooter className="pt-2 flex flex-wrap items-center justify-between gap-2">
                <Button
                  type="button"
                  variant="outline"
                  disabled={testMutation.isPending}
                  onClick={() => testMutation.mutate()}
                >
                  <PlugZap className="h-3.5 w-3.5" />
                  {testMutation.isPending ? '正在测试...' : '测试连接'}
                </Button>
                <div className="flex items-center gap-2">
                  <Button
                    type="button"
                    variant="outline"
                    onClick={() => setAccountDialogOpen(false)}
                  >
                    取消
                  </Button>
                  <Button type="submit" disabled={saveAccountMutation.isPending}>
                    保存配置
                  </Button>
                </div>
              </DialogFooter>
            </form>
          </ScrollArea>
        </DialogContent>
      </Dialog>

      <MailComposeDialog
        open={composeOpen}
        onOpenChange={setComposeOpen}
        initialTo={replyDraft.to}
        initialSubject={replyDraft.subject}
        initialInReplyTo={replyDraft.inReplyTo}
        customerId={replyDraft.customerId}
        inquiryId={replyDraft.inquiryId}
        onSuccess={(sent) => setSelectedId(sent.id)}
      />

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(isOpen) => {
          if (!isOpen) setDeleteTarget(null);
        }}
        title="确认删除邮箱账号配置"
        description={`确定删除绑定的邮箱账号「${deleteTarget?.emailAddress ?? ''}」吗？删除后将停止该邮箱收信同步。`}
        confirmLabel="确认删除"
        destructive
        loading={deleteAccountMutation.isPending}
        onConfirm={() => {
          if (deleteTarget) deleteAccountMutation.mutate(deleteTarget.id);
        }}
      />
    </div>
  );
}
