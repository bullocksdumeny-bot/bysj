<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http } from '../api/http'
import ProcessCanvas from '../components/ProcessCanvas.vue'
import type { ApiResponse } from '../types/auth'
import type { FormDefinition } from '../types/form'
import type { ProcessDsl, ProcessFormVersion, WorkflowDefinition } from '../types/process'

interface DirectoryItem { id: number; name: string; code?: string }
const definitions = ref<WorkflowDefinition[]>([])
const formVersions = ref<ProcessFormVersion[]>([])
const users = ref<DirectoryItem[]>([])
const roles = ref<DirectoryItem[]>([])
const editorVisible = ref(false)
const previewVisible = ref(false)
const editingId = ref<number | null>(null)
const meta = reactive({ code: '', name: '', description: '' })
const dsl = ref<ProcessDsl>(emptyDsl())
const currentForm = computed(() => formVersions.value.find((version) => version.id === dsl.value.formVersionId))

function emptyDsl(): ProcessDsl {
  return {
    dslVersion: '1.0', processKey: 'NEW_PROCESS', name: '新流程', formVersionId: 0,
    nodes: [
      { id: 'start', type: 'START', name: '开始', position: { x: 100, y: 220 }, display: { color: '#67C23A' } },
      { id: 'end', type: 'END', name: '结束', position: { x: 520, y: 220 }, display: { color: '#F56C6C' } },
    ],
    edges: [{ id: 'edge_start_end', sourceNodeId: 'start', targetNodeId: 'end', label: '' }],
  }
}

async function load() {
  const [processResult, formResult, userResult, roleResult] = await Promise.all([
    http.get<ApiResponse<WorkflowDefinition[]>>('/admin/processes'),
    http.get<ApiResponse<FormDefinition[]>>('/admin/forms'),
    http.get<ApiResponse<DirectoryItem[]>>('/directory/users'),
    http.get<ApiResponse<DirectoryItem[]>>('/directory/roles'),
  ])
  definitions.value = processResult.data.data
  users.value = userResult.data.data
  roles.value = roleResult.data.data
  formVersions.value = formResult.data.data.flatMap((form) => form.versions
    .filter((version) => version.status === 'PUBLISHED')
    .map((version) => ({
      id: version.id,
      label: `${form.name} v${version.versionNo}`,
      fields: version.schema.fields,
    })))
}

function create() {
  editingId.value = null
  Object.assign(meta, { code: `PROCESS_${Date.now()}`, name: '新流程', description: '' })
  dsl.value = emptyDsl()
  dsl.value.processKey = meta.code
  dsl.value.name = meta.name
  dsl.value.formVersionId = formVersions.value[0]?.id || 0
  editorVisible.value = true
}

function edit(row: WorkflowDefinition) {
  editingId.value = row.id
  Object.assign(meta, { code: row.code, name: row.name, description: row.description || '' })
  dsl.value = structuredClone(row.dsl)
  editorVisible.value = true
}

function syncIdentity() {
  dsl.value = { ...dsl.value, processKey: meta.code, name: meta.name }
}

async function save() {
  syncIdentity()
  try {
    if (editingId.value) {
      await http.put(`/admin/processes/${editingId.value}`, {
        name: meta.name, description: meta.description, dsl: dsl.value,
      })
    } else {
      const result = await http.post<ApiResponse<WorkflowDefinition>>('/admin/processes', {
        code: meta.code, name: meta.name, description: meta.description, dsl: dsl.value,
      })
      editingId.value = result.data.data.id
    }
    ElMessage.success('流程草稿已保存')
    editorVisible.value = false
    await load()
  } catch (error: any) {
    ElMessage.error(error.response?.data?.message || '流程校验失败')
  }
}

async function preview() {
  syncIdentity()
  try {
    await http.post('/admin/processes/preview', dsl.value)
    previewVisible.value = true
  } catch (error: any) {
    ElMessage.error(error.response?.data?.message || '流程校验失败，无法预览')
  }
}

async function copy(row: WorkflowDefinition) {
  const codeResult = await ElMessageBox.prompt('输入新流程编码', '复制流程', {
    inputValue: `${row.code}_COPY`, inputPattern: /^[A-Z][A-Z0-9_]{1,63}$/,
  })
  const nameResult = await ElMessageBox.prompt('输入新流程名称', '复制流程', {
    inputValue: `${row.name} 副本`,
  })
  await http.post(`/admin/processes/${row.id}/copy`, {
    code: codeResult.value, name: nameResult.value, description: row.description,
  })
  ElMessage.success('流程已复制')
  await load()
}

async function importDsl() {
  const result = await ElMessageBox.prompt('粘贴完整流程 DSL JSON', '导入流程', {
    inputType: 'textarea',
    inputPlaceholder: '{ \"dslVersion\": \"1.0\", ... }',
  })
  try {
    const imported = JSON.parse(result.value) as ProcessDsl
    await http.post('/admin/processes/import', {
      code: imported.processKey, name: imported.name, description: 'JSON 导入', dsl: imported,
    })
    ElMessage.success('流程已导入')
    await load()
  } catch (error: any) {
    ElMessage.error(error.response?.data?.message || 'JSON 或流程 DSL 无效')
  }
}

async function exportDsl(row: WorkflowDefinition) {
  const response = await http.get(`/admin/processes/${row.id}/export`, { responseType: 'blob' })
  const url = URL.createObjectURL(response.data)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = `${row.code}.json`
  anchor.click()
  URL.revokeObjectURL(url)
}

async function createRevision(row: WorkflowDefinition) {
  await http.post(`/admin/processes/${row.id}/revision`)
  ElMessage.success('已从当前发布版本创建新修订草稿')
  await load()
}

onMounted(load)
</script>

<template>
  <section>
    <div class="page-heading form-page-heading">
      <div><h1>流程设计</h1><p>当前仅保存和验证 DAG 定义，不创建或执行流程实例。</p></div>
      <div>
        <el-button @click="importDsl">导入 JSON</el-button>
        <el-button type="primary" @click="create">新建流程</el-button>
      </div>
    </div>
    <el-table :data="definitions">
      <el-table-column prop="code" label="编码" />
      <el-table-column prop="name" label="名称" />
      <el-table-column prop="status" label="状态" />
      <el-table-column prop="formVersionId" label="表单版本 ID" />
      <el-table-column prop="updatedAt" label="更新时间" />
      <el-table-column label="操作" width="350"><template #default="{ row }">
        <el-button v-if="row.status === 'DRAFT'" link type="primary" @click="edit(row)">画布</el-button>
        <el-button v-else link type="primary" @click="createRevision(row)">新建修订</el-button>
        <el-button link type="success" @click="$router.push(`/admin/processes/${row.id}/validation`)">验证报告</el-button>
        <el-button link @click="copy(row)">复制</el-button>
        <el-button link @click="exportDsl(row)">导出 JSON</el-button>
      </template></el-table-column>
    </el-table>

    <el-dialog v-model="editorVisible" title="流程画布" fullscreen destroy-on-close>
      <div class="process-meta">
        <el-input v-model="meta.code" :disabled="Boolean(editingId)" placeholder="流程编码" @change="syncIdentity" />
        <el-input v-model="meta.name" placeholder="流程名称" @change="syncIdentity" />
        <el-input v-model="meta.description" placeholder="说明" />
        <el-select v-model="dsl.formVersionId" placeholder="关联已发布表单版本">
          <el-option v-for="version in formVersions" :key="version.id" :label="version.label" :value="version.id" />
        </el-select>
      </div>
      <ProcessCanvas v-model="dsl" :form-fields="currentForm?.fields || []" :users="users" :roles="roles" />
      <template #footer>
        <el-button @click="editorVisible = false">取消</el-button>
        <el-button @click="preview">校验并预览</el-button>
        <el-button type="primary" @click="save">保存草稿</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="previewVisible" title="流程预览" width="90%">
      <ProcessCanvas :model-value="dsl" :form-fields="currentForm?.fields || []" readonly
                     @update:model-value="dsl = $event" />
    </el-dialog>
  </section>
</template>
