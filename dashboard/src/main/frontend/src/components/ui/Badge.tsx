type BadgeVariant = 'success' | 'danger' | 'warning' | 'neutral' | 'info'

interface BadgeProps {
  variant?: BadgeVariant
  children: React.ReactNode
  dot?: boolean
  className?: string
}

const variantClasses: Record<BadgeVariant, string> = {
  success: 'bg-emerald-950/60 text-emerald-400 border-emerald-800/30',
  danger: 'bg-red-950/60 text-red-400 border-red-800/30',
  warning: 'bg-amber-950/60 text-amber-400 border-amber-800/30',
  neutral: 'bg-white/[0.05] text-white/50 border-white/[0.08]',
  info: 'bg-violet-950/60 text-violet-400 border-violet-800/30',
}

const dotColors: Record<BadgeVariant, string> = {
  success: 'bg-emerald-400',
  danger: 'bg-red-400',
  warning: 'bg-amber-400',
  neutral: 'bg-white/40',
  info: 'bg-violet-400',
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
