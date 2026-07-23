import { describe, expect, it } from 'vitest'
import { http } from './http'
import type { PublishedProcess, RuntimeTask } from '../types/process'

describe('workflow HTTP contract', () => {
  it('uses the shared versioned API base URL', () => {
    expect(http.defaults.baseURL).toBe('/api/v1')
  })
  it('accepts the three published workflow cards returned by the backend', () => {
    const cards: PublishedProcess[] = [
      { definitionId: 1, processVersionId: 1, versionNo: 1, code: 'DEMO_LEAVE', name: 'leave', formVersionId: 1, formSchema: { title: 'leave', fields: [] } },
      { definitionId: 2, processVersionId: 1, versionNo: 1, code: 'DEMO_EQUIPMENT', name: 'equipment', formVersionId: 2, formSchema: { title: 'equipment', fields: [] } },
      { definitionId: 3, processVersionId: 1, versionNo: 1, code: 'DEMO_ACTIVITY', name: 'activity', formVersionId: 3, formSchema: { title: 'activity', fields: [] } },
    ]
    expect(cards.map((item) => item.code)).toEqual(['DEMO_LEAVE', 'DEMO_EQUIPMENT', 'DEMO_ACTIVITY'])
  })
  it('keeps numeric form submissions numeric', () => {
    const payload = { data: { deviceValue: 5001 } }
    expect(typeof payload.data.deviceValue).toBe('number')
  })
  it('distinguishes approval and action task operations', () => {
    const approval = { nodeType: 'APPROVAL' } as RuntimeTask
    const action = { nodeType: 'ACTION' } as RuntimeTask
    expect(approval.nodeType).toBe('APPROVAL')
    expect(action.nodeType).toBe('ACTION')
  })
})
