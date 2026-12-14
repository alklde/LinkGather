<template>
  <div class="narrow-page">
    <van-nav-bar title="个人资料" left-arrow @click-left="$router.back()" />
    <van-form class="card" @submit="save">
      <van-field v-model="nickname" label="昵称" maxlength="50" placeholder="给自己起个名字" />
      <van-field v-model="avatar" label="头像" placeholder="头像图片地址（可选）" maxlength="255" />
      <van-field v-model="bio" label="简介" type="textarea" rows="3" maxlength="200" show-word-limit
                 placeholder="介绍一下自己，比如常住小区、擅长选品…" />
      <div class="submit"><van-button type="primary" block round native-type="submit" :loading="saving">保存</van-button></div>
    </van-form>
    <div class="card menu">
      <van-cell title="我的优惠券" is-link to="/m/coupons" />
      <van-cell title="收货地址" is-link to="/m/addresses" />
      <van-cell title="我的主页" is-link :to="`/m/users/${auth.user?.id}`" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { showSuccessToast } from 'vant'
import { accountApi } from '../../api/modules'
import { useAuthStore } from '../../stores/auth'

const auth = useAuthStore()
const router = useRouter()
const nickname = ref(auth.user?.nickname || '')
const avatar = ref(auth.user?.avatar || '')
const bio = ref(auth.user?.bio || '')
const saving = ref(false)

async function save() {
  saving.value = true
  try {
    await accountApi.updateProfile({ nickname: nickname.value, avatar: avatar.value, bio: bio.value })
    await auth.loadMe()
    showSuccessToast('已保存')
    router.back()
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.card { margin: 12px; }
.submit { padding: 16px; }
</style>
