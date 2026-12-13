import { reactive } from 'vue'

export const toastState = reactive([])
let nextId = 1

export function pushToast(message, type = 'info', timeout = 3600) {
  const id = nextId++
  toastState.push({ id, message, type })
  if (timeout > 0) {
    window.setTimeout(() => dismissToast(id), timeout)
  }
  return id
}

export function dismissToast(id) {
  const index = toastState.findIndex((toast) => toast.id === id)
  if (index >= 0) toastState.splice(index, 1)
}

export function useToast() {
  return { toasts: toastState, pushToast, dismissToast }
}
