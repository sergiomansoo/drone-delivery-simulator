import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import { deliveryApi } from '../api/deliveryApi'
import { usePolling } from '../hooks/usePolling'

const OperationsContext = createContext(null)
const initialData = { drones: [], status: { consultadoEm: null, drones: [] }, pedidos: [], fila: [], viagens: [], zonas: [], relatorio: { tempoMedioPorEntrega: null, droneMaisEficiente: null } }

export function OperationsProvider({ children }) {
  const [data, setData] = useState(initialData)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [updatedAt, setUpdatedAt] = useState(null)

  const refreshAll = useCallback(async ({ quiet = false } = {}) => {
    if (!quiet) setLoading(true)
    try {
      const [drones, status, pedidos, fila, viagens, zonas, relatorio] = await Promise.all([
        deliveryApi.listarDrones(), deliveryApi.statusDrones(), deliveryApi.listarPedidos(),
        deliveryApi.listarFila(), deliveryApi.listarViagens(), deliveryApi.listarZonas(), deliveryApi.buscarRelatorioOperacional(),
      ])
      setData({ drones, status, pedidos, fila, viagens, zonas, relatorio })
      setError(null)
      setUpdatedAt(new Date())
    } catch (requestError) {
      setError(requestError)
      throw requestError
    } finally {
      if (!quiet) setLoading(false)
    }
  }, [])

  useEffect(() => { void refreshAll().catch(() => undefined) }, [refreshAll])
  usePolling(() => refreshAll({ quiet: true }).catch(() => undefined), 2000)

  const value = useMemo(() => ({ data, loading, error, updatedAt, refreshAll }), [data, error, loading, refreshAll, updatedAt])
  return <OperationsContext.Provider value={value}>{children}</OperationsContext.Provider>
}

export function useOperations() {
  const context = useContext(OperationsContext)
  if (!context) throw new Error('useOperations deve ser usado dentro de OperationsProvider.')
  return context
}
