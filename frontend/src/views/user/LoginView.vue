<template>
  <div class="login-page">
    <section class="login-brand">
      <router-link class="back" to="/m/home">← 返回商城</router-link>
      <div class="brand-copy">
        <div class="logo">邻</div>
        <h1>邻集 LinkGather</h1>
        <p>社区团购 · 团长开团 · 到店自提</p>
        <ul>
          <li>团长开团、邻居拼单、到店核销</li>
          <li>Redis 高并发扣库存与异步落单</li>
          <li>评价、社区、优惠券与团长分佣</li>
        </ul>
      </div>
      <div class="brand-foot">演示环境使用短信验证码登录；验证码会直接回显。</div>
    </section>

    <section class="login-panel">
      <div class="login-card">
        <h2>登录 / 注册</h2>
        <p class="muted sub">未注册手机号将自动创建账号</p>
        <label>手机号</label>
        <el-input v-model="phone" size="large" maxlength="11" placeholder="请输入手机号" clearable />
        <label>验证码</label>
        <div class="code-row">
          <el-input v-model="code" size="large" maxlength="6" placeholder="6 位验证码" clearable />
          <el-button size="large" :disabled="counting > 0 || sending" @click="sendCode">{{ counting > 0 ? `${counting}s` : '获取验证码' }}</el-button>
        </div>
        <el-button type="primary" size="large" class="submit" :loading="loading" @click="login">登录 / 注册</el-button>
        <el-button size="large" class="wechat" :loading="wxLoading" @click="wechatLogin">微信一键登录（演示）</el-button>
        <div class="muted small tip">真实环境由微信授权回调 code；这里用本地 mock 生成 openid，方便演示账号体系。</div>
        <div class="links">
          <router-link to="/admin/login">平台管理员入口</router-link>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showFailToast, showSuccessToast, showToast } from 'vant'
import { authApi } from '../../api/modules'
import { useAuthStore } from '../../stores/auth'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()

const phone = ref('13800000001')
const code = ref('')
const counting = ref(0)
const sending = ref(false)
const loading = ref(false)
let timer: number | undefined

function startCountdown() {
  counting.value = 60
  timer = window.setInterval(() => {
    counting.value -= 1
    if (counting.value <= 0) window.clearInterval(timer)
  }, 1000)
}

async function sendCode() {
  if (!/^1[3-9]\d{9}$/.test(phone.value)) {
    showFailToast('请输入正确的手机号')
    return
  }
  sending.value = true
  try {
    const data: any = await authApi.smsCode(phone.value)
    if (data?.devCode) {
      code.value = data.devCode
      showToast(`开发模式验证码：${data.devCode}`)
    } else {
      showSuccessToast('验证码已发送')
    }
    startCountdown()
  } catch (e: any) {
    showFailToast(e.message || '发送失败')
  } finally {
    sending.value = false
  }
}

const wxLoading = ref(false)

async function wechatLogin() {
  wxLoading.value = true
  try {
    await auth.wechatLogin('demo-' + Date.now())
    const redirect = (router.currentRoute.value.query.redirect as string) || '/m/home'
    router.replace(redirect)
  } catch (e: any) {
    showToast(e.message || '微信登录失败')
  } finally {
    wxLoading.value = false
  }
}

async function login() {
  if (!/^1[3-9]\d{9}$/.test(phone.value)) return showFailToast('请输入正确的手机号')
  if (!/^\d{4,6}$/.test(code.value)) return showFailToast('请输入验证码')
  loading.value = true
  try {
    await auth.login(phone.value, code.value)
    showSuccessToast('登录成功')
    const redirect = (route.query.redirect as string) || '/m/home'
    router.replace(redirect)
  } catch (e: any) {
    showFailToast(e.message || '登录失败')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page { min-height: 100vh; display: grid; grid-template-columns: 1fr 1fr; background: #fff; }
.login-brand { background: linear-gradient(150deg, #ff7f45 0%, #ff5a1f 55%, #e94b12 100%); color: #fff; padding: 48px 56px; display: flex; flex-direction: column; justify-content: space-between; position: relative; overflow: hidden; }
.login-brand::after { content: ''; position: absolute; width: 420px; height: 420px; border-radius: 50%; background: rgba(255, 255, 255, 0.12); right: -120px; bottom: -140px; }
.back { color: rgba(255, 255, 255, 0.85); font-size: 14px; }
.brand-copy { position: relative; z-index: 1; }
.logo { width: 64px; height: 64px; border-radius: 18px; background: rgba(255, 255, 255, 0.22); display: flex; align-items: center; justify-content: center; font-size: 34px; font-weight: 800; margin-bottom: 22px; }
.brand-copy h1 { margin: 0 0 8px; font-size: 34px; letter-spacing: -0.5px; }
.brand-copy p { margin: 0 0 28px; font-size: 15px; opacity: 0.9; }
.brand-copy ul { margin: 0; padding-left: 18px; line-height: 2.2; font-size: 14px; opacity: 0.92; }
.brand-foot { font-size: 12px; opacity: 0.75; position: relative; z-index: 1; }
.login-panel { display: flex; align-items: center; justify-content: center; padding: 40px; background: #f8f9fb; }
.login-card { width: 420px; background: #fff; border-radius: 22px; padding: 40px; box-shadow: 0 20px 60px rgba(31, 35, 41, 0.1); }
.login-card h2 { margin: 0; font-size: 26px; }
.sub { margin: 8px 0 26px; font-size: 13px; }
label { display: block; font-size: 13px; color: #4b5563; margin: 16px 0 8px; }
.code-row { display: flex; gap: 10px; }
.code-row :deep(.el-input) { flex: 1; }
.submit { width: 100%; margin-top: 24px; }
.wechat { width: 100%; margin: 12px 0 0; }
.small { font-size: 12px; }
.tip { margin-top: 14px; line-height: 1.6; }
.links { text-align: center; margin-top: 20px; font-size: 13px; }
.links a { color: var(--lg-brand); }
@media (max-width: 860px) {
  .login-page { grid-template-columns: 1fr; }
  .login-brand { padding: 32px 24px; }
  .brand-copy h1 { font-size: 26px; }
  .brand-copy ul { display: none; }
  .login-panel { padding: 24px 16px 48px; }
  .login-card { width: 100%; padding: 26px 20px; }
}
</style>
