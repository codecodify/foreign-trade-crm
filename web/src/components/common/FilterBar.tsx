import { RotateCcw, Search } from 'lucide-react';
import type { ReactNode } from 'react';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { cn } from '@/lib/utils';

interface FilterBarProps {
  keyword?: string;
  onKeywordChange?: (value: string) => void;
  keywordPlaceholder?: string;
  onReset?: () => void;
  children?: ReactNode;
  rightSlot?: ReactNode;
  className?: string;
}

export function FilterBar({
  keyword,
  onKeywordChange,
  keywordPlaceholder = '搜索关键词...',
  onReset,
  children,
  rightSlot,
  className,
}: FilterBarProps) {
  return (
    <div
      className={cn(
        'flex flex-wrap items-center gap-2.5 rounded-xl border border-border bg-surface p-3',
        className,
      )}
    >
      {onKeywordChange && (
        <div className="relative min-w-[200px] flex-1 max-w-xs">
          <Search className="pointer-events-none absolute left-2.5 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-foreground-subtle" />
          <Input
            value={keyword ?? ''}
            onChange={(e) => onKeywordChange(e.target.value)}
            placeholder={keywordPlaceholder}
            className="h-8 pl-8 text-xs"
          />
        </div>
      )}
      {children}
      {onReset && (
        <Button
          variant="ghost"
          size="sm"
          onClick={onReset}
          className="h-8 text-xs text-foreground-muted"
        >
          <RotateCcw className="h-3.5 w-3.5" />
          重置
        </Button>
      )}
      {rightSlot && <div className="ml-auto flex items-center gap-2">{rightSlot}</div>}
    </div>
  );
}
