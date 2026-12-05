<template>
  <div class="admin-login">
    <div class="login-box">
      <div class="brand">
        <div class="mark">邻</div>
        <div>
          <div class="name">邻集 LinkGather</div>
          <div class="sub">平台管理后台</div>
        </div>
      </div>

      <el-form label-position="top" @submit.prevent>
        <el-form-item label="手机号">
          <el-input v-model="phone" maxlength="11" placeholder="管理员手机号" />
        </el-form-item>
        <el-form-item label="验证码">
          <div class="code-row">
            <el-input v-model="code" maxlength="6" placeholder="6 位验证码" />
            <el-button :disabled="counting > 0 || sending" @click="sendCode">
              {{ counting > 0 ? `${counting}s` : '获取验证码' }}
            </el-button>
          </div>
        </el-form-item>
        <el-alert v-if="devCode" :title="`开发模式验证码：${devCode}`" type="info" :closable="false" show-icon />
        <el-button type="primary" class="submit" :loading="loading" @click="login">登录后台</el-button>
      </el-form>

      <div class="footer">
        <router-link to="/m/home">返回商城</router-link>
        <span class="muted">演示管理员：13900000000</span>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { authApi } from '../../api/modules'
import { useAuthStore } from '../../stores/auth'

const router = useRouter()
const auth = useAuthStore()

const phone = ref('13900000000')
const code = ref('')
const devCode = ref('')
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
  if (!/^1[3-9]\d{9}$/.test(phone.value)) return ElMessage.warning('请输入正确的手机号')
  sending.value = true
  try {
    const data: any = await authApi.smsCode(phone.value)
    if (data?.devCode) {
      devCode.value = data.devCode
      code.value = data.devCode
      ElMessage.success('开发模式已自动回填验证码')
    } else {
      ElMessage.success('验证码已发送')
    }
    startCountdown()
  } catch (e: any) {
    ElMessage.error(e.message || '发送失败')
  } finally {
    sending.value = false
  }
}

async function login() {
  if (!/^1[3-9]\d{9}$/.test(phone.value)) return ElMessage.warning('请输入正确的手机号')
  if (!code.value) return ElMessage.warning('请输入验证码')
  loading.value = true
  try {
    await auth.login(phone.value, code.value)
    if (!auth.isAdmin) {
      auth.clear()
      ElMessage.error('该账号不是平台管理员')
      return
    }
    ElMessage.success('登录成功')
    router.replace('/admin/dashboard')
  } catch (e: any) {
    ElMessage.error(e.message || '登录失败')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.admin-login {
  min-height: 100vh; display: flex; align-items: center; justify-content: center;
  background: linear-gradient(135deg, #23262e 0%, #3a3f4b 60%, #ff6b35 160%);
}
.login-box { width: 400px; background: #fff; border-radius: 16px; padding: 32px; box-shadow: 0 20px 60px rgba(0, 0, 0, 0.25); }
.brand { display: flex; align-items: center; gap: 12px; margin-bottom: 26px; }
.mark { width: 46px; height: 46px; border-radius: 12px; background: #ff6b35; color: #fff; display: flex; align-items: center; justify-content: center; font-size: 24px; font-weight: 700; }
.name { font-size: 18px; font-weight: 700; }
.sub { color: #8a919f; font-size: 12px; margin-top: 2px; }
.code-row { display: flex; gap: 10px; }
.submit { width: 100%; margin-top: 16px; }
.footer { display: flex; justify-content: space-between; margin-top: 18px; font-size: 13px; color: #8a919f; }
</style>
