import { describe, expect, it } from 'vitest'
import router from './index'

describe('application routes', () => {
  it('contains stage-one entry routes', () => {
    const paths = router.getRoutes().map((route) => route.path)

    expect(paths).toContain('/login')
    expect(paths).toContain('/admin')
    expect(paths).toContain('/student')
  })
})

