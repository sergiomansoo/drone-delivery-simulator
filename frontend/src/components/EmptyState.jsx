import { Link } from 'react-router-dom'

export function EmptyState({ title, description, actionTo, actionLabel }) {
  return <section className="rounded-xl border border-dashed border-ink-700 bg-ink-900 p-8 text-center"><h2 className="text-lg font-semibold">{title}</h2><p className="mx-auto mt-2 max-w-lg text-sm text-blue-muted">{description}</p>{actionTo && <Link to={actionTo} className="mt-5 inline-flex rounded-lg bg-blue-action px-4 py-2 text-sm font-semibold hover:bg-blue-hover">{actionLabel}</Link>}</section>
}
