import { describe, expect, it } from 'vitest'
import contract from '../../../contracts/form-validation-cases.json'
import { validateFormData } from './validation'
import type { FormSchema } from '../types/form'

describe('shared form validation contract', () => {
  for (const testCase of contract.cases) {
    it(testCase.name, () => {
      const errors = validateFormData(contract.schema as FormSchema, testCase.data)
        .map((error) => `${error.stableKey}:${error.code}`)
      expect(errors).toEqual(testCase.expected)
    })
  }
})

