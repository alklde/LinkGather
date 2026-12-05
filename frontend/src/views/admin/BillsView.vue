<template>
  <div>
    <div class="admin-toolbar">
      <el-select v-model="status" placeholder="全部状态" clearable style="width: 150px" @change="reload">
        <el-option label="待打款" :value="0" />
        <el-option label="已打款" :value="1" />
      </el-select>
      <el-button @click="reload">查询</el-button>
      <div class="spacer" />
      <span class="muted">团长按月生成账单，平台确认后置为已打款</span>
    </div>

    <el-table :data="rows" v-loading="loading" border stripe>
      <el-table-column prop="billNo" label="账单号" min-width="210" show-overflow-tooltip />
      <el-table-column prop="leaderId" label="团长ID" width="100" />
      <el-table-column label="账期" width="210">
        <template #default="{ row }">{{ row.periodStart }} ~ {{ row.periodEnd }}</template>
      </el-table-column>
      <el-table-column prop="orderCount" label="订单数" width="90" />
      <el-table-column label="成交额" width="110">
        <template #default="{ row }">¥{{ money(row.totalAmount) }}</template>
      </el-table-column>
      <el-table-column label="分佣比例" width="100">
        <template #default="{ row }">{{ (Number(row.commissionRate) * 100).toFixed(1) }}%</template>
      </el-table-column>
      <el-table-column label="佣金" width="100">
        <template #default="{ row }"><b class="price">¥{{ money(row.commission) }}</b></template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'warning'">{{ billStatusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="120" fixed="right">
        <template #default="{ row }">
          <el-button v-if="row.status === 0" type="primary" link @click="settle(row)">确认打款</el-button>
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
import type { Bill } from '../../api/types'
import { billStatusText, money } from '../../utils/format'

const rows = ref<Bill[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const status = ref<number | undefined>(0)
const loading = ref(false)

async function load() {
  loading.value = true
  try {
    const data = await adminApi.bills({ status: status.value, page: page.value, size: size.value })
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

async function settle(row: Bill) {
  try {
    await ElMessageBox.confirm(
      `确认向团长 ${row.leaderId} 打款 ¥${money(row.commission)}（账单 ${row.billNo}）？`,
      '确认打款',
      { type: 'warning' }
    )
  } catch {
    return
  }
  try {
    await adminApi.settleBill(row.billNo)
    ElMessage.success('已打款')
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
.price { color: #ff6b35; }
</style>
