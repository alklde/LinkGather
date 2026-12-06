<template>
  <div v-loading="loading">
    <el-row :gutter="16">
      <el-col :span="6" v-for="card in cards" :key="card.label">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-value">{{ card.value }}</div>
          <div class="stat-label">{{ card.label }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" style="margin-top: 16px">
      <el-col :span="14">
        <el-card shadow="never">
          <template #header>
            <div class="card-head">
              <b>近 7 天成交趋势</b>
              <span class="muted">已支付 / 已核销订单</span>
            </div>
          </template>
          <div class="trend">
            <div v-for="point in sales" :key="point.date" class="trend-col">
              <div class="trend-bar-wrap">
                <div class="trend-bar" :style="{ height: trendHeight(point.amount) }" :title="`¥${money(point.amount)}`"></div>
              </div>
              <div class="trend-count">{{ point.orderCount }}</div>
              <div class="trend-day">{{ point.date.slice(5) }}</div>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="10">
        <el-card shadow="never">
          <template #header><b>热销商品 Top5</b></template>
          <div v-if="!top.length" class="empty">暂无数据</div>
          <div v-for="(p, i) in top" :key="p.productId" class="top-row">
            <span class="rank" :class="{ hot: i < 3 }">{{ i + 1 }}</span>
            <span class="top-name">{{ p.name }}</span>
            <span class="muted">{{ p.orderCount }} 件</span>
            <b class="accent">¥{{ money(p.amount) }}</b>
          </div>
          <el-divider />
          <el-button size="small" @click="exportExcel">导出订单 Excel</el-button>
          <el-button size="small" @click="exportCsv">导出 CSV</el-button>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" style="margin-top: 16px">
      <el-col :span="14">
        <el-card shadow="never">
          <template #header><b>订单状态分布</b></template>
          <div v-if="!overview?.statusCounts?.length" class="empty">暂无数据</div>
          <div v-for="item in overview?.statusCounts || []" :key="item.status" class="bar-row">
            <span class="bar-label">{{ item.statusText }}</span>
            <div class="bar-track">
              <div class="bar-fill" :style="{ width: barWidth(item.count) }"></div>
            </div>
            <span class="bar-count">{{ item.count }}</span>
          </div>
        </el-card>
      </el-col>
      <el-col :span="10">
        <el-card shadow="never">
          <template #header><b>经营概览</b></template>
          <div class="overview-line"><span>累计成交金额</span><b class="accent">¥{{ money(overview?.paidAmount || 0) }}</b></div>
          <div class="overview-line"><span>进行中活动</span><b>{{ overview?.runningActivities ?? 0 }}</b></div>
          <div class="overview-line"><span>今日订单</span><b>{{ overview?.todayOrders ?? 0 }}</b></div>
          <div class="overview-line"><span>累计注册用户</span><b>{{ overview?.totalUsers ?? 0 }}</b></div>
          <el-divider />
          <div class="muted">数据来自 `/api/admin/stats/overview`，含用户、订单、支付金额与活动统计。</div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { adminApi } from '../../api/modules'
import type { Overview, SalesPoint, TopProduct } from '../../api/types'
import { downloadBlob, money } from '../../utils/format'

const overview = ref<Overview | null>(null)
const sales = ref<SalesPoint[]>([])
const top = ref<TopProduct[]>([])
const loading = ref(true)

const cards = computed(() => [
  { label: '累计订单', value: overview.value?.totalOrders ?? 0 },
  { label: '今日订单', value: overview.value?.todayOrders ?? 0 },
  { label: '成交金额', value: `¥${money(overview.value?.paidAmount || 0)}` },
  { label: '进行中活动', value: overview.value?.runningActivities ?? 0 }
])

const maxAmount = computed(() => Math.max(1, ...sales.value.map((p) => p.amount)))
function trendHeight(amount: number) {
  return `${Math.max(4, Math.round((amount / maxAmount.value) * 120))}px`
}

async function exportExcel() {
  const blob = await adminApi.exportXlsx({})
  downloadBlob(blob, 'orders.xlsx')
}

async function exportCsv() {
  const blob = await adminApi.exportOrders({})
  downloadBlob(blob, 'orders.csv')
}

const maxCount = computed(() => Math.max(1, ...(overview.value?.statusCounts || []).map((s) => s.count)))

function barWidth(count: number) {
  return `${Math.round((count / maxCount.value) * 100)}%`
}

async function load() {
  loading.value = true
  try {
    overview.value = await adminApi.overview()
    sales.value = await adminApi.sales(7)
    top.value = (await adminApi.topProducts(5))
  } catch (e: any) {
    ElMessage.error(e.message || '加载看板失败')
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.card-head { display: flex; justify-content: space-between; align-items: center; }
.trend { display: flex; gap: 10px; align-items: flex-end; height: 170px; padding: 0 6px; }
.trend-col { flex: 1; text-align: center; }
.trend-bar-wrap { height: 130px; display: flex; align-items: flex-end; justify-content: center; }
.trend-bar { width: 24px; border-radius: 6px 6px 0 0; background: linear-gradient(180deg, #ff8a5c, #ff6b35); }
.trend-count { font-size: 12px; color: #8a919f; margin-top: 4px; }
.trend-day { font-size: 12px; color: #8a919f; }
.top-row { display: flex; align-items: center; gap: 10px; padding: 7px 0; }
.rank { width: 20px; height: 20px; border-radius: 6px; background: #f0f1f4; color: #8a919f; font-size: 12px; display: flex; align-items: center; justify-content: center; }
.rank.hot { background: #ffefe8; color: #ff6b35; font-weight: 700; }
.top-name { flex: 1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.stat-value { font-size: 26px; font-weight: 700; }
.stat-label { color: #8a919f; font-size: 13px; margin-top: 6px; }
.bar-row { display: flex; align-items: center; gap: 12px; margin-bottom: 12px; }
.bar-label { width: 110px; color: #4e5969; font-size: 13px; }
.bar-track { flex: 1; height: 14px; background: #f2f3f5; border-radius: 7px; overflow: hidden; }
.bar-fill { height: 100%; background: linear-gradient(90deg, #ff8a4c, #ff6b35); border-radius: 7px; transition: width 0.4s; }
.bar-count { width: 40px; text-align: right; font-weight: 600; }
.overview-line { display: flex; justify-content: space-between; padding: 8px 0; color: #4e5969; }
.accent { color: #ff6b35; }
.empty { color: #8a919f; padding: 20px 0; text-align: center; }
.muted { color: #8a919f; font-size: 13px; }
</style>
