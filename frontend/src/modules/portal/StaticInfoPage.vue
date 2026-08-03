<script setup lang="ts">
defineProps<{ title: string; description: string }>()
</script>

<template>
  <section class="page-section">
    <div class="page-heading">
      <p class="eyebrow">
        Career Companion
      </p><h1>{{ title }}</h1>
    </div>
    <article class="panel static-copy">
      <p>{{ description }}</p><p>本页用于承接平台公开信息；具体服务以当前可用功能和实际数据为准。</p>
    </article>
  </section>
</template>
