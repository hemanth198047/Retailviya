import { useEffect, useState } from 'react'
import { useParams } from 'react-router'
import { api } from '../api'
import { useNotice } from '../notice'

/** The public page behind a supplier's private link. */
export function Supply() {
  const { slug, token } = useParams()
  const { run, view } = useNotice()
  const [who, setWho] = useState<{ business: string; supplier: string }>()
  const [error, setError] = useState('')
  const path = `/api/public/supplier/${slug}/${token}`
  useEffect(() => { api('GET', path).then(setWho).catch((e) => setError(e.message)) }, [path])

  if (!who) return <p className="center">{error || 'Loading…'}</p>
  return (
    <main>
      <h1>Send files to {who.business}</h1>
      {view}
      <section className="panel">
        <p>For {who.supplier}. Send a price list (CSV, Excel or PDF), a ZIP of photographs, or one photograph, up to 15 MB.</p>
        <p className="muted">The shop checks every file before using it.</p>
        <input type="file" accept=".csv,.xlsx,.pdf,.zip,.jpg,.jpeg,.png" aria-label="File to send" onChange={(e) => {
          const file = e.target.files?.[0]
          e.target.value = ''
          if (file) run(async () => { const form = new FormData(); form.append('file', file); await api('POST', path, form) }, `${file.name} was sent.`)
        }} />
      </section>
    </main>
  )
}
