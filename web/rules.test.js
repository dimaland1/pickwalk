import { test } from 'node:test'
import assert from 'node:assert/strict'
import { CHOICES, choose, DEFAULT_RULES, fileFor } from './rules.js'

test('the last click wins when two rules clash', () => {
  const narrow = choose(DEFAULT_RULES, 'width', 'narrow')
  assert.deepEqual(narrow, { width: 'narrow', direction: 'oneway', people: 'any' })
  assert.deepEqual(choose(narrow, 'direction', 'free'), { width: 'wide', direction: 'free', people: 'any' })
})

test('alone in a narrow aisle, both directions are fine', () => {
  const alone = { width: 'narrow', direction: 'free', people: '1' }
  assert.deepEqual(choose({ ...alone, direction: 'oneway' }, 'direction', 'free'), alone)
  assert.deepEqual(choose(alone, 'people', '2'), { width: 'narrow', direction: 'oneway', people: '2' })
})

test('whatever the clicks, only the eight files of the simulator are asked for', () => {
  const seen = new Set(), files = new Set()
  const visit = rules => {
    const name = JSON.stringify(rules)
    if (seen.has(name)) return
    seen.add(name)
    files.add(fileFor(rules))
    for (const { key, options } of CHOICES) for (const value in options) visit(choose(rules, key, value))
  }
  visit(DEFAULT_RULES)
  assert.deepEqual([...files].sort(), [
    'narrow-oneway-2', 'narrow-oneway-any', 'wide-free-1', 'wide-free-2', 'wide-free-any', 'wide-oneway-1', 'wide-oneway-2', 'wide-oneway-any',
  ].map(name => `days/${name}.json`))
})
