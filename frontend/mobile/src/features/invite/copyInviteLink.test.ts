import { copyInviteLink } from './copyInviteLink'

it('writes the invite link before reporting success', async () => {
  const written: string[] = []
  await expect(copyInviteLink('https://example.test/ko/register?invite=GAABCDEFGH', (value) => {
    written.push(value)
  })).resolves.toBe(true)
  expect(written).toEqual(['https://example.test/ko/register?invite=GAABCDEFGH'])
})

it('does not report success before the clipboard write resolves', async () => {
  let release: (() => void) | undefined
  const pending = new Promise<void>((resolve) => {
    release = resolve
  })
  let settled = false
  const result = copyInviteLink('https://example.test/invite', () => pending).then((ok) => {
    settled = true
    return ok
  })
  await Promise.resolve()
  expect(settled).toBe(false)
  release?.()
  await expect(result).resolves.toBe(true)
})

it('does not report success when the clipboard write fails', async () => {
  await expect(copyInviteLink('https://example.test/invite', () => {
    throw new Error('clipboard unavailable')
  })).rejects.toThrow('clipboard unavailable')
})
