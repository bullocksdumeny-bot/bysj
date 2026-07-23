import { describe, expect, it } from 'vitest'
import { issueCanvasTarget, issueSeverityFor } from './validation'
import type { ValidationIssue } from '../types/process'

const issues: ValidationIssue[] = [
  { code: 'WARN', severity: 'WARNING', objectType: 'NODE', objectId: 'approval', message: 'warning' },
  { code: 'ERROR', severity: 'ERROR', objectType: 'EDGE', objectId: 'edge1', message: 'error' },
]

describe('validation report canvas mapping', () => {
  it('maps node and edge issues for location and uses error-first highlighting', () => {
    expect(issueCanvasTarget(issues[0])).toEqual({ type: 'NODE', id: 'approval' })
    expect(issueCanvasTarget(issues[1])).toEqual({ type: 'EDGE', id: 'edge1' })
    expect(issueSeverityFor(issues, ['NODE', 'ASSIGNEE'], 'approval')).toBe('warning')
    expect(issueSeverityFor(issues, ['EDGE'], 'edge1')).toBe('error')
  })

  it('does not invent a canvas target for process-wide issues', () => {
    expect(issueCanvasTarget({
      code: 'GRAPH', severity: 'ERROR', objectType: 'PROCESS', objectId: 'PROCESS', message: 'graph',
    })).toBeNull()
  })
})
