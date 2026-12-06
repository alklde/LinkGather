import { defineStore } from 'pinia'
import { accountApi, authApi } from '../api/modules'
import type { User } from '../api/types'

const ACCESS = 'lg_access'
const REFRESH = 'lg_refresh'
const USER = 'lg_user'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    accessToken: localStorage.getItem(ACCESS) || '',
    refreshToken: localStorage.getItem(REFRESH) || '',
    user: (() => {
      try {
        return JSON.parse(localStorage.getItem(USER) || 'null') as User | null
      } catch {
        return null
      }
    })()
  }),
  getters: {
    isLoggedIn: (state) => !!state.accessToken,
    isAdmin: (state) => state.user?.role === 1
  },
  actions: {
    async login(phone: string, code: string) {
      const data = await authApi.login(phone, code)
      this.accessToken = data.accessToken
      this.refreshToken = data.refreshToken
      this.user = data.user
      localStorage.setItem(ACCESS, data.accessToken)
      localStorage.setItem(REFRESH, data.refreshToken)
      this.persistUser()
    },
    async wechatLogin(code: string) {
      const data = await accountApi.wechat(code)
      this.accessToken = data.accessToken
      this.refreshToken = data.refreshToken
      this.user = data.user
      localStorage.setItem(ACCESS, data.accessToken)
      localStorage.setItem(REFRESH, data.refreshToken)
      this.persistUser()
    },
    async loadMe() {
      this.user = await authApi.me()
      this.persistUser()
    },
    persistUser() {
      if (this.user) localStorage.setItem(USER, JSON.stringify(this.user))
    },
    clear() {
      this.accessToken = ''
      this.refreshToken = ''
      this.user = null
      localStorage.removeItem(ACCESS)
      localStorage.removeItem(REFRESH)
      localStorage.removeItem(USER)
    },
    async logout() {
      try {
        await authApi.logout()
      } catch {
        // 退出失败不影响本地清理
      }
      this.clear()
    }
  }
})
