import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApiError, request } from './http'

afterEach(() => vi.unstubAllGlobals())

describe('request', () => {
  it('returns JSON from a successful response', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue({ ok: true, status: 201, headers: new Headers({ 'content-type': 'application/json' }), json: vi.fn().mockResolvedValue({ id: 7 }) }))
    await expect(request('/drones')).resolves.toEqual({ id: 7 })
  })

  it('returns undefined for a no-content response', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue({ ok: true, status: 204 }))
    await expect(request('/zonas-exclusao/1', { method: 'DELETE' })).resolves.toBeUndefined()
  })

  it('throws an ApiError preserving the API error contract', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue({ ok: false, status: 422, headers: new Headers({ 'content-type': 'application/json' }), json: vi.fn().mockResolvedValue({ codigo: 'ROTA_BLOQUEADA', mensagem: 'Não existe rota segura.', detalhes: ['pedido 3'] }) }))
    await expect(request('/planejamentos')).rejects.toMatchObject(new ApiError(422, 'ROTA_BLOQUEADA', 'Não existe rota segura.', ['pedido 3']))
  })
})
