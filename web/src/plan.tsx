import { useCallback, useEffect, useState } from 'react'
import { api } from './api'
import { useNotice } from './notice'
import { useSession } from './session'

type Plan = { plan: string; users: number; products: number; ai_jobs: number; max_users: number | null; max_products: number | null; max_ai_jobs: number | null }
type Rule = { kind: string; label: string; enabled: boolean }

export function PlanPanel() {
  const { can } = useSession()
  const { run, view } = useNotice()
  const [plan, setPlan] = useState<Plan>()
  const [rules, setRules] = useState<Rule[]>([])
  const load = useCallback(async () => {
    setPlan(await api<Plan>('GET', '/api/v1/plan'))
    setRules(await api<Rule[]>('GET', '/api/v1/automations'))
  }, [])
  useEffect(() => { if (can('MANAGE_TASKS')) run(load) }, [load, run, can])
  if (!can('MANAGE_TASKS') || !plan) return null
  const of = (used: number, max: number | null) => (max === null ? `${used} (no limit)` : `${used} of ${max}`)
  return (
    <>
      <section className="panel">
        <h2>Automatic tasks</h2>
        {view}
        {rules.map((r) => (
          <label className="check" key={r.kind}>
            <input type="checkbox" checked={r.enabled} disabled={!can('MANAGE_BUSINESS')}
              onChange={(e) => run(async () => { await api('PUT', `/api/v1/automations/${r.kind}`, { enabled: e.target.checked }); await load() })} />
            {r.label}
          </label>
        ))}
        <p className="muted">Checked every five minutes. Tasks go to the owner.</p>
        <button className="secondary" onClick={() => run(async () => {
          const result = await api('POST', '/api/v1/automations/run', {})
          if (!result.created) throw new Error('Nothing new needs a task.')
        }, 'Tasks created.')}>Check now</button>
      </section>
      <section className="panel">
        <h2>Plan and usage</h2>
        <p>Plan: {plan.plan}</p>
        <ul className="list">
          <li><span>Active team members</span><span>{of(plan.users, plan.max_users)}</span></li>
          <li><span>Products</span><span>{of(plan.products, plan.max_products)}</span></li>
          <li><span>AI jobs this month</span><span>{of(plan.ai_jobs, plan.max_ai_jobs)}</span></li>
        </ul>
        <p className="muted">No payments are collected through this system.</p>
      </section>
    </>
  )
}
