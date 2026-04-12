import {
  AreaChart,
  Area,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  ResponsiveContainer,
} from 'recharts'
import type { DailyUsage } from '../../hooks/useBilling'

interface DailyUsageChartProps {
  data: DailyUsage[]
}

function formatDayLabel(dateStr: string): string {
  const d = new Date(dateStr + 'T00:00:00')
  return String(d.getDate())
}

interface TooltipEntry {
  active?: boolean
  payload?: { payload: DailyUsage }[]
}

function CustomTooltip({ active, payload }: TooltipEntry) {
  if (!active || !payload || payload.length === 0) return null

  const entry = payload[0].payload

  const formatted = new Intl.DateTimeFormat('en-GB', {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
  }).format(new Date(entry.date + 'T00:00:00'))

  return (
    <div className="bg-[#0d1424] border border-white/10 rounded-lg px-3.5 py-2.5 shadow-xl">
      <p className="text-xs text-text-muted mb-1">{formatted}</p>
      <p className="text-sm font-semibold text-emerald-400 tabular-nums">
        {entry.count.toLocaleString()} verifications
      </p>
    </div>
  )
}

export default function DailyUsageChart({ data }: DailyUsageChartProps) {
  const gradientId = 'emeraldGradient'

  // Show every 5th tick to avoid crowding on small screens
  const tickInterval = data.length > 15 ? 4 : 2

  return (
    <div style={{ width: '100%', height: 200 }}>
      <ResponsiveContainer width="100%" height="100%">
        <AreaChart data={data} margin={{ top: 6, right: 4, left: -20, bottom: 0 }}>
          <defs>
            <linearGradient id={gradientId} x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stopColor="#10b981" stopOpacity={0.28} />
              <stop offset="100%" stopColor="#10b981" stopOpacity={0} />
            </linearGradient>
          </defs>

          <CartesianGrid
            strokeDasharray="3 3"
            stroke="rgba(255,255,255,0.04)"
            vertical={false}
          />

          <XAxis
            dataKey="date"
            tickLine={false}
            axisLine={false}
            tick={{ fill: '#6b7280', fontSize: 11 }}
            tickFormatter={formatDayLabel}
            interval={tickInterval}
          />

          <YAxis
            tickLine={false}
            axisLine={false}
            tick={{ fill: '#6b7280', fontSize: 11 }}
            width={40}
          />

          <Tooltip
            content={<CustomTooltip />}
            cursor={{ stroke: 'rgba(16,185,129,0.2)', strokeWidth: 1 }}
          />

          <Area
            type="monotone"
            dataKey="count"
            stroke="#10b981"
            strokeWidth={2}
            fill={`url(#${gradientId})`}
            dot={false}
            activeDot={{ r: 4, fill: '#10b981', stroke: '#0d1424', strokeWidth: 2 }}
          />
        </AreaChart>
      </ResponsiveContainer>
    </div>
  )
}
