<template>
  <div class="orders-page">
    <div class="page-head">
      <div><div class="kicker">ORDERS</div><h1>我的订单</h1><p>支付、取消、查看核销码，都在这里。</p></div>
      <div class="tabs">
        <button v-for="tab in tabs" :key="tab.label" :class="{ on: active === tab.value }" @click="switchTab(tab.value)">{{ tab.label }}</button>
      </div>
    </div>

    <div v-if="loading" class="empty">加载订单…</div>
    <div v-else-if="!orders.length" class="empty card">暂无订单，<router-link class="link" to="/m/home">去逛逛 →</router-link></div>
    <div v-else class="order-grid">
      <article v-for="order in orders" :key="order.orderNo" class="order-card">
        <div class="order-top">
          <span class="muted small">{{ dateTime(order.createTime) }}</span>
          <el-tag :type="tagType(order.status)" size="small">{{ order.statusText }}</el-tag>
        </div>
        <div class="order-main" @click="open(order)">
          <div>
            <b>拼团订单</b>
            <div class="muted small">{{ order.orderNo }}</div>
            <div class="muted small">数量 {{ order.quantity }} · 活动 #{{ order.activityId }}</div>
          </div>
          <div class="amount">
            <span class="price">¥{{ money(order.amount) }}</span>
            <span v-if="Number(order.discountAmount) > 0" class="muted small">已优惠 ¥{{ money(order.discountAmount) }}</span>
          </div>
        </div>
        <div class="order-actions">
          <el-button v-if="order.status === 0" size="small" @click="cancel(order)">取消订单</el-button>
          <el-button v-if="order.status === 0" size="small" type="primary" @click="pay(order)">去支付</el-button>
          <el-button size="small" plain @click="open(order)">查看详情</el-button>
        </div>
      </article>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { showConfirmDialog, showFailToast, showSuccessToast } from 'vant'
import { orderApi } from '../../api/modules'
import type { Order } from '../../api/types'
import { dateTime, money } from '../../utils/format'

const router = useRouter()
const tabs = [
  { label: '全部', value: 'all' },
  { label: '待支付', value: 0 },
  { label: '待自提', value: 1 },
  { label: '已核销', value: 2 },
  { label: '已取消', value: 3 },
  { label: '已退款', value: 4 }
]
const active = ref<string | number>('all')
const orders = ref<Order[]>([])
const loading = ref(true)

async function load() {
  loading.value = true
  try {
    const status = active.value === 'all' ? undefined : Number(active.value)
    const page = await orderApi.page({ status, page: 1, size: 50 })
    orders.value = page.records || []
  } finally {
    loading.value = false
  }
}

function switchTab(value: string | number) {
  active.value = value
  load()
}

function tagType(status: number) {
  return ({ 0: 'warning', 1: 'primary', 2: 'success', 3: 'info', 4: 'danger' } as Record<number, string>)[status] || 'info'
}

function open(order: Order) {
  router.push(`/m/orders/${order.orderNo}`)
}

async function pay(order: Order) {
  try {
    const result = await orderApi.pay(order.orderNo)
    showSuccessToast(result.paid ? '支付成功' : '订单状态已变化')
    await load()
  } catch (e: any) {
    showFailToast(e.message || '支付失败')
  }
}

async function cancel(order: Order) {
  try {
    await showConfirmDialog({ title: '取消订单', message: '取消后库存会回滚，确定取消？' })
  } catch {
    return
  }
  try {
    await orderApi.cancel(order.orderNo)
    showSuccessToast('已取消')
    await load()
  } catch (e: any) {
    showFailToast(e.message || '取消失败')
  }
}

onMounted(load)
</script>

<style scoped>
.tabs { display: flex; gap: 6px; background: #fff; border: 1px solid var(--lg-line); border-radius: 12px; padding: 4px; flex-wrap: wrap; }
.tabs button { border: 0; background: transparent; padding: 8px 14px; border-radius: 9px; cursor: pointer; font-size: 13px; color: #4b5563; }
.tabs button.on { background: var(--lg-brand); color: #fff; }
.order-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 16px; }
.order-card { background: #fff; border-radius: 16px; padding: 20px; box-shadow: var(--lg-shadow); }
.order-top { display: flex; justify-content: space-between; align-items: center; }
.order-main { display: flex; justify-content: space-between; align-items: flex-start; margin: 14px 0; cursor: pointer; }
.order-main b { display: block; margin-bottom: 6px; }
.order-main .small { font-size: 12px; }
.amount { display: flex; flex-direction: column; align-items: flex-end; gap: 4px; }
.amount .price { font-size: 22px; }
.order-actions { display: flex; justify-content: flex-end; gap: 8px; border-top: 1px dashed var(--lg-line); padding-top: 12px; }
.small { font-size: 12px; }
.link { color: var(--lg-brand); }
@media (max-width: 800px) { .order-grid { grid-template-columns: 1fr; } }
</style>
