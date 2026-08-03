<script setup lang="ts">
import { computed } from 'vue'
import DOMPurify from 'dompurify'
import { marked } from 'marked'

const props = defineProps<{
  content: string
}>()

marked.setOptions({
  breaks: true,
  gfm: true,
})

const renderedContent = computed(() => {
  const html = marked.parse(props.content || '', { async: false })
  return DOMPurify.sanitize(html, {
    USE_PROFILES: { html: true },
  })
})
</script>

<template>
  <!-- eslint-disable vue/no-v-html -->
  <!-- Sanitized with DOMPurify before rendering. -->
  <div
    class="nana-markdown"
    v-html="renderedContent"
  />
  <!-- eslint-enable vue/no-v-html -->
</template>
