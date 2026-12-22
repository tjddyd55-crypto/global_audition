import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

function readApp(relative: string): string {
  return readFileSync(resolve(__dirname, '../../app', relative), 'utf8')
}

describe('payment error boundary scope', () => {
  it('does not wrap the root stack, so home stays reachable after a payment render failure', () => {
    const root = readApp('_layout.tsx')
    expect(root).not.toContain('AppErrorBoundary')
    expect(root).toContain('<LocalizedStack />')
  })

  it('isolates credits and payment result routes', () => {
    expect(readApp('credits/_layout.tsx')).toContain('AppErrorBoundary')
    expect(readApp('payments/_layout.tsx')).toContain('AppErrorBoundary')
  })
})
