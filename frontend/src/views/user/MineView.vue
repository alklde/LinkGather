<template>
  <div>
    <div class="profile">
      <div class="avatar">{{ (auth.user?.nickname || '邻').slice(0, 1) }}</div>
      <div>
        <div class="name">{{ auth.user?.nickname || '邻集用户' }}</div>
        <div class="phone">{{ auth.user?.phone }}</div>
      </div>
      <van-tag v-if="auth.isAdmin" type="warning" class="role-tag">平台管理员</van-tag>
    </div>

    <div class="card leader-card">
      <div class="row">
        <div class="leader-title">团长中心</div>
        <van-tag v-if="leader" :type="leaderTagType" round>{{ leaderStatusText(leader.status) }}</van-tag>
      </div>
      <template v-if="leader">
        <div class="row info-row"><span class="label">真实姓名</span><span>{{ leader.realName }}</span></div>
        <div class="row info-row"><span class="label">分佣比例</span><span>{{ (Number(leader.commissionRate) * 100).toFixed(1) }}%</span></div>
        <div class="muted price-small hint">
          {{ leader.status === 1 ? '已具备开团权限，可在商家端创建店铺、商品与活动。' : leader.status === 0 ? '申请已提交，等待平台管理员审核。' : '申请被驳回，可修改后重新申请。' }}
        </div>
      </template>
      <template v-else>
        <div class="muted price-small hint">申请成为团长后，可开团并获得订单分佣。</div>
        <van-field v-model="applyName" label="真实姓名" placeholder="请输入真实姓名" maxlength="20" />
        <van-field v-model="applyPhone" label="联系手机" placeholder="请输入手机号" maxlength="11" />
        <van-button type="primary" block round size="small" :loading="applying" @click="apply">提交申请</van-button>
      </template>
    </div>

    <div class="card">
      <div class="row"><div class="leader-title">我的退款申请</div></div>
      <van-empty v-if="!refunds.length" description="暂无退款记录" image-size="60" />
      <div v-for="r in refunds" :key="r.refundNo" class="refund-row">
        <div>
          <div class="price-small">{{ r.orderNo }}</div>
          <div class="muted price-small">{{ dateTime(r.createTime) }}</div>
        </div>
        <div class="right">
          <div class="price">¥{{ money(r.amount) }}</div>
          <van-tag :type="r.status === 1 ? 'success' : r.status === 2 ? 'danger' : 'warning'">{{ r.statusText }}</van-tag>
        </div>
      </div>
    </div>

    <div class="card menu">
      <van-cell title="我的主页" is-link :to="`/m/users/${auth.user?.id}`" />
      <van-cell title="个人资料" is-link to="/m/profile" />
      <van-cell title="我的优惠券" is-link to="/m/coupons" />
      <van-cell title="收货地址" is-link to="/m/addresses" />
      <van-cell v-if="auth.isAdmin" title="进入平台管理后台" is-link to="/admin/dashboard" />
      <van-cell title="退出登录" is-link @click="logout" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { showFailToast, showSuccessToast } from 'vant'
import { leaderApi, refundApi } from '../../api/modules'
import type { Leader, Refund } from '../../api/types'
import { useAuthStore } from '../../stores/auth'
import { dateTime, leaderStatusText, money } from '../../utils/format'

const router = useRouter()
const auth = useAuthStore()

const leader = ref<Leader | null>(null)
const refunds = ref<Refund[]>([])
const applyName = ref('')
const applyPhone = ref('')
const applying = ref(false)

const leaderTagType = computed(() => (leader.value?.status === 1 ? 'success' : leader.value?.status === 2 ? 'danger' : 'warning'))

async function load() {
  leader.value = await leaderApi.me().catch(() => null)
  const page = await refundApi.mine({ page: 1, size: 5 }).catch(() => ({ records: [] as Refund[] }))
  refunds.value = page.records || []
}

async function apply() {
  if (!applyName.value.trim()) return showFailToast('请输入真实姓名')
  if (!/^1[3-9]\d{9}$/.test(applyPhone.value)) return showFailToast('请输入正确手机号')
  applying.value = true
  try {
    leader.value = await leaderApi.apply(applyName.value.trim(), applyPhone.value)
    showSuccessToast('申请已提交，等待审核')
  } catch (e: any) {
    showFailToast(e.message || '申请失败')
  } finally {
    applying.value = false
  }
}

async function logout() {
  await auth.logout()
  router.replace('/login')
}

onMounted(() => {
  applyPhone.value = ''
  load()
})
</script>

<style scoped>
.profile {
  background: linear-gradient(135deg, #ff8a4c, #ff6b35); color: #fff;
  padding: 30px 18px; display: flex; align-items: center; gap: 14px; position: relative;
}
.avatar {
  width: 56px; height: 56px; border-radius: 50%; background: rgba(255, 255, 255, 0.22);
  display: flex; align-items: center; justify-content: center; font-size: 24px; font-weight: 700;
}
.name { font-size: 18px; font-weight: 600; }
.phone { font-size: 12px; opacity: 0.85; margin-top: 4px; }
.role-tag { position: absolute; right: 18px; top: 18px; }
.leader-title { font-size: 15px; font-weight: 600; }
.info-row { margin-top: 10px; font-size: 13px; }
.label { color: #8a919f; }
.hint { margin: 8px 0 10px; }
.refund-row { display: flex; justify-content: space-between; align-items: center; padding: 8px 0; border-bottom: 1px solid #f4f5f7; }
.refund-row:last-child { border-bottom: none; }
.right { text-align: right; }
.menu { padding: 0; overflow: hidden; }
</style>
