import axios from 'axios'

export class ApiError extends Error {
  code: number
  constructor(code: number, message: string) {
    super(message)
    this.code = code
  }
}

const TOKEN_KEY = 'lg_access'
const REFRESH_KEY = 'lg_refresh'
const USER_KEY = 'lg_user'

export function clearSession() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(REFRESH_KEY)
  localStorage.removeItem(USER_KEY)
}

const http = axios.create({ baseURL: '/api', timeout: 20000 })

http.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY)
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

http.interceptors.response.use(
  (response) => {
    const body: any = response.data
    // 二进制下载（订单 CSV）直接返回 Blob
    if (body instanceof Blob) return body
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code === 0) return body.data
      throw new ApiError(body.code, body.message || '请求失败')
    }
    return body
  },
  (error) => {
    const status = error.response?.status
    const body = error.response?.data
    const code = body?.code ?? status ?? -1
    const message = body?.message || error.message || '网络异常'
    if (status === 401 || code === 2001) {
      clearSession()
      if (!window.location.pathname.includes('login')) {
        window.location.assign(window.location.pathname.startsWith('/admin') ? '/admin/login' : '/login')
      }
    }
    throw new ApiError(code, message)
  }
)

export default http
