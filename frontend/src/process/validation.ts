import type { ValidationIssue } from '../types/process'

export function issueCanvasTarget(issue: ValidationIssue): { type: 'NODE' | 'EDGE'; id: string } | null {
  if (issue.objectType === 'NODE' || issue.objectType === 'ASSIGNEE') {
    return { type: 'NODE', id: issue.objectId }
  }
  if (issue.objectType === 'EDGE') {
    return { type: 'EDGE', id: issue.objectId }
  }
  return null
}

export function issueSeverityFor(
  issues: ValidationIssue[],
  objectTypes: ValidationIssue['objectType'][],
  objectId: string,
): '' | 'warning' | 'error' {
  const matching = issues.filter((issue) => objectTypes.includes(issue.objectType) && issue.objectId === objectId)
  if (matching.some((issue) => issue.severity === 'ERROR')) return 'error'
  return matching.length > 0 ? 'warning' : ''
}
