import { useCallback, useEffect, useState } from 'react'
import { api } from '../api'
import { useNotice } from '../notice'
import { useSession } from '../session'

type Data = {
  catalogueOn: boolean
  feeds: { key: string; label: string; ready: number; problemCount: number; problems: { id: string; sku: string; problem: string }[] }[]
  history: { channel: string; action: string; included: number; problems: number; at: string }[]
  blocked: { name: string; needs: string }[]
}

export function Channels() {
  const { can } = useSession()
  const { run, view } = useNotice()
  const [data, setData] = useState<Data>()
  const [channel, setChannel] = useState('Amazon')
  const [text, setText] = useState('')
  const [problems, setProblems] = useState<{ order: string; problem: string }[]>([])
  const load = useCallback(() => api<Data>('GET', '/api/v1/channels').then(setData).catch(() => {}), [])
  useEffect(() => { load() }, [load])

  if (!can('PUBLISH')) return <p className="panel">Channels are handled by managers and the owner.</p>

  const importOrders = () => run(async () => {
    const lines = text.split('\n').map((l) => l.trim()).filter(Boolean).map((l) => {
      const [orderRef, sku, quantity, price] = l.split(',').map((x) => x.trim())
      if (!price) throw new Error(`Cannot read “${l}”. Write order number, SKU, quantity, price.`)
      return { orderRef, sku, quantity: Number(quantity), price: Number(price) }
    })
    const result = await api('POST', '/api/v1/channels/orders', { channel, lines })
    setProblems(result.problems)
    if (result.imported) setText('')
    await load()
    if (!result.imported) throw new Error('No orders were imported.')
  }, 'Orders imported. Confirm them under Orders to take the items out of stock.')

  return (
    <>
      <h1>Channels</h1>
      {view}
      {data && !data.catalogueOn && <p className="notice bad">Product files link to your public catalogue. Switch it on in Settings first.</p>}
      {data?.feeds.map((f) => (
        <section className="panel" key={f.key}>
          <h2>{f.label}</h2>
          <p>{f.ready} published products are ready. {f.problemCount} need attention.</p>
          {f.ready > 0 && data.catalogueOn && <p><a className="button secondary" href={`/api/v1/channels/${f.key}/feed.csv`} onClick={() => setTimeout(load, 1500)}>Download product file</a></p>}
          <p className="muted">Upload the file in the channel’s own product manager. Download it again when prices or stock change.</p>
          {f.problems.length > 0 && (
            <details><summary>What needs attention</summary>
              <ul className="list">{f.problems.map((p) => <li key={p.id}><a href={`/products/${p.id}`}>{p.sku}</a><span>{p.problem}</span></li>)}</ul>
            </details>
          )}
        </section>
      ))}
      <section className="panel">
        <h2>Marketplace orders</h2>
        <label>Marketplace<input value={channel} onChange={(e) => setChannel(e.target.value)} maxLength={40} /></label>
        <label>One item per line: order number, SKU, quantity, price<textarea rows={4} value={text} onChange={(e) => setText(e.target.value)} placeholder="404-123, SKU-000001, 2, 450" /></label>
        <button className="secondary" disabled={!text.trim() || !channel.trim()} onClick={importOrders}>Import orders</button>
        <ul className="list">{problems.map((p) => <li key={p.order}><span>{p.order}</span><span className="badtext">{p.problem}</span></li>)}</ul>
      </section>
      <section className="panel">
        <h2>Not connected</h2>
        <p className="muted">These need an account or approval from another company, so nothing is sent to them.</p>
        <ul className="list">{data?.blocked.map((b) => <li key={b.name}><span>{b.name}</span><span className="muted">{b.needs}</span></li>)}</ul>
      </section>
      {!!data?.history.length && (
        <section className="panel">
          <h2>History</h2>
          <ul className="list">{data.history.map((h, i) => <li key={i}><span>{h.channel}: {h.action === 'FEED' ? 'file downloaded' : 'orders imported'}, {h.included} included, {h.problems} with problems</span><span className="muted">{new Date(h.at).toLocaleString()}</span></li>)}</ul>
        </section>
      )}
    </>
  )
}
