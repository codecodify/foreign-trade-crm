import { Eye, Lock } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Tooltip, TooltipContent, TooltipTrigger } from '@/components/ui/tooltip';
import { cn } from '@/lib/utils';

interface MaskedValueProps {
  value?: string | null;
  canReveal?: boolean;
  onReveal?: () => void;
  revealing?: boolean;
  className?: string;
}

export function MaskedValue({
  value,
  canReveal = false,
  onReveal,
  revealing = false,
  className,
}: MaskedValueProps) {
  if (!value) {
    return <span className={cn('text-foreground-subtle', className)}>—</span>;
  }

  const isMasked = value.includes('*');

  return (
    <span className={cn('inline-flex items-center gap-1.5 font-mono text-xs tabular-nums', className)}>
      <span className="truncate">{value}</span>
      {isMasked && (
        <Tooltip>
          <TooltipTrigger asChild>
            <Lock className="h-3 w-3 text-foreground-subtle shrink-0" />
          </TooltipTrigger>
          <TooltipContent>已脱敏展示，防止敏感信息批量泄露</TooltipContent>
        </Tooltip>
      )}
      {isMasked && canReveal && onReveal && (
        <Button
          type="button"
          variant="ghost"
          size="sm"
          disabled={revealing}
          onClick={(e) => {
            e.stopPropagation();
            onReveal();
          }}
          className="h-5 px-1.5 text-[11px] text-primary-text"
        >
          <Eye className="h-3 w-3" />
          {revealing ? '读取中' : '明文'}
        </Button>
      )}
    </span>
  );
}
