<script setup lang="ts">
import { onBeforeUnmount, onMounted } from 'vue'

defineProps<{
  title: string
  description?: string
}>()

const emit = defineEmits<{
  close: []
}>()

function handleKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape') emit('close')
}

onMounted(() => window.addEventListener('keydown', handleKeydown))
onBeforeUnmount(() => window.removeEventListener('keydown', handleKeydown))
</script>

<template>
  <div
    class="side-drawer-backdrop"
    @click.self="emit('close')"
  >
    <aside
      class="side-drawer"
      role="dialog"
      aria-modal="true"
      :aria-label="title"
    >
      <header class="side-drawer__header">
        <div>
          <p class="eyebrow">
            Detail
          </p>
          <h2>{{ title }}</h2>
          <p v-if="description">
            {{ description }}
          </p>
        </div>
        <button
          class="side-drawer__close"
          type="button"
          aria-label="关闭"
          @click="emit('close')"
        >
          ×
        </button>
      </header>
      <div class="side-drawer__body">
        <slot />
      </div>
      <footer
        v-if="$slots.footer"
        class="side-drawer__footer"
      >
        <slot name="footer" />
      </footer>
    </aside>
  </div>
</template>
