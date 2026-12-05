<template>
  <div>
    <van-nav-bar title="购物车" :border="false" />
    <van-empty v-if="!loading && !cart.items.length" description="购物车还是空的">
      <van-button round type="primary" size="small" @click="$router.push('/m/home')">去逛逛</van-button>
    </van-empty>

    <div v-else class="cart-list">
      <div v-for="item in cart.items" :key="item.id" class="card cart-item">
        <div class="row top">
          <van-checkbox :model-value="item.checked" @change="(checked: boolean) => toggle(item, checked)" />
          <div class="grow">
            <div class="title">{{ item.title }}</div>
            <div class="muted price-small">库存 {{ item.remainingStock }}</div>
          </div>
          <van-button size="mini" plain type="danger" @click="remove(item)">删除</van-button>
        </div>
        <div class="row bottom">
          <span class="price">¥{{ money(item.price) }}</span>
          <van-stepper :model-value="item.quantity" :min="1" :max="20" @change="(q: number) => changeQty(item, q)" />
        </div>
      </div>
    </div>

    <div class="footer-bar">
      <div>
        <div class="muted price-small">已选 {{ cart.checkedCount }} 件</div>
        <div>合计 <span class="price price-large">¥{{ money(cart.totalAmount) }}</span></div>
      </div>
      <van-button type="primary" round :disabled="!cart.checkedCount" :loading="checkingOut" @click="checkout">
        去结算
      </van-button>
    </div>

    <van-dialog v-model:show="payDialog" title="结算成功" show-cancel-button
                cancel-button-text="稍后支付" confirm-button-text="立即支付" @confirm="payAll">
      <div class="paid-box">
        <div class="muted">共 {{ created?.orders.length || 0 }} 个活动订单，合计</div>
        <div class="price price-large">¥{{ money(created?.totalAmount || 0) }}</div>
        <div class="muted price-small">按活动拆单，共用批次号 {{ created?.batchNo }}</div>
      </div>
    </van-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { showConfirmDialog, showFailToast, showSuccessToast } from 'vant'
import { cartApi, orderApi } from '../../api/modules'
import type { Cart, CartItem, CheckoutResult } from '../../api/types'
import { money } from '../../utils/format'

const router = useRouter()
const cart = ref<Cart>({ items: [], totalAmount: 0, checkedCount: 0 })
const loading = ref(true)
const checkingOut = ref(false)
const payDialog = ref(false)
const created = ref<CheckoutResult | null>(null)

async function load() {
  loading.value = true
  try {
    cart.value = await cartApi.list()
  } finally {
    loading.value = false
  }
}

async function toggle(item: CartItem, checked: boolean) {
  try {
    await cartApi.update(item.id, { checked: checked ? 1 : 0 })
    await load()
  } catch (e: any) {
    showFailToast(e.message || '更新失败')
  }
}

async function changeQty(item: CartItem, quantity: number) {
  try {
    await cartApi.update(item.id, { quantity })
    await load()
  } catch (e: any) {
    showFailToast(e.message || '更新失败')
  }
}

async function remove(item: CartItem) {
  try {
    await showConfirmDialog({ title: '删除商品', message: `确定从购物车移除「${item.title}」？` })
  } catch {
    return
  }
  await cartApi.remove(item.id)
  await load()
}

async function checkout() {
  checkingOut.value = true
  try {
    created.value = await cartApi.checkout()
    payDialog.value = true
    await load()
  } catch (e: any) {
    showFailToast(e.message || '结算失败')
  } finally {
    checkingOut.value = false
  }
}

async function payAll() {
  const batchNo = created.value?.batchNo
  if (!batchNo) return
  let results: any[] = []
  // 订单是异步落库的：稍等并重试，直到批次内订单都被支付
  for (let i = 0; i < 6; i++) {
    try {
      results = await orderApi.payBatch(batchNo)
    } catch (e: any) {
      if (i === 5) {
        showFailToast(e.message || '支付失败')
        return
      }
    }
    if (results.length >= (created.value?.orders.length || 0)) break
    await new Promise((r) => setTimeout(r, 400))
  }
  showSuccessToast('支付成功，已进入拼团')
  router.push('/m/orders')
}

onMounted(load)
</script>

<style scoped>
.cart-list { padding-bottom: 92px; }
.cart-item { margin-bottom: 10px; }
.top { align-items: flex-start; }
.grow { flex: 1; margin-left: 10px; }
.title { font-size: 14px; font-weight: 600; }
.bottom { margin-top: 10px; }
.footer-bar {
  position: fixed; bottom: 55px; left: 50%; transform: translateX(-50%);
  width: 100%; max-width: 480px; background: #fff; padding: 10px 16px;
  display: flex; align-items: center; justify-content: space-between;
  box-shadow: 0 -2px 10px rgba(31, 35, 41, 0.06);
  z-index: 10;
}
.paid-box { padding: 20px 16px; text-align: center; }
</style>
