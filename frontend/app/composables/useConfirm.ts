export type ConfirmTone = 'danger' | 'warning' | 'primary'

export interface ConfirmOptions {
  title: string
  message: string
  confirmLabel?: string
  cancelLabel?: string
  tone?: ConfirmTone
}

interface ConfirmState {
  open: boolean
  title: string
  message: string
  confirmLabel: string
  cancelLabel: string
  tone: ConfirmTone
}

let activeResolver: ((result: boolean) => void) | null = null

export function useConfirm() {
  const state = useState<ConfirmState>('finora_confirm_dialog', () => ({
    open: false,
    title: '',
    message: '',
    confirmLabel: 'Confirm',
    cancelLabel: 'Cancel',
    tone: 'danger',
  }))

  function confirm(options: ConfirmOptions): Promise<boolean> {
    if (activeResolver) {
      activeResolver(false)
      activeResolver = null
    }
    const { t } = useI18n()
    state.value = {
      open: true,
      title: options.title,
      message: options.message,
      confirmLabel: options.confirmLabel || t.value.feedback.confirmBtn,
      cancelLabel: options.cancelLabel || t.value.feedback.cancelBtn,
      tone: options.tone || 'danger',
    }
    return new Promise<boolean>((resolve) => {
      activeResolver = resolve
    })
  }

  function resolveConfirm(result: boolean) {
    state.value.open = false
    const resolver = activeResolver
    activeResolver = null
    if (resolver) {
      resolver(result)
    }
  }

  return {
    state,
    confirm,
    resolveConfirm,
  }
}
