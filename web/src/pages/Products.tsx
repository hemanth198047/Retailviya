import { useCallback, useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { api, money, statusLabel, type Product } from '../api'
import { useSession } from '../session'

export function Products() {
  const { me, can } = useSession()
  const [params, setParams] = useSearchParams()
  const status = params.get('status') ?? ''
  const q = params.get('q') ?? ''
  const page = Number(params.get('page') ?? 0)
  const [data, setData] = useState<{ total: number; items: Product[] }>()
  const [selected, setSelected] = useState<Set<string>>(new Set())
  const [message, setMessage] = useState('')

  const [stores, setStores] = useState<{ id: string; name: string }[]>([])
  useEffect(() => { api('GET', '/api/v1/stores').then(setStores).catch(() => {}) }, [])

  async function bulk(change: Record<string, string>) {
    try {
      const result = await api('POST', '/api/v1/products/bulk', { ids: [...selected], ...change })
      setMessage(`${result.changed} updated.`)
      load()
    } catch (e) {
      setMessage((e as Error).message)
    }
  }

  const load = useCallback(() => {
    api('GET', `/api/v1/products?status=${status}&q=${encodeURIComponent(q)}&page=${page}`)
      .then(setData)
      .catch((e) => setMessage(e.message))
  }, [status, q, page])
  useEffect(() => {
    setSelected(new Set())
    load()
  }, [load])

  const filter = (key: string, value: string) =>
    setParams((p) => { p.set(key, value); if (key !== 'page') p.delete('page'); return p }, { replace: true })

  async function act(action: string) {
    let reason: string | null = ''
    if (action === 'REJECT') reason = prompt('What should the operator correct?')
    if (reason === null) return
    try {
      const result = await api('POST', '/api/v1/workflow', { action, ids: [...selected], reason })
      setMessage(`${result.done.length} done.` + result.failed.map((f: { problem: string }) => ` ${f.problem}.`).join(''))
      setSelected(new Set())
      load()
    } catch (e) {
      setMessage((e as Error).message)
    }
  }

  const toggle = (id: string) => {
    const next = new Set(selected)
    if (!next.delete(id)) next.add(id)
    setSelected(next)
  }
  const items = data?.items ?? []
  const all = items.length > 0 && items.every((p) => selected.has(p.id))

  return (
    <>
      <h1>Products</h1>
      <div className="toolbar">
        <input type="search" aria-label="Search" placeholder="Name, SKU or barcode" value={q} onChange={(e) => filter('q', e.target.value)} />
        <select aria-label="Status" value={status} onChange={(e) => filter('status', e.target.value)}>
          <option value="">All statuses</option>
          {Object.entries(statusLabel).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
        </select>
        {can('REVIEW') && <a className="button secondary" href="/api/v1/export/products.csv">Export CSV</a>}
      </div>
      {selected.size > 0 && (
        <div className="toolbar">
          <span>{selected.size} selected</span>
          <button onClick={() => act('SUBMIT')}>Send for review</button>
          {can('REVIEW') && <button onClick={() => act('APPROVE')}>Approve</button>}
          {can('REVIEW') && <button className="secondary" onClick={() => act('REJECT')}>Reject</button>}
          {can('PUBLISH') && <button onClick={() => act('PUBLISH')}>Publish</button>}
          {can('PUBLISH') && <button className="secondary" onClick={() => act('UNPUBLISH')}>Unpublish</button>}
          {can('REVIEW') && stores.length > 0 && (
            <select aria-label="Move to store" value="" onChange={(e) => bulk({ storeId: e.target.value })}>
              <option value="">Move to store…</option>
              {stores.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
            </select>
          )}
          {can('REVIEW') && <button className="secondary" onClick={() => {
            const group = prompt('Variant group name, for example “Cotton kurta”')
            if (group?.trim()) bulk({ variantGroup: group })
          }}>Group as variants</button>}
          {can('PUBLISH') && (
            <select aria-label="Make catalogue" value="" onChange={(e) => {
              const template = e.target.value
              const name = prompt('Catalogue name, for example “Diwali gifts”')
              if (name?.trim()) api('POST', '/api/v1/collections', { name, template, productIds: [...selected] })
                .then(() => setMessage('Catalogue made. It is under Share.'), (x) => setMessage(x.message))
            }}>
              <option value="">Make catalogue…</option>
              <option value="GRID">Picture grid</option>
              <option value="LIST">Picture list</option>
              <option value="PRICELIST">Price list</option>
            </select>
          )}
          <Link className="button secondary" to={`/labels?ids=${[...selected].join(',')}`}>Print labels</Link>
        </div>
      )}
      {message && <p className="notice" role="status">{message}</p>}
      {data && items.length === 0 ? (
        <p className="panel">No products match. <Link to="/capture">Capture a product</Link>.</p>
      ) : (
        <div className="tablewrap" tabIndex={0}>
          <table>
            <thead>
              <tr>
                <th><input type="checkbox" aria-label="Select all" checked={all}
                  onChange={() => setSelected(all ? new Set() : new Set(items.map((p) => p.id)))} /></th>
                <th>Photo</th><th>Name</th><th>SKU</th><th>Barcode</th><th>Category</th><th>Price</th><th>Qty</th><th>Missing</th><th>Status</th>
              </tr>
            </thead>
            <tbody>
              {items.map((p) => (
                <tr key={p.id}>
                  <td><input type="checkbox" aria-label={`Select ${p.sku}`} checked={selected.has(p.id)} onChange={() => toggle(p.id)} /></td>
                  <td>{p.image_id ? <img className="thumb" src={`/api/v1/images/${p.image_id}/thumb`} alt="" loading="lazy" /> : '—'}</td>
                  <td><Link to={`/products/${p.id}`}>{p.title || 'Untitled'}</Link></td>
                  <td>{p.sku}</td>
                  <td>{p.barcode ?? '—'}</td>
                  <td>{p.category ?? '—'}</td>
                  <td>{money(p.selling_price, me.business.currency)}</td>
                  <td>{p.stock_verified ? p.stock_qty : '—'}</td>
                  <td className="badtext">
                    {[!p.title && 'name', p.selling_price == null && 'price', !p.image_count && 'photo', !p.stock_verified && 'count'].filter(Boolean).join(', ')}
                  </td>
                  <td><span className={`tag ${p.status}`}>{statusLabel[p.status]}</span></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {data && data.total > 50 && (
        <div className="toolbar">
          <button className="secondary" disabled={page === 0} onClick={() => filter('page', String(page - 1))}>Previous</button>
          <span>Page {page + 1} of {Math.ceil(data.total / 50)} ({data.total} products)</span>
          <button className="secondary" disabled={(page + 1) * 50 >= data.total} onClick={() => filter('page', String(page + 1))}>Next</button>
        </div>
      )}
    </>
  )
}
