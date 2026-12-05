<template>
  <el-container class="admin-shell">
    <el-aside width="220px" class="admin-aside">
      <div class="brand">
        <div class="brand-mark">邻</div>
        <div>
          <div class="brand-name">邻集 LinkGather</div>
          <div class="brand-sub">平台管理后台</div>
        </div>
      </div>
      <el-menu :default-active="$route.path" router class="admin-menu">
        <el-menu-item index="/admin/dashboard">经营看板</el-menu-item>
        <el-menu-item index="/admin/leaders">团长审批</el-menu-item>
        <el-menu-item index="/admin/activities">活动巡检</el-menu-item>
        <el-menu-item index="/admin/orders">订单管理</el-menu-item>
        <el-menu-item index="/admin/verify">核销记录</el-menu-item>
        <el-menu-item index="/admin/refunds">退款审核</el-menu-item>
        <el-menu-item index="/admin/bills">结算账单</el-menu-item>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header class="admin-header">
        <div class="admin-title">{{ title }}</div>
        <div class="admin-user">
          <el-tag type="warning" effect="plain">管理员</el-tag>
          <span>{{ auth.user?.nickname || auth.user?.phone }}</span>
          <el-button link type="primary" @click="goMall">去商城</el-button>
          <el-button link type="danger" @click="logout">退出</el-button>
        </div>
      </el-header>
      <el-main class="admin-main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const titleMap: Record<string, string> = {
  '/admin/dashboard': '经营看板',
  '/admin/leaders': '团长审批',
  '/admin/activities': '活动巡检',
  '/admin/orders': '订单管理',
  '/admin/verify': '核销记录',
  '/admin/refunds': '退款审核',
  '/admin/bills': '结算账单'
}
const title = computed(() => titleMap[route.path] || '邻集管理后台')

function goMall() {
  router.push('/m/home')
}

async function logout() {
  await auth.logout()
  router.replace('/admin/login')
}
</script>

<style scoped>
.admin-shell { min-height: 100vh; background: #f5f6f8; }
.admin-aside { background: #23262e; color: #fff; }
.brand { display: flex; gap: 10px; align-items: center; padding: 20px 16px; }
.brand-mark {
  width: 38px; height: 38px; border-radius: 10px; background: #ff6b35;
  display: flex; align-items: center; justify-content: center; font-weight: 700; font-size: 20px;
}
.brand-name { font-size: 15px; font-weight: 600; }
.brand-sub { font-size: 12px; color: #8a919f; margin-top: 2px; }
.admin-menu { border-right: none; background: transparent; }
.admin-menu :deep(.el-menu-item) { color: #c9ced8; }
.admin-menu :deep(.el-menu-item.is-active) { color: #fff; background: #ff6b35; border-radius: 8px; margin: 4px 10px; }
.admin-header {
  background: #fff; display: flex; align-items: center; justify-content: space-between;
  border-bottom: 1px solid #eef0f3;
}
.admin-title { font-size: 18px; font-weight: 600; }
.admin-user { display: flex; align-items: center; gap: 10px; color: #4e5969; }
.admin-main { padding: 20px; }
</style>
