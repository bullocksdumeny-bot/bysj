import type { FormFieldDefinition, FormSchema, FormValidationError, VisibleWhen } from '../types/form'

function empty(value: unknown): boolean {
  return value === null || value === undefined || value === ''
    || (Array.isArray(value) && value.length === 0)
}

function equal(a: unknown, b: unknown) {
  return JSON.stringify(a) === JSON.stringify(b)
}

export function isFieldVisible(condition: VisibleWhen | undefined, values: Record<string, unknown>) {
  if (!condition) return true
  const actual = values[condition.fieldKey]
  if (condition.operator === 'EQUALS') return equal(actual, condition.value)
  if (condition.operator === 'NOT_EQUALS') return !equal(actual, condition.value)
  if (condition.operator === 'IN') return Array.isArray(condition.value)
    && condition.value.some((candidate) => equal(candidate, actual))
  return !empty(actual)
}

export function validateFormData(schema: FormSchema, values: Record<string, unknown>): FormValidationError[] {
  const errors: FormValidationError[] = []
  const add = (field: FormFieldDefinition, code: string, message: string) =>
    errors.push({ stableKey: field.stableKey, code, message })
  const knownKeys = new Set(schema.fields.map((field) => field.stableKey))
  Object.keys(values).filter((key) => !knownKeys.has(key))
    .forEach((key) => errors.push({ stableKey: key, code: 'UNKNOWN_FIELD', message: 'Unknown field' }))
  for (const field of schema.fields) {
    if (!isFieldVisible(field.visibleWhen, values)) continue
    const value = empty(values[field.stableKey]) ? field.defaultValue : values[field.stableKey]
    if (empty(value)) {
      if (field.required) add(field, 'REQUIRED', `${field.label} is required`)
      continue
    }
    if (field.type === 'TEXT' || field.type === 'TEXTAREA') {
      if (typeof value !== 'string') add(field, 'TYPE', `Value has the wrong type for ${field.type}`)
      else {
        if (field.minLength !== undefined && value.length < field.minLength) add(field, 'MIN_LENGTH', `Minimum length is ${field.minLength}`)
        if (field.maxLength !== undefined && value.length > field.maxLength) add(field, 'MAX_LENGTH', `Maximum length is ${field.maxLength}`)
        if (field.regex) {
          try { if (!new RegExp(`^(?:${field.regex})$`).test(value)) add(field, 'REGEX', 'Value does not match the required format') }
          catch { add(field, 'REGEX', 'Value does not match the required format') }
        }
      }
    } else if (field.type === 'NUMBER') {
      if (typeof value !== 'number' || Number.isNaN(value)) add(field, 'TYPE', 'Value has the wrong type for NUMBER')
      else {
        if (field.min !== undefined && value < field.min) add(field, 'MIN', `Minimum value is ${field.min}`)
        if (field.max !== undefined && value > field.max) add(field, 'MAX', `Maximum value is ${field.max}`)
      }
    } else if (field.type === 'SELECT' || field.type === 'RADIO') {
      if (typeof value !== 'string') add(field, 'TYPE', `Value has the wrong type for ${field.type}`)
      else if (!(field.options || []).some((option) => option.value === value)) add(field, 'OPTION', 'Value is not an allowed option')
    } else if (field.type === 'CHECKBOX') {
      if (!Array.isArray(value)) add(field, 'TYPE', 'Value has the wrong type for CHECKBOX')
      else if (value.some((item) => typeof item !== 'string' || !(field.options || []).some((option) => option.value === item))) {
        add(field, 'OPTION', 'Contains an invalid option')
      } else {
        if (field.minLength !== undefined && value.length < field.minLength) add(field, 'MIN_LENGTH', `Select at least ${field.minLength}`)
        if (field.maxLength !== undefined && value.length > field.maxLength) add(field, 'MAX_LENGTH', `Select at most ${field.maxLength}`)
      }
    } else if (field.type === 'DATE') {
      if (typeof value !== 'string') add(field, 'TYPE', 'Value has the wrong type for DATE')
      else if (!validIsoDate(value)) add(field, 'DATE', 'Use ISO date format YYYY-MM-DD')
    } else if (field.type === 'DATETIME') {
      if (typeof value !== 'string') add(field, 'TYPE', 'Value has the wrong type for DATETIME')
      else if (Number.isNaN(Date.parse(value)) || !/[zZ]|[+-]\d{2}:\d{2}$/.test(value)) add(field, 'DATETIME', 'Use ISO datetime with timezone')
    } else if (field.type === 'FILE') {
      if (typeof value !== 'string') add(field, 'TYPE', 'Value has the wrong type for FILE')
    } else if (field.type === 'USER_SELECTOR' || field.type === 'DEPARTMENT_SELECTOR') {
      if (typeof value !== 'number' || !Number.isInteger(value)) add(field, 'TYPE', `Value has the wrong type for ${field.type}`)
    }
  }
  return errors
}

function validIsoDate(value: string) {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value)
  if (!match) return false
  const date = new Date(Date.UTC(Number(match[1]), Number(match[2]) - 1, Number(match[3])))
  return date.getUTCFullYear() === Number(match[1])
    && date.getUTCMonth() === Number(match[2]) - 1
    && date.getUTCDate() === Number(match[3])
}
