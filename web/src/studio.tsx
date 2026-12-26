import { useCallback, useEffect, useState } from 'react'
import { api, money, type Product } from './api'
import { themes, type Brand } from './draw'
import { useSession } from './session'

export type Picked = { id: string; title: string; price: string; image: string }

export function useBrand() {
  const [brand, setBrand] = useState<Brand>()
  const load = useCallback(() => api<Brand>('GET', '/api/v1/brand').then(setBrand).catch(() => {}), [])
  useEffect(() => { load() }, [load])
  return { brand, load }
}

/** Products that have a photograph, for use on a poster or in a video. */
export function useProducts(search: string) {
  const { me } = useSession()
  const [products, setProducts] = useState<Picked[]>([])
  useEffect(() => {
    api<{ items: Product[] }>('GET', `/api/v1/products?size=100&q=${encodeURIComponent(search)}`)
      .then((d) => setProducts(d.items.filter((p) => p.marketing_image_id).map((p) => ({
        id: p.id, title: p.title || p.sku, image: `/api/v1/images/${p.marketing_image_id}/display`,
        price: p.selling_price == null ? '' : money(p.selling_price, me.business.currency),
      }))))
      .catch(() => {})
  }, [search, me.business.currency])
  return products
}

export function ThemeSelect({ brand, value, onChange }: { brand: Brand; value: string; onChange: (v: string) => void }) {
  return (
    <label>Template
      <select value={value} onChange={(e) => onChange(e.target.value)}>
        {Object.entries(themes(brand)).map(([k, v]) => <option key={k} value={k}>{v.label}</option>)}
      </select>
    </label>
  )
}

export function download(blob: Blob, name: string) {
  const a = document.createElement('a')
  a.href = URL.createObjectURL(blob)
  a.download = name
  a.click()
  setTimeout(() => URL.revokeObjectURL(a.href), 60_000)
}
