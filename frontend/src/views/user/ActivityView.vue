<template>
  <div v-if="detail">
    <div class="hero">
      <van-nav-bar left-arrow title="拼团详情" @click-left="$router.back()" :border="false" class="nav" />
      <div class="hero-body">
        <div class="hero-title">{{ activity.title }}</div>
        <div class="hero-sub">{{ activity.productName || '社区精选' }} · {{ activity.shopName || '邻集小店' }}</div>
        <div class="price-row">
          <span class="price price-large">¥{{ money(activity.groupPrice) }}</span>
          <span class="origin">原价 ¥{{ money(activity.originPrice) }}</span>
        </div>
      </div>
    </div>

    <div class="card stack">
      <div class="row">
        <span class="label">剩余库存</span>
        <span>{{ detail.remainingStock }} / {{ activity.totalStock }}</span>
      </div>
      <div class="row">
        <span class="label">成团人数</span>
        <span>{{ activity.targetMembers }} 人成团</span>
      </div>
      <div class="row" v-if="group">
        <span class="label">当前进度</span>
        <span>{{ group.memberCount }} / {{ group.targetMembers }} · {{ group.statusText }}</span>
      </div>
      <div class="row">
        <span class="label">活动截止</span>
        <span>{{ dateTime(activity.endTime) }}</span>
      </div>
      <div class="countdown" v-if="left">
        <span class="muted">距离结束</span>
        <span class="timer">{{ left }}</span>
      </div>
    </div>

    <div class="card">
      <div class="row">
        <span class="label">购买数量</span>
        <van-stepper v-model="quantity" :min="1" :max="20" />
      </div>
      <div class="row" v-if="auth.isLoggedIn && coupons.length">
        <span class="label">优惠券</span>
        <van-tabs v-model:active="couponIndex" shrink>
          <van-tab title="不使用" />
          <van-tab v-for="c in coupons" :key="c.id" :title="`${c.title}`" />
        </van-tabs>
      </div>
      <div class="row total-row">
        <span class="label">应付金额</span>
        <span>
          <span v-if="discount > 0" class="muted price-small" style="margin-right: 6px">已优惠 ¥{{ money(discount) }}</span>
          <span class="price price-large">¥{{ money(payable) }}</span>
        </span>
      </div>
    </div>

    <div class="card" v-if="reviews && reviews.count">
      <div class="row">
        <b>店铺评价</b>
        <span class="muted">★ {{ reviews.avgRating }} · {{ reviews.count }} 条</span>
      </div>
      <div v-for="r in reviews.page.records.slice(0, 3)" :key="r.id" class="review-item">
        <div class="row">
          <van-rate :model-value="r.rating" readonly :size="14" color="#ff6b35" />
          <span class="muted price-small">{{ r.userNickname }}</span>
        </div>
        <div class="review-content">{{ r.content || '用户未填写文字评价' }}</div>
        <div v-if="r.reply" class="review-reply">团长回复：{{ r.reply }}</div>
      </div>
    </div>

    <div class="actions">
      <van-button type="primary" block round size="large" :loading="submitting" :disabled="!canJoin" @click="join">
        {{ !detail.joinable ? joinTip : '立即拼团' }}
      </van-button>
      <van-button plain block round class="cart-btn" :disabled="!detail.joinable" @click="addCart">
        加入购物车
      </van-button>
      <div class="muted tip">支付成功后进入拼团，人数满员即成团；超时未成团自动退款。</div>
    </div>
  </div>
  <van-loading v-else class="center-loading" />
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showFailToast, showSuccessToast } from 'vant'
import { activityApi, cartApi, couponApi, orderApi, reviewApi } from '../../api/modules'
import type { ActivityDetail, Group, ReviewSummary, UserCoupon } from '../../api/types'
import { useAuthStore } from '../../stores/auth'
import { countdown, dateTime, money } from '../../utils/format'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const detail = ref<ActivityDetail | null>(null)
const group = ref<Group | null>(null)
const reviews = ref<ReviewSummary | null>(null)
const quantity = ref(1)
const coupons = ref<UserCoupon[]>([])
const couponIndex = ref(0)
const left = ref<string | null>(null)
const submitting = ref(false)
let timer: number | undefined

const activity = computed(() => detail.value!.activity)
const selectedCoupon = computed(() => (couponIndex.value > 0 ? coupons.value[couponIndex.value - 1] : null))
const gross = computed(() => Number(activity.value?.groupPrice || 0) * quantity.value)
const discount = computed(() => {
  const c = selectedCoupon.value
  if (!c) return 0
  const d = c.type === 1 ? Number(c.amount || 0) : gross.value * (1 - Number(c.discount || 1))
  return Math.min(Math.max(d, 0), gross.value)
})
const payable = computed(() => Math.max(gross.value - discount.value, 0))
const canJoin = computed(() => {
  if (!detail.value) return false
  if (!detail.value.joinable) return false
  return quantity.value >= 1
})
const joinTip = computed(() => {
  const a = detail.value?.activity
  if (!a) return ''
  if (a.status === 0) return '活动未开始'
  if (a.status === 2) return '活动已结束'
  if (a.status === 3) return '活动已停止'
  if ((detail.value?.remainingStock ?? 0) <= 0) return '已售罄'
  return '暂不可拼团'
})

async function load() {
  const id = route.params.id as string
  detail.value = await activityApi.detail(id)
  tick()
  timer = window.setInterval(tick, 1000)
  activityApi.group(id).then((g) => (group.value = g)).catch(() => (group.value = null))
  reviewApi.byShop(detail.value.activity.shopId, { page: 1, size: 3 })
    .then((res) => (reviews.value = res))
    .catch(() => (reviews.value = null))
  loadCoupons()
}

async function loadCoupons() {
  if (!auth.isLoggedIn || !detail.value) return
  coupons.value = await couponApi.available(detail.value.activity.shopId, gross.value).catch(() => [])
  couponIndex.value = 0
}

function tick() {
  left.value = countdown(detail.value?.activity.endTime)
}

async function addCart() {
  if (!auth.isLoggedIn) {
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  try {
    await cartApi.add(activity.value.id, quantity.value)
    showSuccessToast('已加入购物车')
  } catch (e: any) {
    showFailToast(e.message || '加入购物车失败')
  }
}

async function join() {
  if (!auth.isLoggedIn) {
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  submitting.value = true
  try {
    const created = await orderApi.submit(activity.value.id, quantity.value, selectedCoupon.value?.couponId)
    showSuccessToast('下单成功，请完成支付')
    router.push(`/m/orders/${created.orderNo}`)
  } catch (e: any) {
    showFailToast(e.message || '下单失败')
  } finally {
    submitting.value = false
  }
}

watch(quantity, () => loadCoupons())
onMounted(load)
onBeforeUnmount(() => window.clearInterval(timer))
</script>

<style scoped>
.hero { background: linear-gradient(135deg, #ff8a4c, #ff6b35); color: #fff; padding-bottom: 30px; }
.nav { background: transparent; }
.nav :deep(.van-nav-bar__title), .nav :deep(.van-icon) { color: #fff; }
.hero-body { padding: 8px 18px 0; }
.hero-title { font-size: 22px; font-weight: 700; }
.hero-sub { font-size: 13px; opacity: 0.9; margin-top: 6px; }
.price-row { margin-top: 16px; display: flex; align-items: baseline; gap: 10px; }
.price-row .price { color: #fff; }
.origin { color: rgba(255, 255, 255, 0.75); font-size: 12px; text-decoration: line-through; }
.card { margin-top: -18px; }
.card + .card { margin-top: 12px; }
.label { color: #8a919f; font-size: 13px; }
.countdown { display: flex; justify-content: space-between; align-items: center; border-top: 1px dashed #eef0f3; padding-top: 10px; }
.timer { color: #ff6b35; font-weight: 700; letter-spacing: 1px; }
.total-row { margin-top: 12px; }
.actions { padding: 20px 16px 0; }
.cart-btn { margin-top: 10px; }
.tip { font-size: 12px; text-align: center; margin-top: 12px; }
.center-loading { display: block; margin: 80px auto; }

.review-item { padding: 10px 0; border-top: 1px dashed #eee; }
.review-content { font-size: 14px; margin-top: 4px; line-height: 1.6; }
.review-reply { font-size: 13px; color: #8a919f; margin-top: 6px; background: #f7f8fa; border-radius: 8px; padding: 8px 10px; }
</style>
