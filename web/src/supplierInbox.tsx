import { useCallback, useEffect, useState } from 'react'
import { api } from './api'
import { useNotice } from './notice'
import { useSession } from './session'

type Upload = { id: string; file_name: string; at: string; supplier: string }

/** A supplier's private upload link, and the files waiting to be looked at. */
export function SupplierInbox({ supplier }: { supplier?: { id: string; name: string } }) {
  const { can } = useSession()
  const { run, view } = useNotice()
  const [uploads, setUploads] = useState<Upload[]>([])
  const [link, setLink] = useState<{ id: string; url: string }>()
  const load = useCallback(() => api<Upload[]>('GET', '/api/v1/supplier-uploads').then(setUploads).catch(() => {}), [])
  useEffect(() => { load() }, [load])
  return (
    <section className="panel">
      <h2>Files from suppliers</h2>
      {view}
      {supplier && can('MANAGE_TASKS') && (
        <p className="row">
          <button className="secondary" onClick={() => run(async () => { const made = await api('POST', `/api/v1/suppliers/${supplier.id}/link`, {}); setLink({ id: supplier.id, url: location.origin + made.path }) })}>Make upload link for {supplier.name}</button>
          <button className="secondary" onClick={() => run(async () => { await api('DELETE', `/api/v1/suppliers/${supplier.id}/link`); setLink(undefined) }, 'The link no longer works.')}>Stop the link</button>
        </p>
      )}
      {link && link.id === supplier?.id && <p className="linkbox">{link.url}<br /><small className="muted">Copy it now: it is shown only once and works for 30 days. A new link replaces it.</small></p>}
      {uploads.length === 0 && <p className="muted">Nothing is waiting.</p>}
      <ul className="list">
        {uploads.map((u) => (
          <li key={u.id}>
            <span>{u.supplier}: <a href={`/api/v1/supplier-uploads/${u.id}`}>{u.file_name}</a> <small className="muted">{new Date(u.at).toLocaleString()}</small></span>
            <button className="secondary" onClick={() => { if (confirm('Delete this file?')) run(async () => { await api('DELETE', `/api/v1/supplier-uploads/${u.id}`); await load() }) }}>Delete</button>
          </li>
        ))}
      </ul>
      <p className="muted">Download a file, then import it above like any other supplier file.</p>
    </section>
  )
}
