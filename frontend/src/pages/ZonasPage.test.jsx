import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'

const mocks = vi.hoisted(() => ({ removeZone: vi.fn(), createZone: vi.fn(), refreshAll: vi.fn(), success: vi.fn(), error: vi.fn() }))

vi.mock('../api/deliveryApi', () => ({ deliveryApi: { removerZona: mocks.removeZone, criarZona: mocks.createZone } }))
vi.mock('../components/ToastProvider', () => ({ useToast: () => ({ success: mocks.success, error: mocks.error }) }))
vi.mock('../context/OperationsContext', () => ({ useOperations: () => ({ data: { pedidos: [], viagens: [], zonas: [{ id: 4, x: 2, y: 3, raioKm: 1 }] }, refreshAll: mocks.refreshAll }) }))

import { ZonasPage } from './ZonasPage'

describe('ZonasPage', () => {
  beforeEach(() => { vi.clearAllMocks(); mocks.removeZone.mockResolvedValue(undefined) })

  it('does not delete a zone before the confirmation modal is accepted', async () => {
    const user = userEvent.setup(); render(<ZonasPage />)
    await user.click(screen.getByRole('button', { name: 'Remover zona' }))
    expect(mocks.removeZone).not.toHaveBeenCalled()
    await user.click(screen.getAllByRole('button', { name: 'Remover zona' }).at(-1))
    await waitFor(() => expect(mocks.removeZone).toHaveBeenCalledWith(4))
  })

  it('shows the business-rule error returned by the API', async () => {
    mocks.removeZone.mockRejectedValueOnce({ codigo: 'ZONA_CONTEM_DESTINO_ATIVO', message: 'A zona contém destino ativo.' })
    const user = userEvent.setup(); render(<ZonasPage />)
    await user.click(screen.getByRole('button', { name: 'Remover zona' }))
    await user.click(screen.getAllByRole('button', { name: 'Remover zona' }).at(-1))
    await waitFor(() => expect(mocks.error).toHaveBeenCalledWith(expect.objectContaining({ codigo: 'ZONA_CONTEM_DESTINO_ATIVO' })))
  })
})
