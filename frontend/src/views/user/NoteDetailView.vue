<template>
  <div v-if="note">
    <van-nav-bar title="笔记详情" left-arrow @click-left="$router.back()" />
    <div class="card note-main">
      <div class="author-row">
        <div class="avatar">{{ (note.authorName || '邻').slice(0, 1) }}</div>
        <div class="author-info" @click="$router.push(`/m/users/${note.userId}`)">
          <div class="name">{{ note.authorName }}</div>
          <div class="muted price-small">{{ note.createTime }}</div>
        </div>
        <van-button v-if="!profile?.self" size="small" round :type="profile?.followed ? 'default' : 'primary'" @click="toggleFollow">
          {{ profile?.followed ? '已关注' : '+ 关注' }}
        </van-button>
      </div>
      <h2 class="title">{{ note.title }}</h2>
      <p class="content">{{ note.content }}</p>
      <div v-if="note.images?.length" class="images">
        <van-image v-for="(img, i) in note.images" :key="i" :src="img" fit="cover" radius="8" />
      </div>
      <div class="muted price-small meta">{{ note.viewCount }} 次浏览</div>
    </div>

    <div class="card">
      <div class="section-title">评论 {{ note.commentCount }}</div>
      <van-empty v-if="!comments.length" description="还没有评论，说点什么吧" image-size="60" />
      <div v-for="c in comments" :key="c.id" class="comment">
        <div class="comment-avatar">{{ (c.nickname || '邻').slice(0, 1) }}</div>
        <div>
          <div class="comment-name">{{ c.nickname }}</div>
          <div class="comment-text">{{ c.content }}</div>
          <div class="muted price-small">{{ c.createTime }}</div>
        </div>
      </div>
      <div class="comment-input">
        <van-field v-model="commentText" placeholder="说点什么…" maxlength="200" />
        <van-button size="small" type="primary" round :loading="posting" @click="submitComment">发送</van-button>
      </div>
    </div>

    <div class="action-bar">
      <div class="action" :class="{ on: note.liked }" @click="toggleLike">❤️ {{ note.likeCount }}</div>
      <div class="action" :class="{ on: note.favorited }" @click="toggleFavorite">⭐ {{ note.favoriteCount }}</div>
      <div class="action" @click="focusComment">💬 评论</div>
    </div>
  </div>
  <van-loading v-else class="page-loading" />
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showFailToast, showSuccessToast } from 'vant'
import { communityApi } from '../../api/modules'
import type { Note, NoteComment, UserProfile } from '../../api/types'
import { useAuthStore } from '../../stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const note = ref<Note | null>(null)
const profile = ref<UserProfile | null>(null)
const comments = ref<NoteComment[]>([])
const commentText = ref('')
const posting = ref(false)

function requireLogin() {
  if (!auth.accessToken) {
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return false
  }
  return true
}

async function load() {
  const id = route.params.id as string
  note.value = await communityApi.detail(id)
  profile.value = await communityApi.profile(note.value.userId).catch(() => null)
  comments.value = await communityApi.comments(id).catch(() => [])
}

async function toggleLike() {
  if (!requireLogin() || !note.value) return
  const res = await communityApi.like(note.value.id)
  note.value.liked = res.active
  note.value.likeCount = res.count
}

async function toggleFavorite() {
  if (!requireLogin() || !note.value) return
  const res = await communityApi.favorite(note.value.id)
  note.value.favorited = res.active
  note.value.favoriteCount = res.count
}

async function toggleFollow() {
  if (!requireLogin() || !note.value) return
  const res = await communityApi.follow(note.value.userId)
  if (profile.value) {
    profile.value.followed = res.active
    profile.value.followerCount = res.count
  }
  showSuccessToast(res.active ? '已关注' : '已取消关注')
}

async function submitComment() {
  if (!requireLogin() || !note.value) return
  if (!commentText.value.trim()) return showFailToast('评论内容不能为空')
  posting.value = true
  try {
    const c = await communityApi.comment(note.value.id, commentText.value.trim())
    comments.value.push(c)
    note.value.commentCount = (note.value.commentCount || 0) + 1
    commentText.value = ''
    showSuccessToast('评论成功')
  } finally {
    posting.value = false
  }
}

function focusComment() {
  document.querySelector<HTMLInputElement>('.comment-input input')?.focus()
}

onMounted(load)
</script>

<style scoped>
.note-main { margin: 12px; }
.author-row { display: flex; align-items: center; gap: 10px; margin-bottom: 12px; }
.avatar { width: 36px; height: 36px; border-radius: 50%; background: #ffe4d6; color: #ff6b35; display: flex; align-items: center; justify-content: center; font-weight: 700; }
.author-info { flex: 1; }
.name { font-weight: 600; font-size: 14px; }
.title { font-size: 20px; margin: 6px 0 8px; }
.content { font-size: 15px; line-height: 1.9; color: #333; white-space: pre-wrap; }
.images { display: grid; grid-template-columns: repeat(3, 1fr); gap: 6px; margin: 10px 0; }
.images .van-image { width: 100%; height: 100px; }
.section-title { font-weight: 700; margin-bottom: 10px; }
.comment { display: flex; gap: 8px; padding: 10px 0; border-bottom: 1px solid #f5f5f5; }
.comment-avatar { width: 30px; height: 30px; border-radius: 50%; background: #f2f3f5; color: #666; display: flex; align-items: center; justify-content: center; font-size: 13px; }
.comment-name { font-size: 13px; font-weight: 600; }
.comment-text { font-size: 14px; margin: 2px 0; }
.comment-input { display: flex; align-items: center; gap: 8px; margin-top: 12px; }
.comment-input .van-button { flex-shrink: 0; width: 64px; }
.action-bar { position: fixed; bottom: 50px; left: 50%; transform: translateX(-50%); width: 100%; max-width: 480px; background: #fff; border-top: 1px solid #f0f0f0; display: flex; justify-content: space-around; padding: 10px 0; }
.action { font-size: 14px; color: #666; }
.action.on { color: #ff6b35; font-weight: 600; }
.page-loading { display: flex; justify-content: center; padding: 80px; }
</style>
