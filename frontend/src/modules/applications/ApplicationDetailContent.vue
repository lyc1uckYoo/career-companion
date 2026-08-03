<script setup lang="ts">
import type { ApplicationDetail } from '../../types/application'
import {
  applicationActionLabels,
  applicationActorLabels,
  applicationStatusLabels,
} from '../../types/application'

defineProps<{
  detail: ApplicationDetail
}>()

const employmentLabels: Record<string, string> = {
  FULL_TIME: '全职',
  INTERNSHIP: '实习',
  PART_TIME: '兼职',
  PROJECT: '项目',
}

function monthRange(
  start: string,
  end: string | null,
  current: boolean,
): string {
  return `${start} — ${current ? '至今' : end ?? '未填写'}`
}

function formatTime(value: string | null): string {
  return value ? new Date(value).toLocaleString('zh-CN') : '—'
}

function employmentLabel(value: string): string {
  return employmentLabels[value] ?? value
}
</script>

<template>
  <div class="application-detail-stack">
    <section class="panel application-overview">
      <div>
        <span :class="['status-chip', `application-status--${detail.status.toLowerCase()}`]">
          {{ applicationStatusLabels[detail.status] }}
        </span>
        <h2>{{ detail.jobTitle }}</h2>
        <p>{{ detail.companyName }}</p>
      </div>
      <dl class="application-facts">
        <div>
          <dt>投递编号</dt>
          <dd>#{{ detail.id }}</dd>
        </div>
        <div>
          <dt>申请人</dt>
          <dd>{{ detail.resumeSnapshot.name }}</dd>
        </div>
        <div>
          <dt>提交时间</dt>
          <dd>{{ formatTime(detail.submittedAt) }}</dd>
        </div>
        <div>
          <dt>最近更新</dt>
          <dd>{{ formatTime(detail.updatedAt) }}</dd>
        </div>
      </dl>
    </section>

    <article class="resume-preview application-snapshot">
      <header class="preview-hero">
        <div>
          <div class="badge-row">
            <span class="badge badge--active">投递时简历</span>
            <span class="badge badge--default">已提交内容</span>
          </div>
          <h2>{{ detail.resumeSnapshot.name }}</h2>
          <p>
            {{ detail.resumeSnapshot.targetPosition || detail.resumeSnapshot.title }}
          </p>
          <div class="contact-line">
            <span>{{ detail.resumeSnapshot.phone }}</span>
            <span>{{ detail.resumeSnapshot.email }}</span>
          </div>
        </div>
        <div class="preview-score">
          <strong>{{ detail.resumeSnapshot.completeness }}</strong>
          <span>提交时完整度</span>
        </div>
      </header>

      <section
        v-if="detail.resumeSnapshot.description"
        class="preview-section"
      >
        <h3>个人摘要</h3>
        <p class="preserve-lines">
          {{ detail.resumeSnapshot.description }}
        </p>
      </section>

      <section class="preview-section">
        <h3>教育经历</h3>
        <p
          v-if="!detail.resumeSnapshot.education.length"
          class="inline-empty"
        >
          本次提交的简历中没有教育经历。
        </p>
        <article
          v-for="item in detail.resumeSnapshot.education"
          :key="item.id"
          class="timeline-item"
        >
          <div>
            <strong>{{ item.schoolName }}</strong>
            <span>
              {{ item.majorName }}<template v-if="item.degree"> · {{ item.degree }}</template>
            </span>
          </div>
          <time>{{ monthRange(item.startMonth, item.endMonth, item.current) }}</time>
          <p
            v-if="item.description"
            class="preserve-lines"
          >
            {{ item.description }}
          </p>
        </article>
      </section>

      <section class="preview-section">
        <h3>工作经历</h3>
        <p
          v-if="!detail.resumeSnapshot.experiences.length"
          class="inline-empty"
        >
          本次提交的简历中没有工作经历。
        </p>
        <article
          v-for="item in detail.resumeSnapshot.experiences"
          :key="item.id"
          class="timeline-item"
        >
          <div>
            <strong>{{ item.companyName }}</strong>
            <span>{{ item.position }} · {{ employmentLabel(item.employmentType) }}</span>
          </div>
          <time>{{ monthRange(item.startMonth, item.endMonth, item.current) }}</time>
          <p
            v-if="item.description"
            class="preserve-lines"
          >
            {{ item.description }}
          </p>
        </article>
      </section>

      <section class="preview-section">
        <h3>技能</h3>
        <p
          v-if="!detail.resumeSnapshot.skills.length"
          class="inline-empty"
        >
          本次提交的简历中没有技能。
        </p>
        <ul
          v-else
          class="skill-list"
        >
          <li
            v-for="item in detail.resumeSnapshot.skills"
            :key="item.id"
          >
            {{ item.name }}
          </li>
        </ul>
      </section>

      <footer class="preview-footer">
        <span>简历：{{ detail.resumeSnapshot.title }}</span>
        <span>模板：{{ detail.resumeSnapshot.templateCode }}</span>
        <span>简历内容已随本次投递保存</span>
        <span>生成：{{ formatTime(detail.resumeSnapshot.createdAt) }}</span>
      </footer>
    </article>

    <section class="panel job-timeline application-timeline">
      <div class="panel-heading">
        <h2>投递时间线</h2>
        <span>按时间查看申请进度</span>
      </div>
      <ol>
        <li
          v-for="event in detail.timeline"
          :key="event.id"
        >
          <span
            class="timeline-dot"
            aria-hidden="true"
          />
          <div>
            <strong>{{ applicationActionLabels[event.action] }}</strong>
            <p>
              {{ applicationActorLabels[event.actorType] }}
              · {{ applicationStatusLabels[event.afterStatus] }}
            </p>
            <p v-if="event.reason">
              理由：{{ event.reason }}
            </p>
            <small>{{ formatTime(event.occurredAt) }}</small>
          </div>
        </li>
      </ol>
    </section>
  </div>
</template>
