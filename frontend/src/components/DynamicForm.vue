<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { http } from '../api/http'
import type { ApiResponse } from '../types/auth'
import type { FormSchema, FormValidationError } from '../types/form'
import { isFieldVisible, validateFormData } from '../form/validation'

const props = withDefaults(defineProps<{
  schema: FormSchema
  modelValue: Record<string, unknown>
  preview?: boolean
}>(), { preview: false })
const emit = defineEmits<{
  'update:modelValue': [value: Record<string, unknown>]
}>()
interface DirectoryItem { id: number; name: string }
const users = ref<DirectoryItem[]>([])
const departments = ref<DirectoryItem[]>([])
const errors = ref<FormValidationError[]>([])
const uploading = ref<string | null>(null)

const values = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value),
})

function update(key: string, value: unknown) {
  emit('update:modelValue', { ...values.value, [key]: value })
}

function errorFor(key: string) {
  return errors.value.find((error) => error.stableKey === key)?.message
}

function validate() {
  errors.value = validateFormData(props.schema, values.value)
  return errors.value.length === 0
}

async function upload(key: string, event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  uploading.value = key
  try {
    const data = new FormData()
    data.append('file', file)
    const response = await http.post<ApiResponse<{ id: string }>>('/form-files', data)
    update(key, response.data.data.id)
  } finally {
    uploading.value = null
  }
}

onMounted(async () => {
  if (props.preview) return
  const [userResult, departmentResult] = await Promise.all([
    http.get<ApiResponse<DirectoryItem[]>>('/directory/users'),
    http.get<ApiResponse<DirectoryItem[]>>('/directory/departments'),
  ]).catch(() => [null, null])
  if (userResult) users.value = userResult.data.data
  if (departmentResult) departments.value = departmentResult.data.data
})

defineExpose({ validate })
</script>

<template>
  <el-form label-position="top" class="dynamic-form">
    <template v-for="field in schema.fields" :key="field.stableKey">
      <el-form-item v-if="isFieldVisible(field.visibleWhen, values)"
                    :label="field.label" :required="field.required" :error="errorFor(field.stableKey)">
        <el-input v-if="field.type === 'TEXT'" :model-value="values[field.stableKey] as string"
                  :type="field.sensitive || field.masked ? 'password' : 'text'"
                  :placeholder="field.placeholder" @update:model-value="update(field.stableKey, $event)" />
        <el-input v-else-if="field.type === 'TEXTAREA'" :model-value="values[field.stableKey] as string"
                  type="textarea" :placeholder="field.placeholder"
                  @update:model-value="update(field.stableKey, $event)" />
        <el-input-number v-else-if="field.type === 'NUMBER'" :model-value="values[field.stableKey] as number"
                         :min="field.min" :max="field.max"
                         @update:model-value="update(field.stableKey, $event)" />
        <el-select v-else-if="field.type === 'SELECT'" :model-value="values[field.stableKey]"
                   :placeholder="field.placeholder" @update:model-value="update(field.stableKey, $event)">
          <el-option v-for="option in field.options" :key="option.value" :label="option.label" :value="option.value" />
        </el-select>
        <el-radio-group v-else-if="field.type === 'RADIO'" :model-value="values[field.stableKey]"
                        @update:model-value="update(field.stableKey, $event)">
          <el-radio v-for="option in field.options" :key="option.value" :value="option.value">{{ option.label }}</el-radio>
        </el-radio-group>
        <el-checkbox-group v-else-if="field.type === 'CHECKBOX'"
                           :model-value="(values[field.stableKey] || []) as unknown[]"
                           @update:model-value="update(field.stableKey, $event)">
          <el-checkbox v-for="option in field.options" :key="option.value" :value="option.value">{{ option.label }}</el-checkbox>
        </el-checkbox-group>
        <el-date-picker v-else-if="field.type === 'DATE'" :model-value="values[field.stableKey]"
                        type="date" value-format="YYYY-MM-DD"
                        @update:model-value="update(field.stableKey, $event)" />
        <el-date-picker v-else-if="field.type === 'DATETIME'" :model-value="values[field.stableKey]"
                        type="datetime" value-format="YYYY-MM-DDTHH:mm:ssZ"
                        @update:model-value="update(field.stableKey, $event)" />
        <div v-else-if="field.type === 'FILE'">
          <input type="file" :disabled="preview || uploading === field.stableKey"
                 :accept="field.allowedFileTypes?.join(',')" @change="upload(field.stableKey, $event)" />
          <el-tag v-if="values[field.stableKey]" type="success">文件已上传</el-tag>
        </div>
        <el-select v-else-if="field.type === 'USER_SELECTOR'" :model-value="values[field.stableKey]"
                   :disabled="preview" filterable @update:model-value="update(field.stableKey, $event)">
          <el-option v-for="item in users" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
        <el-select v-else-if="field.type === 'DEPARTMENT_SELECTOR'" :model-value="values[field.stableKey]"
                   :disabled="preview" filterable @update:model-value="update(field.stableKey, $event)">
          <el-option v-for="item in departments" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
      </el-form-item>
    </template>
  </el-form>
</template>
