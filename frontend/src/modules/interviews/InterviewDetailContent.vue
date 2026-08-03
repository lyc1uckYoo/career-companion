<script setup lang="ts">
import {
  interviewActionLabels,
  interviewActorLabels,
  interviewMethodLabels,
  interviewResponseLabels,
  interviewStatusLabels,
  type InterviewDetail,
} from '../../types/interview'
import { formatShanghaiTime, safeHttpUrl } from '../../utils/dateTime'

defineProps<{
  detail: InterviewDetail
  showApplicantContact?: boolean
}>()
</script>

<template>
  <div class="interview-detail-layout">
    <section class="panel">
      <div class="panel-heading">
        <div>
          <h2>{{ detail.jobTitle }}</h2>
          <p>{{ detail.companyName }} · 第 {{ detail.roundNo }} 轮</p>
        </div>
        <div class="badge-row">
          <span class="status-chip">
            {{ interviewStatusLabels[detail.status] }}
          </span>
          <span class="badge">
            {{ interviewResponseLabels[detail.applicantResponse] }}
          </span>
        </div>
      </div>
      <dl class="detail-grid">
        <div>
          <dt>开始时间</dt>
          <dd>{{ formatShanghaiTime(detail.scheduledStartAt) }}</dd>
        </div>
        <div>
          <dt>时长</dt>
          <dd>{{ detail.durationMinutes }} 分钟</dd>
        </div>
        <div>
          <dt>方式</dt>
          <dd>{{ interviewMethodLabels[detail.method] }}</dd>
        </div>
        <div>
          <dt>候选人回复</dt>
          <dd>{{ interviewResponseLabels[detail.applicantResponse] }}</dd>
        </div>
        <div class="detail-grid__wide">
          <dt>地点或会议信息</dt>
          <dd>
            <a
              v-if="safeHttpUrl(detail.locationDetails)"
              :href="safeHttpUrl(detail.locationDetails) ?? undefined"
              target="_blank"
              rel="noopener noreferrer"
            >
              {{ detail.locationDetails }}
            </a>
            <span v-else>{{ detail.locationDetails }}</span>
          </dd>
        </div>
        <div class="detail-grid__wide">
          <dt>企业备注</dt>
          <dd>{{ detail.enterpriseNote || '—' }}</dd>
        </div>
      </dl>
    </section>

    <section
      v-if="showApplicantContact"
      class="panel"
    >
      <div class="panel-heading">
        <div>
          <h2>候选人投递资料</h2>
          <p>展示候选人投递该职位时提交的联系方式和求职信息。</p>
        </div>
      </div>
      <dl class="detail-grid">
        <div>
          <dt>姓名</dt>
          <dd>{{ detail.applicantName }}</dd>
        </div>
        <div>
          <dt>目标职位</dt>
          <dd>{{ detail.targetPosition || '—' }}</dd>
        </div>
        <div>
          <dt>电话</dt>
          <dd>{{ detail.applicantPhone || '—' }}</dd>
        </div>
        <div>
          <dt>邮箱</dt>
          <dd>{{ detail.applicantEmail || '—' }}</dd>
        </div>
      </dl>
    </section>

    <section class="panel application-timeline">
      <div class="panel-heading">
        <div>
          <h2>面试时间线</h2>
          <p>按时间查看面试从创建到完成的全部变化。</p>
        </div>
        <span>{{ detail.timeline.length }} 条</span>
      </div>
      <div
        v-if="detail.timeline.length"
        class="timeline-list"
      >
        <article
          v-for="event in detail.timeline"
          :key="event.id"
          class="timeline-item"
        >
          <span
            class="timeline-dot"
            aria-hidden="true"
          />
          <strong>{{ interviewActionLabels[event.action] }}</strong>
          <span>
            {{ interviewActorLabels[event.actorType] }}
          </span>
          <time>{{ formatShanghaiTime(event.occurredAt) }}</time>
          <p>
            {{ interviewStatusLabels[event.afterStatus] }} /
            {{ interviewResponseLabels[event.afterResponse] }}
          </p>
          <p v-if="event.reason">
            理由：{{ event.reason }}
          </p>
        </article>
      </div>
      <p v-else>
        暂无事件记录。
      </p>
    </section>
  </div>
</template>
