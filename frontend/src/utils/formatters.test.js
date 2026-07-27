import { describe, expect, it } from 'vitest'
import { formatDateTime, formatDistance, formatDuration } from './formatters'

describe('formatters', () => {
  it('formats delivery durations in mm:ss and hh:mm:ss', () => {
    expect(formatDuration(0)).toBe('00:00')
    expect(formatDuration(65)).toBe('01:05')
    expect(formatDuration(3665)).toBe('01:01:05')
  })

  it('formats distance and datetime for Brazilian users', () => {
    expect(formatDistance(12.5)).toBe('12,50 km')
    expect(formatDateTime('2026-07-27T12:34:56Z')).toMatch(/27\/07\/2026/)
  })
})
