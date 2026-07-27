const labels = { IDLE: 'Ocioso', CARREGANDO: 'Carregando', EM_VOO: 'Em voo', ENTREGANDO: 'Entregando', RETORNANDO: 'Retornando', RECARREGANDO: 'Recarregando' }
const tones = { IDLE: 'border-blue-muted/40 bg-ink-800 text-blue-muted', CARREGANDO: 'border-blue-action/70 bg-blue-action/20 text-blue-muted', EM_VOO: 'border-blue-highlight/70 bg-blue-highlight/15 text-blue-highlight', ENTREGANDO: 'border-blue-hover/70 bg-blue-hover/20 text-blue-muted', RETORNANDO: 'border-blue-action/70 bg-blue-action/20 text-blue-muted', RECARREGANDO: 'border-blue-highlight/70 bg-blue-highlight/15 text-blue-highlight' }

export function DroneStateBadge({ state }) {
  const label = labels[state] || 'Desconhecido'
  return <span className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-1 text-xs font-semibold ${tones[state] || tones.IDLE}`}><span aria-hidden="true">◉</span>{label}</span>
}
