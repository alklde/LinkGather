export interface PageResult<T> {
  total: number
  page: number
  size: number
  records: T[]
}

export interface User {
  id: number
  phone: string
  nickname: string
  avatar?: string
  bio?: string
  role: number
}

export interface LoginResponse {
  accessToken: string
  refreshToken: string
  expiresIn: number
  user: User
}

export interface Shop {
  id: number
  leaderId: number
  name: string
  logo?: string
  address: string
  longitude: number
  latitude: number
  status: number
  businessStatus: number
}

export interface Activity {
  id: number
  shopId: number
  productId: number
  skuId: number
  title: string
  groupPrice: number
  originPrice: number
  targetMembers: number
  totalStock: number
  startTime: string
  endTime: string
  status: number
  heat: number
  productName?: string
  shopName?: string
}

export interface ActivityDetail {
  activity: Activity
  remainingStock: number
  joinable: boolean
}

export interface Group {
  groupInstanceId: number
  activityId: number
  memberCount: number
  targetMembers: number
  status: number
  statusText: string
  deadline: string
}

export interface Order {
  orderNo: string
  batchNo?: string
  activityId: number
  quantity: number
  amount: number
  discountAmount?: number
  couponId?: number
  status: number
  statusText: string
  payTime?: string
  verifyCode?: string
  verifyTime?: string
  createTime?: string
}

export interface OrderCreated {
  orderNo: string
  payDeadline?: string
}

export interface PayResult {
  payNo: string
  orderNo: string
  amount: number
  paid: boolean
  groupStatus?: number
}

export interface CartItem {
  id: number
  activityId: number
  title: string
  skuId: number
  price: number
  quantity: number
  amount: number
  checked: boolean
  remainingStock: number
  joinable: boolean
}

export interface Cart {
  items: CartItem[]
  totalAmount: number
  checkedCount: number
}

export interface CheckoutResult {
  batchNo: string
  totalAmount: number
  orders: OrderCreated[]
}

export interface CreateActivityPayload {
  shopId: number
  productId: number
  skuId: number
  title: string
  groupPrice: number
  originPrice: number
  targetMembers: number
  totalStock: number
  startTime: string
  endTime: string
}

export interface Leader {
  id: number
  userId: number
  realName: string
  phone: string
  commissionRate: number
  status: number
}

export interface Refund {
  refundNo: string
  orderNo: string
  userId: number
  amount: number
  reason: string
  status: number
  statusText: string
  auditBy?: number
  auditTime?: string
  createTime?: string
}

export interface AdminOrder {
  orderNo: string
  batchNo?: string
  userId: number
  activityId: number
  groupInstanceId?: number
  skuId: number
  quantity: number
  amount: number
  discountAmount?: number
  couponId?: number
  status: number
  statusText: string
  payTime?: string
  verifyCode?: string
  verifyTime?: string
  closeTime?: string
  createTime?: string
}

export interface StatusCount {
  status: number
  statusText: string
  count: number
}

export interface Overview {
  totalUsers: number
  totalOrders: number
  todayOrders: number
  paidAmount: number
  runningActivities: number
  statusCounts: StatusCount[]
}

export interface Bill {
  billNo: string
  leaderId: number
  periodStart: string
  periodEnd: string
  orderCount: number
  totalAmount: number
  commissionRate: number
  commission: number
  status: number
  statusText: string
}

export interface VerifyRecord {
  id: number
  orderNo: string
  verifyCode: string
  operatorId: number
  createTime: string
}

export interface Review {
  id: number
  orderNo: string
  shopId: number
  productId: number
  activityId: number
  userNickname: string
  rating: number
  content: string
  images?: string
  anonymous: boolean
  reply?: string
  replyTime?: string
  status: number
  createTime?: string
}

export interface ReviewSummary {
  avgRating: number
  count: number
  page: PageResult<Review>
}

export interface Category {
  id: number
  shopId: number
  name: string
  sort: number
  status: number
}

export interface Staff {
  id: number
  userId: number
  shopId: number
  name: string
  role: number
  status: number
  createTime?: string
}

export interface SalesPoint {
  date: string
  orderCount: number
  amount: number
}

export interface TopProduct {
  productId: number
  name: string
  orderCount: number
  amount: number
}


export interface Note {
  id: number
  userId: number
  title: string
  content: string
  images: string[]
  authorName: string
  authorAvatar?: string
  shopId?: number
  activityId?: number
  likeCount: number
  favoriteCount: number
  commentCount: number
  viewCount: number
  liked: boolean
  favorited: boolean
  createTime: string
}

export interface NoteComment {
  id: number
  userId: number
  nickname: string
  avatar?: string
  content: string
  createTime: string
}

export interface Action { active: boolean; count: number }

export interface UserProfile {
  id: number
  nickname: string
  avatar?: string
  bio?: string
  noteCount: number
  followerCount: number
  followingCount: number
  followed: boolean
  self: boolean
}

export interface Coupon {
  id: number
  shopId?: number
  title: string
  type: number
  threshold: number
  amount?: number
  discount?: number
  stock: number
  total: number
  beginTime: string
  endTime: string
  claimed: boolean
}

export interface UserCoupon {
  id: number
  couponId: number
  title: string
  type: number
  threshold: number
  amount?: number
  discount?: number
  shopId?: number
  status: number
  statusText: string
  orderNo?: string
  expireTime: string
}

export interface Address {
  id: number
  receiver: string
  phone: string
  province?: string
  city?: string
  district?: string
  detail: string
  isDefault: boolean
}
