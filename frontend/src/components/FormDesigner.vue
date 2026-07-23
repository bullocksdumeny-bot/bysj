<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import type { FieldType, FormFieldDefinition, FormSchema } from '../types/form'
import DynamicForm from './DynamicForm.vue'

const props = defineProps<{ modelValue: FormSchema }>()
const emit = defineEmits<{ 'update:modelValue': [schema: FormSchema] }>()
const selectedIndex = ref(0)
const previewData = ref<Record<string, unknown>>({})
const fieldTypes: { value: FieldType; label: string }[] = [
  ['TEXT', '单行文本'], ['TEXTAREA', '多行文本'], ['NUMBER', '数字'],
  ['SELECT', '下拉选择'], ['RADIO', '单选'], ['CHECKBOX', '多选'],
  ['DATE', '日期'], ['DATETIME', '日期时间'], ['FILE', '文件'],
  ['USER_SELECTOR', '用户选择'], ['DEPARTMENT_SELECTOR', '部门选择'],
].map(([value, label]) => ({ value: value as FieldType, label }))
const schema = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value),
})
const selected = computed(() => schema.value.fields[selectedIndex.value])
const supportsOptions = computed(() => ['SELECT', 'RADIO', 'CHECKBOX'].includes(selected.value?.type))

function mutate(callback: (copy: FormSchema) => void) {
  const copy = structuredClone(schema.value)
  callback(copy)
  schema.value = copy
}

function addField(type: FieldType) {
  mutate((copy) => copy.fields.push({
    stableKey: `field_${copy.fields.length + 1}`,
    label: fieldTypes.find((item) => item.value === type)?.label || type,
    type,
    required: false,
    options: ['SELECT', 'RADIO', 'CHECKBOX'].includes(type)
      ? [{ value: 'option1', label: '选项一' }] : [],
    sensitive: false,
    masked: false,
    exportable: true,
    allowedFileTypes: type === 'FILE' ? ['application/pdf', '.png', '.jpg'] : [],
    maxFileSize: type === 'FILE' ? 10485760 : undefined,
  }))
  selectedIndex.value = schema.value.fields.length - 1
}

function removeField(index: number) {
  mutate((copy) => copy.fields.splice(index, 1))
  selectedIndex.value = Math.max(0, Math.min(selectedIndex.value, schema.value.fields.length - 1))
}

function move(index: number, offset: number) {
  const target = index + offset
  if (target < 0 || target >= schema.value.fields.length) return
  mutate((copy) => {
    const [field] = copy.fields.splice(index, 1)
    copy.fields.splice(target, 0, field)
  })
  selectedIndex.value = target
}

function updateSelected(key: keyof FormFieldDefinition, value: unknown) {
  mutate((copy) => {
    ;(copy.fields[selectedIndex.value] as any)[key] = value
  })
}

function addOption() {
  mutate((copy) => {
    const options = copy.fields[selectedIndex.value].options ||= []
    options.push({ value: `option${options.length + 1}`, label: `选项${options.length + 1}` })
  })
}

function removeOption(index: number) {
  mutate((copy) => copy.fields[selectedIndex.value].options?.splice(index, 1))
}

watch(() => props.modelValue, () => {
  const defaults: Record<string, unknown> = {}
  props.modelValue.fields.forEach((field) => {
    if (field.defaultValue !== undefined) defaults[field.stableKey] = field.defaultValue
  })
  previewData.value = defaults
}, { immediate: true, deep: true })
</script>

<template>
  <div class="form-designer">
    <aside class="field-palette">
      <h3>字段类型</h3>
      <el-button v-for="item in fieldTypes" :key="item.value" plain @click="addField(item.value)">
        {{ item.label }}
      </el-button>
    </aside>
    <section class="field-canvas">
      <el-input :model-value="schema.title" placeholder="表单标题"
                @update:model-value="schema = { ...schema, title: $event }" />
      <el-input :model-value="schema.description" type="textarea" placeholder="表单说明"
                @update:model-value="schema = { ...schema, description: $event }" />
      <div v-for="(field, index) in schema.fields" :key="field.stableKey"
           class="designer-field" :class="{ selected: index === selectedIndex }"
           @click="selectedIndex = index">
        <span>{{ field.label }}</span><el-tag size="small">{{ field.type }}</el-tag>
        <div class="field-actions">
          <el-button link @click.stop="move(index, -1)">上移</el-button>
          <el-button link @click.stop="move(index, 1)">下移</el-button>
          <el-button link type="danger" @click.stop="removeField(index)">删除</el-button>
        </div>
      </div>
    </section>
    <aside v-if="selected" class="property-panel">
      <h3>字段属性</h3>
      <el-form label-position="top" size="small">
        <el-form-item label="稳定键"><el-input :model-value="selected.stableKey" @update:model-value="updateSelected('stableKey', $event)" /></el-form-item>
        <el-form-item label="标签"><el-input :model-value="selected.label" @update:model-value="updateSelected('label', $event)" /></el-form-item>
        <el-form-item label="占位提示"><el-input :model-value="selected.placeholder" @update:model-value="updateSelected('placeholder', $event)" /></el-form-item>
        <el-form-item v-if="selected.type !== 'FILE'" label="默认值">
          <el-input-number v-if="['NUMBER', 'USER_SELECTOR', 'DEPARTMENT_SELECTOR'].includes(selected.type)"
                           :model-value="selected.defaultValue as number"
                           @update:model-value="updateSelected('defaultValue', $event)" />
          <el-select v-else-if="['SELECT', 'RADIO'].includes(selected.type)"
                     :model-value="selected.defaultValue"
                     @update:model-value="updateSelected('defaultValue', $event)">
            <el-option v-for="option in selected.options" :key="option.value" :label="option.label" :value="option.value" />
          </el-select>
          <el-select v-else-if="selected.type === 'CHECKBOX'" :model-value="selected.defaultValue || []" multiple
                     @update:model-value="updateSelected('defaultValue', $event)">
            <el-option v-for="option in selected.options" :key="option.value" :label="option.label" :value="option.value" />
          </el-select>
          <el-date-picker v-else-if="selected.type === 'DATE'" :model-value="selected.defaultValue"
                          value-format="YYYY-MM-DD" @update:model-value="updateSelected('defaultValue', $event)" />
          <el-date-picker v-else-if="selected.type === 'DATETIME'" :model-value="selected.defaultValue"
                          type="datetime" value-format="YYYY-MM-DDTHH:mm:ssZ"
                          @update:model-value="updateSelected('defaultValue', $event)" />
          <el-input v-else :model-value="selected.defaultValue as string"
                    @update:model-value="updateSelected('defaultValue', $event)" />
        </el-form-item>
        <el-form-item label="最小值"><el-input-number :model-value="selected.min" @update:model-value="updateSelected('min', $event)" /></el-form-item>
        <el-form-item label="最大值"><el-input-number :model-value="selected.max" @update:model-value="updateSelected('max', $event)" /></el-form-item>
        <el-form-item label="最小长度"><el-input-number :model-value="selected.minLength" :min="0" @update:model-value="updateSelected('minLength', $event)" /></el-form-item>
        <el-form-item label="最大长度"><el-input-number :model-value="selected.maxLength" :min="0" @update:model-value="updateSelected('maxLength', $event)" /></el-form-item>
        <el-form-item label="正则表达式"><el-input :model-value="selected.regex" @update:model-value="updateSelected('regex', $event)" /></el-form-item>
        <el-form-item label="显示条件字段">
          <el-select :model-value="selected.visibleWhen?.fieldKey" clearable
                     @update:model-value="updateSelected('visibleWhen', $event ? { fieldKey: $event, operator: 'EQUALS', value: '' } : undefined)">
            <el-option v-for="field in schema.fields.filter(item => item.stableKey !== selected.stableKey)"
                       :key="field.stableKey" :label="field.label" :value="field.stableKey" />
          </el-select>
        </el-form-item>
        <template v-if="selected.visibleWhen">
          <el-form-item label="条件操作">
            <el-select :model-value="selected.visibleWhen.operator"
                       @update:model-value="updateSelected('visibleWhen', { ...selected.visibleWhen!, operator: $event })">
              <el-option label="等于" value="EQUALS" /><el-option label="不等于" value="NOT_EQUALS" />
              <el-option label="非空" value="NOT_EMPTY" />
            </el-select>
          </el-form-item>
          <el-form-item v-if="selected.visibleWhen.operator !== 'NOT_EMPTY'" label="条件值">
            <el-input :model-value="selected.visibleWhen.value as string"
                      @update:model-value="updateSelected('visibleWhen', { ...selected.visibleWhen!, value: $event })" />
          </el-form-item>
        </template>
        <div class="switch-row">
          <el-switch :model-value="selected.required" active-text="必填" @update:model-value="updateSelected('required', $event)" />
          <el-switch :model-value="selected.sensitive" active-text="敏感" @update:model-value="updateSelected('sensitive', $event)" />
          <el-switch :model-value="selected.masked" active-text="始终脱敏" @update:model-value="updateSelected('masked', $event)" />
          <el-switch :model-value="selected.exportable" active-text="可导出" @update:model-value="updateSelected('exportable', $event)" />
        </div>
        <template v-if="supportsOptions">
          <h4>选项</h4>
          <div v-for="(option, index) in selected.options" :key="index" class="option-row">
            <el-input :model-value="option.value" placeholder="值"
                      @update:model-value="mutate(copy => copy.fields[selectedIndex].options![index].value = $event)" />
            <el-input :model-value="option.label" placeholder="显示名"
                      @update:model-value="mutate(copy => copy.fields[selectedIndex].options![index].label = $event)" />
            <el-button link type="danger" @click="removeOption(index)">删</el-button>
          </div>
          <el-button link @click="addOption">添加选项</el-button>
        </template>
        <template v-if="selected.type === 'FILE'">
          <el-form-item label="允许类型（逗号分隔）">
            <el-input :model-value="selected.allowedFileTypes?.join(',')"
                      @update:model-value="updateSelected('allowedFileTypes', $event.split(',').map((item: string) => item.trim()).filter(Boolean))" />
          </el-form-item>
          <el-form-item label="最大字节数"><el-input-number :model-value="selected.maxFileSize" :min="1" @update:model-value="updateSelected('maxFileSize', $event)" /></el-form-item>
        </template>
      </el-form>
    </aside>
    <section class="preview-panel">
      <h3>实时预览</h3>
      <DynamicForm v-model="previewData" :schema="schema" preview />
    </section>
  </div>
</template>
