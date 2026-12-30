import clsx from 'clsx';
import { HTMLAttributes } from 'react';

interface BadgeProps extends HTMLAttributes<HTMLSpanElement> {
  variant?: 'primary' | 'success' | 'warning' | 'danger' | 'slate';
  size?: 'sm' | 'md';
}

export function Badge({ className, variant = 'primary', size = 'md', ...props }: BadgeProps) {
  return (
    <span
      className={clsx(
        'inline-flex items-center rounded-full font-semibold',
        size === 'sm' && 'px-2 py-1 text-xs',
        size === 'md' && 'px-3 py-1 text-sm',
        variant === 'primary' && 'bg-primary-100 text-primary-700',
        variant === 'success' && 'bg-success-100 text-success-700',
        variant === 'warning' && 'bg-warning-100 text-warning-700',
        variant === 'danger' && 'bg-danger-100 text-danger-700',
        variant === 'slate' && 'bg-slate-200 text-slate-700',
        className
      )}
      {...props}
    />
  );
}
