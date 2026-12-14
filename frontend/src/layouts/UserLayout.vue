<template>
  <div class="site-shell">
    <header class="site-header">
      <div class="header-inner">
        <router-link class="brand" to="/m/home">
          <span class="brand-mark">邻</span>
          <span class="brand-text"><b>邻集 LinkGather</b><small>社区团购 · 到店自提</small></span>
        </router-link>

        <nav class="site-nav">
          <router-link to="/m/home">首页</router-link>
          <router-link to="/m/community">社区</router-link>
          <router-link to="/m/coupons">领券中心</router-link>
          <router-link to="/m/orders">我的订单</router-link>
          <router-link to="/m/leader">团长中心<em>开团</em></router-link>
        </nav>

        <div class="header-actions">
          <router-link class="header-link" to="/m/cart">购物车</router-link>
          <router-link v-if="auth.isLoggedIn" class="user-chip" to="/m/mine">
            <span class="mini-avatar">{{ (auth.user?.nickname || '邻').slice(0, 1) }}</span>
            <span>{{ auth.user?.nickname || '我的' }}</span>
          </router-link>
          <router-link v-else class="login-btn" :to="{ path: '/login', query: { redirect: route.fullPath } }">登录 / 注册</router-link>
        </div>
      </div>
    </header>

    <main class="site-main">
      <router-view />
    </main>

    <footer class="site-footer">
      <div class="footer-inner">
        <span>邻集 LinkGather · 黑马点评改造的社区团购与到店自提项目</span>
        <span>拼团 · 到店核销 · 团长分佣 · 评价社区</span>
      </div>
    </footer>
  </div>
</template>

<script setup lang="ts">
import { useRoute } from 'vue-router'
import { useAuthStore } from '../stores/auth'

const route = useRoute()
const auth = useAuthStore()
</script>
