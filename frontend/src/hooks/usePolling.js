import { useEffect, useRef } from 'react'
import { useDocumentVisibility } from './useDocumentVisibility'

export function usePolling(callback, delay = 2000, enabled = true) {
  const isVisible = useDocumentVisibility()
  const wasVisible = useRef(isVisible)

  useEffect(() => {
    if (enabled && isVisible && !wasVisible.current) void callback()
    wasVisible.current = isVisible
  }, [callback, enabled, isVisible])

  useEffect(() => {
    if (!enabled || !isVisible) return undefined
    const id = window.setInterval(() => { void callback() }, delay)
    return () => window.clearInterval(id)
  }, [callback, delay, enabled, isVisible])
}
