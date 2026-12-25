export type SnackbarTone = 'success' | 'error' | 'warning' | 'info'

export interface SnackbarItem {
  id: number
  title: string
  description?: string
  tone: SnackbarTone
}

let nextId = 1

export function useSnackbar() {
  const items = useState<SnackbarItem[]>('finora_snackbars', () => [])

  function dismiss(id: number) {
    items.value = items.value.filter(item => item.id !== id)
  }

  function show(title: string, tone: SnackbarTone = 'success', description?: string, durationMs = 3600) {
    const id = nextId++
    items.value = [...items.value.slice(-2), { id, title, description, tone }]
    if (import.meta.client && durationMs > 0) {
      window.setTimeout(() => dismiss(id), durationMs)
    }
    return id
  }

  return {
    items,
    dismiss,
    show,
    success: (title: string, description?: string) => show(title, 'success', description),
    error: (title: string, description?: string) => show(title, 'error', description, 5000),
    warning: (title: string, description?: string) => show(title, 'warning', description, 4200),
    info: (title: string, description?: string) => show(title, 'info', description),
  }
}
