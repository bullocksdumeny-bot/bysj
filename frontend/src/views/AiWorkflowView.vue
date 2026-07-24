<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { http } from '../api/http'

const requirement = ref('')
const sessionId = ref<number | null>(null)
const draft = ref<any>(null)
const validation = ref<any>(null)
const loading = ref(false)

async function generate() {
  if (!requirement.value.trim()) return
  loading.value = true
  try {
    if (!sessionId.value) sessionId.value = (await http.post('/ai/workflow/sessions', { requirement: requirement.value })).data.data.id
    draft.value = (await http.post(`/ai/workflow/sessions/${sessionId.value}/generate`, { requirement: requirement.value })).data.data
    if (draft.value.processDraft) validation.value = (await http.post(`/ai/workflow/sessions/${sessionId.value}/validate`, { processDraft: draft.value.processDraft })).data.data
  } catch (e: any) { ElMessage.error(e?.response?.data?.message || 'AI生成失败') } finally { loading.value = false }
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
    </el-card>
  </section>
</template>
