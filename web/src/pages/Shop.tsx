import { useEffect, useState, type FormEvent } from 'react'
import { api, money, uuid } from '../api'
import { useT } from '../i18n'
import { PrivacyNotice } from '../privacy'
import { useNotice } from '../notice'
import type { Item } from './Catalogue'

export type Store = { delivery_on: boolean; delivery_fee: number }
type CartLine = { id: string; title: string; price: number; quantity: number }

/** The cart is kept in this browser only. The server works out prices again when the order is placed. */
export function useCart(slug: string) {
  const key = `cart-${slug}`
  const [lines, setLines] = useState<CartLine[]>(() => {
    try { return JSON.parse(localStorage.getItem(key) ?? '[]') } catch { return [] }
  })
  useEffect(() => { try { localStorage.setItem(key, JSON.stringify(lines)) } catch { /* private mode */ } }, [key, lines])
  const add = (p: Item) => setLines((all) => all.some((l) => l.id === p.id)
    ? all.map((l) => l.id === p.id ? { ...l, quantity: Math.min(20, l.quantity + 1) } : l)
    : [...all, { id: p.id, title: p.title, price: p.selling_price, quantity: 1 }])
  const change = (id: string, quantity: number) => setLines((all) => quantity < 1 ? all.filter((l) => l.id !== id) : all.map((l) => l.id === id ? { ...l, quantity: Math.min(20, quantity) } : l))
  return { lines, add, change, clear: () => setLines([]) }
}

export function Checkout({ slug, currency, store, cart }: { slug: string; currency: string; store: Store; cart: ReturnType<typeof useCart> }) {
  const { run, view } = useNotice()
  const t = useT()
  const [delivery, setDelivery] = useState(false)
  const [request, setRequest] = useState(uuid)
  const [done, setDone] = useState<{ number: number; total: number }>()
  const fee = delivery ? store.delivery_fee : 0
  const total = cart.lines.reduce((sum, l) => sum + l.price * l.quantity, fee)

  function place(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const f = new FormData(e.currentTarget)
    run(async () => {
      setDone(await api('POST', `/api/public/catalogue/${slug}/orders`, {
        requestId: request, name: f.get('name'), phone: f.get('phone'), address: f.get('address') ?? '',
        fulfilment: delivery ? 'DELIVERY' : 'PICKUP', marketingConsent: f.get('consent') === 'on',
        lines: cart.lines.map((l) => ({ productId: l.id, quantity: l.quantity })),
      }))
      cart.clear()
      setRequest(uuid())
    })
  }

  if (done && !cart.lines.length) return <p className="notice good" role="status">{t('Order sent. The shop will contact you.')} #{done.number} · {money(done.total, currency)}</p>
  if (!cart.lines.length) return null
  return (
    <section className="panel noprint" id="cart">
      <h2>{t('Your order')}</h2>
      {view}
      <ul className="list">
        {cart.lines.map((l) => (
          <li key={l.id}>
            <span>{l.title} · {money(l.price, currency)}</span>
            <span className="row">
              <button className="secondary" aria-label={`One less ${l.title}`} onClick={() => cart.change(l.id, l.quantity - 1)}>−</button>
              <b>{l.quantity}</b>
              <button className="secondary" aria-label={`One more ${l.title}`} onClick={() => cart.change(l.id, l.quantity + 1)}>+</button>
            </span>
          </li>
        ))}
      </ul>
      <form onSubmit={place}>
        {store.delivery_on && <label className="check"><input type="checkbox" checked={delivery} onChange={(e) => setDelivery(e.target.checked)} />{t('Deliver to me')} ({money(store.delivery_fee, currency)})</label>}
        <div className="grid2">
          <label>{t('Your name')}<input name="name" required maxLength={120} autoComplete="name" /></label>
          <label>{t('Phone')}<input name="phone" required inputMode="tel" autoComplete="tel" /></label>
        </div>
        {delivery && <label>{t('Address')}<textarea name="address" required rows={3} maxLength={500} autoComplete="street-address" /></label>}
        <label className="check"><input type="checkbox" name="consent" />{t('Send me offers on WhatsApp (optional)')}</label>
        <p><b>{t('Total')} {money(total, currency)}</b>. {t('No payment is taken online. Your name and phone go to the shop to handle this order.')}</p>
        <button>{t('Place order')}</button>
        <PrivacyNotice slug={slug} />
      </form>
    </section>
  )
}

export function EnquiryForm({ slug, productId }: { slug: string; productId: string }) {
  const { run, view } = useNotice()
  const t = useT()
  return (
    <form className="panel noprint" onSubmit={(e) => {
      e.preventDefault()
      const form = e.currentTarget
      run(async () => { await api('POST', `/api/public/catalogue/${slug}/enquiries`, { ...Object.fromEntries(new FormData(form)), productId }); form.reset() }, t('Sent. The shop will contact you.'))
    }}>
      <h2>{t('Ask about this product')}</h2>
      {view}
      <div className="grid2">
        <label>{t('Your name')}<input name="name" required maxLength={120} /></label>
        <label>{t('Phone')}<input name="phone" required inputMode="tel" /></label>
      </div>
      <label>{t('Question')}<textarea name="message" required rows={3} maxLength={1000} /></label>
      <button>{t('Send question')}</button>
      <PrivacyNotice slug={slug} />
    </form>
  )
}
