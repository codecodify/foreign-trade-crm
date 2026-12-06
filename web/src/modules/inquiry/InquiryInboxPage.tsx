import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  ArrowRight,
  Ban,
  Building2,
  CheckCircle2,
  Clock,
  Globe,
  HandHelping,
  Inbox,
  Link2,
  Mail,
  Plus,
  RotateCcw,
  Sparkles,
  Tag,
  Trash2,
  Unlink,
  UserCheck,
  Webhook,
} from 'lucide-react';
import { useEffect, useState } from 'react';
import { Controller, useForm } from 'react-hook-form';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { toast } from 'sonner';
import { z } from 'zod';
import { ConfirmDialog } from '@/components/common/ConfirmDialog';
import { EmptyState } from '@/components/common/EmptyState';
import { FilterBar } from '@/components/common/FilterBar';
import { PageHeader } from '@/components/common/PageHeader';
import { StatusBadge, type StatusTone } from '@/components/common/StatusBadge';
import { TreeSelect } from '@/components/common/TreeSelect';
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
import { ScrollArea } from '@/components/ui/scroll-area';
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
import { extensionRegistry } from '@/core/extensions/registry';
import {
  COMMON_COUNTRIES,
  formatDateTime,
  formatRelative,
  getCountryLabel,
} from '@/core/utils/format';
import { cn } from '@/lib/utils';
import { customerApi } from '@/modules/customer/api';
import { BizAttachmentPanel } from '@/modules/infra/BizAttachmentPanel';
import { MailComposeDialog } from '@/modules/mail/MailComposeDialog';
import { MailMessageViewer } from '@/modules/mail/MailMessageViewer';
import { mailApi, type MailMessageItem } from '@/modules/mail/mailApi';
import { productApi } from '@/modules/product/api';
import { WebhookChannelDialog } from './WebhookChannelDialog';
import { inquiryApi } from './api';
import {
  INQUIRY_GRADES,
  INQUIRY_SOURCES,
  INQUIRY_STATUS_LABELS,
  type InquiryItem,
} from './types';

const SOURCE_MAP = new Map(INQUIRY_SOURCES.map((s) => [s.value, s.label]));

const GRADE_TONE: Record<string, StatusTone> = {
  A: 'primary',
  B: 'info',
  C: 'default',
  SPAM: 'danger',
};

const STATUS_TONE: Record<number, StatusTone> = {
  1: 'default',
  2: 'warning',
  3: 'info',
  4: 'primary',
  5: 'success',
  6: 'danger',
};

const createSchema = z.object({
  source: z.string().min(1),
  subject: z.string().trim().min(1, '请输入询盘主题').max(255),
  content: z.string().trim().min(1, '请输入询盘正文').max(4000),
  companyName: z.string().max(255).optional().or(z.literal('')),
  contactName: z.string().max(128).optional().or(z.literal('')),
  email: z.string().max(255).optional().or(z.literal('')),
  mobile: z.string().max(64).optional().or(z.literal('')),
  whatsapp: z.string().max(64).optional().or(z.literal('')),
  website: z.string().max(255).optional().or(z.literal('')),
  countryCode: z.string().max(16).optional().or(z.literal('')),
  productId: z.string().nullable(),
  productCategoryId: z.string().nullable(),
  expectedQuantity: z.string().optional().or(z.literal('')),
  ownerUserId: z.string().nullable(),
});

type CreateFormValues = z.infer<typeof createSchema>;

function getSlaBadge(item: InquiryItem): { label: string; tone: StatusTone } | null {
  if (item.status !== 3 || !item.slaDeadlineTime || item.firstReplyAt) {
    return null;
  }
  const diffMs = new Date(item.slaDeadlineTime).getTime() - Date.now();
  const hours = diffMs / 3_600_000;
  if (hours <= 0) {
    return { label: '首响已超时', tone: 'danger' };
  }
  if (hours <= 4) {
    return { label: `SLA 剩 ${Math.max(1, Math.ceil(hours))}h`, tone: 'warning' };
  }
  return { label: `SLA 剩 ${Math.floor(hours)}h`, tone: 'info' };
}

export function InquiryInboxPage() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [searchParams, setSearchParams] = useSearchParams();
  const perms = useAuthStore((s) => s.userInfo?.permissions);

  const canCreate = hasPermission(perms, 'inquiry:inquiry:create');
  const canClassify = hasPermission(perms, 'inquiry:inquiry:classify');
  const canAssign = hasPermission(perms, 'inquiry:inquiry:assign');
  const canClaim = hasPermission(perms, 'inquiry:inquiry:claim');
  const canReply = hasPermission(perms, 'inquiry:inquiry:reply');
  const canConvert = hasPermission(perms, 'inquiry:inquiry:convert');
  const canUnlink = hasPermission(perms, 'inquiry:inquiry:unlink');
  const canIgnore = hasPermission(perms, 'inquiry:inquiry:ignore');
  const canRestore = hasPermission(perms, 'inquiry:inquiry:restore');
  const canDelete = hasPermission(perms, 'inquiry:inquiry:delete');
  const canManageWebhook = hasPermission(perms, 'inquiry:webhook:manage');
  const canQueryMail = hasPermission(perms, 'mail:message:query');
  const canSendMail = hasPermission(perms, 'mail:message:send');

  const [tab, setTab] = useState('ALL');
  const [pageNo, setPageNo] = useState(1);
  const [gradeFilter, setGradeFilter] = useState('ALL');
  const [sourceFilter, setSourceFilter] = useState('ALL');
  const [keyword, setKeyword] = useState('');
  const [selectedId, setSelectedId] = useState<string | null>(
    searchParams.get('inquiryId'),
  );

  // 弹窗状态
  const [createOpen, setCreateOpen] = useState(false);
  const [classifyOpen, setClassifyOpen] = useState(false);
  const [classifyGrade, setClassifyGrade] = useState('A');
  const [classifyReason, setClassifyReason] = useState('');
  const [assignOpen, setAssignOpen] = useState(false);
  const [assignUserId, setAssignUserId] = useState<string | null>(null);
  const [linkOpen, setLinkOpen] = useState(false);
  const [linkCustomerId, setLinkCustomerId] = useState('');
  const [ignoreOpen, setIgnoreOpen] = useState(false);
  const [deleteOpen, setDeleteOpen] = useState(false);
  const [webhookOpen, setWebhookOpen] = useState(false);
  const [mailComposeOpen, setMailComposeOpen] = useState(false);
  const [expandedMail, setExpandedMail] = useState<MailMessageItem | null>(null);

  const pendingPool = tab === 'POOL';
  const statusParam =
    tab === 'ALL' || tab === 'POOL' ? undefined : Number(tab);

  const { data: inquiryPage, isLoading } = useQuery({
    queryKey: [
      'inquiry',
      'page',
      tab,
      pageNo,
      gradeFilter,
      sourceFilter,
      keyword,
    ],
    queryFn: () =>
      inquiryApi.pageInquiries({
        pageNo,
        pageSize: 20,
        pendingPool: pendingPool ? true : undefined,
        status: statusParam,
        grade: gradeFilter === 'ALL' ? undefined : gradeFilter,
        source: sourceFilter === 'ALL' ? undefined : sourceFilter,
        keyword: keyword.trim() || undefined,
      }),
  });

  useEffect(() => {
    const paramId = searchParams.get('inquiryId');
    if (paramId) {
      setSelectedId(paramId);
    }
  }, [searchParams]);

  useEffect(() => {
    if (!selectedId && inquiryPage?.list[0]) {
      setSelectedId(inquiryPage.list[0].id);
    }
  }, [inquiryPage, selectedId]);

  const { data: selectedDetail, isLoading: loadingDetail } = useQuery({
    queryKey: ['inquiry', 'detail', selectedId],
    queryFn: () => inquiryApi.getInquiry(selectedId!),
    enabled: Boolean(selectedId),
  });

  const { data: inquiryMails = [] } = useQuery({
    queryKey: ['mail', 'by-inquiry', selectedId],
    queryFn: () => mailApi.listMessagesByInquiry(selectedId!),
    enabled: Boolean(selectedId) && canQueryMail,
  });

  const { data: categoryTree = [] } = useQuery({
    queryKey: ['product', 'category', 'tree', 'ALL'],
    queryFn: () => productApi.getCategoryTree(),
    enabled: createOpen || webhookOpen || Boolean(selectedId),
  });

  const { data: productOptions } = useQuery({
    queryKey: ['product', 'catalog', 'options'],
    queryFn: () => productApi.pageProducts({ pageNo: 1, pageSize: 100, status: 0 }),
    enabled: createOpen || Boolean(selectedId),
  });

  const { data: customerOptions } = useQuery({
    queryKey: ['customer', 'link-options'],
    queryFn: () =>
      customerApi.pageCustomers({ pageNo: 1, pageSize: 100, sceneType: 'ALL' }),
    enabled: linkOpen,
  });

  const form = useForm<CreateFormValues>({
    resolver: zodResolver(createSchema),
    defaultValues: {
      source: 'MANUAL',
      subject: '',
      content: '',
      companyName: '',
      contactName: '',
      email: '',
      mobile: '',
      whatsapp: '',
      website: '',
      countryCode: '',
      productId: null,
      productCategoryId: null,
      expectedQuantity: '',
      ownerUserId: null,
    },
  });

  const invalidateAll = () => {
    void queryClient.invalidateQueries({ queryKey: ['inquiry'] });
    void queryClient.invalidateQueries({ queryKey: ['lead'] });
    void queryClient.invalidateQueries({ queryKey: ['activity', 'reminder'] });
  };

  const createMutation = useMutation({
    mutationFn: (vals: CreateFormValues) =>
      inquiryApi.createInquiry({
        source: vals.source,
        subject: vals.subject,
        content: vals.content,
        companyName: vals.companyName?.trim() || undefined,
        contactName: vals.contactName?.trim() || undefined,
        email: vals.email?.trim() || undefined,
        mobile: vals.mobile?.trim() || undefined,
        whatsapp: vals.whatsapp?.trim() || undefined,
        website: vals.website?.trim() || undefined,
        countryCode: vals.countryCode?.trim() || undefined,
        productId: vals.productId || undefined,
        productCategoryId: vals.productCategoryId || undefined,
        expectedQuantity: vals.expectedQuantity?.trim()
          ? Number(vals.expectedQuantity)
          : undefined,
        ownerUserId: vals.ownerUserId || undefined,
      }),
    onSuccess: (res) => {
      toast.success('询盘录入成功');
      setCreateOpen(false);
      form.reset();
      setSelectedId(res.id);
      invalidateAll();
    },
  });

  const classifyMutation = useMutation({
    mutationFn: () =>
      inquiryApi.classifyInquiry({
        id: selectedDetail!.id,
        grade: classifyGrade,
        gradeReason: classifyReason.trim() || undefined,
      }),
    onSuccess: () => {
      toast.success('询盘分级已调整');
      setClassifyOpen(false);
      invalidateAll();
    },
  });

  const assignMutation = useMutation({
    mutationFn: () =>
      inquiryApi.assignInquiry({
        id: selectedDetail!.id,
        targetOwnerUserId: assignUserId!,
      }),
    onSuccess: () => {
      toast.success('询盘已分配');
      setAssignOpen(false);
      setAssignUserId(null);
      invalidateAll();
    },
  });

  const claimMutation = useMutation({
    mutationFn: (id: string) => inquiryApi.claimInquiry(id),
    onSuccess: () => {
      toast.success('抢单成功，请在 24 小时 SLA 内完成首次回复');
      invalidateAll();
    },
  });

  const replyMutation = useMutation({
    mutationFn: (id: string) => inquiryApi.replyInquiry(id),
    onSuccess: () => {
      toast.success('已登记首次回复时间');
      invalidateAll();
    },
  });

  const convertLeadMutation = useMutation({
    mutationFn: (id: string) => inquiryApi.convertToLead(id),
    onSuccess: (res) => {
      toast.success('已成功转为外贸线索');
      invalidateAll();
      navigate(`/lead?leadId=${res.leadId}`);
    },
  });

  const linkCustomerMutation = useMutation({
    mutationFn: () =>
      inquiryApi.linkCustomer({
        id: selectedDetail!.id,
        customerId: linkCustomerId,
      }),
    onSuccess: () => {
      toast.success('已关联到老客户档案并更新最近跟进时间');
      setLinkOpen(false);
      setLinkCustomerId('');
      invalidateAll();
    },
  });

  const unlinkMutation = useMutation({
    mutationFn: (id: string) => inquiryApi.unlinkInquiry(id),
    onSuccess: () => {
      toast.success('已解除误转关联');
      invalidateAll();
    },
  });

  const ignoreMutation = useMutation({
    mutationFn: (reason: string) =>
      inquiryApi.ignoreInquiry({
        id: selectedDetail!.id,
        ignoreReason: reason || undefined,
      }),
    onSuccess: () => {
      toast.success('已标记为垃圾/忽略询盘');
      setIgnoreOpen(false);
      invalidateAll();
    },
  });

  const restoreMutation = useMutation({
    mutationFn: (id: string) => inquiryApi.restoreInquiry(id),
    onSuccess: () => {
      toast.success('已恢复已忽略询盘');
      invalidateAll();
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => inquiryApi.deleteInquiry(id),
    onSuccess: () => {
      toast.success('询盘已删除');
      setDeleteOpen(false);
      setSelectedId(null);
      invalidateAll();
    },
  });

  const aiSlots = extensionRegistry.getAiAssistantSlots();

  return (
    <div className="space-y-4">
      <PageHeader
        title="询盘收件箱"
        description="集中处理独立站、企业邮箱、平台及手动录入的客户询盘，支持分级、老客/产品线自动分配、抢单池及 24h 首响提醒"
        actions={
          <div className="flex flex-wrap items-center gap-2">
            {canManageWebhook && (
              <Button variant="outline" onClick={() => setWebhookOpen(true)}>
                <Webhook className="h-4 w-4" />
                独立站 Webhook
              </Button>
            )}
            {canCreate && (
              <Button
                onClick={() => {
                  form.reset({
                    source: 'MANUAL',
                    subject: '',
                    content: '',
                    companyName: '',
                    contactName: '',
                    email: '',
                    mobile: '',
                    whatsapp: '',
                    website: '',
                    countryCode: '',
                    productId: null,
                    productCategoryId: null,
                    expectedQuantity: '',
                    ownerUserId: null,
                  });
                  setCreateOpen(true);
                }}
              >
                <Plus className="h-4 w-4" />
                录入询盘
              </Button>
            )}
          </div>
        }
      />

      <Tabs
        value={tab}
        onValueChange={(v) => {
          setTab(v);
          setPageNo(1);
        }}
      >
        <TabsList className="flex-wrap h-auto">
          <TabsTrigger value="ALL">全部询盘</TabsTrigger>
          <TabsTrigger value="POOL">待领抢单池</TabsTrigger>
          <TabsTrigger value="2">待分配</TabsTrigger>
          <TabsTrigger value="3">已分配待回</TabsTrigger>
          <TabsTrigger value="4">已回复</TabsTrigger>
          <TabsTrigger value="5">已转化</TabsTrigger>
          <TabsTrigger value="6">已忽略</TabsTrigger>
        </TabsList>
      </Tabs>

      <FilterBar
        keyword={keyword}
        onKeywordChange={(v) => {
          setKeyword(v);
          setPageNo(1);
        }}
        keywordPlaceholder="搜索主题、公司名、邮箱或正文..."
        onReset={() => {
          setKeyword('');
          setGradeFilter('ALL');
          setSourceFilter('ALL');
          setPageNo(1);
        }}
      >
        <Select
          value={gradeFilter}
          onValueChange={(v) => {
            setGradeFilter(v);
            setPageNo(1);
          }}
        >
          <SelectTrigger className="h-8 w-32 text-xs">
            <SelectValue placeholder="意向分级" />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">全部分级</SelectItem>
            {INQUIRY_GRADES.map((g) => (
              <SelectItem key={g.value} value={g.value}>
                {g.label}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>

        <Select
          value={sourceFilter}
          onValueChange={(v) => {
            setSourceFilter(v);
            setPageNo(1);
          }}
        >
          <SelectTrigger className="h-8 w-32 text-xs">
            <SelectValue placeholder="来源渠道" />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">全部来源</SelectItem>
            {INQUIRY_SOURCES.map((s) => (
              <SelectItem key={s.value} value={s.value}>
                {s.label}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
      </FilterBar>

      {/* 主从分栏收件箱 */}
      <div className="grid grid-cols-1 gap-4 lg:grid-cols-[360px_minmax(0,1fr)]">
        {/* 左侧队列 */}
        <div className="flex flex-col rounded-xl border border-border bg-surface overflow-hidden">
          <ScrollArea className="h-[580px]">
            {isLoading ? (
              <div className="space-y-2 p-3">
                {Array.from({ length: 6 }).map((_, i) => (
                  <Skeleton key={i} className="h-20 w-full rounded-xl" />
                ))}
              </div>
            ) : (inquiryPage?.list.length ?? 0) === 0 ? (
              <EmptyState
                icon={<Inbox className="h-5 w-5" />}
                title="当前列表暂无询盘"
                className="border-none py-16"
              />
            ) : (
              <div className="divide-y divide-border">
                {inquiryPage!.list.map((item) => {
                  const active = item.id === selectedId;
                  const sla = getSlaBadge(item);
                  return (
                    <button
                      key={item.id}
                      type="button"
                      onClick={() => {
                        setSelectedId(item.id);
                        setSearchParams({ inquiryId: item.id });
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
                            label={item.grade}
                            tone={GRADE_TONE[item.grade] ?? 'default'}
                            withDot={false}
                          />
                          <StatusBadge
                            label={SOURCE_MAP.get(item.source as never) ?? item.source}
                            tone="default"
                            withDot={false}
                          />
                        </div>
                        <span className="text-[11px] tabular-nums text-foreground-subtle shrink-0">
                          {formatRelative(item.createTime)}
                        </span>
                      </div>

                      <div className="mt-2 truncate text-sm font-medium text-foreground">
                        {item.subject}
                      </div>

                      <div className="mt-1 flex items-center justify-between gap-2 text-xs text-foreground-muted">
                        <span className="truncate">
                          {item.companyName || item.email || '未留公司名'}
                          {item.countryCode ? ` · ${item.countryCode}` : ''}
                        </span>
                        {sla ? (
                          <StatusBadge label={sla.label} tone={sla.tone} />
                        ) : (
                          <StatusBadge
                            label={INQUIRY_STATUS_LABELS[item.status] ?? String(item.status)}
                            tone={STATUS_TONE[item.status] ?? 'default'}
                          />
                        )}
                      </div>
                    </button>
                  );
                })}
              </div>
            )}
          </ScrollArea>
          {(inquiryPage?.total ?? 0) > 20 && (
            <div className="flex items-center justify-between border-t border-border bg-surface-subtle/40 px-3 py-2 text-xs text-foreground-muted">
              <span className="tabular-nums">共 {inquiryPage!.total} 条</span>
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
                  disabled={pageNo * 20 >= inquiryPage!.total}
                  onClick={() => setPageNo((p) => p + 1)}
                >
                  下一页
                </Button>
              </div>
            </div>
          )}
        </div>

        {/* 右侧询盘工作区 */}
        <div className="rounded-xl border border-border bg-surface p-5 min-h-[580px]">
          {!selectedId ? (
            <EmptyState
              icon={<Mail className="h-5 w-5" />}
              title="请选择左侧询盘查看详情"
              description="支持人工改级、抢单、分配、登记首次回复以及一键转为线索或关联老客户。"
              className="border-none py-24"
            />
          ) : loadingDetail || !selectedDetail ? (
            <div className="space-y-4">
              <Skeleton className="h-10 w-2/3" />
              <Skeleton className="h-28 w-full rounded-xl" />
              <Skeleton className="h-44 w-full rounded-xl" />
            </div>
          ) : (
            <div className="space-y-5">
              {/* 头部标题与操作条 */}
              <div className="space-y-3 border-b border-border pb-4">
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div className="space-y-1.5 min-w-0">
                    <div className="flex flex-wrap items-center gap-2">
                      <StatusBadge
                        label={`${selectedDetail.grade} 级`}
                        tone={GRADE_TONE[selectedDetail.grade] ?? 'default'}
                        withDot={false}
                      />
                      <StatusBadge
                        label={
                          INQUIRY_STATUS_LABELS[selectedDetail.status] ??
                          String(selectedDetail.status)
                        }
                        tone={STATUS_TONE[selectedDetail.status] ?? 'default'}
                      />
                      {getSlaBadge(selectedDetail) && (
                        <StatusBadge
                          label={getSlaBadge(selectedDetail)!.label}
                          tone={getSlaBadge(selectedDetail)!.tone}
                        />
                      )}
                    </div>
                    <h2 className="text-lg font-semibold text-foreground">
                      {selectedDetail.subject}
                    </h2>
                    <div className="flex flex-wrap gap-3 text-xs text-foreground-muted tabular-nums">
                      <span>渠道：{SOURCE_MAP.get(selectedDetail.source as never) ?? selectedDetail.source}</span>
                      <span>收到时间：{formatDateTime(selectedDetail.createTime)}</span>
                      <span>
                        负责人：{selectedDetail.ownerUserName || '待领取/未分配'}
                      </span>
                      {selectedDetail.assignRule && (
                        <span>分配规则：{selectedDetail.assignRule}</span>
                      )}
                    </div>
                  </div>
                </div>

                {/* 状态机动作按钮 */}
                <div className="flex flex-wrap items-center gap-2">
                  {canClaim && selectedDetail.status === 2 && (
                    <Button
                      size="sm"
                      disabled={claimMutation.isPending}
                      onClick={() => claimMutation.mutate(selectedDetail.id)}
                    >
                      <HandHelping className="h-3.5 w-3.5" />
                      立即抢单
                    </Button>
                  )}

                  {canAssign &&
                    selectedDetail.status !== 5 &&
                    selectedDetail.status !== 6 && (
                      <Button
                        size="sm"
                        variant="outline"
                        onClick={() => {
                          setAssignUserId(selectedDetail.ownerUserId);
                          setAssignOpen(true);
                        }}
                      >
                        <UserCheck className="h-3.5 w-3.5" />
                        {selectedDetail.ownerUserId ? '重新分配' : '主管分配'}
                      </Button>
                    )}

                  {canClassify &&
                    selectedDetail.status !== 5 &&
                    selectedDetail.status !== 6 && (
                      <Button
                        size="sm"
                        variant="outline"
                        onClick={() => {
                          setClassifyGrade(selectedDetail.grade);
                          setClassifyReason(selectedDetail.gradeReason ?? '');
                          setClassifyOpen(true);
                        }}
                      >
                        <Tag className="h-3.5 w-3.5" />
                        调整分级
                      </Button>
                    )}

                  {canReply &&
                    selectedDetail.status === 3 &&
                    selectedDetail.ownerUserId && (
                      <Button
                        size="sm"
                        disabled={replyMutation.isPending}
                        onClick={() => replyMutation.mutate(selectedDetail.id)}
                      >
                        <CheckCircle2 className="h-3.5 w-3.5" />
                        登记首次回复
                      </Button>
                    )}

                  {canSendMail &&
                    selectedDetail.email &&
                    selectedDetail.status !== 6 && (
                      <Button
                        size="sm"
                        variant="outline"
                        onClick={() => setMailComposeOpen(true)}
                      >
                        <Mail className="h-3.5 w-3.5" />
                        邮件回复
                      </Button>
                    )}

                  {canConvert &&
                    (selectedDetail.status === 3 || selectedDetail.status === 4) && (
                      <>
                        <Button
                          size="sm"
                          disabled={convertLeadMutation.isPending}
                          onClick={() => convertLeadMutation.mutate(selectedDetail.id)}
                        >
                          <Sparkles className="h-3.5 w-3.5" />
                          一键转线索
                        </Button>
                        <Button
                          size="sm"
                          variant="outline"
                          onClick={() => setLinkOpen(true)}
                        >
                          <Link2 className="h-3.5 w-3.5" />
                          关联已有客户
                        </Button>
                      </>
                    )}

                  {canUnlink && selectedDetail.status === 5 && (
                    <Button
                      size="sm"
                      variant="outline"
                      disabled={unlinkMutation.isPending}
                      onClick={() => unlinkMutation.mutate(selectedDetail.id)}
                    >
                      <Unlink className="h-3.5 w-3.5" />
                      解除转化关联
                    </Button>
                  )}

                  {canIgnore &&
                    selectedDetail.status !== 5 &&
                    selectedDetail.status !== 6 && (
                      <Button
                        size="sm"
                        variant="softDanger"
                        onClick={() => setIgnoreOpen(true)}
                      >
                        <Ban className="h-3.5 w-3.5" />
                        忽略垃圾
                      </Button>
                    )}

                  {canRestore && selectedDetail.status === 6 && (
                    <Button
                      size="sm"
                      variant="outline"
                      disabled={restoreMutation.isPending}
                      onClick={() => restoreMutation.mutate(selectedDetail.id)}
                    >
                      <RotateCcw className="h-3.5 w-3.5" />
                      恢复询盘
                    </Button>
                  )}

                  {canDelete && (
                    <Button
                      size="sm"
                      variant="ghost"
                      className="text-danger hover:text-danger ml-auto"
                      onClick={() => setDeleteOpen(true)}
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                      删除
                    </Button>
                  )}
                </div>
              </div>

              {/* 已转化或已忽略 Banner */}
              {selectedDetail.status === 5 && (
                <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-success/30 bg-success-soft px-4 py-2.5 text-xs text-success">
                  <span>
                    该询盘已于 {formatDateTime(selectedDetail.convertTime)} 完成转化
                    {selectedDetail.leadId ? `（线索 #${selectedDetail.leadId}）` : ''}
                    {selectedDetail.customerId ? `（客户 #${selectedDetail.customerId}）` : ''}
                  </span>
                  <div className="flex items-center gap-2">
                    {selectedDetail.leadId && (
                      <Button
                        size="sm"
                        variant="outline"
                        onClick={() => navigate(`/lead?leadId=${selectedDetail.leadId}`)}
                      >
                        查看线索 <ArrowRight className="h-3.5 w-3.5" />
                      </Button>
                    )}
                    {selectedDetail.customerId && (
                      <Button
                        size="sm"
                        variant="outline"
                        onClick={() =>
                          navigate(`/customer/profile?customerId=${selectedDetail.customerId}`)
                        }
                      >
                        查看客户 <ArrowRight className="h-3.5 w-3.5" />
                      </Button>
                    )}
                  </div>
                </div>
              )}

              {selectedDetail.status === 6 && (
                <div className="rounded-xl border border-danger/30 bg-danger-soft px-4 py-2.5 text-xs text-danger">
                  已忽略原因：{selectedDetail.ignoreReason || '垃圾或推销询盘'}
                </div>
              )}

              {/* 发件人与需求信息 */}
              <div className="grid grid-cols-2 gap-3 rounded-xl border border-border bg-surface-subtle/40 p-4 text-xs sm:grid-cols-3">
                <div>
                  <div className="text-foreground-subtle">发件公司 / 国家</div>
                  <div className="mt-1 font-medium text-foreground flex items-center gap-1">
                    <Building2 className="h-3.5 w-3.5 text-foreground-subtle shrink-0" />
                    {selectedDetail.companyName || '—'} ·{' '}
                    {getCountryLabel(selectedDetail.countryCode)}
                  </div>
                </div>
                <div>
                  <div className="text-foreground-subtle">联系人 / 邮箱</div>
                  <div className="mt-1 font-medium text-foreground break-all">
                    {selectedDetail.contactName || '—'}
                    {selectedDetail.email ? ` (${selectedDetail.email})` : ''}
                  </div>
                </div>
                <div>
                  <div className="text-foreground-subtle">电话 / WhatsApp</div>
                  <div className="mt-1 font-mono text-foreground">
                    {selectedDetail.mobile || selectedDetail.whatsapp || '—'}
                  </div>
                </div>
                <div>
                  <div className="text-foreground-subtle">公司网址</div>
                  <div className="mt-1 flex items-center gap-1 text-foreground">
                    <Globe className="h-3.5 w-3.5 text-foreground-subtle shrink-0" />
                    {selectedDetail.website || '—'}
                  </div>
                </div>
                <div>
                  <div className="text-foreground-subtle">意向采购数量</div>
                  <div className="mt-1 font-medium tabular-nums text-foreground">
                    {selectedDetail.expectedQuantity ?? '—'}
                  </div>
                </div>
                <div>
                  <div className="text-foreground-subtle">首响 SLA / 回复时刻</div>
                  <div className="mt-1 flex items-center gap-1 tabular-nums text-foreground">
                    <Clock className="h-3.5 w-3.5 text-foreground-subtle shrink-0" />
                    {selectedDetail.firstReplyAt
                      ? `已回复：${formatDateTime(selectedDetail.firstReplyAt)}`
                      : selectedDetail.slaDeadlineTime
                        ? `截止：${formatDateTime(selectedDetail.slaDeadlineTime)}`
                        : '—'}
                  </div>
                </div>
              </div>

              {selectedDetail.gradeReason && (
                <div className="text-xs text-foreground-muted">
                  分级依据：{selectedDetail.gradeReason}
                </div>
              )}

              {/* 询盘正文 */}
              <div className="rounded-xl border border-border p-4 space-y-2">
                <div className="text-xs font-semibold text-foreground">询盘正文内容</div>
                <p className="whitespace-pre-wrap text-sm leading-relaxed text-foreground">
                  {selectedDetail.content}
                </p>
              </div>

              <BizAttachmentPanel
                bizType="inquiry"
                bizId={selectedDetail.id}
                canUpload={canReply || canCreate}
                canDelete={canReply || canDelete}
              />

              {canQueryMail && inquiryMails.length > 0 && (
                <div className="rounded-xl border border-border p-4 space-y-3">
                  <div className="text-xs font-semibold text-foreground">
                    关联往来邮件（{inquiryMails.length}）
                  </div>
                  {expandedMail && expandedMail.inquiryId === selectedDetail.id && (
                    <div className="rounded-xl border border-primary/30 bg-surface-subtle/20 p-3">
                      <MailMessageViewer message={expandedMail} compact />
                    </div>
                  )}
                  <div className="space-y-2">
                    {inquiryMails.map((mail) => (
                      <button
                        key={mail.id}
                        type="button"
                        onClick={() =>
                          setExpandedMail(expandedMail?.id === mail.id ? null : mail)
                        }
                        className="w-full rounded-lg border border-border px-3 py-2 text-left text-xs hover:bg-surface-subtle/50 cursor-pointer"
                      >
                        <div className="flex items-center justify-between gap-2">
                          <span className="font-medium text-foreground truncate">
                            {mail.subject}
                          </span>
                          <span className="tabular-nums text-foreground-subtle shrink-0">
                            {formatDateTime(mail.sentAt)}
                          </span>
                        </div>
                        <div className="mt-0.5 text-foreground-muted truncate">
                          {mail.fromAddress} → {mail.toAddresses}
                        </div>
                      </button>
                    ))}
                  </div>
                </div>
              )}

              {/* Pro 版 AI 辅助扩展插槽 */}
              {aiSlots.map((Slot, idx) => (
                <Slot key={idx} bizType="inquiry" bizId={selectedDetail.id} />
              ))}
            </div>
          )}
        </div>
      </div>

      {/* 手动录入询盘弹窗 */}
      <Dialog open={createOpen} onOpenChange={setCreateOpen}>
        <DialogContent className="max-w-2xl p-0">
          <DialogHeader>
            <DialogTitle>录入外贸询盘</DialogTitle>
            <DialogDescription>
              自动渠道（独立站/邮箱/平台）按「垃圾过滤 → 老客优先 → 产品线负责人 → 抢单池」分配；手动录入直接归属当前或指定负责人。
            </DialogDescription>
          </DialogHeader>

          <ScrollArea className="max-h-[72vh]">
            <form
              onSubmit={form.handleSubmit((vals) => createMutation.mutate(vals))}
              className="space-y-4 px-5 py-4"
            >
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <div className="space-y-1.5">
                  <Label>来源渠道 *</Label>
                  <Controller
                    control={form.control}
                    name="source"
                    render={({ field }) => (
                      <Select value={field.value} onValueChange={field.onChange}>
                        <SelectTrigger>
                          <SelectValue />
                        </SelectTrigger>
                        <SelectContent>
                          {INQUIRY_SOURCES.map((s) => (
                            <SelectItem key={s.value} value={s.value}>
                              {s.label}
                            </SelectItem>
                          ))}
                        </SelectContent>
                      </Select>
                    )}
                  />
                </div>

                <div className="space-y-1.5">
                  <Label>国家 / 地区</Label>
                  <Controller
                    control={form.control}
                    name="countryCode"
                    render={({ field }) => (
                      <Select
                        value={field.value || '__NONE__'}
                        onValueChange={(v) => field.onChange(v === '__NONE__' ? '' : v)}
                      >
                        <SelectTrigger>
                          <SelectValue placeholder="请选择国家/地区" />
                        </SelectTrigger>
                        <SelectContent>
                          <SelectItem value="__NONE__">未指定</SelectItem>
                          {COMMON_COUNTRIES.map((c) => (
                            <SelectItem key={c.code} value={c.code}>
                              {c.label}
                            </SelectItem>
                          ))}
                        </SelectContent>
                      </Select>
                    )}
                  />
                </div>

                <div className="space-y-1.5 sm:col-span-2">
                  <Label htmlFor="iq-sub">询盘主题 *</Label>
                  <Input
                    id="iq-sub"
                    placeholder="例如：RFQ for 2000 PCS 550W Solar Panels FOB Ningbo"
                    {...form.register('subject')}
                  />
                  {form.formState.errors.subject && (
                    <p className="text-xs text-danger">
                      {form.formState.errors.subject.message}
                    </p>
                  )}
                </div>

                <div className="space-y-1.5 sm:col-span-2">
                  <Label htmlFor="iq-content">询盘正文 *</Label>
                  <Textarea
                    id="iq-content"
                    rows={4}
                    placeholder="粘贴客户原始询盘邮件或表单留言内容..."
                    {...form.register('content')}
                  />
                  {form.formState.errors.content && (
                    <p className="text-xs text-danger">
                      {form.formState.errors.content.message}
                    </p>
                  )}
                </div>

                <div className="space-y-1.5">
                  <Label htmlFor="iq-co">发件人公司</Label>
                  <Input id="iq-co" {...form.register('companyName')} />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="iq-cn">联系人姓名</Label>
                  <Input id="iq-cn" {...form.register('contactName')} />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="iq-email">发件人邮箱</Label>
                  <Input id="iq-email" {...form.register('email')} />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="iq-wa">WhatsApp / 电话</Label>
                  <Input id="iq-wa" {...form.register('whatsapp')} />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="iq-web">公司网址</Label>
                  <Input id="iq-web" {...form.register('website')} />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="iq-qty">预计采购数量</Label>
                  <Input
                    id="iq-qty"
                    type="number"
                    min={1}
                    {...form.register('expectedQuantity')}
                  />
                </div>

                <div className="space-y-1.5">
                  <Label>意向产品线分类</Label>
                  <Controller
                    control={form.control}
                    name="productCategoryId"
                    render={({ field }) => (
                      <TreeSelect
                        nodes={categoryTree}
                        value={field.value}
                        onChange={field.onChange}
                        placeholder="按产品线匹配分配"
                      />
                    )}
                  />
                </div>

                <div className="space-y-1.5">
                  <Label>意向具体产品</Label>
                  <Controller
                    control={form.control}
                    name="productId"
                    render={({ field }) => (
                      <Select
                        value={field.value ?? '__NONE__'}
                        onValueChange={(v) => field.onChange(v === '__NONE__' ? null : v)}
                      >
                        <SelectTrigger>
                          <SelectValue placeholder="可选" />
                        </SelectTrigger>
                        <SelectContent>
                          <SelectItem value="__NONE__">不指定具体产品</SelectItem>
                          {(productOptions?.list ?? []).map((p) => (
                            <SelectItem key={p.id} value={p.id}>
                              {p.sku} · {p.name}
                            </SelectItem>
                          ))}
                        </SelectContent>
                      </Select>
                    )}
                  />
                </div>

                <div className="space-y-1.5 sm:col-span-2">
                  <Label>指定负责人（仅手动录入生效，留空默认本人）</Label>
                  <Controller
                    control={form.control}
                    name="ownerUserId"
                    render={({ field }) => (
                      <UserSelect
                        value={field.value}
                        onChange={field.onChange}
                        placeholder="留空则手动归本人、自动渠道走规则链"
                      />
                    )}
                  />
                </div>
              </div>

              <DialogFooter className="-mx-5 -mb-4 mt-4">
                <Button type="button" variant="outline" onClick={() => setCreateOpen(false)}>
                  取消
                </Button>
                <Button type="submit" disabled={createMutation.isPending}>
                  {createMutation.isPending ? '保存中...' : '保存询盘'}
                </Button>
              </DialogFooter>
            </form>
          </ScrollArea>
        </DialogContent>
      </Dialog>

      {/* 调整分级弹窗 */}
      <Dialog open={classifyOpen} onOpenChange={setClassifyOpen}>
        <DialogContent className="max-w-md p-0">
          <DialogHeader>
            <DialogTitle>调整询盘分级</DialogTitle>
            <DialogDescription>AI 或规则分级仅作为建议，可随时人工改级。</DialogDescription>
          </DialogHeader>
          <div className="space-y-4 px-5 py-4">
            <div className="space-y-1.5">
              <Label>目标分级</Label>
              <Select value={classifyGrade} onValueChange={setClassifyGrade}>
                <SelectTrigger>
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  {INQUIRY_GRADES.map((g) => (
                    <SelectItem key={g.value} value={g.value}>
                      {g.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1.5">
              <Label>分级原因说明</Label>
              <Textarea
                rows={2}
                value={classifyReason}
                onChange={(e) => setClassifyReason(e.target.value)}
                placeholder="例如：有明确采购数量与目标港口，调为 A 级"
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setClassifyOpen(false)}>
              取消
            </Button>
            <Button
              disabled={classifyMutation.isPending}
              onClick={() => classifyMutation.mutate()}
            >
              确认调整
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 主管分配弹窗 */}
      <Dialog open={assignOpen} onOpenChange={setAssignOpen}>
        <DialogContent className="max-w-md p-0">
          <DialogHeader>
            <DialogTitle>主管分配 / 改派询盘</DialogTitle>
            <DialogDescription>分配后将刷新 24 小时首次回复 SLA 截止时间。</DialogDescription>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <Label>选择负责人 *</Label>
            <UserSelect
              value={assignUserId}
              onChange={setAssignUserId}
              placeholder="请选择跟进业务员"
            />
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setAssignOpen(false)}>
              取消
            </Button>
            <Button
              disabled={!assignUserId || assignMutation.isPending}
              onClick={() => assignMutation.mutate()}
            >
              确认分配
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 关联已有私海客户弹窗 */}
      <Dialog open={linkOpen} onOpenChange={setLinkOpen}>
        <DialogContent className="max-w-md p-0">
          <DialogHeader>
            <DialogTitle>关联到已有私海客户</DialogTitle>
            <DialogDescription>
              老客新询盘可直接关联到已有私海客户档案，并同步更新该客户最近跟进时间。
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <Label>选择私海客户 *</Label>
            <Select
              value={linkCustomerId || '__NONE__'}
              onValueChange={(v) => setLinkCustomerId(v === '__NONE__' ? '' : v)}
            >
              <SelectTrigger>
                <SelectValue placeholder="请选择私海客户" />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="__NONE__">请选择...</SelectItem>
                {(customerOptions?.list ?? []).map((c) => (
                  <SelectItem key={c.id} value={c.id}>
                    {c.name}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setLinkOpen(false)}>
              取消
            </Button>
            <Button
              disabled={!linkCustomerId || linkCustomerMutation.isPending}
              onClick={() => linkCustomerMutation.mutate()}
            >
              确认关联
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={ignoreOpen}
        onOpenChange={setIgnoreOpen}
        title="忽略垃圾/推销询盘"
        description="忽略后该询盘不再计入有效询盘统计与 SLA；必要时后续可手动恢复。"
        confirmLabel="确认忽略"
        destructive
        withReason
        reasonLabel="忽略原因"
        loading={ignoreMutation.isPending}
        onConfirm={(reason) => ignoreMutation.mutate(reason)}
      />

      <ConfirmDialog
        open={deleteOpen}
        onOpenChange={setDeleteOpen}
        title="确认删除询盘"
        description={`确定要删除询盘「${selectedDetail?.subject}」吗？`}
        confirmLabel="确认删除"
        destructive
        loading={deleteMutation.isPending}
        onConfirm={() => {
          if (selectedDetail) deleteMutation.mutate(selectedDetail.id);
        }}
      />

      <WebhookChannelDialog
        open={webhookOpen}
        onOpenChange={setWebhookOpen}
        categoryTree={categoryTree}
      />

      {selectedDetail && (
        <MailComposeDialog
          open={mailComposeOpen}
          onOpenChange={setMailComposeOpen}
          initialTo={selectedDetail.email ?? ''}
          initialSubject={
            selectedDetail.subject.toLowerCase().startsWith('re:')
              ? selectedDetail.subject
              : `Re: ${selectedDetail.subject}`
          }
          customerId={selectedDetail.customerId ?? undefined}
          inquiryId={selectedDetail.id}
          allowMarkInquiryReplied={
            selectedDetail.status === 3 &&
            canReply &&
            Boolean(selectedDetail.ownerUserId)
          }
          onSuccess={(sent, shouldMarkReplied) => {
            setExpandedMail(sent);
            if (shouldMarkReplied && selectedDetail.status === 3) {
              replyMutation.mutate(selectedDetail.id);
            }
          }}
        />
      )}
    </div>
  );
}
