import { useEffect, useRef } from 'react'

export function Modal({ open, title, children, onCancel, onConfirm, confirmLabel = 'Confirmar', loading = false }) {
  const dialogRef = useRef(null)
  const cancelRef = useRef(null)
  const previousFocus = useRef(null)

  useEffect(() => {
    if (!open) return undefined
    previousFocus.current = document.activeElement
    cancelRef.current?.focus()
    const onKeyDown = (event) => {
      if (event.key === 'Escape') onCancel()
      if (event.key !== 'Tab') return
      const focusable = dialogRef.current?.querySelectorAll('button:not([disabled])') || []
      if (focusable.length === 0) return
      const first = focusable[0]; const last = focusable[focusable.length - 1]
      if (event.shiftKey && document.activeElement === first) { event.preventDefault(); last.focus() }
      if (!event.shiftKey && document.activeElement === last) { event.preventDefault(); first.focus() }
    }
    document.addEventListener('keydown', onKeyDown)
    return () => { document.removeEventListener('keydown', onKeyDown); previousFocus.current?.focus() }
  }, [onCancel, open])

  if (!open) return null
  return <div className="fixed inset-0 z-40 grid place-items-center bg-ink-950/80 p-4" role="presentation"><div ref={dialogRef} role="dialog" aria-modal="true" aria-labelledby="modal-title" className="w-full max-w-md rounded-xl border border-ink-700 bg-ink-800 p-6 shadow-2xl"><h2 id="modal-title" className="text-lg font-semibold">{title}</h2><div className="mt-3 text-sm text-blue-muted">{children}</div><div className="mt-6 flex justify-end gap-3"><button ref={cancelRef} type="button" onClick={onCancel} disabled={loading} className="rounded-lg border border-ink-700 px-4 py-2 text-sm font-semibold text-blue-muted hover:bg-ink-700">Cancelar</button><button type="button" onClick={onConfirm} disabled={loading} aria-busy={loading} className="rounded-lg bg-blue-action px-4 py-2 text-sm font-semibold hover:bg-blue-hover disabled:opacity-60">{loading ? 'Removendo…' : confirmLabel}</button></div></div></div>
}
