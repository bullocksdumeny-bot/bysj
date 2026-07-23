<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http } from '../api/http'
import FormDesigner from '../components/FormDesigner.vue'
import type { ApiResponse } from '../types/auth'
import type { FormDefinition, FormSchema } from '../types/form'

const definitions = ref<FormDefinition[]>([])
const editorVisible = ref(false)
const editingId = ref<number | null>(null)
const meta = reactive({ code: '', name: '', description: '' })
const schema = ref<FormSchema>({ title: '新申请表', description: '', fields: [] })

async function load() {
  definitions.value = (await http.get<ApiResponse<FormDefinition[]>>('/admin/forms')).data.data
}

function create() {
  editingId.value = null
  Object.assign(meta, { code: '', name: '', description: '' })
  schema.value = { title: '新申请表', description: '', fields: [] }
  editorVisible.value = true
}

async function edit(row: FormDefinition) {
  let current = row
  const draft = current.versions.find((version) => version.status === 'DRAFT')
  if (!draft) {
    current = (await http.post<ApiResponse<FormDefinition>>(`/admin/forms/${row.id}/revisions`)).data.data
  }
  const editable = current.versions.find((version) => version.status === 'DRAFT')!
  editingId.value = current.id
  Object.assign(meta, { code: current.code, name: current.name, description: current.description || '' })
  schema.value = structuredClone(editable.schema)
  editorVisible.value = true
  await load()
}

async function save() {
  if (!meta.code || !meta.name || !schema.value.title || schema.value.fields.length === 0) {
    ElMessage.warning('请填写编码、名称、标题并至少添加一个字段')
    return
  }
  if (editingId.value) {
    await http.put(`/admin/forms/${editingId.value}/draft`, {
      name: meta.name, description: meta.description, schema: schema.value,
    })
  } else {
    const result = await http.post<ApiResponse<FormDefinition>>('/admin/forms', {
      code: meta.code, name: meta.name, description: meta.description, schema: schema.value,
    })
    editingId.value = result.data.data.id
  }
  ElMessage.success('草稿已保存')
  editorVisible.value = false
  await load()
}

async function publish(row: FormDefinition) {
  await ElMessageBox.confirm('发布后该版本不可原地修改，确认发布？', '发布表单')
  await http.post(`/admin/forms/${row.id}/publish`)
  ElMessage.success('表单已发布')
  await load()
}

async function disable(row: FormDefinition) {
  await http.post(`/admin/forms/${row.id}/disable`)
  ElMessage.success('表单已停用')
  await load()
}

onMounted(load)
</script>

<template>
  <section>
    <div class="page-heading form-page-heading">
      <div><h1>动态表单</h1><p>配置字段、规则和安全属性，发布后供学生填写。</p></div>
      <el-button v-permission="'form:definition:write'" type="primary" @click="create">新建表单</el-button>
    </div>
    <el-table :data="definitions">
      <el-table-column prop="code" label="编码" />
      <el-table-column prop="name" label="名称" />
      <el-table-column prop="status" label="状态" />
      <el-table-column label="版本">
        <template #default="{ row }">{{ row.versions.map((item: any) => `v${item.versionNo} ${item.status}`).join(' / ') }}</template>
      </el-table-column>
      <el-table-column label="操作" width="260">
        <template #default="{ row }">
          <el-button v-permission="'form:definition:write'" link type="primary" @click="edit(row)">设计</el-button>
          <el-button v-if="row.versions.some((item: any) => item.status === 'DRAFT')"
                     v-permission="'form:definition:publish'" link type="success" @click="publish(row)">发布</el-button>
          <el-button v-if="row.status === 'PUBLISHED'" v-permission="'form:definition:publish'"
                     link type="warning" @click="disable(row)">停用</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="editorVisible" title="表单设计器" fullscreen destroy-on-close>
      <div class="form-meta">
        <el-input v-model="meta.code" :disabled="Boolean(editingId)" placeholder="稳定编码，如 LEAVE_APPLICATION" />
        <el-input v-model="meta.name" placeholder="表单名称" />
        <el-input v-model="meta.description" placeholder="表单说明" />
      </div>
      <FormDesigner v-model="schema" />
      <template #footer>
        <el-button @click="editorVisible = false">取消</el-button>
        <el-button type="primary" @click="save">保存草稿</el-button>
      </template>
    </el-dialog>
  </section>
</template>

