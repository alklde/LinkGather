<template>
  <div class="leader">
    <div class="page-head">
      <div>
        <div class="kicker">LEADER WORKBENCH</div>
        <h1>团长中心</h1>
        <p>申请团长、创建店铺与商品、发起拼团，并查看自己店铺的成团情况。</p>
      </div>
      <div v-if="leader" class="status-card">
        <span class="tag" :class="leader.status === 1 ? 'green' : leader.status === 2 ? 'gray' : 'orange'">{{ leaderStatusText(leader.status) }}</span>
        <b>{{ leader.realName }}</b>
        <span class="muted">分佣 {{ (Number(leader.commissionRate) * 100).toFixed(1) }}%</span>
      </div>
    </div>

    <div v-if="loading" class="empty">加载中…</div>

    <template v-else>
      <!-- 还不是团长 / 被驳回 -->
      <div v-if="!leader || leader.status === 2" class="apply-grid">
        <el-card shadow="never" class="apply-card">
          <template #header>
            <div class="card-head">
              <b>{{ leader?.status === 2 ? '重新申请团长' : '申请成为团长' }}</b>
              <span class="muted">审核通过后即可开店、开团并获得分佣</span>
            </div>
          </template>
          <el-form label-position="top" @submit.prevent>
            <el-form-item label="真实姓名">
              <el-input v-model="applyForm.realName" maxlength="20" placeholder="用于平台审核与结算" />
            </el-form-item>
            <el-form-item label="联系手机">
              <el-input v-model="applyForm.phone" maxlength="11" placeholder="11 位手机号" />
            </el-form-item>
            <el-button type="primary" :loading="applying" @click="apply">提交申请</el-button>
          </el-form>
        </el-card>
        <div class="benefit-card">
          <h3>成为团长你可以</h3>
          <ul>
            <li><b>自主开团</b>：选择自己的商品与 SKU，设置拼团价、成团人数与库存</li>
            <li><b>经营店铺</b>：创建店铺、维护商品分类、上架与停售商品</li>
            <li><b>获得分佣</b>：订单核销后按比例结算，账单可查</li>
            <li><b>处理售后</b>：回复评价、查看核销记录与退款进度</li>
          </ul>
        </div>
      </div>

      <!-- 待审核 -->
      <el-card v-else-if="leader.status === 0" shadow="never">
        <el-result icon="info" title="团长申请审核中" sub-title="平台管理员审核通过后，这里会出现开店与开团入口。">
          <template #extra>
            <el-button @click="load">刷新状态</el-button>
            <el-button type="primary" @click="$router.push('/m/home')">先去逛逛</el-button>
          </template>
        </el-result>
      </el-card>

      <!-- 已通过 -->
      <template v-else>
        <div class="stat-strip">
          <div class="stat"><span>我的店铺</span><b>{{ shops.length }}</b></div>
          <div class="stat"><span>我的拼团</span><b>{{ activities.length }}</b></div>
          <div class="stat"><span>进行中</span><b>{{ runningCount }}</b></div>
          <div class="stat"><span>分佣比例</span><b>{{ (Number(leader.commissionRate) * 100).toFixed(1) }}%</b></div>
        </div>

        <!-- 没有店铺：先建店 -->
        <el-card v-if="!shops.length" shadow="never" class="block-card">
          <template #header><b>第一步：创建你的自提店铺</b></template>
          <el-form :model="shopForm" label-width="96px" class="shop-form">
            <div class="form-grid">
              <el-form-item label="店铺名称"><el-input v-model="shopForm.name" placeholder="例如：小陈果园（望京店）" /></el-form-item>
              <el-form-item label="自提地址"><el-input v-model="shopForm.address" placeholder="小区/街道门牌号" /></el-form-item>
              <el-form-item label="经度"><el-input-number v-model="shopForm.longitude" :precision="6" :step="0.001" controls-position="right" /></el-form-item>
              <el-form-item label="纬度"><el-input-number v-model="shopForm.latitude" :precision="6" :step="0.001" controls-position="right" /></el-form-item>
            </div>
            <el-button type="primary" :loading="creatingShop" @click="createShop">创建店铺</el-button>
            <span class="muted tip">坐标决定「附近店铺」排序，演示可填 116.47 / 39.99。</span>
          </el-form>
        </el-card>

        <template v-else>
          <div class="work-grid">
            <!-- 开团表单 -->
            <el-card shadow="never" class="block-card create-card">
              <template #header>
                <div class="card-head">
                  <b>发起新团</b>
                  <el-button link type="primary" @click="productDialog = true">+ 新建商品</el-button>
                </div>
              </template>
              <el-form label-width="96px" :model="activityForm">
                <el-form-item label="店铺">
                  <el-select v-model="activityForm.shopId" style="width: 100%" @change="onShopChange">
                    <el-option v-for="s in shops" :key="s.id" :label="s.name" :value="s.id" />
                  </el-select>
                </el-form-item>
                <el-form-item label="商品">
                  <el-select v-model="activityForm.productId" style="width: 100%" placeholder="选择商品" @change="onProductChange">
                    <el-option v-for="p in products" :key="p.id" :label="p.name" :value="p.id" />
                  </el-select>
                </el-form-item>
                <el-form-item label="规格 SKU">
                  <el-select v-model="activityForm.skuId" style="width: 100%" placeholder="选择规格">
                    <el-option v-for="s in currentSkus" :key="s.id" :label="`${s.name} · ¥${Number(s.price).toFixed(2)}`" :value="s.id" />
                  </el-select>
                </el-form-item>
                <el-form-item label="团购标题">
                  <el-input v-model="activityForm.title" maxlength="40" placeholder="例如：望京红富士 5 斤拼团" />
                </el-form-item>
                <div class="form-grid">
                  <el-form-item label="拼团价"><el-input-number v-model="activityForm.groupPrice" :min="0.01" :precision="2" :step="1" controls-position="right" /></el-form-item>
                  <el-form-item label="原价"><el-input-number v-model="activityForm.originPrice" :min="0.01" :precision="2" :step="1" controls-position="right" /></el-form-item>
                  <el-form-item label="成团人数"><el-input-number v-model="activityForm.targetMembers" :min="2" :max="9999" controls-position="right" /></el-form-item>
                  <el-form-item label="活动库存"><el-input-number v-model="activityForm.totalStock" :min="1" :max="100000" controls-position="right" /></el-form-item>
                </div>
                <el-form-item label="活动时间">
                  <el-date-picker
                    v-model="activityForm.range"
                    type="datetimerange"
                    value-format="YYYY-MM-DD HH:mm:ss"
                    start-placeholder="开始时间"
                    end-placeholder="结束时间"
                    style="width: 100%"
                  />
                </el-form-item>
                <div class="submit-row">
                  <el-button type="primary" size="large" :loading="creatingActivity" @click="createActivity">立即开团</el-button>
                  <span class="muted">开团后立即出现在首页「全部拼团」中</span>
                </div>
              </el-form>
            </el-card>

            <!-- 店铺 & 商品概览 -->
            <div class="side-col">
              <el-card shadow="never" class="block-card">
                <template #header><b>我的店铺</b></template>
                <div v-for="s in shops" :key="s.id" class="shop-row">
                  <div>
                    <b>{{ s.name }}</b>
                    <div class="muted">{{ s.address }}</div>
                  </div>
                  <span class="tag" :class="s.businessStatus === 1 ? 'green' : 'gray'">{{ s.businessStatus === 1 ? '营业中' : '休息中' }}</span>
                </div>
              </el-card>
              <el-card shadow="never" class="block-card">
                <template #header>
                  <div class="card-head"><b>商品</b><span class="muted">{{ products.length }} 个</span></div>
                </template>
                <div v-if="!products.length" class="empty small">还没有商品，先点「新建商品」</div>
                <div v-for="p in products" :key="p.id" class="product-row">
                  <span>{{ p.name }}</span>
                  <span class="muted">¥{{ Number(p.price).toFixed(2) }}</span>
                </div>
              </el-card>
            </div>
          </div>

          <el-card shadow="never" class="block-card">
            <template #header>
              <div class="card-head">
                <b>我的拼团</b>
                <router-link class="link" to="/m/home">去首页查看 →</router-link>
              </div>
            </template>
            <el-table :data="activities" v-loading="loadingActivities" stripe>
              <el-table-column label="标题" min-width="220">
                <template #default="{ row }">
                  <b>{{ row.title }}</b>
                  <div class="muted small">{{ row.productName || '商品' }} · {{ row.shopName || '店铺' }}</div>
                </template>
              </el-table-column>
              <el-table-column label="拼团价" width="120">
                <template #default="{ row }">¥{{ Number(row.groupPrice).toFixed(2) }}</template>
              </el-table-column>
              <el-table-column label="成团/库存" width="120">
                <template #default="{ row }">{{ row.targetMembers }} 人 / {{ row.totalStock }}</template>
              </el-table-column>
              <el-table-column label="状态" width="110">
                <template #default="{ row }">
                  <span class="tag" :class="row.status === 1 ? 'green' : row.status === 0 ? 'orange' : 'gray'">{{ activityStatusText(row.status) }}</span>
                </template>
              </el-table-column>
              <el-table-column label="截止时间" width="180">
                <template #default="{ row }">{{ dateTime(row.endTime) }}</template>
              </el-table-column>
              <el-table-column label="操作" width="150" fixed="right">
                <template #default="{ row }">
                  <el-button link type="primary" @click="$router.push(`/m/activity/${row.id}`)">查看</el-button>
                  <el-button v-if="row.status === 0 || row.status === 1" link type="danger" @click="stopActivity(row)">下架</el-button>
                </template>
              </el-table-column>
            </el-table>
            <div v-if="!activities.length" class="empty small">还没有开过团，使用左侧表单发起第一个拼团</div>
          </el-card>
        </template>
      </template>
    </template>

    <!-- 新建商品 -->
    <el-dialog v-model="productDialog" title="新建商品" width="520px">
      <el-form label-width="90px">
        <el-form-item label="商品名称"><el-input v-model="productForm.name" maxlength="60" placeholder="例如：烟台红富士 5 斤" /></el-form-item>
        <el-form-item label="分类">
          <el-select v-model="productForm.category" style="width: 100%">
            <el-option v-for="c in ['生鲜水果', '蔬菜蛋奶', '肉禽水产', '零食烘焙']" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item label="售价"><el-input-number v-model="productForm.price" :min="0.01" :precision="2" :step="1" controls-position="right" /></el-form-item>
        <el-form-item label="规格名称"><el-input v-model="productForm.skuName" maxlength="20" placeholder="例如：5 斤装" /></el-form-item>
        <el-form-item label="描述"><el-input v-model="productForm.description" type="textarea" :rows="3" maxlength="300" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="productDialog = false">取消</el-button>
        <el-button type="primary" :loading="creatingProduct" @click="createProduct">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { activityApi, leaderApi, productApi, shopApi } from '../../api/modules'
import type { Activity, Leader, Shop } from '../../api/types'
import { activityStatusText, dateTime, leaderStatusText } from '../../utils/format'

const router = useRouter()
const loading = ref(true)
const leader = ref<Leader | null>(null)
const shops = ref<Shop[]>([])
const products = ref<any[]>([])
const activities = ref<Activity[]>([])
const loadingActivities = ref(false)

const applying = ref(false)
const creatingShop = ref(false)
const creatingActivity = ref(false)
const creatingProduct = ref(false)
const productDialog = ref(false)

const applyForm = reactive({ realName: '', phone: '' })
const shopForm = reactive({ name: '', address: '', longitude: 116.47, latitude: 39.99 })
const productForm = reactive({ name: '', category: '生鲜水果', price: 19.9, skuName: '标准装', description: '' })

const activityForm = reactive({
  shopId: 0,
  productId: 0,
  skuId: 0,
  title: '',
  groupPrice: 0,
  originPrice: 0,
  targetMembers: 3,
  totalStock: 100,
  range: [] as string[]
})

const currentSkus = computed(() => products.value.find((p) => p.id === activityForm.productId)?.skus || [])
const runningCount = computed(() => activities.value.filter((a) => a.status === 1).length)

function defaultRange(): string[] {
  // 开始时间至少留 2 分钟，避免「当前分钟:00」已经过去导致后端校验失败
  const start = new Date(Date.now() + 2 * 60 * 1000)
  const end = new Date(Date.now() + 7 * 24 * 3600 * 1000)
  const fmt = (d: Date) => {
    const p = (n: number) => String(n).padStart(2, '0')
    return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}:00`
  }
  return [fmt(start), fmt(end)]
}

async function load() {
  loading.value = true
  try {
    leader.value = await leaderApi.me().catch(() => null)
    if (leader.value?.status === 1) {
      shops.value = await shopApi.mine().catch(() => [])
      if (shops.value.length) {
        activityForm.shopId = shops.value[0].id
        await loadProducts()
      }
      await loadActivities()
      activityForm.range = defaultRange()
    }
  } finally {
    loading.value = false
  }
}

async function loadProducts() {
  if (!activityForm.shopId) return
  const page = await productApi.manage({ shopId: activityForm.shopId, page: 1, size: 50 }).catch(() => ({ records: [] as any[] }))
  products.value = page.records || []
  if (products.value.length) {
    const first = products.value[0]
    activityForm.productId = first.id
    activityForm.skuId = first.skus?.[0]?.id || 0
    activityForm.originPrice = Number(first.skus?.[0]?.price || first.price || 19.9)
    activityForm.groupPrice = Number((activityForm.originPrice * 0.8).toFixed(2))
    activityForm.title = `${first.name} 拼团`
  } else {
    activityForm.productId = 0
    activityForm.skuId = 0
  }
}

async function loadActivities() {
  loadingActivities.value = true
  try {
    const page = await activityApi.mine({ page: 1, size: 50 })
    activities.value = page.records || []
  } finally {
    loadingActivities.value = false
  }
}

function onShopChange() {
  loadProducts()
}

function onProductChange() {
  const product = products.value.find((p) => p.id === activityForm.productId)
  const sku = product?.skus?.[0]
  activityForm.skuId = sku?.id || 0
  activityForm.originPrice = Number(sku?.price || product?.price || 0)
  activityForm.groupPrice = Number((activityForm.originPrice * 0.8).toFixed(2))
  activityForm.title = product ? `${product.name} 拼团` : ''
}

async function apply() {
  if (!applyForm.realName.trim()) return ElMessage.warning('请输入真实姓名')
  if (!/^1[3-9]\d{9}$/.test(applyForm.phone)) return ElMessage.warning('请输入正确手机号')
  applying.value = true
  try {
    leader.value = await leaderApi.apply(applyForm.realName.trim(), applyForm.phone)
    ElMessage.success('申请已提交，等待平台审核')
  } catch (e: any) {
    ElMessage.error(e.message || '申请失败')
  } finally {
    applying.value = false
  }
}

async function createShop() {
  if (!shopForm.name.trim() || !shopForm.address.trim()) return ElMessage.warning('请填写店铺名称与地址')
  creatingShop.value = true
  try {
    await shopApi.create({ ...shopForm })
    ElMessage.success('店铺创建成功')
    shops.value = await shopApi.mine()
    activityForm.shopId = shops.value[0]?.id || 0
    await loadProducts()
  } catch (e: any) {
    ElMessage.error(e.message || '创建失败')
  } finally {
    creatingShop.value = false
  }
}

async function createProduct() {
  if (!productForm.name.trim()) return ElMessage.warning('请输入商品名称')
  creatingProduct.value = true
  try {
    await productApi.create({
      shopId: activityForm.shopId,
      name: productForm.name.trim(),
      category: productForm.category,
      description: productForm.description,
      skus: [{ name: productForm.skuName || '标准装', price: productForm.price }]
    })
    ElMessage.success('商品创建成功')
    productDialog.value = false
    productForm.name = ''
    productForm.description = ''
    await loadProducts()
  } catch (e: any) {
    ElMessage.error(e.message || '创建失败')
  } finally {
    creatingProduct.value = false
  }
}

async function createActivity() {
  if (!activityForm.shopId || !activityForm.productId || !activityForm.skuId) return ElMessage.warning('请选择店铺、商品与规格')
  if (!activityForm.title.trim()) return ElMessage.warning('请填写团购标题')
  if (!activityForm.range?.length) return ElMessage.warning('请选择活动时间')
  if (activityForm.groupPrice >= activityForm.originPrice) return ElMessage.warning('拼团价必须低于原价')
  creatingActivity.value = true
  try {
    const detail = await activityApi.create({
      shopId: activityForm.shopId,
      productId: activityForm.productId,
      skuId: activityForm.skuId,
      title: activityForm.title.trim(),
      groupPrice: activityForm.groupPrice,
      originPrice: activityForm.originPrice,
      targetMembers: activityForm.targetMembers,
      totalStock: activityForm.totalStock,
      startTime: activityForm.range[0],
      endTime: activityForm.range[1]
    })
    ElMessage.success('开团成功，已出现在首页')
    await loadActivities()
    router.push(`/m/activity/${detail.activity.id}`)
  } catch (e: any) {
    ElMessage.error(e.message || '开团失败')
  } finally {
    creatingActivity.value = false
  }
}

async function stopActivity(row: Activity) {
  try {
    await ElMessageBox.confirm(`确定下架「${row.title}」？下架后用户不能再下单。`, '下架拼团', { type: 'warning' })
  } catch {
    return
  }
  try {
    await activityApi.stop(row.id)
    ElMessage.success('已下架')
    await loadActivities()
  } catch (e: any) {
    ElMessage.error(e.message || '操作失败')
  }
}

onMounted(load)
</script>

<style scoped>
.leader { max-width: 1120px; margin: 0 auto; }
.status-card {
  display: flex; align-items: center; gap: 12px; background: #fff; border: 1px solid var(--lg-line);
  border-radius: 14px; padding: 14px 20px; box-shadow: var(--lg-shadow);
}
.status-card b { font-size: 16px; }
.status-card .muted { font-size: 13px; }

.apply-grid { display: grid; grid-template-columns: 1.1fr 0.9fr; gap: 20px; }
.apply-card :deep(.el-card__header), .block-card :deep(.el-card__header) { border-bottom: 1px solid var(--lg-line); }
.card-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.card-head .muted { font-weight: 400; font-size: 13px; }
.benefit-card { background: linear-gradient(150deg, #fff6f0, #fff); border: 1px solid #ffe3d5; border-radius: 18px; padding: 26px; }
.benefit-card h3 { margin: 0 0 16px; }
.benefit-card ul { margin: 0; padding-left: 18px; color: #4b5563; line-height: 2; font-size: 14px; }
.benefit-card b { color: var(--lg-brand); }

.stat-strip { display: grid; grid-template-columns: repeat(4, 1fr); gap: 16px; margin-bottom: 20px; }
.stat { background: #fff; border-radius: 16px; padding: 20px 22px; box-shadow: var(--lg-shadow); display: flex; flex-direction: column; gap: 6px; }
.stat span { color: var(--lg-muted); font-size: 13px; }
.stat b { font-size: 26px; }

.work-grid { display: grid; grid-template-columns: 1.35fr 0.65fr; gap: 20px; align-items: start; }
.side-col { display: flex; flex-direction: column; gap: 20px; }
.form-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 0 18px; }
.submit-row { display: flex; align-items: center; gap: 16px; margin-top: 4px; }
.submit-row .muted { font-size: 13px; }
.shop-row { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; padding: 10px 0; border-bottom: 1px dashed var(--lg-line); }
.shop-row:last-child { border-bottom: 0; }
.shop-row .muted { margin-top: 4px; font-size: 12px; }
.product-row { display: flex; justify-content: space-between; padding: 8px 0; border-bottom: 1px dashed var(--lg-line); font-size: 14px; }
.product-row:last-child { border-bottom: 0; }
.shop-form .tip { margin-left: 12px; font-size: 13px; }
.link { color: var(--lg-brand); font-size: 13px; }
.empty.small { padding: 18px 0; font-size: 13px; }
.el-table { margin-top: 4px; }
</style>
