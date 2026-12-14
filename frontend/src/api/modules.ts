import http from './http'
import type {
  Activity, ActivityDetail, AdminOrder, Bill, Cart, CheckoutResult, CreateActivityPayload, Group, Leader, Shop,
  Category, LoginResponse, Order, OrderCreated, Overview, PageResult, PayResult, Refund, Review, Note, NoteComment, Action, UserProfile, Coupon, UserCoupon, Address,
  ReviewSummary, SalesPoint, Staff, TopProduct, User, VerifyRecord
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
  group: (activityId: number | string) => http.get<any, Group>(`/groups/activities/${activityId}`),
  create: (payload: CreateActivityPayload) => http.post<any, ActivityDetail>('/activities', payload),
  mine: (params: { page?: number; size?: number }) =>
    http.get<any, PageResult<Activity>>('/activities/mine', { params }),
  stop: (id: number) => http.post(`/activities/${id}/stop`)
}

export const orderApi = {
  submit: (activityId: number, quantity: number, couponId?: number) =>
    http.post<any, OrderCreated>('/orders', { activityId, quantity, couponId }),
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

export const communityApi = {
  feed: (lastId?: number, size = 10) =>
    http.get<any, Note[]>('/notes/feed', { params: { lastId, size } }),
  hot: (limit = 10) => http.get<any, Note[]>('/notes/hot', { params: { limit } }),
  detail: (id: number | string) => http.get<any, Note>(`/notes/${id}`),
  publish: (data: { title: string; content: string; images?: string[] }) =>
    http.post<any, Note>('/notes', data),
  like: (id: number) => http.post<any, Action>(`/notes/${id}/like`),
  favorite: (id: number) => http.post<any, Action>(`/notes/${id}/favorite`),
  comment: (id: number, content: string) => http.post<any, NoteComment>(`/notes/${id}/comments`, { content }),
  comments: (id: number) => http.get<any, NoteComment[]>(`/notes/${id}/comments`),
  userNotes: (userId: number) => http.get<any, Note[]>(`/notes/user/${userId}`),
  profile: (userId: number) => http.get<any, UserProfile>(`/users/${userId}/profile`),
  follow: (userId: number) => http.post<any, Action>(`/users/${userId}/follow`),
  followers: (userId: number) => http.get<any, any[]>(`/users/${userId}/followers`),
  following: (userId: number) => http.get<any, any[]>(`/users/${userId}/following`)
}

export const couponApi = {
  list: (shopId?: number) => http.get<any, Coupon[]>('/coupons', { params: { shopId } }),
  claim: (id: number) => http.post<any, UserCoupon>(`/coupons/${id}/claim`),
  mine: (status?: number) => http.get<any, UserCoupon[]>('/coupons/mine', { params: { status } }),
  available: (shopId: number, amount: number) =>
    http.get<any, UserCoupon[]>('/coupons/available', { params: { shopId, amount } })
}

export const accountApi = {
  updateProfile: (data: { nickname?: string; avatar?: string; bio?: string }) =>
    http.put<any, User>('/users/me', data),
  wechat: (code: string) => http.post<any, LoginResponse>('/auth/wechat', { code }),
  addresses: () => http.get<any, Address[]>('/addresses'),
  addAddress: (data: Omit<Address, 'id'>) => http.post<any, Address>('/addresses', data),
  updateAddress: (id: number, data: Omit<Address, 'id'>) => http.put<any, Address>(`/addresses/${id}`, data),
  deleteAddress: (id: number) => http.delete(`/addresses/${id}`)
}

export const leaderApi = {
  apply: (realName: string, phone: string) =>
    http.post<any, Leader>('/leaders/apply', { realName, phone }),
  me: () => http.get<any, Leader | null>('/leaders/me')
}


export const reviewApi = {
  submit: (orderNo: string, payload: { rating: number; content: string; images?: string[]; anonymous?: boolean }) =>
    http.post<any, Review>(`/orders/${orderNo}/review`, payload),
  byShop: (shopId: number | string, params: { page?: number; size?: number }) =>
    http.get<any, ReviewSummary>(`/shops/${shopId}/reviews`, { params }),
  byProduct: (productId: number | string, params: { page?: number; size?: number }) =>
    http.get<any, ReviewSummary>(`/products/${productId}/reviews`, { params }),
  mine: (params: { page?: number; size?: number }) =>
    http.get<any, PageResult<Review>>('/reviews/mine', { params }),
  reply: (id: number, reply: string) => http.post(`/reviews/${id}/reply`, { reply })
}

export const categoryApi = {
  byShop: (shopId: number | string) => http.get<any, Category[]>('/categories', { params: { shopId } }),
  create: (payload: { shopId: number; name: string; sort?: number }) => http.post('/categories', payload),
  update: (id: number, payload: { name: string; sort?: number }) => http.put(`/categories/${id}`, payload),
  disable: (id: number) => http.delete(`/categories/${id}`)
}

export const staffApi = {
  byShop: (shopId: number | string) => http.get<any, Staff[]>('/staff', { params: { shopId } }),
  create: (payload: { shopId: number; phone: string; name: string; role: number }) => http.post('/staff', payload),
  disable: (id: number) => http.delete(`/staff/${id}`)
}

export const productApi = {
  manage: (params: { shopId?: number; page?: number; size?: number }) =>
    http.get<any, PageResult<any>>('/products/manage', { params }),
  create: (payload: { shopId: number; name: string; category: string; description?: string; mainImage?: string; skus: { name: string; price: number }[] }) =>
    http.post<any, any>('/products', payload),
  update: (id: number, payload: any) => http.put(`/products/${id}`, payload),
  toggle: (id: number, status: number) => http.post(`/products/${id}/status?status=${status}`),
  upload: (file: File) => {
    const form = new FormData()
    form.append('file', file)
    return http.post<any, { url: string }>('/files', form, { headers: { 'Content-Type': 'multipart/form-data' } })
  }
}

export const shopApi = {
  mine: () => http.get<any, Shop[]>('/shops/mine'),
  create: (payload: { name: string; address: string; longitude: number; latitude: number; logo?: string }) =>
    http.post<any, Shop>('/shops', payload),
  business: (shopId: number | string, status: number) => http.post(`/shops/${shopId}/business?status=${status}`)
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
  exportXlsx: (params: { status?: number; orderNo?: string; userId?: number }) =>
    http.get<any, Blob>(`${adminBase}/orders/export.xlsx`, { params, responseType: 'blob' }),
  sales: (days = 7) => http.get<any, SalesPoint[]>(`${adminBase}/stats/sales`, { params: { days } }),
  topProducts: (limit = 10) => http.get<any, TopProduct[]>(`${adminBase}/stats/top-products`, { params: { limit } }),

  verifyRecords: (params: { page?: number; size?: number }) =>
    http.get<any, PageResult<VerifyRecord>>(`${adminBase}/verify-records`, { params }),

  refunds: (params: { status?: number; page?: number; size?: number }) =>
    http.get<any, PageResult<Refund>>(`${adminBase}/refunds`, { params }),
  approveRefund: (refundNo: string) => http.post(`${adminBase}/refunds/${refundNo}/approve`),
  rejectRefund: (refundNo: string) => http.post(`${adminBase}/refunds/${refundNo}/reject`),

  bills: (params: { status?: number; page?: number; size?: number }) =>
    http.get<any, PageResult<Bill>>(`${adminBase}/settlement/bills`, { params }),
  settleBill: (billNo: string) => http.post(`${adminBase}/settlement/bills/${billNo}/settle`),

  reviews: (params: { status?: number; page?: number; size?: number }) =>
    http.get<any, PageResult<Review>>(`${adminBase}/reviews`, { params }),
  setReviewStatus: (id: number, visible: boolean) =>
    http.post(`${adminBase}/reviews/${id}/${visible ? 'show' : 'hide'}`),
  replyReview: (id: number, reply: string) => http.post(`/reviews/${id}/reply`, { reply })
}
