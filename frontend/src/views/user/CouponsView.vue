<template>
  <div class="narrow-page">
    <van-nav-bar title="优惠券" left-arrow @click-left="$router.back()" />
    <van-tabs v-model:active="tab">
      <van-tab title="领券中心">
        <van-empty v-if="!loading && !coupons.length" description="暂时没有可领的券" image-size="70" />
        <div v-for="c in coupons" :key="c.id" class="coupon">
          <div class="amount">
            <b v-if="c.type === 1">¥{{ money(c.amount) }}</b>
            <b v-else>{{ (Number(c.discount) * 10).toFixed(1) }}<small>折</small></b>
            <span>满 {{ money(c.threshold) }} 可用</span>
          </div>
          <div class="info">
            <div class="title">{{ c.title }}</div>
            <div class="muted price-small">剩余 {{ c.stock }} 张 · {{ c.endTime?.slice(0, 10) }} 到期</div>
          </div>
          <van-button size="small" round type="primary" :disabled="c.claimed" @click="claim(c)">
            {{ c.claimed ? '已领' : '领取' }}
          </van-button>
        </div>
      </van-tab>
      <van-tab title="我的券">
        <van-empty v-if="!loading && !mine.length" description="还没有领券" image-size="70" />
        <div v-for="c in mine" :key="c.id" class="coupon" :class="{ used: c.status !== 0 }">
          <div class="amount">
            <b v-if="c.type === 1">¥{{ money(c.amount) }}</b>
            <b v-else>{{ (Number(c.discount) * 10).toFixed(1) }}<small>折</small></b>
            <span>满 {{ money(c.threshold) }} 可用</span>
          </div>
          <div class="info">
            <div class="title">{{ c.title }}</div>
            <div class="muted price-small">{{ c.statusText }} · {{ c.expireTime?.slice(0, 10) }} 到期</div>
          </div>
          <van-tag :type="c.status === 0 ? 'success' : 'default'">{{ c.statusText }}</van-tag>
        </div>
      </van-tab>
    </van-tabs>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { showSuccessToast } from 'vant'
import { couponApi } from '../../api/modules'
import type { Coupon, UserCoupon } from '../../api/types'
import { money } from '../../utils/format'

const tab = ref(0)
const coupons = ref<Coupon[]>([])
const mine = ref<UserCoupon[]>([])
const loading = ref(false)

async function loadCenter() {
  loading.value = true
  coupons.value = await couponApi.list().catch(() => [])
  loading.value = false
}

async function loadMine() {
  loading.value = true
  mine.value = await couponApi.mine().catch(() => [])
  loading.value = false
}

async function claim(c: Coupon) {
  await couponApi.claim(c.id)
  c.claimed = true
  showSuccessToast('领取成功')
  loadMine()
}

watch(tab, (v) => (v === 1 ? loadMine() : loadCenter()))
onMounted(() => {
  loadCenter()
  loadMine()
})
</script>

<style scoped>
.coupon { display: flex; align-items: center; gap: 12px; background: #fff; margin: 10px 12px; padding: 16px; border-radius: 12px; border-left: 5px solid #ff6b35; }
.coupon.used { opacity: 0.55; border-left-color: #ccc; }
.amount { width: 92px; text-align: center; border-right: 1px dashed #eee; }
.amount b { color: #ff6b35; font-size: 24px; display: block; }
.amount small { font-size: 12px; }
.amount span { font-size: 10px; color: #999; }
.info { flex: 1; }
.coupon .van-button { min-width: 58px; flex-shrink: 0; }
.title { font-weight: 600; font-size: 14px; margin-bottom: 4px; }
</style>
