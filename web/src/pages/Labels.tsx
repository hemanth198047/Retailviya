import JsBarcode from 'jsbarcode'
import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router'
import { api, money, type Product } from '../api'
import { useSession } from '../session'

/** Code 128 labels. Products without a manufacturer barcode are labelled with their SKU. */
export function Labels() {
  const { me } = useSession()
  const [params] = useSearchParams()
  const [products, setProducts] = useState<Product[]>([])
  const [error, setError] = useState('')
  const ids = params.get('ids') ?? ''
  useEffect(() => {
    Promise.all(ids.split(',').filter(Boolean).slice(0, 200).map((id) => api<Product>('GET', `/api/v1/products/${id}`)))
      .then(setProducts).catch((e) => setError(e.message))
  }, [ids])

  return (
    <>
      <div className="toolbar noprint"><button onClick={() => print()}>Print {products.length} labels</button></div>
      {error && <p className="notice bad">{error}</p>}
      <div className="labels">
        {products.map((p) => (
          <div className="label" key={p.id}>
            <span>{p.title || p.sku}</span>
            <svg ref={(el) => { if (el) JsBarcode(el, p.barcode ?? p.sku, { format: 'CODE128', height: 40, width: 1.4, fontSize: 12, margin: 0 }) }} />
            <b>{money(p.selling_price, me.business.currency)}</b>
          </div>
        ))}
      </div>
    </>
  )
}
