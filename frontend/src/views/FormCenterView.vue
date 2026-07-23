<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { http } from '../api/http'
import DynamicForm from '../components/DynamicForm.vue'
import type { ApiResponse } from '../types/auth'
import type { PublishedProcess, RuntimeInstance } from '../types/process'

const processes = ref<PublishedProcess[]>([])
const instances = ref<RuntimeInstance[]>([])
const active = ref<PublishedProcess | null>(null)
const detail = ref<RuntimeInstance | null>(null)
const data = ref<Record<string, unknown>>({})
const renderer = ref<InstanceType<typeof DynamicForm> | null>(null)
const activeSchema = computed(() => active.value?.formSchema)

async function load() {
  const [processResult, instanceResult] = await Promise.all([
    http.get<ApiResponse<PublishedProcess[]>>('/runtime/processes'),
    http.get<ApiResponse<RuntimeInstance[]>>('/runtime/instances/mine'),
  ])
  processes.value = processResult.data.data
  instances.value = instanceResult.data.data
}

function open(process: PublishedProcess) {
  active.value = process
  data.value = Object.fromEntries(process.formSchema.fields
    .filter((field) => field.defaultValue !== undefined)
    .map((field) => [field.stableKey, structuredClone(field.defaultValue)]))
}

async function submit() {
  if (!active.value || !renderer.value?.validate()) return
  try {
    await http.post(`/runtime/processes/${active.value.definitionId}/instances`, { data: data.value })
    ElMessage.success('申请已提交并进入流程')
    active.value = null
    await load()
  } catch (error: any) {
    ElMessage.error(error.response?.data?.message || '提交失败')
  }
}

async function showDetail(row: RuntimeInstance) {
  const response = await http.get<ApiResponse<RuntimeInstance>>(`/runtime/instances/${row.id}`)
  detail.value = response.data.data
}

async function editReturned(row: RuntimeInstance) {
  const process = processes.value.find((item) => item.definitionId === row.processDefinitionId)
  if (!process) {
    ElMessage.error('原流程已不在发布目录中，但历史实例仍然保留')
    return
  }
  active.value = process
  data.value = structuredClone(row.formData)
  ;(active.value as any).resubmitInstanceId = row.id
}

async function submitOrResubmit() {
  if (!active.value || !renderer.value?.validate()) return
  const instanceId = (active.value as any).resubmitInstanceId as number | undefined
  if (!instanceId) return submit()
  try {
    await http.post(`/runtime/instances/${instanceId}/resubmit`, { data: data.value })
    ElMessage.success('修改已重新提交')
    active.value = null
    await load()
  } catch (error: any) {
    ElMessage.error(error.response?.data?.message || '重新提交失败')
  }
}

function setActiveVisible(value: boolean) {
  if (!value) active.value = null
}

function setDetailVisible(value: boolean) {
  if (!value) detail.value = null
}

onMounted(load)
</script>

<template>
  <section>
    <div class="page-heading"><div><h1>可申请事务</h1><p>申请会绑定当前流程版本和表单版本。</p></div></div>
    <div class="form-card-grid">
      <el-card v-for="process in processes" :key="process.processVersionId" shadow="hover">
        <h3>{{ process.name }}</h3><p>{{ process.description }}</p>
        <el-tag>流程 v{{ process.versionNo }}</el-tag>
        <el-button type="primary" @click="open(process)">填写申请</el-button>
      </el-card>
      <el-empty v-if="processes.length === 0" description="暂无已发布事务" />
    </div>

    <h2>我的流程</h2>
    <el-table :data="instances">
      <el-table-column prop="id" label="实例 ID" width="90" />
      <el-table-column prop="processName" label="事务" />
      <el-table-column prop="processVersionNo" label="流程版本" width="100" />
      <el-table-column prop="status" label="状态" width="190" />
      <el-table-column prop="currentNodeName" label="当前节点" />
      <el-table-column prop="startedAt" label="发起时间" />
      <el-table-column label="操作" width="180"><template #default="{ row }">
        <el-button link @click="showDetail(row)">进度历史</el-button>
        <el-button v-if="row.status === 'WAITING_RESUBMISSION'" link type="primary"
                   @click="editReturned(row)">修改提交</el-button>
      </template></el-table-column>
    </el-table>

    <el-dialog :model-value="Boolean(active)" :title="active?.name" width="720px"
               @update:model-value="setActiveVisible">
      <DynamicForm v-if="active && activeSchema" ref="renderer" v-model="data" :schema="activeSchema" />
      <template #footer>
        <el-button @click="active = null">取消</el-button>
        <el-button type="primary" @click="submitOrResubmit">提交</el-button>
      </template>
    </el-dialog>

    <el-dialog :model-value="Boolean(detail)" title="流程进度与历史" width="900px"
               @update:model-value="setDetailVisible">
      <el-descriptions v-if="detail" :column="3" border>
        <el-descriptions-item label="状态">{{ detail.status }}</el-descriptions-item>
        <el-descriptions-item label="流程版本">v{{ detail.processVersionNo }}</el-descriptions-item>
        <el-descriptions-item label="当前轮次">第 {{ detail.currentRound }} 轮</el-descriptions-item>
        <el-descriptions-item label="当前节点">{{ detail.currentNodeName || '-' }}</el-descriptions-item>
      </el-descriptions>
      <el-timeline v-if="detail" class="runtime-timeline">
        <el-timeline-item v-for="item in detail.history" :key="item.id" :timestamp="item.occurredAt">
          <strong>第 {{ item.roundNumber }} 轮 · {{ item.eventType }}</strong>
          <span>{{ item.fromNodeId || '—' }} → {{ item.toNodeId || '—' }}</span>
          <pre v-if="Object.keys(item.detail || {}).length">{{ JSON.stringify(item.detail, null, 2) }}</pre>
        </el-timeline-item>
      </el-timeline>
      <h3 v-if="detail">表单修订</h3>
      <el-table v-if="detail" :data="detail.formRevisions" size="small">
        <el-table-column prop="revisionNumber" label="修订" width="70" />
        <el-table-column prop="submissionType" label="提交类型" width="150" />
        <el-table-column prop="sourceTaskId" label="来源任务" width="100" />
        <el-table-column prop="createdAt" label="创建时间" />
        <el-table-column prop="checksum" label="校验和" show-overflow-tooltip />
      </el-table>
    </el-dialog>
  </section>
</template>
