<template>
  <div>
    <div class="comm-head">
      <div>
        <div class="comm-title">邻集社区</div>
        <div class="muted price-small">真实到店评价与团长选品笔记</div>
      </div>
      <van-button type="primary" round size="small" icon="edit" to="/m/community/publish">发布</van-button>
    </div>

    <van-tabs v-model:active="tab" sticky>
      <van-tab title="关注">
        <van-empty v-if="!loading && !notes.length" description="关注团长后，这里会出现他们的笔记" image-size="72">
          <van-button round size="small" type="primary" to="/m/home">去逛逛</van-button>
        </van-empty>
        <NoteCard v-for="n in notes" :key="n.id" :note="n" />
      </van-tab>
      <van-tab title="热门">
        <van-empty v-if="!loading && !hotNotes.length" description="还没有热门笔记" image-size="72" />
        <NoteCard v-for="n in hotNotes" :key="'h' + n.id" :note="n" />
      </van-tab>
    </van-tabs>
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
  await loadFeed()
  await loadHot()
})
</script>

<style scoped>
.comm-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px;
  background: linear-gradient(135deg, #ff8a5b, #ff6b35);
  color: #fff;
}
.comm-title { font-size: 20px; font-weight: 700; }
.comm-head .muted { color: rgba(255, 255, 255, 0.85); }
</style>
