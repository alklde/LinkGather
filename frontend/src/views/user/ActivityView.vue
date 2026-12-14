<template>
  <div v-if="detail" class="activity-page">
    <div class="crumb"><router-link to="/m/home">首页</router-link> / <span>拼团详情</span></div>

    <div class="detail-grid">
      <div class="main-col">
        <div class="cover-strip">
          <div class="cover-emoji">{{ emoji }}</div>
          <div class="cover-copy">
            <span class="tag orange">到店自提 · {{ activity.targetMembers }} 人成团</span>
            <h1 class="hero-title">{{ activity.title }}</h1>
            <p class="muted">{{ activity.productName || '社区精选' }} · {{ activity.shopName || '邻集小店' }}</p>
          </div>
        </div>

        <div class="card stats-card">
          <div class="stat"><span>拼团价</span><b class="price">¥{{ money(activity.groupPrice) }}</b></div>
          <div class="stat"><span>原价</span><b class="strike">¥{{ money(activity.originPrice) }}</b></div>
          <div class="stat"><span>剩余库存</span><b>{{ detail.remainingStock }} / {{ activity.totalStock }}</b></div>
          <div class="stat"><span>距离结束</span><b class="timer">{{ left || '—' }}</b></div>
        </div>

        <div class="card">
          <h3 class="card-title">拼团信息</h3>
          <div class="info-grid">
            <div class="info"><span>活动状态</span><b>{{ activityStatusText(activity.status) }}</b></div>
            <div class="info"><span>成团人数</span><b>{{ activity.targetMembers }} 人</b></div>
            <div class="info" v-if="group"><span>当前进度</span><b>{{ group.memberCount }} / {{ group.targetMembers }} · {{ group.statusText }}</b></div>
            <div class="info"><span>开始时间</span><b>{{ dateTime(activity.startTime) }}</b></div>
            <div class="info"><span>截止时间</span><b>{{ dateTime(activity.endTime) }}</b></div>
            <div class="info"><span>自提方式</span><b>到店出示 6 位核销码</b></div>
          </div>
          <div class="progress">
            <div class="progress-bar"><i :style="{ width: progress + '%' }" /></div>
            <span class="muted">成团进度 {{ group?.memberCount || 0 }}/{{ activity.targetMembers }}</span>
          </div>
        </div>

        <div class="card">
          <h3 class="card-title">店铺与履约</h3>
          <div class="shop-row">
            <div class="shop-badge">{{ (activity.shopName || '邻').slice(0, 1) }}</div>
            <div>
              <b>{{ activity.shopName || '邻集小店' }}</b>
              <p class="muted">支付成功后生成核销码；团长备货后到店出示核销码即可自提。超时未成团自动原路退款。</p>
            </div>
          </div>
        </div>

        <div class="card">
          <div class="card-head">
            <h3 class="card-title">店铺评价</h3>
            <span class="muted" v-if="reviews?.count">★ {{ reviews.avgRating }} · {{ reviews.count }} 条</span>
            <span class="muted" v-else>暂无评价</span>
          </div>
          <div v-for="r in reviews?.page.records || []" :key="r.id" class="review-item">
            <div class="row">
              <el-rate :model-value="r.rating" disabled size="small" />
              <span class="muted price-small">{{ r.userNickname }}</span>
            </div>
            <p>{{ r.content || '用户未填写文字评价' }}</p>
            <div v-if="r.reply" class="review-reply">团长回复：{{ r.reply }}</div>
          </div>
          <div v-if="!reviews?.count" class="empty small">还没有评价，完成自提后可以来评价</div>
        </div>
      </div>

      <aside class="buy-col">
        <div class="buy-card">
          <div class="price-line">
            <span class="price"><small>¥</small>{{ money(activity.groupPrice) }}</span>
            <s class="muted">¥{{ money(activity.originPrice) }}</s>
          </div>
          <div class="buy-meta">
            <span>剩余 {{ detail.remainingStock }} 件</span>
            <span>{{ activity.targetMembers }} 人成团</span>
          </div>

          <div class="field">
            <label>购买数量</label>
            <el-input-number v-model="quantity" :min="1" :max="20" />
          </div>

          <div class="field" v-if="auth.isLoggedIn && coupons.length">
            <label>优惠券</label>
            <el-select v-model="couponIndex" style="width: 100%">
              <el-option :value="0" label="不使用优惠券" />
              <el-option v-for="(c, i) in coupons" :key="c.id" :value="i + 1" :label="`${c.title}（${couponText(c)}）`" />
            </el-select>
          </div>

          <div class="amount-row">
            <span class="muted">应付金额</span>
            <div>
              <span v-if="discount > 0" class="muted small">已优惠 ¥{{ money(discount) }}　</span>
              <span class="price total">¥{{ money(payable) }}</span>
            </div>
          </div>

          <el-button type="primary" size="large" class="buy-btn" :loading="submitting" :disabled="!canJoin" @click="join">
            {{ !detail.joinable ? joinTip : '立即拼团' }}
          </el-button>
          <el-button size="large" class="cart-btn" :disabled="!detail.joinable" @click="addCart">加入购物车</el-button>
          <ul class="guarantee">
            <li>支付成功后进入拼团，满员即自动成团</li>
            <li>超时未成团自动退款</li>
            <li>到店出示 6 位核销码完成自提</li>
          </ul>
        </div>
      </aside>
    </div>
  </div>
  <div v-else class="empty">加载拼团详情…</div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showFailToast, showSuccessToast } from 'vant'
import { activityApi, cartApi, couponApi, orderApi, reviewApi } from '../../api/modules'
import type { ActivityDetail, Group, ReviewSummary, UserCoupon } from '../../api/types'
import { useAuthStore } from '../../stores/auth'
import { activityStatusText, countdown, dateTime, money } from '../../utils/format'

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
const progress = computed(() => Math.min(100, Math.round(((group.value?.memberCount || 0) / (activity.value?.targetMembers || 1)) * 100)))
const emoji = computed(() => ['🥬', '🍎', '🫐', '🥩', '🍊'][Number(activity.value?.id || 0) % 5])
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

function couponText(c: UserCoupon) {
  return c.type === 1 ? `减 ¥${money(c.amount)}` : `${Number(c.discount) * 10} 折`
}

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
.crumb { font-size: 13px; color: var(--lg-muted); margin-bottom: 16px; }
.crumb a:hover { color: var(--lg-brand); }
.detail-grid { display: grid; grid-template-columns: minmax(0, 1fr) 360px; gap: 24px; align-items: start; }
.main-col { display: flex; flex-direction: column; gap: 16px; }
.cover-strip {
  display: flex; align-items: center; gap: 22px; padding: 28px;
  background: linear-gradient(120deg, #fff2e8, #fff 60%, #f1fff7);
  border: 1px solid #ffe4d5; border-radius: 20px;
}
.cover-emoji { width: 92px; height: 92px; border-radius: 22px; background: #fff; display: flex; align-items: center; justify-content: center; font-size: 48px; box-shadow: var(--lg-shadow); }
.cover-copy h1 { margin: 10px 0 6px; font-size: 30px; letter-spacing: -0.5px; }
.cover-copy p { margin: 0; font-size: 14px; }

.stats-card { display: grid; grid-template-columns: repeat(4, 1fr); gap: 16px; }
.stat { display: flex; flex-direction: column; gap: 6px; }
.stat span { color: var(--lg-muted); font-size: 12px; }
.stat b { font-size: 20px; }
.strike { text-decoration: line-through; color: #b9c0cb; font-weight: 400; }
.timer { color: var(--lg-brand); }
.card-title { margin: 0 0 14px; font-size: 18px; }
.card-head { display: flex; align-items: baseline; justify-content: space-between; gap: 12px; }
.info-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 16px; }
.info { display: flex; flex-direction: column; gap: 5px; }
.info span { color: var(--lg-muted); font-size: 12px; }
.info b { font-size: 14px; font-weight: 600; }
.progress { margin-top: 18px; display: flex; align-items: center; gap: 12px; }
.progress-bar { flex: 1; height: 8px; border-radius: 999px; background: #f1f2f5; overflow: hidden; }
.progress-bar i { display: block; height: 100%; border-radius: 999px; background: linear-gradient(90deg, #ffb088, #ff6b35); }
.shop-row { display: flex; gap: 14px; }
.shop-badge { width: 48px; height: 48px; border-radius: 14px; background: #fff1ea; color: var(--lg-brand); font-size: 20px; font-weight: 700; display: flex; align-items: center; justify-content: center; flex-shrink: 0; }
.shop-row p { margin: 6px 0 0; font-size: 13px; line-height: 1.7; }
.review-item { padding: 12px 0; border-top: 1px dashed var(--lg-line); }
.review-item p { margin: 8px 0 0; line-height: 1.7; font-size: 14px; }
.review-reply { margin-top: 8px; background: #f7f8fa; border-radius: 10px; padding: 10px 12px; font-size: 13px; color: #6b7280; }
.empty.small { padding: 20px 0; font-size: 13px; }

.buy-col { position: sticky; top: 92px; }
.buy-card { background: #fff; border-radius: 20px; padding: 26px; box-shadow: 0 14px 40px rgba(31, 35, 41, 0.1); }
.price-line { display: flex; align-items: baseline; gap: 10px; }
.price-line .price { font-size: 36px; }
.price { color: var(--lg-brand); font-weight: 800; }
.price small { font-size: 18px; }
.buy-meta { display: flex; justify-content: space-between; margin: 10px 0 18px; color: var(--lg-muted); font-size: 13px; }
.field { margin-bottom: 16px; }
.field label { display: block; font-size: 13px; color: var(--lg-muted); margin-bottom: 8px; }
.amount-row { display: flex; align-items: baseline; justify-content: space-between; padding: 16px 0; border-top: 1px dashed var(--lg-line); }
.amount-row .total { font-size: 26px; }
.small { font-size: 12px; }
.buy-btn { width: 100%; margin-top: 8px; }
.cart-btn { width: 100%; margin: 10px 0 0; }
.guarantee { margin: 18px 0 0; padding-left: 16px; color: var(--lg-muted); font-size: 12px; line-height: 1.9; }
@media (max-width: 960px) {
  .detail-grid { grid-template-columns: 1fr; }
  .buy-col { position: static; }
  .stats-card, .info-grid { grid-template-columns: repeat(2, 1fr); }
  .cover-copy h1 { font-size: 24px; }
}
</style>
