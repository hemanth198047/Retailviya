import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { api, money } from '../api'
import { useNotice } from '../notice'
import { useSession } from '../session'
import { waLink } from './Catalogue'

type Order = { id: string; number: number; status: string; fulfilment: string; address: string; total: number; paid: boolean; created_at: string; name: string; phone: string; items: string; channel: string }
type Enquiry = { id: string; message: string; done: boolean; at: string; name: string; phone: string; title: string | null }
type Settings = { store_on: boolean; delivery_on: boolean; delivery_fee: number; loyalty_rate: number; catalogue_on: boolean }

export function Orders() {
  const { me, can } = useSession()
  const { run, view } = useNotice()
  const [data, setData] = useState<{ orders: Order[]; enquiries: Enquiry[] }>()
  const [settings, setSettings] = useState<Settings>()
  const load = useCallback(() => {
    if (!can('MANAGE_TASKS')) return
    api('GET', '/api/v1/orders').then(setData).catch(() => {})
    api('GET', '/api/v1/storefront').then(setSettings).catch(() => {})
  }, [can])
  useEffect(() => {
    load()
    const timer = setInterval(load, 30_000)
    return () => clearInterval(timer)
  }, [])  // eslint-disable-line

  if (!can('MANAGE_TASKS')) return <p className="panel">Orders are handled by managers and the owner.</p>
  const act = (id: string, action: string) => run(async () => { await api('POST', `/api/v1/orders/${id}`, { action }); load() })
  const currency = me.business.currency

  function save(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const f = new FormData(e.currentTarget)
    run(async () => {
      await api('PUT', '/api/v1/storefront', { storeOn: f.get('storeOn') === 'on', deliveryOn: f.get('deliveryOn') === 'on', deliveryFee: Number(f.get('deliveryFee')), loyaltyRate: Number(f.get('loyaltyRate')) })
      load()
    }, 'Saved.')
  }

  return (
    <>
      <h1>Orders</h1>
      {view}
      <section className="panel">
        <h2>Orders</h2>
        <p className="muted">Confirming an order takes its items out of stock. Payment is collected by you at pickup or delivery.</p>
        {data?.orders.length === 0 && <p className="muted">No orders yet.</p>}
        <ul className="list">
          {data?.orders.map((o) => (
            <li key={o.id}>
              <span>
                <strong>#{o.number}</strong> <span className="tag">{o.status.toLowerCase()}</span> {o.channel !== 'SHOP' && <span className="tag">{o.channel}</span>} {o.paid && <span className="tag">paid</span>} {money(o.total, currency)}<br />
                {o.items}<br />
                <span className="muted">{o.name}, {o.phone} · {o.fulfilment === 'DELIVERY' ? `deliver to ${o.address}` : 'pickup'} · {new Date(o.created_at).toLocaleString()}</span>
              </span>
              <span className="row">
                {o.status === 'NEW' && <button onClick={() => act(o.id, 'CONFIRM')}>Confirm</button>}
                {o.status === 'CONFIRMED' && <button onClick={() => act(o.id, 'FULFIL')}>Handed over</button>}
                {o.status !== 'CANCELLED' && <button className="secondary" onClick={() => act(o.id, o.paid ? 'UNPAID' : 'PAID')}>{o.paid ? 'Not paid' : 'Mark paid'}</button>}
                {(o.status === 'NEW' || o.status === 'CONFIRMED') && <button className="link" onClick={() => { if (confirm(`Cancel order #${o.number}?`)) act(o.id, 'CANCEL') }}>Cancel</button>}
                {o.phone && <a className="button secondary" href={waLink(o.phone, `About your order #${o.number} at ${me.business.name}: `)} target="_blank" rel="noreferrer">WhatsApp</a>}
              </span>
            </li>
          ))}
        </ul>
      </section>
      <section className="panel">
        <h2>Enquiries</h2>
        {data?.enquiries.length === 0 && <p className="muted">No enquiries yet.</p>}
        <ul className="list">
          {data?.enquiries.map((e) => (
            <li key={e.id}>
              <span>{e.title && <strong>{e.title}: </strong>}{e.message}<br /><span className="muted">{e.name}, {e.phone} · {new Date(e.at).toLocaleString()}</span></span>
              <span className="row">
                <a className="button secondary" href={waLink(e.phone, `${me.business.name}: about your question. `)} target="_blank" rel="noreferrer">WhatsApp</a>
                {e.done ? <span className="muted">answered</span> : <button className="secondary" onClick={() => run(async () => { await api('POST', `/api/v1/enquiries/${e.id}/done`); load() })}>Answered</button>}
              </span>
            </li>
          ))}
        </ul>
      </section>
      {settings && can('MANAGE_BUSINESS') && (
        <form className="panel" onSubmit={save} key={JSON.stringify(settings)}>
          <h2>Online shop</h2>
          {!settings.catalogue_on && <p className="badtext">The public catalogue is off. Switch it on in Settings, or the shop will not open.</p>}
          <label className="check"><input type="checkbox" name="storeOn" defaultChecked={settings.store_on} />Take orders and enquiries from the catalogue</label>
          <label className="check"><input type="checkbox" name="deliveryOn" defaultChecked={settings.delivery_on} />Offer delivery</label>
          <div className="grid2">
            <label>Delivery fee<input name="deliveryFee" type="number" min="0" step="0.01" defaultValue={settings.delivery_fee} required /></label>
            <label>Loyalty points per 100 spent<input name="loyaltyRate" type="number" min="0" max="100" step="0.01" defaultValue={settings.loyalty_rate} required /></label>
          </div>
          <button>Save</button>
        </form>
      )}
    </>
  )
}
