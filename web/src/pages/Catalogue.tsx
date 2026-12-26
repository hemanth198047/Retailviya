import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router'
import { api, money } from '../api'

export type Item = { id: string; sku: string; title: string; description: string; selling_price: number; mrp: number | null; category: string | null; variant_group: string | null; variant_label: string | null; available: boolean; image_id: string | null }
export type Data = { name: string; currency: string; whatsapp: string | null; total: number; items: Item[]; collection?: { name: string; template: string } }

export const waLink = (to: string | null, text: string) => `https://wa.me/${to ?? ''}?text=${encodeURIComponent(text)}`

/** Public pages: the whole catalogue, a saved collection (printable) or a single product. */
export function Catalogue() {
  const { slug, collection, sku } = useParams()
  const [q, setQ] = useState('')
  const [page, setPage] = useState(0)
  const [data, setData] = useState<Data>()
  const [error, setError] = useState('')

  useEffect(() => {
    const query = new URLSearchParams({ q, page: String(page), ...(collection && { collection }), ...(sku && { sku }) })
    api<Data>('GET', `/api/public/catalogue/${slug}?${query}`)
      .then((d) => { setData(d); setError(''); document.title = d.collection?.name ?? d.name })
      .catch((e) => setError(e.message))
  }, [slug, collection, sku, q, page])

  if (!data) return <p className="center">{error || 'Loading…'}</p>
  const home = `${location.origin}/c/${slug}`
  const here = location.origin + location.pathname
  const template = data.collection?.template ?? 'GRID'
  const items = sku ? [...data.items].sort((a, b) => Number(b.sku === sku) - Number(a.sku === sku)) : data.items

  return (
    <main>
      <h1>{data.collection ? data.collection.name : data.name}</h1>
      {data.collection && <p className="muted">{data.name}</p>}
      <div className="toolbar noprint">
        {!sku && <input type="search" aria-label="Search products" placeholder="Search products" value={q} onChange={(e) => { setQ(e.target.value); setPage(0) }} />}
        {(sku || collection) && <Link to={`/c/${slug}`}>All products</Link>}
        <a className="button secondary" href={waLink(null, `${data.collection?.name ?? items[0]?.title ?? data.name}: ${here}`)} target="_blank" rel="noreferrer">Share on WhatsApp</a>
        {collection && <button className="secondary" onClick={() => print()}>Print or save as PDF</button>}
      </div>
      {items.length === 0 && <p className="muted">No products to show yet.</p>}
      {template === 'PRICELIST' ? (
        <div className="tablewrap"><table>
          <thead><tr><th>Product</th><th>Code</th><th>Price</th></tr></thead>
          <tbody>{items.map((p) => <tr key={p.id}><td>{p.title} {p.variant_label}</td><td>{p.sku}</td><td>{money(p.selling_price, data.currency)}</td></tr>)}</tbody>
        </table></div>
      ) : (
        <div className={template === 'LIST' ? 'rows' : 'cards'}>
          {items.map((p) => (
            <article key={p.id} className="panel">
              {p.image_id && <img src={`/api/public/catalogue/${slug}/images/${p.image_id}/display`} alt={p.title} />}
              <div>
                <h2><Link to={`/c/${slug}/p/${p.sku}`}>{p.title}</Link> {p.variant_label && <small className="muted">{p.variant_label}</small>}</h2>
                <p>
                  <b>{money(p.selling_price, data.currency)}</b>{' '}
                  {p.mrp != null && p.mrp > p.selling_price && <span className="muted">MRP {money(p.mrp, data.currency)}</span>}
                </p>
                {p.description && <p>{p.description}</p>}
                {!p.available && <p className="badtext">Out of stock</p>}
                {data.whatsapp && (
                  <a className="button noprint" target="_blank" rel="noreferrer"
                    href={waLink(data.whatsapp, `I am interested in ${p.title} (${p.sku}), ${money(p.selling_price, data.currency)}. ${home}/p/${p.sku}`)}>
                    Ask on WhatsApp
                  </a>
                )}
              </div>
            </article>
          ))}
        </div>
      )}
      {data.total > 48 && (
        <div className="toolbar noprint">
          <button className="secondary" disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</button>
          <button className="secondary" disabled={(page + 1) * 48 >= data.total} onClick={() => setPage(page + 1)}>Next</button>
        </div>
      )}
    </main>
  )
}
