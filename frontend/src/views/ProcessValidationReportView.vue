<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http } from '../api/http'
import ProcessCanvas from '../components/ProcessCanvas.vue'
import { useAuthStore } from '../stores/auth'
import type { ApiResponse } from '../types/auth'
import type { ValidationIssue, ValidationReport, WorkflowDefinition } from '../types/process'
import { issueCanvasTarget } from '../process/validation'

const route = useRoute()
const auth = useAuthStore()
const definition = ref<WorkflowDefinition>()
const report = ref<ValidationReport>()
const focusObject = ref<{ type: 'NODE' | 'EDGE'; id: string } | null>(null)
const id = computed(() => Number(route.params.id))

async function load() {
  const [definitionResult, reportResult] = await Promise.all([
    http.get<ApiResponse<WorkflowDefinition>>(`/admin/processes/${id.value}`),
    http.get<ApiResponse<ValidationReport>>(`/admin/processes/${id.value}/validation`),
  ])
  definition.value = definitionResult.data.data
  report.value = reportResult.data.data
}

function locate(issue: ValidationIssue) {
  const target = issueCanvasTarget(issue)
  if (target) {
    focusObject.value = target
  } else {
    ElMessage.info('该问题属于流程或字段整体，请查看问题说明。')
  }
}

async function exportReport() {
  const response = await http.get(`/admin/processes/${id.value}/validation/export`, { responseType: 'blob' })
  const url = URL.createObjectURL(response.data)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = `${definition.value?.code || 'process'}-validation.json`
  anchor.click()
  URL.revokeObjectURL(url)
}

async function publish() {
  if (!report.value?.publishable) {
    ElMessage.error('仍有 ERROR，不能发布。')
    return
  }
  let confirmWarnings = false
  if (report.value.warningCount > 0) {
    await ElMessageBox.confirm(`仍有 ${report.value.warningCount} 条 WARNING，确认理解风险并继续发布？`,
      '确认警告', { type: 'warning', confirmButtonText: '确认并发布' })
    confirmWarnings = true
  }
  await http.post(`/admin/processes/${id.value}/publish`, { confirmWarnings, reviewComment: '' })
  ElMessage.success('流程定义已发布并冻结')
  await load()
}

async function transition(path: string, body = {}) {
  await http.post(`/admin/processes/${id.value}/${path}`, body)
  ElMessage.success('版本状态已更新')
  await load()
}

onMounted(load)
</script>

<template>
  <section v-if="definition && report" class="validation-report-page">
    <div class="page-heading">
      <div>
        <h1>验证报告 · {{ definition.name }}</h1>
        <p>确定性验证时间：{{ report.validatedAt }}</p>
      </div>
      <div>
        <el-button @click="exportReport">导出 JSON</el-button>
        <el-button v-if="definition.lifecycleStatus === 'DRAFT' && auth.hasPermission('workflow:design')"
                   @click="transition('ready-for-test')">提交测试</el-button>
        <el-button v-if="definition.lifecycleStatus === 'READY_FOR_TEST' && auth.hasPermission('workflow:test')"
                   @click="transition('test-passed', { comment: '确定性验证通过' })">测试通过</el-button>
        <el-button v-if="definition.lifecycleStatus === 'TEST_PASSED' && auth.hasPermission('workflow:design')"
                   @click="transition('submit-review', { comment: '' })">提交审核</el-button>
        <el-button v-if="definition.lifecycleStatus === 'PENDING_REVIEW' && auth.hasPermission('workflow:review')"
                   type="primary" :disabled="!report.publishable" @click="publish">发布</el-button>
        <el-button v-if="definition.lifecycleStatus === 'PUBLISHED' && auth.hasPermission('workflow:review')"
                   type="warning" @click="transition('disable')">停用</el-button>
      </div>
    </div>
    <div class="validation-summary">
      <el-tag type="danger">ERROR {{ report.errorCount }}</el-tag>
      <el-tag type="warning">WARNING {{ report.warningCount }}</el-tag>
      <el-tag :type="report.publishable ? 'success' : 'info'">
        {{ report.publishable ? '满足发布错误门禁' : '禁止发布' }}
      </el-tag>
    </div>
    <div class="validation-report-layout">
      <ProcessCanvas :model-value="definition.dsl" :form-fields="[]" readonly
                     :validation-issues="report.issues" :focus-object="focusObject"
                     @update:model-value="definition.dsl = $event" />
      <el-table :data="report.issues" height="680" empty-text="未发现问题">
        <el-table-column prop="severity" label="级别" width="90">
          <template #default="{ row }"><el-tag :type="row.severity === 'ERROR' ? 'danger' : 'warning'">
            {{ row.severity }}
          </el-tag></template>
        </el-table-column>
        <el-table-column prop="code" label="代码" min-width="190" />
        <el-table-column label="对象" width="150">
          <template #default="{ row }">{{ row.objectType }} / {{ row.objectId }}</template>
        </el-table-column>
        <el-table-column prop="message" label="问题" min-width="250" />
        <el-table-column prop="suggestion" label="建议" min-width="250" />
        <el-table-column label="定位" width="70">
          <template #default="{ row }"><el-button link type="primary" @click="locate(row)">定位</el-button></template>
        </el-table-column>
      </el-table>
    </div>
  </section>
</template>
