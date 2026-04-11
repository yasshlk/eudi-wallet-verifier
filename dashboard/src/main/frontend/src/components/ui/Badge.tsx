type BadgeVariant = 'success' | 'danger' | 'warning' | 'neutral' | 'info'

interface BadgeProps {
  variant?: BadgeVariant
  children: React.ReactNode
  dot?: boolean
  className?: string
}

const variantClasses: Record<BadgeVariant, string> = {
  success: 'bg-emerald-900/40 text-emerald-400 border-emerald-800/50',
  danger: 'bg-red-900/40 text-red-400 border-red-800/50',
  warning: 'bg-amber-900/40 text-amber-400 border-amber-800/50',
  neutral: 'bg-bg-hover text-text-muted border-border-subtle',
  info: 'bg-blue-900/40 text-blue-400 border-blue-800/50',
}

const dotColors: Record<BadgeVariant, string> = {
  success: 'bg-emerald-400',
  danger: 'bg-red-400',
  warning: 'bg-amber-400',
  neutral: 'bg-gray-400',
  info: 'bg-blue-400',
}

export default function Badge({ variant = 'neutral', children, dot = false, className = '' }: BadgeProps) {
  return (
    <span
      className={`
        inline-flex items-center gap-1.5 px-2 py-0.5 rounded text-xs font-medium border
        ${variantClasses[variant]}
        ${className}
      `}
    >
      {dot && (
        <span className={`w-1.5 h-1.5 rounded-full flex-shrink-0 ${dotColors[variant]}`} />
      )}
      {children}
    </span>
  )
}
