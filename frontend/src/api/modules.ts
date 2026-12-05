import http from './http'
import type {
  Activity, ActivityDetail, AdminOrder, Bill, Cart, CheckoutResult, Group, Leader,
  LoginResponse, Order, OrderCreated, Overview, PageResult, PayResult, Refund, User, VerifyRecord
} from './types'

export const authApi = {
  smsCode: (phone: string) =>
    http.post<any, { devCode?: string }>(`/auth/sms-code?phone=${encodeURIComponent(phone)}`),
  login: (phone: string, code: string) =>
    http.post<any, LoginResponse>('/auth/login', { phone, code }),
  logout: () => http.post('/auth/logout'),
  me: () => http.get<any, User>('/users/me')
}

export const activityApi = {
  detail: (id: number | string) => http.get<any, ActivityDetail>(`/activities/${id}`),
  page: (params: { status?: number; page?: number; size?: number }) =>
    http.get<any, PageResult<Activity>>('/activities', { params }),
  hot: () => http.get<any, Activity[]>('/activities/hot'),
  group: (activityId: number | string) => http.get<any, Group>(`/groups/activities/${activityId}`)
}

export const orderApi = {
  submit: (activityId: number, quantity: number) =>
    http.post<any, OrderCreated>('/orders', { activityId, quantity }),
  page: (params: { status?: number; page?: number; size?: number }) =>
    http.get<any, PageResult<Order>>('/orders', { params }),
  detail: (orderNo: string) => http.get<any, Order>(`/orders/${orderNo}`),
  pay: (orderNo: string) => http.post<any, PayResult>(`/orders/${orderNo}/pay`),
  payBatch: (batchNo: string) => http.post<any, PayResult[]>(`/orders/batch/${batchNo}/pay`),
  cancel: (orderNo: string) => http.post<any, Order>(`/orders/${orderNo}/cancel`),
  refund: (orderNo: string, reason: string) =>
    http.post<any, Refund>(`/orders/${orderNo}/refund`, { reason })
}

export const cartApi = {
  list: () => http.get<any, Cart>('/cart'),
  add: (activityId: number, quantity = 1) => http.post('/cart', { activityId, quantity }),
  update: (id: number, patch: { quantity?: number; checked?: number }) =>
    http.put(`/cart/${id}`, patch),
  remove: (id: number) => http.delete(`/cart/${id}`),
  clearChecked: () => http.delete('/cart/checked'),
  checkout: () => http.post<any, CheckoutResult>('/cart/checkout')
}

export const refundApi = {
  mine: (params: { status?: number; page?: number; size?: number }) =>
    http.get<any, PageResult<Refund>>('/refunds', { params }),
  detail: (refundNo: string) => http.get<any, Refund>(`/refunds/${refundNo}`)
}

export const leaderApi = {
  apply: (realName: string, phone: string) =>
    http.post<any, Leader>('/leaders/apply', { realName, phone }),
  me: () => http.get<any, Leader | null>('/leaders/me')
}

const adminBase = '/admin'

export const adminApi = {
  overview: () => http.get<any, Overview>(`${adminBase}/stats/overview`),

  leaders: (params: { status?: number; page?: number; size?: number }) =>
    http.get<any, PageResult<Leader>>(`${adminBase}/leaders`, { params }),
  approveLeader: (id: number, commissionRate?: number) =>
    http.post(`${adminBase}/leaders/${id}/approve`, null, { params: { commissionRate } }),
  rejectLeader: (id: number) => http.post(`${adminBase}/leaders/${id}/reject`),

  activities: (params: { status?: number; shopId?: number; page?: number; size?: number }) =>
    http.get<any, PageResult<Activity>>(`${adminBase}/activities`, { params }),
  stopActivity: (id: number) => http.post(`${adminBase}/activities/${id}/stop`),

  orders: (params: { status?: number; orderNo?: string; userId?: number; page?: number; size?: number }) =>
    http.get<any, PageResult<AdminOrder>>(`${adminBase}/orders`, { params }),
  orderDetail: (orderNo: string) => http.get<any, AdminOrder>(`${adminBase}/orders/${orderNo}`),
  exportOrders: (params: { status?: number; orderNo?: string; userId?: number }) =>
    http.get<any, Blob>(`${adminBase}/orders/export.csv`, { params, responseType: 'blob' }),

  verifyRecords: (params: { page?: number; size?: number }) =>
    http.get<any, PageResult<VerifyRecord>>(`${adminBase}/verify-records`, { params }),

  refunds: (params: { status?: number; page?: number; size?: number }) =>
    http.get<any, PageResult<Refund>>(`${adminBase}/refunds`, { params }),
  approveRefund: (refundNo: string) => http.post(`${adminBase}/refunds/${refundNo}/approve`),
  rejectRefund: (refundNo: string) => http.post(`${adminBase}/refunds/${refundNo}/reject`),

  bills: (params: { status?: number; page?: number; size?: number }) =>
    http.get<any, PageResult<Bill>>(`${adminBase}/settlement/bills`, { params }),
  settleBill: (billNo: string) => http.post(`${adminBase}/settlement/bills/${billNo}/settle`)
}
