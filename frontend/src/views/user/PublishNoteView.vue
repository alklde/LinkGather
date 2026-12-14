<template>
  <div class="narrow-page">
    <van-nav-bar title="发布笔记" left-arrow @click-left="$router.back()" />
    <van-form class="card form" @submit="submit">
      <van-field v-model="title" label="标题" placeholder="一句话说清楚：哪里、什么、值不值" maxlength="100" />
      <van-field v-model="content" label="正文" type="textarea" rows="6" autosize maxlength="2000" show-word-limit
                 placeholder="分享你的自提体验、选品建议或探店感受…" />
      <van-field v-model="imagesText" label="图片" type="textarea" rows="2"
                 placeholder="图片地址，一行一个（最多 3 张）" />
      <div class="tip muted price-small">支持 http(s) 图片地址；可从商品详情复制主图链接。</div>
      <div class="submit">
        <van-button type="primary" block round native-type="submit" :loading="posting">发布</van-button>
      </div>
    </van-form>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { showFailToast, showSuccessToast } from 'vant'
import { communityApi } from '../../api/modules'

const router = useRouter()
const title = ref('')
const content = ref('')
const imagesText = ref('')
const posting = ref(false)

async function submit() {
  if (!title.value.trim() || !content.value.trim()) {
    return showFailToast('标题和正文都不能为空')
  }
  const images = imagesText.value.split('\n').map((s) => s.trim()).filter(Boolean).slice(0, 3)
  posting.value = true
  try {
    const note = await communityApi.publish({ title: title.value.trim(), content: content.value.trim(), images })
    showSuccessToast('发布成功')
    router.replace(`/m/community/${note.id}`)
  } finally {
    posting.value = false
  }
}
</script>

<style scoped>
.form { margin: 12px; }
.tip { padding: 6px 16px 0; }
.submit { padding: 16px; }
</style>
