import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { useParams } from 'react-router'
import { AiReview } from '../ai'
import { api, statusLabel, uuid, type Product } from '../api'
import { useSession } from '../session'

type Detail = Product & {
  images: string[]
  history: { action: string; detail: string | null; at: string; full_name: string | null }[]
  movements: { delta: number; balance: number; kind: string; created_at: string }[]
}

export function ProductDetail() {
  const { id } = useParams()
  const { can, reload } = useSession()
  const [product, setProduct] = useState<Detail>()
  const [categories, setCategories] = useState<{ id: string; name: string }[]>([])
  const [message, setMessage] = useState<{ text: string; bad?: boolean }>()
  const [stores, setStores] = useState<{ id: string; name: string }[]>([])
  useEffect(() => { api('GET', '/api/v1/stores').then(setStores).catch(() => {}) }, [])

  const load = useCallback(() => api<Detail>('GET', `/api/v1/products/${id}`).then(setProduct)
    .catch((e) => setMessage({ text: e.message, bad: true })), [id])
  const loadCategories = useCallback(() => api('GET', '/api/v1/categories').then(setCategories).catch(() => {}), [])
  useEffect(() => {
    load()
    loadCategories()
    reload()
  }, [load, loadCategories, reload])

  async function run(work: () => Promise<unknown>, ok: string) {
    try {
      await work()
      setMessage({ text: ok })
    } catch (e) {
      setMessage({ text: (e as Error).message, bad: true })
    }
    await load()
  }

  if (!product) return <p className={message ? 'notice bad' : 'center'}>{message?.text ?? 'Loading…'}</p>
  const p = product
  const editable = can('REVIEW') || p.status === 'DRAFT' || p.status === 'CORRECTION_REQUIRED'
  const canCount = p.status === 'DRAFT' || p.status === 'CORRECTION_REQUIRED' || can('ADJUST_STOCK')

  function saveDetails(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const f = Object.fromEntries(new FormData(e.currentTarget)) as Record<string, string>
    const num = (v?: string) => (v ? Number(v) : null)
    run(() => api('PUT', `/api/v1/products/${p.id}`, {
      version: p.version, title: f.title, description: f.description, barcode: f.barcode, locationCode: f.locationCode,
      categoryId: f.categoryId || null, sellingPrice: num(f.sellingPrice), mrp: num(f.mrp), costPrice: num(f.costPrice),
    }), 'Saved.')
  }

  const workflow = (action: string, ok: string) => run(async () => {
    const reason = action === 'REJECT' ? prompt('What should the operator correct?') : ''
    if (reason === null) throw new Error('Nothing changed.')
    const result = await api('POST', '/api/v1/workflow', { action, ids: [p.id], reason })
    if (result.failed.length) throw new Error(result.failed[0].problem)
  }, ok)

  const addPhoto = (file?: File) => file && run(() => {
    const form = new FormData()
    form.append('file', file)
    return api('POST', `/api/v1/products/${p.id}/images`, form)
  }, 'Photograph added.')

  return (
    <>
      <h1>{p.title || 'Untitled'} <small className="muted">{p.sku}</small></h1>
      <p><span className={`tag ${p.status}`}>{statusLabel[p.status]}</span> {p.status_reason}</p>
      <div className="toolbar">
        {(p.status === 'DRAFT' || p.status === 'CORRECTION_REQUIRED') && <button onClick={() => workflow('SUBMIT', 'Sent for review.')}>Send for review</button>}
        {p.status === 'VERIFICATION_PENDING' && can('REVIEW') && <button onClick={() => workflow('APPROVE', 'Approved.')}>Approve</button>}
        {(p.status === 'VERIFICATION_PENDING' || p.status === 'APPROVED') && can('REVIEW') && <button className="secondary" onClick={() => workflow('REJECT', 'Sent back for correction.')}>Reject</button>}
        {p.status === 'APPROVED' && can('PUBLISH') && <button onClick={() => workflow('PUBLISH', 'Published.')}>Publish</button>}
        {p.status === 'PUBLISHED' && can('PUBLISH') && <button className="secondary" onClick={() => workflow('UNPUBLISH', 'Unpublished.')}>Unpublish</button>}
      </div>
      {message && <p className={`notice ${message.bad ? 'bad' : 'good'}`} role="status">{message.text}</p>}
      <div className="columns">
        <section className="panel">
          <h2>Photographs</h2>
          <div className="thumbs">
            {p.images.map((image) => (
              <div key={image}>
                <a href={`/api/v1/images/${image}/display`} target="_blank" rel="noreferrer"><img src={`/api/v1/images/${image}/thumb`} alt={p.title} /></a>
                {editable && <button className="link" onClick={() => { if (confirm('Delete this photograph permanently?')) run(() => api('DELETE', `/api/v1/products/${p.id}/images/${image}`), 'Photograph deleted.') }}>Delete</button>}
              </div>
            ))}
            {p.images.length === 0 && <p className="muted">No photographs yet.</p>}
          </div>
          {editable && <label>Add photograph<input type="file" accept="image/jpeg,image/png" onChange={(e) => { addPhoto(e.target.files?.[0]); e.target.value = '' }} /></label>}
          <h2>Stock: {p.stock_verified ? p.stock_qty : 'not counted'}</h2>
          {canCount && (
            <form className="row" onSubmit={(e) => {
              e.preventDefault()
              const form = e.currentTarget
              const quantity = Number(new FormData(form).get('quantity'))
              run(() => api('POST', `/api/v1/products/${p.id}/count`, { requestId: uuid(), quantity }), 'Count recorded.').then(() => form.reset())
            }}>
              <input name="quantity" type="number" min="0" required aria-label="Counted quantity" placeholder="Counted quantity" />
              <button>Record count</button>
            </form>
          )}
          <ul className="list">
            {p.movements.map((m, i) => <li key={i}><span>{m.kind.toLowerCase()} {m.delta > 0 ? `+${m.delta}` : m.delta} → {m.balance}</span><span className="muted">{new Date(m.created_at).toLocaleString()}</span></li>)}
          </ul>
        </section>
        <form className="panel" onSubmit={saveDetails} key={p.version}>
          <h2>Details</h2>
          <fieldset disabled={!editable}>
            <label>Name<input name="title" defaultValue={p.title} maxLength={200} /></label>
            <label>Description<textarea name="description" rows={4} defaultValue={p.description} maxLength={4000} /></label>
            <label>
              Category
              <span className="row">
                <select name="categoryId" defaultValue={p.category_id ?? ''} key={categories.length}>
                  <option value="">None</option>
                  {categories.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
                </select>
                {can('REVIEW') && <button type="button" className="secondary" onClick={() => {
                  const name = prompt('New category name')
                  if (name?.trim()) run(() => api('POST', '/api/v1/categories', { name }).then(loadCategories), 'Category added.')
                }}>New</button>}
              </span>
            </label>
            <div className="grid2">
              <label>Selling price<input name="sellingPrice" type="number" step="0.01" min="0.01" defaultValue={p.selling_price ?? ''} /></label>
              <label>MRP<input name="mrp" type="number" step="0.01" min="0.01" defaultValue={p.mrp ?? ''} /></label>
              {can('VIEW_COST') && <label>Cost price<input name="costPrice" type="number" step="0.01" min="0" defaultValue={p.cost_price ?? ''} /></label>}
              <label>Barcode<input name="barcode" defaultValue={p.barcode ?? ''} maxLength={64} /></label>
              <label>Shelf location<input name="locationCode" defaultValue={p.location_code ?? ''} maxLength={60} /></label>
            </div>
            <button>Save details</button>
          </fieldset>
        </form>
      </div>
      {can('REVIEW') && (
        <form className="panel" key={`placement-${p.version}-${stores.length}`} onSubmit={(e) => {
          e.preventDefault()
          const f = Object.fromEntries(new FormData(e.currentTarget)) as Record<string, string>
          run(() => api('PUT', `/api/v1/products/${p.id}/placement`, { group: f.group, label: f.label, storeId: f.storeId || null, brand: f.brand }), 'Saved.')
        }}>
          <h2>Brand, variants and store</h2>
          <div className="grid2">
            <label>Brand<input name="brand" defaultValue={p.brand ?? ''} maxLength={70} /></label>
            <label>Variant group<input name="group" defaultValue={p.variant_group ?? ''} maxLength={80} /></label>
            <label>This variant<input name="label" defaultValue={p.variant_label ?? ''} maxLength={80} placeholder="Size or colour" /></label>
            <label>Store
              <select name="storeId" defaultValue={p.store_id ?? ''}>
                <option value="">Not set</option>
                {stores.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
              </select>
            </label>
          </div>
          <button>Save</button>
        </form>
      )}
      <AiReview productId={p.id} imageCount={p.images.length} onChange={load} />
      <section className="panel">
        <h2>History</h2>
        <ul className="list">
          {p.history.map((h, i) => <li key={i}><span>{h.action.replaceAll('_', ' ').toLowerCase()} {h.detail}</span><span className="muted">{h.full_name}, {new Date(h.at).toLocaleString()}</span></li>)}
        </ul>
      </section>
    </>
  )
}
