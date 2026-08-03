<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { getErrorMessage } from '../../services/httpClient'
import type { HomeContent } from '../../types/portal'
import PublicJobCard from '../jobs/PublicJobCard.vue'
import {
  getHomeCompanies,
  getHomeJobs,
  getHomeStats,
  getPublicMajors,
  getPublicSchools,
  getSchoolBlessings,
  getTestimonials,
} from './portalApi'

const content = ref<HomeContent | null>(null)
const errorMessage = ref('')
const controller = new AbortController()

async function load(): Promise<void> {
  errorMessage.value = ''
  try {
    const [jobs, companies, stats, testimonials, schools, majors, blessings] = await Promise.all([
      getHomeJobs(controller.signal),
      getHomeCompanies(controller.signal),
      getHomeStats(controller.signal),
      getTestimonials(controller.signal),
      getPublicSchools(controller.signal),
      getPublicMajors(controller.signal),
      getSchoolBlessings(controller.signal),
    ])
    content.value = { jobs, companies, stats, testimonials, schools, majors, blessings }
  } catch (error) {
    if (!controller.signal.aborted) errorMessage.value = getErrorMessage(error)
  }
}

onMounted(load)
onBeforeUnmount(() => controller.abort())
</script>

<template>
  <section class="portal-home">
    <div class="portal-hero">
      <div>
        <p class="eyebrow">
          Career Companion
        </p>
        <h1>让简历走向真正的机会</h1>
        <p>发现经过审核的企业与职位，收藏目标岗位，并用你的在线简历完成投递。</p>
        <div class="portal-hero__actions">
          <RouterLink
            class="button button--primary"
            to="/jobs"
          >
            浏览职位
          </RouterLink>
          <RouterLink
            class="button button--secondary"
            to="/app/resumes"
          >
            管理简历
          </RouterLink>
        </div>
      </div>
    </div>

    <div
      v-if="errorMessage"
      class="panel state-panel"
    >
      <strong>首页数据加载失败</strong>
      <p>{{ errorMessage }}</p>
      <button
        class="button button--primary"
        type="button"
        @click="load"
      >
        重新加载
      </button>
    </div>
    <div
      v-else-if="!content"
      class="panel state-panel"
    >
      <span
        class="spinner"
        aria-hidden="true"
      />
      <strong>正在读取最新机会…</strong>
    </div>
    <template v-else>
      <section
        class="portal-stats"
        aria-label="平台数据"
      >
        <div><strong>{{ content.stats.jobCount }}</strong><span>在招职位</span></div>
        <div><strong>{{ content.stats.companyCount }}</strong><span>认证企业</span></div>
        <div><strong>{{ content.stats.applicantCount }}</strong><span>求职用户</span></div>
        <div><strong>{{ content.stats.successCaseCount }}</strong><span>成功案例</span></div>
      </section>

      <section class="page-section portal-content-section">
        <div class="page-heading page-heading--actions">
          <div class="portal-section-heading">
            <span
              class="portal-section-heading__icon"
              aria-hidden="true"
            >🔥</span>
            <div>
              <p class="eyebrow">
                Featured jobs
              </p>
              <h2>热门职位</h2>
              <p>精选真实在招岗位，找到与你经历匹配的机会。</p>
            </div>
          </div>
          <RouterLink
            class="button button--secondary"
            to="/jobs"
          >
            查看全部
          </RouterLink>
        </div>
        <div
          v-if="content.jobs.length"
          class="public-job-grid"
        >
          <PublicJobCard
            v-for="job in content.jobs"
            :key="job.jobId"
            :job="job"
          />
        </div>
        <div
          v-else
          class="panel empty-panel"
        >
          <h2>暂无公开职位</h2>
        </div>
      </section>

      <section class="page-section public-data-section">
        <div class="page-heading portal-section-heading">
          <span
            class="portal-section-heading__icon portal-section-heading__icon--violet"
            aria-hidden="true"
          >🎓</span>
          <div>
            <p class="eyebrow">
              Campus data
            </p>
            <h2>院校与专业参考</h2>
            <p>公共数据可直接用于完善简历教育经历与求职资料。</p>
          </div>
        </div>
        <div class="public-data-grid">
          <article class="panel public-data-card">
            <div class="public-data-card__heading">
              <span
                class="public-data-card__icon"
                aria-hidden="true"
              >校</span>
              <div>
                <h3>院校</h3>
                <p>常用高校信息</p>
              </div>
            </div>
            <ul
              v-if="content.schools.length"
              class="school-list"
            >
              <li
                v-for="school in content.schools.slice(0, 6)"
                :key="school.id"
              >
                <span
                  class="school-list__mark"
                  aria-hidden="true"
                >{{ school.name.slice(0, 1) }}</span>
                <span class="school-list__content">
                  <strong>{{ school.name }}</strong>
                  <small>{{ school.type }} · {{ school.location }}</small>
                </span>
              </li>
            </ul>
            <p
              v-if="content.schools.length > 6"
              class="public-data-card__more"
            >
              已收录 {{ content.schools.length }} 所院校，可在填写简历时继续检索
            </p>
            <p v-if="!content.schools.length">
              暂无院校数据
            </p>
          </article>
          <article class="panel public-data-card public-data-card--major">
            <div class="public-data-card__heading">
              <span
                class="public-data-card__icon public-data-card__icon--violet"
                aria-hidden="true"
              >专</span>
              <div>
                <h3>专业</h3>
                <p>按学科快速选择</p>
              </div>
            </div>
            <div
              v-if="content.majors.length"
              class="major-groups"
            >
              <div
                v-for="group in content.majors.slice(0, 4)"
                :key="group.label"
                class="major-group"
              >
                <strong>{{ group.label }}</strong>
                <div class="major-group__options">
                  <span
                    v-for="major in group.options.slice(0, 6)"
                    :key="major.id"
                  >
                    {{ major.name }}
                  </span>
                </div>
              </div>
            </div>
            <p
              v-if="content.majors.length > 4"
              class="public-data-card__more"
            >
              更多专业可在简历编辑时按分类选择
            </p>
            <p v-if="!content.majors.length">
              暂无专业数据
            </p>
          </article>
          <article class="panel public-data-card public-data-card--blessing">
            <div class="public-data-card__heading">
              <span
                class="public-data-card__icon public-data-card__icon--orange"
                aria-hidden="true"
              >寄</span>
              <div>
                <h3>毕业寄语</h3>
                <p>写给正在出发的你</p>
              </div>
            </div>
            <blockquote
              v-if="content.blessings.length"
              class="blessing-quote"
            >
              <span aria-hidden="true">“</span>
              {{ content.blessings[0] }}
            </blockquote>
            <p v-else>
              暂无毕业寄语
            </p>
          </article>
        </div>
      </section>

      <section class="page-section portal-content-section">
        <div class="page-heading page-heading--actions">
          <div class="portal-section-heading">
            <span
              class="portal-section-heading__icon portal-section-heading__icon--teal"
              aria-hidden="true"
            >企</span>
            <div>
              <p class="eyebrow">
                Verified companies
              </p>
              <h2>优质企业</h2>
              <p>与经过平台审核的企业建立联系。</p>
            </div>
          </div>
          <RouterLink
            class="button button--secondary"
            to="/companies"
          >
            企业大厅
          </RouterLink>
        </div>
        <div class="company-grid">
          <RouterLink
            v-for="company in content.companies"
            :key="company.id"
            class="panel company-card"
            :to="`/companies/${company.id}`"
          >
            <div class="company-card__header">
              <img
                v-if="company.logoUrl"
                :src="company.logoUrl"
                :alt="`${company.name} Logo`"
                class="company-card__logo"
              >
              <span
                v-else
                class="company-card__logo company-card__logo--fallback"
                aria-hidden="true"
              >
                {{ company.name.slice(0, 1) }}
              </span>
              <div class="company-card__title">
                <h3>{{ company.name }}</h3>
                <p>{{ company.industry || '行业未填写' }}</p>
              </div>
            </div>
            <div class="company-card__facts">
              <span>📍 {{ company.city || '城市未填写' }}</span>
              <span>💼 {{ company.openJobCount }} 个在招职位</span>
            </div>
            <p class="company-card__description">
              {{ company.description || '企业正在完善介绍，可进入详情查看公开职位。' }}
            </p>
            <span class="company-card__link">查看企业详情 <b aria-hidden="true">→</b></span>
          </RouterLink>
        </div>
      </section>
    </template>
  </section>
</template>
