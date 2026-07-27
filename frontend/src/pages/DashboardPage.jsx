import { useState } from 'react'
import { deliveryApi } from '../api/deliveryApi'
import { BatteryBar } from '../components/BatteryBar'
import { DroneStateBadge } from '../components/DroneStateBadge'
import { MapPanel } from '../components/MapPanel'
import { MetricCard } from '../components/MetricCard'
import { useToast } from '../components/ToastProvider'
import { useOperations } from '../context/OperationsContext'
import { formatDateTime, formatDuration } from '../utils/formatters'

export function DashboardPage() {
  const { data, loading, error, updatedAt, refreshAll } = useOperations()
  const { success, error: showError } = useToast()
  const [starting, setStarting] = useState(false)
  const [selectedTrip, setSelectedTrip] = useState(null)
  const statusByDrone = new Map(data.status.drones.map((drone) => [drone.droneId, drone]))
  const operating = data.status.drones.filter((drone) => drone.estado !== 'IDLE').length
  const pending = data.pedidos.filter((pedido) => pedido.status === 'PENDENTE').length
  const completed = data.viagens.filter((viagem) => viagem.status === 'CONCLUIDA').length
  const relatorio = data.relatorio ?? { tempoMedioPorEntrega: null, droneMaisEficiente: null }
  const droneMaisEficiente = relatorio.droneMaisEficiente

  async function startAll() {
    setStarting(true)
    try { await deliveryApi.iniciarTodos(); success('Os drones prontos foram lançados.'); await refreshAll({ quiet: true }) } catch (requestError) { showError(requestError) } finally { setStarting(false) }
  }

  return <div className="space-y-6"><header className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end"><div><p className="text-sm text-blue-highlight">Acompanhamento em tempo real</p><h1 className="mt-1 text-2xl font-semibold">Central de Operações</h1><p className="mt-2 text-sm text-blue-muted">Última atualização: {updatedAt ? formatDateTime(updatedAt) : 'aguardando API'}</p></div><div className="flex gap-3"><button type="button" onClick={() => void refreshAll().catch(showError)} disabled={loading} className="rounded-lg border border-ink-700 px-4 py-2 text-sm font-semibold text-blue-muted hover:bg-ink-800 disabled:opacity-60">{loading ? 'Carregando…' : 'Atualizar agora'}</button><button type="button" onClick={startAll} disabled={starting} aria-busy={starting} className="rounded-lg bg-blue-action px-4 py-2 text-sm font-semibold hover:bg-blue-hover disabled:opacity-60">{starting ? 'Iniciando…' : 'Iniciar todos os drones prontos'}</button></div></header>
    {error && <div role="alert" className="rounded-lg border border-blue-highlight/50 bg-ink-800 p-4 text-sm text-blue-muted">Não foi possível atualizar a API. {error.message}</div>}
    <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3"><MetricCard label="Drones cadastrados" value={data.drones.length} /><MetricCard label="Drones em operação" value={operating} /><MetricCard label="Pedidos pendentes" value={pending} /><MetricCard label="Viagens concluídas" value={completed} /><MetricCard label="Tempo médio por entrega" value={relatorio.tempoMedioPorEntrega == null ? '—' : formatDuration(relatorio.tempoMedioPorEntrega)} detail={relatorio.tempoMedioPorEntrega == null ? 'Disponível após a primeira entrega concluída.' : 'Estimativa baseada nas viagens concluídas.'} /><MetricCard label="Drone mais eficiente" value={droneMaisEficiente ? `#${droneMaisEficiente.droneId}` : '—'} detail={droneMaisEficiente ? `${droneMaisEficiente.entregasConcluidas} entregas • média ${formatDuration(droneMaisEficiente.tempoMedioPorEntrega)}` : 'Disponível após a primeira entrega concluída.'} /></div>
    <div className="grid gap-6 xl:grid-cols-[1.2fr_0.8fr]"><MapPanel pedidos={data.pedidos} zonas={data.zonas} viagens={data.viagens} viagemSelecionadaId={selectedTrip} onSelecionarViagem={setSelectedTrip} /><section className="rounded-xl border border-ink-700 bg-ink-900 p-5"><h2 className="font-semibold">Próximas entregas</h2><p className="mt-1 text-sm text-blue-muted">Fila por prioridade e ordem de chegada.</p><div className="mt-4 space-y-3">{data.fila.slice(0, 5).map((item) => <div key={item.pedidoId} className="flex items-center justify-between rounded-lg bg-ink-800 p-3"><div><p className="font-medium">Pedido #{item.pedidoId}</p><p className="text-xs text-blue-muted">{item.prioridade} · ({item.x}, {item.y})</p></div><span className="rounded-full border border-blue-muted/40 px-2 py-1 text-xs text-blue-muted">{item.posicao}º</span></div>)}{data.fila.length === 0 && <p className="py-6 text-center text-sm text-blue-muted">Nenhum pedido aguardando entrega.</p>}</div></section></div>
    <section><div className="mb-3"><h2 className="font-semibold">Frota ao vivo</h2><p className="text-sm text-blue-muted">O status é atualizado automaticamente a cada dois segundos.</p></div><div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">{data.drones.map((drone) => { const runtime = statusByDrone.get(drone.id); return <article key={drone.id} className="rounded-xl border border-ink-700 bg-ink-900 p-5"><div className="flex items-start justify-between gap-2"><div><h3 className="font-semibold">Drone #{drone.id}</h3><p className="text-xs text-blue-muted">{drone.capacidadeKg} kg · {drone.alcanceKm} km</p></div><DroneStateBadge state={runtime?.estado || 'IDLE'} /></div><div className="mt-4"><BatteryBar value={runtime?.bateriaPercentual ?? 100} /></div><dl className="mt-4 grid grid-cols-2 gap-3 text-sm"><div><dt className="text-blue-muted">Viagem atual</dt><dd>{runtime?.viagemAtualId ? `#${runtime.viagemAtualId}` : '—'}</dd></div><div><dt className="text-blue-muted">Pedido atual</dt><dd>{runtime?.pedidoAtualId ? `#${runtime.pedidoAtualId}` : '—'}</dd></div><div><dt className="text-blue-muted">Pendentes</dt><dd>{runtime?.viagensPendentes?.length || 0}</dd></div><div><dt className="text-blue-muted">Próxima transição</dt><dd className="text-xs">{formatDateTime(runtime?.proximaTransicaoEm)}</dd></div></dl></article> })}{data.drones.length === 0 && <p className="text-sm text-blue-muted">Cadastre um drone para começar a operação.</p>}</div></section>
  </div>
}
