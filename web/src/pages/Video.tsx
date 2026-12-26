import { useCallback, useEffect, useRef, useState } from 'react'
import { api } from '../api'
import { drawSlide, FORMATS, loadImage, themes, type Format, type Slide } from '../draw'
import { useNotice } from '../notice'
import { useSession } from '../session'
import { download, ThemeSelect, useBrand, useProducts, type Picked } from '../studio'

type Scene = Picked & { caption: string }
type Board = { format: Format; theme: string; seconds: number; scenes: Scene[] }
type Saved = { id: string; name: string; data: string }

const VIDEO_TYPES = ['video/mp4;codecs=avc1,mp4a', 'video/webm;codecs=vp9,opus', 'video/webm;codecs=vp8,opus', 'video/webm']

/** A product slideshow drawn and recorded in this browser. Nothing is uploaded and no paid service is used. */
export function Video() {
  const { me, can } = useSession()
  const { brand } = useBrand()
  const { run, view } = useNotice()
  const [search, setSearch] = useState('')
  const products = useProducts(search)
  const [board, setBoard] = useState<Board>({ format: 'story', theme: 'brand', seconds: 3, scenes: [] })
  const [audio, setAudio] = useState<Blob>()
  const [recording, setRecording] = useState<MediaRecorder>()
  const [busy, setBusy] = useState(false)
  const [result, setResult] = useState<{ url: string; blob: Blob }>()
  const [saved, setSaved] = useState<Saved[]>([])
  const canvas = useRef<HTMLCanvasElement>(null)
  const loadSaved = useCallback(() => api<Saved[]>('GET', '/api/v1/designs?kind=VIDEO').then(setSaved).catch(() => {}), [])
  useEffect(() => { loadSaved() }, [loadSaved])

  const prepare = useCallback(async () => {
    const images = await Promise.all(board.scenes.map((s) => loadImage(s.image)))
    const slides: Slide[] = board.scenes.map((s, i) => ({ image: images[i], headline: themes(brand!)[board.theme].greeting || s.title, caption: s.caption, price: s.price }))
    const logo = brand!.logo ? await loadImage(brand!.logo) : undefined
    return (seconds: number) => {
      const c = canvas.current!
      const { w, h } = FORMATS[board.format]
      if (c.width !== w || c.height !== h) { c.width = w; c.height = h }
      const i = Math.min(Math.floor(seconds / board.seconds), slides.length - 1)
      const zoom = 1 + 0.06 * ((seconds - i * board.seconds) / board.seconds)
      drawSlide(c.getContext('2d')!, w, h, themes(brand!)[board.theme].theme, slides[i], me.business.name, logo, zoom)
    }
  }, [board, brand, me.business.name])

  useEffect(() => {
    if (brand && board.scenes.length && !busy) prepare().then((draw) => draw(0)).catch(() => {})
  }, [prepare, brand, board.scenes.length, busy])

  if (!brand) return <p className="center">Loading…</p>
  const set = (change: Partial<Board>) => { setBoard((b) => ({ ...b, ...change })); setResult(undefined) }
  const move = (i: number, by: number) => {
    const scenes = [...board.scenes]
    ;[scenes[i], scenes[i + by]] = [scenes[i + by], scenes[i]]
    set({ scenes })
  }

  const record = () => run(async () => {
    const stream = await navigator.mediaDevices.getUserMedia({ audio: true })
    const recorder = new MediaRecorder(stream)
    const chunks: Blob[] = []
    recorder.ondataavailable = (e) => chunks.push(e.data)
    recorder.onstop = () => { stream.getTracks().forEach((t) => t.stop()); setAudio(new Blob(chunks, { type: recorder.mimeType })); setRecording(undefined) }
    recorder.start()
    setRecording(recorder)
  })

  const render = () => run(async () => {
    const type = VIDEO_TYPES.find((t) => typeof MediaRecorder !== 'undefined' && MediaRecorder.isTypeSupported(t))
    if (!type) throw new Error('This browser cannot record video. Try Chrome or Edge.')
    setBusy(true)
    setResult(undefined)
    const sound = audio ? new AudioContext() : undefined
    try {
      const draw = await prepare()
      draw(0)
      const stream = canvas.current!.captureStream(30)
      let voice: AudioBufferSourceNode | undefined
      if (sound && audio) {
        const out = sound.createMediaStreamDestination()
        voice = sound.createBufferSource()
        voice.buffer = await sound.decodeAudioData(await audio.arrayBuffer())
        voice.connect(out)
        stream.addTrack(out.stream.getAudioTracks()[0])
      }
      const recorder = new MediaRecorder(stream, { mimeType: type, videoBitsPerSecond: 5_000_000 })
      const chunks: Blob[] = []
      recorder.ondataavailable = (e) => chunks.push(e.data)
      const stopped = new Promise((resolve) => { recorder.onstop = resolve })
      const total = board.scenes.length * board.seconds
      recorder.start()
      voice?.start()
      const start = performance.now()
      await new Promise<void>((resolve) => {
        // A timer, not animation frames, so a tab in the background still finishes.
        const timer = setInterval(() => {
          const t = (performance.now() - start) / 1000
          draw(Math.min(t, total - 0.001))
          if (t >= total) { clearInterval(timer); resolve() }
        }, 1000 / 30)
      })
      recorder.stop()
      await stopped
      const blob = new Blob(chunks, { type: type.split(';')[0] })
      setResult({ blob, url: URL.createObjectURL(blob) })
    } finally {
      await sound?.close()
      setBusy(false)
    }
  })

  return (
    <>
      <h1>Video</h1>
      {view}
      <div className="columns">
        <section className="panel">
          <label>Find a product<input type="search" value={search} onChange={(e) => setSearch(e.target.value)} /></label>
          <label>Add a scene
            <select value="" onChange={(e) => {
              const p = products.find((x) => x.id === e.target.value)
              if (p && board.scenes.length < 20) set({ scenes: [...board.scenes, { ...p, caption: p.title }] })
            }}>
              <option value="">Choose a product…</option>
              {products.map((p) => <option key={p.id} value={p.id}>{p.title}</option>)}
            </select>
          </label>
          <ol className="list">
            {board.scenes.map((s, i) => (
              <li key={i}>
                <input aria-label={`Caption for scene ${i + 1}`} value={s.caption} maxLength={160} onChange={(e) => set({ scenes: board.scenes.map((x, j) => j === i ? { ...x, caption: e.target.value } : x) })} />
                <span className="row">
                  <button className="secondary" disabled={i === 0} onClick={() => move(i, -1)}>Up</button>
                  <button className="secondary" disabled={i === board.scenes.length - 1} onClick={() => move(i, 1)}>Down</button>
                  <button className="link" onClick={() => set({ scenes: board.scenes.filter((_, j) => j !== i) })}>Remove</button>
                </span>
              </li>
            ))}
          </ol>
          <label>Size
            <select value={board.format} onChange={(e) => set({ format: e.target.value as Format })}>
              {(['story', 'square', 'portrait', 'wide'] as Format[]).map((k) => <option key={k} value={k}>{FORMATS[k].label}</option>)}
            </select>
          </label>
          <ThemeSelect brand={brand} value={board.theme} onChange={(theme) => set({ theme })} />
          <label>Seconds per scene<input type="number" min={2} max={8} value={board.seconds} onChange={(e) => set({ seconds: Math.min(8, Math.max(2, Number(e.target.value) || 3)) })} /></label>
          <h2>Voice-over or music</h2>
          <p className="muted">Record your own voice, or add audio you have the right to use.</p>
          <div className="toolbar">
            {recording ? <button onClick={() => recording.stop()}>Stop recording</button> : <button className="secondary" onClick={record}>Record voice</button>}
            {audio && <button className="link" onClick={() => setAudio(undefined)}>Remove audio</button>}
          </div>
          <label>Audio file<input type="file" accept="audio/*" onChange={(e) => { setAudio(e.target.files?.[0]); e.target.value = '' }} /></label>
          {audio && <p className="muted">Audio added. It is cut off when the pictures end.</p>}
          <div className="toolbar">
            <button disabled={busy || !board.scenes.length} onClick={render}>{busy ? 'Making the video…' : `Make video (${board.scenes.length * board.seconds} s)`}</button>
            {can('PUBLISH') && <button className="secondary" disabled={!board.scenes.length} onClick={() => {
              const name = prompt('Name this storyboard')
              if (name?.trim()) run(async () => { await api('POST', '/api/v1/designs', { kind: 'VIDEO', name, data: JSON.stringify(board) }); await loadSaved() }, 'Storyboard saved. Audio is not saved.')
            }}>Save storyboard</button>}
          </div>
          <ul className="list">
            {saved.map((d) => (
              <li key={d.id}>
                <button className="link" onClick={() => run(async () => {
                  const stored: Board = JSON.parse(d.data)
                  const scenes = await Promise.all(stored.scenes.map(async (s) => {
                    const p = await api('GET', `/api/v1/products/${s.id}`)
                    if (!p.marketing_image_id) throw new Error(`${s.title}: no photograph you may publish.`)
                    return { ...s, image: `/api/v1/images/${p.marketing_image_id}/display` }
                  }))
                  set({ ...stored, scenes })
                })}>{d.name}</button>
                {can('PUBLISH') && <button className="link" onClick={() => { if (confirm(`Delete “${d.name}”?`)) run(async () => { await api('DELETE', `/api/v1/designs/${d.id}`); await loadSaved() }) }}>Delete</button>}
              </li>
            ))}
          </ul>
        </section>
        <section className="panel">
          <canvas ref={canvas} className="preview" role="img" aria-label="Video preview" />
          {result && (
            <>
              <video src={result.url} controls className="preview" />
              <button onClick={() => download(result.blob, `slideshow.${result.blob.type.includes('mp4') ? 'mp4' : 'webm'}`)}>Download video</button>
            </>
          )}
        </section>
      </div>
    </>
  )
}
