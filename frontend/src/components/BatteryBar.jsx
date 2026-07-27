import { formatPercent } from '../utils/formatters'

export function BatteryBar({ value }) {
  const percentage = Math.min(100, Math.max(0, Number(value) || 0))
  return <div><div className="mb-1 flex justify-between text-xs text-blue-muted"><span>Bateria</span><span>{formatPercent(percentage)}</span></div><div role="progressbar" aria-label="Bateria do drone" aria-valuemin="0" aria-valuemax="100" aria-valuenow={Math.round(percentage)} className="h-2 overflow-hidden rounded-full bg-ink-700"><div className="h-full rounded-full bg-blue-highlight transition-all" style={{ width: `${percentage}%` }} /></div></div>
}
