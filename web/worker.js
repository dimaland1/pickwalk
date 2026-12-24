const STEP = 70 // milliseconds during which each step of the search stays on screen, at least

// Loading the simulator takes a moment. Listen at once, or the first message would be lost meanwhile.
// Another request may be answered during the pauses of a search, so every answer carries its number.
const engine = import('./engine/pickwalk.mjs')
const searched = new Set() // directions for which a better storage was already looked for

onmessage = async ({ data: { id, settings, search, oneWay, journalDays } }) => {
  try {
    const { playDay, searchStorage, writeJournal } = await engine
    if (journalDays) {
      postMessage({ id, result: JSON.parse(writeJournal(journalDays, ...settings)) })
      return
    }
    if (search && !searched.has(oneWay)) {
      let progress
      do {
        const shown = new Promise(resolve => setTimeout(resolve, STEP))
        progress = JSON.parse(searchStorage(oneWay))
        postMessage({ id, progress })
        await shown
      } while (!progress.done)
      searched.add(oneWay)
    }
    postMessage({ id, result: JSON.parse(playDay(...settings)) })
  } catch (error) {
    postMessage({ id, error: String(error) })
  }
}
