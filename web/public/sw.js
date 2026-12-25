// Keeps the app shell available offline. API data and photographs are never cached here.
const CACHE = 'shell-v1'
// Store the page and its scripts at install time, so the app opens offline after a single visit.
self.addEventListener('install', (e) => e.waitUntil((async () => {
  const cache = await caches.open(CACHE)
  const page = await fetch('/index.html')
  const assets = [...(await page.clone().text()).matchAll(/(?:src|href)="(\/assets\/[^"]+)"/g)].map((m) => m[1])
  await cache.put('/index.html', page)
  await cache.addAll(assets)
  await self.skipWaiting()
})()))
self.addEventListener('activate', (e) => e.waitUntil(self.clients.claim()))
self.addEventListener('fetch', (e) => {
  const url = new URL(e.request.url)
  if (e.request.method !== 'GET' || url.origin !== location.origin || url.pathname.startsWith('/api/')) return
  const key = e.request.mode === 'navigate' ? '/index.html' : e.request
  e.respondWith(
    fetch(e.request)
      .then((res) => {
        if (res.ok) {
          const copy = res.clone()
          caches.open(CACHE).then((c) => c.put(key, copy))
        }
        return res
      })
      .catch(() => caches.match(key).then((hit) => hit ?? Response.error())),
  )
})
