import { NavLink, Outlet } from 'react-router-dom'
import { API_BASE_URL } from '../api/http'

const navigation = [
  ['/', 'Visão geral'], ['/drones', 'Drones'], ['/pedidos', 'Pedidos e fila'], ['/planejamento', 'Planejamento'], ['/zonas', 'Zonas aéreas'],
]

export function AppShell() {
  return (
    <div className="min-h-screen bg-ink-950 text-blue-text md:flex">
      <aside className="border-b border-ink-700 bg-ink-900 md:fixed md:inset-y-0 md:w-64 md:border-r md:border-b-0">
        <div className="flex items-center justify-between p-5 md:block"><div><p className="text-xs font-semibold uppercase tracking-[0.18em] text-blue-highlight">dti digital</p><h1 className="mt-1 text-lg font-semibold">Drone Delivery</h1></div><span className="rounded-full border border-blue-highlight/50 px-2 py-1 text-xs text-blue-muted">Live</span></div>
        <nav className="flex gap-1 overflow-x-auto px-3 pb-3 md:flex-col md:px-4" aria-label="Navegação principal">
          {navigation.map(([to, label]) => <NavLink key={to} to={to} end={to === '/'} className={({ isActive }) => `shrink-0 rounded-lg px-3 py-2 text-sm font-medium transition ${isActive ? 'bg-blue-action text-blue-text' : 'text-blue-muted hover:bg-ink-800 hover:text-blue-text'}`}>{label}</NavLink>)}
        </nav>
        <div className="hidden border-t border-ink-700 p-4 text-xs text-blue-muted md:block"><p>API conectada</p><p className="mt-1 truncate text-blue-text" title={API_BASE_URL}>{API_BASE_URL}</p></div>
      </aside>
      <main className="mx-auto w-full max-w-7xl p-4 md:ml-64 md:p-8"><Outlet /></main>
    </div>
  )
}
