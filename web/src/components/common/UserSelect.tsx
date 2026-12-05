import { Check, ChevronDown, Search, User, X } from 'lucide-react';
import { useMemo, useState } from 'react';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover';
import { ScrollArea } from '@/components/ui/scroll-area';
import { useSimpleUserList } from '@/core/api/lookups';
import { cn } from '@/lib/utils';

interface UserSelectProps {
  value?: string | null;
  onChange: (userId: string | null) => void;
  placeholder?: string;
  clearable?: boolean;
  disabled?: boolean;
  excludeUserIds?: readonly string[];
  className?: string;
}

export function UserSelect({
  value,
  onChange,
  placeholder = '请选择员工',
  clearable = true,
  disabled = false,
  excludeUserIds,
  className,
}: UserSelectProps) {
  const [open, setOpen] = useState(false);
  const [search, setSearch] = useState('');
  const { data: users = [], isLoading } = useSimpleUserList();

  const excludeSet = useMemo(
    () => new Set(excludeUserIds ?? []),
    [excludeUserIds],
  );

  const availableUsers = useMemo(
    () => users.filter((u) => !excludeSet.has(u.id)),
    [users, excludeSet],
  );

  const selectedLabel = useMemo(() => {
    if (!value) return null;
    return users.find((u) => u.id === value)?.nickname ?? `员工 #${value}`;
  }, [users, value]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    if (!q) return availableUsers;
    return availableUsers.filter(
      (u) =>
        u.nickname.toLowerCase().includes(q) ||
        u.id.toLowerCase().includes(q),
    );
  }, [availableUsers, search]);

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
            <User className="h-3.5 w-3.5 text-foreground-subtle shrink-0" />
            <span className="truncate">
              {isLoading && !selectedLabel ? '加载中...' : selectedLabel ?? placeholder}
            </span>
          </span>
          <span className="flex items-center gap-1 shrink-0">
            {clearable && value && !disabled && (
              <span
                role="button"
                tabIndex={0}
                aria-label="清除员工"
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
      <PopoverContent align="start" className="w-64 p-2">
        <div className="relative mb-2">
          <Search className="pointer-events-none absolute left-2.5 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-foreground-subtle" />
          <Input
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="搜索姓名或 ID..."
            className="h-8 pl-8 text-xs"
          />
        </div>
        <ScrollArea className="max-h-56">
          <div className="space-y-0.5">
            {filtered.length === 0 ? (
              <p className="py-4 text-center text-xs text-foreground-subtle">
                暂无可选员工
              </p>
            ) : (
              filtered.map((user) => {
                const isSelected = value === user.id;
                return (
                  <button
                    key={user.id}
                    type="button"
                    onClick={() => {
                      onChange(user.id);
                      setOpen(false);
                    }}
                    className={cn(
                      'flex w-full items-center justify-between rounded-md px-2.5 py-1.5 text-left text-xs transition-colors hover:bg-surface-subtle cursor-pointer',
                      isSelected && 'bg-primary-soft text-primary-text font-medium',
                    )}
                  >
                    <span className="truncate">{user.nickname}</span>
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
