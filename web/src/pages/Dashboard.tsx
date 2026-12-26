import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { api } from '../api'
import { useSession } from '../session'

type Data = {
  totals: Record<string, number>
  team: { full_name: string; captured_today: number; captured: number; approved: number; to_correct: number }[]
}

const tiles: [string, string, string][] = [
  ['total', 'Products', ''],
  ['draft', 'Drafts', 'DRAFT'],
  ['verification_pending', 'Waiting for review', 'VERIFICATION_PENDING'],
  ['correction_required', 'Need correction', 'CORRECTION_REQUIRED'],
  ['approved', 'Approved, not published', 'APPROVED'],
  ['published', 'Published', 'PUBLISHED'],
]

export function Dashboard() {
  const { me } = useSession()
  const [data, setData] = useState<Data>()
  const [error, setError] = useState('')
  useEffect(() => {
    api<Data>('GET', '/api/v1/dashboard').then(setData).catch((e) => setError(e.message))
  }, [])
  if (!data) return <p className={error ? 'notice bad' : 'center'}>{error || 'Loading…'}</p>
  const t = data.totals
  return (
    <>
      <h1>Overview</h1>
      <div className="tiles">
        {tiles.map(([key, label, status]) => (
          <Link key={key} className="panel" to={`/products?status=${status}`}>
            <b>{t[key]}</b>
            <span>{label}</span>
          </Link>
        ))}
      </div>
      <p className="muted">Missing information: {t.missing_photo} without a photograph, {t.missing_price} without a price, {t.missing_title} without a name.</p>
      {me.business.catalogue_on && (
        <p>Your public catalogue: <a href={`/c/${me.business.slug}`} target="_blank" rel="noreferrer">{location.origin}/c/{me.business.slug}</a></p>
      )}
      {data.team.length > 0 && (
        <div className="tablewrap" tabIndex={0}>
          <table>
            <thead><tr><th>Employee</th><th>Captured today</th><th>Captured in all</th><th>Approved</th><th>To correct</th></tr></thead>
            <tbody>
              {data.team.map((m, i) => <tr key={i}><td>{m.full_name}</td><td>{m.captured_today}</td><td>{m.captured}</td><td>{m.approved}</td><td>{m.to_correct}</td></tr>)}
            </tbody>
          </table>
        </div>
      )}
    </>
  )
}
