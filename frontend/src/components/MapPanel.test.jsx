import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { MapPanel } from './MapPanel'

describe('MapPanel', () => {
  it('draws the base, order, exclusion zone and selected route', () => {
    const { container } = render(<MapPanel pedidos={[{ id: 1, x: 4, y: 2 }]} zonas={[{ id: 3, x: 2, y: 1, raioKm: 0.5 }]} viagens={[{ id: 8, trechos: [{ pontos: [{ x: 0, y: 0 }, { x: 4, y: 2 }] }] }]} viagemSelecionadaId={8} />)
    expect(screen.getByText('Base (0, 0)')).toBeInTheDocument()
    expect(screen.getByText('#1')).toBeInTheDocument()
    expect(container.querySelectorAll('circle')).toHaveLength(2)
    expect(container.querySelector('polyline')).toHaveAttribute('stroke', '#38BDF8')
  })
})
