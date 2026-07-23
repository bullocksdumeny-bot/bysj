import type { Directive } from 'vue'
import { useAuthStore } from '../stores/auth'

export const permission: Directive<HTMLElement, string> = {
  mounted(element, binding) {
    element.style.display = useAuthStore().hasPermission(binding.value) ? '' : 'none'
  },
  updated(element, binding) {
    element.style.display = useAuthStore().hasPermission(binding.value) ? '' : 'none'
  },
}

