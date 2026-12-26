import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import { api, money, type Product } from '../api'
import { useNotice } from '../notice'
import { useSession } from '../session'

type Item = { id: string; sku?: string; title: string; stock_qty?: number; days_left?: number | null; units?: number; revenue?: number }
type Data = {
  totals: { orders: number; units: number; revenue: number }
  byDay: { day: string; revenue: number }[]
  byChannel: { channel: string; revenue: number }[]
  topProducts: Item[]
  stock: { out: Item[]; runningOut: Item[]; notSelling: Item[] }
  advice: { title: string; why: string; link: string }[]
  finishFirst: (Item & { status: string; enquiries: number; value: number })[]
}
type Plan = { id: string; name: string; platform: string; copy: string; budget: number; starts_on: string; ends_on: string; status: string; spent: number | null; enquiries: number | null; orders: number | null }

export function Insights() {
  const { me, can } = useSession()
  const { run, view } = useNotice()
  const [days, setDays] = useState(30)
  const [data, setData] = useState<Data>()
  const [plans, setPlans] = useState<Plan[]>([])
  const [products, setProducts] = useState<Product[]>([])
  const [copy, setCopy] = useState('')
  const load = useCallback(async () => {
    setData(await api<Data>('GET', `/api/v1/insights?days=${days}`))
    setPlans(await api<Plan[]>('GET', '/api/v1/ads'))
  }, [days])
  useEffect(() => { if (can('MANAGE_TASKS')) run(load) }, [load, run, can])
  useEffect(() => { api<{ items: Product[] }>('GET', '/api/v1/products?status=PUBLISHED&size=100').then((r) => setProducts(r.items)).catch(() => {}) }, [])

  if (!can('MANAGE_TASKS')) return <p className="panel">Insights are for managers and the owner.</p>

  const amount = (v: number) => money(v, me.business.currency)
  const top = Math.max(1, ...(data?.byDay.map((d) => Number(d.revenue)) ?? []))
  const suggest = (id: string) => {
    const p = products.find((x) => x.id === id)
    if (p) setCopy(`${p.title}\n${p.description ?? ''}\n${amount(p.selling_price!)} at ${me.business.name}. Message us to order.`.replace(/\n\n+/g, '\n'))
  }
  function plan(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const form = e.currentTarget
    const f = Object.fromEntries(new FormData(form))
    run(async () => {
      await api('POST', '/api/v1/ads', { name: f.name, platform: f.platform, productId: f.productId || null, copy, budget: Number(f.budget), startsOn: f.startsOn, endsOn: f.endsOn })
      form.reset()
      setCopy('')
      await load()
    }, 'Plan saved. The owner approves the budget before anything is spent.')
  }
  const act = (id: string, body: object) => run(async () => { await api('POST', `/api/v1/ads/${id}`, body); await load() })
  const finish = (id: string) => {
    const spent = prompt('How much was actually spent?')
    if (spent === null) return
    const orders = prompt('How many orders came from it? Leave empty if unknown.')
    act(id, { action: 'FINISH', spent: Number(spent), orders: orders ? Number(orders) : null })
  }
  const list = (title: string, items: Item[], detail: (i: Item) => string) => items.length > 0 && (
    <details><summary>{title} ({items.length})</summary>
      <ul className="list">{items.slice(0, 100).map((i) => <li key={i.id}><Link to={`/products/${i.id}`}>{i.sku} {i.title}</Link><span>{detail(i)}</span></li>)}</ul>
    </details>
  )

  return (
    <>
      <h1>Insights</h1>
      {view}
      <label>Period<select value={days} onChange={(e) => setDays(Number(e.target.value))}>
        <option value={7}>Last 7 days</option><option value={30}>Last 30 days</option><option value={90}>Last 90 days</option><option value={365}>Last year</option>
      </select></label>
      <p className="muted">Figures cover online and imported orders that were confirmed. Counter sales are not recorded here.</p>
      {data && (
        <>
          <div className="cards">
            <div className="panel"><span className="muted">Sales</span><h2>{amount(data.totals.revenue)}</h2></div>
            <div className="panel"><span className="muted">Orders</span><h2>{data.totals.orders}</h2></div>
            <div className="panel"><span className="muted">Items sold</span><h2>{data.totals.units}</h2></div>
          </div>
          <section className="panel">
            <h2>Suggested next steps</h2>
            <p className="muted">From fixed rules on your own figures.</p>
            {data.advice.length === 0 && <p>Nothing needs attention.</p>}
            <ul className="list">{data.advice.map((a) => <li key={a.title}><Link to={a.link}>{a.title}</Link><span>{a.why}</span></li>)}</ul>
          </section>
          {data.finishFirst.length > 0 && (
            <section className="panel">
              <h2>Finish these first</h2>
              <p className="muted">Unpublished products, those with customer questions and the most stock value first.</p>
              <ul className="list">{data.finishFirst.map((p) => <li key={p.id}><Link to={`/products/${p.id}`}>{p.sku} {p.title}</Link><span>{p.enquiries > 0 && `${p.enquiries} questions · `}{amount(p.value)} in stock</span></li>)}</ul>
            </section>
          )}
          {data.byDay.length > 0 && (
            <section className="panel">
              <h2>Sales by day</h2>
              <ul className="list">{data.byDay.map((d) => <li key={d.day}><span>{d.day}</span><span className="bar" style={{ width: `${(Number(d.revenue) / top) * 40}%` }} /><span>{amount(d.revenue)}</span></li>)}</ul>
              <p>{data.byChannel.map((c) => `${c.channel === 'SHOP' ? 'Online shop' : c.channel}: ${amount(c.revenue)}`).join(' · ')}</p>
            </section>
          )}
          <section className="panel">
            <h2>Stock</h2>
            {list('Running out within a week', data.stock.runningOut, (i) => `${i.stock_qty} left, about ${i.days_left} days`)}
            {list('Out of stock', data.stock.out, () => 'none left')}
            {list('No recorded sale in this period', data.stock.notSelling, (i) => `${i.stock_qty} in stock`)}
            <p className="muted">Days left is estimated only after two weeks of orders and three separate selling days for that product.</p>
          </section>
          {data.topProducts.length > 0 && (
            <section className="panel">
              <h2>Best sellers</h2>
              <ul className="list">{data.topProducts.map((p) => <li key={p.id}><Link to={`/products/${p.id}`}>{p.title}</Link><span>{p.units} sold, {amount(p.revenue!)}</span></li>)}</ul>
            </section>
          )}
        </>
      )}
      <section className="panel">
        <h2>Advertising plans</h2>
        <p className="muted">A record of what you intend to run and what it brought. Ads are placed by you on the platform itself; nothing is spent from here.</p>
        <form onSubmit={plan}>
          <div className="grid2">
            <label>Name<input name="name" required maxLength={120} /></label>
            <label>Platform<input name="platform" required maxLength={60} placeholder="Instagram" /></label>
            <label>Product<select name="productId" onChange={(e) => suggest(e.target.value)}><option value="">Whole shop</option>{products.map((p) => <option key={p.id} value={p.id}>{p.title}</option>)}</select></label>
            <label>Budget<input name="budget" type="number" min="1" step="0.01" required /></label>
            <label>Starts<input name="startsOn" type="date" required /></label>
            <label>Ends<input name="endsOn" type="date" required /></label>
          </div>
          <label>Ad text<textarea value={copy} onChange={(e) => setCopy(e.target.value)} rows={3} required maxLength={1000} /></label>
          <button className="secondary">Save plan</button>
        </form>
        <ul className="list">
          {plans.map((p) => (
            <li key={p.id}>
              <span>{p.name} · {p.platform} · {amount(p.budget)} · {p.starts_on} to {p.ends_on}{p.spent !== null && ` · spent ${amount(p.spent)}${p.orders !== null ? `, ${p.orders} orders` : ''}`}</span>
              <span className="tag">{p.status.toLowerCase()}</span>
              <span className="row">
                {p.status === 'DRAFT' && can('MANAGE_BUSINESS') && <button className="secondary" onClick={() => act(p.id, { action: 'APPROVE' })}>Approve budget</button>}
                {p.status === 'APPROVED' && <button className="secondary" onClick={() => finish(p.id)}>Record results</button>}
                {(p.status === 'DRAFT' || p.status === 'APPROVED') && <button className="secondary" onClick={() => act(p.id, { action: 'CANCEL' })}>Cancel</button>}
              </span>
            </li>
          ))}
        </ul>
      </section>
    </>
  )
}
