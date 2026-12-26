import { describe, expect, it } from 'vitest'
import { wrap } from './draw'

const ctx = { measureText: (t: string) => ({ width: t.length * 10 }) } as unknown as CanvasRenderingContext2D

describe('wrap', () => {
  it('breaks on words and marks text that was cut', () => {
    expect(wrap(ctx, 'brass lamp for the puja room', 120, 3)).toEqual(['brass lamp', 'for the puja', 'room'])
    expect(wrap(ctx, 'brass lamp for the puja room', 120, 2)).toEqual(['brass lamp', 'for the puja…'])
    expect(wrap(ctx, '', 120, 2)).toEqual([])
  })
})
