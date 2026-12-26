import { useState, type FormEvent } from 'react'
import { api } from '../api'

export function Login({ meta, onDone }: { meta: { productName: string; allowRegistration: boolean }; onDone: () => void }) {
  const [register, setRegister] = useState(false)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    setBusy(true)
    setError('')
    try {
      await api('POST', `/api/v1/auth/${register ? 'register' : 'login'}`, Object.fromEntries(new FormData(e.currentTarget)))
      onDone()
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <main>
    <form className="panel narrow" onSubmit={submit}>
      <h1>{meta.productName}</h1>
      <p className="muted">{register ? 'Register your business' : 'Sign in to your store'}</p>
      {register && (
        <>
          <label>Business name<input name="businessName" required maxLength={120} /></label>
          <label>Your name<input name="fullName" required maxLength={120} autoComplete="name" /></label>
        </>
      )}
      <label>Email<input name="email" type="email" required autoComplete="username" /></label>
      <label>
        Password
        <input name="password" type="password" required minLength={register ? 10 : 1} maxLength={72}
          autoComplete={register ? 'new-password' : 'current-password'} />
      </label>
      {error && <p className="notice bad" role="alert">{error}</p>}
      <button disabled={busy}>{register ? 'Create account' : 'Sign in'}</button>
      {meta.allowRegistration && (
        <button type="button" className="link" onClick={() => setRegister(!register)}>
          {register ? 'I already have an account' : 'Register a new business'}
        </button>
      )}
    </form>
    </main>
  )
}
