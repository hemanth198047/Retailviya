import { useEffect, useState } from 'react'
import { useParams } from 'react-router'
import { api, money } from '../api'

type Item = { id: string; sku: string; title: string; description: string; selling_price: number; mrp: number | null; category: string | null; available: boolean; image_id: string | null }
type Data = { name: string; currency: string; whatsapp: string | null; total: number; items: Item[] }

export function Catalogue() {
  const { slug } = useParams()
  const [q, setQ] = useState('')
  const [page, setPage] = useState(0)
  const [data, setData] = useState<Data>()
  const [error, setError] = useState('')

  useEffect(() => {
    api<Data>('GET', `/api/public/catalogue/${slug}?q=${encodeURIComponent(q)}&page=${page}`)
      .then((d) => { setData(d); setError(''); document.title = d.name })
      .catch((e) => setError(e.message))
  }, [slug, q, page])

  if (!data) return <p className="center">{error || 'Loading…'}</p>
  const link = `${location.origin}/c/${slug}`
  const wa = (to: string | null, text: string) => `https://wa.me/${to ?? ''}?text=${encodeURIComponent(text)}`

  return (
    <main>
      <h1>{data.name}</h1>
      <div className="toolbar">
        <input type="search" aria-label="Search products" placeholder="Search products" value={q} onChange={(e) => { setQ(e.target.value); setPage(0) }} />
        <a className="button secondary" href={wa(null, `${data.name} catalogue: ${link}`)} target="_blank" rel="noreferrer">Share on WhatsApp</a>
      </div>
      {data.items.length === 0 && <p className="muted">No products to show yet.</p>}
      <div className="cards">
        {data.items.map((p) => (
          <article key={p.id} className="panel">
            {p.image_id && <img src={`/api/public/catalogue/${slug}/images/${p.image_id}/display`} alt={p.title} loading="lazy" />}
            <h2>{p.title}</h2>
            <p>
              <b>{money(p.selling_price, data.currency)}</b>{' '}
              {p.mrp != null && p.mrp > p.selling_price && <span className="muted">MRP {money(p.mrp, data.currency)}</span>}
            </p>
            {p.description && <p>{p.description}</p>}
            {!p.available && <p className="badtext">Out of stock</p>}
            {data.whatsapp && (
              <a className="button" target="_blank" rel="noreferrer"
                href={wa(data.whatsapp, `I am interested in ${p.title} (${p.sku}), ${money(p.selling_price, data.currency)}. ${link}`)}>
                Ask on WhatsApp
              </a>
            )}
          </article>
        ))}
      </div>
      {data.total > 48 && (
        <div className="toolbar">
          <button className="secondary" disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</button>
          <button className="secondary" disabled={(page + 1) * 48 >= data.total} onClick={() => setPage(page + 1)}>Next</button>
        </div>
      )}
    </main>
  )
}
