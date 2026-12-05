<template>
  <div>
    <div class="admin-toolbar">
      <el-select v-model="status" placeholder="全部状态" clearable style="width: 150px" @change="reload">
        <el-option label="待审核" :value="0" />
        <el-option label="已退款" :value="1" />
        <el-option label="已驳回" :value="2" />
      </el-select>
      <el-button @click="reload">查询</el-button>
      <div class="spacer" />
      <span class="muted">退款通过会回滚库存、扣减拼团人数；已核销订单不可退款</span>
    </div>

    <el-table :data="rows" v-loading="loading" border stripe>
      <el-table-column prop="refundNo" label="退款单号" min-width="210" show-overflow-tooltip />
      <el-table-column prop="orderNo" label="订单号" min-width="210" show-overflow-tooltip />
      <el-table-column prop="userId" label="用户ID" width="90" />
      <el-table-column label="金额" width="100">
        <template #default="{ row }">¥{{ money(row.amount) }}</template>
      </el-table-column>
      <el-table-column prop="reason" label="原因" min-width="160" show-overflow-tooltip />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : row.status === 2 ? 'danger' : 'warning'">
            {{ refundStatusText(row.status) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="申请时间" width="180">
        <template #default="{ row }">{{ dateTime(row.createTime) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="150" fixed="right">
        <template #default="{ row }">
          <template v-if="row.status === 0">
            <el-button type="primary" link @click="approve(row)">通过</el-button>
            <el-button type="danger" link @click="reject(row)">驳回</el-button>
          </template>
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
import type { Refund } from '../../api/types'
import { dateTime, money, refundStatusText } from '../../utils/format'

const rows = ref<Refund[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const status = ref<number | undefined>(0)
const loading = ref(false)

async function load() {
  loading.value = true
  try {
    const data = await adminApi.refunds({ status: status.value, page: page.value, size: size.value })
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

async function approve(row: Refund) {
  try {
    await ElMessageBox.confirm(
      `确认通过退款「${row.refundNo}」？将退款 ¥${money(row.amount)} 并回滚库存。`,
      '通过退款',
      { type: 'warning' }
    )
  } catch {
    return
  }
  try {
    await adminApi.approveRefund(row.refundNo)
    ElMessage.success('已退款')
    load()
  } catch (e: any) {
    ElMessage.error(e.message || '操作失败')
  }
}

async function reject(row: Refund) {
  try {
    await ElMessageBox.confirm(`确定驳回退款「${row.refundNo}」？`, '驳回退款', { type: 'warning' })
  } catch {
    return
  }
  try {
    await adminApi.rejectRefund(row.refundNo)
    ElMessage.success('已驳回')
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
</style>
