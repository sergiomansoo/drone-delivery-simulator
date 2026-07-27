import { render, screen } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'

const mocks = vi.hoisted(() => ({ refreshAll: vi.fn(), startAll: vi.fn(), success: vi.fn(), error: vi.fn() }))

vi.mock('../api/deliveryApi', () => ({ deliveryApi: { iniciarTodos: mocks.startAll } }))
vi.mock('../components/MapPanel', () => ({ MapPanel: () => <div data-testid="mapa-operacional" /> }))
vi.mock('../components/ToastProvider', () => ({ useToast: () => ({ success: mocks.success, error: mocks.error }) }))
vi.mock('../context/OperationsContext', () => ({
  useOperations: () => ({
    data: globalThis.__dashboardData,
    loading: false,
    error: null,
    updatedAt: null,
    refreshAll: mocks.refreshAll,
  }),
}))

import { DashboardPage } from './DashboardPage'

const emptyData = {
  drones: [],
  status: { drones: [] },
  pedidos: [],
  fila: [],
  viagens: [],
  zonas: [],
  relatorio: { tempoMedioPorEntrega: null, droneMaisEficiente: null },
}

describe('DashboardPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    globalThis.__dashboardData = emptyData
  })

  it('shows empty report indicators before a delivery is concluded', () => {
    render(<DashboardPage />)

    expect(screen.getByText('Tempo médio por entrega')).toBeInTheDocument()
    expect(screen.getByText('Drone mais eficiente')).toBeInTheDocument()
    expect(screen.getAllByText('—')).toHaveLength(2)
    expect(screen.getAllByText('Disponível após a primeira entrega concluída.')).toHaveLength(2)
  })

  it('shows the calculated delivery average and most efficient drone', () => {
    globalThis.__dashboardData = {
      ...emptyData,
      relatorio: {
        tempoMedioPorEntrega: 12.5,
        droneMaisEficiente: { droneId: 2, entregasConcluidas: 4, tempoMedioPorEntrega: 10.75 },
      },
    }

    render(<DashboardPage />)

    expect(screen.getByText('00:13')).toBeInTheDocument()
    expect(screen.getByText('#2')).toBeInTheDocument()
    expect(screen.getByText('4 entregas • média 00:11')).toBeInTheDocument()
  })
})
