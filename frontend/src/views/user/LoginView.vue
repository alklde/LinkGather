<template>
  <div class="login-page">
    <div class="login-hero">
      <div class="logo">邻</div>
      <h1>邻集 LinkGather</h1>
      <p>社区团购 · 团长开团 · 到店自提</p>
    </div>

    <div class="login-card">
      <van-field v-model="phone" type="tel" label="手机号" placeholder="请输入手机号" maxlength="11" clearable />
      <van-field v-model="code" type="digit" label="验证码" placeholder="请输入 6 位验证码" maxlength="6" clearable>
        <template #button>
          <van-button size="small" type="primary" plain :disabled="counting > 0 || sending" @click="sendCode">
            {{ counting > 0 ? `${counting}s 后重发` : '获取验证码' }}
          </van-button>
        </template>
      </van-field>
      <div class="tips">本地演示环境验证码会直接回显在下方提示中</div>
      <van-button type="primary" block round size="large" :loading="loading" @click="login">登录 / 注册</van-button>
      <van-button block round plain type="success" :loading="wxLoading" @click="wechatLogin">微信一键登录（演示）</van-button>
      <div class="muted price-small tip">真实环境由微信授权回调 code；这里用本地 mock 生成 openid，方便演示账号体系。</div>
      <div class="links">
        <router-link to="/admin/login">平台管理员入口</router-link>
      </div>
    </div>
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
.login-page { min-height: 100vh; background: linear-gradient(160deg, #ff8a4c 0%, #ff6b35 40%, #f5f6f8 40.1%); }
.login-hero { padding: 64px 28px 28px; color: #fff; }
.logo {
  width: 56px; height: 56px; border-radius: 16px; background: rgba(255, 255, 255, 0.22);
  display: flex; align-items: center; justify-content: center; font-size: 30px; font-weight: 700; margin-bottom: 16px;
}
.login-hero h1 { margin: 0 0 6px; font-size: 24px; }
.login-hero p { margin: 0; opacity: 0.85; font-size: 13px; }
.login-card { margin: 8px 20px; background: #fff; border-radius: 16px; padding: 18px 10px 22px; box-shadow: 0 8px 24px rgba(31, 35, 41, 0.08); }
.tips { color: #8a919f; font-size: 12px; padding: 6px 16px 14px; }
.login-card .van-button { margin: 6px 16px 0; width: calc(100% - 32px); }
.links { text-align: center; margin-top: 16px; font-size: 13px; color: #8a919f; }
</style>
