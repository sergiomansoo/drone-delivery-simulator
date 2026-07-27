export function MetricCard({ label, value, detail }) {
  return <section className="rounded-xl border border-ink-700 bg-ink-900 p-5"><p className="text-sm text-blue-muted">{label}</p><p className="mt-2 text-3xl font-semibold tabular-nums text-blue-text">{value}</p>{detail && <p className="mt-2 text-xs text-blue-muted">{detail}</p>}</section>
}
