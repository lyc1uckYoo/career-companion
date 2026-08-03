<script setup lang="ts">
import { nextTick, ref, watch } from 'vue'
import { RouterView, useRoute } from 'vue-router'
import NanaAssistant from '../components/NanaAssistant.vue'

const route = useRoute()
const pageStage = ref<HTMLElement | null>(null)

watch(
  () => route.fullPath,
  async () => {
    await nextTick()
    pageStage.value?.scrollTo({ top: 0 })
  },
)
</script>

<template>
  <div class="app-frame">
    <div
      ref="pageStage"
      class="app-page-stage"
    >
      <RouterView />
    </div>
    <NanaAssistant />
  </div>
</template>
