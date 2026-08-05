<template>
  <div class="page agent-page">
    <PageHeader
      title="AI 决策助手"
      description="DeepSeek 负责理解与解释，LangGraph 编排流程，Java 受控工具提供唯一业务事实，Qdrant 提供规则依据"
    >
      <el-tag :type="serviceTagType" effect="dark">{{ serviceLabel }}</el-tag>
      <el-tag v-if="health.llmProvider" type="success" effect="plain">{{ health.llmProvider.toUpperCase() }}</el-tag>
      <el-button @click="openLatestAudit" :disabled="!latestTaskId">
        <el-icon><Document /></el-icon>
        最近任务审计
      </el-button>
    </PageHeader>

    <el-alert
      v-if="serviceError"
      :title="serviceError"
      type="error"
      show-icon
      :closable="false"
      class="service-alert"
    />

    <div class="agent-workspace">
      <aside class="conversation-panel">
        <el-button type="primary" class="new-conversation" @click="newConversation">
          <el-icon><Plus /></el-icon>
          新建对话
        </el-button>

        <div class="panel-label">快捷任务</div>
        <button
          v-for="prompt in quickPrompts"
          :key="prompt.title"
          :class="['quick-prompt', { disabled: prompt.write && !auth.isOperator }]"
          :disabled="prompt.write && !auth.isOperator"
          @click="usePrompt(prompt)"
        >
          <el-icon><component :is="prompt.icon" /></el-icon>
          <span><b>{{ prompt.title }}</b><small>{{ prompt.description }}</small></span>
        </button>

        <div class="panel-label history-label">
          <span>最近对话</span>
          <el-button link @click="clearHistory" :disabled="!conversations.length">清空</el-button>
        </div>
        <div class="conversation-list">
          <button
            v-for="conversation in conversations"
            :key="conversation.threadId"
            :class="['conversation-item', { active: conversation.threadId === activeThreadId }]"
            @click="selectConversation(conversation.threadId)"
          >
            <span class="conversation-icon"><ChatDotRound /></span>
            <span class="conversation-copy">
              <b>{{ conversation.title }}</b>
              <small>{{ formatConversationTime(conversation.updatedAt) }}</small>
            </span>
            <el-button
              link
              class="remove-conversation"
              @click.stop="removeConversation(conversation.threadId)"
            >
              <el-icon><Delete /></el-icon>
            </el-button>
          </button>
          <el-empty v-if="!conversations.length" :image-size="56" description="暂无历史对话" />
        </div>
      </aside>

      <section class="chat-panel">
        <div class="context-toolbar">
          <div class="context-title">
            <b>{{ activeConversation?.title || '新对话' }}</b>
            <span>结构化上下文可选；自然语言中写出门店和商品名称也可以</span>
          </div>
          <div class="context-controls">
            <el-select v-model="context.storeId" filterable clearable placeholder="门店（可选）">
              <el-option
                v-for="store in stores"
                :key="store.id"
                :label="`${store.storeName}（${store.storeCode}）`"
                :value="store.id"
              />
            </el-select>
            <el-select v-model="context.productId" filterable clearable placeholder="商品（可选）">
              <el-option
                v-for="product in products"
                :key="product.id"
                :label="`${product.productName}（${product.productCode}）`"
                :value="product.id"
              />
            </el-select>
            <el-select v-model="context.horizonDays" class="days-select">
              <el-option label="未来7天" :value="7" />
              <el-option label="未来14天" :value="14" />
              <el-option label="未来30天" :value="30" />
            </el-select>
          </div>
        </div>

        <div ref="messageViewport" class="message-viewport">
          <div v-if="!activeMessages.length" class="welcome">
            <div class="welcome-mark"><MagicStick /></div>
            <h2>让 Agent 基于真实业务数据做分析</h2>
            <p>它会自动识别意图、匹配门店与商品、调用 Java 受控工具、检索规则，并给出可追溯的中文解释。</p>
            <div class="welcome-examples">
              <button v-for="prompt in quickPrompts" :key="prompt.example" @click="usePrompt(prompt)">
                {{ prompt.example }}
              </button>
            </div>
          </div>

          <article
            v-for="message in activeMessages"
            :key="message.id"
            :class="['message-row', message.role]"
          >
            <div class="avatar">
              <el-avatar v-if="message.role === 'user'" :size="36">{{ auth.user?.realName?.slice(0, 1) || '我' }}</el-avatar>
              <div v-else class="agent-avatar">AI</div>
            </div>

            <div class="message-content">
              <div class="message-meta">
                <b>{{ message.role === 'user' ? (auth.user?.realName || '我') : 'RetailMind Agent' }}</b>
                <span>{{ formatTime(message.createdAt) }}</span>
                <el-tag
                  v-if="message.role === 'assistant' && message.status"
                  :type="statusType(message.status)"
                  size="small"
                  effect="light"
                >{{ statusLabel(message.status) }}</el-tag>
              </div>

              <div v-if="message.role === 'user'" class="user-bubble">{{ message.content }}</div>

              <div v-else class="assistant-card">
                <div v-if="message.status === 'RUNNING' && !message.content" class="running-state">
                  <el-icon class="is-loading"><Loading /></el-icon>
                  <div><b>{{ currentEventText(message) }}</b><span>正在调用受控工具并整理依据，请稍候</span></div>
                </div>

                <MarkdownRenderer v-if="message.content" :content="message.content" />

                <el-alert
                  v-if="message.missingParameters?.length"
                  :title="`还需要补充：${message.missingParameters.map(parameterLabel).join('、')}`"
                  type="warning"
                  show-icon
                  :closable="false"
                  class="message-alert"
                />

                <div v-if="message.confirmation" :class="['confirmation-card', (message.confirmation.status || 'PENDING').toLowerCase()]">
                  <div class="confirmation-copy">
                    <span class="confirmation-icon"><WarningFilled /></span>
                    <div>
                      <b>{{ confirmationTitle(message.confirmation.status) }}</b>
                      <p>{{ message.confirmation.summary }}</p>
                      <small>写操作只能创建 DRAFT 草稿，仍需运营提交和采购审批。</small>
                    </div>
                  </div>
                  <div v-if="message.confirmation.status === 'PENDING' && auth.isOperator" class="confirmation-actions">
                    <el-button
                      type="success"
                      :loading="message.resuming"
                      @click="resumeConversation(message, true)"
                    >确认创建草稿</el-button>
                    <el-button
                      :loading="message.resuming"
                      @click="resumeConversation(message, false)"
                    >拒绝</el-button>
                  </div>
                  <el-tag v-else :type="confirmationTagType(message.confirmation.status)" effect="dark">
                    {{ confirmationStatusLabel(message.confirmation.status) }}
                  </el-tag>
                </div>

                <el-collapse v-if="message.events?.length || message.citations?.length" class="evidence-collapse">
                  <el-collapse-item v-if="message.events?.length" name="events">
                    <template #title>
                      <span class="collapse-title"><Operation />真实执行过程（{{ message.events.length }} 步）</span>
                    </template>
                    <el-timeline class="event-timeline">
                      <el-timeline-item
                        v-for="(event, index) in message.events"
                        :key="`${event.node}-${index}`"
                        :type="event.node === 'error' ? 'danger' : event.node === 'confirm_write' ? 'success' : 'primary'"
                        :hollow="index !== message.events.length - 1"
                      >
                        <div class="event-row">
                          <b>{{ nodeLabel(event.node) }}</b>
                          <span>{{ event.message }}</span>
                        </div>
                      </el-timeline-item>
                    </el-timeline>
                  </el-collapse-item>

                  <el-collapse-item v-if="message.citations?.length" name="citations">
                    <template #title>
                      <span class="collapse-title"><Collection />规则依据（{{ message.citations.length }} 条）</span>
                    </template>
                    <div class="citation-list">
                      <div v-for="citation in message.citations" :key="`${citation.source}-${citation.section}`" class="citation-card">
                        <div><b>{{ citation.title }}</b><span>{{ citation.section }}</span></div>
                        <p>{{ citation.excerpt }}</p>
                        <small>{{ citation.source }} · 相似度 {{ formatScore(citation.score) }}</small>
                      </div>
                    </div>
                  </el-collapse-item>
                </el-collapse>

                <div class="message-actions">
                  <el-button v-if="message.taskId" link @click="openAudit(message.taskId)">
                    <el-icon><View /></el-icon>
                    查看 Java 任务审计
                  </el-button>
                  <el-button v-if="extractPlanNo(message.content)" link @click="$router.push('/replenishment-plans')">
                    <el-icon><DocumentChecked /></el-icon>
                    查看补货计划
                  </el-button>
                </div>
              </div>
            </div>
          </article>
        </div>

        <div class="composer">
          <div class="composer-mode">
            <el-switch
              v-model="autoPrepareWrite"
              :disabled="!auth.isOperator"
              active-text="允许准备补货草稿"
              inactive-text="只读分析"
            />
            <span v-if="!auth.isOperator" class="role-warning">
              当前采购管理员仅支持只读分析；创建补货草稿需切换运营人员账号。
            </span>
            <span v-else-if="autoPrepareWrite">Agent 只会准备人工确认，不会直接写入。</span>
            <span v-else>本次不会创建任何草稿或修改业务数据。</span>
          </div>
          <div class="composer-input">
            <el-input
              v-model="inputMessage"
              type="textarea"
              :rows="3"
              maxlength="2000"
              show-word-limit
              resize="none"
              placeholder="例如：分析杭州滨江店薯片番茄味70g未来7天库存风险，并准备补货草稿"
              @keydown.ctrl.enter.prevent="sendMessage"
            />
            <el-button type="primary" class="send-button" :loading="sending" @click="sendMessage">
              <el-icon v-if="!sending"><Promotion /></el-icon>
              {{ sending ? '执行中' : '发送' }}
            </el-button>
          </div>
          <div class="composer-tip">Ctrl + Enter 发送 · 回答中的库存、销量、风险和数量均来自 Java 工具</div>
        </div>
      </section>
    </div>

    <el-drawer v-model="auditVisible" title="Java Agent 任务审计" size="720px">
      <template v-if="auditDetail">
        <div class="audit-head">
          <div><b>{{ auditDetail.task?.question }}</b><span>{{ auditDetail.task?.taskNo }}</span></div>
          <StatusTag :value="auditDetail.task?.status" :label="auditDetail.task?.statusName" />
        </div>
        <el-tabs v-model="auditTab">
          <el-tab-pane label="编排步骤" name="steps">
            <el-timeline>
              <el-timeline-item
                v-for="step in auditDetail.steps || []"
                :key="step.id"
                :timestamp="formatDateTime(step.createdAt)"
                :type="step.status === 'FAILED' ? 'danger' : 'success'"
              >
                <div class="audit-step">
                  <b>{{ step.nodeName }}</b><span>{{ step.stepType }} · {{ step.status }}</span>
                  <el-collapse v-if="step.requestJson || step.responseJson">
                    <el-collapse-item title="请求与响应">
                      <JsonViewer :value="step.requestJson" />
                      <JsonViewer :value="step.responseJson" />
                    </el-collapse-item>
                  </el-collapse>
                </div>
              </el-timeline-item>
            </el-timeline>
          </el-tab-pane>
          <el-tab-pane label="工具审计" name="tools">
            <el-table :data="auditDetail.toolCalls || []">
              <el-table-column prop="toolName" label="工具" min-width="190" />
              <el-table-column prop="toolCategory" label="类型" width="90" />
              <el-table-column prop="status" label="状态" width="110" />
              <el-table-column prop="durationMs" label="耗时(ms)" width="100" />
              <el-table-column label="JSON" width="80">
                <template #default="{ row }"><el-button link @click="inspect = row">查看</el-button></template>
              </el-table-column>
            </el-table>
          </el-tab-pane>
          <el-tab-pane label="人工确认" name="confirmations">
            <div v-for="item in auditDetail.confirmations || []" :key="item.id" class="audit-confirmation">
              <b>{{ item.summary }}</b><span>{{ item.toolName }} · {{ item.status }}</span>
            </div>
            <el-empty v-if="!auditDetail.confirmations?.length" description="本任务没有写操作确认" />
          </el-tab-pane>
        </el-tabs>
      </template>
      <el-skeleton v-else :rows="8" animated />
    </el-drawer>

    <el-drawer v-model="inspectVisible" title="审计 JSON" size="620px">
      <JsonViewer :value="inspect" />
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, onUnmounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import JsonViewer from '@/components/JsonViewer.vue'
import MarkdownRenderer from '@/components/MarkdownRenderer.vue'
import { agentApi, basicApi } from '@/api'
import { pythonAgentApi } from '@/api/pythonAgent'
import { postAgentSse } from '@/utils/agentSse'
import { useAuthStore } from '@/stores/auth'
import { formatDateTime, uniqueKey } from '@/utils/format'

const auth = useAuthStore()
const HISTORY_KEY = 'retailmind_python_agent_conversations_v1'
const MAX_CONVERSATIONS = 12
const MAX_MESSAGES = 40

const conversations = ref(loadHistory())
const activeThreadId = ref(conversations.value[0]?.threadId || '')
const inputMessage = ref('')
const sending = ref(false)
const autoPrepareWrite = ref(false)
const messageViewport = ref()
const stores = ref([])
const products = ref([])
const context = reactive({ storeId: null, productId: null, horizonDays: 7 })
const health = reactive({ status: 'CHECKING', llmProvider: '', javaBackend: '', knowledge: {} })
const knowledge = reactive({ qdrantAvailable: false, pointCount: 0, localChunkCount: 0 })
const serviceError = ref('')
const auditVisible = ref(false)
const auditDetail = ref()
const auditTab = ref('steps')
const inspect = ref()
let healthTimer
let activeController

const quickPrompts = [
  { title: '库存风险分析', description: '只读分析单品缺货风险', icon: 'DataAnalysis', write: false, example: '分析杭州滨江店薯片番茄味70g未来7天库存风险，不创建草稿' },
  { title: '准备补货草稿', description: '计算建议量并等待人工确认', icon: 'DocumentAdd', write: true, example: '分析杭州滨江店薯片番茄味70g未来7天库存风险，并准备补货草稿' },
  { title: '查询补货计划', description: '按计划编号解释状态与记录', icon: 'Search', write: false, example: '查询补货计划 RP-20260802-172428815-3518E3 的状态和审批记录' },
  { title: '经营分析', description: '基于真实工具事实汇总问题', icon: 'TrendCharts', write: false, example: '分析近期库存风险最高的门店，并说明主要原因' },
]

const activeConversation = computed(() => conversations.value.find(item => item.threadId === activeThreadId.value))
const activeMessages = computed(() => activeConversation.value?.messages || [])
const latestTaskId = computed(() => {
  for (const conversation of conversations.value) {
    for (const message of [...(conversation.messages || [])].reverse()) {
      if (message.taskId) return String(message.taskId)
    }
  }
  return ''
})
const serviceTagType = computed(() => health.status === 'UP' && health.javaBackend === 'UP' ? 'success' : health.status === 'CHECKING' ? 'info' : 'danger')
const serviceLabel = computed(() => health.status === 'UP' ? 'PYTHON AGENT ONLINE' : health.status === 'CHECKING' ? '检测服务中' : 'PYTHON AGENT OFFLINE')
const knowledgeText = computed(() => knowledge.qdrantAvailable ? `Qdrant · ${knowledge.pointCount || 0} 条` : `本地降级 · ${knowledge.localChunkCount || 0} 条`)
const inspectVisible = computed({ get: () => Boolean(inspect.value), set: value => { if (!value) inspect.value = null } })

function loadHistory() {
  try {
    const parsed = JSON.parse(localStorage.getItem(HISTORY_KEY) || '[]')
    return Array.isArray(parsed) ? parsed.slice(0, MAX_CONVERSATIONS) : []
  } catch {
    return []
  }
}

function saveHistory() {
  const safe = conversations.value.slice(0, MAX_CONVERSATIONS).map(conversation => ({
    ...conversation,
    messages: (conversation.messages || []).slice(-MAX_MESSAGES).map(message => ({
      ...message,
      resuming: false,
    })),
  }))
  localStorage.setItem(HISTORY_KEY, JSON.stringify(safe))
}

function createConversation() {
  const conversation = {
    threadId: uniqueKey('rm-web'),
    title: '新对话',
    createdAt: new Date().toISOString(),
    updatedAt: new Date().toISOString(),
    messages: [],
  }
  conversations.value.unshift(conversation)
  activeThreadId.value = conversation.threadId
  saveHistory()
  return conversation
}

function ensureConversation() {
  return activeConversation.value || createConversation()
}

function newConversation() {
  createConversation()
  inputMessage.value = ''
  autoPrepareWrite.value = false
  nextTick(scrollToBottom)
}

function selectConversation(threadId) {
  activeThreadId.value = threadId
  nextTick(scrollToBottom)
}

async function removeConversation(threadId) {
  conversations.value = conversations.value.filter(item => item.threadId !== threadId)
  if (activeThreadId.value === threadId) activeThreadId.value = conversations.value[0]?.threadId || ''
  saveHistory()
}

async function clearHistory() {
  try {
    await ElMessageBox.confirm('确定清空本机保存的 Agent 对话记录吗？Java 任务审计记录不会删除。', '清空对话')
  } catch {
    return
  }
  conversations.value = []
  activeThreadId.value = ''
  saveHistory()
}

function updateConversation(threadId, updater) {
  const index = conversations.value.findIndex(item => item.threadId === threadId)
  if (index < 0) return
  const copy = { ...conversations.value[index], messages: [...(conversations.value[index].messages || [])] }
  updater(copy)
  copy.updatedAt = new Date().toISOString()
  conversations.value.splice(index, 1, copy)
  saveHistory()
}

function addMessage(threadId, message) {
  updateConversation(threadId, conversation => {
    conversation.messages.push(message)
    if (conversation.title === '新对话' && message.role === 'user') conversation.title = message.content.slice(0, 24)
  })
  nextTick(scrollToBottom)
}

function patchMessage(threadId, messageId, patch) {
  updateConversation(threadId, conversation => {
    const index = conversation.messages.findIndex(item => item.id === messageId)
    if (index >= 0) conversation.messages[index] = { ...conversation.messages[index], ...patch }
  })
  nextTick(scrollToBottom)
}

function getMessage(threadId, messageId) {
  return conversations.value.find(item => item.threadId === threadId)?.messages?.find(item => item.id === messageId)
}

function selectedStore() {
  return stores.value.find(item => String(item.id) === String(context.storeId))
}

function selectedProduct() {
  return products.value.find(item => String(item.id) === String(context.productId))
}

function buildContext() {
  const store = selectedStore()
  const product = selectedProduct()
  return {
    ...(store ? { storeId: store.id, storeName: store.storeName } : {}),
    ...(product ? { productId: product.id, productName: product.productName } : {}),
    horizonDays: context.horizonDays,
    forecastMethod: 'MOVING_AVERAGE',
  }
}

async function sendMessage() {
  const content = inputMessage.value.trim()
  if (!content || sending.value) return
  if (health.status !== 'UP') {
    ElMessage.warning('Python Agent 服务当前不可用，请先确认 8090 服务已启动。')
    return
  }
  if (autoPrepareWrite.value && !auth.isOperator) {
    autoPrepareWrite.value = false
    ElMessage.warning('采购管理员无权创建补货草稿，请切换运营人员账号；当前可继续进行只读分析。')
    return
  }

  const conversation = ensureConversation()
  const threadId = conversation.threadId
  const userMessage = { id: uniqueKey('msg'), role: 'user', content, createdAt: new Date().toISOString() }
  const assistantId = uniqueKey('msg')
  const assistantMessage = {
    id: assistantId,
    role: 'assistant',
    content: '',
    status: 'RUNNING',
    intent: null,
    taskId: null,
    events: [],
    citations: [],
    confirmation: null,
    missingParameters: [],
    createdAt: new Date().toISOString(),
  }
  addMessage(threadId, userMessage)
  addMessage(threadId, assistantMessage)
  inputMessage.value = ''
  sending.value = true
  activeController = new AbortController()

  const payload = {
    message: content,
    threadId,
    context: buildContext(),
    autoPrepareWrite: autoPrepareWrite.value,
    ...(autoPrepareWrite.value ? { intent: 'REPLENISHMENT_PLAN' } : {}),
  }

  let finalReceived = false
  try {
    await postAgentSse('/api/v1/agent/chat/stream', payload, {
      signal: activeController.signal,
      onEvent: ({ event, data }) => {
        if (event === 'error') {
          const streamError = new Error(data?.message || 'Agent 执行失败')
          streamError.agentBusinessError = true
          throw streamError
        }
        if (data?.final) {
          finalReceived = true
          applyFinal(threadId, assistantId, data.final)
        } else {
          applyStreamUpdate(threadId, assistantId, data)
        }
      },
    })
    if (!finalReceived) {
      const session = await pythonAgentApi.thread(threadId)
      applyFinal(threadId, assistantId, session)
    }
  } catch (error) {
    const current = getMessage(threadId, assistantId)
    if (current?.status === 'RUNNING') {
      if (!error.agentBusinessError && error.name !== 'AbortError') {
        patchMessage(threadId, assistantId, {
          status: 'RUNNING',
          content: current.content || '流式连接暂时中断，后台任务仍在执行，正在自动恢复最终结果……',
        })
        const recovered = await recoverAgentResult(threadId, assistantId)
        if (!recovered) {
          patchMessage(threadId, assistantId, {
            status: 'FAILED',
            content: `流式连接中断，且在等待后台结果超时后仍未恢复。请查看 Java 任务审计或重新发起新对话。\n\n原始错误：${error.agentMessage || error.message || '未知错误'}`,
          })
        }
      } else if (error.name !== 'AbortError') {
        patchMessage(threadId, assistantId, {
          status: 'FAILED',
          content: `Agent 执行失败：${error.agentMessage || error.message || '未知错误'}`,
        })
      }
    }
  } finally {
    sending.value = false
    activeController = null
  }
}

const sleep = milliseconds => new Promise(resolve => window.setTimeout(resolve, milliseconds))

async function recoverAgentResult(threadId, messageId) {
  // DeepSeek 超时配置最高可达约 90 秒并包含重试，因此最多等待 3 分钟。
  const maxAttempts = 90
  for (let attempt = 0; attempt < maxAttempts; attempt += 1) {
    try {
      const session = await pythonAgentApi.thread(threadId, { silent: true })
      if (session?.status) {
        applyFinal(threadId, messageId, session)
        return true
      }
    } catch (error) {
      const status = error.response?.status
      // 会话快照只在本轮执行完成或进入人工确认后写入。
      // 执行期间返回 404 属于正常等待状态。
      if (status && status !== 404) return false
    }
    await sleep(2000)
  }
  return false
}

function applyStreamUpdate(threadId, messageId, update) {
  if (!update || typeof update !== 'object') return
  const current = getMessage(threadId, messageId)
  if (!current) return
  let patch = {}
  const payloads = Object.entries(update).filter(([key]) => key !== '__interrupt__').map(([, value]) => value).filter(value => value && typeof value === 'object')
  for (const payload of payloads) {
    if (payload.answer) patch.content = payload.answer
    if (payload.status) patch.status = payload.status
    if (payload.intent) patch.intent = payload.intent
    if (payload.task_id || payload.taskId) patch.taskId = String(payload.task_id || payload.taskId)
    if (payload.confirmation) patch.confirmation = normalizeConfirmation(payload.confirmation)
    if (payload.missing_parameters || payload.missingParameters) patch.missingParameters = payload.missing_parameters || payload.missingParameters
    if (Array.isArray(payload.events)) patch.events = dedupeEvents(payload.events)
  }
  if (update.__interrupt__ && !patch.status) patch.status = 'WAITING_CONFIRMATION'
  patchMessage(threadId, messageId, patch)
}

function applyFinal(threadId, messageId, response) {
  patchMessage(threadId, messageId, {
    content: response.answer || '',
    status: response.status || 'SUCCEEDED',
    intent: response.intent || null,
    taskId: response.taskId ? String(response.taskId) : null,
    events: dedupeEvents(response.events || []),
    citations: response.citations || [],
    confirmation: response.confirmation ? normalizeConfirmation(response.confirmation) : null,
    missingParameters: response.missingParameters || [],
    resuming: false,
  })
}

function normalizeConfirmation(value) {
  if (!value) return null
  return {
    confirmationId: String(value.confirmationId || value.id || ''),
    taskId: String(value.taskId || ''),
    summary: value.summary || '',
    status: value.status || 'PENDING',
  }
}

function dedupeEvents(events) {
  const seen = new Set()
  return events.filter(event => {
    const key = `${event.node}|${event.message}`
    if (seen.has(key)) return false
    seen.add(key)
    return true
  })
}

async function resumeConversation(message, approved) {
  if (!message.confirmation || message.resuming) return
  const conversation = activeConversation.value
  if (!conversation) return
  patchMessage(conversation.threadId, message.id, { resuming: true })
  try {
    const result = await pythonAgentApi.resume(conversation.threadId, approved)
    applyFinal(conversation.threadId, message.id, result)
    ElMessage.success(approved ? '人工确认已执行' : '已拒绝写操作')
  } catch (error) {
    patchMessage(conversation.threadId, message.id, { resuming: false })
  }
}

function usePrompt(prompt) {
  if (prompt.write && !auth.isOperator) {
    autoPrepareWrite.value = false
    ElMessage.warning('“准备补货草稿”仅限运营人员使用；采购管理员可使用库存风险分析等只读能力。')
    return
  }
  inputMessage.value = prompt.example
  autoPrepareWrite.value = Boolean(prompt.write)
  nextTick(() => document.querySelector('.composer textarea')?.focus())
}

async function refreshServiceStatus() {
  try {
    const [healthData, knowledgeData] = await Promise.all([
      pythonAgentApi.health(),
      pythonAgentApi.knowledgeStatus(),
    ])
    Object.assign(health, healthData)
    Object.assign(knowledge, knowledgeData)
    serviceError.value = ''
  } catch (error) {
    health.status = 'DOWN'
    serviceError.value = 'Python Agent 服务无法连接。请确认 FastAPI 已在 localhost:8090 启动，并检查前端 Vite 代理配置。'
  }
}

async function openAudit(taskId) {
  if (!taskId) return
  auditVisible.value = true
  auditDetail.value = null
  try {
    auditDetail.value = await agentApi.task(String(taskId))
  } catch {
    auditVisible.value = false
  }
}

function openLatestAudit() {
  if (latestTaskId.value) openAudit(latestTaskId.value)
}

function scrollToBottom() {
  const element = messageViewport.value
  if (element) element.scrollTop = element.scrollHeight
}

function currentEventText(message) {
  return message.events?.at(-1)?.message || '正在初始化 Agent'
}

function nodeLabel(node) {
  return {
    bootstrap: '初始化', understand: '意图识别', resolve_entities: '实体解析', clarify: '补充参数',
    create_task: '创建任务', plan_tools: '工具规划', execute_tools: '调用 Java 工具',
    retrieve_rules: '检索规则', compose_answer: '生成回答', prepare_write: '准备人工确认',
    confirm_write: '执行写操作', reject_write: '拒绝写操作', complete: '任务完成', error: '执行失败',
  }[node] || node
}

function statusLabel(status) {
  return {
    RUNNING: '执行中', SUCCEEDED: '已完成', WAITING_CONFIRMATION: '等待人工确认',
    NEEDS_CLARIFICATION: '需要补充信息', FAILED: '执行失败', CANCELLED: '已取消',
  }[status] || status
}

function statusType(status) {
  return {
    RUNNING: 'primary', SUCCEEDED: 'success', WAITING_CONFIRMATION: 'warning',
    NEEDS_CLARIFICATION: 'warning', FAILED: 'danger', CANCELLED: 'info',
  }[status] || 'info'
}

function confirmationTitle(status) {
  return status === 'PENDING' ? '需要人工确认' : status === 'EXECUTED' ? '写操作已执行' : status === 'REJECTED' ? '写操作已拒绝' : '写操作确认'
}
function confirmationStatusLabel(status) { return { PENDING: '待确认', EXECUTED: '已执行', REJECTED: '已拒绝' }[status] || status }
function confirmationTagType(status) { return status === 'EXECUTED' ? 'success' : status === 'REJECTED' ? 'info' : 'warning' }
function parameterLabel(value) { return { storeName: '门店', productName: '商品', planNo: '计划编号' }[value] || value }
function formatTime(value) { return value ? new Date(value).toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' }) : '' }
function formatConversationTime(value) { return value ? new Date(value).toLocaleString('zh-CN', { month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' }) : '' }
function formatScore(value) { return `${(Number(value || 0) * 100).toFixed(1)}%` }
function extractPlanNo(content) { return String(content || '').match(/RP-\d{8}-[A-Z0-9-]+/)?.[0] || '' }

onMounted(async () => {
  if (!auth.isOperator) autoPrepareWrite.value = false
  const [, storeList, productList] = await Promise.all([
    refreshServiceStatus(),
    basicApi.stores(),
    basicApi.allProducts({ enabled: true }),
  ])
  stores.value = storeList
  products.value = productList
  healthTimer = window.setInterval(refreshServiceStatus, 30000)
  nextTick(scrollToBottom)
})

onUnmounted(() => {
  window.clearInterval(healthTimer)
  activeController?.abort()
})
</script>

<style scoped>
.agent-page{height:100%;display:flex;flex-direction:column}.service-alert{margin-bottom:14px}
.agent-workspace{flex:1;min-height:620px;display:grid;grid-template-columns:280px minmax(0,1fr);gap:16px;overflow:hidden}
.conversation-panel,.chat-panel{background:#fff;border:1px solid #e5e9ef;border-radius:15px;box-shadow:0 4px 18px rgba(15,23,42,.04);overflow:hidden}
.conversation-panel{padding:14px;display:flex;flex-direction:column}.new-conversation{width:100%;height:42px}.panel-label{font-size:11px;letter-spacing:.08em;color:#98a2b3;font-weight:700;text-transform:uppercase;margin:18px 4px 9px}.history-label{display:flex;align-items:center;justify-content:space-between;margin-top:20px}
.quick-prompt{width:100%;display:flex;align-items:center;gap:10px;text-align:left;border:0;background:transparent;padding:10px;border-radius:10px;cursor:pointer;color:#344054}.quick-prompt:hover{background:#f0f9f8;color:#0f766e}.quick-prompt>.el-icon{font-size:18px}.quick-prompt span{min-width:0}.quick-prompt b,.quick-prompt small{display:block}.quick-prompt b{font-size:13px}.quick-prompt small{font-size:11px;color:#98a2b3;margin-top:3px}
.conversation-list{flex:1;overflow:auto;margin:0 -4px;padding:0 4px}.conversation-item{width:100%;display:flex;align-items:center;gap:9px;border:1px solid transparent;background:transparent;border-radius:10px;padding:10px 8px;text-align:left;cursor:pointer;margin-bottom:5px}.conversation-item:hover,.conversation-item.active{background:#eef8f7;border-color:#c7e7e3}.conversation-icon{width:30px;height:30px;border-radius:9px;background:#f2f4f7;display:grid;place-items:center;color:#667085}.conversation-item.active .conversation-icon{background:#0f766e;color:#fff}.conversation-copy{min-width:0;flex:1}.conversation-copy b,.conversation-copy small{display:block;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}.conversation-copy b{font-size:12px;color:#344054}.conversation-copy small{font-size:10px;color:#98a2b3;margin-top:4px}.remove-conversation{opacity:0}.conversation-item:hover .remove-conversation{opacity:1}
.chat-panel{display:flex;flex-direction:column;min-width:0}.context-toolbar{padding:14px 18px;border-bottom:1px solid #eaecf0;display:flex;align-items:center;justify-content:space-between;gap:18px}.context-title{min-width:0}.context-title b,.context-title span{display:block}.context-title b{font-size:14px}.context-title span{font-size:11px;color:#98a2b3;margin-top:4px}.context-controls{display:flex;gap:8px}.context-controls .el-select{width:190px}.context-controls .days-select{width:118px}
.message-viewport{flex:1;overflow:auto;padding:24px 30px;background:linear-gradient(180deg,#fbfdfd,#f7fafb)}.welcome{height:100%;min-height:420px;display:flex;flex-direction:column;align-items:center;justify-content:center;text-align:center;color:#667085}.welcome-mark{width:58px;height:58px;border-radius:18px;background:linear-gradient(135deg,#0f766e,#14b8a6);color:#fff;display:grid;place-items:center;font-size:27px;box-shadow:0 12px 30px rgba(15,118,110,.22)}.welcome h2{margin:18px 0 8px;color:#172b34;font-size:22px}.welcome p{max-width:610px;margin:0;line-height:1.7}.welcome-examples{display:grid;grid-template-columns:1fr 1fr;gap:10px;margin-top:22px;max-width:760px}.welcome-examples button{border:1px solid #d0d5dd;background:#fff;border-radius:10px;padding:11px 14px;color:#475467;cursor:pointer;text-align:left}.welcome-examples button:hover{border-color:#0f766e;color:#0f766e;background:#f0f9f8}
.message-row{display:flex;gap:12px;max-width:1040px;margin:0 auto 24px}.message-row.user{justify-content:flex-end}.message-row.user .avatar{order:2}.message-row.user .message-content{align-items:flex-end}.avatar{width:38px;flex:0 0 38px}.agent-avatar{width:36px;height:36px;border-radius:11px;background:linear-gradient(135deg,#0f766e,#14b8a6);color:#fff;display:grid;place-items:center;font-weight:800;font-size:12px}.message-content{min-width:0;max-width:calc(100% - 50px);display:flex;flex-direction:column}.message-meta{display:flex;align-items:center;gap:8px;margin-bottom:7px}.message-meta b{font-size:12px}.message-meta span{font-size:10px;color:#98a2b3}.user-bubble{max-width:720px;background:#0f766e;color:#fff;padding:11px 15px;border-radius:14px 4px 14px 14px;line-height:1.65;white-space:pre-wrap}.assistant-card{background:#fff;border:1px solid #e5e9ef;border-radius:4px 14px 14px 14px;padding:18px 20px;box-shadow:0 4px 14px rgba(15,23,42,.035);min-width:620px}.running-state{display:flex;align-items:center;gap:12px;padding:7px 2px;color:#0f766e}.running-state>.el-icon{font-size:24px}.running-state b,.running-state span{display:block}.running-state b{font-size:13px}.running-state span{font-size:11px;color:#98a2b3;margin-top:4px}.message-alert{margin-top:14px}
.confirmation-card{margin-top:17px;border:1px solid #fdb022;background:#fffaeb;border-radius:12px;padding:14px;display:flex;align-items:center;justify-content:space-between;gap:16px}.confirmation-card.executed{border-color:#86efac;background:#f0fdf4}.confirmation-card.rejected{border-color:#d0d5dd;background:#f8fafc}.confirmation-copy{display:flex;align-items:flex-start;gap:11px}.confirmation-icon{width:34px;height:34px;border-radius:10px;background:#fff1c2;color:#b54708;display:grid;place-items:center;flex:0 0 34px}.confirmation-copy b{font-size:13px}.confirmation-copy p{margin:4px 0;color:#475467;font-size:12px}.confirmation-copy small{color:#98a2b3;font-size:11px}.confirmation-actions{display:flex;white-space:nowrap}
.evidence-collapse{margin-top:14px;border-top:1px solid #eaecf0}.collapse-title{display:flex;align-items:center;gap:7px;color:#475467;font-size:12px}.event-timeline{padding:8px 8px 0}.event-row b,.event-row span{display:block}.event-row b{font-size:12px}.event-row span{font-size:11px;color:#667085;margin-top:2px}.citation-list{display:grid;grid-template-columns:1fr 1fr;gap:10px;padding-bottom:8px}.citation-card{border:1px solid #eaecf0;background:#f8fafb;border-radius:10px;padding:11px}.citation-card>div{display:flex;justify-content:space-between;gap:8px}.citation-card b{font-size:12px}.citation-card span,.citation-card small{font-size:10px;color:#98a2b3}.citation-card p{font-size:11px;color:#475467;line-height:1.55;margin:7px 0}.message-actions{display:flex;gap:12px;margin-top:8px}
.composer{border-top:1px solid #eaecf0;padding:12px 18px 14px;background:#fff}.composer-mode{display:flex;align-items:center;gap:12px;margin-bottom:9px}.composer-mode>span{font-size:11px;color:#98a2b3}.composer-input{display:flex;align-items:flex-end;gap:10px}.composer-input .el-textarea{flex:1}.send-button{width:100px;height:70px}.composer-tip{font-size:10px;color:#98a2b3;margin-top:7px}
.audit-head{display:flex;align-items:center;justify-content:space-between;border:1px solid #eaecf0;background:#f8fafb;border-radius:12px;padding:14px;margin-bottom:16px}.audit-head b,.audit-head span{display:block}.audit-head span{font-size:11px;color:#98a2b3;margin-top:4px}.audit-step b,.audit-step span{display:block}.audit-step span{font-size:11px;color:#98a2b3;margin-top:3px}.audit-confirmation{border:1px solid #eaecf0;border-radius:10px;padding:13px;margin-bottom:10px}.audit-confirmation b,.audit-confirmation span{display:block}.audit-confirmation span{font-size:11px;color:#98a2b3;margin-top:5px}
@media (max-width:1450px){.context-toolbar{align-items:flex-start;flex-direction:column}.context-controls{width:100%}.context-controls .el-select{flex:1}.assistant-card{min-width:520px}}

.quick-prompt.disabled{opacity:.48;cursor:not-allowed}
.quick-prompt.disabled:hover{background:transparent;transform:none}
.role-warning{color:#d97706;font-weight:600}

</style>
