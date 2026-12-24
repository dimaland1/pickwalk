// Puts a few text files into one .zip archive, without compressing them. One download instead of four.

const CRC_TABLE = Array.from({ length: 256 }, (_, n) => {
  for (let bit = 0; bit < 8; bit++) n = n & 1 ? 0xedb88320 ^ n >>> 1 : n >>> 1
  return n >>> 0
})

export function crc32(bytes) {
  let crc = 0xffffffff
  for (const byte of bytes) crc = CRC_TABLE[(crc ^ byte) & 0xff] ^ crc >>> 8
  return (crc ^ 0xffffffff) >>> 0
}

const DATE = 0x0021 // January 1st, 1980, the first day the format knows

/** Numbers as the format wants them, lowest byte first: [value, how many bytes]. */
function header(...fields) {
  return Uint8Array.from(fields.flatMap(([value, size]) => Array.from({ length: size }, (_, i) => value >>> 8 * i & 0xff)))
}

/** [files] holds the text of each file by name. */
export function zip(files) {
  const encoder = new TextEncoder(), parts = [], directory = []
  let offset = 0
  for (const [name, text] of Object.entries(files)) {
    const title = encoder.encode(name), content = encoder.encode(text)
    // version, flags, method (0: stored), time, date, checksum, sizes, length of the name, extra field
    const common = [[20, 2], [0, 2], [0, 2], [0, 2], [DATE, 2], [crc32(content), 4], [content.length, 4], [content.length, 4], [title.length, 2], [0, 2]]
    const local = header([0x04034b50, 4], ...common)
    parts.push(local, title, content)
    directory.push(header([0x02014b50, 4], [20, 2], ...common, [0, 2], [0, 2], [0, 2], [0, 4], [offset, 4]), title)
    offset += local.length + title.length + content.length
  }
  const count = Object.keys(files).length, size = directory.reduce((sum, part) => sum + part.length, 0)
  const end = header([0x06054b50, 4], [0, 2], [0, 2], [count, 2], [count, 2], [size, 4], [offset, 4], [0, 2])

  const archive = new Uint8Array(offset + size + end.length)
  let at = 0
  for (const part of [...parts, ...directory, end]) { archive.set(part, at); at += part.length }
  return archive
}
