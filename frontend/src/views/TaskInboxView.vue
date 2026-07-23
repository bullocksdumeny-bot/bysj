<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http } from '../api/http'
import type { ApiResponse } from '../types/auth'
import type { RuntimeInstance, RuntimeTask } from '../types/process'

const tasks = ref<RuntimeTask[]>([])
const detail = ref<RuntimeInstance | null>(null)

async function load() {
  tasks.value = (await http.get<ApiResponse<RuntimeTask[]>>('/runtime/tasks/mine')).data.data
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
    <div class="page-heading"><div><h1>我的待办</h1><p>任务处理采用事务和状态条件更新，重复操作会被拒绝。</p></div></div>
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
