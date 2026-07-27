const BASE = { x: 0, y: 0 }

export function getMapBounds({ pedidos = [], zonas = [], viagens = [] }) {
  const points = [BASE, ...pedidos, ...zonas.map((zona) => ({ x: zona.x, y: zona.y }))]
  viagens.forEach((viagem) => viagem.trechos?.forEach((trecho) => points.push(...trecho.pontos)))
  const xs = points.map((point) => point.x)
  const ys = points.map((point) => point.y)
  let minX = Math.min(...xs); let maxX = Math.max(...xs); let minY = Math.min(...ys); let maxY = Math.max(...ys)
  if (minX === maxX) { minX -= 5; maxX += 5 }
  if (minY === maxY) { minY -= 5; maxY += 5 }
  const margin = Math.max(2, Math.max(maxX - minX, maxY - minY) * 0.1)
  return { minX: minX - margin, maxX: maxX + margin, minY: minY - margin, maxY: maxY + margin }
}

export function pointToSvg(point, bounds, width, height) {
  return { x: ((point.x - bounds.minX) / (bounds.maxX - bounds.minX)) * width, y: height - ((point.y - bounds.minY) / (bounds.maxY - bounds.minY)) * height }
}

export function radiusToSvg(radiusKm, bounds, width, height) {
  return radiusKm * Math.min(width / (bounds.maxX - bounds.minX), height / (bounds.maxY - bounds.minY))
}
