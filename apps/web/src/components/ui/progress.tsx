import { HTMLAttributes } from 'react';
import clsx from 'clsx';

interface ProgressProps extends HTMLAttributes<HTMLDivElement> {
  value: number;
  max?: number;
  variant?: 'primary' | 'success' | 'warning' | 'danger';
  size?: 'sm' | 'md' | 'lg';
  animated?: boolean;
}

export function Progress({
  value,
  max = 100,
  variant = 'primary',
  size = 'md',
  animated = false,
  className,
  ...props
}: ProgressProps) {
  const percentage = Math.min((value / max) * 100, 100);

  return (
    <div
      className={clsx(
        'w-full bg-slate-200 rounded-full overflow-hidden',
        size === 'sm' && 'h-1',
        size === 'md' && 'h-2',
        size === 'lg' && 'h-3',
        className
      )}
      {...props}
    >
      <div
        className={clsx(
          'h-full rounded-full transition-all',
          variant === 'primary' && 'bg-primary-600',
          variant === 'success' && 'bg-success-600',
          variant === 'warning' && 'bg-warning-600',
          variant === 'danger' && 'bg-danger-600',
          animated && 'animate-pulse'
        )}
        style={{ width: `${percentage}%` }}
      />
    </div>
  );
}
