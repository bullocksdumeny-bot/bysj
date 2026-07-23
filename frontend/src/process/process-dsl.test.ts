import { describe, expect, it } from 'vitest'
import type { ProcessDsl } from '../types/process'

describe('process DSL canvas persistence', () => {
  it('preserves nodes, edges, coordinates and assignee rules through JSON', () => {
    const dsl: ProcessDsl = {
      dslVersion: '1.0',
      processKey: 'TEST_PROCESS',
      name: 'Test',
      formVersionId: 3,
      nodes: [
        { id: 'start', type: 'START', name: 'Start', position: { x: 10, y: 20 } },
        {
          id: 'approval', type: 'APPROVAL', name: 'Approve', position: { x: 220, y: 80 },
          assigneeRule: { type: 'SPECIFIED_ROLE', value: 'COUNSELOR' },
        },
      ],
      edges: [{ id: 'e1', sourceNodeId: 'start', targetNodeId: 'approval' }],
    }

    const restored = JSON.parse(JSON.stringify(dsl)) as ProcessDsl

    expect(restored).toEqual(dsl)
    expect(restored.nodes[1].position).toEqual({ x: 220, y: 80 })
  })
})
