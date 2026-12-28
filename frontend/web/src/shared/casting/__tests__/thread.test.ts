import { editingTimeZone, formatInZone, isHttpsUrl, parseConversation, slotConfirmLabel, zonedLocalToIso } from '../thread'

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

  it('puts the slot time on the confirm label and keeps the saved timezone while editing', () => {
    const label = slotConfirmLabel('Confirm this time', '2027-06-01T09:00:00Z', '2027-06-01T10:00:00Z', 'Asia/Seoul', 'en-US')
    expect(label).toContain('Confirm this time')
    expect(label).toContain('6:00')
    expect(label).toContain('7:00')
    expect(editingTimeZone('Asia/Seoul', 'America/New_York')).toBe('Asia/Seoul')
    expect(editingTimeZone('  ', 'America/New_York')).toBe('America/New_York')
    expect(editingTimeZone(null, 'UTC')).toBe('UTC')
  })
})
