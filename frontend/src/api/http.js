export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080'

export class ApiError extends Error {
  constructor(status, codigo, mensagem, detalhes = []) {
    super(mensagem)
    this.name = 'ApiError'
    this.status = status
    this.codigo = codigo
    this.detalhes = detalhes
  }
}

export async function request(path, options = {}) {
  let response
  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      ...options,
      headers: { ...(options.body ? { 'Content-Type': 'application/json' } : {}), ...options.headers },
    })
  } catch {
    throw new ApiError(0, 'API_INDISPONIVEL', 'Não foi possível conectar à API.')
  }

  if (response.status === 204) return undefined
  const contentType = response.headers.get('content-type') || ''
  const body = contentType.includes('application/json') ? await response.json() : null
  if (!response.ok) {
    throw new ApiError(response.status, body?.codigo || 'ERRO_INTERNO', body?.mensagem || 'A operação não pôde ser concluída.', body?.detalhes || [])
  }
  return body
}
