import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { api } from '../api'
import { useSession } from '../session'

type Task = { id: string; title: string; location_code: string | null; target_count: number | null; due_date: string | null; status: string; assignee: string }

export function Tasks() {
  const { can } = useSession()
  const [tasks, setTasks] = useState<Task[]>()
  const [users, setUsers] = useState<{ id: string; full_name: string; active: boolean }[]>([])
  const [error, setError] = useState('')
  const manage = can('MANAGE_TASKS')

  const load = useCallback(() => api('GET', '/api/v1/tasks').then(setTasks).catch((e) => setError(e.message)), [])
  useEffect(() => {
    load()
    if (manage) api('GET', '/api/v1/users').then(setUsers).catch(() => {})
  }, [load, manage])

  function add(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const form = e.currentTarget
    const f = Object.fromEntries(new FormData(form)) as Record<string, string>
    api('POST', '/api/v1/tasks', { ...f, targetCount: f.targetCount ? Number(f.targetCount) : null, dueDate: f.dueDate || null })
      .then(() => { form.reset(); setError(''); load() })
      .catch((err) => setError(err.message))
  }

  return (
    <>
      <h1>Tasks</h1>
      {error && <p className="notice bad">{error}</p>}
      {manage && (
        <form className="panel" onSubmit={add}>
          <div className="grid2">
            <label>What to do<input name="title" required maxLength={200} /></label>
            <label>Assign to<select name="assigneeId" required>{users.filter((u) => u.active).map((u) => <option key={u.id} value={u.id}>{u.full_name}</option>)}</select></label>
            <label>Shelf or zone<input name="locationCode" maxLength={60} /></label>
            <label>Target number of products<input name="targetCount" type="number" min="1" /></label>
            <label>Due date<input name="dueDate" type="date" /></label>
          </div>
          <button>Assign</button>
        </form>
      )}
      <section className="panel">
        {tasks?.length === 0 && <p className="muted">No tasks.</p>}
        <ul className="list">
          {tasks?.map((t) => (
            <li key={t.id}>
              <span>{t.title} {t.location_code && `· ${t.location_code}`} {t.target_count && `· ${t.target_count} products`}</span>
              <span className="muted">{t.assignee} {t.due_date && `· due ${t.due_date}`}</span>
              <button className="secondary" onClick={() => api('PATCH', `/api/v1/tasks/${t.id}`, { status: t.status === 'DONE' ? 'OPEN' : 'DONE' }).then(load)}>
                {t.status === 'DONE' ? 'Reopen' : 'Mark done'}
              </button>
            </li>
          ))}
        </ul>
      </section>
    </>
  )
}
