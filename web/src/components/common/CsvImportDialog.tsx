import { useMutation } from '@tanstack/react-query';
import {
  AlertTriangle,
  CheckCircle2,
  Download,
  FileSpreadsheet,
  Upload,
  XCircle,
} from 'lucide-react';
import { useMemo, useRef, useState } from 'react';
import { toast } from 'sonner';
import { StatusBadge, type StatusTone } from '@/components/common/StatusBadge';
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
import { ScrollArea } from '@/components/ui/scroll-area';
import { apiDownloadBlob, apiPost, apiPostFormData } from '@/core/api/client';

export interface CsvImportRowErrorItem {
  rowNo: number;
  field: string;
  message: string;
}

export interface CsvImportPreviewRow<TRowData extends Record<string, unknown>> {
  rowNo: number;
  status: 'READY' | 'DUPLICATE_WARNING' | 'ERROR' | string;
  duplicateMessage: string | null;
  blocked: boolean;
  errors: CsvImportRowErrorItem[];
  data: TRowData;
}

export interface CsvImportPreviewResult<TRowData extends Record<string, unknown>> {
  totalRows: number;
  validRows: number;
  duplicateRows: number;
  errorRows: number;
  remainingPrivateQuota?: number;
  rows: CsvImportPreviewRow<TRowData>[];
}

export interface CsvImportCommitResult {
  totalCount: number;
  importedCount: number;
  skippedCount: number;
  failures: CsvImportRowErrorItem[];
}

export interface CsvImportColumn<TRowData extends Record<string, unknown>> {
  key: keyof TRowData & string;
  label: string;
}

interface CsvImportDialogProps<TRowData extends Record<string, unknown>> {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  title: string;
  description: string;
  templateUrl: string;
  templateFilename: string;
  previewUrl: string;
  commitUrl: string;
  columns: readonly CsvImportColumn<TRowData>[];
  onImported: () => void;
}

const ROW_STATUS_LABELS: Record<string, { label: string; tone: StatusTone }> = {
  READY: { label: '可导入', tone: 'success' },
  DUPLICATE_WARNING: { label: '重复提示', tone: 'warning' },
  ERROR: { label: '校验失败', tone: 'danger' },
};

export function CsvImportDialog<TRowData extends Record<string, unknown>>({
  open,
  onOpenChange,
  title,
  description,
  templateUrl,
  templateFilename,
  previewUrl,
  commitUrl,
  columns,
  onImported,
}: CsvImportDialogProps<TRowData>) {
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [preview, setPreview] = useState<CsvImportPreviewResult<TRowData> | null>(null);
  const [selectedRowNos, setSelectedRowNos] = useState<Set<number>>(new Set());
  const [commitResult, setCommitResult] = useState<CsvImportCommitResult | null>(null);

  const resetState = () => {
    setSelectedFile(null);
    setPreview(null);
    setSelectedRowNos(new Set());
    setCommitResult(null);
    if (fileInputRef.current) {
      fileInputRef.current.value = '';
    }
  };

  const handleClose = (nextOpen: boolean) => {
    if (!nextOpen) {
      resetState();
    }
    onOpenChange(nextOpen);
  };

  const previewMutation = useMutation({
    mutationFn: (file: File) => {
      const formData = new FormData();
      formData.append('file', file);
      return apiPostFormData<CsvImportPreviewResult<TRowData>>(previewUrl, formData);
    },
    onSuccess: (res) => {
      setPreview(res);
      setCommitResult(null);
      setSelectedRowNos(
        new Set(res.rows.filter((r) => r.status !== 'ERROR').map((r) => r.rowNo)),
      );
    },
  });

  const commitMutation = useMutation({
    mutationFn: (rows: TRowData[]) =>
      apiPost<CsvImportCommitResult>(commitUrl, { rows }),
    onSuccess: (res) => {
      setCommitResult(res);
      if (res.importedCount > 0) {
        onImported();
        toast.success(`成功导入 ${res.importedCount} 条记录`);
      } else {
        toast.warning('本次未成功导入任何记录，请检查失败明细');
      }
    },
  });

  const selectableRowNos = useMemo(
    () => (preview ? preview.rows.filter((r) => r.status !== 'ERROR').map((r) => r.rowNo) : []),
    [preview],
  );

  const selectedRowsData = useMemo(() => {
    if (!preview) return [];
    return preview.rows
      .filter((r) => r.status !== 'ERROR' && selectedRowNos.has(r.rowNo))
      .map((r) => r.data);
  }, [preview, selectedRowNos]);

  const handleFileChange = (file: File | null) => {
    if (!file) return;
    setSelectedFile(file);
    previewMutation.mutate(file);
  };

  return (
    <Dialog open={open} onOpenChange={handleClose}>
      <DialogContent className="max-w-4xl">
        <DialogHeader>
          <DialogTitle className="flex items-center gap-2">
            <FileSpreadsheet className="h-4 w-4 text-primary-text" />
            {title}
          </DialogTitle>
          <DialogDescription>{description}</DialogDescription>
        </DialogHeader>

        <div className="space-y-4">
          {/* 第 1 步：下载模板与选择 CSV 文件 */}
          <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-border bg-surface-subtle/40 p-3.5">
            <div className="space-y-0.5 text-xs">
              <div className="font-medium text-foreground">
                1. 下载标准 UTF-8 BOM 模板，填写后上传 `.csv` 文件（单次最多 500 行、2MB）
              </div>
              <div className="text-foreground-muted">
                支持 Excel 导出的 UTF-8、UTF-8 BOM 及中文 GBK/GB18030 编码 CSV 文件，自动识别表头
              </div>
            </div>
            <div className="flex items-center gap-2">
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => void apiDownloadBlob(templateUrl, undefined, templateFilename)}
              >
                <Download className="h-3.5 w-3.5" />
                下载导入模板
              </Button>
              <input
                ref={fileInputRef}
                type="file"
                accept=".csv,text/csv"
                className="hidden"
                onChange={(e) => handleFileChange(e.target.files?.[0] ?? null)}
              />
              <Button
                type="button"
                size="sm"
                disabled={previewMutation.isPending}
                onClick={() => fileInputRef.current?.click()}
              >
                <Upload className="h-3.5 w-3.5" />
                {previewMutation.isPending
                  ? '解析校验中...'
                  : selectedFile
                    ? '重新选择 CSV'
                    : '选择并解析 CSV'}
              </Button>
            </div>
          </div>

          {/* 第 2 步：预校验预览结果 */}
          {preview && !commitResult && (
            <div className="space-y-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex flex-wrap items-center gap-2 text-xs">
                  <StatusBadge label={`总行数 ${preview.totalRows}`} tone="default" withDot={false} />
                  <StatusBadge label={`可导入 ${preview.validRows}`} tone="success" />
                  {preview.duplicateRows > 0 && (
                    <StatusBadge label={`重复提示 ${preview.duplicateRows}`} tone="warning" />
                  )}
                  {preview.errorRows > 0 && (
                    <StatusBadge label={`错误 ${preview.errorRows}`} tone="danger" />
                  )}
                </div>
                {preview.remainingPrivateQuota !== undefined &&
                  preview.remainingPrivateQuota < 1_000_000 &&
                  preview.validRows > preview.remainingPrivateQuota && (
                    <span className="flex items-center gap-1 text-xs font-medium text-warning-text">
                      <AlertTriangle className="h-3.5 w-3.5" />
                      当前剩余私海名额仅 {preview.remainingPrivateQuota} 个，超出部分提交时将被拒绝
                    </span>
                  )}
              </div>

              <ScrollArea className="max-h-[340px] rounded-xl border border-border">
                <table className="w-full border-collapse text-xs">
                  <thead className="sticky top-0 bg-surface-subtle text-foreground-muted">
                    <tr className="border-b border-border">
                      <th className="w-10 px-2.5 py-2 text-center">
                        <Checkbox
                          checked={
                            selectableRowNos.length > 0 &&
                            selectableRowNos.every((no) => selectedRowNos.has(no))
                          }
                          disabled={selectableRowNos.length === 0}
                          onCheckedChange={(checked) => {
                            setSelectedRowNos(checked ? new Set(selectableRowNos) : new Set());
                          }}
                        />
                      </th>
                      <th className="w-12 px-2 py-2 text-left font-medium">行号</th>
                      <th className="w-24 px-2 py-2 text-left font-medium">校验状态</th>
                      {columns.map((col) => (
                        <th key={col.key} className="px-2 py-2 text-left font-medium">
                          {col.label}
                        </th>
                      ))}
                      <th className="px-2 py-2 text-left font-medium">提示与错误详情</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-border">
                    {preview.rows.map((row) => {
                      const canSelect = row.status !== 'ERROR';
                      const badge = ROW_STATUS_LABELS[row.status] ?? {
                        label: row.status,
                        tone: 'default' as StatusTone,
                      };
                      const errorText = row.errors
                        .map((err) => `[${err.field}] ${err.message}`)
                        .join('；');
                      return (
                        <tr
                          key={row.rowNo}
                          className={
                            row.status === 'ERROR' ? 'bg-danger-soft/20' : 'hover:bg-surface-subtle/40'
                          }
                        >
                          <td className="px-2.5 py-2 text-center">
                            <Checkbox
                              checked={canSelect && selectedRowNos.has(row.rowNo)}
                              disabled={!canSelect}
                              onCheckedChange={(checked) => {
                                setSelectedRowNos((prev) => {
                                  const next = new Set(prev);
                                  if (checked) next.add(row.rowNo);
                                  else next.delete(row.rowNo);
                                  return next;
                                });
                              }}
                            />
                          </td>
                          <td className="px-2 py-2 tabular-nums text-foreground-muted">
                            #{row.rowNo}
                          </td>
                          <td className="px-2 py-2">
                            <StatusBadge label={badge.label} tone={badge.tone} />
                          </td>
                          {columns.map((col) => {
                            const val = row.data?.[col.key];
                            return (
                              <td
                                key={col.key}
                                className="max-w-[160px] truncate px-2 py-2 text-foreground"
                                title={val == null ? '' : String(val)}
                              >
                                {val == null || val === '' ? '—' : String(val)}
                              </td>
                            );
                          })}
                          <td className="max-w-[260px] px-2 py-2">
                            {errorText && (
                              <div className="text-danger">{errorText}</div>
                            )}
                            {row.duplicateMessage && (
                              <div className="text-warning-text">{row.duplicateMessage}</div>
                            )}
                            {!errorText && !row.duplicateMessage && (
                              <span className="text-foreground-subtle">校验通过</span>
                            )}
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </ScrollArea>
            </div>
          )}

          {/* 第 3 步：提交结果 */}
          {commitResult && (
            <div className="space-y-3 rounded-xl border border-border bg-surface-subtle/30 p-4">
              <div className="flex flex-wrap items-center gap-3 text-sm font-medium">
                {commitResult.importedCount > 0 ? (
                  <CheckCircle2 className="h-5 w-5 text-success" />
                ) : (
                  <XCircle className="h-5 w-5 text-danger" />
                )}
                <span>
                  共提交 {commitResult.totalCount} 条：成功导入{' '}
                  <strong className="text-success-text">{commitResult.importedCount}</strong> 条，失败跳过{' '}
                  <strong className="text-danger">{commitResult.skippedCount}</strong> 条
                </span>
              </div>

              {commitResult.failures.length > 0 && (
                <ScrollArea className="max-h-52 rounded-lg border border-border bg-background">
                  <div className="divide-y divide-border p-2 text-xs">
                    {commitResult.failures.map((f, idx) => (
                      <div key={`${f.rowNo}-${idx}`} className="flex items-start gap-2 py-1.5">
                        <span className="shrink-0 font-mono text-foreground-muted">
                          第 {f.rowNo} 行
                        </span>
                        <span className="shrink-0 font-medium text-foreground">
                          [{f.field}]
                        </span>
                        <span className="text-danger">{f.message}</span>
                      </div>
                    ))}
                  </div>
                </ScrollArea>
              )}
            </div>
          )}
        </div>

        <DialogFooter>
          <Button type="button" variant="outline" onClick={() => handleClose(false)}>
            {commitResult ? '完成关闭' : '取消'}
          </Button>
          {preview && !commitResult && (
            <Button
              type="button"
              disabled={selectedRowsData.length === 0 || commitMutation.isPending}
              onClick={() => commitMutation.mutate(selectedRowsData)}
            >
              {commitMutation.isPending
                ? '逐行导入中...'
                : `确认导入（${selectedRowsData.length} 条）`}
            </Button>
          )}
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
