<script setup lang="ts">
import { onBeforeUnmount, ref } from 'vue'
import { useRouter } from 'vue-router'
import { getErrorMessage } from '../../services/httpClient'
import type { AnnouncementContentPayload } from '../../types/announcement'
import AdminAnnouncementEditor from './AdminAnnouncementEditor.vue'
import { createAdminAnnouncement } from './adminAnnouncementApi'

const router = useRouter()
const controller = new AbortController()
const submitting = ref(false)
const errorMessage = ref('')

async function create(payload: AnnouncementContentPayload): Promise<void> {
  if (submitting.value) return
  submitting.value = true
  errorMessage.value = ''
  try {
    const detail = await createAdminAnnouncement(
      payload,
      controller.signal,
    )
    await router.replace(`/admin/system-announcements/${detail.id}`)
  } catch (error) {
    if (!controller.signal.aborted) errorMessage.value = getErrorMessage(error)
  } finally {
    submitting.value = false
  }
}

onBeforeUnmount(() => controller.abort())
</script>

<template>
  <section
    class="page-section"
    aria-labelledby="announcement-create-title"
  >
    <div class="page-heading page-heading--actions">
      <div>
        <p class="eyebrow">
          Announcement draft
        </p>
        <h1 id="announcement-create-title">
          创建系统公告
        </h1>
        <p>先保存草稿；发布后内容和受众不可再编辑。</p>
      </div>
      <RouterLink
        class="button button--secondary"
        to="/admin/system-announcements"
      >
        返回公告列表
      </RouterLink>
    </div>
    <section class="panel announcement-editor-panel">
      <AdminAnnouncementEditor
        :submitting="submitting"
        submit-label="创建草稿"
        @submit="create"
        @cancel="router.push('/admin/system-announcements')"
      />
      <p
        v-if="errorMessage"
        class="notice notice--error"
        role="alert"
      >
        {{ errorMessage }}
      </p>
    </section>
  </section>
</template>
