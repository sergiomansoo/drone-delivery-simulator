import { Route, Routes } from 'react-router-dom'
import { AppShell } from './components/AppShell'
import { ToastProvider } from './components/ToastProvider'
import { OperationsProvider } from './context/OperationsContext'
import { DashboardPage } from './pages/DashboardPage'
import { DronesPage } from './pages/DronesPage'
import { NotFoundPage } from './pages/NotFoundPage'
import { PedidosPage } from './pages/PedidosPage'
import { PlanejamentoPage } from './pages/PlanejamentoPage'
import { ViagemDetalhePage } from './pages/ViagemDetalhePage'
import { ZonasPage } from './pages/ZonasPage'

export default function App() {
  return <ToastProvider><OperationsProvider><Routes><Route element={<AppShell />}><Route index element={<DashboardPage />} /><Route path="drones" element={<DronesPage />} /><Route path="pedidos" element={<PedidosPage />} /><Route path="planejamento" element={<PlanejamentoPage />} /><Route path="viagens/:id" element={<ViagemDetalhePage />} /><Route path="zonas" element={<ZonasPage />} /><Route path="*" element={<NotFoundPage />} /></Route></Routes></OperationsProvider></ToastProvider>
}
