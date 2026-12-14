<template>
  <div class="home">
    <section class="hero">
      <div class="hero-copy">
        <div class="kicker">COMMUNITY GROUP BUY</div>
        <h1>邻里好物，<br />拼着买更划算</h1>
        <p>团长选品开团，邻居一起拼单，到店自提更省心。支持评价、退款与团长分佣。</p>
        <div class="hero-actions">
          <router-link class="btn-primary" to="/m/community">逛逛社区</router-link>
          <router-link class="btn-ghost" to="/m/leader">我要开团</router-link>
        </div>
        <div class="hero-stats">
          <div><b>{{ activities.length }}</b><span>进行中拼团</span></div>
          <div><b>{{ hot.length }}</b><span>热门好物</span></div>
          <div><b>3 步</b><span>开团 · 成团 · 自提</span></div>
        </div>
      </div>
      <div class="hero-art">
        <div class="art-card art-a">
          <span class="art-tag">明日自提</span>
          <b>烟台红富士</b>
          <span class="art-price">¥15.90 <s>¥29.90</s></span>
        </div>
        <div class="art-card art-b">
          <span class="art-tag">团长推荐</span>
          <b>云南蓝莓 125g×4</b>
          <span class="art-price">¥19.90 <s>¥39.90</s></span>
        </div>
      </div>
    </section>

    <section v-if="hot.length" class="block">
      <div class="block-head">
        <div><h2>热门拼团</h2><p>按成团热度排序，手慢无</p></div>
        <router-link class="more" to="/m/community">去社区看看 →</router-link>
      </div>
      <div class="hot-grid">
        <article v-for="item in hot.slice(0, 4)" :key="`hot-${item.id}`" class="hot-card" @click="open(item.id)">
          <div class="hot-emoji">{{ emoji(item.id) }}</div>
          <div class="hot-body">
            <span class="tag orange">热度 {{ item.heat || 0 }}</span>
            <b>{{ item.title }}</b>
            <span class="muted">{{ item.productName || '精选好物' }}</span>
            <div class="hot-foot">
              <span class="price">¥{{ money(item.groupPrice) }}</span>
              <span class="muted">{{ item.targetMembers }} 人成团</span>
            </div>
          </div>
        </article>
      </div>
    </section>

    <section class="block">
      <div class="block-head">
        <div><h2>全部拼团</h2><p>附近团长正在开团，支付后到店自提</p></div>
        <div class="filters">
          <button :class="{ on: filter === 'all' }" @click="filter = 'all'">全部</button>
          <button :class="{ on: filter === 'running' }" @click="filter = 'running'">进行中</button>
          <button :class="{ on: filter === 'new' }" @click="filter = 'new'">即将开始</button>
        </div>
      </div>

      <div v-if="loading" class="empty">正在加载拼团…</div>
      <div v-else-if="!visible.length" class="empty">暂无符合条件的活动</div>
      <div v-else class="activity-grid">
        <article v-for="item in visible" :key="item.id" class="activity-card" @click="open(item.id)">
          <div class="cover" :class="`cover-${item.id % 4}`">
            <span class="cover-emoji">{{ emoji(item.id) }}</span>
            <span class="status" :class="item.status === 1 ? 'ok' : 'wait'">{{ activityStatusText(item.status) }}</span>
          </div>
          <div class="activity-body">
            <h3>{{ item.title }}</h3>
            <p class="muted">{{ item.productName || '社区精选' }} · {{ item.shopName || '邻集小店' }}</p>
            <div class="price-row">
              <span class="price"><small>¥</small>{{ money(item.groupPrice) }}</span>
              <s class="muted">¥{{ money(item.originPrice) }}</s>
              <span class="muted target">{{ item.targetMembers }} 人成团</span>
            </div>
            <div class="meta-row">
              <span>库存 {{ item.totalStock }}</span>
              <span>截止 {{ dateTime(item.endTime) }}</span>
            </div>
          </div>
        </article>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { activityApi } from '../../api/modules'
import type { Activity } from '../../api/types'
import { activityStatusText, dateTime, money } from '../../utils/format'

const router = useRouter()
const hot = ref<Activity[]>([])
const activities = ref<Activity[]>([])
const loading = ref(true)
const filter = ref<'all' | 'running' | 'new'>('all')

const visible = computed(() => {
  if (filter.value === 'running') return activities.value.filter((a) => a.status === 1)
  if (filter.value === 'new') return activities.value.filter((a) => a.status === 0)
  return activities.value
})

const emojis = ['🥬', '🍎', '🫐', '🥩', '🍊', '🥚', '🍞', '🧀']
function emoji(id: number) {
  return emojis[id % emojis.length]
}

async function load() {
  loading.value = true
  try {
    const [hotList, page] = await Promise.all([
      activityApi.hot().catch(() => [] as Activity[]),
      activityApi.page({ page: 1, size: 24 })
    ])
    hot.value = hotList || []
    activities.value = page.records || []
  } finally {
    loading.value = false
  }
}

function open(id: number) {
  router.push(`/m/activity/${id}`)
}

onMounted(load)
</script>

<style scoped>
.hero {
  display: grid; grid-template-columns: 1.15fr 0.85fr; gap: 32px;
  background: linear-gradient(120deg, #fff4ee 0%, #fff 55%, #f2fff8 100%);
  border: 1px solid #ffe9de; border-radius: 24px; padding: 48px 48px 40px;
}
.hero-copy h1 { margin: 10px 0 16px; font-size: 44px; line-height: 1.22; letter-spacing: -1px; }
.hero-copy p { margin: 0; color: #5b6472; font-size: 15px; line-height: 1.8; max-width: 460px; }
.hero-actions { display: flex; gap: 12px; margin: 26px 0 30px; }
.btn-primary, .btn-ghost { padding: 12px 24px; border-radius: 12px; font-size: 15px; font-weight: 600; }
.btn-primary { background: var(--lg-brand); color: #fff; box-shadow: 0 10px 22px rgba(255, 107, 53, 0.28); }
.btn-primary:hover { background: var(--lg-brand-dark); }
.btn-ghost { background: #fff; border: 1px solid #e6e8ec; color: #374151; }
.hero-stats { display: flex; gap: 40px; border-top: 1px dashed #f0ded4; padding-top: 22px; }
.hero-stats div { display: flex; flex-direction: column; gap: 4px; }
.hero-stats b { font-size: 24px; }
.hero-stats span { color: var(--lg-muted); font-size: 13px; }

.hero-art { position: relative; min-height: 320px; }
.art-card {
  position: absolute; width: 230px; padding: 20px; border-radius: 18px;
  background: #fff; box-shadow: 0 18px 42px rgba(31, 35, 41, 0.12);
  display: flex; flex-direction: column; gap: 6px;
}
.art-card b { font-size: 16px; }
.art-tag { align-self: flex-start; background: #eafaf1; color: #0d9458; font-size: 11px; border-radius: 999px; padding: 3px 9px; }
.art-price { color: var(--lg-brand); font-weight: 700; }
.art-price s { color: #b9c0cb; font-weight: 400; font-size: 12px; }
.art-a { top: 10px; left: 0; transform: rotate(-4deg); }
.art-b { top: 110px; right: 6px; transform: rotate(3deg); }

.block { margin-top: 44px; }
.block-head { display: flex; align-items: flex-end; justify-content: space-between; gap: 16px; margin-bottom: 18px; }
.block-head h2 { margin: 0; font-size: 24px; }
.block-head p { margin: 6px 0 0; color: var(--lg-muted); font-size: 13px; }
.more { color: var(--lg-brand); font-size: 14px; }
.filters { display: flex; gap: 6px; background: #fff; border: 1px solid var(--lg-line); border-radius: 12px; padding: 4px; }
.filters button { border: 0; background: transparent; padding: 7px 15px; border-radius: 9px; cursor: pointer; color: #4b5563; font-size: 14px; }
.filters button.on { background: var(--lg-brand); color: #fff; }

.hot-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 16px; }
.hot-card {
  background: #fff; border-radius: 16px; padding: 16px; display: flex; gap: 14px;
  box-shadow: var(--lg-shadow); cursor: pointer; transition: transform 0.15s, box-shadow 0.15s;
}
.hot-card:hover, .activity-card:hover { transform: translateY(-3px); box-shadow: 0 16px 36px rgba(31, 35, 41, 0.1); }
.hot-emoji { width: 56px; height: 56px; border-radius: 14px; background: #fff4ee; display: flex; align-items: center; justify-content: center; font-size: 28px; flex-shrink: 0; }
.hot-body { display: flex; flex-direction: column; gap: 5px; min-width: 0; }
.hot-body b { font-size: 15px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.hot-body .muted { font-size: 12px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.hot-foot { display: flex; align-items: baseline; justify-content: space-between; margin-top: 4px; }

.activity-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 18px; }
.activity-card { background: #fff; border-radius: 18px; overflow: hidden; box-shadow: var(--lg-shadow); cursor: pointer; transition: transform 0.15s, box-shadow 0.15s; }
.cover { height: 150px; position: relative; display: flex; align-items: center; justify-content: center; }
.cover-0 { background: linear-gradient(135deg, #ffe8d9, #ffd0b5); }
.cover-1 { background: linear-gradient(135deg, #e4f7ec, #c9efd9); }
.cover-2 { background: linear-gradient(135deg, #e8efff, #d3e0ff); }
.cover-3 { background: linear-gradient(135deg, #fff6d9, #ffe9a8); }
.cover-emoji { font-size: 56px; filter: drop-shadow(0 8px 10px rgba(0, 0, 0, 0.12)); }
.status { position: absolute; right: 12px; top: 12px; font-size: 12px; padding: 3px 9px; border-radius: 999px; background: rgba(255, 255, 255, 0.9); }
.status.ok { color: #0d9458; }
.status.wait { color: #b45309; }
.activity-body { padding: 16px 18px 18px; }
.activity-body h3 { margin: 0; font-size: 17px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.activity-body p { margin: 6px 0 12px; font-size: 12px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.price-row { display: flex; align-items: baseline; gap: 8px; }
.price-row .price { font-size: 24px; }
.price-row s { font-size: 12px; }
.target { margin-left: auto; font-size: 12px; }
.meta-row { display: flex; justify-content: space-between; margin-top: 12px; padding-top: 12px; border-top: 1px dashed var(--lg-line); color: var(--lg-muted); font-size: 12px; }

@media (max-width: 1100px) {
  .hero { grid-template-columns: 1fr; padding: 36px; }
  .hero-art { display: none; }
  .hot-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .activity-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 680px) {
  .hero-copy h1 { font-size: 30px; }
  .hero-stats { gap: 20px; }
  .hot-grid, .activity-grid { grid-template-columns: 1fr; }
  .block-head { align-items: flex-start; flex-direction: column; }
}
</style>
