import { test } from 'node:test'
import assert from 'node:assert/strict'
import { activityAt, clock, corners, lateCount, positionAt, prepare, queueCurve, salesByPosition, tripAt, waitingAt, MINUTE } from './playback.js'

// One picker, two orders. The second waits a minute and a half, and is ready after its deadline.
const trip = {
  picker: 1, orders: [1], deliveredAt: 90_000, metres: 20,
  path: [[0, 0, 0], [10_000, 0, 0], [20_000, 0, 10], [80_000, 0, 10], [90_000, 0, 0]], picks: [[80_000, 1, 10]],
}
const second = { ...trip, orders: [2], deliveredAt: 180_000, path: trip.path.map(([t, x, y]) => [t + 90_000, x, y]) }
const day = prepare({
  openingHour: 8, promisedWithin: 100_000, positionsPerAisle: 30, metresBetweenPositions: 1, pickers: 1, arrivals: [0, 0],
  methods: [{ name: 'Test', readyAt: [90_000, 180_000], waits: [[2, 0, 0, 0, 90_000]], trips: [trip, second] }],
})
const [method] = day.methods

test('a picker is somewhere between two moments of the path', () => {
  assert.deepEqual(positionAt(trip, 15_000), { x: 0, y: 5, dx: 0, dy: 1, until: 20_000 })
  assert.deepEqual(positionAt(trip, 50_000), { x: 0, y: 10, dx: 0, dy: 0, until: 80_000 })
})

test('standing still is not always picking', () => {
  const held = { deliveredAt: 60_000, picks: [[40_000, 1, 5]], path: [[0, 0, 0], [15_000, 0, 0], [20_000, 0, 0], [30_000, 0, 5], [40_000, 0, 5], [45_000, 0, 0], [60_000, 0, 0]] }
  assert.deepEqual([5_000, 17_000, 25_000, 35_000, 50_000].map(now => activityAt(held, now)), ['handling', 'held up', 'walking', 'picking', 'handling'])
})

test('a trip ends exactly when the next one starts', () => {
  assert.equal(tripAt(method.pickers[0].trips, 89_999).orders[0], 1)
  assert.equal(tripAt(method.pickers[0].trips, 90_000).orders[0], 2)
  assert.equal(tripAt(method.pickers[0].trips, 180_000), null)
})

test('an order waits until a picker takes it', () => {
  assert.equal(waitingAt(method, 89_999).length, 1)
  assert.equal(waitingAt(method, 90_000).length, 0)
  assert.deepEqual(queueCurve(method, 3 * MINUTE), [1, 1, 0, 0])
})

test('an order is late from its deadline on, not from the moment it is ready', () => {
  assert.equal(lateCount(method, 100_000), 0)
  assert.equal(lateCount(method, 100_001), 1)
})

test('standing still adds no corner', () => {
  assert.deepEqual(corners(trip), [{ x: 0, y: 0 }, { x: 0, y: 10 }, { x: 0, y: 0 }])
})

test('the clock starts at the opening hour', () => {
  assert.equal(clock(0, 8), '08:00')
  assert.equal(clock(4 * 60 * MINUTE + 59_999, 8), '12:00')
  assert.equal(clock(17 * 60 * MINUTE, 8), '01:00') // the pickers finish after midnight
})

test('the heat map counts the items taken at each position', () => {
  const trips = [{ picks: [[10, 1, 2], [20, 3, 4]] }, { picks: [[30, 1, 2]] }]
  assert.deepEqual(salesByPosition({ trips }), [[1, 2, 2], [3, 4, 1]])
})
