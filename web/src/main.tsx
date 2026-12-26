import { StrictMode, useCallback, useEffect, useState } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter, Navigate, NavLink, Route, Routes } from 'react-router'
import { api, ApiError, type Me } from './api'
import { Capture } from './pages/Capture'
import { Catalogue } from './pages/Catalogue'
import { Dashboard } from './pages/Dashboard'
import { Design } from './pages/Design'
import { Video } from './pages/Video'
import { Orders } from './pages/Orders'
import { Channels } from './pages/Channels'
import { Insights } from './pages/Insights'
import { Languages } from './i18n'
import { Help } from './pages/Help'
import { PhotoTools } from './pages/PhotoTools'
import { Supply } from './pages/Supply'
import { Import } from './pages/Import'
import { Labels } from './pages/Labels'
import { Login } from './pages/Login'
import { ProductDetail } from './pages/ProductDetail'
import { Products } from './pages/Products'
import { Share } from './pages/Share'
import { Settings } from './pages/Settings'
import { Tasks } from './pages/Tasks'
import { SessionContext } from './session'
import './styles.css'

const ME = 'me'

function Workspace() {
  const [me, setMe] = useState<Me | null | undefined>(undefined)
  const [meta, setMeta] = useState({ productName: '', allowRegistration: false, supportContact: '' })

  const reload = useCallback(async () => {
    try {
      const next = await api<Me>('GET', '/api/v1/auth/me')
      localStorage.setItem(ME, JSON.stringify(next))
      setMe(next)
    } catch (e) {
      if (e instanceof ApiError && e.status === 401) {
        localStorage.removeItem(ME)
        setMe(null)
      } else {
        // Offline: keep the last signed-in profile so capturing can continue.
        setMe(JSON.parse(localStorage.getItem(ME) ?? 'null'))
      }
    }
  }, [])

  useEffect(() => {
    reload()
    api('GET', '/api/public/meta').then((m) => {
      setMeta(m)
      document.title = m.productName
    }).catch(() => {})
  }, [reload])

  if (me === undefined) return <p className="center">Loading…</p>
  if (me === null) return <Login meta={meta} onDone={reload} />
  const can = (p: string) => me.permissions.includes(p)
  const logout = async () => {
    await api('POST', '/api/v1/auth/logout').catch(() => {})
    localStorage.removeItem(ME)
    setMe(null)
  }

  return (
    <SessionContext.Provider value={{ me, productName: meta.productName, reload, can }}>
      <header className="top noprint">
        <strong>{me.business.name}</strong>
        <nav>
          <NavLink to="/" end>Overview</NavLink>
          <NavLink to="/capture">Capture</NavLink>
          <NavLink to="/products">Products</NavLink>
          <NavLink to="/import">Import</NavLink>
          <NavLink to="/share">Share</NavLink>
          <NavLink to="/design">Design</NavLink>
          <NavLink to="/video">Video</NavLink>
          <NavLink to="/orders">Orders</NavLink>
          <NavLink to="/channels">Channels</NavLink>
          <NavLink to="/insights">Insights</NavLink>
          <NavLink to="/tasks">Tasks</NavLink>
          <NavLink to="/settings">Settings</NavLink>
          <NavLink to="/help">Help</NavLink>
        </nav>
        <button className="link" onClick={logout}>Sign out {me.fullName}</button>
      </header>
      <main>
        <Routes>
          <Route path="/" element={<Dashboard />} />
          <Route path="/capture" element={<Capture />} />
          <Route path="/products" element={<Products />} />
          <Route path="/products/:id" element={<ProductDetail />} />
          <Route path="/import" element={<Import />} />
          <Route path="/share" element={<Share />} />
          <Route path="/design" element={<Design />} />
          <Route path="/video" element={<Video />} />
          <Route path="/orders" element={<Orders />} />
          <Route path="/channels" element={<Channels />} />
          <Route path="/insights" element={<Insights />} />
          <Route path="/help" element={<Help contact={meta.supportContact} />} />
          <Route path="/photos" element={<PhotoTools />} />
          <Route path="/labels" element={<Labels />} />
          <Route path="/tasks" element={<Tasks />} />
          <Route path="/settings" element={<Settings />} />
          <Route path="*" element={<Navigate to="/" />} />
        </Routes>
      </main>
    </SessionContext.Provider>
  )
}

function PublicPage() {
  const [languages, setLanguages] = useState(['en'])
  useEffect(() => { api('GET', '/api/public/meta').then((m) => setLanguages(m.languages)).catch(() => {}) }, [])
  return <Languages offered={languages}><Catalogue /></Languages>
}

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <BrowserRouter>
      <Routes>
        <Route path="/c/:slug" element={<PublicPage />} />
        <Route path="/c/:slug/k/:collection" element={<PublicPage />} />
        <Route path="/c/:slug/p/:sku" element={<PublicPage />} />
        <Route path="/supply/:slug/:token" element={<Supply />} />
        <Route path="*" element={<Workspace />} />
      </Routes>
    </BrowserRouter>
  </StrictMode>,
)

if (import.meta.env.PROD && 'serviceWorker' in navigator) navigator.serviceWorker.register('/sw.js')
