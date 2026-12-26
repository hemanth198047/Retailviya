import { PrivacySettings } from '../privacy'
import { PlanPanel } from '../plan'
import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { AiPanel } from '../ai'
import { api } from '../api'
import { useNotice } from '../notice'
import { useSession } from '../session'

type User = { id: string; full_name: string; email: string; role: string; active: boolean }

export function Settings() {
  const { me, can, reload } = useSession()
  const [users, setUsers] = useState<User[]>([])
  const [message, setMessage] = useState<{ text: string; bad?: boolean }>()
  const load = useCallback(() => { if (can('MANAGE_TASKS')) api('GET', '/api/v1/users').then(setUsers).catch(() => {}) }, [can])
  useEffect(load, [])  // eslint-disable-line

  const run = (work: Promise<unknown>, ok: string, after?: () => void) =>
    work.then(() => { setMessage({ text: ok }); after?.() }).catch((e) => setMessage({ text: e.message, bad: true }))

  function saveBusiness(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const f = new FormData(e.currentTarget)
    run(api('PUT', '/api/v1/business', {
      name: f.get('name'), currency: f.get('currency'), timeZone: f.get('timeZone'), whatsapp: f.get('whatsapp'), catalogueOn: f.get('catalogueOn') === 'on',
    }), 'Saved.', reload)
  }

  function addUser(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const form = e.currentTarget
    run(api('POST', '/api/v1/users', Object.fromEntries(new FormData(form))), 'Employee added.', () => { form.reset(); load() })
  }

  const b = me.business
  return (
    <>
      <h1>Settings</h1>
      {message && <p className={`notice ${message.bad ? 'bad' : 'good'}`} role="status">{message.text}</p>}
      {can('MANAGE_BUSINESS') ? (
        <form className="panel" onSubmit={saveBusiness}>
          <h2>Business</h2>
          <div className="grid2">
            <label>Name<input name="name" defaultValue={b.name} required /></label>
            <label>Currency code<input name="currency" defaultValue={b.currency} pattern="[A-Z]{3}" required /></label>
            <label>Time zone<input name="timeZone" defaultValue={b.time_zone} required /></label>
            <label>WhatsApp number with country code, digits only<input name="whatsapp" defaultValue={b.whatsapp ?? ''} pattern="[1-9][0-9]{7,14}" placeholder="919800000000" /></label>
          </div>
          <label className="check"><input type="checkbox" name="catalogueOn" defaultChecked={b.catalogue_on} /> Show published products in a public catalogue at /c/{b.slug}</label>
          <button>Save</button>
        </form>
      ) : <p className="muted">Only the owner can change business settings.</p>}
      {can('MANAGE_BUSINESS') && <Stores />}
      {can('MANAGE_TASKS') && <AiPanel />}
      <PlanPanel />
      {can('MANAGE_BUSINESS') && <PrivacySettings />}
      {can('MANAGE_TASKS') && (
        <section className="panel">
          <h2>Team</h2>
          <ul className="list">
            {users.map((u) => (
              <li key={u.id}>
                <span>{u.full_name} · {u.role.toLowerCase()}{!u.active && ' (deactivated)'}</span>
                <span className="muted">{u.email}</span>
                {can('MANAGE_USERS') && u.id !== me.id && (
                  <button className="secondary" onClick={() => run(api('PATCH', `/api/v1/users/${u.id}`, { active: !u.active }), 'Updated.', load)}>
                    {u.active ? 'Deactivate' : 'Reactivate'}
                  </button>
                )}
              </li>
            ))}
          </ul>
          {can('MANAGE_USERS') && (
            <form onSubmit={addUser}>
              <h2>Add an employee</h2>
              <div className="grid2">
                <label>Name<input name="fullName" required /></label>
                <label>Email<input name="email" type="email" required autoComplete="off" /></label>
                <label>First password (10 characters or more)<input name="password" type="password" minLength={10} required autoComplete="new-password" /></label>
                <label>Role<select name="role" defaultValue="OPERATOR"><option value="OPERATOR">Operator: captures products</option><option value="REVIEWER">Reviewer: checks and approves</option><option value="MANAGER">Manager: publishes and manages stock</option></select></label>
              </div>
              <button>Add employee</button>
            </form>
          )}
        </section>
      )}
    </>
  )
}

function Stores() {
  const { run, view } = useNotice()
  const [stores, setStores] = useState<{ id: string; name: string; address: string }[]>([])
  const load = useCallback(() => api('GET', '/api/v1/stores').then(setStores).catch(() => {}), [])
  useEffect(() => { load() }, [load])
  return (
    <section className="panel">
      <h2>Stores</h2>
      {view}
      <ul className="list">{stores.map((s) => <li key={s.id}><span>{s.name}</span><span className="muted">{s.address}</span></li>)}</ul>
      <form onSubmit={(e) => {
        e.preventDefault()
        const form = e.currentTarget
        run(async () => { await api('POST', '/api/v1/stores', Object.fromEntries(new FormData(form))); form.reset(); await load() }, 'Store added.')
      }}>
        <div className="grid2">
          <label>Store name<input name="name" required maxLength={80} /></label>
          <label>Address<input name="address" maxLength={300} /></label>
        </div>
        <button className="secondary">Add store</button>
      </form>
    </section>
  )
}
