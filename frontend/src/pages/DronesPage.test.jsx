import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'

const mocks = vi.hoisted(() => ({ createDrone: vi.fn(), startDrone: vi.fn(), refreshAll: vi.fn(), success: vi.fn(), error: vi.fn() }))

vi.mock('../api/deliveryApi', () => ({ deliveryApi: { criarDrone: mocks.createDrone, iniciarDrone: mocks.startDrone } }))
vi.mock('../components/ToastProvider', () => ({ useToast: () => ({ success: mocks.success, error: mocks.error }) }))
vi.mock('../context/OperationsContext', () => ({ useOperations: () => ({ data: { drones: [{ id: 1, capacidadeKg: 2, alcanceKm: 15 }], status: { drones: [{ droneId: 1, estado: 'IDLE', bateriaPercentual: 100, viagensPendentes: [3], proximaTransicaoEm: null }] } }, refreshAll: mocks.refreshAll }) }))

import { DronesPage } from './DronesPage'

describe('DronesPage', () => {
  beforeEach(() => { vi.clearAllMocks(); mocks.createDrone.mockResolvedValue({ id: 2 }); mocks.startDrone.mockResolvedValue({}) })

  it('sends validated capacity and range when registering a drone', async () => {
    const user = userEvent.setup(); render(<DronesPage />)
    await user.type(screen.getByLabelText('Capacidade (kg)'), '2.5')
    await user.type(screen.getByLabelText('Alcance por carga (km)'), '18')
    await user.click(screen.getByRole('button', { name: 'Cadastrar drone' }))
    await waitFor(() => expect(mocks.createDrone).toHaveBeenCalledWith({ capacidadeKg: 2.5, alcanceKm: 18 }))
    expect(mocks.success).toHaveBeenCalled()
  })

  it('shows the API conflict when an individual launch is rejected', async () => {
    mocks.startDrone.mockRejectedValueOnce({ codigo: 'DRONE_OCUPADO', message: 'Drone ocupado.' })
    const user = userEvent.setup(); render(<DronesPage />)
    await user.click(screen.getByRole('button', { name: 'Iniciar próxima' }))
    await waitFor(() => expect(mocks.error).toHaveBeenCalledWith(expect.objectContaining({ codigo: 'DRONE_OCUPADO' })))
  })
})
