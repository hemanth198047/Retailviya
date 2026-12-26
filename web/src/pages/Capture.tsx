import { useCallback, useEffect, useMemo, useRef, useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import { api, uuid, type Product } from '../api'
import { pending, remove, save, sync, type Capture as Item } from '../outbox'
import { decodeFromPhoto, Scanner } from '../scan'
import { canListen, listen, parseSpoken } from '../voice'
import { useSession } from '../session'

function beep() {
  try {
    const ctx = new AudioContext()
    const osc = ctx.createOscillator()
    osc.connect(ctx.destination)
    osc.frequency.value = 880
    osc.start()
    osc.stop(ctx.currentTime + 0.12)
    osc.onended = () => ctx.close()
  } catch {
    // Sound is a convenience only.
  }
}

const number = (v: string) => (v.trim() === '' ? null : Number(v))
const empty = { barcode: '', title: '', sellingPrice: '', mrp: '', quantity: '' }

export function Capture() {
  const { me } = useSession()
  const [fields, setFields] = useState(empty)
  const [location, setLocation] = useState(() => localStorage.getItem('shelf') ?? '')
  const [photos, setPhotos] = useState<Blob[]>([])
  const [queue, setQueue] = useState<Item[]>([])
  const [scanning, setScanning] = useState(false)
  const [match, setMatch] = useState<Product | null>(null)
  const [message, setMessage] = useState<{ text: string; bad?: boolean } | null>(null)
  const barcodeInput = useRef<HTMLInputElement>(null)

  const previews = useMemo(() => photos.map((p) => URL.createObjectURL(p)), [photos])
  useEffect(() => () => previews.forEach(URL.revokeObjectURL), [previews])

  const refresh = useCallback(() => void pending(me.id).then(setQueue), [me.id])
  const upload = useCallback(() => void sync(me.id, refresh), [me.id, refresh])
  useEffect(() => {
    refresh()
    upload()
    window.addEventListener('online', upload)
    const timer = setInterval(upload, 30_000)
    return () => {
      window.removeEventListener('online', upload)
      clearInterval(timer)
    }
  }, [refresh, upload])

  // Fetch the barcode library while online, so reading barcodes also works offline later.
  useEffect(() => void import('@zxing/browser').catch(() => {}), [])

  const set = (key: keyof typeof empty) => (e: { target: { value: string } }) => setFields((f) => ({ ...f, [key]: e.target.value }))

  const lookup = useCallback(async (code: string) => {
    setMatch(null)
    if (!code) return
    try {
      const result = await api('GET', `/api/v1/barcodes?code=${encodeURIComponent(code)}`)
      setMatch(result.product)
      setMessage(result.checksumOk ? null : { text: 'This barcode’s check digit is wrong. Scan it again.', bad: true })
    } catch {
      // Offline: the server checks for duplicates when the capture is uploaded.
    }
  }, [])

  const scanned = useCallback((code: string) => {
    setScanning(false)
    setFields((f) => ({ ...f, barcode: code }))
    lookup(code)
  }, [lookup])

  async function speak() {
    try {
      const heard = parseSpoken(await listen())
      setFields((f) => ({ ...f, ...heard }))
      setMessage({ text: 'Check what was filled in before saving.' })
    } catch (e) {
      setMessage({ text: (e as Error).message, bad: true })
    }
  }

  async function addPhotos(files: FileList | null) {
    if (!files?.length) return
    const added = [...files]
    setPhotos((p) => [...p, ...added].slice(0, 12))
    if (!fields.barcode) {
      for (const file of added) {
        const code = await decodeFromPhoto(file)
        if (code) return scanned(code)
      }
    }
  }

  async function submit(e: FormEvent, submitForReview: boolean) {
    e.preventDefault()
    const price = number(fields.sellingPrice)
    const mrp = number(fields.mrp)
    const problem = match ? 'This barcode already has a product. Open it instead of creating another.'
      : submitForReview && (!photos.length || !price || number(fields.quantity) === null)
        ? 'To send for review, add a photograph, a price and a counted quantity.'
        : price && mrp && price > mrp ? 'Selling price cannot be higher than MRP.' : ''
    if (problem) return setMessage({ text: problem, bad: true })
    try {
      await save({
        clientRef: uuid(), userId: me.id, createdAt: Date.now(), barcode: fields.barcode.trim(), title: fields.title.trim(),
        sellingPrice: price, mrp, quantity: number(fields.quantity), locationCode: location.trim(), photos,
        submit: submitForReview,
      })
    } catch {
      return setMessage({ text: 'This phone could not store the product. Free some space and try again.', bad: true })
    }
    localStorage.setItem('shelf', location)
    beep()
    setFields(empty)
    setPhotos([])
    setMessage({ text: 'Saved. Ready for the next product.' })
    refresh()
    upload()
    barcodeInput.current?.focus()
  }

  return (
    <div className="capture">
      <h1>Capture a product</h1>
      <p><Link to="/photos">Several products in one photo, video frames, find by photo</Link></p>
      {scanning && <Scanner onCode={scanned} onClose={() => setScanning(false)} />}
      <form className="panel" onSubmit={(e) => submit(e, true)}>
        <label>Shelf location<input value={location} onChange={(e) => setLocation(e.target.value)} placeholder="ZONE-A / RACK-04 / SHELF-02" maxLength={60} /></label>
        <label>
          Barcode (leave empty if there is none)
          <span className="row">
            <input ref={barcodeInput} value={fields.barcode} onChange={set('barcode')} maxLength={64}
              onBlur={() => lookup(fields.barcode.trim())}
              onKeyDown={(e) => { if (e.key === 'Enter') { e.preventDefault(); lookup(fields.barcode.trim()) } }} />
            <button type="button" className="secondary" onClick={() => setScanning(true)}>Scan</button>
          </span>
        </label>
        {match && (
          <p className="notice bad">
            Already recorded: <Link to={`/products/${match.id}`}>{match.sku} {match.title}</Link> ({match.stock_qty} in stock).
            Open it to add photographs or update stock.
          </p>
        )}
        <label className="bigbutton">
          Take photograph
          <input type="file" accept="image/jpeg,image/png" capture="environment" onChange={(e) => { addPhotos(e.target.files); e.target.value = '' }} />
        </label>
        <label className="link filelink">
          Or choose from gallery
          <input type="file" accept="image/jpeg,image/png" multiple onChange={(e) => { addPhotos(e.target.files); e.target.value = '' }} />
        </label>
        {previews.length > 0 && (
          <div className="thumbs">
            {previews.map((src, i) => (
              <button type="button" key={src} title="Remove photograph" onClick={() => setPhotos(photos.filter((_, j) => j !== i))}>
                <img src={src} alt={`Photograph ${i + 1}`} />
                <span>Remove</span>
              </button>
            ))}
          </div>
        )}
        {canListen() && (
          <>
            <button type="button" className="secondary" onClick={speak}>Speak the details</button>
            <small className="muted">Say the name, then “price 450 MRP 500 quantity 6”. Your browser may send the audio to its maker to turn it into text.</small>
          </>
        )}
        <div className="grid2">
          <label>Selling price<input inputMode="decimal" type="number" min="0.01" step="0.01" value={fields.sellingPrice} onChange={set('sellingPrice')} /></label>
          <label>MRP<input inputMode="decimal" type="number" min="0.01" step="0.01" value={fields.mrp} onChange={set('mrp')} /></label>
          <label>Quantity counted<input inputMode="numeric" type="number" min="0" step="1" value={fields.quantity} onChange={set('quantity')} /></label>
          <label>Name (optional)<input value={fields.title} onChange={set('title')} maxLength={200} /></label>
        </div>
        {message && <p className={`notice ${message.bad ? 'bad' : 'good'}`} role="status">{message.text}</p>}
        <button className="big">Save and send for review</button>
        <button type="button" className="secondary" onClick={(e) => submit(e, false)}>Save as draft</button>
      </form>
      {queue.length > 0 && (
        <section className="panel">
          <h2>Waiting on this phone ({queue.length})</h2>
          <ul className="list">
            {queue.map((item) => (
              <li key={item.clientRef}>
                <span>{item.title || item.barcode || new Date(item.createdAt).toLocaleTimeString()}</span>
                <span className={item.error ? 'badtext' : 'muted'}>{item.error ?? 'Will upload automatically'}</span>
                {item.error && (
                  <span className="row">
                    <button className="secondary" onClick={() => save({ ...item, error: undefined }).then(() => { refresh(); upload() })}>Retry</button>
                    <button className="secondary" onClick={() => { if (confirm('Discard this capture from the phone?')) remove(item.clientRef).then(refresh) }}>Discard</button>
                  </span>
                )}
              </li>
            ))}
          </ul>
        </section>
      )}
    </div>
  )
}
