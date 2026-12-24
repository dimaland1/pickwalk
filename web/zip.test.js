import assert from 'node:assert/strict'
import test from 'node:test'
import { crc32, zip } from './zip.js'

test('the checksum is the usual one', () => {
  assert.equal(crc32(new TextEncoder().encode('123456789')), 0xcbf43926)
})

test('the archive says where each file starts', () => {
  const archive = zip({ 'a.csv': 'x,y\n', 'b.csv': 'é\n' })
  const view = new DataView(archive.buffer)
  const end = archive.length - 22
  assert.equal(view.getUint32(end, true), 0x06054b50)
  assert.equal(view.getUint16(end + 10, true), 2)

  let entry = view.getUint32(end + 16, true)
  const contents = [0, 1].map(() => {
    const size = view.getUint32(entry + 24, true), nameLength = view.getUint16(entry + 28, true), start = view.getUint32(entry + 42, true)
    assert.equal(view.getUint32(start, true), 0x04034b50)
    entry += 46 + nameLength
    return new TextDecoder().decode(archive.slice(start + 30 + nameLength, start + 30 + nameLength + size))
  })
  assert.deepEqual(contents, ['x,y\n', 'é\n'])
})
