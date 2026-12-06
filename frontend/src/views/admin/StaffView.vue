<template>
  <el-card shadow="never">
    <div class="toolbar">
      <el-select v-model="shopId" style="width: 200px" @change="load">
        <el-option label="小陈果园（望京店）" :value="3001" />
        <el-option label="邻里鲜生（望京店）" :value="3002" />
      </el-select>
      <el-button type="primary" @click="show = true">添加员工</el-button>
      <span class="muted">员工用手机号关联账号；核销员可以在核销页扫码核销本店订单</span>
    </div>

    <el-table :data="rows" v-loading="loading" stripe>
      <el-table-column prop="name" label="姓名" width="140" />
      <el-table-column prop="userId" label="用户ID" width="120" />
      <el-table-column label="角色" width="120">
        <template #default="{ row }">
          <el-tag :type="row.role === 1 ? 'warning' : 'success'">{{ row.role === 1 ? '店长' : '核销员' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="110">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '在职' : '已停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="添加时间" width="180" />
      <el-table-column label="操作" width="100">
        <template #default="{ row }">
          <el-button v-if="row.status === 1" link type="danger" @click="disable(row)">停用</el-button>
        </template>
      </el-table-column>
    </el-table>
  </el-card>

  <el-dialog v-model="show" title="添加员工" width="440px">
    <el-form label-width="80px">
      <el-form-item label="手机号"><el-input v-model="form.phone" maxlength="11" placeholder="已注册用户的手机号" /></el-form-item>
      <el-form-item label="姓名"><el-input v-model="form.name" maxlength="20" /></el-form-item>
      <el-form-item label="角色">
        <el-radio-group v-model="form.role">
          <el-radio :value="2">核销员</el-radio>
          <el-radio :value="1">店长</el-radio>
        </el-radio-group>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="show = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="add">添加</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { staffApi } from '../../api/modules'
import type { Staff } from '../../api/types'

const shopId = ref(3001)
const rows = ref<Staff[]>([])
const loading = ref(false)
const show = ref(false)
const saving = ref(false)
const form = reactive({ phone: '', name: '', role: 2 })

async function load() {
  loading.value = true
  try {
    rows.value = await staffApi.byShop(shopId.value)
  } finally {
    loading.value = false
  }
}

async function add() {
  if (!/^1[3-9]\d{9}$/.test(form.phone)) {
    ElMessage.warning('请输入正确的手机号')
    return
  }
  saving.value = true
  try {
    await staffApi.create({ shopId: shopId.value, phone: form.phone, name: form.name || '未命名', role: form.role })
    ElMessage.success('已添加')
    show.value = false
    form.phone = ''
    form.name = ''
    await load()
  } catch (e: any) {
    ElMessage.error(e.message || '添加失败')
  } finally {
    saving.value = false
  }
}

async function disable(row: Staff) {
  await staffApi.disable(row.id)
  ElMessage.success('已停用')
  await load()
}

onMounted(load)
</script>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 12px; margin-bottom: 14px; }
</style>
