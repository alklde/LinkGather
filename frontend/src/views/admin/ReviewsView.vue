<template>
  <el-card shadow="never">
    <div class="toolbar">
      <el-radio-group v-model="status" @change="load(1)">
        <el-radio-button :value="undefined">全部</el-radio-button>
        <el-radio-button :value="1">显示中</el-radio-button>
        <el-radio-button :value="0">已隐藏</el-radio-button>
      </el-radio-group>
      <span class="muted">共 {{ total }} 条评价，隐藏后不再展示给用户</span>
    </div>

    <el-table :data="rows" v-loading="loading" stripe>
      <el-table-column label="评分" width="120">
        <template #default="{ row }">
          <el-rate :model-value="row.rating" disabled size="small" />
        </template>
      </el-table-column>
      <el-table-column prop="content" label="评价内容" min-width="200" show-overflow-tooltip />
      <el-table-column label="用户" width="110">
        <template #default="{ row }">{{ row.anonymous ? '匿名用户' : row.userNickname }}</template>
      </el-table-column>
      <el-table-column prop="orderNo" label="订单号" width="190" />
      <el-table-column label="状态" width="80">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '显示中' : '已隐藏' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="评价时间" width="160" />
      <el-table-column label="操作" width="160" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openReply(row)">{{ row.reply ? '修改回复' : '回复' }}</el-button>
          <el-button link type="warning" @click="toggle(row)">{{ row.status === 1 ? '隐藏' : '显示' }}</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination
      class="pager"
      layout="total, prev, pager, next"
      :total="total"
      :page-size="size"
      :current-page="page"
      @current-change="load"
    />
  </el-card>

  <el-dialog v-model="replyShow" title="回复评价" width="460px">
    <el-input v-model="replyText" type="textarea" :rows="4" maxlength="300" show-word-limit placeholder="以团长身份回复，会展示在评价下方" />
    <template #footer>
      <el-button @click="replyShow = false">取消</el-button>
      <el-button type="primary" :loading="replying" @click="submitReply">提交</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { adminApi } from '../../api/modules'
import type { Review } from '../../api/types'

const rows = ref<Review[]>([])
const total = ref(0)
const page = ref(1)
const size = 10
const status = ref<number | undefined>(undefined)
const loading = ref(false)
const replyShow = ref(false)
const replyText = ref('')
const replying = ref(false)
const current = ref<Review | null>(null)

async function load(p = page.value) {
  loading.value = true
  page.value = p
  try {
    const data = await adminApi.reviews({ status: status.value, page: p, size })
    rows.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}

async function toggle(row: Review) {
  await adminApi.setReviewStatus(row.id, row.status !== 1)
  ElMessage.success(row.status === 1 ? '已隐藏' : '已显示')
  load()
}

function openReply(row: Review) {
  current.value = row
  replyText.value = row.reply || ''
  replyShow.value = true
}

async function submitReply() {
  if (!replyText.value.trim()) {
    ElMessage.warning('回复内容不能为空')
    return
  }
  replying.value = true
  try {
    await adminApi.replyReview(current.value!.id, replyText.value.trim())
    ElMessage.success('已回复')
    replyShow.value = false
    load()
  } catch (e: any) {
    ElMessage.error(e.message || '回复失败')
  } finally {
    replying.value = false
  }
}

onMounted(() => load(1))
</script>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 16px; margin-bottom: 14px; }
.pager { margin-top: 14px; justify-content: flex-end; }
</style>
