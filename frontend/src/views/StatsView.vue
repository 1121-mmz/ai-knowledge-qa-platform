<script setup>
import { computed, onMounted, ref } from 'vue'
import {
  Activity,
  AlertTriangle,
  BarChart3,
  CheckCircle2,
  Clock3,
  FileText,
  MessageSquareText,
  RefreshCw,
  Sparkles
} from '@lucide/vue'
import { api } from '../api/client'
import { pushToast } from '../composables/useToast'
import { formatNumber, formatPercent, relativeTime } from '../utils/format'
import MetricCard from '../components/MetricCard.vue'
import PageHeader from '../components/PageHeader.vue'
import EmptyState from '../components/EmptyState.vue'

const loading = ref(true)
const overview = ref(null)
const daily = ref([])
const statusCounts = ref({})
const transfers = ref([])

const metrics = computed(() => {
  if (!overview.value) return []
  return [
    {
      label: '知识文档',
      value: formatNumber(overview.value.documentCount),
      hint: `${formatNumber(overview.value.publishedDocumentCount)} 篇已发布`,
      icon: FileText
    },
    {
      label: '今日提问',
      value: formatNumber(overview.value.asksToday),
      hint: `累计 ${formatNumber(overview.value.messageCount)} 条消息`,
      icon: MessageSquareText
    },
    {
      label: '命中率',
      value: formatPercent(overview.value.hitRate),
      hint: '按今日提问与拒答计算',
      icon: Sparkles
    },
    {
      label: '拒答次数',
      value: formatNumber(overview.value.refusalsToday),
      hint: `拒答率 ${formatPercent(overview.value.refusalRate)}`,
      icon: AlertTriangle,
      tone: 'amber'
    }
  ]
})

const maxDaily = computed(() =>
  Math.max(1, ...daily.value.map((day) => Number(day.askCount || 0)))
)

const statusRows = computed(() =>
  Object.entries(statusCounts.value || {}).map(([label, value]) => ({
    label,
    value: Number(value || 0)
  }))
)

const totalStatus = computed(() =>
  statusRows.value.reduce((total, item) => total + item.value, 0)
)

function dailyValue(row, camel, snake) {
  return Number(row[camel] ?? row[snake] ?? 0)
}

function barWidth(value) {
  return `${Math.max(4, (Number(value) / maxDaily.value) * 100)}%`
}

async function loadStats() {
  loading.value = true
  try {
    const [overviewResult, dailyResult, statusResult, transferResult] = await Promise.all([
      api.statsOverview(),
      api.dailyAsks(7),
      api.documentStatus(),
      api.manualTransfers(1, 8)
    ])
    overview.value = overviewResult
    daily.value = (dailyResult || []).map((day) => ({
      date: day.day || day.DAY || '',
      askCount: dailyValue(day, 'askCount', 'ask_count'),
      refusalCount: dailyValue(day, 'refusalCount', 'refusal_count')
    }))
    statusCounts.value = statusResult || {}
    transfers.value = transferResult?.records || []
  } catch (error) {
    pushToast(error.message, 'error')
  } finally {
    loading.value = false
  }
}

onMounted(loadStats)
</script>

<template>
  <div class="stats-page">
    <PageHeader
      eyebrow="Knowledge operations"
      title="运营统计"
      description="查看问答命中、拒答与文档发布状态。指标来自 MySQL 聚合查询和操作日志。"
    >
      <template #actions>
        <button class="btn btn--secondary" type="button" :disabled="loading" @click="loadStats">
          <RefreshCw :size="15" />
          刷新指标
        </button>
      </template>
    </PageHeader>

    <div v-if="loading" class="surface stats-loading">
      <div class="loading-line"></div>
      <span class="muted">正在聚合统计数据</span>
    </div>

    <template v-else>
      <section class="metric-grid" aria-label="核心指标">
        <MetricCard
          v-for="metric in metrics"
          :key="metric.label"
          :label="metric.label"
          :value="metric.value"
          :hint="metric.hint"
          :tone="metric.tone"
        >
          <template #icon>
            <component :is="metric.icon" :size="18" />
          </template>
        </MetricCard>
      </section>

      <section class="stats-grid">
        <article class="surface daily-chart">
          <div class="section-head">
            <div>
              <h2>最近 7 天提问趋势</h2>
              <p>实线为提问量，暖色标记当次拒答</p>
            </div>
            <span class="mono muted">ASK / REFUSAL</span>
          </div>

          <div v-if="daily.length" class="bar-chart">
            <div v-for="day in daily" :key="day.date" class="bar-row">
              <span class="bar-row__date">{{ String(day.date).slice(5) }}</span>
              <div class="bar-row__track">
                <span class="bar-row__fill" :style="{ width: barWidth(day.askCount) }"></span>
                <span
                  class="bar-row__refusal"
                  :style="{ width: barWidth(day.refusalCount) }"
                ></span>
              </div>
              <span class="bar-row__values mono">{{ day.askCount }} / {{ day.refusalCount }}</span>
            </div>
          </div>
          <EmptyState v-else title="暂无趋势数据" description="今天产生提问后，这里会显示每日统计。" />
        </article>

        <article class="surface quality-panel">
          <div class="section-head">
            <div>
              <h2>今日回答质量</h2>
              <p>知识库检索命中与拒答比例</p>
            </div>
            <Activity :size="18" aria-hidden="true" />
          </div>
          <div class="quality-score">
            <strong>{{ formatPercent(overview?.hitRate) }}</strong>
            <span>命中率</span>
          </div>
          <div class="quality-bars">
            <div>
              <span><CheckCircle2 :size="14" /> 有依据回答</span>
              <strong>{{ formatPercent(overview?.hitRate) }}</strong>
              <i :style="{ width: formatPercent(overview?.hitRate) }"></i>
            </div>
            <div class="quality-bars__warning">
              <span><AlertTriangle :size="14" /> 拒答并转人工</span>
              <strong>{{ formatPercent(overview?.refusalRate) }}</strong>
              <i :style="{ width: formatPercent(overview?.refusalRate) }"></i>
            </div>
          </div>
          <dl class="quality-facts">
            <div><dt>今日提问</dt><dd>{{ formatNumber(overview?.asksToday) }}</dd></div>
            <div><dt>今日拒答</dt><dd>{{ formatNumber(overview?.refusalsToday) }}</dd></div>
            <div><dt>活跃会话</dt><dd>{{ formatNumber(overview?.sessionCount) }}</dd></div>
          </dl>
        </article>
      </section>

      <section class="stats-grid stats-grid--lower">
        <article class="surface status-panel">
          <div class="section-head">
            <div>
              <h2>文档状态分布</h2>
              <p>当前知识库中的文档处理阶段</p>
            </div>
            <span class="mono muted">{{ totalStatus }} docs</span>
          </div>
          <div class="status-bar" aria-hidden="true">
            <span
              v-for="(item, index) in statusRows"
              :key="item.label"
              :class="`status-segment status-segment--${index % 5}`"
              :style="{ width: totalStatus ? `${(item.value / totalStatus) * 100}%` : '0%' }"
            ></span>
          </div>
          <ul class="status-list">
            <li v-for="(item, index) in statusRows" :key="item.label">
              <span><i :class="`status-dot status-dot--${index % 5}`"></i>{{ item.label }}</span>
              <strong class="mono">{{ item.value }}</strong>
            </li>
          </ul>
        </article>

        <article class="surface transfer-panel">
          <div class="section-head">
            <div>
              <h2>待人工处理</h2>
              <p>无依据问题自动生成的转人工记录</p>
            </div>
            <Clock3 :size="18" aria-hidden="true" />
          </div>
          <div v-if="transfers.length" class="transfer-list">
            <div v-for="item in transfers" :key="item.logId" class="transfer-item">
              <span class="transfer-item__icon" aria-hidden="true"><AlertTriangle :size="15" /></span>
              <div>
                <strong>会话 #{{ item.targetId }}</strong>
                <p>{{ item.detail || '等待人工补充知识内容' }}</p>
              </div>
              <time>{{ relativeTime(item.createdAt) }}</time>
            </div>
          </div>
          <EmptyState
            v-else
            title="暂无待人工记录"
            description="系统拒答时会自动生成一条可追踪的转人工记录。"
          />
        </article>
      </section>
    </template>
  </div>
</template>

<style scoped>
.stats-loading {
  display: flex;
  min-height: 220px;
  flex-direction: column;
  justify-content: center;
  gap: 12px;
  padding: 24px;
}

.metric-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.stats-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(320px, 0.65fr);
  gap: 16px;
  margin-top: 16px;
}

.stats-grid > * {
  min-width: 0;
}

.stats-grid--lower {
  grid-template-columns: minmax(320px, 0.7fr) minmax(0, 1.3fr);
}

.daily-chart,
.quality-panel,
.status-panel,
.transfer-panel {
  min-width: 0;
  padding: 20px;
}

.bar-chart {
  display: flex;
  flex-direction: column;
  gap: 11px;
  margin-top: 8px;
}

.bar-row {
  display: grid;
  grid-template-columns: 42px minmax(0, 1fr) 72px;
  align-items: center;
  gap: 10px;
}

.bar-row__date,
.bar-row__values {
  color: var(--muted);
  font-size: 9px;
}

.bar-row__values {
  text-align: right;
}

.bar-row__track {
  position: relative;
  height: 12px;
  overflow: hidden;
  border-radius: 3px;
  background: #20201f;
}

.bar-row__fill,
.bar-row__refusal {
  position: absolute;
  top: 0;
  left: 0;
  height: 100%;
}

.bar-row__fill {
  background: var(--sage);
}

.bar-row__refusal {
  top: 3px;
  height: 6px;
  background: var(--amber);
  opacity: 0.8;
}

.quality-score {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin-top: 4px;
}

.quality-score strong {
  color: var(--sage-bright);
  font-family: var(--font-display);
  font-size: 46px;
  font-weight: 500;
  line-height: 1;
}

.quality-score span {
  color: var(--muted);
  font-size: 10px;
}

.quality-bars {
  display: flex;
  flex-direction: column;
  gap: 14px;
  margin-top: 22px;
}

.quality-bars > div {
  position: relative;
  display: grid;
  grid-template-columns: 1fr auto;
  gap: 7px;
  padding-bottom: 13px;
}

.quality-bars span {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: var(--muted-strong);
  font-size: 10px;
}

.quality-bars strong {
  color: var(--muted-strong);
  font-family: var(--font-mono);
  font-size: 9px;
  font-weight: 400;
}

.quality-bars i {
  position: absolute;
  bottom: 0;
  left: 0;
  height: 3px;
  min-width: 3px;
  border-radius: 3px;
  background: var(--sage);
}

.quality-bars__warning i {
  background: var(--amber);
}

.quality-facts {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 1px;
  margin: 18px 0 0;
  padding: 0;
  background: var(--line);
}

.quality-facts div {
  background: var(--surface);
  padding: 10px;
}

.quality-facts dt {
  color: var(--muted);
  font-size: 9px;
}

.quality-facts dd {
  margin: 4px 0 0;
  font-family: var(--font-mono);
  font-size: 12px;
}

.status-bar {
  display: flex;
  height: 10px;
  overflow: hidden;
  border-radius: 3px;
  background: #20201f;
}

.status-segment {
  min-width: 2px;
}

.status-segment--0,
.status-dot--0 {
  background: var(--muted);
}

.status-segment--1,
.status-dot--1 {
  background: var(--sage);
}

.status-segment--2,
.status-dot--2 {
  background: var(--info);
}

.status-segment--3,
.status-dot--3 {
  background: var(--amber);
}

.status-segment--4,
.status-dot--4 {
  background: var(--danger);
}

.status-list {
  display: flex;
  flex-direction: column;
  gap: 0;
  margin: 16px 0 0;
  padding: 0;
  list-style: none;
}

.status-list li {
  display: flex;
  min-height: 34px;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  border-top: 1px solid var(--line);
  color: var(--muted-strong);
  font-size: 10px;
}

.status-list li > span {
  display: flex;
  align-items: center;
  gap: 6px;
}

.status-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
}

.status-list strong {
  color: var(--muted);
  font-size: 9px;
  font-weight: 400;
}

.transfer-list {
  display: flex;
  flex-direction: column;
}

.transfer-item {
  display: flex;
  min-height: 58px;
  align-items: flex-start;
  gap: 9px;
  border-top: 1px solid var(--line);
  padding: 10px 0;
}

.transfer-item:first-child {
  border-top: 0;
}

.transfer-item__icon {
  display: grid;
  width: 28px;
  height: 28px;
  flex: 0 0 28px;
  place-items: center;
  border-radius: var(--radius-sm);
  background: var(--amber-soft);
  color: var(--amber);
}

.transfer-item > div {
  min-width: 0;
  flex: 1;
}

.transfer-item strong {
  font-size: 10px;
  font-weight: 500;
}

.transfer-item p {
  margin-top: 2px;
  overflow: hidden;
  color: var(--muted);
  font-size: 9px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.transfer-item time {
  color: var(--muted);
  font-size: 9px;
  white-space: nowrap;
}

@media (max-width: 1100px) {
  .metric-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .stats-grid,
  .stats-grid--lower {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .daily-chart,
  .quality-panel,
  .status-panel,
  .transfer-panel {
    padding: 16px;
  }

  .bar-row {
    grid-template-columns: 34px minmax(0, 1fr) 58px;
  }

  .quality-facts {
    grid-template-columns: 1fr;
  }
}
</style>
