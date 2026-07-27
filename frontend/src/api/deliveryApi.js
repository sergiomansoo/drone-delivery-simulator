import { request } from './http'

const jsonPost = (path, payload) => request(path, { method: 'POST', body: JSON.stringify(payload) })

export const deliveryApi = {
  listarDrones: () => request('/drones'),
  criarDrone: (payload) => jsonPost('/drones', payload),
  statusDrones: () => request('/drones/status'),
  iniciarTodos: () => jsonPost('/simulacao/iniciar', {}),
  iniciarDrone: (id) => jsonPost(`/drones/${id}/simulacao/iniciar`, {}),
  listarPedidos: () => request('/pedidos'),
  criarPedido: (payload) => jsonPost('/pedidos', payload),
  listarFila: () => request('/fila-entregas'),
  criarPlanejamento: () => jsonPost('/planejamentos', {}),
  buscarPlanejamento: (id) => request(`/planejamentos/${id}`),
  listarViagens: () => request('/viagens'),
  buscarViagem: (id) => request(`/viagens/${id}`),
  buscarRelatorioOperacional: () => request('/relatorio/operacional'),
  listarZonas: () => request('/zonas-exclusao'),
  criarZona: (payload) => jsonPost('/zonas-exclusao', payload),
  removerZona: (id) => request(`/zonas-exclusao/${id}`, { method: 'DELETE' }),
}
