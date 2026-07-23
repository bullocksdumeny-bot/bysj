export type FieldType =
  | 'TEXT' | 'TEXTAREA' | 'NUMBER' | 'SELECT' | 'RADIO' | 'CHECKBOX'
  | 'DATE' | 'DATETIME' | 'FILE' | 'USER_SELECTOR' | 'DEPARTMENT_SELECTOR'

export interface FieldOption { value: string; label: string }
export interface VisibleWhen {
  fieldKey: string
  operator: 'EQUALS' | 'NOT_EQUALS' | 'IN' | 'NOT_EMPTY'
  value?: unknown
}
export interface FormFieldDefinition {
  stableKey: string
  label: string
  type: FieldType
  required: boolean
  defaultValue?: unknown
  placeholder?: string
  options?: FieldOption[]
  min?: number
  max?: number
  minLength?: number
  maxLength?: number
  regex?: string
  visibleWhen?: VisibleWhen
  sensitive: boolean
  masked: boolean
  exportable: boolean
  allowedFileTypes?: string[]
  maxFileSize?: number
}
export interface FormSchema {
  title: string
  description?: string
  fields: FormFieldDefinition[]
}
export interface FormVersion {
  id: number
  versionNo: number
  status: 'DRAFT' | 'PUBLISHED'
  schema: FormSchema
  createdAt?: string
  publishedAt?: string
}
export interface FormDefinition {
  id: number
  code: string
  name: string
  description?: string
  status: 'DRAFT' | 'PUBLISHED' | 'DISABLED'
  activeVersionId?: number
  versions: FormVersion[]
}
export interface PublishedForm {
  id: number
  code: string
  name: string
  description?: string
  versionId: number
  versionNo: number
  schema: FormSchema
}
export interface FormValidationError {
  stableKey: string
  code: string
  message: string
}

