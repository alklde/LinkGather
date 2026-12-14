<template>
  <div class="note-card" @click="$router.push(`/m/community/${note.id}`)">
    <div class="note-author">
      <div class="note-avatar">{{ (note.authorName || '邻').slice(0, 1) }}</div>
      <div class="note-author-name">{{ note.authorName }}</div>
      <span class="muted price-small">{{ fromNow(note.createTime) }}</span>
    </div>
    <div class="note-title">{{ note.title }}</div>
    <div class="note-content">{{ note.content }}</div>
    <div v-if="note.images?.length" class="note-images" :class="{ single: note.images.length === 1 }">
      <van-image v-for="(img, i) in note.images.slice(0, 3)" :key="i" :src="img" fit="cover" radius="8" />
    </div>
    <div class="note-foot">
      <span>❤️ {{ note.likeCount }}</span>
      <span>⭐ {{ note.favoriteCount }}</span>
      <span>💬 {{ note.commentCount }}</span>
    </div>
  </div>
</template>

<script setup lang="ts">
import type { Note } from '../api/types'

defineProps<{ note: Note }>()

function fromNow(t: string) {
  if (!t) return ''
  const diff = Date.now() - new Date(t).getTime()
  const m = Math.floor(diff / 60000)
  if (m < 1) return '刚刚'
  if (m < 60) return `${m} 分钟前`
  const h = Math.floor(m / 60)
  if (h < 24) return `${h} 小时前`
  return `${Math.floor(h / 24)} 天前`
}
</script>

<style scoped>
.note-card {
  background: #fff; border-radius: 16px; padding: 20px; cursor: pointer;
  box-shadow: var(--lg-shadow); transition: transform 0.15s, box-shadow 0.15s;
  display: flex; flex-direction: column;
}
.note-card:hover { transform: translateY(-3px); box-shadow: 0 16px 36px rgba(31, 35, 41, 0.1); }
.note-author { display: flex; align-items: center; gap: 8px; margin-bottom: 12px; }
.note-avatar { width: 32px; height: 32px; border-radius: 50%; background: #ffe4d6; color: #ff6b35; display: flex; align-items: center; justify-content: center; font-weight: 700; }
.note-author-name { font-size: 13px; color: #333; font-weight: 600; flex: 1; }
.note-title { font-size: 17px; font-weight: 700; margin-bottom: 6px; }
.note-content { font-size: 13px; color: #666; line-height: 1.75; display: -webkit-box; -webkit-line-clamp: 3; -webkit-box-orient: vertical; overflow: hidden; }
.note-images { display: flex; gap: 8px; margin-top: 12px; }
.note-images .van-image { width: 84px; height: 84px; }
.note-images.single .van-image { width: 180px; height: 120px; }
.note-foot { display: flex; gap: 20px; margin-top: auto; padding-top: 14px; font-size: 12px; color: #999; }
</style>
