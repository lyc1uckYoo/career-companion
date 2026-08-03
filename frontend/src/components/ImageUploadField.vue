<script setup lang="ts">
import { onBeforeUnmount, ref } from 'vue'
import { getErrorMessage } from '../services/httpClient'
import { uploadImage } from '../modules/files/fileApi'

defineProps<{
  modelValue?: string | null
  disabled?: boolean
}>()

const emit = defineEmits<{
  'update:modelValue': [value: string]
}>()

const uploading = ref(false)
const errorMessage = ref('')
const controller = new AbortController()

async function selectImage(event: Event): Promise<void> {
  const input = event.currentTarget as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return

  errorMessage.value = ''
  if (!['image/png', 'image/jpeg', 'image/gif'].includes(file.type)) {
    errorMessage.value = '仅支持 PNG、JPEG 或 GIF 图片。'
    return
  }
  if (file.size > 5 * 1024 * 1024) {
    errorMessage.value = '图片不能超过 5 MB。'
    return
  }

  uploading.value = true
  try {
    const result = await uploadImage(file, controller.signal)
    emit('update:modelValue', result.url)
  } catch (error) {
    if (!controller.signal.aborted) {
      errorMessage.value = getErrorMessage(error)
    }
  } finally {
    uploading.value = false
  }
}

onBeforeUnmount(() => controller.abort())
</script>

<template>
  <div class="image-upload">
    <label
      class="button button--secondary image-upload__button"
      :class="{ 'image-upload__button--disabled': disabled || uploading }"
    >
      {{ uploading ? '上传中…' : '选择本地图片' }}
      <input
        class="image-upload__input"
        type="file"
        accept="image/png,image/jpeg,image/gif"
        :disabled="disabled || uploading"
        @change="selectImage"
      >
    </label>
    <small>PNG/JPEG/GIF，最大 5 MB、4096×4096。</small>
    <small
      v-if="errorMessage"
      class="image-upload__error"
      role="alert"
    >
      {{ errorMessage }}
    </small>
  </div>
</template>

<style scoped>
.image-upload {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 12px;
}

.image-upload__button {
  position: relative;
  cursor: pointer;
}

.image-upload__button--disabled {
  cursor: not-allowed;
  opacity: 0.6;
}

.image-upload__input {
  position: absolute;
  width: 1px;
  height: 1px;
  opacity: 0;
  pointer-events: none;
}

.image-upload small {
  color: #64748b;
}

.image-upload__error {
  width: 100%;
  color: #b42318 !important;
}
</style>
