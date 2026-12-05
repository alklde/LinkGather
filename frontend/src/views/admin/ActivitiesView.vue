<template>
  <div>
    <div class="admin-toolbar">
      <el-select v-model="status" placeholder="全部状态" clearable style="width: 150px" @change="reload">
        <el-option label="未开始" :value="0" />
        <el-option label="进行中" :value="1" />
        <el-option label="已结束" :value="2" />
        <el-option label="已停止" :value="3" />
      </el-select>
      <el-button @click="reload">查询</el-button>
      <div class="spacer" />
      <span class="muted">平台巡检：发现异常活动可强制下架</span>
    </div>

    <el-table :data="rows" v-loading="loading" border stripe>
      <el-table-column prop="id" label="活动ID" width="170" />
      <el-table-column prop="title" label="活动标题" min-width="180" show-overflow-tooltip />
      <el-table-column prop="shopId" label="店铺" width="90" />
      <el-table-column label="拼团价" width="100">
        <template #default="{ row }">¥{{ money(row.groupPrice) }}</template>
      </el-table-column>
      <el-table-column prop="targetMembers" label="成团人数" width="100" />
      <el-table-column prop="totalStock" label="总库存" width="90" />
      <el-table-column prop="heat" label="热度" width="80" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : row.status === 3 ? 'danger' : 'info'">
            {{ activityStatusText(row.status) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="活动时间" min-width="220">
        <template #default="{ row }">
          <div class="time">{{ dateTime(row.startTime) }}</div>
          <div class="time">至 {{ dateTime(row.endTime) }}</div>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="110" fixed="right">
        <template #default="{ row }">
          <el-button v-if="row.status === 1" type="danger" link @click="stop(row)">强制下架</el-button>
          <span v-else class="muted">-</span>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination class="pager" background layout="total, prev, pager, next" :total="total"
                   :page-size="size" :current-page="page" @current-change="onPage" />
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminApi } from '../../api/modules'
import type { Activity } from '../../api/types'
import { activityStatusText, dateTime, money } from '../../utils/format'

const rows = ref<Activity[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const status = ref<number | undefined>(undefined)
const loading = ref(false)

async function load() {
  loading.value = true
  try {
    const data = await adminApi.activities({ status: status.value, page: page.value, size: size.value })
    rows.value = data.records || []
    total.value = data.total || 0
  } catch (e: any) {
    ElMessage.error(e.message || '加载失败')
  } finally {
    loading.value = false
  }
}

function reload() {
  page.value = 1
  load()
}

function onPage(p: number) {
  page.value = p
  load()
}

async function stop(row: Activity) {
  try {
    await ElMessageBox.confirm(`确定强制下架活动「${row.title}」？`, '强制下架', { type: 'warning' })
  } catch {
    return
  }
  try {
    await adminApi.stopActivity(row.id)
    ElMessage.success('已下架')
    load()
  } catch (e: any) {
    ElMessage.error(e.message || '操作失败')
  }
}

onMounted(load)
</script>

<style scoped>
.pager { margin-top: 16px; justify-content: flex-end; }
.muted { color: #8a919f; font-size: 13px; }
.time { font-size: 12px; color: #8a919f; line-height: 1.6; }
</style>
