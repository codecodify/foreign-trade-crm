import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  ArrowLeftRight,
  Briefcase,
  ClipboardCheck,
  FileSpreadsheet,
  Globe,
  Lock,
  Mail,
  Pencil,
  Plus,
  Send,
  Trash2,
  Unlock,
  UserPlus,
  Waves,
} from 'lucide-react';
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { ConfirmDialog } from '@/components/common/ConfirmDialog';
import { DetailDrawer } from '@/components/common/DetailDrawer';
import { EmptyState } from '@/components/common/EmptyState';
import { MaskedValue } from '@/components/common/MaskedValue';
import { StatusBadge, type StatusTone } from '@/components/common/StatusBadge';
import { UserSelect } from '@/components/common/UserSelect';
import { Button } from '@/components/ui/button';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Skeleton } from '@/components/ui/skeleton';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { useSimpleUserList } from '@/core/api/lookups';
import { useAuthStore } from '@/core/auth/auth-store';
import { hasPermission } from '@/core/auth/permission';
import { extensionRegistry } from '@/core/extensions/registry';
import { formatDateTime, formatRelative, getCountryLabel } from '@/core/utils/format';
import { FollowUpTimelinePanel } from '@/modules/activity/FollowUpTimelinePanel';
import { activityApi } from '@/modules/activity/api';
import { BizAttachmentPanel } from '@/modules/infra/BizAttachmentPanel';
import { MailComposeDialog } from '@/modules/mail/MailComposeDialog';
import { MailMessageViewer } from '@/modules/mail/MailMessageViewer';
import { mailApi, type MailMessageItem } from '@/modules/mail/mailApi';
import { customerApi } from './api';
import { ContactPanel } from './ContactPanel';
import { CUSTOMER_STAGES, OWNER_ACTION_LABELS, type CustomerItem } from './types';

const STAGE_LABEL_MAP = new Map(CUSTOMER_STAGES.map((s) => [s.value, s.label]));

interface Customer360DrawerProps {
  customerId: string | null;
  onClose: () => void;
  onEditCustomer?: (customer: CustomerItem) => void;
  onTransferCustomer?: (customer: CustomerItem) => void;
}

export function Customer360Drawer({
  customerId,
  onClose,
  onEditCustomer,
  onTransferCustomer,
}: Customer360DrawerProps) {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const perms = useAuthStore((s) => s.userInfo?.permissions);

  const canUpdate = hasPermission(perms, 'customer:customer:update');
  const canLock = hasPermission(perms, 'customer:customer:lock');
  const canPutBack = hasPermission(perms, 'customer:pool:put-back');
  const canTransfer = hasPermission(perms, 'customer:customer:transfer');
  const canQueryTask = hasPermission(perms, 'activity:task:query');
  const canCompleteTask = hasPermission(perms, 'activity:task:update');
  const canQueryOpportunity = hasPermission(perms, 'opportunity:opportunity:query');
  const canQueryQuotation = hasPermission(perms, 'quotation:quotation:query');
  const canQueryOrder = hasPermission(perms, 'order:order:query');
  const canQueryMail = hasPermission(perms, 'mail:message:query');
  const canSendMail = hasPermission(perms, 'mail:message:send');

  const [putBackOpen, setPutBackOpen] = useState(false);
  const [mailComposeOpen, setMailComposeOpen] = useState(false);
  const [mailDraft, setMailDraft] = useState<{
    to: string;
    subject: string;
    inReplyTo?: string;
    contactId?: string;
  }>({ to: '', subject: '' });
  const [selectedMail, setSelectedMail] = useState<MailMessageItem | null>(null);
  const [newTeamUserId, setNewTeamUserId] = useState<string | null>(null);
  const [newTeamLevel, setNewTeamLevel] = useState<number>(20);

  const { data: simpleUsers = [] } = useSimpleUserList(Boolean(customerId));
  const userMap = new Map(simpleUsers.map((u) => [u.id, u.nickname]));

  const { data: customer, isLoading } = useQuery({
    queryKey: ['customer', 'detail', customerId],
    queryFn: () => customerApi.getCustomer(customerId!),
    enabled: Boolean(customerId),
  });

  const { data: teamMembers = [] } = useQuery({
    queryKey: ['customer', 'team', customerId],
    queryFn: () => customerApi.listTeamMembers(customerId!),
    enabled: Boolean(customerId),
  });

  const { data: ownerRecords = [] } = useQuery({
    queryKey: ['customer', 'owner-records', customerId],
    queryFn: () => customerApi.listOwnerRecords(customerId!),
    enabled: Boolean(customerId),
  });

  const { data: tasksPage } = useQuery({
    queryKey: ['customer', 'tasks', customerId],
    queryFn: () =>
      activityApi.pageTasks({
        customerId: customerId!,
        pageNo: 1,
        pageSize: 20,
      }),
    enabled: Boolean(customerId) && canQueryTask,
  });

  const { data: customerMails = [] } = useQuery({
    queryKey: ['mail', 'by-customer', customerId],
    queryFn: () => mailApi.listMessagesByCustomer(customerId!),
    enabled: Boolean(customerId) && canQueryMail,
  });

  const invalidateCustomerAll = () => {
    void queryClient.invalidateQueries({ queryKey: ['customer'] });
    void queryClient.invalidateQueries({ queryKey: ['workspace'] });
    void queryClient.invalidateQueries({ queryKey: ['activity', 'reminder'] });
  };

  const toggleLockMutation = useMutation({
    mutationFn: (locked: boolean) =>
      locked
        ? customerApi.unlockCustomer(customerId!)
        : customerApi.lockCustomer(customerId!),
    onSuccess: (_, wasLocked) => {
      toast.success(wasLocked ? '客户已解锁' : '客户已锁定，免受自动回收');
      invalidateCustomerAll();
    },
  });

  const putBackMutation = useMutation({
    mutationFn: (reason: string) =>
      customerApi.putBackToPool({
        customerId: customerId!,
        reason: reason || undefined,
      }),
    onSuccess: () => {
      toast.success('客户已退回公海');
      setPutBackOpen(false);
      invalidateCustomerAll();
      onClose();
    },
  });

  const addTeamMutation = useMutation({
    mutationFn: () =>
      customerApi.addTeamMember({
        customerId: customerId!,
        userId: newTeamUserId!,
        permissionLevel: newTeamLevel,
      }),
    onSuccess: () => {
      toast.success('协作成员已添加');
      setNewTeamUserId(null);
      void queryClient.invalidateQueries({ queryKey: ['customer', 'team', customerId] });
    },
  });

  const removeTeamMutation = useMutation({
    mutationFn: (userId: string) => customerApi.removeTeamMember(customerId!, userId),
    onSuccess: () => {
      toast.success('协作成员已移除');
      void queryClient.invalidateQueries({ queryKey: ['customer', 'team', customerId] });
    },
  });

  const completeTaskMutation = useMutation({
    mutationFn: (taskId: string) => activityApi.completeTask(taskId),
    onSuccess: () => {
      toast.success('待办已完成');
      void queryClient.invalidateQueries({ queryKey: ['customer', 'tasks', customerId] });
      void queryClient.invalidateQueries({ queryKey: ['activity'] });
    },
  });

  const extensionTabs = extensionRegistry
    .getCustomerDetailTabs()
    .filter((tab) => hasPermission(perms, tab.permission));

  const isInPool = customer ? customer.ownerUserId === null : false;
  const isReadOnlyRecord =
    isInPool || customer?.myPermissionLevel === 20;

  return (
    <>
      <DetailDrawer
        open={Boolean(customerId)}
        onOpenChange={(open) => !open && onClose()}
        title={customer?.name ?? '客户 360° 档案'}
        subtitle={
          customer
            ? `${getCountryLabel(customer.countryCode)}${customer.domain ? ` · ${customer.domain}` : ''} · 负责人：${customer.ownerUserId ? userMap.get(customer.ownerUserId) ?? `#${customer.ownerUserId}` : '公海'}`
            : undefined
        }
        badges={
          customer && (
            <>
              <StatusBadge label={`${customer.level} 级`} tone="primary" withDot={false} />
              <StatusBadge
                label={STAGE_LABEL_MAP.get(customer.stage as never) ?? customer.stage}
                tone="info"
                withDot={false}
              />
              {customer.dealStatus && <StatusBadge label="已成交" tone="success" />}
              {customer.lockStatus && (
                <StatusBadge
                  label={
                    <span className="inline-flex items-center gap-1">
                      <Lock className="h-3 w-3" /> 已锁定
                    </span>
                  }
                  tone="warning"
                  withDot={false}
                />
              )}
            </>
          )
        }
        actions={
          customer && !isInPool && (
            <>
              {canUpdate && !isReadOnlyRecord && onEditCustomer && (
                <Button
                  size="sm"
                  variant="outline"
                  onClick={() => onEditCustomer(customer)}
                >
                  <Pencil className="h-3.5 w-3.5" />
                  编辑
                </Button>
              )}
              {canLock && !isReadOnlyRecord && (
                <Button
                  size="sm"
                  variant="outline"
                  disabled={toggleLockMutation.isPending}
                  onClick={() => toggleLockMutation.mutate(customer.lockStatus)}
                >
                  {customer.lockStatus ? (
                    <>
                      <Unlock className="h-3.5 w-3.5" /> 解锁
                    </>
                  ) : (
                    <>
                      <Lock className="h-3.5 w-3.5" /> 锁定
                    </>
                  )}
                </Button>
              )}
              {canTransfer && onTransferCustomer && (
                <Button
                  size="sm"
                  variant="outline"
                  onClick={() => onTransferCustomer(customer)}
                >
                  <ArrowLeftRight className="h-3.5 w-3.5" />
                  转移
                </Button>
              )}
              {canPutBack && !customer.lockStatus && !isReadOnlyRecord && (
                <Button
                  size="sm"
                  variant="softDanger"
                  onClick={() => setPutBackOpen(true)}
                >
                  <Waves className="h-3.5 w-3.5" />
                  退回公海
                </Button>
              )}
            </>
          )
        }
      >
        {isLoading || !customer ? (
          <div className="space-y-4">
            <Skeleton className="h-10 w-full rounded-lg" />
            <Skeleton className="h-44 w-full rounded-xl" />
          </div>
        ) : (
          <Tabs defaultValue="overview" className="space-y-4">
            <TabsList className="flex-wrap h-auto">
              <TabsTrigger value="overview">概览资料</TabsTrigger>
              <TabsTrigger value="contacts">联系人</TabsTrigger>
              <TabsTrigger value="follow-ups">跟进记录</TabsTrigger>
              {canQueryTask && <TabsTrigger value="tasks">关联待办</TabsTrigger>}
              {canQueryMail && (
                <TabsTrigger value="mails">
                  往来邮件{customerMails.length > 0 ? ` (${customerMails.length})` : ''}
                </TabsTrigger>
              )}
              <TabsTrigger value="attachments">业务附件</TabsTrigger>
              <TabsTrigger value="team">协作与归属</TabsTrigger>
              {extensionTabs.map((tab) => (
                <TabsTrigger key={tab.id} value={tab.id}>
                  {tab.label}
                </TabsTrigger>
              ))}
            </TabsList>

            <TabsContent value="overview" className="space-y-4">
              <div className="grid grid-cols-2 gap-3 rounded-xl border border-border bg-surface-subtle/40 p-4 text-xs sm:grid-cols-3">
                <div>
                  <div className="text-foreground-subtle">公司网址</div>
                  <div className="mt-1 font-medium text-foreground flex items-center gap-1 truncate">
                    <Globe className="h-3.5 w-3.5 text-foreground-subtle shrink-0" />
                    {customer.website || '—'}
                  </div>
                </div>
                <div>
                  <div className="text-foreground-subtle">客户来源</div>
                  <div className="mt-1 font-medium text-foreground">
                    {customer.source || '—'}
                  </div>
                </div>
                <div>
                  <div className="text-foreground-subtle">归属 / 领取时间</div>
                  <div className="mt-1 font-medium tabular-nums text-foreground">
                    {formatDateTime(customer.ownerTime)}
                  </div>
                </div>
                <div>
                  <div className="text-foreground-subtle">最近跟进时间</div>
                  <div className="mt-1 font-medium tabular-nums text-foreground">
                    {customer.contactLastTime
                      ? `${formatDateTime(customer.contactLastTime)} (${formatRelative(customer.contactLastTime)})`
                      : '从未跟进'}
                  </div>
                </div>
                <div>
                  <div className="text-foreground-subtle">计划下次联系</div>
                  <div className="mt-1 font-medium tabular-nums text-foreground">
                    {formatDateTime(customer.contactNextTime)}
                  </div>
                </div>
                <div>
                  <div className="text-foreground-subtle">建档时间</div>
                  <div className="mt-1 font-medium tabular-nums text-foreground">
                    {formatDateTime(customer.createTime)}
                  </div>
                </div>
              </div>

              {customer.tags && (
                <div className="space-y-1.5">
                  <div className="text-xs font-medium text-foreground-muted">客户标签</div>
                  <div className="flex flex-wrap gap-1.5">
                    {customer.tags
                      .split(',')
                      .map((t) => t.trim())
                      .filter(Boolean)
                      .map((tag) => (
                        <StatusBadge key={tag} label={tag} tone="default" withDot={false} />
                      ))}
                  </div>
                </div>
              )}

              {customer.primaryContact && (
                <div className="rounded-xl border border-border p-4 space-y-2">
                  <div className="text-xs font-semibold text-foreground">首位主联系人</div>
                  <div className="grid grid-cols-2 gap-3 text-xs sm:grid-cols-4">
                    <div>
                      <div className="text-foreground-subtle">姓名 / 职位</div>
                      <div className="mt-0.5 font-medium text-foreground">
                        {customer.primaryContact.name}
                        {customer.primaryContact.title
                          ? `（${customer.primaryContact.title}）`
                          : ''}
                      </div>
                    </div>
                    <div>
                      <div className="text-foreground-subtle">邮箱</div>
                      <div className="mt-0.5">
                        <MaskedValue value={customer.primaryContact.email} />
                      </div>
                    </div>
                    <div>
                      <div className="text-foreground-subtle">电话</div>
                      <div className="mt-0.5">
                        <MaskedValue value={customer.primaryContact.mobile} />
                      </div>
                    </div>
                    <div>
                      <div className="text-foreground-subtle">WhatsApp</div>
                      <div className="mt-0.5">
                        <MaskedValue value={customer.primaryContact.whatsapp} />
                      </div>
                    </div>
                  </div>
                </div>
              )}

              <div className="rounded-xl border border-border p-4 space-y-1.5">
                <div className="text-xs font-semibold text-foreground">客户备注</div>
                <p className="text-xs leading-relaxed text-foreground-muted whitespace-pre-wrap">
                  {customer.remark || '暂无备注'}
                </p>
              </div>

              {(canQueryOpportunity || canQueryQuotation || canQueryOrder) && (
                <div className="rounded-xl border border-border p-4 space-y-2.5">
                  <div className="text-xs font-semibold text-foreground">关联业务单据</div>
                  <div className="flex flex-wrap gap-2">
                    {canQueryOpportunity && (
                      <Button
                        size="sm"
                        variant="outline"
                        className="h-8 text-xs"
                        onClick={() => {
                          onClose();
                          navigate(`/opportunity?customerId=${encodeURIComponent(customer.id)}`);
                        }}
                      >
                        <Briefcase className="h-3.5 w-3.5" />
                        查看商机
                      </Button>
                    )}
                    {canQueryQuotation && (
                      <Button
                        size="sm"
                        variant="outline"
                        className="h-8 text-xs"
                        onClick={() => {
                          onClose();
                          navigate(`/quotation?customerId=${encodeURIComponent(customer.id)}`);
                        }}
                      >
                        <FileSpreadsheet className="h-3.5 w-3.5" />
                        查看报价单
                      </Button>
                    )}
                    {canQueryOrder && (
                      <Button
                        size="sm"
                        variant="outline"
                        className="h-8 text-xs"
                        onClick={() => {
                          onClose();
                          navigate(`/order?customerId=${encodeURIComponent(customer.id)}`);
                        }}
                      >
                        <ClipboardCheck className="h-3.5 w-3.5" />
                        查看订单
                      </Button>
                    )}
                  </div>
                </div>
              )}
            </TabsContent>

            <TabsContent value="contacts">
              <ContactPanel customerId={customer.id} readOnly={isReadOnlyRecord} />
            </TabsContent>

            <TabsContent value="follow-ups">
              <FollowUpTimelinePanel
                customerId={customer.id}
                customerName={customer.name}
                readOnly={isReadOnlyRecord}
              />
            </TabsContent>

            {canQueryTask && (
              <TabsContent value="tasks" className="space-y-3">
                {(tasksPage?.list.length ?? 0) === 0 ? (
                  <EmptyState
                    title="暂无关联待办"
                    description="可在「写跟进」或「待办任务」页面为该客户创建跟进提醒。"
                  />
                ) : (
                  <div className="space-y-2">
                    {tasksPage!.list.map((t) => {
                      const statusTone: StatusTone =
                        t.status === 1 ? 'success' : t.status === 2 ? 'default' : 'warning';
                      return (
                        <div
                          key={t.id}
                          className="flex items-center justify-between gap-3 rounded-xl border border-border p-3 text-xs"
                        >
                          <div className="space-y-1 min-w-0">
                            <div className="flex items-center gap-2">
                              <StatusBadge
                                label={
                                  t.status === 0 ? '待处理' : t.status === 1 ? '已完成' : '已取消'
                                }
                                tone={statusTone}
                              />
                              <span className="font-medium text-foreground truncate">
                                {t.title}
                              </span>
                            </div>
                            <div className="text-foreground-muted tabular-nums">
                              截止：{formatDateTime(t.dueTime)} · 执行人：
                              {t.assigneeUserName || `#${t.assigneeUserId}`}
                            </div>
                          </div>
                          {canCompleteTask && t.status === 0 && (
                            <Button
                              size="sm"
                              variant="outline"
                              onClick={() => completeTaskMutation.mutate(t.id)}
                            >
                              完成
                            </Button>
                          )}
                        </div>
                      );
                    })}
                  </div>
                )}
              </TabsContent>
            )}

            <TabsContent value="team" className="space-y-6">
              {/* 协作成员 */}
              <div className="space-y-3">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <h4 className="text-sm font-semibold text-foreground">
                    团队协作成员（共享跟进）
                  </h4>
                  {canUpdate && !isReadOnlyRecord && (
                    <div className="flex flex-wrap items-center gap-2">
                      <div className="w-44">
                        <UserSelect
                          value={newTeamUserId}
                          onChange={setNewTeamUserId}
                          placeholder="添加协作员工"
                          excludeUserIds={teamMembers.map((m) => m.userId)}
                          className="h-8 text-xs"
                        />
                      </div>
                      <Select
                        value={String(newTeamLevel)}
                        onValueChange={(v) => setNewTeamLevel(Number(v))}
                      >
                        <SelectTrigger className="h-8 w-24 text-xs">
                          <SelectValue />
                        </SelectTrigger>
                        <SelectContent>
                          <SelectItem value="10">读写</SelectItem>
                          <SelectItem value="20">只读</SelectItem>
                        </SelectContent>
                      </Select>
                      <Button
                        size="sm"
                        disabled={!newTeamUserId || addTeamMutation.isPending}
                        onClick={() => addTeamMutation.mutate()}
                      >
                        <UserPlus className="h-3.5 w-3.5" />
                        添加
                      </Button>
                    </div>
                  )}
                </div>

                <div className="space-y-2">
                  {teamMembers.map((m) => (
                    <div
                      key={m.userId}
                      className="flex items-center justify-between rounded-xl border border-border px-3.5 py-2.5 text-xs"
                    >
                      <div className="flex items-center gap-2">
                        <span className="font-medium text-foreground">{m.nickname}</span>
                        <span className="font-mono text-foreground-subtle">@{m.username}</span>
                        {m.deptName && (
                          <span className="text-foreground-muted">· {m.deptName}</span>
                        )}
                      </div>
                      <div className="flex items-center gap-2">
                        <StatusBadge
                          label={
                            m.owner
                              ? '负责人'
                              : m.permissionLevel === 10
                                ? '读写协作'
                                : '只读协作'
                          }
                          tone={m.owner ? 'primary' : m.permissionLevel === 10 ? 'info' : 'default'}
                        />
                        {canUpdate && !isReadOnlyRecord && !m.owner && (
                          <Button
                            variant="ghost"
                            size="iconSm"
                            className="text-danger hover:text-danger"
                            onClick={() => removeTeamMutation.mutate(m.userId)}
                          >
                            <Trash2 className="h-3.5 w-3.5" />
                          </Button>
                        )}
                      </div>
                    </div>
                  ))}
                </div>
              </div>

              {/* 归属流水 */}
              <div className="space-y-3">
                <h4 className="text-sm font-semibold text-foreground">
                  归属变更流水（含公海回收与领取）
                </h4>
                {ownerRecords.length === 0 ? (
                  <p className="text-xs text-foreground-subtle">暂无归属变更记录</p>
                ) : (
                  <div className="space-y-2">
                    {ownerRecords.map((rec) => (
                      <div
                        key={rec.id}
                        className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-border bg-surface-subtle/30 px-3.5 py-2.5 text-xs"
                      >
                        <div className="space-y-0.5">
                          <div className="flex flex-wrap items-center gap-2">
                            <StatusBadge
                              label={OWNER_ACTION_LABELS[rec.actionType] ?? `动作 #${rec.actionType}`}
                              tone="default"
                              withDot={false}
                            />
                            <span className="text-foreground">
                              {rec.fromUserName || '公海'} → {rec.toUserName || '公海'}
                            </span>
                          </div>
                          <div className="text-foreground-muted">
                            操作人：{rec.operatorUserName || '系统任务'}
                            {rec.reason ? ` · 原因：${rec.reason}` : ''}
                          </div>
                        </div>
                        <span className="tabular-nums text-foreground-subtle">
                          {formatDateTime(rec.createTime)}
                        </span>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            </TabsContent>

            {extensionTabs.map((tab) => (
              <TabsContent key={tab.id} value={tab.id}>
                {tab.render({ customerId: customer.id, readOnly: isReadOnlyRecord })}
              </TabsContent>
            ))}

            {canQueryMail && (
              <TabsContent value="mails" className="space-y-4">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="text-xs text-foreground-muted">
                    自动匹配当前客户及联系人邮箱域名的往来邮件（按时间倒序）
                  </div>
                  {canSendMail && !isReadOnlyRecord && (
                    <Button
                      size="sm"
                      onClick={() => {
                        setMailDraft({
                          to: customer.primaryContact?.email ?? '',
                          subject: '',
                          contactId: customer.primaryContact?.id,
                        });
                        setMailComposeOpen(true);
                      }}
                    >
                      <Send className="h-3.5 w-3.5" />
                      写邮件给客户
                    </Button>
                  )}
                </div>

                {customerMails.length === 0 ? (
                  <EmptyState
                    icon={<Mail className="h-5 w-5" />}
                    title="暂无往来邮件记录"
                    description="同步邮箱来信或点击「写邮件给客户」发送邮件后，往来记录会自动显示在这里。"
                  />
                ) : (
                  <div className="space-y-3">
                    {selectedMail && selectedMail.customerId === customer.id && (
                      <div className="rounded-xl border border-primary/30 bg-surface p-4">
                        <MailMessageViewer
                          message={selectedMail}
                          compact
                          canReply={canSendMail && !isReadOnlyRecord}
                          onReply={(msg) => {
                            const to =
                              msg.direction === 'INBOUND'
                                ? msg.fromAddress
                                : msg.toAddresses.split(',')[0] ?? '';
                            const sub = msg.subject.toLowerCase().startsWith('re:')
                              ? msg.subject
                              : `Re: ${msg.subject}`;
                            setMailDraft({
                              to,
                              subject: sub,
                              inReplyTo: msg.rfcMessageId ?? undefined,
                              contactId: msg.contactId ?? undefined,
                            });
                            setMailComposeOpen(true);
                          }}
                        />
                      </div>
                    )}

                    <div className="space-y-2">
                      {customerMails.map((mail) => {
                        const isInbound = mail.direction === 'INBOUND';
                        const selected = selectedMail?.id === mail.id;
                        return (
                          <button
                            key={mail.id}
                            type="button"
                            onClick={() => setSelectedMail(selected ? null : mail)}
                            className={`w-full rounded-xl border px-3.5 py-2.5 text-left text-xs transition-colors cursor-pointer ${
                              selected
                                ? 'border-primary bg-primary-soft/40'
                                : 'border-border hover:bg-surface-subtle/50'
                            }`}
                          >
                            <div className="flex flex-wrap items-center justify-between gap-2">
                              <div className="flex items-center gap-2 min-w-0">
                                <StatusBadge
                                  label={isInbound ? '收到' : '发出'}
                                  tone={isInbound ? 'info' : 'success'}
                                  withDot={false}
                                />
                                <span className="font-medium text-foreground truncate">
                                  {mail.subject}
                                </span>
                              </div>
                              <span className="tabular-nums text-foreground-subtle shrink-0">
                                {formatDateTime(mail.sentAt)}
                              </span>
                            </div>
                            <div className="mt-1 truncate text-foreground-muted">
                              {isInbound
                                ? `发件人：${mail.fromName ? `${mail.fromName} <${mail.fromAddress}>` : mail.fromAddress}`
                                : `收件人：${mail.toAddresses}`}
                            </div>
                          </button>
                        );
                      })}
                    </div>
                  </div>
                )}
              </TabsContent>
            )}

            <TabsContent value="attachments">
              <BizAttachmentPanel
                bizType="customer"
                bizId={customer.id}
                canUpload={canUpdate && !isReadOnlyRecord}
                canDelete={canUpdate && !isReadOnlyRecord}
              />
            </TabsContent>
          </Tabs>
        )}
      </DetailDrawer>

      <ConfirmDialog
        open={putBackOpen}
        onOpenChange={setPutBackOpen}
        title="退回客户到公海"
        description={`确定将「${customer?.name}」退回公海吗？退回后您在冷却期内将无法自行领回该客户。`}
        confirmLabel="确认退回"
        destructive
        withReason
        reasonLabel="退回原因"
        loading={putBackMutation.isPending}
        onConfirm={(reason) => putBackMutation.mutate(reason)}
      />

      {customer && (
        <MailComposeDialog
          open={mailComposeOpen}
          onOpenChange={setMailComposeOpen}
          initialTo={mailDraft.to}
          initialSubject={mailDraft.subject}
          initialInReplyTo={mailDraft.inReplyTo}
          customerId={customer.id}
          contactId={mailDraft.contactId}
          onSuccess={(sent) => {
            setSelectedMail(sent);
            invalidateCustomerAll();
          }}
        />
      )}
    </>
  );
}

export { Plus };
