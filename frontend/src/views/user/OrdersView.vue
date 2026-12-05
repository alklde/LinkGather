<template>
  <div>
    <van-nav-bar title="我的订单" :border="false" />
    <van-tabs v-model:active="active" @change="onTab">
      <van-tab v-for="tab in tabs" :key="tab.label" :title="tab.label" :name="tab.value" />
    </van-tabs>

    <van-empty v-if="!loading && !orders.length" description="暂无订单" />
    <div v-else class="order-list">
      <div v-for="order in orders" :key="order.orderNo" class="card order-card">
        <div class="row">
          <span class="muted price-small">{{ dateTime(order.createTime) }}</span>
          <van-tag :type="tagType(order.status)">{{ order.statusText }}</van-tag>
        </div>
        <div class="order-main" @click="open(order)">
          <div>
            <div class="title">拼团订单</div>
            <div class="muted price-small">{{ order.orderNo }}</div>
            <div class="muted price-small">数量 {{ order.quantity }} · 活动 #{{ order.activityId }}</div>
          </div>
          <div class="price">¥{{ money(order.amount) }}</div>
        </div>
        <div class="order-actions">
          <van-button v-if="order.status === 0" size="small" plain @click="cancel(order)">取消订单</van-button>
          <van-button v-if="order.status === 0" size="small" type="primary" @click="pay(order)">去支付</van-button>
          <van-button size="small" plain @click="open(order)">查看详情</van-button>
        </div>
      </div>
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

function onTab() {
  load()
}

function tagType(status: number) {
  return ({ 0: 'warning', 1: 'primary', 2: 'success', 3: 'default', 4: 'danger' } as Record<number, string>)[status] as any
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
.order-list { padding: 4px 0 16px; }
.order-card { margin-bottom: 10px; }
.order-main { display: flex; justify-content: space-between; align-items: center; margin: 10px 0; }
.title { font-size: 15px; font-weight: 600; margin-bottom: 4px; }
.order-actions { display: flex; justify-content: flex-end; gap: 8px; border-top: 1px solid #f2f3f5; padding-top: 10px; }
</style>
