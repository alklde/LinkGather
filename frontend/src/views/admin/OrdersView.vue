<template>
  <div>
    <div class="admin-toolbar">
      <el-select v-model="status" placeholder="全部状态" clearable style="width: 150px" @change="reload">
        <el-option v-for="s in statusOptions" :key="s.value" :label="s.label" :value="s.value" />
      </el-select>
      <el-input v-model="orderNo" placeholder="订单号" clearable style="width: 240px" @keyup.enter="reload" />
      <el-button type="primary" @click="reload">查询</el-button>
      <el-button @click="reset">重置</el-button>
      <div class="spacer" />
      <el-button :loading="exporting" @click="exportCsv">导出 CSV</el-button>
    </div>

    <el-table :data="rows" v-loading="loading" border stripe>
      <el-table-column prop="orderNo" label="订单号" min-width="230" show-overflow-tooltip />
      <el-table-column prop="userId" label="用户ID" width="90" />
      <el-table-column prop="activityId" label="活动ID" width="170" show-overflow-tooltip />
      <el-table-column prop="quantity" label="数量" width="70" />
      <el-table-column label="金额" width="100">
        <template #default="{ row }">¥{{ money(row.amount) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="110">
        <template #default="{ row }">
          <el-tag :type="tagType(row.status)">{{ row.statusText }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="下单时间" width="180">
        <template #default="{ row }">{{ dateTime(row.createTime) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="90" fixed="right">
        <template #default="{ row }">
          <el-button type="primary" link @click="openDetail(row)">详情</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination class="pager" background layout="total, prev, pager, next" :total="total"
                   :page-size="size" :current-page="page" @current-change="onPage" />

    <el-drawer v-model="drawer" title="订单详情" size="480px">
      <el-descriptions v-if="current" :column="1" border>
        <el-descriptions-item label="订单号">{{ current.orderNo }}</el-descriptions-item>
        <el-descriptions-item label="批次号">{{ current.batchNo || '-' }}</el-descriptions-item>
        <el-descriptions-item label="用户ID">{{ current.userId }}</el-descriptions-item>
        <el-descriptions-item label="活动ID">{{ current.activityId }}</el-descriptions-item>
        <el-descriptions-item label="拼团实例">{{ current.groupInstanceId || '-' }}</el-descriptions-item>
        <el-descriptions-item label="SKU">{{ current.skuId }}</el-descriptions-item>
        <el-descriptions-item label="数量">{{ current.quantity }}</el-descriptions-item>
        <el-descriptions-item label="金额">¥{{ money(current.amount) }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ current.statusText }}</el-descriptions-item>
        <el-descriptions-item label="下单时间">{{ dateTime(current.createTime) }}</el-descriptions-item>
        <el-descriptions-item label="支付时间">{{ dateTime(current.payTime) }}</el-descriptions-item>
        <el-descriptions-item label="核销码">{{ current.verifyCode || '-' }}</el-descriptions-item>
        <el-descriptions-item label="核销时间">{{ dateTime(current.verifyTime) }}</el-descriptions-item>
        <el-descriptions-item label="关闭时间">{{ dateTime(current.closeTime) }}</el-descriptions-item>
      </el-descriptions>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { adminApi } from '../../api/modules'
import type { AdminOrder } from '../../api/types'
import { dateTime, downloadBlob, money } from '../../utils/format'

const statusOptions = [
  { label: '待支付', value: 0 },
  { label: '已支付', value: 1 },
  { label: '已核销', value: 2 },
  { label: '已取消', value: 3 },
  { label: '已退款', value: 4 }
]

const rows = ref<AdminOrder[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const status = ref<number | undefined>(undefined)
const orderNo = ref('')
const loading = ref(false)
const exporting = ref(false)
const drawer = ref(false)
const current = ref<AdminOrder | null>(null)

function tagType(status: number) {
  return ({ 0: 'warning', 1: 'primary', 2: 'success', 3: 'info', 4: 'danger' } as Record<number, string>)[status] as any
}

async function load() {
  loading.value = true
  try {
    const data = await adminApi.orders({
      status: status.value,
      orderNo: orderNo.value.trim() || undefined,
      page: page.value,
      size: size.value
    })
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

function reset() {
  status.value = undefined
  orderNo.value = ''
  reload()
}

function onPage(p: number) {
  page.value = p
  load()
}

function openDetail(row: AdminOrder) {
  current.value = row
  drawer.value = true
}

async function exportCsv() {
  exporting.value = true
  try {
    const blob = await adminApi.exportOrders({
      status: status.value,
      orderNo: orderNo.value.trim() || undefined
    })
    downloadBlob(blob as unknown as Blob, `orders-${new Date().toISOString().slice(0, 10)}.csv`)
    ElMessage.success('已导出')
  } catch (e: any) {
    ElMessage.error(e.message || '导出失败')
  } finally {
    exporting.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.pager { margin-top: 16px; justify-content: flex-end; }
</style>
