import type { IScannerControls } from '@zxing/browser'
import { useEffect, useRef, useState } from 'react'

// Loaded on first use so shoppers opening the public catalogue never download the barcode library.
const reader = async () => new (await import('@zxing/browser')).BrowserMultiFormatReader()

export async function decodeFromPhoto(file: Blob): Promise<string | null> {
  const url = URL.createObjectURL(file)
  try {
    return (await (await reader()).decodeFromImageUrl(url)).getText()
  } catch {
    return null
  } finally {
    URL.revokeObjectURL(url)
  }
}

export function Scanner({ onCode, onClose }: { onCode: (code: string) => void; onClose: () => void }) {
  const video = useRef<HTMLVideoElement>(null)
  const [error, setError] = useState('')

  useEffect(() => {
    let controls: IScannerControls | undefined
    let done = false
    if (!navigator.mediaDevices) {
      setError('Live scanning needs HTTPS. Type the number, or take a photo of the barcode.')
      return
    }
    reader()
      .then((r) => r.decodeFromConstraints({ video: { facingMode: 'environment' } }, video.current!, (result, _e, c) => {
        controls = c
        if (result && !done) {
          done = true
          c.stop()
          onCode(result.getText())
        } else if (done) c.stop()
      }))
      .then((c) => {
        controls = c
        if (done) c.stop()
      })
      .catch(() => setError('The camera could not be opened. Check the camera permission.'))
    return () => {
      done = true
      controls?.stop()
    }
  }, [onCode])

  return (
    <div className="panel">
      {error ? <p className="notice bad">{error}</p> : <video ref={video} muted playsInline className="scanner" />}
      <button type="button" className="secondary" onClick={onClose}>Close scanner</button>
    </div>
  )
}
