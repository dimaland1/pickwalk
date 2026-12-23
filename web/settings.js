// What a visitor can choose. The simulator plays the day again after each change.

export const CHOICES = [
  { key: 'width', title: 'Aisles', options: { wide: 'Wide', narrow: 'Narrow' } },
  { key: 'direction', title: 'Direction', options: { free: 'Free', oneway: 'One way' } },
  { key: 'people', title: 'People per aisle', options: { 1: '1', 2: '2', any: 'No limit' } },
  { key: 'pickers', title: 'Pickers', options: { 3: '3', 4: '4', 5: '5', 6: '6' } },
  { key: 'boxes', title: 'Boxes per trip', options: { 2: '2', 4: '4', 6: '6' } },
  { key: 'orders', title: 'Orders', options: { 75: 'Quiet', 100: 'Usual', 125: 'Busy' } },
  { key: 'storage', title: 'Best sellers', options: { '': 'None', SCATTERED: 'Scattered', NEAR_STATION: 'Near the station', EVERY_AISLE: 'In every aisle', IMPROVED: 'Improved' } },
]

// Of days 1 to 30, day 22 is the closest to the average for one order at a time.
export const DEFAULT_SETTINGS = { day: 22, width: 'wide', direction: 'free', people: 'any', pickers: '4', boxes: '4', orders: '100', storage: '' }

/** In a narrow aisle walked both ways, two people would get stuck face to face. The simulator refuses it. */
const isStuck = settings => settings.width === 'narrow' && settings.direction === 'free' && settings.people !== '1'

/** Applies one choice. If it clashes with the others, the last click wins and another setting gives way. */
export function choose(settings, key, value) {
  const wanted = { ...settings, [key]: value }
  if (!isStuck(wanted)) return wanted
  return key === 'direction' ? { ...wanted, width: 'wide' } : { ...wanted, direction: 'oneway' }
}

/** The same settings, in the order in which the simulator takes them (Engine.kt). */
export function forSimulator({ day, pickers, boxes, orders, width, direction, people, storage }) {
  return [day, Number(pickers), Number(boxes), Number(orders), width === 'wide', direction === 'oneway', people === 'any' ? 0 : Number(people), storage]
}
