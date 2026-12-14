<template>
  <div class="mine-page">
    <div class="mine-grid">
      <aside class="profile-card">
        <div class="avatar">{{ (auth.user?.nickname || '邻').slice(0, 1) }}</div>
        <h2>{{ auth.user?.nickname || '邻集用户' }}</h2>
        <p class="muted">{{ auth.user?.phone }}</p>
        <p class="bio muted">{{ auth.user?.bio || '还没有简介，去个人资料写两句吧' }}</p>
        <div class="profile-actions">
          <router-link class="ghost-btn" to="/m/profile">编辑资料</router-link>
          <router-link class="ghost-btn" :to="`/m/users/${auth.user?.id}`">我的主页</router-link>
        </div>
        <div class="links">
          <router-link to="/m/coupons">我的优惠券 <span>→</span></router-link>
          <router-link to="/m/addresses">收货地址 <span>→</span></router-link>
          <router-link v-if="auth.isAdmin" to="/admin/dashboard">平台管理后台 <span>→</span></router-link>
        </div>
        <button class="logout" @click="logout">退出登录</button>
      </aside>

      <main class="mine-main">
        <div class="card leader-banner">
          <div>
            <span class="tag orange">团长中心</span>
            <h3>{{ leaderTitle }}</h3>
            <p class="muted">{{ leaderHint }}</p>
          </div>
          <div class="leader-right">
            <span v-if="leader" class="tag" :class="leader.status === 1 ? 'green' : leader.status === 2 ? 'gray' : 'orange'">{{ leaderStatusText(leader.status) }}</span>
            <router-link class="primary-btn" to="/m/leader">{{ leader?.status === 1 ? '进入工作台' : '去申请' }}</router-link>
          </div>
        </div>

        <div class="card">
          <div class="card-head">
            <h3>最近订单</h3>
            <router-link class="link" to="/m/orders">全部订单 →</router-link>
          </div>
          <div v-if="!orders.length" class="empty small">还没有订单</div>
          <div v-for="o in orders" :key="o.orderNo" class="order-row" @click="$router.push(`/m/orders/${o.orderNo}`)">
            <div>
              <b># {{ o.orderNo }}</b>
              <div class="muted small">{{ dateTime(o.createTime) }} · {{ o.quantity }} 件</div>
            </div>
            <div class="order-right">
              <span class="price">¥{{ money(o.amount) }}</span>
              <span class="tag" :class="o.status === 2 ? 'green' : o.status === 3 ? 'gray' : 'orange'">{{ o.statusText }}</span>
            </div>
          </div>
        </div>

        <div class="card">
          <div class="card-head"><h3>退款申请</h3><span class="muted small">最多展示 5 条</span></div>
          <div v-if="!refunds.length" class="empty small">暂无退款记录</div>
          <div v-for="r in refunds" :key="r.refundNo" class="order-row">
            <div>
              <b class="small">{{ r.orderNo }}</b>
              <div class="muted small">{{ dateTime(r.createTime) }}</div>
            </div>
            <div class="order-right">
              <span class="price">¥{{ money(r.amount) }}</span>
              <el-tag :type="r.status === 1 ? 'success' : r.status === 2 ? 'danger' : 'warning'" size="small">{{ r.statusText }}</el-tag>
            </div>
          </div>
        </div>
      </main>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { leaderApi, orderApi, refundApi } from '../../api/modules'
import type { Leader, Order, Refund } from '../../api/types'
import { useAuthStore } from '../../stores/auth'
import { dateTime, leaderStatusText, money } from '../../utils/format'

const router = useRouter()
const auth = useAuthStore()
const leader = ref<Leader | null>(null)
const refunds = ref<Refund[]>([])
const orders = ref<Order[]>([])

const leaderTitle = computed(() => {
  if (!leader.value) return '申请成为团长，开自己的团'
  if (leader.value.status === 1) return '你的团长工作台已就绪'
  if (leader.value.status === 0) return '团长申请审核中'
  return '申请被驳回，可重新提交'
})
const leaderHint = computed(() => {
  if (!leader.value) return '创建店铺、上架商品、发起拼团，订单核销后按比例分佣。'
  if (leader.value.status === 1) return `已开店，分佣比例 ${(Number(leader.value.commissionRate) * 100).toFixed(1)}%，可创建商品与拼团。`
  if (leader.value.status === 0) return '平台管理员审核通过后即可开店开团。'
  return '请补全资料后重新申请。'
})

async function load() {
  const [l, refundPage, orderPage] = await Promise.all([
    leaderApi.me().catch(() => null),
    refundApi.mine({ page: 1, size: 5 }).catch(() => ({ records: [] as Refund[] })),
    orderApi.page({ page: 1, size: 5 }).catch(() => ({ records: [] as Order[] }))
  ])
  leader.value = l
  refunds.value = refundPage.records || []
  orders.value = orderPage.records || []
}

async function logout() {
  await auth.logout()
  router.replace('/login')
}

onMounted(load)
</script>

<style scoped>
.mine-grid { display: grid; grid-template-columns: 320px minmax(0, 1fr); gap: 24px; align-items: start; }
.profile-card { background: #fff; border-radius: 20px; padding: 28px; box-shadow: var(--lg-shadow); position: sticky; top: 92px; text-align: center; }
.avatar { width: 76px; height: 76px; border-radius: 50%; margin: 0 auto 14px; background: linear-gradient(135deg, #ffb088, #ff6b35); color: #fff; font-size: 30px; font-weight: 800; display: flex; align-items: center; justify-content: center; }
.profile-card h2 { margin: 0; font-size: 20px; }
.profile-card p { margin: 6px 0 0; font-size: 13px; }
.bio { margin-top: 10px !important; line-height: 1.7; }
.profile-actions { display: flex; gap: 10px; margin: 18px 0; }
.ghost-btn { flex: 1; border: 1px solid var(--lg-line); border-radius: 10px; padding: 9px 0; font-size: 13px; color: #374151; }
.ghost-btn:hover { border-color: var(--lg-brand); color: var(--lg-brand); }
.links { border-top: 1px solid var(--lg-line); padding-top: 10px; }
.links a { display: flex; justify-content: space-between; padding: 10px 2px; font-size: 14px; color: #374151; }
.links a:hover { color: var(--lg-brand); }
.logout { width: 100%; margin-top: 12px; border: 0; background: #f7f8fa; border-radius: 10px; padding: 10px; color: #6b7280; cursor: pointer; }
.logout:hover { background: #fef2f2; color: #dc2626; }

.mine-main { display: flex; flex-direction: column; gap: 16px; }
.leader-banner { display: flex; align-items: center; justify-content: space-between; gap: 20px; background: linear-gradient(120deg, #fff6f0, #fff); border: 1px solid #ffe3d5; }
.leader-banner h3 { margin: 10px 0 6px; font-size: 20px; }
.leader-banner p { margin: 0; font-size: 13px; }
.leader-right { display: flex; align-items: center; gap: 12px; flex-shrink: 0; }
.primary-btn { background: var(--lg-brand); color: #fff; padding: 10px 20px; border-radius: 10px; font-size: 14px; font-weight: 600; }
.card-head { display: flex; align-items: baseline; justify-content: space-between; margin-bottom: 8px; }
.card-head h3 { margin: 0; font-size: 17px; }
.order-row { display: flex; justify-content: space-between; align-items: center; padding: 12px 0; border-top: 1px dashed var(--lg-line); cursor: pointer; }
.order-row:first-of-type { border-top: 0; }
.order-row b { font-size: 13px; font-weight: 600; }
.order-row .small { font-size: 12px; }
.order-right { display: flex; align-items: center; gap: 12px; }
.link { color: var(--lg-brand); font-size: 13px; }
.empty.small { padding: 20px 0; font-size: 13px; }
@media (max-width: 900px) { .mine-grid { grid-template-columns: 1fr; } .profile-card { position: static; } .leader-banner { flex-direction: column; align-items: flex-start; } }
</style>
