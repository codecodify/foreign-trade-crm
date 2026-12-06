import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { AlertTriangle, Send } from 'lucide-react';
import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { Button } from '@/components/ui/button';
import { Checkbox } from '@/components/ui/checkbox';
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
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Textarea } from '@/components/ui/textarea';
import {
  escapeHtml,
  isSingleEmailValid,
  mailApi,
  parseCcAddresses,
  type MailMessageItem,
} from './mailApi';

interface MailComposeDialogProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  initialTo?: string;
  initialSubject?: string;
  initialInReplyTo?: string;
  initialBodyText?: string;
  customerId?: string;
  contactId?: string;
  inquiryId?: string;
  allowMarkInquiryReplied?: boolean;
  onSuccess?: (sent: MailMessageItem, shouldMarkReplied: boolean) => void;
}

export function MailComposeDialog({
  open,
  onOpenChange,
  initialTo = '',
  initialSubject = '',
  initialInReplyTo,
  initialBodyText = '',
  customerId,
  contactId,
  inquiryId,
  allowMarkInquiryReplied = false,
  onSuccess,
}: MailComposeDialogProps) {
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const [accountId, setAccountId] = useState<string>('');
  const [toAddress, setToAddress] = useState(initialTo);
  const [ccText, setCcText] = useState('');
  const [subject, setSubject] = useState(initialSubject);
  const [bodyText, setBodyText] = useState(initialBodyText);
  const [markInquiryReplied, setMarkInquiryReplied] = useState(allowMarkInquiryReplied);

  const { data: accounts = [], isLoading: loadingAccounts } = useQuery({
    queryKey: ['mail', 'accounts'],
    queryFn: () => mailApi.listAccounts(),
    enabled: open,
  });

  const enabledAccounts = accounts.filter((a) => a.enabled);

  useEffect(() => {
    if (!open) return;
    setToAddress(initialTo);
    setCcText('');
    setSubject(initialSubject);
    setBodyText(initialBodyText);
    setMarkInquiryReplied(allowMarkInquiryReplied);
  }, [open, initialTo, initialSubject, initialBodyText, allowMarkInquiryReplied]);

  useEffect(() => {
    if (!open) return;
    const firstAccount = enabledAccounts[0];
    if (firstAccount && !enabledAccounts.some((a) => a.id === accountId)) {
      setAccountId(firstAccount.id);
    }
  }, [open, enabledAccounts, accountId]);

  const sendMutation = useMutation({
    mutationFn: () => {
      const ccParsed = parseCcAddresses(ccText, toAddress);
      const htmlParagraphs = bodyText
        .trim()
        .split(/\n{2,}/)
        .map((para) => `<p>${escapeHtml(para).replaceAll('\n', '<br/>')}</p>`)
        .join('');
      return mailApi.sendSingleEmail({
        accountId,
        toAddress: toAddress.trim(),
        ccAddresses: ccParsed.valid,
        subject: subject.trim(),
        bodyText: bodyText.trim(),
        bodyHtml: htmlParagraphs || undefined,
        inReplyTo: initialInReplyTo || undefined,
        customerId: customerId || undefined,
        contactId: contactId || undefined,
        inquiryId: inquiryId || undefined,
      });
    },
    onSuccess: (sent) => {
      toast.success('业务邮件已发送并自动存档');
      void queryClient.invalidateQueries({ queryKey: ['mail'] });
      void queryClient.invalidateQueries({ queryKey: ['customer'] });
      onSuccess?.(sent, markInquiryReplied);
      onOpenChange(false);
    },
  });

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!accountId) {
      toast.error('请先选择可用的发件邮箱账号');
      return;
    }
    if (!isSingleEmailValid(toAddress)) {
      toast.error('请输入单个有效的收件人邮箱（不支持逗号或分号群发）');
      return;
    }
    const ccParsed = parseCcAddresses(ccText, toAddress);
    if (ccParsed.invalid.length > 0) {
      toast.error(`抄送邮箱格式无效：${ccParsed.invalid.join(', ')}`);
      return;
    }
    if (ccParsed.exceeded) {
      toast.error('单封邮件最多抄送 5 位收件人');
      return;
    }
    if (!subject.trim()) {
      toast.error('请输入邮件主题');
      return;
    }
    if (!bodyText.trim()) {
      toast.error('请输入邮件正文内容');
      return;
    }
    sendMutation.mutate();
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-2xl">
        <DialogHeader>
          <DialogTitle className="flex items-center gap-2">
            <Send className="h-4 w-4 text-primary-text" />
            发送业务邮件（单封人工发送）
          </DialogTitle>
          <DialogDescription>
            仅支持人工单封收发与回复客户，严禁逗号群发或批量开发信；发送前会自动核验私海撞单并更新客户跟进时间。
          </DialogDescription>
        </DialogHeader>

        {!loadingAccounts && enabledAccounts.length === 0 ? (
          <div className="space-y-3 rounded-xl border border-warning/40 bg-warning-soft/50 p-4 text-xs text-foreground">
            <div className="flex items-center gap-2 font-medium text-warning">
              <AlertTriangle className="h-4 w-4" />
              您尚未绑定并启用任何个人工作邮箱账号
            </div>
            <p className="text-foreground-muted">
              请先前往「企业邮箱 -&gt; 邮箱账号配置」绑定您的 SMTP / IMAP 工作邮箱并完成测试，即可在此直接发信并自动关联客户。
            </p>
            <div>
              <Button
                type="button"
                size="sm"
                onClick={() => {
                  onOpenChange(false);
                  navigate('/mail?tab=accounts');
                }}
              >
                去配置企业邮箱
              </Button>
            </div>
          </div>
        ) : (
          <form onSubmit={handleSubmit} className="space-y-3">
            <div className="space-y-1.5">
              <Label>发件邮箱账号 *</Label>
              <Select value={accountId} onValueChange={setAccountId}>
                <SelectTrigger>
                  <SelectValue placeholder="请选择发件邮箱" />
                </SelectTrigger>
                <SelectContent>
                  {enabledAccounts.map((acc) => (
                    <SelectItem key={acc.id} value={acc.id}>
                      {acc.displayName} &lt;{acc.emailAddress}&gt;
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              <div className="space-y-1.5">
                <Label htmlFor="mail-to">收件人邮箱 *</Label>
                <Input
                  id="mail-to"
                  value={toAddress}
                  onChange={(e) => setToAddress(e.target.value)}
                  placeholder="仅填写一位收件人，如 buyer@acme.com"
                  maxLength={255}
                />
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="mail-cc">抄送 (选填，逗号分隔，最多 5 位)</Label>
                <Input
                  id="mail-cc"
                  value={ccText}
                  onChange={(e) => setCcText(e.target.value)}
                  placeholder="assistant@acme.com"
                  maxLength={500}
                />
              </div>
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="mail-subject">邮件主题 *</Label>
              <Input
                id="mail-subject"
                value={subject}
                onChange={(e) => setSubject(e.target.value)}
                placeholder="例如：Re: Quotation for 500pcs LED Floodlight"
                maxLength={500}
              />
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="mail-body">邮件正文 *</Label>
              <Textarea
                id="mail-body"
                rows={8}
                value={bodyText}
                onChange={(e) => setBodyText(e.target.value)}
                placeholder="请输入英文或中文商务沟通内容；若邮箱账号配置了签名档，发送时会自动附带..."
              />
            </div>

            {allowMarkInquiryReplied && (
              <label className="flex items-center gap-2 rounded-lg border border-border bg-surface-subtle/40 px-3 py-2 text-xs text-foreground cursor-pointer">
                <Checkbox
                  checked={markInquiryReplied}
                  onCheckedChange={(v) => setMarkInquiryReplied(Boolean(v))}
                />
                <span>发送成功后同时将当前询盘登记为「已首次回复」（停止首响 SLA 倒计时）</span>
              </label>
            )}

            <DialogFooter className="pt-2">
              <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
                取消
              </Button>
              <Button type="submit" disabled={sendMutation.isPending}>
                <Send className="h-3.5 w-3.5" />
                {sendMutation.isPending ? '发送中...' : '确认发送'}
              </Button>
            </DialogFooter>
          </form>
        )}
      </DialogContent>
    </Dialog>
  );
}
