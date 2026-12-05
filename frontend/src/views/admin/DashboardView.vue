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
import type { Overview } from '../../api/types'
import { money } from '../../utils/format'

const overview = ref<Overview | null>(null)
const loading = ref(true)

const cards = computed(() => [
  { label: '累计订单', value: overview.value?.totalOrders ?? 0 },
  { label: '今日订单', value: overview.value?.todayOrders ?? 0 },
  { label: '成交金额', value: `¥${money(overview.value?.paidAmount || 0)}` },
  { label: '进行中活动', value: overview.value?.runningActivities ?? 0 }
])

const maxCount = computed(() => Math.max(1, ...(overview.value?.statusCounts || []).map((s) => s.count)))

function barWidth(count: number) {
  return `${Math.round((count / maxCount.value) * 100)}%`
}

async function load() {
  loading.value = true
  try {
    overview.value = await adminApi.overview()
  } catch (e: any) {
    ElMessage.error(e.message || '加载看板失败')
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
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
