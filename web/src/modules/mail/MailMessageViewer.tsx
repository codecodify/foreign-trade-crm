import { Building2, Mail, Reply } from 'lucide-react';
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { StatusBadge } from '@/components/common/StatusBadge';
import { Button } from '@/components/ui/button';
import { formatDateTime } from '@/core/utils/format';
import { buildMailSrcDoc, type MailMessageItem } from './mailApi';

interface MailMessageViewerProps {
  message: MailMessageItem;
  canReply?: boolean;
  onReply?: (message: MailMessageItem) => void;
  compact?: boolean;
}

export function MailMessageViewer({
  message,
  canReply = false,
  onReply,
  compact = false,
}: MailMessageViewerProps) {
  const navigate = useNavigate();
  const [plainMode, setPlainMode] = useState(false);

  const isInbound = message.direction === 'INBOUND';

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-start justify-between gap-3 border-b border-border pb-3">
        <div className="space-y-1.5 min-w-0">
          <div className="flex flex-wrap items-center gap-2">
            <StatusBadge
              label={isInbound ? '收到来信' : '已发去信'}
              tone={isInbound ? 'info' : 'success'}
              withDot={false}
            />
            {message.customerName && (
              <Button
                type="button"
                variant="outline"
                size="sm"
                className="h-6 px-2 text-xs"
                onClick={() =>
                  navigate(`/customer/profile?customerId=${message.customerId}`)
                }
              >
                <Building2 className="h-3 w-3" />
                {message.customerName}
              </Button>
            )}
          </div>
          <h3 className="text-base font-semibold text-foreground break-words">
            {message.subject}
          </h3>
          <div className="space-y-0.5 text-xs text-foreground-muted">
            <div>
              发件人：
              <span className="font-medium text-foreground">
                {message.fromName ? `${message.fromName} <${message.fromAddress}>` : message.fromAddress}
              </span>
            </div>
            <div>
              收件人：<span className="text-foreground">{message.toAddresses || '—'}</span>
              {message.ccAddresses ? ` · 抄送：${message.ccAddresses}` : ''}
            </div>
            <div className="tabular-nums text-foreground-subtle">
              时间：{formatDateTime(message.sentAt)}
            </div>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-1.5">
          {message.bodyHtml && (
            <Button
              type="button"
              size="sm"
              variant="outline"
              onClick={() => setPlainMode((prev) => !prev)}
            >
              {plainMode ? '安全网页视图' : '纯文本视图'}
            </Button>
          )}
          {canReply && onReply && (
            <Button type="button" size="sm" onClick={() => onReply(message)}>
              <Reply className="h-3.5 w-3.5" />
              回复邮件
            </Button>
          )}
        </div>
      </div>

      {plainMode || !message.bodyHtml ? (
        <div className="rounded-xl border border-border bg-surface-subtle/30 p-4 text-xs leading-relaxed whitespace-pre-wrap text-foreground">
          {message.bodyText || '（无邮件正文内容）'}
        </div>
      ) : (
        <div className="space-y-1.5">
          <div className="flex items-center gap-1.5 text-[11px] text-foreground-subtle">
            <Mail className="h-3 w-3" />
            <span>已过滤脚本和外部追踪图片，仅展示安全正文内容</span>
          </div>
          <iframe
            sandbox=""
            title={`mail-preview-${message.id}`}
            srcDoc={buildMailSrcDoc(message.bodyHtml, message.bodyText)}
            className={`w-full rounded-xl border border-border bg-white ${
              compact ? 'h-56' : 'h-[360px]'
            }`}
          />
        </div>
      )}
    </div>
  );
}
