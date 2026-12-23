// Runs the Kotlin simulator beside the page, in a worker, so that the picture never freezes while it computes.

const worker = new Worker(new URL('./worker.js', import.meta.url), { type: 'module' })
const waiting = []

// The worker answers in the order it was asked.
worker.onmessage = ({ data }) => {
  const { resolve, reject } = waiting.shift()
  if (data.error) reject(new Error(data.error)); else resolve(data.day)
}
worker.onerror = event => { waiting.splice(0).forEach(({ reject }) => reject(new Error(event.message))) }

/** Plays one day with every method. Takes what forSimulator() gives. */
export function simulate(settings) {
  return new Promise((resolve, reject) => {
    waiting.push({ resolve, reject })
    worker.postMessage(settings)
  })
}
