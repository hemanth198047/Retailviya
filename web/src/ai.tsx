import { useCallback, useEffect, useState } from 'react'
import { api } from './api'
import { useSession } from './session'

type ProductAi = {
  enabled: boolean
  pending: number
  images: { image_id: string; use_cutout: boolean; issues: string; ocr_text: string; has_cutout: boolean; cutout_warning: string | null }[]
  suggestions: { id: string; field: string; value: string; source: string }[]
}

const fieldName: Record<string, string> = { title: 'Name', description: 'Description', category: 'Category', mrp: 'MRP' }

/** Proposals from the AI worker. `onChange` reloads the product after a person accepts one. */
export function AiReview({ productId, imageCount, onChange }: { productId: string; imageCount: number; onChange: () => void }) {
  const { can } = useSession()
  const [ai, setAi] = useState<ProductAi>()
  const [error, setError] = useState('')
  const load = useCallback(() => api<ProductAi>('GET', `/api/v1/products/${productId}/ai`).then(setAi).catch(() => {}), [productId])

  useEffect(() => { load() }, [load, imageCount])
  useEffect(() => {
    if (!ai?.pending) return
    const timer = setInterval(load, 5000)
    return () => clearInterval(timer)
  }, [ai?.pending, load])

  if (!ai || (!ai.enabled && !ai.images.length && !ai.suggestions.length)) return null
  const act = (path: string, body: unknown) => api('POST', `/api/v1/products/${productId}${path}`, body)
    .then(() => { setError(''); onChange() }, (e) => setError(e.message))
    .then(load)

  return (
    <section className="panel">
      <h2>AI suggestions</h2>
      <p className="muted">Nothing here changes the product until you accept it. Check prices against the label.</p>
      {error && <p className="notice bad" role="alert">{error}</p>}
      {ai.pending > 0 && <p role="status">Waiting for the AI worker ({ai.pending} to do)…</p>}
      <ul className="list">
        {ai.suggestions.map((s) => (
          <li key={s.id}>
            <span><strong>{fieldName[s.field]}:</strong> {s.value} <span className="muted">({s.source})</span></span>
            {can('REVIEW') && (
              <span className="row">
                <button onClick={() => act(`/suggestions/${s.id}`, { accept: true })}>Accept</button>
                <button className="secondary" onClick={() => act(`/suggestions/${s.id}`, { accept: false })}>Reject</button>
              </span>
            )}
          </li>
        ))}
      </ul>
      {ai.images.map((image) => (
        <div key={image.image_id} className="compare">
          <figure><img src={`/api/v1/images/${image.image_id}/thumb`} alt="Original photograph" /><figcaption>Original</figcaption></figure>
          {image.has_cutout && <figure><img src={`/api/v1/images/${image.image_id}/cutoutthumb`} alt="Background removed" /><figcaption>Background removed</figcaption></figure>}
          <div>
            {image.issues && <ul>{image.issues.split('\n').map((issue) => <li key={issue}>{issue}</li>)}</ul>}
            {image.cutout_warning && <p>{image.cutout_warning}</p>}
            {image.has_cutout && can('REVIEW') && (
              <label className="check">
                <input type="checkbox" checked={image.use_cutout} onChange={(e) => act(`/images/${image.image_id}/cutout`, { use: e.target.checked })} />
                Show the background-removed copy in the catalogue
              </label>
            )}
            {image.ocr_text && <details><summary>Text read from the photograph</summary><pre>{image.ocr_text}</pre></details>}
          </div>
        </div>
      ))}
      {ai.enabled && can('REVIEW') && imageCount > 0 && <button className="secondary" onClick={() => act('/ai', {})}>Suggest name and description</button>}
    </section>
  )
}

type Status = {
  workers: { id: string; name: string; capabilities: string; gpu: string | null; last_seen: string | null; online: boolean }[]
  jobs: { kind: string; status: string; count: number; avg_ms: number | null }[]
  failures: { id: string; kind: string; error: string; attempts: number; sku: string; product_id: string }[]
}

const kindName: Record<string, string> = { PHOTO: 'Photograph processing', DESCRIBE: 'Name and description' }

/** Worker pairing and the health of the job queue. */
export function AiPanel() {
  const { can } = useSession()
  const [status, setStatus] = useState<Status>()
  const [token, setToken] = useState('')
  const [error, setError] = useState('')
  const load = useCallback(() => api<Status>('GET', '/api/v1/ai/status').then(setStatus).catch((e) => setError(e.message)), [])
  useEffect(() => {
    load()
    const timer = setInterval(load, 10000)
    return () => clearInterval(timer)
  }, [load])

  const run = (work: Promise<unknown>) => work.then(() => setError(''), (e) => setError(e.message)).then(load)

  return (
    <section className="panel">
      <h2>AI workers</h2>
      <p className="muted">A worker is a program on your own computer that checks photographs, removes backgrounds, reads labels and suggests descriptions.</p>
      {error && <p className="notice bad" role="alert">{error}</p>}
      <ul className="list">
        {status?.workers.map((w) => (
          <li key={w.id}>
            <span>{w.name} · {w.online ? 'online' : 'offline'}{w.online && !w.capabilities.includes('DESCRIBE') && ' (no vision model: descriptions wait)'}</span>
            <span className="muted">{w.gpu ?? 'No GPU reported'}{w.last_seen && `, last seen ${new Date(w.last_seen).toLocaleString()}`}</span>
            {can('MANAGE_BUSINESS') && <button className="secondary" onClick={() => { if (confirm(`Remove ${w.name}? It will stop receiving work.`)) run(api('DELETE', `/api/v1/ai/workers/${w.id}`)) }}>Remove</button>}
          </li>
        ))}
      </ul>
      {can('MANAGE_BUSINESS') && (
        <form className="row" onSubmit={(e) => {
          e.preventDefault()
          const form = e.currentTarget
          run(api<{ token: string }>('POST', '/api/v1/ai/workers', { name: new FormData(form).get('name') })
            .then((paired) => { setToken(paired.token); form.reset() }))
        }}>
          <input name="name" required maxLength={80} placeholder="Computer name, e.g. Shop PC" aria-label="Computer name" />
          <button>Pair a worker</button>
        </form>
      )}
      {token && (
        <div className="notice good" role="status">
          <p>Copy this token into the worker set-up now. It is not shown again.</p>
          <code className="token">{token}</code>
          <button className="secondary" onClick={() => setToken('')}>I have copied it</button>
        </div>
      )}
      {!!status?.jobs.length && (
        <>
          <h2>Queue</h2>
          <ul className="list">
            {status.jobs.map((j) => <li key={j.kind + j.status}><span>{kindName[j.kind]}: {j.status.toLowerCase()}</span><span className="muted">{j.count}{j.status === 'DONE' && j.avg_ms != null && `, average ${(j.avg_ms / 1000).toFixed(1)} s`}</span></li>)}
          </ul>
        </>
      )}
      {!!status?.failures.length && (
        <>
          <h2>Failed</h2>
          <ul className="list">
            {status.failures.map((f) => (
              <li key={f.id}>
                <span><a href={`/products/${f.product_id}`}>{f.sku}</a> {kindName[f.kind]}</span>
                <span className="muted">{f.error}</span>
                <span className="row">
                  <button onClick={() => run(api('POST', `/api/v1/ai/jobs/${f.id}`, { action: 'RETRY' }))}>Retry</button>
                  <button className="secondary" onClick={() => run(api('POST', `/api/v1/ai/jobs/${f.id}`, { action: 'CANCEL' }))}>Dismiss</button>
                </span>
              </li>
            ))}
          </ul>
        </>
      )}
    </section>
  )
}
