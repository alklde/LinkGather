<template>
  <div>
    <div class="admin-toolbar">
      <el-select v-model="status" placeholder="全部状态" clearable style="width: 150px" @change="reload">
        <el-option label="待审核" :value="0" />
        <el-option label="已通过" :value="1" />
        <el-option label="已驳回" :value="2" />
      </el-select>
      <el-button @click="reload">查询</el-button>
      <div class="spacer" />
      <span class="muted">审批时可调整分佣比例（0 ~ 1）</span>
    </div>

    <el-table :data="rows" v-loading="loading" border stripe>
      <el-table-column prop="id" label="团长ID" width="90" />
      <el-table-column prop="userId" label="用户ID" width="90" />
      <el-table-column prop="realName" label="真实姓名" min-width="120" />
      <el-table-column prop="phone" label="手机号" width="140" />
      <el-table-column label="分佣比例" width="110">
        <template #default="{ row }">{{ (Number(row.commissionRate) * 100).toFixed(1) }}%</template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : row.status === 2 ? 'danger' : 'warning'">
            {{ leaderStatusText(row.status) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="200" fixed="right">
        <template #default="{ row }">
          <template v-if="row.status === 0">
            <el-button type="primary" link @click="openApprove(row)">通过</el-button>
            <el-button type="danger" link @click="reject(row)">驳回</el-button>
          </template>
          <el-button v-else type="primary" link @click="openApprove(row)">调整比例</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination class="pager" background layout="total, prev, pager, next" :total="total"
                   :page-size="size" :current-page="page" @current-change="onPage" />

    <el-dialog v-model="approveShow" title="审批团长" width="420px">
      <el-form label-position="top">
        <el-form-item label="团长">
          <el-input :model-value="current?.realName" disabled />
        </el-form-item>
        <el-form-item label="分佣比例（0.05 表示 5%）">
          <el-input-number v-model="rate" :min="0.01" :max="1" :step="0.01" :precision="2" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="approveShow = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="approve">确认通过</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminApi } from '../../api/modules'
import type { Leader } from '../../api/types'
import { leaderStatusText } from '../../utils/format'

const rows = ref<Leader[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const status = ref<number | undefined>(undefined)
const loading = ref(false)

const approveShow = ref(false)
const current = ref<Leader | null>(null)
const rate = ref(0.05)
const submitting = ref(false)

async function load() {
  loading.value = true
  try {
    const data = await adminApi.leaders({ status: status.value, page: page.value, size: size.value })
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

function openApprove(row: Leader) {
  current.value = row
  rate.value = Number(row.commissionRate) || 0.05
  approveShow.value = true
}

async function approve() {
  if (!current.value) return
  submitting.value = true
  try {
    await adminApi.approveLeader(current.value.id, rate.value)
    ElMessage.success('审批通过')
    approveShow.value = false
    load()
  } catch (e: any) {
    ElMessage.error(e.message || '操作失败')
  } finally {
    submitting.value = false
  }
}

async function reject(row: Leader) {
  try {
    await ElMessageBox.confirm(`确定驳回「${row.realName}」的团长申请？`, '驳回申请', { type: 'warning' })
  } catch {
    return
  }
  try {
    await adminApi.rejectLeader(row.id)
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
