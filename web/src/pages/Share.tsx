import QRCode from 'qrcode'
import { useCallback, useEffect, useState } from 'react'
import { api } from '../api'
import { useNotice } from '../notice'
import { useSession } from '../session'
import { waLink } from './Catalogue'

type Collection = { id: string; name: string; template: string; products: number; published: number }
type Customer = { id: string; name: string; phone: string; marketing_consent: boolean }

function Qr({ url }: { url: string }) {
  const [src, setSrc] = useState('')
  useEffect(() => { QRCode.toDataURL(url, { width: 480, margin: 2 }).then(setSrc) }, [url])
  return src ? <a href={src} download="catalogue-qr.png"><img className="qr" src={src} alt={`QR code for ${url}`} /></a> : null
}

function LinkBox({ url, title }: { url: string; title: string }) {
  const [qr, setQr] = useState(false)
  return (
    <div className="linkbox">
      <a href={url} target="_blank" rel="noreferrer">{url}</a>
      <span className="row">
        <a className="button secondary" href={waLink(null, `${title}: ${url}`)} target="_blank" rel="noreferrer">WhatsApp</a>
        <button className="secondary" onClick={() => setQr(!qr)}>{qr ? 'Hide QR' : 'QR code'}</button>
      </span>
      {qr && <Qr url={url} />}
    </div>
  )
}

export function Share() {
  const { me, can } = useSession()
  const { run, view } = useNotice()
  const [collections, setCollections] = useState<Collection[]>([])
  const [customers, setCustomers] = useState<Customer[]>([])
  const [message, setMessage] = useState('')
  const home = `${location.origin}/c/${me.business.slug}`
  const load = useCallback(() => {
    api('GET', '/api/v1/collections').then(setCollections).catch(() => {})
    if (can('MANAGE_TASKS')) api('GET', '/api/v1/customers').then(setCustomers).catch(() => {})
  }, [can])
  useEffect(load, [])  // eslint-disable-line

  return (
    <>
      <h1>Share</h1>
      {view}
      <section className="panel">
        <h2>Web catalogue</h2>
        {me.business.catalogue_on ? <LinkBox url={home} title={`${me.business.name} catalogue`} />
          : <p>The public catalogue is switched off. The owner can switch it on in Settings; links below will not open until then.</p>}
      </section>
      <section className="panel">
        <h2>Catalogues</h2>
        <p className="muted">Select products on the Products screen, then choose Make catalogue. Only published products appear. Open one to print it or save it as a PDF.</p>
        <ul className="list">
          {collections.map((c) => (
            <li key={c.id}>
              <span>{c.name} · {c.template.toLowerCase()} · {c.published} of {c.products} published</span>
              <LinkBox url={`${home}/k/${c.id}`} title={c.name} />
              {can('PUBLISH') && <button className="link" onClick={() => { if (confirm(`Delete the catalogue “${c.name}”? Its link stops working.`)) run(async () => { await api('DELETE', `/api/v1/collections/${c.id}`); load() }) }}>Delete</button>}
            </li>
          ))}
        </ul>
      </section>
      {can('MANAGE_TASKS') && (
        <section className="panel">
          <h2>Customers</h2>
          <p className="muted">Send offers only to people who agreed. Each message opens in your WhatsApp for you to send.</p>
          <form className="row" onSubmit={(e) => {
            e.preventDefault()
            const form = e.currentTarget
            run(async () => { await api('POST', '/api/v1/customers', Object.fromEntries(new FormData(form))); form.reset(); load() }, 'Customer saved.')
          }}>
            <input name="name" placeholder="Name" aria-label="Customer name" required />
            <input name="phone" placeholder="Phone" aria-label="Customer phone" inputMode="tel" required />
            <button>Add</button>
          </form>
          <label>Message<textarea rows={3} value={message} onChange={(e) => setMessage(e.target.value)} placeholder={`New arrivals at ${me.business.name}: ${home}`} /></label>
          <ul className="list">
            {customers.map((c) => (
              <li key={c.id}>
                <span>{c.name} <span className="muted">{c.phone}</span></span>
                <span className="row">
                  {c.marketing_consent && message.trim() && <a className="button" href={waLink(c.phone, `${message.trim()}\nReply STOP to stop these messages.`)} target="_blank" rel="noreferrer">WhatsApp</a>}
                  <button className="secondary" onClick={() => {
                    const source = prompt(c.marketing_consent ? 'How did they ask to stop?' : 'How and when did they agree to receive offers?')
                    if (source?.trim()) run(async () => { await api('POST', `/api/v1/customers/${c.id}/consent`, { granted: !c.marketing_consent, source }); load() })
                  }}>{c.marketing_consent ? 'Withdraw consent' : 'Record consent'}</button>
                </span>
              </li>
            ))}
          </ul>
        </section>
      )}
    </>
  )

}
