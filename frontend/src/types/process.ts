import type { FormFieldDefinition, FormSchema } from './form'

export type ProcessNodeType = 'START' | 'APPROVAL' | 'CONDITION' | 'ACTION' | 'CC' | 'END'
export type AssigneeRuleType = 'SPECIFIED_USER' | 'SPECIFIED_ROLE' | 'APPLICANT_DEPARTMENT_LEADER'
export type ConditionOperator = 'eq' | 'neq' | 'gt' | 'gte' | 'lt' | 'lte' | 'contains' | 'not_contains' | 'in'

export interface ProcessNode {
  id: string
  type: ProcessNodeType
  name: string
  position: { x: number; y: number }
  assigneeRule?: { type: AssigneeRuleType; value?: string }
  timeLimitMinutes?: number
  display?: { description?: string; color?: string; icon?: string }
}
export interface ProcessEdge {
  id: string
  sourceNodeId: string
  targetNodeId: string
  label?: string
  condition?: { fieldKey: string; operator: ConditionOperator; value: unknown }
  defaultBranch?: boolean
}
export interface ProcessDsl {
  dslVersion: '1.0'
  processKey: string
  name: string
  formVersionId: number
  nodes: ProcessNode[]
  edges: ProcessEdge[]
}
export interface WorkflowDefinition {
  id: number
  code: string
  name: string
  description?: string
  formVersionId: number
  status: 'DRAFT' | 'READY_FOR_TEST' | 'TEST_PASSED' | 'PENDING_REVIEW' | 'PUBLISHED' | 'DISABLED'
  lifecycleStatus?: 'DRAFT' | 'READY_FOR_TEST' | 'TEST_PASSED' | 'PENDING_REVIEW' | 'PUBLISHED' | 'DISABLED'
  activeVersionId?: number
  dsl: ProcessDsl
  updatedAt?: string
  version: number
}

export interface PublishedProcess {
  definitionId: number
  processVersionId: number
  versionNo: number
  code: string
  name: string
  description?: string
  formVersionId: number
  formSchema: FormSchema
}

export interface RuntimeHistory {
  id: number
  roundNumber: number
  taskInstanceId?: number
  eventType: string
  fromNodeId?: string
  toNodeId?: string
  actorUserId?: number
  detail: Record<string, unknown>
  occurredAt: string
}

export interface RuntimeFormRevision {
  id: number
  revisionNumber: number
  submissionType: 'INITIAL' | 'RESUBMISSION'
  sourceTaskId?: number
  formVersionId: number
  createdBy: number
  createdAt: string
  checksum?: string
  data: Record<string, unknown>
}

export interface RuntimeInstance {
  id: number
  processDefinitionId: number
  processVersionId: number
  processVersionNo: number
  formVersionId: number
  applicantUserId: number
  currentRound: number
  currentFormRevisionId: number
  processName: string
  status: 'RUNNING' | 'WAITING_RESUBMISSION' | 'REJECTED' | 'COMPLETED'
  currentNodeId?: string
  currentNodeName?: string
  formData: Record<string, unknown>
  startedAt: string
  completedAt?: string
  formRevisions: RuntimeFormRevision[]
  history: RuntimeHistory[]
}

export interface RuntimeTask {
  id: number
  processInstanceId: number
  roundNumber: number
  processName: string
  nodeId: string
  nodeName: string
  nodeType: 'APPROVAL' | 'ACTION'
  status: string
  createdAt: string
}
export type ValidationSeverity = 'ERROR' | 'WARNING'
export type ValidationObjectType = 'PROCESS' | 'NODE' | 'EDGE' | 'FIELD' | 'ASSIGNEE'
export interface ValidationIssue {
  code: string
  severity: ValidationSeverity
  objectType: ValidationObjectType
  objectId: string
  message: string
  suggestion?: string
}
export interface ValidationReport {
  processKey: string
  validatedAt: string
  issues: ValidationIssue[]
  errorCount: number
  warningCount: number
  publishable: boolean
}
export interface ProcessFormVersion {
  id: number
  label: string
  fields: FormFieldDefinition[]
}
