<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http } from '../api/http'
import type { ApiResponse } from '../types/auth'
import type { RuntimeInstance, RuntimeTask } from '../types/process'

const tasks = ref<RuntimeTask[]>([])
const box = ref('TODO')
const page = ref(1)
const total = ref(0)
const detail = ref<RuntimeInstance | null>(null)

async function load() {
  const result = (await http.get<ApiResponse<{ records: RuntimeTask[]; total: number }>>('/runtime/task-center', { params: { box: box.value, page: page.value, size: 20 } })).data.data
  tasks.value = result.records
  total.value = result.total
}

async function inspect(task: RuntimeTask) {
  detail.value = (await http.get<ApiResponse<RuntimeInstance>>(
    `/runtime/instances/${task.processInstanceId}`)).data.data
}

async function handle(task: RuntimeTask, action: 'APPROVE' | 'REJECT' | 'RETURN_FOR_MODIFICATION' | 'COMPLETE') {
  const result = await ElMessageBox.prompt('填写办理意见（可留空）', '确认办理', { inputType: 'textarea' })
  try {
    await http.post(`/runtime/tasks/${task.id}/handle`, { action, comment: result.value })
    ElMessage.success('任务已处理')
    await load()
  } catch (error: any) {
    ElMessage.error(error.response?.data?.message || '任务可能已被处理')
  }
}

function setDetailVisible(value: boolean) {
  if (!value) detail.value = null
}

onMounted(load)
</script>

<template>
  <section>
    <div class="page-heading"><div><h1>任务中心</h1><p>任务、代理和催办均保留原办理人、实际办理人和操作历史。</p></div></div>
    <el-radio-group v-model="box" @change="page = 1; load()" class="mb-4">
      <el-radio-button label="TODO">我的待办</el-radio-button><el-radio-button label="DONE">我的已办</el-radio-button>
      <el-radio-button label="STARTED">我发起的</el-radio-button><el-radio-button label="CC">抄送给我</el-radio-button>
      <el-radio-button label="COMPLETED">已完成</el-radio-button><el-radio-button label="OVERDUE">已超时</el-radio-button>
    </el-radio-group>
    <el-table :data="tasks">
      <el-table-column prop="id" label="任务 ID" width="90" />
      <el-table-column prop="processName" label="事务" />
      <el-table-column prop="roundNumber" label="轮次" width="70" />
      <el-table-column prop="nodeName" label="节点" />
      <el-table-column prop="nodeType" label="类型" width="110" />
      <el-table-column prop="createdAt" label="创建时间" />
      <el-table-column label="操作" width="330"><template #default="{ row }">
        <el-button link @click="inspect(row)">详情</el-button>
        <template v-if="row.nodeType === 'APPROVAL'">
          <el-button link type="success" @click="handle(row, 'APPROVE')">同意</el-button>
          <el-button link type="danger" @click="handle(row, 'REJECT')">驳回</el-button>
          <el-button link type="warning" @click="handle(row, 'RETURN_FOR_MODIFICATION')">退回修改</el-button>
        </template>
        <el-button v-else link type="primary" @click="handle(row, 'COMPLETE')">完成办理</el-button>
      </template></el-table-column>
    </el-table>
    <el-pagination v-model:current-page="page" :page-size="20" :total="total" layout="prev, pager, next" @current-change="load" />
    <el-dialog :model-value="Boolean(detail)" title="申请详情" width="800px"
               @update:model-value="setDetailVisible">
      <pre v-if="detail">{{ JSON.stringify(detail.formData, null, 2) }}</pre>
      <el-timeline v-if="detail">
        <el-timeline-item v-for="item in detail.history" :key="item.id" :timestamp="item.occurredAt">
          {{ item.eventType }}：{{ item.fromNodeId || '—' }} → {{ item.toNodeId || '—' }}
        </el-timeline-item>
      </el-timeline>
    </el-dialog>
  </section>
</template>
