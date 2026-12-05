import {
  flexRender,
  getCoreRowModel,
  useReactTable,
  type ColumnDef,
  type RowSelectionState,
} from '@tanstack/react-table';
import { ChevronLeft, ChevronRight } from 'lucide-react';
import type { ReactNode } from 'react';
import { Button } from '@/components/ui/button';
import { Checkbox } from '@/components/ui/checkbox';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Skeleton } from '@/components/ui/skeleton';
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table';
import { cn } from '@/lib/utils';
import { EmptyState } from './EmptyState';

interface DataTableProps<T> {
  data: T[];
  columns: ColumnDef<T, unknown>[];
  total?: number;
  pageNo?: number;
  pageSize?: number;
  onPageChange?: (pageNo: number) => void;
  onPageSizeChange?: (pageSize: number) => void;
  loading?: boolean;
  getRowId?: (row: T) => string;
  onRowClick?: (row: T) => void;
  enableSelection?: boolean;
  rowSelection?: RowSelectionState;
  onRowSelectionChange?: (next: RowSelectionState) => void;
  emptyTitle?: string;
  emptyDescription?: string;
  emptyAction?: ReactNode;
  className?: string;
}

export function DataTable<T>({
  data,
  columns,
  total,
  pageNo = 1,
  pageSize = 10,
  onPageChange,
  onPageSizeChange,
  loading = false,
  getRowId,
  onRowClick,
  enableSelection = false,
  rowSelection = {},
  onRowSelectionChange,
  emptyTitle = '暂无记录',
  emptyDescription,
  emptyAction,
  className,
}: DataTableProps<T>) {
  const effectiveColumns: ColumnDef<T, unknown>[] = enableSelection
    ? [
        {
          id: '__select__',
          header: ({ table }) => (
            <Checkbox
              aria-label="全选当前页"
              checked={
                table.getIsAllPageRowsSelected()
                  ? true
                  : table.getIsSomePageRowsSelected()
                    ? 'indeterminate'
                    : false
              }
              onCheckedChange={(val) => table.toggleAllPageRowsSelected(Boolean(val))}
            />
          ),
          cell: ({ row }) => (
            <div onClick={(e) => e.stopPropagation()}>
              <Checkbox
                aria-label="选择行"
                checked={row.getIsSelected()}
                onCheckedChange={(val) => row.toggleSelected(Boolean(val))}
              />
            </div>
          ),
          size: 40,
        },
        ...columns,
      ]
    : columns;

  const table = useReactTable({
    data,
    columns: effectiveColumns,
    getCoreRowModel: getCoreRowModel(),
    getRowId,
    enableRowSelection: enableSelection,
    state: {
      rowSelection,
    },
    onRowSelectionChange: (updater) => {
      if (!onRowSelectionChange) return;
      const next = typeof updater === 'function' ? updater(rowSelection) : updater;
      onRowSelectionChange(next);
    },
  });

  const showPagination = typeof total === 'number' && Boolean(onPageChange);
  const totalPages = Math.max(1, Math.ceil((total ?? 0) / pageSize));

  return (
    <div className={cn('rounded-xl border border-border bg-surface overflow-hidden', className)}>
      {loading ? (
        <div className="space-y-2.5 p-4">
          {Array.from({ length: 5 }).map((_, idx) => (
            <Skeleton key={idx} className="h-10 w-full rounded-lg" />
          ))}
        </div>
      ) : data.length === 0 ? (
        <div className="p-4">
          <EmptyState
            title={emptyTitle}
            description={emptyDescription}
            action={emptyAction}
            className="border-none bg-transparent py-10"
          />
        </div>
      ) : (
        <Table>
          <TableHeader>
            {table.getHeaderGroups().map((headerGroup) => (
              <TableRow key={headerGroup.id} className="hover:bg-transparent">
                {headerGroup.headers.map((header) => (
                  <TableHead key={header.id}>
                    {header.isPlaceholder
                      ? null
                      : flexRender(header.column.columnDef.header, header.getContext())}
                  </TableHead>
                ))}
              </TableRow>
            ))}
          </TableHeader>
          <TableBody>
            {table.getRowModel().rows.map((row) => (
              <TableRow
                key={row.id}
                data-state={row.getIsSelected() ? 'selected' : undefined}
                onClick={onRowClick ? () => onRowClick(row.original) : undefined}
                className={onRowClick ? 'cursor-pointer' : undefined}
              >
                {row.getVisibleCells().map((cell) => (
                  <TableCell key={cell.id}>
                    {flexRender(cell.column.columnDef.cell, cell.getContext())}
                  </TableCell>
                ))}
              </TableRow>
            ))}
          </TableBody>
        </Table>
      )}

      {showPagination && (
        <div className="flex flex-wrap items-center justify-between gap-3 border-t border-border bg-surface-subtle/40 px-4 py-2.5 text-xs text-foreground-muted">
          <div className="tabular-nums">
            共 <span className="font-medium text-foreground">{total}</span> 条 · 第{' '}
            <span className="font-medium text-foreground">{pageNo}</span> / {totalPages} 页
          </div>
          <div className="flex items-center gap-2">
            {onPageSizeChange && (
              <div className="flex items-center gap-1.5">
                <span>每页</span>
                <Select
                  value={String(pageSize)}
                  onValueChange={(val) => onPageSizeChange(Number(val))}
                >
                  <SelectTrigger className="h-7 w-[92px] text-xs">
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    {[10, 20, 50, 100].map((size) => (
                      <SelectItem key={size} value={String(size)}>
                        {size} 条
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
            )}
            <div className="flex items-center gap-1">
              <Button
                variant="outline"
                size="iconSm"
                disabled={pageNo <= 1}
                onClick={() => onPageChange?.(pageNo - 1)}
                aria-label="上一页"
              >
                <ChevronLeft className="h-3.5 w-3.5" />
              </Button>
              <Button
                variant="outline"
                size="iconSm"
                disabled={pageNo >= totalPages}
                onClick={() => onPageChange?.(pageNo + 1)}
                aria-label="下一页"
              >
                <ChevronRight className="h-3.5 w-3.5" />
              </Button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
