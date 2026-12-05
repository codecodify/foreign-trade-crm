import type { ReactNode } from 'react';
import { cn } from '@/lib/utils';

export type StatusTone = 'default' | 'primary' | 'success' | 'warning' | 'danger' | 'info' | 'ai';

const TONE_CLASSES: Record<StatusTone, { wrapper: string; dot: string }> = {
  default: {
    wrapper: 'border-border bg-surface-subtle text-foreground-muted',
    dot: 'bg-foreground-subtle',
  },
  primary: {
    wrapper: 'border-primary/25 bg-primary-soft text-primary-text',
    dot: 'bg-primary',
  },
  success: {
    wrapper: 'border-success/25 bg-success-soft text-success',
    dot: 'bg-success',
  },
  warning: {
    wrapper: 'border-warning/25 bg-warning-soft text-warning',
    dot: 'bg-warning',
  },
  danger: {
    wrapper: 'border-danger/25 bg-danger-soft text-danger',
    dot: 'bg-danger',
  },
  info: {
    wrapper: 'border-info/25 bg-info-soft text-info',
    dot: 'bg-info',
  },
  ai: {
    wrapper: 'border-ai/25 bg-ai-soft text-ai',
    dot: 'bg-ai',
  },
};

interface StatusBadgeProps {
  label: ReactNode;
  tone?: StatusTone;
  withDot?: boolean;
  className?: string;
}

export function StatusBadge({
  label,
  tone = 'default',
  withDot = true,
  className,
}: StatusBadgeProps) {
  const styles = TONE_CLASSES[tone];
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1.5 rounded-md border px-2 py-0.5 text-xs font-medium whitespace-nowrap',
        styles.wrapper,
        className,
      )}
    >
      {withDot && <span className={cn('h-1.5 w-1.5 rounded-full shrink-0', styles.dot)} />}
      <span>{label}</span>
    </span>
  );
}
