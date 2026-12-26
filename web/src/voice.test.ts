import { expect, test } from 'vitest'
import { parseSpoken } from './voice'

test('reads name, price, MRP and quantity from a spoken sentence', () => {
  expect(parseSpoken('steel water bottle price rupees 1,450 MRP 1,500 quantity 6'))
    .toEqual({ title: 'steel water bottle', sellingPrice: '1450', mrp: '1500', quantity: '6' })
  expect(parseSpoken('price tag holder')).toEqual({ title: 'price tag holder' })
  expect(parseSpoken('quantity 3')).toEqual({ quantity: '3' })
})
