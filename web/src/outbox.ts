import { api, ApiError, type Product } from './api'

/** A product captured on this device that the server has not fully accepted yet. */
export type Capture = {
  clientRef: string
  userId: string
  createdAt: number
  barcode: string
  title: string
  sellingPrice: number | null
  mrp: number | null
  quantity: number | null
  locationCode: string
  photos: Blob[]
  submit: boolean
  error?: string
}

function open(): Promise<IDBDatabase> {
  return new Promise((resolve, reject) => {
    const req = indexedDB.open('retailviya', 1)
    req.onupgradeneeded = () => req.result.createObjectStore('outbox', { keyPath: 'clientRef' })
    req.onsuccess = () => resolve(req.result)
    req.onerror = () => reject(req.error)
  })
}

async function tx<T>(mode: IDBTransactionMode, work: (s: IDBObjectStore) => IDBRequest<T>): Promise<T> {
  const db = await open()
  return new Promise<T>((resolve, reject) => {
    const t = db.transaction('outbox', mode)
    const req = work(t.objectStore('outbox'))
    t.oncomplete = () => resolve(req.result)
    t.onerror = t.onabort = () => reject(t.error)
  }).finally(() => db.close())
}

export const save = (c: Capture) => tx('readwrite', (s) => s.put(c))
export const remove = (clientRef: string) => tx('readwrite', (s) => s.delete(clientRef))
/** Only this user's captures, so a shared phone never uploads one business's work into another. */
export const pending = async (userId: string) =>
  ((await tx('readonly', (s) => s.getAll())) as Capture[]).filter((c) => c.userId === userId).sort((a, b) => a.createdAt - b.createdAt)

async function send(c: Capture) {
  const { photos, submit, userId: _u, createdAt: _c, error: _e, ...fields } = c
  const product = await api<Product>('POST', '/api/v1/products', fields)
  for (const photo of photos) {
    // A product already submitted by an earlier attempt has all its photographs.
    if (!['DRAFT', 'CORRECTION_REQUIRED'].includes(product.status)) break
    const form = new FormData()
    form.append('file', photo, 'photo.jpg')
    await api('POST', `/api/v1/products/${product.id}/images`, form)
  }
  if (submit && product.status === 'DRAFT') {
    const result = await api('POST', '/api/v1/workflow', { action: 'SUBMIT', ids: [product.id] })
    if (result.failed.length) throw new ApiError(400, `Saved as draft. ${result.failed[0].problem}`)
  }
}

let running = false

/** Uploads what it can. Safe to repeat: the server deduplicates by clientRef and photograph hash. */
export async function sync(userId: string, onChange: () => void): Promise<void> {
  if (running) return
  running = true
  try {
    for (const c of await pending(userId)) {
      if (c.error) continue
      try {
        await send(c)
        await remove(c.clientRef)
      } catch (e) {
        // Offline, signed out or server trouble: leave it queued and try later.
        if (!(e instanceof ApiError) || e.status === 401 || e.status >= 500 || e.status === 429) break
        await save({ ...c, error: e.message })
      }
      onChange()
    }
  } finally {
    running = false
    onChange()
  }
}
