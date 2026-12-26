import { useEffect, useState, type FormEvent } from 'react'
import { api } from './api'
import { useNotice } from './notice'

/** Shown beside the forms where customers leave their details. */
export function PrivacyNotice({ slug }: { slug: string }) {
  const [text, setText] = useState('')
  useEffect(() => { api('GET', `/api/public/catalogue/${slug}/privacy`).then((n) => setText(n.text)).catch(() => {}) }, [slug])
  return text ? <details><summary>Privacy</summary><p style={{ whiteSpace: 'pre-wrap' }}>{text}</p></details> : null
}

export function PrivacySettings() {
  const { run, view } = useNotice()
  const [text, setText] = useState<string>()
  useEffect(() => { api('GET', '/api/v1/privacy').then((n) => setText(n.text)).catch(() => {}) }, [])
  if (text === undefined) return null
  const submit = (e: FormEvent) => {
    e.preventDefault()
    run(() => api('PUT', '/api/v1/privacy', { text }), 'Saved.')
  }
  return (
    <form className="panel" onSubmit={submit}>
      <h2>Privacy notice</h2>
      {view}
      <label>What you tell customers about their details<textarea rows={5} maxLength={4000} value={text} onChange={(e) => setText(e.target.value)} /></label>
      <p className="muted">Shown under the order and question forms. Say what you keep, why, how long, and how to ask for removal. Have it checked against the law that applies to you.</p>
      <button className="secondary">Save notice</button>
    </form>
  )
}
