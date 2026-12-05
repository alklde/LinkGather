<template>
  <div v-if="order">
    <van-nav-bar title="订单详情" left-arrow :border="false" @click-left="$router.back()" />
    <div class="status-banner" :class="`status-${order.status}`">
      <div class="status-text">{{ order.statusText }}</div>
      <div class="status-sub">{{ statusHint }}</div>
    </div>

    <div v-if="order.verifyCode" class="card verify-card">
      <div class="muted">到店核销码</div>
      <div class="verify-code">{{ order.verifyCode }}</div>
      <div class="muted price-small">向团长出示此 6 位数字完成核销</div>
    </div>

    <div class="card stack">
      <div class="row"><span class="label">订单号</span><span>{{ order.orderNo }}</span></div>
      <div class="row" v-if="order.batchNo"><span class="label">批次号</span><span>{{ order.batchNo }}</span></div>
      <div class="row"><span class="label">金额</span><span class="price">¥{{ money(order.amount) }}</span></div>
      <div class="row"><span class="label">数量</span><span>{{ order.quantity }}</span></div>
      <div class="row"><span class="label">创建时间</span><span>{{ dateTime(order.createTime) }}</span></div>
      <div class="row" v-if="order.payTime"><span class="label">支付时间</span><span>{{ dateTime(order.payTime) }}</span></div>
      <div class="row" v-if="order.verifyTime"><span class="label">核销时间</span><span>{{ dateTime(order.verifyTime) }}</span></div>
    </div>

    <div class="actions" v-if="order.status === 0 || order.status === 1">
      <van-button v-if="order.status === 0" plain round @click="cancel">取消订单</van-button>
      <van-button v-if="order.status === 1" plain round type="warning" @click="refundShow = true">申请退款</van-button>
      <van-button v-if="order.status === 0" type="primary" round :loading="paying" @click="pay">立即支付</van-button>
    </div>

    <van-popup v-model:show="refundShow" position="bottom" round :style="{ padding: '20px 16px 28px' }">
      <div class="refund-title">申请退款</div>
      <div class="muted price-small">仅已支付且未核销的订单可退款，提交后由平台管理员审核。</div>
      <van-field v-model="reason" type="textarea" rows="3" maxlength="200" show-word-limit placeholder="退款原因（选填）" class="refund-field" />
      <van-button type="primary" block round :loading="refunding" @click="submitRefund">提交申请</van-button>
    </van-popup>
  </div>
  <van-loading v-else class="center-loading" />
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { showConfirmDialog, showFailToast, showSuccessToast } from 'vant'
import { orderApi } from '../../api/modules'
import type { Order } from '../../api/types'
import { dateTime, money } from '../../utils/format'

const route = useRoute()
const order = ref<Order | null>(null)
const paying = ref(false)
const refunding = ref(false)
const refundShow = ref(false)
const reason = ref('')

const statusHint = computed(() => {
  switch (order.value?.status) {
    case 0: return '请在活动结束前完成支付'
    case 1: return '支付成功，等待成团后到店自提'
    case 2: return '已核销，交易完成'
    case 3: return '订单已取消，库存已回滚'
    case 4: return '订单已退款'
    default: return ''
  }
})

async function load() {
  const orderNo = route.params.orderNo as string
  // 下单是异步落库的：刚创建时可能查不到，短暂重试几次
  for (let i = 0; i < 20; i++) {
    try {
      order.value = await orderApi.detail(orderNo)
      return
    } catch (e: any) {
      if (i === 19) {
        showFailToast(e.message || '订单加载失败')
        return
      }
      await new Promise((r) => setTimeout(r, 300))
    }
  }
}

async function pay() {
  paying.value = true
  try {
    const result = await orderApi.pay(order.value!.orderNo)
    showSuccessToast(result.paid ? '支付成功' : '订单状态已变化')
    await load()
  } catch (e: any) {
    showFailToast(e.message || '支付失败')
  } finally {
    paying.value = false
  }
}

async function cancel() {
  try {
    await showConfirmDialog({ title: '取消订单', message: '取消后库存会回滚，确定取消？' })
  } catch {
    return
  }
  try {
    await orderApi.cancel(order.value!.orderNo)
    showSuccessToast('已取消')
    await load()
  } catch (e: any) {
    showFailToast(e.message || '取消失败')
  }
}

async function submitRefund() {
  refunding.value = true
  try {
    await orderApi.refund(order.value!.orderNo, reason.value)
    refundShow.value = false
    reason.value = ''
    showSuccessToast('退款申请已提交，等待审核')
  } catch (e: any) {
    showFailToast(e.message || '提交失败')
  } finally {
    refunding.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.status-banner { padding: 26px 18px; color: #fff; background: #ff6b35; }
.status-banner.status-1 { background: #ff6b35; }
.status-banner.status-2 { background: #07c160; }
.status-banner.status-3 { background: #8a919f; }
.status-banner.status-4 { background: #ee0a24; }
.status-text { font-size: 22px; font-weight: 700; }
.status-sub { font-size: 13px; opacity: 0.9; margin-top: 6px; }
.verify-card { text-align: center; }
.verify-code { font-size: 40px; letter-spacing: 8px; font-weight: 700; color: #ff6b35; margin: 8px 0; }
.label { color: #8a919f; font-size: 13px; }
.actions { display: flex; gap: 12px; padding: 8px 16px 24px; }
.actions .van-button { flex: 1; }
.refund-title { font-size: 17px; font-weight: 600; margin-bottom: 6px; }
.refund-field { background: #f7f8fa; border-radius: 8px; margin: 12px 0; padding: 8px; }
.center-loading { display: block; margin: 80px auto; }
</style>
