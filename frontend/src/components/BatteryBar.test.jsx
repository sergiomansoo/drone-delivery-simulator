import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { BatteryBar } from './BatteryBar'

describe('BatteryBar', () => {
  it.each([[0, '0,0%'], [50, '50,0%'], [100, '100,0%']])('exposes %s percent through text and ARIA', (value, text) => {
    render(<BatteryBar value={value} />)
    expect(screen.getByText(text)).toBeInTheDocument()
    expect(screen.getByRole('progressbar')).toHaveAttribute('aria-valuenow', String(value))
  })
})
