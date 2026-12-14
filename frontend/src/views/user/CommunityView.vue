<template>
  <div class="community">
    <div class="page-head">
      <div>
        <div class="kicker">COMMUNITY</div>
        <h1>邻集社区</h1>
        <p>真实到店评价、团长选品笔记与拼团记录。</p>
      </div>
      <router-link class="publish-btn" to="/m/community/publish">发布笔记</router-link>
    </div>

    <div class="comm-tabs">
      <button :class="{ on: tab === 0 }" @click="tab = 0">关注动态</button>
      <button :class="{ on: tab === 1 }" @click="tab = 1">热门推荐</button>
      <span class="muted tip">{{ tab === 0 ? '关注团长后，这里会出现他们的最新笔记' : '按点赞与互动热度排序' }}</span>
    </div>

    <div v-if="tab === 0">
      <div v-if="!loading && !notes.length" class="empty">
        还没有关注动态。<router-link class="link" to="/m/home">去首页看看 →</router-link>
      </div>
      <div v-else class="note-grid">
        <NoteCard v-for="n in notes" :key="n.id" :note="n" />
      </div>
    </div>

    <div v-else>
      <div v-if="!loading && !hotNotes.length" class="empty">还没有热门笔记</div>
      <div v-else class="note-grid">
        <NoteCard v-for="n in hotNotes" :key="'h' + n.id" :note="n" />
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { communityApi } from '../../api/modules'
import type { Note } from '../../api/types'
import NoteCard from '../../components/NoteCard.vue'

const tab = ref(0)
const notes = ref<Note[]>([])
const hotNotes = ref<Note[]>([])
const loading = ref(false)

async function loadFeed() {
  if (!localStorage.getItem('lg_access')) return
  notes.value = await communityApi.feed().catch(() => [])
}

async function loadHot() {
  loading.value = true
  hotNotes.value = await communityApi.hot().catch(() => [])
  loading.value = false
}

watch(tab, (v) => (v === 1 ? loadHot() : loadFeed()))
onMounted(async () => {
  await Promise.all([loadFeed(), loadHot()])
})
</script>

<style scoped>
.publish-btn { background: var(--lg-brand); color: #fff; padding: 10px 20px; border-radius: 10px; font-size: 14px; font-weight: 600; }
.publish-btn:hover { background: var(--lg-brand-dark); }
.comm-tabs { display: flex; align-items: center; gap: 6px; margin-bottom: 20px; }
.comm-tabs button { border: 1px solid var(--lg-line); background: #fff; padding: 9px 20px; border-radius: 10px; cursor: pointer; font-size: 14px; color: #4b5563; }
.comm-tabs button.on { background: var(--lg-brand); border-color: var(--lg-brand); color: #fff; font-weight: 600; }
.comm-tabs .tip { margin-left: 12px; font-size: 13px; }
.note-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 18px; }
.link { color: var(--lg-brand); }
@media (max-width: 1000px) { .note-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
@media (max-width: 660px) { .note-grid { grid-template-columns: 1fr; } }
</style>
