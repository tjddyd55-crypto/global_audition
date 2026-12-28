import { formatInZone, isHttpsUrl, parseConversation, zonedLocalToIso } from '../thread'

describe('casting thread model', () => {
  it('keeps only https material links and drops unsafe schemes', () => {
    expect(isHttpsUrl('https://example.com/a')).toBe(true)
    expect(isHttpsUrl('javascript:alert(1)')).toBe(false)
    expect(isHttpsUrl('data:text/html,hi')).toBe(false)
    expect(isHttpsUrl('http://example.com')).toBe(false)
    const parsed = parseConversation({
      messages: [{ id: 'm1', body: 'hi', materialUrl: 'javascript:alert(1)', mine: false }],
      interviews: [{ id: 's1', meetingUrl: 'https://meet.example.com/r', slots: [{ id: 'slot', startsAt: '2027-06-01T09:00:00Z' }] }],
    })
    expect(parsed.messages[0].materialUrl).toBeNull()
    expect(parsed.interviews[0].meetingUrl).toBe('https://meet.example.com/r')
  })

  it('converts a Seoul wall time to UTC', () => {
    expect(zonedLocalToIso('2027-06-01T18:00', 'Asia/Seoul')).toBe('2027-06-01T09:00:00.000Z')
    expect(zonedLocalToIso('bad', 'Asia/Seoul')).toBeNull()
    expect(formatInZone('2027-06-01T09:00:00Z', 'Asia/Seoul', 'en-US')).toContain('6:00')
  })
})
