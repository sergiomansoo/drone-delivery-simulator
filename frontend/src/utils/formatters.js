export const formatNumber = (value, digits = 2) => Number(value ?? 0).toFixed(digits).replace('.', ',')
export const formatDistance = (value) => `${formatNumber(value)} km`
export const formatWeight = (value) => `${formatNumber(value)} kg`
export const formatPercent = (value) => `${formatNumber(value, 1)}%`

export function formatDuration(seconds) {
  const total = Math.max(0, Math.round(Number(seconds) || 0))
  const hours = Math.floor(total / 3600)
  const minutes = Math.floor((total % 3600) / 60)
  const remainingSeconds = total % 60
  const two = (number) => String(number).padStart(2, '0')
  return hours > 0 ? `${two(hours)}:${two(minutes)}:${two(remainingSeconds)}` : `${two(minutes)}:${two(remainingSeconds)}`
}

export function formatDateTime(value) {
  if (!value) return '—'
  return new Intl.DateTimeFormat('pt-BR', { dateStyle: 'short', timeStyle: 'medium' }).format(new Date(value))
}

export const formatPoint = ({ x, y }) => `(${formatNumber(x)}, ${formatNumber(y)})`
