<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { http } from '../api/http'

const requirement = ref('')
const sessionId = ref<number | null>(null)
const draft = ref<any>(null)
const validation = ref<any>(null)
const loading = ref(false)
const suite = ref<any>(null)
const run = ref<any>(null)
const session = ref<any>(null)
const acceptedDraftId = ref<number | null>(null)

async function generate() {
  if (!requirement.value.trim()) return
  loading.value = true
  try {
    if (!sessionId.value) { session.value = (await http.post('/ai/workflow/sessions', { requirement: requirement.value })).data.data; sessionId.value = session.value.id }
    draft.value = (await http.post(`/ai/workflow/sessions/${sessionId.value}/generate`, { requirement: requirement.value })).data.data
    session.value = (await http.get(`/ai/workflow/sessions/${sessionId.value}`)).data.data
    if (draft.value.processDraft) validation.value = (await http.post(`/ai/workflow/sessions/${sessionId.value}/validate`, { processDraft: draft.value.processDraft })).data.data
  } catch (e: any) { ElMessage.error(e?.response?.data?.message || 'AI生成失败') } finally { loading.value = false }
}
async function createSuite() {
  if (!draft.value?.revisionId || !sessionId.value) return
  suite.value = (await http.post(`/ai/workflow/sessions/${sessionId.value}/revisions/${draft.value.revisionId}/test-suite`)).data.data
}
async function runSuite() { if (suite.value) run.value = (await http.post(`/ai/workflow/test-suites/${suite.value.id}/run`)).data.data }
async function acceptDraft() {
  if (!sessionId.value || !draft.value?.revisionId) return
  try {
    session.value = (await http.get(`/ai/workflow/sessions/${sessionId.value}`)).data.data
    acceptedDraftId.value = (await http.post(`/ai/workflow/sessions/${sessionId.value}/accept`, { revisionId: draft.value.revisionId, expectedSessionVersion: session.value.version })).data.data
    ElMessage.success('已接受为可编辑草稿，尚未发布')
  } catch (e: any) { ElMessage.error(e?.response?.data?.message || '接受失败：请先通过回归测试') }
}
</script>

<template>
  <section class="workspace-page">
    <el-card>
      <template #header>AI辅助流程建模</template>
      <el-input v-model="requirement" type="textarea" :rows="5" placeholder="输入校园事务需求，模糊阈值会先进入澄清流程" />
      <el-button type="primary" :loading="loading" style="margin-top:12px" @click="generate">分析并生成草稿</el-button>
    </el-card>
    <el-card v-if="draft" style="margin-top:16px">
      <template #header>结构化草稿</template>
      <el-alert v-if="draft.clarificationQuestions?.length" type="warning" title="需要澄清" :closable="false">
        <ul><li v-for="q in draft.clarificationQuestions" :key="q">{{ q }}</li></ul>
      </el-alert>
      <el-alert v-if="draft.validationErrors?.length" type="error" title="确定性校验未通过" :closable="false" style="margin-top:12px">
        <ul><li v-for="e in draft.validationErrors" :key="e">{{ e }}</li></ul>
      </el-alert>
      <el-alert v-else-if="validation" :type="validation.valid ? 'success' : 'error'" :title="validation.valid ? '验证通过' : '验证失败'" :closable="false" style="margin-top:12px" />
      <el-tabs style="margin-top:12px">
        <el-tab-pane label="表单草稿"><pre>{{ JSON.stringify(draft.formDraft, null, 2) }}</pre></el-tab-pane>
        <el-tab-pane label="流程DSL"><pre>{{ JSON.stringify(draft.processDraft, null, 2) }}</pre></el-tab-pane>
      </el-tabs>
      <el-divider />
      <el-button @click="createSuite">生成边界测试套件</el-button>
      <el-button v-if="suite" type="primary" @click="runSuite">批量沙盘运行</el-button>
      <el-button v-if="run?.status === 'PASSED'" type="success" @click="acceptDraft">人工接受为可编辑草稿</el-button>
      <el-alert v-if="acceptedDraftId" type="success" :closable="false" style="margin-top:12px" :title="`已创建草稿流程 #${acceptedDraftId}（未发布）`" />
      <el-alert v-if="suite" type="info" :closable="false" style="margin-top:12px" :title="`测试套件 ${suite.status}，用例 ${suite.cases?.length || 0} 条`" />
      <el-table v-if="run" :data="run.results" style="margin-top:12px">
        <el-table-column prop="caseId" label="用例" />
        <el-table-column prop="status" label="结果" />
      </el-table>
    </el-card>
  </section>
</template>
