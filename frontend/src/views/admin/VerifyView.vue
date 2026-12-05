<template>
  <div>
    <div class="admin-toolbar">
      <el-button @click="load">刷新</el-button>
      <div class="spacer" />
      <span class="muted">核销由团长在商城端扫码/输入核销码完成，这里只读查询</span>
    </div>

    <el-table :data="rows" v-loading="loading" border stripe>
      <el-table-column prop="id" label="记录ID" width="100" />
      <el-table-column prop="orderNo" label="订单号" min-width="240" />
      <el-table-column prop="verifyCode" label="核销码" width="140" />
      <el-table-column prop="operatorId" label="操作人ID" width="120" />
      <el-table-column label="核销时间" width="200">
        <template #default="{ row }">{{ dateTime(row.createTime) }}</template>
      </el-table-column>
    </el-table>

    <el-pagination class="pager" background layout="total, prev, pager, next" :total="total"
                   :page-size="size" :current-page="page" @current-change="onPage" />
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { adminApi } from '../../api/modules'
import type { VerifyRecord } from '../../api/types'
import { dateTime } from '../../utils/format'

const rows = ref<VerifyRecord[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const loading = ref(false)

async function load() {
  loading.value = true
  try {
    const data = await adminApi.verifyRecords({ page: page.value, size: size.value })
    rows.value = data.records || []
    total.value = data.total || 0
  } catch (e: any) {
    ElMessage.error(e.message || '加载失败')
  } finally {
    loading.value = false
  }
}

function onPage(p: number) {
  page.value = p
  load()
}

onMounted(load)
</script>

<style scoped>
.pager { margin-top: 16px; justify-content: flex-end; }
.muted { color: #8a919f; font-size: 13px; }
</style>
