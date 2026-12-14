<template>
  <div class="cart-page">
    <div class="page-head">
      <div><div class="kicker">CART</div><h1>购物车</h1><p>按活动自动拆单，并使用同一批次号统一支付。</p></div>
      <router-link class="muted link" to="/m/home">继续逛逛 →</router-link>
    </div>

    <div v-if="loading" class="empty">加载购物车…</div>
    <div v-else-if="!cart.items.length" class="empty card">
      购物车还是空的，<router-link class="link" to="/m/home">去挑几件好物 →</router-link>
    </div>

    <div v-else class="cart-grid">
      <div class="cart-list">
        <div v-for="item in cart.items" :key="item.id" class="cart-item">
          <el-checkbox :model-value="item.checked" @change="(v: any) => toggle(item, !!v)" />
          <div class="thumb">{{ emoji(item.activityId) }}</div>
          <div class="cart-info">
            <b>{{ item.title }}</b>
            <span class="muted">库存 {{ item.remainingStock }} · {{ item.joinable ? '可拼团' : '暂不可拼团' }}</span>
            <span class="price">¥{{ money(item.price) }}</span>
          </div>
          <el-input-number :model-value="item.quantity" :min="1" :max="20" size="small" @change="(q: any) => changeQty(item, Number(q))" />
          <div class="line-total">¥{{ money(item.amount) }}</div>
          <el-button link type="danger" @click="remove(item)">删除</el-button>
        </div>
      </div>

      <aside class="summary">
        <h3>结算</h3>
        <div class="sum-row"><span class="muted">已选商品</span><b>{{ cart.checkedCount }} 件</b></div>
        <div class="sum-row"><span class="muted">商品总额</span><b>¥{{ money(cart.totalAmount) }}</b></div>
        <div class="sum-row muted small"><span>配送方式</span><span>到店自提</span></div>
        <div class="total-row"><span>合计</span><span class="price total">¥{{ money(cart.totalAmount) }}</span></div>
        <el-button type="primary" size="large" class="checkout-btn" :disabled="!cart.checkedCount" :loading="checkingOut" @click="checkout">去结算</el-button>
        <p class="muted small">结算后按活动拆分订单，可一次性批量支付。</p>
      </aside>
    </div>

    <el-dialog v-model="payDialog" title="结算成功" width="440px">
      <div class="paid-box">
        <div class="muted">共 {{ created?.orders.length || 0 }} 个活动订单，合计</div>
        <div class="price price-large">¥{{ money(created?.totalAmount || 0) }}</div>
        <div class="muted price-small">按活动拆单，共用批次号 {{ created?.batchNo }}</div>
      </div>
      <template #footer>
        <el-button @click="payLater">稍后支付</el-button>
        <el-button type="primary" :loading="paying" @click="payAll">立即支付</el-button>
      </template>
    </el-dialog>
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
const paying = ref(false)
const payDialog = ref(false)
const created = ref<CheckoutResult | null>(null)

const emojis = ['🥬', '🍎', '🫐', '🥩', '🍊', '🥚']
function emoji(id: number) {
  return emojis[id % emojis.length]
}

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

function payLater() {
  payDialog.value = false
  router.push('/m/orders')
}

async function payAll() {
  const batchNo = created.value?.batchNo
  if (!batchNo) return
  paying.value = true
  let results: any[] = []
  try {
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
    payDialog.value = false
    showSuccessToast('支付成功，已进入拼团')
    router.push('/m/orders')
  } finally {
    paying.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.cart-grid { display: grid; grid-template-columns: minmax(0, 1fr) 340px; gap: 24px; align-items: start; }
.cart-list { display: flex; flex-direction: column; gap: 12px; }
.cart-item { background: #fff; border-radius: 16px; padding: 18px 20px; display: flex; align-items: center; gap: 16px; box-shadow: var(--lg-shadow); }
.thumb { width: 64px; height: 64px; border-radius: 14px; background: #fff4ee; display: flex; align-items: center; justify-content: center; font-size: 30px; flex-shrink: 0; }
.cart-info { flex: 1; display: flex; flex-direction: column; gap: 6px; min-width: 0; }
.cart-info b { font-size: 15px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.cart-info .muted { font-size: 12px; }
.line-total { width: 90px; text-align: right; font-weight: 700; }
.summary { background: #fff; border-radius: 18px; padding: 24px; box-shadow: 0 14px 40px rgba(31, 35, 41, 0.1); position: sticky; top: 92px; }
.summary h3 { margin: 0 0 18px; }
.sum-row { display: flex; justify-content: space-between; padding: 7px 0; font-size: 14px; }
.small { font-size: 12px; }
.total-row { display: flex; justify-content: space-between; align-items: baseline; margin-top: 14px; padding-top: 14px; border-top: 1px dashed var(--lg-line); font-size: 15px; }
.total { font-size: 28px; }
.checkout-btn { width: 100%; margin-top: 16px; }
.link { color: var(--lg-brand); }
.paid-box { text-align: center; padding: 12px 0; }
@media (max-width: 900px) { .cart-grid { grid-template-columns: 1fr; } .summary { position: static; } .cart-item { flex-wrap: wrap; } }
</style>
