// Reads a day written by the simulator (DayJson.kt) and says what is happening at any moment.
// Nothing here draws. Times are in milliseconds since opening, distances in metres.

export const MINUTE = 60_000
export const HOUR = 60 * MINUTE

export function prepare(day) {
  const orderArrival = id => day.arrivals[id - 1]
  const deadline = id => orderArrival(id) + day.promisedWithin
  const methods = day.methods.map(method => {
    const waits = method.waits.map(([order, x, y, from, until]) => ({ order, x, y, from, until }))
    const pickers = Array.from({ length: day.pickers }, (_, i) => {
      const trips = method.trips.filter(trip => trip.picker === i + 1)
      const [, x, y] = trips[0]?.path[0] ?? [0, 0, 0]
      return { number: i + 1, trips, home: { x, y } }
    })
    const becameLate = method.readyAt.map((ready, i) => [ready, deadline(i + 1)])
      .filter(([ready, limit]) => ready > limit).map(([, limit]) => limit)
    return { name: method.name, trips: method.trips, waits, pickers, becameLate }
  })
  return {
    ...day,
    methods,
    orderArrival,
    isLate: (id, now) => now > deadline(id),
    backCorridor: (day.positionsPerAisle + 1) * day.metresBetweenPositions,
    end: Math.max(...day.methods.flatMap(method => method.readyAt)) + 2 * MINUTE,
  }
}

/** How many items were taken at each position in the day: aisle, position, items. Every method fetches the same ones. */
export function salesByPosition(method) {
  const sales = new Map()
  for (const trip of method.trips) for (const [, aisle, position] of trip.picks) {
    const key = `${aisle}/${position}`
    sales.set(key, (sales.get(key) ?? 0) + 1)
  }
  return [...sales].map(([key, items]) => [...key.split('/').map(Number), items])
}

/** The trip a picker is on, or null when the picker is free. */
export function tripAt(trips, now) {
  return trips.find(trip => trip.path[0][0] <= now && now < trip.path.at(-1)[0]) ?? null
}

/** Where a picker is during a trip, and whether they are walking. */
export function positionAt(trip, now) {
  const next = Math.max(1, trip.path.findIndex(([time]) => time > now))
  const [t0, x0, y0] = trip.path[next - 1], [t1, x1, y1] = trip.path[next]
  const share = (now - t0) / (t1 - t0)
  return { x: x0 + (x1 - x0) * share, y: y0 + (y1 - y0) * share, dx: Math.sign(x1 - x0), dy: Math.sign(y1 - y0), until: t1 }
}

/** What a picker is doing during a trip: 'walking', 'picking', 'handling' the boxes, or 'held up' by someone else. */
export function activityAt(trip, now) {
  const { dx, dy, until } = positionAt(trip, now)
  if (dx || dy) return 'walking'
  if (trip.picks.some(([time]) => time === until)) return 'picking'
  return until === trip.path[1][0] || until === trip.deliveredAt ? 'handling' : 'held up'
}

/** The corners of a trip, without the moments spent standing still. */
export function corners(trip) {
  return trip.path.map(([, x, y]) => ({ x, y })).filter((p, i, all) => i === 0 || p.x !== all[i - 1].x || p.y !== all[i - 1].y)
}

export const waitingAt = (method, now) => method.waits.filter(wait => wait.from <= now && now < wait.until)

export const lateCount = (method, now) => method.becameLate.filter(time => time < now).length

/** How many orders are waiting, minute by minute. */
export function queueCurve(method, end) {
  const curve = new Array(Math.ceil(end / MINUTE) + 1).fill(0)
  for (const { from, until } of method.waits) {
    for (let minute = Math.ceil(from / MINUTE); minute * MINUTE < until; minute++) curve[minute]++
  }
  return curve
}

export function clock(now, openingHour) {
  const minutes = Math.floor(now / MINUTE) + openingHour * 60
  return `${String(Math.floor(minutes / 60) % 24).padStart(2, '0')}:${String(minutes % 60).padStart(2, '0')}`
}
