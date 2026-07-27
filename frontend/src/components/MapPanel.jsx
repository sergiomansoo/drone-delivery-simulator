import { formatPoint } from '../utils/formatters'
import { getMapBounds, pointToSvg, radiusToSvg } from '../utils/mapGeometry'

const width = 800
const height = 440

export function MapPanel({ pedidos = [], zonas = [], viagens = [], viagemSelecionadaId, onSelecionarViagem }) {
  const bounds = getMapBounds({ pedidos, zonas, viagens })
  const selectedTrip = viagens.find((viagem) => viagem.id === viagemSelecionadaId)
  const range = Math.max(bounds.maxX - bounds.minX, bounds.maxY - bounds.minY)
  const divisions = range <= 20 ? Math.ceil(range) : 5
  const grid = Array.from({ length: divisions + 1 }, (_, index) => index / divisions)
  const point = (value) => pointToSvg(value, bounds, width, height)

  return <section className="rounded-xl border border-ink-700 bg-ink-900 p-4"><div className="mb-3 flex items-center justify-between gap-3"><div><h2 className="font-semibold">Mapa operacional</h2><p className="text-xs text-blue-muted">Rotas planejadas, destinos e zonas de exclusão.</p></div><span className="text-xs text-blue-muted">Base: (0, 0)</span></div>
    <div className="overflow-x-auto rounded-lg border border-ink-700 bg-ink-950"><svg viewBox={`0 0 ${width} ${height}`} className="min-w-[50rem]" role="img" aria-label="Mapa bidimensional das rotas, pedidos e zonas aéreas">
      <rect width={width} height={height} fill="#06111F" />
      {grid.map((position) => <g key={position}><line x1={position * width} x2={position * width} y1="0" y2={height} stroke="#1E3A5F" strokeWidth="1" opacity="0.55" /><line x1="0" x2={width} y1={position * height} y2={position * height} stroke="#1E3A5F" strokeWidth="1" opacity="0.55" /></g>)}
      {zonas.map((zona) => { const center = point(zona); return <g key={`zone-${zona.id}`}><title>Zona de exclusão {zona.id}, centro {formatPoint(zona)}, raio {zona.raioKm} km</title><circle cx={center.x} cy={center.y} r={radiusToSvg(zona.raioKm, bounds, width, height)} fill="#1D4ED8" fillOpacity="0.18" stroke="#38BDF8" strokeWidth="2" /></g> })}
      {viagens.map((viagem) => <g key={`trip-${viagem.id}`}>{viagem.trechos?.map((trecho, index) => { const points = trecho.pontos.map((value) => { const screen = point(value); return `${screen.x},${screen.y}` }).join(' '); const selected = viagem.id === viagemSelecionadaId; return <polyline key={`${viagem.id}-${index}`} points={points} fill="none" stroke={selected ? '#38BDF8' : '#93C5FD'} strokeWidth={selected ? 4 : 2} opacity={viagemSelecionadaId && !selected ? 0.25 : 0.8} className="cursor-pointer" onClick={() => onSelecionarViagem?.(viagem.id)}><title>Viagem {viagem.id}, trecho {index + 1}</title></polyline> })}</g>)}
      {pedidos.map((pedido) => { const screen = point(pedido); return <g key={`order-${pedido.id}`}><title>Pedido {pedido.id} em {formatPoint(pedido)}</title><circle cx={screen.x} cy={screen.y} r="8" fill="#1D4ED8" stroke="#EAF4FF" strokeWidth="1" /><text x={screen.x + 11} y={screen.y - 10} fill="#EAF4FF" fontSize="14">#{pedido.id}</text></g> })}
      {(() => { const base = point({ x: 0, y: 0 }); return <g><title>Base em (0, 0)</title><rect x={base.x - 7} y={base.y - 7} width="14" height="14" fill="#38BDF8" /><text x={base.x + 11} y={base.y + 18} fill="#EAF4FF" fontSize="14">Base (0, 0)</text></g> })()}
    </svg></div>
    <p className="mt-3 text-xs text-blue-muted">{selectedTrip ? `Viagem ${selectedTrip.id} destacada. A posição ao vivo do drone não é exibida porque a API não fornece essa coordenada.` : 'Selecione uma rota para destacá-la. O mapa representa o planejamento, não uma posição GPS.'}</p>
  </section>
}
