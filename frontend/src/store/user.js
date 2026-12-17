import { reactive } from 'vue'
import { clearAuth, getUser, setUser as persistUser } from '@/utils/auth'

const state = reactive({
  user: getUser()
})

export function useUserStore() {
  return {
    state,
    get role() {
      return state.user?.role
    },
    get name() {
      return state.user?.name
    },
    setUser(user) {
      state.user = user
      persistUser(user)
    },
    logout() {
      state.user = null
      clearAuth()
    }
  }
}

export default { state }
