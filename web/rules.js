// The rules of the aisles a visitor can choose. The simulator wrote one file for each valid set (DayFile.kt).

export const CHOICES = [
  { key: 'width', title: 'Aisles', options: { wide: 'Wide', narrow: 'Narrow' } },
  { key: 'direction', title: 'Direction', options: { free: 'Free', oneway: 'One way' } },
  { key: 'people', title: 'People per aisle', options: { 1: '1', 2: '2', any: 'No limit' } },
]

export const DEFAULT_RULES = { width: 'wide', direction: 'free', people: 'any' }

/** In a narrow aisle walked both ways, two people would get stuck face to face. */
const isStuck = rules => rules.width === 'narrow' && rules.direction === 'free' && rules.people !== '1'

/** Applies one choice. If it clashes with the others, the last click wins and another rule gives way. */
export function choose(rules, key, value) {
  const wanted = { ...rules, [key]: value }
  if (!isStuck(wanted)) return wanted
  return key === 'direction' ? { ...wanted, width: 'wide' } : { ...wanted, direction: 'oneway' }
}

/** Alone in an aisle, its width changes nothing, so there is a single file for both. */
export function fileFor({ width, direction, people }) {
  return `days/${people === '1' ? 'wide' : width}-${direction}-${people}.json`
}
