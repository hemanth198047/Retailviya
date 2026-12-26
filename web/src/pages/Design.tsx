import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { api } from '../api'
import { drawSlide, FORMATS, loadImage, themes, type Brand, type Format } from '../draw'
import { useNotice } from '../notice'
import { useSession } from '../session'
import { download, ThemeSelect, useBrand, useProducts } from '../studio'

type Poster = { format: Format; theme: string; productId: string; headline: string; caption: string; price: string }
type Saved = { id: string; name: string; data: string }

export function Design() {
  const { me, can } = useSession()
  const { brand, load } = useBrand()
  const { run, view } = useNotice()
  const [search, setSearch] = useState('')
  const products = useProducts(search)
  const [poster, setPoster] = useState<Poster>({ format: 'square', theme: 'brand', productId: '', headline: '', caption: '', price: '' })
  const [saved, setSaved] = useState<Saved[]>([])
  const canvas = useRef<HTMLCanvasElement>(null)
  const set = (change: Partial<Poster>) => setPoster((p) => ({ ...p, ...change }))
  const loadSaved = useCallback(() => api<Saved[]>('GET', '/api/v1/designs?kind=POSTER').then(setSaved).catch(() => {}), [])
  useEffect(() => { loadSaved() }, [loadSaved])

  useEffect(() => {
    if (!brand || !canvas.current) return
    let stale = false
    const { w, h } = FORMATS[poster.format]
    const product = products.find((p) => p.id === poster.productId)
    const source = product?.image ?? (poster.productId ? `/api/v1/products/${poster.productId}` : '')
    Promise.all([
      product ? loadImage(source) : poster.productId
        ? api('GET', source).then((p) => p.marketing_image_id ? loadImage(`/api/v1/images/${p.marketing_image_id}/display`) : undefined) : undefined,
      brand.logo ? loadImage(brand.logo) : undefined,
    ]).then(([image, logo]) => {
      const c = canvas.current
      if (stale || !c) return
      c.width = w
      c.height = h
      drawSlide(c.getContext('2d')!, w, h, themes(brand)[poster.theme].theme,
        { image, headline: poster.headline, caption: poster.caption, price: poster.price }, [me.business.name, brand.tagline].filter(Boolean).join(' · '), logo)
    }).catch(() => {})
    return () => { stale = true }
  }, [brand, poster, products, me.business.name])

  if (!brand) return <p className="center">Loading…</p>
  const pick = (id: string) => {
    const p = products.find((x) => x.id === id)
    set({ productId: id, headline: themes(brand)[poster.theme].greeting || p?.title || '', price: p?.price ?? '', caption: p?.title ?? '' })
  }

  return (
    <>
      <h1>Design</h1>
      {view}
      <div className="columns">
        <section className="panel">
          <label>Find a product<input type="search" value={search} onChange={(e) => setSearch(e.target.value)} /></label>
          <label>Product
            <select value={poster.productId} onChange={(e) => pick(e.target.value)}>
              <option value="">No picture</option>
              {poster.productId && !products.some((p) => p.id === poster.productId) && <option value={poster.productId}>Saved product</option>}
              {products.map((p) => <option key={p.id} value={p.id}>{p.title}</option>)}
            </select>
          </label>
          <label>Size
            <select value={poster.format} onChange={(e) => set({ format: e.target.value as Format })}>
              {Object.entries(FORMATS).map(([k, v]) => <option key={k} value={k}>{v.label}</option>)}
            </select>
          </label>
          <ThemeSelect brand={brand} value={poster.theme} onChange={(theme) => set({ theme, headline: themes(brand)[theme].greeting || poster.headline })} />
          <label>Headline<input value={poster.headline} maxLength={120} onChange={(e) => set({ headline: e.target.value })} /></label>
          <label>Caption<textarea rows={2} maxLength={200} value={poster.caption} onChange={(e) => set({ caption: e.target.value })} /></label>
          <label>Price line<input value={poster.price} maxLength={40} onChange={(e) => set({ price: e.target.value })} /></label>
          <div className="toolbar">
            <button onClick={() => canvas.current?.toBlob((b) => b && download(b, 'poster.png'), 'image/png')}>Download picture</button>
            {can('PUBLISH') && <button className="secondary" onClick={() => {
              const name = prompt('Name this design')
              if (name?.trim()) run(async () => { await api('POST', '/api/v1/designs', { kind: 'POSTER', name, data: JSON.stringify(poster) }); await loadSaved() }, 'Design saved.')
            }}>Save design</button>}
          </div>
          <ul className="list">
            {saved.map((d) => (
              <li key={d.id}>
                <button className="link" onClick={() => setPoster(JSON.parse(d.data))}>{d.name}</button>
                {can('PUBLISH') && <button className="link" onClick={() => { if (confirm(`Delete “${d.name}”?`)) run(async () => { await api('DELETE', `/api/v1/designs/${d.id}`); await loadSaved() }) }}>Delete</button>}
              </li>
            ))}
          </ul>
        </section>
        <section className="panel"><canvas ref={canvas} className="preview" role="img" aria-label="Poster preview" /></section>
      </div>
      {can('PUBLISH') && <BrandKit key={JSON.stringify(brand).length} brand={brand} onSaved={load} />}
      <Calendar />
    </>
  )
}

function BrandKit({ brand, onSaved }: { brand: Brand; onSaved: () => void }) {
  const { run, view } = useNotice()
  const [logo, setLogo] = useState(brand.logo ?? null)

  function save(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const f = Object.fromEntries(new FormData(e.currentTarget)) as Record<string, string>
    run(async () => { await api('PUT', '/api/v1/brand', { primaryColor: f.primaryColor, accentColor: f.accentColor, tagline: f.tagline, logo }); onSaved() }, 'Brand saved.')
  }

  return (
    <form className="panel" onSubmit={save}>
      <h2>Brand kit</h2>
      {view}
      <div className="grid2">
        <label>Main colour<input type="color" name="primaryColor" defaultValue={brand.primary_color} /></label>
        <label>Accent colour<input type="color" name="accentColor" defaultValue={brand.accent_color} /></label>
        <label>Tagline<input name="tagline" defaultValue={brand.tagline} maxLength={120} /></label>
        <label>Logo, PNG or JPEG under 200 KB<input type="file" accept="image/png,image/jpeg" onChange={(e) => {
          const file = e.target.files?.[0]
          if (!file) return
          if (file.size > 200_000) { run(async () => { throw new Error('The logo is over 200 KB.') }); return }
          const reader = new FileReader()
          reader.onload = () => setLogo(reader.result as string)
          reader.readAsDataURL(file)
        }} /></label>
      </div>
      {logo && <p><img src={logo} alt="Logo" height={48} /> <button type="button" className="link" onClick={() => setLogo(null)}>Remove logo</button></p>}
      <button>Save brand</button>
    </form>
  )
}

type Entry = { id: string; campaign: string; on_date: string; channel: string; caption: string; done: boolean }

function Calendar() {
  const { me, can } = useSession()
  const { run, view } = useNotice()
  const [entries, setEntries] = useState<Entry[]>([])
  const [caption, setCaption] = useState('')
  const load = useCallback(() => api<Entry[]>('GET', '/api/v1/calendar').then(setEntries).catch(() => {}), [])
  useEffect(() => { load() }, [load])
  const shop = `${location.origin}/c/${me.business.slug}`
  const starters = [`New arrivals at ${me.business.name}. See them here: ${shop}`,
    `Festival collection now at ${me.business.name}. Visit us or browse: ${shop}`, `Looking for a gift? Browse ${me.business.name}: ${shop}`]

  return (
    <section className="panel">
      <h2>Content calendar</h2>
      <p className="muted">Plan what to post and when. Posting is done by you; nothing is published automatically.</p>
      {view}
      {can('PUBLISH') && (
        <form onSubmit={(e) => {
          e.preventDefault()
          const form = e.currentTarget
          run(async () => { await api('POST', '/api/v1/calendar', { ...Object.fromEntries(new FormData(form)), caption }); form.reset(); setCaption(''); await load() }, 'Added.')
        }}>
          <div className="grid2">
            <label>Campaign<input name="campaign" maxLength={120} /></label>
            <label>Date<input name="onDate" type="date" required /></label>
            <label>Channel<select name="channel"><option>WhatsApp status</option><option>Instagram</option><option>Facebook</option><option>In shop</option></select></label>
            <label>Starter text<select value="" onChange={(e) => setCaption(e.target.value)}><option value="">Choose…</option>{starters.map((s) => <option key={s} value={s}>{s.slice(0, 40)}…</option>)}</select></label>
          </div>
          <label>Post text<textarea required rows={3} maxLength={1000} value={caption} onChange={(e) => setCaption(e.target.value)} /></label>
          <button>Add to calendar</button>
        </form>
      )}
      <ul className="list">
        {entries.map((e) => (
          <li key={e.id}>
            <span><strong>{e.on_date}</strong> {e.channel} {e.campaign && <span className="tag">{e.campaign}</span>} {e.done && '(done)'}<br />{e.caption}</span>
            <span className="row">
              <button className="secondary" onClick={() => run(() => navigator.clipboard.writeText(e.caption), 'Copied.')}>Copy</button>
              {can('PUBLISH') && <button className="secondary" onClick={() => run(async () => { await api('PUT', `/api/v1/calendar/${e.id}`, { done: !e.done }); await load() })}>{e.done ? 'Not done' : 'Done'}</button>}
              {can('PUBLISH') && <button className="link" onClick={() => { if (confirm('Delete this entry?')) run(async () => { await api('DELETE', `/api/v1/calendar/${e.id}`); await load() }) }}>Delete</button>}
            </span>
          </li>
        ))}
      </ul>
    </section>
  )
}
