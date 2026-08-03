<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { getHealth } from '../../services/healthService'
import type { HealthResponse } from '../../types/health'

type PageState = 'loading' | 'success' | 'error'

const state = ref<PageState>('loading')
const health = ref<HealthResponse | null>(null)
let requestSequence = 0
let activeController: AbortController | null = null

async function loadHealth(): Promise<void> {
  activeController?.abort()

  const controller = new AbortController()
  const sequence = ++requestSequence
  activeController = controller
  state.value = 'loading'
  health.value = null

  try {
    const response = await getHealth(controller.signal)
    if (sequence !== requestSequence || controller.signal.aborted) {
      return
    }

    health.value = response
    state.value = 'success'
  } catch {
    if (sequence !== requestSequence || controller.signal.aborted) {
      return
    }

    state.value = 'error'
  }
}

onMounted(loadHealth)

onBeforeUnmount(() => {
  requestSequence += 1
  activeController?.abort()
})
</script>

<template>
  <main class="status-page">
    <section
      class="status-card"
      aria-labelledby="page-title"
    >
      <p class="eyebrow">
        CareerCompanion Unified
      </p>
      <h1 id="page-title">
        研途伴侣
      </h1>
      <p class="intro">
        系统正在进行启动检查，请稍候。
      </p>

      <div
        class="status-panel"
        aria-live="polite"
      >
        <div
          v-if="state === 'loading'"
          class="state-content"
        >
          <span
            class="status-dot status-dot--loading"
            aria-hidden="true"
          />
          <div>
            <strong>正在连接服务</strong>
            <p>请稍候，系统正在确认各项功能是否可用。</p>
          </div>
        </div>

        <div
          v-else-if="state === 'success' && health"
          class="state-content"
        >
          <span
            class="status-dot status-dot--success"
            aria-hidden="true"
          />
          <div>
            <strong>系统运行正常</strong>
            <p>
              <span class="status-label">{{ health.status }}</span>
              {{ health.application }}
            </p>
          </div>
        </div>

        <div
          v-else
          class="state-content"
        >
          <span
            class="status-dot status-dot--error"
            aria-hidden="true"
          />
          <div>
            <strong>暂时无法连接服务</strong>
            <p>请稍后重新检查，或联系管理员确认系统状态。</p>
            <button
              type="button"
              class="retry-button"
              @click="loadHealth"
            >
              重新检查
            </button>
          </div>
        </div>
      </div>

      <footer>
        本页仅验证统一工程连接，不代表招聘业务或 NaNa 已完成。
      </footer>
    </section>
  </main>
</template>
