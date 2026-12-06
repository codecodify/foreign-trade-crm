import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Download, FileText, Paperclip, Trash2, Upload } from 'lucide-react';
import { useRef, useState } from 'react';
import { toast } from 'sonner';
import { ConfirmDialog } from '@/components/common/ConfirmDialog';
import { StatusBadge } from '@/components/common/StatusBadge';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Skeleton } from '@/components/ui/skeleton';
import { formatDateTime } from '@/core/utils/format';
import {
  fileApi,
  formatFileSize,
  type BizAttachmentItem,
  type BizAttachmentType,
} from './fileApi';

const MAX_UPLOAD_BYTES = 10 * 1024 * 1024;
const ALLOWED_ACCEPT =
  '.pdf,.doc,.docx,.xls,.xlsx,.ppt,.pptx,.csv,.txt,.png,.jpg,.jpeg,.webp,.zip';
const ATTACHMENT_CATEGORIES = ['合同/PI', '产品规格书', '报关与货运单据', '客户资料', '其他'];

interface BizAttachmentPanelProps {
  bizType: BizAttachmentType;
  bizId: string;
  canUpload?: boolean;
  canDelete?: boolean;
  title?: string;
}

export function BizAttachmentPanel({
  bizType,
  bizId,
  canUpload = false,
  canDelete = false,
  title = '业务附件文档',
}: BizAttachmentPanelProps) {
  const queryClient = useQueryClient();
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const [category, setCategory] = useState<string>('合同/PI');
  const [remark, setRemark] = useState('');
  const [deleteTarget, setDeleteTarget] = useState<BizAttachmentItem | null>(null);

  const queryKey = ['infra', 'attachments', bizType, bizId] as const;

  const { data: attachments = [], isLoading } = useQuery({
    queryKey,
    queryFn: () => fileApi.listAttachments(bizType, bizId),
    enabled: Boolean(bizId),
  });

  const uploadMutation = useMutation({
    mutationFn: (file: File) =>
      fileApi.uploadAttachment({
        bizType,
        bizId,
        file,
        category,
        remark: remark.trim() || undefined,
      }),
    onSuccess: () => {
      toast.success('附件上传成功');
      setRemark('');
      void queryClient.invalidateQueries({ queryKey });
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (attachmentId: string) => fileApi.deleteAttachment(attachmentId),
    onSuccess: () => {
      toast.success('附件已删除');
      setDeleteTarget(null);
      void queryClient.invalidateQueries({ queryKey });
    },
  });

  const handleFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    if (file.size <= 0) {
      toast.error('不能上传空文件');
      return;
    }
    if (file.size > MAX_UPLOAD_BYTES) {
      toast.error('单个附件大小不能超过 10 MB');
      return;
    }
    uploadMutation.mutate(file);
  };

  return (
    <div className="space-y-3 rounded-xl border border-border bg-surface-subtle/20 p-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2 text-sm font-semibold text-foreground">
          <Paperclip className="h-4 w-4 text-primary-text" />
          <span>
            {title} ({attachments.length})
          </span>
        </div>
        <span className="text-[11px] text-foreground-subtle">
          支持 PDF / Office / 图片 / ZIP，单文件不超过 10 MB
        </span>
      </div>

      {canUpload && (
        <div className="flex flex-wrap items-center gap-2">
          <Select value={category} onValueChange={setCategory}>
            <SelectTrigger className="h-8 w-36 text-xs">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              {ATTACHMENT_CATEGORIES.map((item) => (
                <SelectItem key={item} value={item}>
                  {item}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
          <Input
            value={remark}
            onChange={(e) => setRemark(e.target.value)}
            placeholder="可选附件备注（如：V2 盖章版 PI）"
            maxLength={200}
            className="h-8 min-w-[180px] flex-1 text-xs"
          />
          <input
            ref={fileInputRef}
            type="file"
            accept={ALLOWED_ACCEPT}
            className="hidden"
            onChange={handleFileChange}
          />
          <Button
            type="button"
            size="sm"
            variant="outline"
            className="h-8"
            disabled={uploadMutation.isPending}
            onClick={() => fileInputRef.current?.click()}
          >
            <Upload className="h-3.5 w-3.5" />
            {uploadMutation.isPending ? '上传中...' : '上传附件'}
          </Button>
        </div>
      )}

      {isLoading ? (
        <div className="space-y-2">
          <Skeleton className="h-12 w-full rounded-lg" />
          <Skeleton className="h-12 w-full rounded-lg" />
        </div>
      ) : attachments.length === 0 ? (
        <div className="rounded-lg border border-dashed border-border py-5 text-center text-xs text-foreground-subtle">
          暂无业务附件。{canUpload ? '选择分类后点击「上传附件」即可归档合同、PI 或产品资料。' : ''}
        </div>
      ) : (
        <div className="space-y-2">
          {attachments.map((item) => (
            <div
              key={item.id}
              className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-border bg-surface px-3 py-2 text-xs"
            >
              <div className="flex min-w-0 flex-1 items-start gap-2.5">
                <FileText className="mt-0.5 h-4 w-4 shrink-0 text-primary-text" />
                <div className="min-w-0 flex-1 space-y-0.5">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="truncate font-medium text-foreground" title={item.originalName}>
                      {item.originalName}
                    </span>
                    {item.category && (
                      <StatusBadge label={item.category} tone="default" withDot={false} />
                    )}
                    <span className="text-[11px] tabular-nums text-foreground-subtle">
                      {formatFileSize(item.sizeBytes)}
                    </span>
                  </div>
                  <div className="flex flex-wrap items-center gap-x-3 text-[11px] text-foreground-muted">
                    <span>上传人：{item.creatorName || `员工 #${item.creator}`}</span>
                    <span className="tabular-nums">{formatDateTime(item.createTime)}</span>
                    {item.remark && <span className="text-foreground-subtle">备注：{item.remark}</span>}
                  </div>
                </div>
              </div>
              <div className="flex items-center gap-1 shrink-0">
                <Button
                  type="button"
                  size="sm"
                  variant="ghost"
                  className="h-7 px-2"
                  onClick={() => void fileApi.downloadFile(item.fileId, item.originalName)}
                >
                  <Download className="h-3.5 w-3.5" />
                  下载
                </Button>
                {canDelete && (
                  <Button
                    type="button"
                    size="sm"
                    variant="ghost"
                    className="h-7 px-2 text-danger hover:text-danger"
                    onClick={() => setDeleteTarget(item)}
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                    删除
                  </Button>
                )}
              </div>
            </div>
          ))}
        </div>
      )}

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => {
          if (!open) setDeleteTarget(null);
        }}
        title="确认删除业务附件"
        description={`确定要删除附件「${deleteTarget?.originalName ?? ''}」吗？`}
        confirmLabel="确认删除"
        destructive
        loading={deleteMutation.isPending}
        onConfirm={() => {
          if (deleteTarget) {
            deleteMutation.mutate(deleteTarget.id);
          }
        }}
      />
    </div>
  );
}
