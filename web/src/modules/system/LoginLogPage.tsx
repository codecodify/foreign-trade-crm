import { useQuery } from '@tanstack/react-query';
import type { ColumnDef } from '@tanstack/react-table';
import { useState } from 'react';
import { DataTable } from '@/components/common/DataTable';
import { FilterBar } from '@/components/common/FilterBar';
import { PageHeader } from '@/components/common/PageHeader';
import { StatusBadge } from '@/components/common/StatusBadge';
import { Input } from '@/components/ui/input';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Tooltip, TooltipContent, TooltipTrigger } from '@/components/ui/tooltip';
import { formatDateTime, toUtcIso } from '@/core/utils/format';
import { systemApi } from './api';
import type { LoginLogItem } from './types';

export function LoginLogPage() {
  const [pageNo, setPageNo] = useState(1);
  const [pageSize, setPageSize] = useState(10);
  const [username, setUsername] = useState('');
  const [ip, setIp] = useState('');
  const [successFilter, setSuccessFilter] = useState<'ALL' | 'true' | 'false'>('ALL');
  const [startLocal, setStartLocal] = useState('');
  const [endLocal, setEndLocal] = useState('');

  const { data: logsPage, isLoading } = useQuery({
    queryKey: [
      'system',
      'login-log',
      pageNo,
      pageSize,
      username,
      ip,
      successFilter,
      startLocal,
      endLocal,
    ],
    queryFn: () =>
      systemApi.pageLoginLogs({
        pageNo,
        pageSize,
        username: username.trim() || undefined,
        ip: ip.trim() || undefined,
        success:
          successFilter === 'ALL' ? undefined : successFilter === 'true',
        startTime: toUtcIso(startLocal),
        endTime: toUtcIso(endLocal),
      }),
  });

  const columns: ColumnDef<LoginLogItem, unknown>[] = [
    {
      accessorKey: 'username',
      header: '尝试账号',
      cell: ({ row }) => (
        <span className="font-mono text-xs font-medium text-foreground">
          {row.original.username}
        </span>
      ),
    },
    {
      accessorKey: 'success',
      header: '结果',
      cell: ({ row }) => (
        <StatusBadge
          label={row.original.success ? '登录成功' : '登录失败'}
          tone={row.original.success ? 'success' : 'danger'}
        />
      ),
    },
    {
      accessorKey: 'ip',
      header: '客户端 IP',
      cell: ({ row }) => (
        <span className="font-mono text-xs tabular-nums text-foreground-muted">
          {row.original.ip || '—'}
        </span>
      ),
    },
    {
      accessorKey: 'message',
      header: '说明 / 失败原因',
      cell: ({ row }) => (
        <span className="text-xs text-foreground-muted">
          {row.original.message || (row.original.success ? '验证通过' : '—')}
        </span>
      ),
    },
    {
      accessorKey: 'userAgent',
      header: 'User-Agent',
      cell: ({ row }) =>
        row.original.userAgent ? (
          <Tooltip>
            <TooltipTrigger asChild>
              <span className="block max-w-[240px] truncate text-xs text-foreground-subtle">
                {row.original.userAgent}
              </span>
            </TooltipTrigger>
            <TooltipContent>{row.original.userAgent}</TooltipContent>
          </Tooltip>
        ) : (
          <span className="text-xs text-foreground-subtle">—</span>
        ),
    },
    {
      accessorKey: 'createTime',
      header: '发生时间',
      cell: ({ row }) => (
        <span className="text-xs tabular-nums text-foreground-muted">
          {formatDateTime(row.original.createTime, 'YYYY-MM-DD HH:mm:ss')}
        </span>
      ),
    },
  ];

  return (
    <div className="space-y-4">
      <PageHeader
        title="登录日志"
        description="审计全部账号登录成功与失败记录，定位异常 IP 访问与密码锁定事件"
      />

      <FilterBar
        keyword={username}
        onKeywordChange={(v) => {
          setUsername(v);
          setPageNo(1);
        }}
        keywordPlaceholder="按登录账号过滤..."
        onReset={() => {
          setUsername('');
          setIp('');
          setSuccessFilter('ALL');
          setStartLocal('');
          setEndLocal('');
          setPageNo(1);
        }}
      >
        <Input
          value={ip}
          onChange={(e) => {
            setIp(e.target.value);
            setPageNo(1);
          }}
          placeholder="IP 地址"
          className="h-8 w-36 text-xs"
        />
        <Select
          value={successFilter}
          onValueChange={(v) => {
            setSuccessFilter(v as 'ALL' | 'true' | 'false');
            setPageNo(1);
          }}
        >
          <SelectTrigger className="h-8 w-32 text-xs">
            <SelectValue placeholder="登录结果" />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">全部结果</SelectItem>
            <SelectItem value="true">登录成功</SelectItem>
            <SelectItem value="false">登录失败</SelectItem>
          </SelectContent>
        </Select>
        <Input
          type="datetime-local"
          value={startLocal}
          onChange={(e) => {
            setStartLocal(e.target.value);
            setPageNo(1);
          }}
          className="h-8 w-44 text-xs"
          aria-label="开始时间"
        />
        <Input
          type="datetime-local"
          value={endLocal}
          onChange={(e) => {
            setEndLocal(e.target.value);
            setPageNo(1);
          }}
          className="h-8 w-44 text-xs"
          aria-label="结束时间"
        />
      </FilterBar>

      <DataTable
        data={logsPage?.list ?? []}
        columns={columns}
        total={logsPage?.total}
        pageNo={pageNo}
        pageSize={pageSize}
        onPageChange={setPageNo}
        onPageSizeChange={(s) => {
          setPageSize(s);
          setPageNo(1);
        }}
        loading={isLoading}
        getRowId={(r) => r.id}
      />
    </div>
  );
}
