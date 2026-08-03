<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ApiError, getErrorMessage } from '../../services/httpClient'
import type {
  ApplicationWorkspace,
  RecapOutcome,
} from '../../types/accountAuxiliary'
import {
  applicationWorkspace,
  completeRecap,
  createNote,
  deleteNote,
  updateNote,
  updateWorkspace,
} from './accountAuxiliaryApi'

const props = defineProps<{ applicationId: number }>()
const workspace = ref<ApplicationWorkspace | null>(null)
const loading = ref(true)
const saving = ref(false)
const error = ref('')
const success = ref('')
const editingNoteId = ref<number | null>(null)
const editingNoteContent = ref('')
const form = reactive({ remark: '', reminderAt: '', note: '', outcome: '' as RecapOutcome | '' })

const recapOptions = computed<Array<{ value: RecapOutcome; label: string }>>(() => {
  const status = workspace.value?.applicationStatus
  if (status === 'OFFER') return [
    { value: 'ONBOARDED', label: '已入职' },
  ]
  if (status === 'REJECTED') return [
    { value: 'COMPANY_REJECTED', label: '企业未通过' },
    { value: 'NO_OFFER', label: '未获得 Offer' },
  ]
  if (status === 'WITHDRAWN') return [
    { value: 'APPLICANT_DECLINED', label: '主动放弃' },
    { value: 'NO_OFFER', label: '未获得 Offer' },
  ]
  return []
})

function hydrate(value: ApplicationWorkspace): void {
  workspace.value = value
  form.remark = value.remark ?? ''
  form.reminderAt = value.reminderAt
    ? new Date(value.reminderAt).toISOString().slice(0, 16)
    : ''
}

async function load(): Promise<void> {
  loading.value = true
  error.value = ''
  try {
    hydrate(await applicationWorkspace(props.applicationId))
  } catch (reason) {
    error.value = getErrorMessage(reason)
  } finally {
    loading.value = false
  }
}

async function run(operation: () => Promise<void>, message: string): Promise<void> {
  if (saving.value) return
  saving.value = true
  error.value = ''
  success.value = ''
  try {
    await operation()
    success.value = message
  } catch (reason) {
    error.value = getErrorMessage(reason)
    if (reason instanceof ApiError && reason.status === 409) await load()
  } finally {
    saving.value = false
  }
}

function saveWorkspace(): Promise<void> {
  return run(async () => {
    if (!workspace.value) return
    const reminder = form.reminderAt
      ? new Date(form.reminderAt).toISOString()
      : null
    hydrate(await updateWorkspace(props.applicationId, {
      remark: form.remark.trim() || null,
      reminderAt: reminder,
      version: workspace.value.version,
    }))
  }, '个人备注和提醒已保存。')
}

function addNote(): Promise<void> {
  return run(async () => {
    if (!workspace.value || !form.note.trim()) return
    const note = await createNote(props.applicationId, form.note.trim())
    workspace.value = {
      ...workspace.value,
      notes: [...workspace.value.notes, note],
    }
    form.note = ''
  }, '跟进记录已保存。')
}

function removeNote(noteId: number, version: number): Promise<void> {
  return run(async () => {
    await deleteNote(props.applicationId, noteId, version)
    if (workspace.value) {
      workspace.value = {
        ...workspace.value,
        notes: workspace.value.notes.filter((note) => note.id !== noteId),
      }
    }
  }, '跟进记录已删除。')
}

function beginNoteEdit(noteId: number, content: string): void {
  editingNoteId.value = noteId
  editingNoteContent.value = content
}

function cancelNoteEdit(): void {
  editingNoteId.value = null
  editingNoteContent.value = ''
}

function saveNote(noteId: number, version: number): Promise<void> {
  return run(async () => {
    if (!workspace.value || !editingNoteContent.value.trim()) return
    const updated = await updateNote(
      props.applicationId,
      noteId,
      editingNoteContent.value.trim(),
      version,
    )
    workspace.value = {
      ...workspace.value,
      notes: workspace.value.notes.map((note) => note.id === noteId ? updated : note),
    }
    cancelNoteEdit()
  }, '跟进记录已更新。')
}

function saveRecap(): Promise<void> {
  return run(async () => {
    if (!workspace.value || !form.outcome) return
    hydrate(await completeRecap(props.applicationId, {
      outcome: form.outcome,
      version: workspace.value.version,
    }))
  }, '求职复盘已保存。')
}

onMounted(load)
</script>

<template>
  <article class="panel workspace-sidecar">
    <div class="panel-heading">
      <div>
        <h2>我的投递工作台</h2>
        <p class="muted-text">
          以下备注、提醒和复盘只属于你，不会改变平台投递状态。
        </p>
      </div>
      <span v-if="workspace">仅自己可见</span>
    </div>
    <div
      v-if="loading"
      class="state-content"
    >
      <span class="spinner" /><strong>读取个人工作区…</strong>
    </div>
    <div
      v-else-if="!workspace"
      class="notice notice--error"
    >
      {{ error || '工作区不可用' }}
    </div>
    <template v-else>
      <p
        v-if="error"
        class="notice notice--error"
        role="alert"
      >
        {{ error }}
      </p>
      <p
        v-if="success"
        class="notice notice--success"
        role="status"
      >
        {{ success }}
      </p>
      <form
        class="workspace-sidecar__form"
        @submit.prevent="saveWorkspace"
      >
        <label class="field field--wide">
          <span>个人备注</span>
          <textarea
            v-model="form.remark"
            maxlength="500"
            rows="3"
            :disabled="saving"
          />
        </label>
        <label class="field">
          <span>提醒时间</span>
          <input
            v-model="form.reminderAt"
            type="datetime-local"
            :disabled="saving || Boolean(workspace.recapCompletedAt)"
          >
        </label>
        <button
          class="button button--primary"
          type="submit"
          :disabled="saving"
        >
          保存备注与提醒
        </button>
      </form>

      <section class="workspace-notes">
        <h3>跟进记录</h3>
        <p
          v-if="!workspace.notes.length"
          class="muted-text"
        >
          暂无跟进记录。
        </p>
        <div
          v-for="note in workspace.notes"
          :key="note.id"
          class="workspace-note"
        >
          <template v-if="editingNoteId === note.id">
            <input
              v-model="editingNoteContent"
              maxlength="2000"
              :disabled="saving"
              aria-label="编辑跟进记录"
            >
            <div class="account-actions">
              <button
                class="button button--primary button--small"
                type="button"
                :disabled="saving || !editingNoteContent.trim()"
                @click="saveNote(note.id, note.version)"
              >
                保存
              </button>
              <button
                class="button button--ghost button--small"
                type="button"
                :disabled="saving"
                @click="cancelNoteEdit"
              >
                取消
              </button>
            </div>
          </template>
          <template v-else>
            <p>{{ note.content }}</p>
            <div class="account-actions">
              <button
                class="button button--secondary button--small"
                type="button"
                :disabled="saving"
                @click="beginNoteEdit(note.id, note.content)"
              >
                编辑
              </button>
              <button
                class="button button--ghost button--small"
                type="button"
                :disabled="saving"
                @click="removeNote(note.id, note.version)"
              >
                删除
              </button>
            </div>
          </template>
        </div>
        <form
          class="inline-compose"
          @submit.prevent="addNote"
        >
          <input
            v-model="form.note"
            maxlength="2000"
            placeholder="记录沟通、准备事项或下一步…"
            :disabled="saving"
          >
          <button
            class="button button--secondary"
            type="submit"
            :disabled="saving || !form.note.trim()"
          >
            添加记录
          </button>
        </form>
      </section>

      <section class="workspace-recap">
        <h3>求职复盘</h3>
        <p
          v-if="workspace.recapCompletedAt"
          class="notice notice--success"
        >
          已完成：{{ workspace.recapOutcome }}。平台状态仍为 {{ workspace.applicationStatus }}。
        </p>
        <form
          v-else-if="recapOptions.length"
          class="inline-compose"
          @submit.prevent="saveRecap"
        >
          <select
            v-model="form.outcome"
            :disabled="saving"
          >
            <option value="">
              选择复盘结论
            </option>
            <option
              v-for="option in recapOptions"
              :key="option.value"
              :value="option.value"
            >
              {{ option.label }}
            </option>
          </select>
          <button
            class="button button--primary"
            type="submit"
            :disabled="saving || !form.outcome"
          >
            完成复盘
          </button>
        </form>
        <p
          v-else
          class="muted-text"
        >
          投递到达 Offer、拒绝或撤回后可完成复盘。
        </p>
      </section>
    </template>
  </article>
</template>
