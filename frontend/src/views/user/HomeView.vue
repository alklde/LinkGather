<template>
  <div>
    <div class="home-header">
      <div>
        <div class="hello">邻集 LinkGather</div>
        <div class="slogan">好物拼团 · 到店自提 · 团长分佣</div>
      </div>
      <van-icon name="bell" size="20" />
    </div>

    <van-notice-bar left-icon="volume-o" text="人人可开团：申请团长通过后即可上架商品开团；3 人成团，超时未成团自动退款。" />

    <div v-if="hot.length" class="hot-block">
      <div class="section-title">🔥 热门拼团</div>
      <div class="hot-scroll">
        <div v-for="item in hot" :key="`hot-${item.id}`" class="hot-card" @click="open(item.id)">
          <div class="hot-title">{{ item.title }}</div>
          <div class="hot-meta">{{ item.productName || '精选好物' }}</div>
          <div class="row">
            <span class="price">¥{{ money(item.groupPrice) }}</span>
            <span class="muted price-small">已热 {{ item.heat || 0 }}</span>
          </div>
        </div>
      </div>
    </div>

    <div class="section-title">全部拼团</div>
    <van-loading v-if="loading" class="center-loading" />
    <van-empty v-else-if="!activities.length" description="暂无进行中的活动" />
    <div v-else class="activity-list">
      <div v-for="item in activities" :key="item.id" class="activity-card" @click="open(item.id)">
        <div class="activity-body">
          <div class="row">
            <div class="title">{{ item.title }}</div>
            <van-tag :type="item.status === 1 ? 'success' : 'default'" plain>
              {{ activityStatusText(item.status) }}
            </van-tag>
          </div>
          <div class="muted meta">{{ item.productName || '社区精选' }} · {{ item.shopName || '邻集小店' }}</div>
          <div class="row">
            <div>
              <span class="price price-large">¥{{ money(item.groupPrice) }}</span>
              <span class="origin">¥{{ money(item.originPrice) }}</span>
            </div>
            <div class="muted price-small">{{ item.targetMembers }} 人成团</div>
          </div>
          <div class="row footer">
            <span class="muted price-small">总库存 {{ item.totalStock }}</span>
            <span class="muted price-small">截止 {{ dateTime(item.endTime) }}</span>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { activityApi } from '../../api/modules'
import type { Activity } from '../../api/types'
import { activityStatusText, dateTime, money } from '../../utils/format'

const router = useRouter()
const hot = ref<Activity[]>([])
const activities = ref<Activity[]>([])
const loading = ref(true)

async function load() {
  loading.value = true
  try {
    const [hotList, page] = await Promise.all([
      activityApi.hot().catch(() => [] as Activity[]),
      activityApi.page({ page: 1, size: 20 })
    ])
    hot.value = hotList || []
    activities.value = page.records || []
  } finally {
    loading.value = false
  }
}

function open(id: number) {
  router.push(`/m/activity/${id}`)
}

onMounted(load)
</script>

<style scoped>
.home-header {
  background: linear-gradient(135deg, #ff8a4c, #ff6b35);
  color: #fff; display: flex; align-items: center; justify-content: space-between;
  padding: 26px 18px 30px;
}
.hello { font-size: 22px; font-weight: 700; }
.slogan { font-size: 12px; opacity: 0.9; margin-top: 4px; }
.hot-block { margin-top: -8px; }
.hot-scroll { display: flex; gap: 10px; overflow-x: auto; padding: 4px 12px 8px; }
.hot-card {
  min-width: 160px; background: #fff; border-radius: 12px; padding: 12px;
  box-shadow: 0 1px 6px rgba(31, 35, 41, 0.05); flex-shrink: 0;
}
.hot-title { font-weight: 600; font-size: 14px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.hot-meta { color: #8a919f; font-size: 12px; margin: 4px 0 8px; }
.activity-list { padding: 0 12px; }
.activity-card { background: #fff; border-radius: 12px; margin-bottom: 12px; overflow: hidden; box-shadow: 0 1px 6px rgba(31, 35, 41, 0.04); }
.activity-body { padding: 14px; }
.title { font-size: 16px; font-weight: 600; flex: 1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.meta { font-size: 12px; margin: 6px 0 10px; }
.origin { color: #b8bec9; text-decoration: line-through; font-size: 12px; margin-left: 8px; }
.footer { margin-top: 10px; }
.center-loading { display: block; margin: 40px auto; }
</style>
