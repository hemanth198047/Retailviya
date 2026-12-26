import { SupplierInbox } from '../supplierInbox'
import { useCallback, useEffect, useState } from 'react'
import { api, uuid } from '../api'
import { useNotice } from '../notice'
import { useSession } from '../session'

type Supplier = { id: string; name: string; mapping: string; image_permission: boolean; permission_note: string | null }
type Sheet = { name: string; headings: string[]; rows: string[][] }
type Outcome = { created: number; dryRun: boolean; problems: { row: number; title: string; problem: string }[] }

const FIELDS: [string, string, RegExp][] = [
  ['title', 'Name', /name|title|product|item|desc/i], ['sellingPrice', 'Selling price', /sell|price|rate/i],
  ['mrp', 'MRP', /mrp/i], ['costPrice', 'Cost price', /cost|purchase/i], ['barcode', 'Barcode', /barcode|ean|upc|gtin/i],
  ['supplierRef', 'Supplier code', /code|sku|ref/i], ['category', 'Category', /categ/i],
  ['variantGroup', 'Variant group', /group|model/i], ['variantLabel', 'Variant (size, colour)', /size|colou?r|variant/i],
]

export function Import() {
  const { can } = useSession()
  const { run, view } = useNotice()
  const [suppliers, setSuppliers] = useState<Supplier[]>([])
  const [supplierId, setSupplierId] = useState('')
  const [sheet, setSheet] = useState<Sheet>()
  const [mapping, setMapping] = useState<Record<string, string>>({})
  const [allowSameName, setAllowSameName] = useState(false)
  const [outcome, setOutcome] = useState<Outcome>()
  const [pictures, setPictures] = useState<{ file: string; result: string }[]>([])
  const supplier = suppliers.find((s) => s.id === supplierId)
  const load = useCallback(() => api<Supplier[]>('GET', '/api/v1/suppliers').then(setSuppliers).catch(() => {}), [])
  useEffect(() => { load() }, [load])

  if (!can('REVIEW')) return <p className="panel">Imports need review rights. Ask the owner or a manager.</p>

  const choose = (file?: File) => file && run(async () => {
    const form = new FormData()
    form.append('file', file)
    const data = await api('POST', '/api/v1/imports/preview', form)
    const saved: Record<string, string> = JSON.parse(supplier?.mapping ?? '{}')
    const guess: Record<string, string> = {}
    const used = new Set<string>()
    for (const [key, , pattern] of FIELDS) {
      const heading = data.headings.includes(saved[key]) ? saved[key] : data.headings.find((h: string) => !used.has(h) && pattern.test(h))
      if (heading) { guess[key] = heading; used.add(heading) }
    }
    setMapping(guess)
    setSheet({ name: file.name, ...data })
    setOutcome(undefined)
  })

  const send = (dryRun: boolean) => run(async () => {
    const rows = sheet!.rows.map((r) => Object.fromEntries(FIELDS.map(([key]) => [key, mapping[key] ? r[sheet!.headings.indexOf(mapping[key])] ?? '' : null])))
    setOutcome(await api('POST', '/api/v1/imports', {
      supplierId: supplierId || null, fileName: sheet!.name, mapping: JSON.stringify(mapping), dryRun, allowSameName, rows,
    }))
    if (!dryRun) { setSheet(undefined); load() }
  })

  return (
    <>
      <h1>Import</h1>
      {view}
      <section className="panel">
        <h2>Supplier</h2>
        <form className="row" onSubmit={(e) => {
          e.preventDefault()
          const form = e.currentTarget
          run(async () => {
            const made = await api('POST', '/api/v1/suppliers', { name: new FormData(form).get('name') })
            form.reset()
            await load()
            setSupplierId(made.id)
          }, 'Supplier added.')
        }}>
          <input name="name" placeholder="New supplier name" aria-label="New supplier name" required maxLength={120} />
          <button className="secondary">Add</button>
        </form>
        <label>Importing from
          <select value={supplierId} onChange={(e) => setSupplierId(e.target.value)}>
            <option value="">No supplier (your own list)</option>
            {suppliers.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
          </select>
        </label>
        {supplier && (
          <p>
            {supplier.image_permission ? `Photographs may be published: ${supplier.permission_note}` : 'No permission recorded to publish this supplier’s photographs.'}{' '}
            {can('PUBLISH') && <button className="link" onClick={() => {
              const note = supplier.image_permission ? '' : prompt('Who gave permission, and when?')
              if (note === null) return
              run(async () => { await api('PUT', `/api/v1/suppliers/${supplier.id}`, { imagePermission: !supplier.image_permission, permissionNote: note }); await load() }, 'Saved.')
            }}>{supplier.image_permission ? 'Withdraw permission' : 'Record permission'}</button>}
          </p>
        )}
      </section>

      <section className="panel">
        <h2>Product list</h2>
        <p className="muted">CSV, Excel (.xlsx) or a text PDF, up to 2000 rows. PDF columns are guessed, so check them. Imports make drafts: stock still has to be counted.</p>
        <label>File<input type="file" accept=".csv,.xlsx,.pdf" onChange={(e) => { choose(e.target.files?.[0]); e.target.value = '' }} /></label>
        {sheet && (
          <>
            <div className="grid2">
              {FIELDS.map(([key, label]) => (
                <label key={key}>{label}
                  <select value={mapping[key] ?? ''} onChange={(e) => { setMapping({ ...mapping, [key]: e.target.value }); setOutcome(undefined) }}>
                    <option value="">Not in the file</option>
                    {sheet.headings.map((h, i) => <option key={i} value={h}>{h || `Column ${i + 1}`}</option>)}
                  </select>
                </label>
              ))}
            </div>
            <div className="tablewrap" tabIndex={0}><table>
              <thead><tr>{sheet.headings.map((h, i) => <th key={i}>{h}</th>)}</tr></thead>
              <tbody>{sheet.rows.slice(0, 5).map((r, i) => <tr key={i}>{r.map((c, j) => <td key={j}>{c}</td>)}</tr>)}</tbody>
            </table></div>
            <label className="check"><input type="checkbox" checked={allowSameName} onChange={(e) => { setAllowSameName(e.target.checked); setOutcome(undefined) }} />Allow two products with the same name</label>
            <div className="toolbar">
              <button className="secondary" disabled={!mapping.title} onClick={() => send(true)}>Check {sheet.rows.length} rows</button>
              <button disabled={!outcome?.dryRun || outcome.created === 0} onClick={() => send(false)}>Import {outcome?.dryRun ? outcome.created : ''} products</button>
            </div>
          </>
        )}
        {outcome && (
          <>
            <p role="status">{outcome.dryRun ? `${outcome.created} rows are ready.` : `${outcome.created} draft products created.`} {outcome.problems.length} rows skipped.</p>
            <ul className="list">{outcome.problems.slice(0, 100).map((p) => <li key={p.row}><span>Row {p.row} {p.title}</span><span className="badtext">{p.problem}</span></li>)}</ul>
          </>
        )}
      </section>

      <section className="panel">
        <h2>Photographs</h2>
        <p className="muted">Name each picture after the SKU, barcode or supplier code, for example L1.jpg and L1_2.jpg. Choose pictures or one ZIP, up to 15 MB at a time.</p>
        <label>Pictures<input type="file" multiple accept=".zip,image/jpeg,image/png" onChange={(e) => {
          const files = [...(e.target.files ?? [])]
          e.target.value = ''
          if (files.length) run(async () => {
            const form = new FormData()
            files.forEach((f) => form.append('file', f))
            setPictures((await api('POST', `/api/v1/imports/images${supplierId ? `?supplierId=${supplierId}` : ''}`, form)).results)
          })
        }} /></label>
        <ul className="list">{pictures.map((p) => <li key={p.file}><span>{p.file}</span><span className={p.result === 'Added' ? 'muted' : 'badtext'}>{p.result}</span></li>)}</ul>
      </section>
      <SupplierInbox supplier={supplier} />
      {can('ADJUST_STOCK') && <Reconcile />}
    </>
  )
}

type Line = { sku: string; title?: string; recorded?: number; counted?: number; problem?: string }

function Reconcile() {
  const { run, view } = useNotice()
  const [text, setText] = useState('')
  const [result, setResult] = useState<{ lines: Line[]; applied: boolean; request: string }>()

  const send = (apply: boolean) => run(async () => {
    const lines = text.split('\n').map((l) => l.trim()).filter(Boolean).map((l) => {
      const match = l.match(/^(.+?)[,;\t ]+(\d+)$/)
      if (!match) throw new Error(`Cannot read the line “${l}”. Write SKU, then quantity.`)
      return { sku: match[1].trim(), quantity: Number(match[2]) }
    })
    const request = result && !result.applied ? result.request : uuid()
    const answer = await api<{ lines: Line[]; applied: boolean }>('POST', '/api/v1/inventory/reconcile', { requestId: request, apply, lines })
    setResult({ ...answer, request })
  }, apply ? 'Stock updated.' : undefined)

  return (
    <section className="panel">
      <h2>Stock reconciliation</h2>
      <p className="muted">One line for each product: SKU or barcode, then the counted quantity.</p>
      {view}
      <label>Counted list<textarea rows={5} value={text} onChange={(e) => { setText(e.target.value); setResult(undefined) }} placeholder={'SKU-000001, 4'} /></label>
      <div className="toolbar">
        <button className="secondary" disabled={!text.trim()} onClick={() => send(false)}>Compare</button>
        <button disabled={!result || result.applied} onClick={() => send(true)}>Apply counts</button>
      </div>
      <ul className="list">
        {result?.lines.map((l, i) => <li key={i}><span>{l.sku} {l.title}</span>{l.problem ? <span className="badtext">{l.problem}</span> : <span>recorded {l.recorded}, counted {l.counted}</span>}</li>)}
      </ul>
    </section>
  )
}
