<template>
  <el-card shadow="never">
    <div class="toolbar">
      <el-select v-model="shopId" style="width: 200px" @change="reload">
        <el-option label="小陈果园（望京店）" :value="3001" />
        <el-option label="邻里鲜生（望京店）" :value="3002" />
      </el-select>
      <el-button @click="categoryShow = true">分类管理</el-button>
      <span class="muted">商品与分类是店铺经营的基础数据，团长只能管理自己的店，平台管理员可管理任意店铺</span>
    </div>

    <el-table :data="rows" v-loading="loading" stripe>
      <el-table-column label="商品" min-width="220">
        <template #default="{ row }">
          <div class="product-cell">
            <el-image v-if="row.mainImage" :src="row.mainImage" fit="cover" class="thumb" />
            <div>
              <div class="name">{{ row.name }}</div>
              <div class="muted small">{{ row.category || '未分类' }}</div>
            </div>
          </div>
        </template>
      </el-table-column>
      <el-table-column prop="price" label="价格" width="110">
        <template #default="{ row }">¥{{ Number(row.price).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="110">
        <template #default="{ row }">
          <el-switch :model-value="row.status === 1" @change="(v: boolean) => toggle(row, v)" />
        </template>
      </el-table-column>
      <el-table-column prop="description" label="描述" min-width="200" show-overflow-tooltip />
      <el-table-column label="操作" width="110">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination class="pager" layout="total, prev, pager, next" :total="total" :page-size="size" :current-page="page" @current-change="load" />
  </el-card>

  <el-dialog v-model="editShow" title="编辑商品" width="520px">
    <el-form label-width="90px">
      <el-form-item label="名称"><el-input v-model="form.name" maxlength="60" /></el-form-item>
      <el-form-item label="分类">
        <el-select v-model="form.categoryId" placeholder="选择分类" style="width: 100%">
          <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="描述"><el-input v-model="form.description" type="textarea" :rows="3" maxlength="300" show-word-limit /></el-form-item>
      <el-form-item label="商品图">
        <el-upload :show-file-list="false" :http-request="uploadImage" accept="image/*">
          <el-image v-if="form.mainImage" :src="form.mainImage" fit="cover" class="upload-preview" />
          <el-button v-else>上传图片</el-button>
        </el-upload>
        <div class="muted small" style="margin-left: 12px">本地演示存储，生产可替换为 OSS</div>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="editShow = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="save">保存</el-button>
    </template>
  </el-dialog>

  <el-dialog v-model="categoryShow" title="分类管理" width="480px">
    <div class="cat-add">
      <el-input v-model="newCategory" placeholder="新分类名称" maxlength="20" style="width: 220px" />
      <el-button type="primary" @click="addCategory">添加</el-button>
    </div>
    <el-table :data="categories" size="small">
      <el-table-column prop="name" label="分类名称" />
      <el-table-column prop="sort" label="排序" width="80" />
      <el-table-column label="操作" width="90">
        <template #default="{ row }">
          <el-button link type="danger" @click="removeCategory(row)">禁用</el-button>
        </template>
      </el-table-column>
    </el-table>
  </el-dialog>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { categoryApi, productApi } from '../../api/modules'
import type { Category } from '../../api/types'

const shopId = ref(3001)
const rows = ref<any[]>([])
const total = ref(0)
const page = ref(1)
const size = 10
const loading = ref(false)
const categories = ref<Category[]>([])
const categoryShow = ref(false)
const editShow = ref(false)
const saving = ref(false)
const newCategory = ref('')
const currentId = ref<number | null>(null)
const form = reactive({ name: '', categoryId: undefined as number | undefined, description: '', mainImage: '' })

async function load(p = page.value) {
  loading.value = true
  page.value = p
  try {
    const data = await productApi.manage({ shopId: shopId.value, page: p, size })
    rows.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}

async function loadCategories() {
  categories.value = await categoryApi.byShop(shopId.value)
}

function reload() {
  load(1)
  loadCategories()
}

function openEdit(row: any) {
  currentId.value = row.id
  form.name = row.name
  form.categoryId = row.categoryId || undefined
  form.description = row.description || ''
  form.mainImage = row.mainImage || ''
  editShow.value = true
}

async function save() {
  if (!form.name.trim()) {
    ElMessage.warning('名称不能为空')
    return
  }
  saving.value = true
  try {
    await productApi.update(currentId.value!, {
      name: form.name.trim(),
      categoryId: form.categoryId,
      description: form.description,
      mainImage: form.mainImage
    })
    ElMessage.success('已保存')
    editShow.value = false
    load()
  } catch (e: any) {
    ElMessage.error(e.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function toggle(row: any, visible: boolean) {
  await productApi.toggle(row.id, visible ? 1 : 0)
  ElMessage.success(visible ? '已上架' : '已下架')
  load()
}

async function uploadImage(options: any) {
  try {
    const res = await productApi.upload(options.file)
    form.mainImage = res.url
    ElMessage.success('图片已上传')
  } catch (e: any) {
    ElMessage.error(e.message || '上传失败')
  }
}

async function addCategory() {
  if (!newCategory.value.trim()) return
  await categoryApi.create({ shopId: shopId.value, name: newCategory.value.trim(), sort: categories.value.length + 1 })
  newCategory.value = ''
  await loadCategories()
  ElMessage.success('分类已添加')
}

async function removeCategory(row: Category) {
  await categoryApi.disable(row.id)
  await loadCategories()
  ElMessage.success('已禁用')
}

onMounted(() => {
  load(1)
  loadCategories()
})
</script>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 12px; margin-bottom: 14px; }
.product-cell { display: flex; gap: 10px; align-items: center; }
.thumb { width: 44px; height: 44px; border-radius: 8px; }
.name { font-weight: 600; }
.small { font-size: 12px; }
.upload-preview { width: 88px; height: 88px; border-radius: 8px; }
.cat-add { display: flex; gap: 10px; margin-bottom: 12px; }
.pager { margin-top: 14px; justify-content: flex-end; }
</style>
