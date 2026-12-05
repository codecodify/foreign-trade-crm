import { Check, ChevronDown, FolderTree, Search, X } from 'lucide-react';
import { useMemo, useState } from 'react';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover';
import { ScrollArea } from '@/components/ui/scroll-area';
import { flattenTree } from '@/core/utils/tree';
import { cn } from '@/lib/utils';

export interface TreeSelectNode {
  id: string;
  name: string;
  status?: number;
  children?: TreeSelectNode[];
}

interface TreeSelectProps {
  nodes: readonly TreeSelectNode[];
  value?: string | null;
  onChange: (id: string | null) => void;
  placeholder?: string;
  clearable?: boolean;
  disabled?: boolean;
  includeRootOption?: { id: string; label: string };
  className?: string;
}

export function TreeSelect({
  nodes,
  value,
  onChange,
  placeholder = '请选择部门',
  clearable = true,
  disabled = false,
  includeRootOption,
  className,
}: TreeSelectProps) {
  const [open, setOpen] = useState(false);
  const [search, setSearch] = useState('');

  const flattened = useMemo(() => flattenTree(nodes), [nodes]);

  const selectedLabel = useMemo(() => {
    if (!value) return null;
    if (includeRootOption && value === includeRootOption.id) {
      return includeRootOption.label;
    }
    return flattened.find((item) => item.node.id === value)?.node.name ?? value;
  }, [value, flattened, includeRootOption]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    if (!q) return flattened;
    return flattened.filter((item) => item.node.name.toLowerCase().includes(q));
  }, [flattened, search]);

  return (
    <Popover open={open} onOpenChange={setOpen}>
      <PopoverTrigger asChild>
        <Button
          variant="outline"
          disabled={disabled}
          className={cn(
            'h-9 w-full justify-between px-3 font-normal text-left',
            !selectedLabel && 'text-foreground-subtle',
            className,
          )}
        >
          <span className="flex items-center gap-2 truncate">
            <FolderTree className="h-3.5 w-3.5 text-foreground-subtle shrink-0" />
            <span className="truncate">{selectedLabel ?? placeholder}</span>
          </span>
          <span className="flex items-center gap-1 shrink-0">
            {clearable && value && !disabled && (
              <span
                role="button"
                tabIndex={0}
                aria-label="清除选择"
                className="rounded p-0.5 text-foreground-subtle hover:bg-surface-subtle hover:text-foreground"
                onClick={(e) => {
                  e.stopPropagation();
                  onChange(null);
                }}
                onKeyDown={(e) => {
                  if (e.key === 'Enter' || e.key === ' ') {
                    e.stopPropagation();
                    onChange(null);
                  }
                }}
              >
                <X className="h-3 w-3" />
              </span>
            )}
            <ChevronDown className="h-3.5 w-3.5 text-foreground-subtle" />
          </span>
        </Button>
      </PopoverTrigger>
      <PopoverContent align="start" className="w-72 p-2">
        <div className="relative mb-2">
          <Search className="pointer-events-none absolute left-2.5 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-foreground-subtle" />
          <Input
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="搜索名称..."
            className="h-8 pl-8 text-xs"
          />
        </div>
        <ScrollArea className="max-h-60">
          <div className="space-y-0.5">
            {includeRootOption && (
              <button
                type="button"
                onClick={() => {
                  onChange(includeRootOption.id);
                  setOpen(false);
                }}
                className={cn(
                  'flex w-full items-center justify-between rounded-md px-2.5 py-1.5 text-left text-xs transition-colors hover:bg-surface-subtle cursor-pointer',
                  value === includeRootOption.id && 'bg-primary-soft text-primary-text font-medium',
                )}
              >
                <span>{includeRootOption.label}</span>
                {value === includeRootOption.id && <Check className="h-3.5 w-3.5" />}
              </button>
            )}
            {filtered.length === 0 ? (
              <p className="py-4 text-center text-xs text-foreground-subtle">
                无匹配节点
              </p>
            ) : (
              filtered.map(({ node, depth }) => {
                const isSelected = value === node.id;
                const isDisabledNode = node.status === 1;
                return (
                  <button
                    key={node.id}
                    type="button"
                    onClick={() => {
                      onChange(node.id);
                      setOpen(false);
                    }}
                    style={{ paddingLeft: `${10 + depth * 14}px` }}
                    className={cn(
                      'flex w-full items-center justify-between rounded-md pr-2.5 py-1.5 text-left text-xs transition-colors hover:bg-surface-subtle cursor-pointer',
                      isSelected && 'bg-primary-soft text-primary-text font-medium',
                      isDisabledNode && 'text-foreground-subtle',
                    )}
                  >
                    <span className="truncate">
                      {node.name}
                      {isDisabledNode ? '（停用）' : ''}
                    </span>
                    {isSelected && <Check className="h-3.5 w-3.5 shrink-0" />}
                  </button>
                );
              })
            )}
          </div>
        </ScrollArea>
      </PopoverContent>
    </Popover>
  );
}
