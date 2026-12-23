import { test } from 'node:test'
import assert from 'node:assert/strict'
import { CHOICES, choose, DEFAULT_SETTINGS, forSimulator } from './settings.js'

const aisles = ({ width, direction, people }) => `${width} ${direction} ${people}`

test('the last click wins when two rules clash', () => {
  const narrow = choose(DEFAULT_SETTINGS, 'width', 'narrow')
  assert.equal(aisles(narrow), 'narrow oneway any')
  assert.equal(aisles(choose(narrow, 'direction', 'free')), 'wide free any')
})

test('alone in a narrow aisle, both directions are fine', () => {
  const alone = { ...DEFAULT_SETTINGS, width: 'narrow', people: '1' }
  assert.deepEqual(choose({ ...alone, direction: 'oneway' }, 'direction', 'free'), alone)
  assert.equal(aisles(choose(alone, 'people', '2')), 'narrow oneway 2')
})

// Needs the simulator: ./gradlew page
test('the simulator accepts whatever a visitor can click', async () => {
  const { playDay } = await import('../build/page/engine/pickwalk.mjs')
  const seen = new Map()
  const visit = settings => {
    const name = aisles(settings)
    if (seen.has(name)) return
    seen.set(name, settings)
    for (const { key, options } of CHOICES.slice(0, 3)) for (const value in options) visit(choose(settings, key, value))
  }
  visit(DEFAULT_SETTINGS)
  assert.equal(seen.size, 10)

  const others = CHOICES.slice(3).flatMap(({ key, options }) => Object.keys(options).map(value => ({ ...DEFAULT_SETTINGS, [key]: value })))
  for (const settings of [...seen.values(), ...others]) {
    const day = JSON.parse(playDay(...forSimulator(settings)))
    assert.equal(day.pickers, Number(settings.pickers))
    assert.equal(day.methods.length, 3)
    assert.ok(day.methods.every(method => method.readyAt.length === day.arrivals.length))
  }
})

test('the search for a better storage ends with shorter walks', async () => {
  const { searchStorage } = await import('../build/page/engine/pickwalk.mjs')
  const steps = [JSON.parse(searchStorage(true))]
  while (!steps.at(-1).done) steps.push(JSON.parse(searchStorage(true)))
  assert.ok(steps.at(-1).metresPerOrder < steps[0].metresPerOrder * .6)
  assert.ok(steps.every(({ sales }) => sales.length === steps[0].sales.length))
})
