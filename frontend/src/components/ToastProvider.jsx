import { createContext, useCallback, useContext, useRef, useState } from 'react'

const ToastContext = createContext(null)

export function ToastProvider({ children }) {
  const [toasts, setToasts] = useState([])
  const nextId = useRef(1)
  const dismiss = useCallback((id) => setToasts((current) => current.filter((toast) => toast.id !== id)), [])

  const addToast = useCallback((toast) => {
    const id = nextId.current++
    setToasts((current) => [...current, { id, ...toast }])
    if (toast.autoDismiss) window.setTimeout(() => dismiss(id), 6000)
  }, [dismiss])

  const value = { success: (mensagem) => addToast({ titulo: 'Operação concluída', mensagem, autoDismiss: true }), error: (apiError) => addToast({ titulo: apiError.codigo || 'ERRO', mensagem: apiError.message, detalhes: apiError.detalhes }) }

  return (
    <ToastContext.Provider value={value}>
      {children}
      <div className="fixed right-4 bottom-4 z-50 flex w-[min(24rem,calc(100vw-2rem))] flex-col gap-3">
        {toasts.map((toast) => (
          <div key={toast.id} role="alert" className="rounded-xl border border-blue-highlight/60 bg-ink-800 p-4 shadow-2xl shadow-black/40">
            <div className="flex items-start justify-between gap-3">
              <div><p className="font-semibold text-blue-text">{toast.titulo}</p><p className="mt-1 text-sm text-blue-muted">{toast.mensagem}</p>
                {toast.detalhes?.length > 0 && <ul className="mt-2 list-inside list-disc text-xs text-blue-muted">{toast.detalhes.map((detail) => <li key={detail}>{detail}</li>)}</ul>}
              </div>
              <button type="button" onClick={() => dismiss(toast.id)} className="rounded px-2 py-1 text-sm text-blue-muted hover:bg-ink-700 hover:text-blue-text">Fechar</button>
            </div>
          </div>
        ))}
      </div>
    </ToastContext.Provider>
  )
}

export function useToast() {
  const context = useContext(ToastContext)
  if (!context) throw new Error('useToast deve ser usado dentro de ToastProvider.')
  return context
}
