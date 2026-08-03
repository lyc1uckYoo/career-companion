<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import BaseSideDrawer from '../../components/BaseSideDrawer.vue'
import { ApiError, getErrorMessage } from '../../services/httpClient'
import type { AdminAccountItem } from '../../types/accountAuxiliary'
import {
  adminAccounts,
  createAdminAccount,
  updateAdminAccount,
  updateAdminAccountStatus,
} from './accountAuxiliaryApi'

const items = ref<AdminAccountItem[]>([])
const error = ref('')
const message = ref('')
const busy = ref(false)
const form = reactive({
  username: '', password: '', confirmPassword: '', nickname: '',
  roleCode: 'ADMIN', phone: '', email: '',
})
const editingId = ref<number | null>(null)
const editingItem = computed(
  () => items.value.find((item) => item.id === editingId.value) ?? null,
)
const editForm = reactive({
  nickname: '',
  roleCode: 'ADMIN',
  phone: '',
  email: '',
  newPassword: '',
  confirmPassword: '',
  version: 0,
})
async function load(): Promise<void> {
  try { items.value = (await adminAccounts({ page: 1, size: 50 })).items } catch (reason) { error.value = getErrorMessage(reason) }
}
async function create(): Promise<void> {
  busy.value = true
  error.value = ''
  try {
    const created = await createAdminAccount({
      ...form,
      phone: form.phone.trim() || null,
      email: form.email.trim() || null,
    })
    items.value = [created, ...items.value]
    Object.assign(form, { username: '', password: '', confirmPassword: '', nickname: '', roleCode: 'ADMIN', phone: '', email: '' })
    message.value = '管理员账号创建成功。'
  } catch (reason) { error.value = getErrorMessage(reason) } finally { busy.value = false }
}
function beginEdit(item: AdminAccountItem): void {
  editingId.value = item.id
  Object.assign(editForm, {
    nickname: item.displayName,
    roleCode: item.roleCode,
    phone: '',
    email: '',
    newPassword: '',
    confirmPassword: '',
    version: item.version,
  })
  error.value = ''
  message.value = ''
}
function cancelEdit(): void {
  editingId.value = null
}
async function saveEdit(item: AdminAccountItem): Promise<void> {
  busy.value = true
  error.value = ''
  try {
    const updated = await updateAdminAccount(item.id, {
      nickname: editForm.nickname,
      roleCode: editForm.roleCode,
      phone: editForm.phone.trim() || null,
      email: editForm.email.trim() || null,
      newPassword: editForm.newPassword.trim() || null,
      confirmPassword: editForm.confirmPassword.trim() || null,
      version: editForm.version,
    })
    items.value = items.value.map((candidate) => candidate.id === item.id ? updated : candidate)
    editingId.value = null
    message.value = '管理员资料更新成功。'
  } catch (reason) {
    error.value = getErrorMessage(reason)
    if (reason instanceof ApiError && reason.status === 409) await load()
  } finally {
    busy.value = false
  }
}
async function toggle(item: AdminAccountItem): Promise<void> {
  error.value = ''
  try {
    const next = item.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE'
    const updated = await updateAdminAccountStatus(item.id, next, item.version)
    items.value = items.value.map((candidate) => candidate.id === item.id ? updated : candidate)
  } catch (reason) {
    error.value = getErrorMessage(reason)
    if (reason instanceof ApiError && reason.status === 409) await load()
  }
}
onMounted(load)
</script>
<template>
  <section class="page-section auxiliary-page">
    <div class="page-heading">
      <p class="eyebrow">
        Administrator accounts
      </p><h1>管理员账号</h1><p>创建和维护后台管理员，平台会始终保留至少一名可正常登录的超级管理员。</p>
    </div>
    <form
      class="panel form-panel admin-create-form"
      @submit.prevent="create"
    >
      <div class="panel-heading">
        <h2>新建管理员</h2><span>创建后可立即使用</span>
      </div>
      <div class="form-grid">
        <label class="field"><span>用户名</span><input
          v-model="form.username"
          maxlength="64"
        ></label><label class="field"><span>昵称</span><input
          v-model="form.nickname"
          maxlength="64"
        ></label><label class="field"><span>角色</span><select v-model="form.roleCode"><option value="ADMIN">管理员</option><option value="SUPER_ADMIN">超级管理员</option></select></label><label class="field"><span>手机号（可空）</span><input v-model="form.phone"></label><label class="field"><span>邮箱（可空）</span><input v-model="form.email"></label><label class="field"><span>密码</span><input
          v-model="form.password"
          type="password"
        ></label><label class="field"><span>确认密码</span><input
          v-model="form.confirmPassword"
          type="password"
        ></label>
      </div>
      <button
        class="button button--primary"
        type="submit"
        :disabled="busy"
      >
        创建管理员
      </button>
    </form>
    <p
      v-if="error"
      class="notice notice--error"
    >
      {{ error }}
    </p><p
      v-if="message"
      class="notice notice--success"
    >
      {{ message }}
    </p>
    <div class="account-table">
      <article
        v-for="item in items"
        :key="item.id"
        class="panel account-row account-row--admin"
      >
        <div><strong>{{ item.displayName }}</strong><small>#{{ item.id }} · {{ item.username }}</small></div><span>{{ item.roleCode }}</span><span>{{ item.maskedPhone || '无手机号' }}<br>{{ item.maskedEmail || '无邮箱' }}</span><span
          class="status-chip"
          :class="{ 'status-chip--success': item.status === 'ACTIVE' }"
        >
          {{ item.status }}
        </span><div class="account-actions">
          <button
            class="button button--small button--secondary"
            @click="beginEdit(item)"
          >
            编辑
          </button><button
            class="button button--small"
            :class="item.status === 'ACTIVE' ? 'button--danger' : 'button--secondary'"
            @click="toggle(item)"
          >
            {{ item.status === 'ACTIVE' ? '禁用' : '启用' }}
          </button>
        </div>
      </article>
    </div>
    <BaseSideDrawer
      v-if="editingItem"
      title="编辑管理员"
      :description="`正在编辑 ${editingItem.displayName}（${editingItem.username}）`"
      @close="cancelEdit"
    >
      <form
        class="drawer-form"
        @submit.prevent="saveEdit(editingItem)"
      >
        <label class="field"><span>昵称</span><input
          v-model="editForm.nickname"
          maxlength="64"
        ></label><label class="field"><span>角色</span><select v-model="editForm.roleCode"><option value="ADMIN">管理员</option><option value="SUPER_ADMIN">超级管理员</option></select></label><label class="field"><span>新手机号（留空清除）</span><input v-model="editForm.phone"></label><label class="field"><span>新邮箱（留空清除）</span><input v-model="editForm.email"></label><label class="field"><span>新密码（可空）</span><input
          v-model="editForm.newPassword"
          type="password"
        ></label><label class="field"><span>确认新密码</span><input
          v-model="editForm.confirmPassword"
          type="password"
        ></label><div class="account-actions">
          <button
            class="button button--primary"
            type="submit"
            :disabled="busy"
          >
            保存
          </button><button
            class="button button--secondary"
            type="button"
            @click="cancelEdit"
          >
            取消
          </button>
        </div>
      </form>
    </BaseSideDrawer>
  </section>
</template>
