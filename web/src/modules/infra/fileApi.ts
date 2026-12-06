import { useEffect, useState } from 'react';
import { apiDelete, apiDownloadBlob, apiGet, apiPostFormData } from '@/core/api/client';
import { useAuthStore } from '@/core/auth/auth-store';
import type { MutationResponse } from '@/core/api/types';

export type BizAttachmentType = 'customer' | 'inquiry' | 'quotation' | 'order';

export interface FileObjectItem {
  id: string;
  originalName: string;
  extension: string;
  contentType: string;
  sizeBytes: number;
  sha256: string;
  bizType: string | null;
  bizId: string | null;
  createTime: string;
}

export interface BizAttachmentItem {
  id: string;
  bizType: BizAttachmentType | string;
  bizId: string;
  fileId: string;
  originalName: string;
  extension: string;
  contentType: string;
  sizeBytes: number;
  category: string | null;
  remark: string | null;
  creator: string;
  creatorName: string | null;
  createTime: string;
}

export const fileApi = {
  uploadFile: (file: File, bizType?: string, bizId?: string) => {
    const formData = new FormData();
    formData.append('file', file);
    if (bizType) formData.append('bizType', bizType);
    if (bizId) formData.append('bizId', bizId);
    return apiPostFormData<FileObjectItem>('/admin-api/infra/file/upload', formData);
  },

  listAttachments: (bizType: BizAttachmentType | string, bizId: string) =>
    apiGet<BizAttachmentItem[]>('/admin-api/infra/attachment/list', { bizType, bizId }),

  uploadAttachment: (params: {
    bizType: BizAttachmentType | string;
    bizId: string;
    file: File;
    category?: string;
    remark?: string;
  }) => {
    const formData = new FormData();
    formData.append('bizType', params.bizType);
    formData.append('bizId', params.bizId);
    if (params.category?.trim()) formData.append('category', params.category.trim());
    if (params.remark?.trim()) formData.append('remark', params.remark.trim());
    formData.append('file', params.file);
    return apiPostFormData<BizAttachmentItem>('/admin-api/infra/attachment/upload', formData);
  },

  deleteAttachment: (id: string) =>
    apiDelete<MutationResponse>(`/admin-api/infra/attachment/delete?id=${encodeURIComponent(id)}`),

  downloadFile: (fileId: string, filename: string) =>
    apiDownloadBlob('/admin-api/infra/file/download', { id: fileId }, filename),
};

export function formatFileSize(bytes: number): string {
  if (!Number.isFinite(bytes) || bytes <= 0) return '0 B';
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

/**
 * 携带当前登录态 Bearer Token 请求受权限保护的图片资源，返回本地 ObjectURL，并在切换或卸载时释放内存。
 */
export function useAuthenticatedFileUrl(fileId: string | null | undefined): string | null {
  const token = useAuthStore((s) => s.token);
  const [loaded, setLoaded] = useState<{ key: string; url: string } | null>(null);
  const requestKey = fileId && token ? `${fileId}|${token}` : null;

  useEffect(() => {
    if (!requestKey || !fileId || !token) {
      return;
    }
    let active = true;
    let objectUrl: string | null = null;
    const controller = new AbortController();

    void fetch(`/admin-api/infra/file/download?id=${encodeURIComponent(fileId)}&inline=true`, {
      method: 'GET',
      headers: { Authorization: `Bearer ${token}` },
      signal: controller.signal,
    })
      .then(async (res) => (res.ok ? res.blob() : null))
      .then((blob) => {
        if (!active || !blob) return;
        objectUrl = window.URL.createObjectURL(blob);
        setLoaded({ key: requestKey, url: objectUrl });
      })
      .catch(() => {
        // 忽略组件卸载或取消导致的请求中断
      });

    return () => {
      active = false;
      controller.abort();
      if (objectUrl) {
        window.URL.revokeObjectURL(objectUrl);
      }
    };
  }, [requestKey, fileId, token]);

  if (!requestKey || !loaded || loaded.key !== requestKey) {
    return null;
  }
  return loaded.url;
}
