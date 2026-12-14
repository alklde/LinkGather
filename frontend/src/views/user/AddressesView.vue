<template>
  <div class="narrow-page">
    <van-nav-bar title="收货地址" left-arrow @click-left="$router.back()" />
    <van-empty v-if="!list.length" description="还没有地址" image-size="70" />
    <div v-for="a in list" :key="a.id" class="card addr">
      <div class="row">
        <b>{{ a.receiver }}</b> <span class="muted">{{ a.phone }}</span>
        <van-tag v-if="a.isDefault" type="warning">默认</van-tag>
      </div>
      <div class="muted price-small">{{ a.province }}{{ a.city }}{{ a.district }} {{ a.detail }}</div>
      <div class="ops">
        <van-button size="mini" plain @click="setDefault(a)">设为默认</van-button>
        <van-button size="mini" plain type="danger" @click="remove(a)">删除</van-button>
      </div>
    </div>
    <div class="add-bar">
      <van-button type="primary" block round icon="plus" @click="show = true">新增地址</van-button>
    </div>

    <van-popup v-model:show="show" position="bottom" round>
      <div class="popup">
        <div class="popup-title">新增地址</div>
        <van-field v-model="form.receiver" label="收货人" placeholder="姓名" />
        <van-field v-model="form.phone" label="手机号" placeholder="11 位手机号" maxlength="11" />
        <van-field v-model="form.city" label="城市" placeholder="如 北京市" />
        <van-field v-model="form.district" label="区县" placeholder="如 朝阳区" />
        <van-field v-model="form.detail" label="详细地址" placeholder="小区、楼栋、门牌号" />
        <div class="popup-btn">
          <van-button type="primary" block round :loading="saving" @click="add">保存</van-button>
        </div>
      </div>
    </van-popup>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { showFailToast, showSuccessToast } from 'vant'
import { accountApi } from '../../api/modules'
import type { Address } from '../../api/types'

const list = ref<Address[]>([])
const show = ref(false)
const saving = ref(false)
const form = reactive({ receiver: '', phone: '', province: '', city: '', district: '', detail: '', isDefault: false })

async function load() {
  list.value = await accountApi.addresses().catch(() => [])
}

async function add() {
  if (!form.receiver || !/^1[3-9]\d{9}$/.test(form.phone) || !form.detail) {
    return showFailToast('请填写收货人、正确手机号和详细地址')
  }
  saving.value = true
  try {
    await accountApi.addAddress({ ...form })
    show.value = false
    Object.assign(form, { receiver: '', phone: '', city: '', district: '', detail: '', isDefault: false })
    showSuccessToast('已添加')
    load()
  } finally {
    saving.value = false
  }
}

async function setDefault(a: Address) {
  await accountApi.updateAddress(a.id, { ...a, isDefault: true })
  load()
}

async function remove(a: Address) {
  await accountApi.deleteAddress(a.id)
  load()
}

onMounted(load)
</script>

<style scoped>
.addr { margin: 12px; }
.row { display: flex; gap: 8px; align-items: center; margin-bottom: 4px; }
.ops { display: flex; gap: 8px; margin-top: 8px; }
.add-bar { position: fixed; bottom: 65px; width: 100%; max-width: 480px; padding: 0 16px; box-sizing: border-box; }
.popup { padding: 16px; }
.popup-title { font-weight: 700; margin-bottom: 8px; }
.popup-btn { padding: 16px 0 8px; }
</style>
