export class ApiError extends Error {
  constructor(public status: number, message: string) {
    super(message)
  }
}

export async function api<T = any>(method: string, path: string, body?: unknown): Promise<T> {
  const form = body instanceof FormData
  const res = await fetch(path, {
    method,
    headers: {
      'X-Requested-With': 'retailviya',
      ...(body && !form ? { 'Content-Type': 'application/json' } : {}),
    },
    body: form ? body : body ? JSON.stringify(body) : undefined,
  })
  const json = res.headers.get('content-type')?.includes('json')
  const data = json ? await res.json() : undefined
  if (!res.ok) throw new ApiError(res.status, data?.detail ?? `Request failed (${res.status})`)
  return data as T
}

export type Me = {
  id: string
  fullName: string
  email: string
  role: string
  permissions: string[]
  business: { name: string; slug: string; currency: string; time_zone: string; whatsapp: string | null; catalogue_on: boolean }
}

export type Product = {
  id: string
  sku: string
  barcode: string | null
  title: string
  description: string
  category_id: string | null
  category: string | null
  mrp: number | null
  selling_price: number | null
  cost_price?: number | null
  location_code: string | null
  store_id: string | null
  variant_group: string | null
  variant_label: string | null
  brand: string | null
  status: string
  status_reason: string | null
  stock_verified: boolean
  stock_qty: number
  version: number
  image_id: string | null
  image_count: number
  /** First photograph the business may use in public material. */
  marketing_image_id: string | null
}

export const money = (value: number | null | undefined, currency: string) =>
  value == null ? '—' : new Intl.NumberFormat(undefined, { style: 'currency', currency }).format(value)

export const statusLabel: Record<string, string> = {
  DRAFT: 'Draft',
  VERIFICATION_PENDING: 'Waiting for review',
  CORRECTION_REQUIRED: 'Needs correction',
  APPROVED: 'Approved',
  PUBLISHED: 'Published',
  ARCHIVED: 'Archived',
}

/** randomUUID needs HTTPS; getRandomValues also works on a plain-HTTP shop network. */
export function uuid(): string {
  if (crypto.randomUUID) return crypto.randomUUID()
  const b = crypto.getRandomValues(new Uint8Array(16))
  b[6] = (b[6] & 0x0f) | 0x40
  b[8] = (b[8] & 0x3f) | 0x80
  const h = [...b].map((x) => x.toString(16).padStart(2, '0')).join('')
  return `${h.slice(0, 8)}-${h.slice(8, 12)}-${h.slice(12, 16)}-${h.slice(16, 20)}-${h.slice(20)}`
}
