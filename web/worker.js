// Loading the simulator takes a moment. Listen at once, or the first message would be lost meanwhile.
const engine = import('./engine/pickwalk.mjs')

onmessage = async ({ data: settings }) => {
  try {
    const { playDay } = await engine
    postMessage({ day: JSON.parse(playDay(...settings)) })
  } catch (error) {
    postMessage({ error: String(error) })
  }
}
