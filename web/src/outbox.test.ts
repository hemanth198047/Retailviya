import 'fake-indexeddb/auto'
import { beforeEach, expect, test, vi } from 'vitest'
import { pending, save, sync, type Capture } from './outbox'

const capture = (clientRef: string, userId = 'u1'): Capture => ({
  clientRef, userId, createdAt: 1, barcode: '', title: '', sellingPrice: 10, mrp: null, quantity: 1,
  locationCode: '', photos: [], submit: false,
})
const reply = (status: number, body: unknown) =>
  new Response(JSON.stringify(body), { status, headers: { 'content-type': 'application/json' } })

beforeEach(() => {
  indexedDB.deleteDatabase('retailviya')
  vi.unstubAllGlobals()
})

test('keeps captures while offline and sends them later', async () => {
  await save(capture('a'))
  vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('offline')))
  await sync('u1', () => {})
  expect(await pending('u1')).toHaveLength(1)
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(reply(201, { id: 'p', status: 'DRAFT' })))
  await sync('u1', () => {})
  expect(await pending('u1')).toHaveLength(0)
})

test('shows a rejected capture instead of retrying it for ever', async () => {
  await save(capture('b'))
  const fetch = vi.fn().mockResolvedValue(reply(409, { detail: 'Barcode already used' }))
  vi.stubGlobal('fetch', fetch)
  await sync('u1', () => {})
  await sync('u1', () => {})
  expect((await pending('u1'))[0].error).toBe('Barcode already used')
  expect(fetch).toHaveBeenCalledTimes(1)
})

test("never uploads another user's captures", async () => {
  await save(capture('c', 'someone-else'))
  const fetch = vi.fn()
  vi.stubGlobal('fetch', fetch)
  await sync('u1', () => {})
  expect(fetch).not.toHaveBeenCalled()
})
