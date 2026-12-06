<template>
  <div v-if="profile">
    <div class="head">
      <div class="avatar">{{ (profile.nickname || '邻').slice(0, 1) }}</div>
      <div class="name">{{ profile.nickname }}</div>
      <div class="bio">{{ profile.bio || '这个人很懒，还没写简介' }}</div>
      <div class="stats">
        <div><b>{{ profile.noteCount }}</b><span>笔记</span></div>
        <div><b>{{ profile.followerCount }}</b><span>粉丝</span></div>
        <div><b>{{ profile.followingCount }}</b><span>关注</span></div>
      </div>
      <van-button v-if="!profile.self" round size="small" class="follow"
                  :type="profile.followed ? 'default' : 'primary'" @click="toggleFollow">
        {{ profile.followed ? '已关注' : '+ 关注' }}
      </van-button>
    </div>
    <div class="card">
      <div class="section-title">TA 的笔记</div>
      <van-empty v-if="!notes.length" description="还没有发布笔记" image-size="60" />
      <NoteCard v-for="n in notes" :key="n.id" :note="n" />
    </div>
  </div>
  <van-loading v-else class="page-loading" />
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { showSuccessToast } from 'vant'
import { communityApi } from '../../api/modules'
import type { Note, UserProfile } from '../../api/types'
import NoteCard from '../../components/NoteCard.vue'

const route = useRoute()
const profile = ref<UserProfile | null>(null)
const notes = ref<Note[]>([])

async function load() {
  const id = Number(route.params.id)
  profile.value = await communityApi.profile(id)
  notes.value = await communityApi.userNotes(id).catch(() => [])
}

async function toggleFollow() {
  if (!profile.value) return
  const res = await communityApi.follow(profile.value.id)
  profile.value.followed = res.active
  profile.value.followerCount = res.count
  showSuccessToast(res.active ? '已关注' : '已取消关注')
}

onMounted(load)
</script>

<style scoped>
.head { background: linear-gradient(135deg, #ff8a5b, #ff6b35); color: #fff; padding: 24px 16px; text-align: center; }
.avatar { width: 64px; height: 64px; border-radius: 50%; margin: 0 auto 8px; background: rgba(255, 255, 255, 0.25); display: flex; align-items: center; justify-content: center; font-size: 26px; font-weight: 700; }
.name { font-size: 18px; font-weight: 700; }
.bio { font-size: 12px; opacity: 0.9; margin: 4px 0 10px; }
.stats { display: flex; justify-content: center; gap: 28px; }
.stats div { display: flex; flex-direction: column; }
.stats b { font-size: 17px; }
.stats span { font-size: 11px; opacity: 0.85; }
.follow { margin-top: 12px; }
.card .note-card { margin: 10px 0; box-shadow: none; padding: 10px 0; border-bottom: 1px solid #f5f5f5; }
</style>
