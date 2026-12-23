import * as THREE from 'three'
import { OverheadCamera } from './camera.js'
import { activityAt, clock, lateCount, prepare, waitingAt, HOUR, MINUTE } from './playback.js'
import { CHOICES, choose, DEFAULT_RULES, fileFor } from './rules.js'
import { createLights, WarehouseView } from './scene.js'
import { Timeline } from './timeline.js'

const SPEED = 10 // simulated seconds per real second
const START_CLOCK = 11.4 // just before the busiest hour, where the methods start to differ
const ICONS = { play: 'M7 4l13 8-13 8z', pause: 'M6 4h4v16H6zM14 4h4v16h-4z' }

const $ = selector => document.querySelector(selector)
const prefersStillness = matchMedia('(prefers-reduced-motion: reduce)').matches

/** Each file is downloaded once, when it is first needed. */
const days = new Map()
function load(rules) {
  const file = fileFor(rules)
  if (!days.has(file)) {
    days.set(file, fetch(file).then(async response => {
      if (!response.ok) throw new Error(`${file} is missing`)
      return prepare(await response.json())
    }))
  }
  return days.get(file)
}

let rules = DEFAULT_RULES
let day = await load(rules).catch(error => {
  $('#message').textContent = 'No day to show yet. Run: ./gradlew --quiet run --args="view"'
  throw error
})

// ---------- what is on screen

const canvas = $('#scene')
const renderer = new THREE.WebGLRenderer({ canvas, antialias: true })
renderer.setPixelRatio(Math.min(devicePixelRatio, 2))
renderer.shadowMap.enabled = true
const scene = new THREE.Scene()
scene.background = new THREE.Color(0x000000)
createLights(scene, 105)
const overhead = new OverheadCamera()

const warehouses = day.methods.map((method, index) => {
  const view = new WarehouseView(day, method)
  scene.add(view.root)
  const label = document.createElement('button')
  label.className = 'name'
  label.innerHTML = '<b></b><span></span> <span class="late"></span>'
  label.firstChild.textContent = method.name
  label.onclick = () => lookAt(index)
  $('#names').append(label)
  return Object.assign(view, { index, label })
})
const timeline = new Timeline($('#timeline'), time => { now = time })
timeline.play(day)

// ---------- what the visitor chose

let now = Math.min(day.end, Math.max(0, (START_CLOCK - day.openingHour) * HOUR))
let playing = !prefersStillness
let close = null // index of the warehouse seen from close, or null for all of them
let chosen = null // the picker whose trip is shown

function lookAt(index) {
  close = index
  if (chosen && chosen.warehouse !== warehouses[index]) chosen = null
  document.body.classList.toggle('close', close !== null)
  warehouses.forEach(warehouse => {
    const visible = close === null || close === warehouse.index
    warehouse.root.visible = visible
    warehouse.label.classList.toggle('hidden', !visible)
  })
  overhead.resetZoom()
  aim()
  timeline.drawCurves(close)
}

/** Plays the same day again with other rules, from the same moment. */
async function follow(newRules) {
  rules = newRules
  showRules()
  const newDay = await load(newRules)
  if (rules !== newRules) return // another click came first
  day = newDay
  now = Math.min(now, day.end)
  shownTime = -Infinity
  warehouses.forEach((warehouse, i) => warehouse.play(day, day.methods[i]))
  timeline.play(day)
  timeline.drawCurves(close)
}

function showRules() {
  $('#rules').querySelectorAll('button').forEach(button => {
    button.setAttribute('aria-pressed', rules[button.dataset.key] === button.dataset.value)
  })
}

function openRules(open) {
  $('#rules').classList.toggle('open', open)
  $('#gear').setAttribute('aria-expanded', open)
}

function setPlaying(value) {
  playing = value
  if (playing && now >= day.end) now = 0
  $('#play').innerHTML = `<svg viewBox="0 0 24 24"><path d="${playing ? ICONS.pause : ICONS.play}"/></svg>`
  $('#play').setAttribute('aria-label', playing ? 'Pause' : 'Play')
}

// ---------- layout

/** Side by side on a wide window, one under the other on a phone. */
function layout() {
  const angle = overhead.baseAngle, { width, depth } = warehouses[0]
  const gap = overhead.portrait ? depth + 39 : width + 17
  warehouses.forEach((warehouse, i) => {
    const shift = (i - (warehouses.length - 1) / 2) * gap
    if (overhead.portrait) warehouse.root.position.set(Math.sin(angle) * shift, 0, Math.cos(angle) * shift)
    else warehouse.root.position.set(Math.cos(angle) * shift, 0, -Math.sin(angle) * shift)
  })
  renderer.setSize(innerWidth, innerHeight, false)
  aim(true)
  timeline.drawCurves(close)
}

function aim(immediately) {
  const { width, depth } = warehouses[0], count = warehouses.length
  if (close !== null) {
    const { x, z } = warehouses[close].root.position
    if (overhead.portrait) overhead.aimAt(x, z + 14, width + 17, 60, immediately)
    else overhead.aimAt(x + 3, z + 5, width + 33, depth + 21, immediately)
  } else if (overhead.portrait) overhead.aimAt(0, 20, width + 17, (depth + 42) * count, immediately)
  else overhead.aimAt(2.5, 9, (width + 17) * count + 16, depth + 31, immediately)
}

function placeLabel(warehouse) {
  const margin = innerWidth <= 760 ? 20 : 32
  let x = margin, y = innerWidth <= 760 ? 72 : 104
  if (close === null) {
    const corner = new THREE.Vector3(-warehouse.width / 2 - 3, 0, warehouse.depth / 2 + 16).add(warehouse.root.position)
    const place = overhead.toScreen(corner)
    x = Math.max(margin, place.x)
    y = Math.min(innerHeight - 165, place.y)
  }
  warehouse.label.style.transform = `translate(${Math.round(x)}px, ${Math.round(y)}px)`
}

// ---------- text

function setText(element, text) { if (element.textContent !== text) element.textContent = text }

function describe(warehouse) {
  const [, waiting, late] = warehouse.label.children
  const lateOrders = lateCount(warehouse.method, now)
  setText(waiting, `${waitingAt(warehouse.method, now).length} waiting`)
  setText(late, lateOrders ? `${lateOrders} late` : '')
}

function describeChosenPicker() {
  const panel = $('#details')
  panel.classList.toggle('open', !!chosen)
  warehouses.forEach(warehouse => warehouse.showTrip(chosen?.warehouse === warehouse ? chosen : null, now))
  if (!chosen) return
  const { trip, picker } = chosen
  let html = `<h2>Picker ${picker.number}</h2>`
  if (!trip) html += '<p>Free, waiting for an order</p>'
  else {
    const oldest = Math.min(...trip.orders)
    const age = Math.floor((now - day.orderArrival(oldest)) / MINUTE)
    const what = trip.orders.length === 1 ? `Order ${oldest}, placed` : `${trip.orders.length} orders, the oldest placed`
    const next = trip.picks.findIndex(([time]) => time > now)
    const stops = trip.picks.map(([, aisle, position], i) =>
      `<li class="${i === next ? 'next' : next === -1 || i < next ? 'done' : ''}"><span>Aisle ${aisle}</span><span>shelf ${position}</span></li>`)
    html += `<p class="${day.isLate(oldest, now) ? 'late' : ''}">${what} ${age} min ago</p><ol>${stops.join('')}</ol><p>${activityAt(trip, now) === 'held up' ? 'Held up by another picker' : `${trip.metres} m walk`}</p>`
  }
  if (panel.dataset.shown !== html) { panel.innerHTML = html; panel.dataset.shown = html }
}

// ---------- mouse, touch and keyboard

const ray = new THREE.Raycaster()
function castFrom(event) {
  ray.setFromCamera(new THREE.Vector2(event.clientX / innerWidth * 2 - 1, 1 - event.clientY / innerHeight * 2), overhead.camera)
  return ray
}

/** The picker under the pointer or, failing that, the warehouse. */
function pointedAt(event) {
  castFrom(event)
  const visible = warehouses.filter(warehouse => warehouse.root.visible)
  const pickers = visible.flatMap(warehouse => warehouse.pickers)
  const [hit] = ray.intersectObjects(pickers.map(picker => picker.target), false)
  if (hit) return { picker: pickers.find(picker => picker.target === hit.object) }
  const [ground] = ray.intersectObjects(visible.map(warehouse => warehouse.floor), false)
  return ground ? { warehouse: visible.find(warehouse => warehouse.floor === ground.object) } : {}
}

let drag = null
canvas.onpointerdown = event => {
  drag = { x: event.clientX, turn: overhead.turn, moved: false }
  canvas.setPointerCapture(event.pointerId)
}
canvas.onpointermove = event => {
  if (!drag) {
    const { picker, warehouse } = pointedAt(event)
    canvas.classList.toggle('clickable', !!picker || !!warehouse && close === null)
    return
  }
  const distance = event.clientX - drag.x
  if (Math.abs(distance) > 5) drag.moved = true
  if (drag.moved) overhead.rotate(drag.turn - distance * .004)
}
canvas.onpointercancel = () => { drag = null }
canvas.onpointerup = event => {
  const clicked = drag && !drag.moved
  drag = null
  if (!clicked) return
  const { picker, warehouse } = pointedAt(event)
  chosen = picker ?? null
  const target = picker?.warehouse ?? warehouse
  if (target && close !== target.index) lookAt(target.index)
}
canvas.addEventListener('wheel', event => {
  event.preventDefault()
  const point = castFrom(event).ray.intersectPlane(new THREE.Plane(new THREE.Vector3(0, 1, 0), 0), new THREE.Vector3())
  overhead.zoomTowards(point, Math.exp(-event.deltaY * .001))
}, { passive: false })

for (const { key, title, options } of CHOICES) {
  const group = document.createElement('section'), row = document.createElement('div')
  group.append(Object.assign(document.createElement('h2'), { textContent: title }), row)
  for (const value of Object.keys(options)) {
    const button = Object.assign(document.createElement('button'), { textContent: options[value] })
    Object.assign(button.dataset, { key, value })
    button.onclick = () => follow(choose(rules, key, value))
    row.append(button)
  }
  $('#rules').append(group)
}
showRules()
$('#gear').onclick = () => openRules(!$('#rules').classList.contains('open'))
$('#play').onclick = () => setPlaying(!playing)
$('#back').onclick = () => lookAt(null)
addEventListener('resize', layout)
addEventListener('keydown', event => {
  if (event.code === 'Space' && event.target.tagName !== 'BUTTON') { event.preventDefault(); setPlaying(!playing) }
  if (event.key === 'Escape') { if ($('#rules').classList.contains('open')) openRules(false); else if (chosen) chosen = null; else lookAt(null) }
})

// ---------- one image after another

let previous = performance.now()
function draw(time) {
  const seconds = Math.min(.5, (time - previous) / 1000) // no leap after the tab was hidden
  previous = time
  if (playing) now = Math.min(day.end, now + seconds * 1000 * SPEED)
  if (playing && now === day.end) setPlaying(false)

  const jumped = Math.abs(now - shownTime) > 2 * MINUTE
  shownTime = now
  warehouses.forEach(warehouse => warehouse.update(now, jumped ? 1 : 1 - Math.exp(-seconds * 14)))
  overhead.update(prefersStillness ? 1 : 1 - Math.exp(-seconds * 5))
  warehouses.forEach(warehouse => { placeLabel(warehouse); describe(warehouse) })
  describeChosenPicker()
  setText($('#clock'), clock(now, day.openingHour))
  timeline.drawCursor(now)
  renderer.render(scene, overhead.camera)
  requestAnimationFrame(draw)
}
let shownTime = -Infinity

layout()
setPlaying(playing)
$('#message').textContent = ''
requestAnimationFrame(draw)
