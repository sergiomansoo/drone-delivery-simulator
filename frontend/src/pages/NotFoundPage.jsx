import { EmptyState } from '../components/EmptyState'

export function NotFoundPage() {
  return <EmptyState title="Página não encontrada" description="A rota informada não faz parte da central de operações." actionTo="/" actionLabel="Voltar à visão geral" />
}
