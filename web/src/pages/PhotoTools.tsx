import { useEffect, useMemo, useRef, useState, type PointerEvent } from 'react'
import { Link } from 'react-router'
import { api, uuid } from '../api'
import { useNotice } from '../notice'
import { save, sync } from '../outbox'
import { useSession } from '../session'

type Box = { x: number; y: number; w: number; h: number }
type Match = { id: string; sku: string; title: string; stock_qty: number; image_id: string }

const toBlob = (canvas: HTMLCanvasElement) => new Promise<Blob>((resolve, reject) => canvas.toBlob((b) => (b ? resolve(b) : reject(new Error('Could not read the picture.'))), 'image/jpeg', 0.92))

function crop(source: CanvasImageSource, x: number, y: number, w: number, h: number) {
  const scale = Math.min(1, 2000 / Math.max(w, h))
  const canvas = document.createElement('canvas')
  canvas.width = Math.round(w * scale)
  canvas.height = Math.round(h * scale)
  canvas.getContext('2d')!.drawImage(source, x, y, w, h, 0, 0, canvas.width, canvas.height)
  return toBlob(canvas)
}

export function PhotoTools() {
  const { me } = useSession()
  const { run, view } = useNotice()
  const [shelf, setShelf] = useState<File>()
  const [boxes, setBoxes] = useState<Box[]>([])
  const [drawing, setDrawing] = useState<Box>()
  const [video, setVideo] = useState<File>()
  const [frames, setFrames] = useState<Blob[]>([])
  const [matches, setMatches] = useState<Match[]>()
  const image = useRef<HTMLImageElement>(null)
  const player = useRef<HTMLVideoElement>(null)

  const url = (file?: Blob) => (file ? URL.createObjectURL(file) : undefined)
  const shelfUrl = useMemo(() => url(shelf), [shelf])
  const videoUrl = useMemo(() => url(video), [video])
  const frameUrls = useMemo(() => frames.map((f) => URL.createObjectURL(f)), [frames])
  useEffect(() => () => { if (shelfUrl) URL.revokeObjectURL(shelfUrl) }, [shelfUrl])
  useEffect(() => () => { if (videoUrl) URL.revokeObjectURL(videoUrl) }, [videoUrl])
  useEffect(() => () => frameUrls.forEach(URL.revokeObjectURL), [frameUrls])

  const draft = (photos: Blob[]) => save({
    clientRef: uuid(), userId: me.id, createdAt: Date.now(), barcode: '', title: '', sellingPrice: null, mrp: null,
    quantity: null, locationCode: '', photos, submit: false,
  })

  // Positions are kept as fractions of the picture, so they hold at any display size.
  const at = (e: PointerEvent<HTMLElement>) => {
    const r = e.currentTarget.getBoundingClientRect()
    return { x: Math.min(1, Math.max(0, (e.clientX - r.left) / r.width)), y: Math.min(1, Math.max(0, (e.clientY - r.top) / r.height)) }
  }
  const shape = (b: Box) => ({ left: `${Math.min(b.x, b.x + b.w) * 100}%`, top: `${Math.min(b.y, b.y + b.h) * 100}%`, width: `${Math.abs(b.w) * 100}%`, height: `${Math.abs(b.h) * 100}%` })

  const saveBoxes = () => run(async () => {
    const img = image.current!
    for (const b of boxes) {
      await draft([await crop(img, b.x * img.naturalWidth, b.y * img.naturalHeight, b.w * img.naturalWidth, b.h * img.naturalHeight)])
    }
    setBoxes([])
    setShelf(undefined)
    void sync(me.id, () => {})
  }, 'Drafts saved. They upload from this device; finish them under Products.')

  return (
    <>
      <h1>Photo tools</h1>
      <p><Link to="/capture">Back to capture</Link></p>
      {view}
      <section className="panel">
        <h2>Several products in one photo</h2>
        <p className="muted">Drag a box around each product. Each box becomes its own draft.</p>
        <input type="file" accept="image/jpeg,image/png" aria-label="Photo of several products" onChange={(e) => { setShelf(e.target.files?.[0]); setBoxes([]) }} />
        {shelfUrl && (
          <div className="cropper"
            onPointerDown={(e) => { e.currentTarget.setPointerCapture(e.pointerId); setDrawing({ ...at(e), w: 0, h: 0 }) }}
            onPointerMove={(e) => { if (drawing) { const p = at(e); setDrawing({ ...drawing, w: p.x - drawing.x, h: p.y - drawing.y }) } }}
            onPointerUp={() => {
              if (drawing && Math.abs(drawing.w) > 0.05 && Math.abs(drawing.h) > 0.05) {
                setBoxes([...boxes, { x: Math.min(drawing.x, drawing.x + drawing.w), y: Math.min(drawing.y, drawing.y + drawing.h), w: Math.abs(drawing.w), h: Math.abs(drawing.h) }])
              }
              setDrawing(undefined)
            }}>
            <img ref={image} src={shelfUrl} alt="Several products" draggable={false} />
            {[...boxes, ...(drawing ? [drawing] : [])].map((b, i) => <span key={i} style={shape(b)}>{i + 1}</span>)}
          </div>
        )}
        {boxes.length > 0 && (
          <p className="row">
            <button onClick={saveBoxes}>Save {boxes.length} drafts</button>
            <button className="secondary" onClick={() => setBoxes(boxes.slice(0, -1))}>Remove last box</button>
          </p>
        )}
      </section>
      <section className="panel">
        <h2>Photos from a video</h2>
        <p className="muted">Pause on a clear view of the product and take the frame. The video stays on this device.</p>
        <input type="file" accept="video/*" aria-label="Video of a product" onChange={(e) => { setVideo(e.target.files?.[0]); setFrames([]) }} />
        {videoUrl && (
          <>
            <video ref={player} src={videoUrl} controls playsInline muted className="preview" />
            <button className="secondary" disabled={frames.length >= 12} onClick={() => run(async () => {
              const v = player.current!
              if (!v.videoWidth) throw new Error('This browser cannot read that video.')
              const frame = await crop(v, 0, 0, v.videoWidth, v.videoHeight)
              setFrames((all) => [...all, frame])
            })}>Take this frame</button>
          </>
        )}
        {frames.length > 0 && (
          <>
            <div className="thumbs">
              {frameUrls.map((src, i) => <button type="button" key={src} onClick={() => setFrames(frames.filter((_, j) => j !== i))}><img src={src} alt={`Frame ${i + 1}`} /><span>Remove</span></button>)}
            </div>
            <button onClick={() => run(async () => { await draft(frames); setFrames([]); void sync(me.id, () => {}) }, 'Draft saved. Finish it under Products.')}>Save as one draft</button>
          </>
        )}
      </section>
      <section className="panel">
        <h2>Find by photo</h2>
        <p className="muted">Finds products with a very similar photograph. It compares the picture, not what the object is.</p>
        <input type="file" accept="image/jpeg,image/png" capture="environment" aria-label="Photo to search with" onChange={(e) => {
          const file = e.target.files?.[0]
          e.target.value = ''
          if (file) run(async () => { const form = new FormData(); form.append('file', file); setMatches(await api('POST', '/api/v1/images/search', form)) })
        }} />
        {matches && (matches.length === 0 ? <p>No similar photograph was found.</p>
          : <div className="thumbs">{matches.map((m) => <Link key={m.id} to={`/products/${m.id}`}><img src={`/api/v1/images/${m.image_id}/thumb`} alt="" /><span>{m.sku} {m.title} ({m.stock_qty})</span></Link>)}</div>)}
      </section>
    </>
  )
}
