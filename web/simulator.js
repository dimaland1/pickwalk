// Runs the Kotlin simulator beside the page, in a worker, so that the picture never freezes while it computes.
import { forSimulator } from './settings.js'

const worker = new Worker(new URL('./worker.js', import.meta.url), { type: 'module' })
const requests = new Map()
let lastId = 0

worker.onmessage = ({ data: { id, progress, result, error } }) => {
  const { resolve, reject, onProgress } = requests.get(id)
  if (progress) { onProgress(progress); return }
  requests.delete(id)
  if (error) reject(new Error(error)); else resolve(result)
}
worker.onerror = event => {
  requests.forEach(({ reject }) => reject(new Error(event.message)))
  requests.clear()
}

function ask(request, onProgress) {
  return new Promise((resolve, reject) => {
    const id = ++lastId
    requests.set(id, { resolve, reject, onProgress })
    worker.postMessage({ id, ...request })
  })
}

/** Plays one day with every method. If a better storage must be found first, [onProgress] hears about the search. */
export function simulate(settings, onProgress) {
  return ask({ settings: forSimulator(settings), search: settings.storage === 'IMPROVED', oneWay: settings.direction === 'oneway' }, onProgress)
}

/** Everything that happened on [days] days in a row, starting with the day shown: the text of each CSV file, by name. */
export function writeJournal(settings, days) {
  return ask({ settings: forSimulator(settings), journalDays: days })
}
