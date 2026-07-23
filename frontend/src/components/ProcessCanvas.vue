<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import type { FieldType, FormFieldDefinition } from '../types/form'
import type {
  AssigneeRuleType, ConditionOperator, ProcessDsl, ProcessEdge, ProcessNode, ProcessNodeType, ValidationIssue,
} from '../types/process'
import { issueSeverityFor } from '../process/validation'

interface SelectItem { id: number | string; name: string; code?: string }
const props = withDefaults(defineProps<{
  modelValue: ProcessDsl
  formFields: FormFieldDefinition[]
  users?: SelectItem[]
  roles?: SelectItem[]
  readonly?: boolean
  validationIssues?: ValidationIssue[]
  focusObject?: { type: 'NODE' | 'EDGE'; id: string } | null
}>(), { users: () => [], roles: () => [], readonly: false, validationIssues: () => [], focusObject: null })
const emit = defineEmits<{ 'update:modelValue': [dsl: ProcessDsl] }>()
const canvas = ref<HTMLElement | null>(null)
const selectedNodeId = ref<string | null>(null)
const selectedEdgeId = ref<string | null>(null)
const connectSourceId = ref<string | null>(null)
const nodeTypes: { type: ProcessNodeType; label: string; color: string }[] = [
  { type: 'START', label: '开始', color: '#67C23A' },
  { type: 'APPROVAL', label: '审批', color: '#409EFF' },
  { type: 'CONDITION', label: '条件网关', color: '#E6A23C' },
  { type: 'ACTION', label: '人工办理', color: '#7B61FF' },
  { type: 'CC', label: '抄送', color: '#909399' },
  { type: 'END', label: '结束', color: '#F56C6C' },
]
const selectedNode = computed(() => props.modelValue.nodes.find((node) => node.id === selectedNodeId.value))
const selectedEdge = computed(() => props.modelValue.edges.find((edge) => edge.id === selectedEdgeId.value))
const selectedConditionField = computed(() =>
  props.formFields.find((field) => field.stableKey === selectedEdge.value?.condition?.fieldKey))
const nodeIssueSeverity = (id: string) => issueSeverityFor(props.validationIssues, ['NODE', 'ASSIGNEE'], id)
const edgeIssueSeverity = (id: string) => issueSeverityFor(props.validationIssues, ['EDGE'], id)

function change(mutator: (dsl: ProcessDsl) => void) {
  const copy = structuredClone(props.modelValue)
  mutator(copy)
  emit('update:modelValue', copy)
}

function dragType(event: DragEvent, type: ProcessNodeType) {
  if (!props.readonly) event.dataTransfer?.setData('process-node-type', type)
}

function drop(event: DragEvent) {
  if (props.readonly || !canvas.value) return
  const type = event.dataTransfer?.getData('process-node-type') as ProcessNodeType
  if (!type) return
  if ((type === 'START') && props.modelValue.nodes.some((node) => node.type === type)) return
  const rect = canvas.value.getBoundingClientRect()
  const id = `${type.toLowerCase()}_${crypto.randomUUID().slice(0, 8)}`
  const meta = nodeTypes.find((item) => item.type === type)!
  change((dsl) => dsl.nodes.push({
    id, type, name: meta.label,
    position: { x: Math.max(0, event.clientX - rect.left - 70), y: Math.max(0, event.clientY - rect.top - 32) },
    assigneeRule: ['APPROVAL', 'ACTION'].includes(type)
      ? { type: 'APPLICANT_DEPARTMENT_LEADER' } : undefined,
    display: { color: meta.color },
  }))
  selectedNodeId.value = id
}

function moveNode(event: DragEvent, id: string) {
  if (props.readonly || !canvas.value) return
  const rect = canvas.value.getBoundingClientRect()
  change((dsl) => {
    const node = dsl.nodes.find((item) => item.id === id)!
    node.position = {
      x: Math.max(0, Math.min(1860, event.clientX - rect.left - 70)),
      y: Math.max(0, Math.min(900, event.clientY - rect.top - 32)),
    }
  })
}

function nodeClick(node: ProcessNode) {
  if (props.readonly) return
  if (connectSourceId.value) {
    if (connectSourceId.value !== node.id
      && !props.modelValue.edges.some((edge) => edge.sourceNodeId === connectSourceId.value && edge.targetNodeId === node.id)) {
      const source = props.modelValue.nodes.find((item) => item.id === connectSourceId.value)!
      const firstField = props.formFields[0]
      change((dsl) => dsl.edges.push({
        id: `edge_${crypto.randomUUID().slice(0, 8)}`,
        sourceNodeId: source.id,
        targetNodeId: node.id,
        label: '',
        defaultBranch: false,
        condition: source.type === 'CONDITION' && firstField
          ? { fieldKey: firstField.stableKey, operator: operatorsFor(firstField.type)[0], value: defaultConditionValue(firstField) }
          : undefined,
      }))
    }
    connectSourceId.value = null
    return
  }
  selectedNodeId.value = node.id
  selectedEdgeId.value = null
}

function beginConnect() {
  if (selectedNode.value) connectSourceId.value = selectedNode.value.id
}

function selectEdge(edge: ProcessEdge) {
  if (props.readonly) return
  selectedEdgeId.value = edge.id
  selectedNodeId.value = null
}

function removeSelected() {
  if (selectedNodeId.value) {
    const id = selectedNodeId.value
    change((dsl) => {
      dsl.nodes = dsl.nodes.filter((node) => node.id !== id)
      dsl.edges = dsl.edges.filter((edge) => edge.sourceNodeId !== id && edge.targetNodeId !== id)
    })
    selectedNodeId.value = null
  } else if (selectedEdgeId.value) {
    const id = selectedEdgeId.value
    change((dsl) => { dsl.edges = dsl.edges.filter((edge) => edge.id !== id) })
    selectedEdgeId.value = null
  }
}

function updateNode(key: keyof ProcessNode, value: unknown) {
  change((dsl) => { (dsl.nodes.find((node) => node.id === selectedNodeId.value)! as any)[key] = value })
}

function updateEdge(key: keyof ProcessEdge, value: unknown) {
  change((dsl) => { (dsl.edges.find((edge) => edge.id === selectedEdgeId.value)! as any)[key] = value })
}

function updateCondition(key: 'fieldKey' | 'operator' | 'value', value: unknown) {
  change((dsl) => {
    const edge = dsl.edges.find((item) => item.id === selectedEdgeId.value)!
    if (!edge.condition) return
    ;(edge.condition as any)[key] = value
    if (key === 'fieldKey') {
      const field = props.formFields.find((item) => item.stableKey === value)!
      edge.condition.operator = operatorsFor(field.type)[0]
      edge.condition.value = defaultConditionValue(field)
    } else if (key === 'operator') {
      if (value === 'in' && !Array.isArray(edge.condition.value)) {
        edge.condition.value = edge.condition.value === '' ? [] : [edge.condition.value]
      } else if (value !== 'in' && Array.isArray(edge.condition.value)) {
        edge.condition.value = edge.condition.value[0] ?? ''
      }
    }
  })
}

function updateAssignee(type: AssigneeRuleType, value?: string) {
  updateNode('assigneeRule', { type, value: type === 'APPLICANT_DEPARTMENT_LEADER' ? undefined : value })
}

function operatorsFor(type: FieldType): ConditionOperator[] {
  if (type === 'NUMBER' || type === 'DATE' || type === 'DATETIME') return ['eq', 'neq', 'gt', 'gte', 'lt', 'lte']
  if (type === 'TEXT' || type === 'TEXTAREA') return ['eq', 'neq', 'contains']
  if (type === 'SELECT' || type === 'RADIO') return ['eq', 'neq', 'in']
  if (type === 'CHECKBOX') return ['contains', 'not_contains']
  return ['eq', 'neq']
}

function defaultConditionValue(field: FormFieldDefinition): unknown {
  if (field.type === 'NUMBER' || field.type === 'USER_SELECTOR' || field.type === 'DEPARTMENT_SELECTOR') return 0
  if (field.type === 'SELECT' || field.type === 'RADIO' || field.type === 'CHECKBOX') return field.options?.[0]?.value || ''
  return ''
}

function point(nodeId: string) {
  const node = props.modelValue.nodes.find((item) => item.id === nodeId)
  return node ? { x: node.position.x + 70, y: node.position.y + 32 } : { x: 0, y: 0 }
}

watch(() => props.focusObject, (focus) => {
  if (!focus) return
  if (focus.type === 'NODE') {
    selectedNodeId.value = focus.id
    selectedEdgeId.value = null
  } else {
    selectedEdgeId.value = focus.id
    selectedNodeId.value = null
  }
}, { deep: true })
</script>

<template>
  <div class="process-designer-shell">
    <aside v-if="!readonly" class="process-palette">
      <h3>节点</h3>
      <div v-for="item in nodeTypes" :key="item.type" class="palette-node" draggable="true"
           :style="{ borderColor: item.color }" @dragstart="dragType($event, item.type)">
        {{ item.label }}
      </div>
      <el-alert title="先选择节点，再点“开始连线”，最后点击目标节点。" type="info" :closable="false" />
    </aside>
    <section ref="canvas" class="process-canvas" @dragover.prevent @drop="drop">
      <svg class="process-edges" width="2000" height="1000">
        <defs><marker id="arrow" viewBox="0 0 10 10" refX="8" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse"><path d="M 0 0 L 10 5 L 0 10 z" fill="#64748b" /></marker></defs>
        <g v-for="edge in modelValue.edges" :key="edge.id" @click.stop="selectEdge(edge)">
          <line :x1="point(edge.sourceNodeId).x" :y1="point(edge.sourceNodeId).y"
                :x2="point(edge.targetNodeId).x" :y2="point(edge.targetNodeId).y"
                stroke="transparent" stroke-width="14" />
          <line :x1="point(edge.sourceNodeId).x" :y1="point(edge.sourceNodeId).y"
                :x2="point(edge.targetNodeId).x" :y2="point(edge.targetNodeId).y"
                :stroke="edgeIssueSeverity(edge.id) === 'error' ? '#f56c6c'
                  : edgeIssueSeverity(edge.id) === 'warning' ? '#e6a23c'
                    : selectedEdgeId === edge.id ? '#409eff' : '#64748b'"
                :stroke-width="edgeIssueSeverity(edge.id) ? 4 : 2"
                marker-end="url(#arrow)" />
          <text :x="(point(edge.sourceNodeId).x + point(edge.targetNodeId).x) / 2"
                :y="(point(edge.sourceNodeId).y + point(edge.targetNodeId).y) / 2 - 6"
                text-anchor="middle">{{ edge.label }}</text>
        </g>
      </svg>
      <div v-for="node in modelValue.nodes" :key="node.id" class="process-node"
           :class="{ selected: selectedNodeId === node.id, connecting: connectSourceId === node.id,
                     'validation-error': nodeIssueSeverity(node.id) === 'error',
                     'validation-warning': nodeIssueSeverity(node.id) === 'warning' }"
           :style="{ left: `${node.position.x}px`, top: `${node.position.y}px`, borderColor: node.display?.color }"
           :draggable="!readonly" @dragend="moveNode($event, node.id)" @click.stop="nodeClick(node)">
        <strong>{{ node.name }}</strong><small>{{ node.type }}</small>
      </div>
    </section>
    <aside v-if="!readonly" class="process-properties">
      <template v-if="selectedNode">
        <h3>节点属性</h3>
        <el-form label-position="top" size="small">
          <el-form-item label="节点 ID"><el-input :model-value="selectedNode.id" disabled /></el-form-item>
          <el-form-item label="名称"><el-input :model-value="selectedNode.name" @update:model-value="updateNode('name', $event)" /></el-form-item>
          <el-form-item label="说明"><el-input :model-value="selectedNode.display?.description"
                                               @update:model-value="updateNode('display', { ...selectedNode.display, description: $event })" /></el-form-item>
          <el-form-item label="颜色"><el-color-picker :model-value="selectedNode.display?.color"
                                                       @update:model-value="updateNode('display', { ...selectedNode.display, color: $event })" /></el-form-item>
          <el-form-item v-if="!['START', 'END'].includes(selectedNode.type)" label="时限（分钟）">
            <el-input-number :model-value="selectedNode.timeLimitMinutes" :min="1"
                             @update:model-value="updateNode('timeLimitMinutes', $event)" />
          </el-form-item>
          <template v-if="['APPROVAL', 'ACTION', 'CC'].includes(selectedNode.type)">
            <el-form-item label="办理人规则">
              <el-select :model-value="selectedNode.assigneeRule?.type"
                         @update:model-value="updateAssignee($event)">
                <el-option label="指定用户" value="SPECIFIED_USER" />
                <el-option label="指定角色" value="SPECIFIED_ROLE" />
                <el-option label="申请人所在部门负责人" value="APPLICANT_DEPARTMENT_LEADER" />
              </el-select>
            </el-form-item>
            <el-form-item v-if="selectedNode.assigneeRule?.type === 'SPECIFIED_USER'" label="用户">
              <el-select :model-value="selectedNode.assigneeRule.value"
                         @update:model-value="updateAssignee('SPECIFIED_USER', String($event))">
                <el-option v-for="item in users" :key="item.id" :label="item.name" :value="String(item.id)" />
              </el-select>
            </el-form-item>
            <el-form-item v-if="selectedNode.assigneeRule?.type === 'SPECIFIED_ROLE'" label="角色">
              <el-select :model-value="selectedNode.assigneeRule.value"
                         @update:model-value="updateAssignee('SPECIFIED_ROLE', $event)">
                <el-option v-for="item in roles" :key="item.id" :label="item.name" :value="item.code" />
              </el-select>
            </el-form-item>
          </template>
        </el-form>
        <el-button type="primary" @click="beginConnect">开始连线</el-button>
        <el-button type="danger" @click="removeSelected">删除节点</el-button>
      </template>
      <template v-else-if="selectedEdge">
        <h3>连线属性</h3>
        <el-form label-position="top" size="small">
          <el-form-item label="名称"><el-input :model-value="selectedEdge.label" @update:model-value="updateEdge('label', $event)" /></el-form-item>
          <el-form-item label="默认分支">
            <el-switch :model-value="Boolean(selectedEdge.defaultBranch)"
                       @update:model-value="change((dsl) => {
                         const edge = dsl.edges.find((item) => item.id === selectedEdgeId)!
                         edge.defaultBranch = Boolean($event)
                         if (edge.defaultBranch) edge.condition = undefined
                         else if (!edge.condition && formFields[0]) edge.condition = {
                           fieldKey: formFields[0].stableKey,
                           operator: operatorsFor(formFields[0].type)[0],
                           value: defaultConditionValue(formFields[0])
                         }
                       })" />
          </el-form-item>
          <template v-if="selectedEdge.condition && !selectedEdge.defaultBranch">
            <el-form-item label="条件字段"><el-select :model-value="selectedEdge.condition.fieldKey" @update:model-value="updateCondition('fieldKey', $event)">
              <el-option v-for="field in formFields" :key="field.stableKey" :label="field.label" :value="field.stableKey" />
            </el-select></el-form-item>
            <el-form-item label="运算符"><el-select :model-value="selectedEdge.condition.operator" @update:model-value="updateCondition('operator', $event)">
              <el-option v-for="operator in operatorsFor(selectedConditionField!.type)" :key="operator" :label="operator" :value="operator" />
            </el-select></el-form-item>
            <el-form-item label="比较值">
              <el-input-number v-if="['NUMBER', 'USER_SELECTOR', 'DEPARTMENT_SELECTOR'].includes(selectedConditionField?.type || '')"
                               :model-value="selectedEdge.condition.value as number"
                               @update:model-value="updateCondition('value', $event)" />
              <el-select v-else-if="['SELECT', 'RADIO', 'CHECKBOX'].includes(selectedConditionField?.type || '')"
                         :model-value="selectedEdge.condition.value"
                         :multiple="selectedEdge.condition.operator === 'in'"
                         @update:model-value="updateCondition('value', $event)">
                <el-option v-for="option in selectedConditionField?.options" :key="option.value" :label="option.label" :value="option.value" />
              </el-select>
              <el-input v-else :model-value="selectedEdge.condition.value as string" @update:model-value="updateCondition('value', $event)" />
            </el-form-item>
          </template>
        </el-form>
        <el-button type="danger" @click="removeSelected">删除连线</el-button>
      </template>
      <el-empty v-else description="选择节点或连线" />
    </aside>
  </div>
</template>
