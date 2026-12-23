import * as THREE from 'three'
import { activityAt, corners, positionAt, tripAt, waitingAt } from './playback.js'

const VEST = 0xffd21f
const CARDBOARD = new THREE.Color(0xc08a52)
const LATE = new THREE.Color(0xff3a26)
const GOODS = [0x5d5145, 0x51473d, 0x4a4c50, 0x635748, 0x44464a].map(color => new THREE.Color(color))

// From a position nobody visits to one emptied forty times a day.
const HEAT = [0x14161a, 0x3d2c14, 0x9a5a12, 0xffc21f, 0xfff3c4].map(color => new THREE.Color(color))
const HOTTEST = 40

const material = (color, more) => new THREE.MeshStandardMaterial({ color, roughness: .85, ...more })
const glowing = color => material(color, { emissive: color, emissiveIntensity: .2 })
const materials = {
  floor: material(0x121315), rack: material(0x33363b), station: glowing(0xe9e3d6), vest: glowing(VEST),
  skin: material(0xd9a27e), trousers: material(0x3d4c74), helmet: material(0xf4f1ea), cart: material(0xb9bdc4, { metalness: .3 }),
  box: material(0xffffff), freshBox: material(CARDBOARD), lateBox: material(LATE), hidden: new THREE.MeshBasicMaterial({ visible: false }),
}
const cube = new THREE.BoxGeometry(1, 1, 1)
const headShape = new THREE.SphereGeometry(.2, 16, 12)
const helmetShape = new THREE.SphereGeometry(.225, 16, 8, 0, Math.PI * 2, 0, 1.5)
const targetShape = new THREE.CylinderGeometry(1.1, 1.1, 2.6, 8)

function block(parent, surface, [width, height, depth], [x, y, z]) {
  const mesh = new THREE.Mesh(cube, surface)
  mesh.scale.set(width, height, depth)
  mesh.position.set(x, y, z)
  mesh.castShadow = mesh.receiveShadow = true
  parent.add(mesh)
  return mesh
}

export function createLights(scene, reach) {
  scene.add(new THREE.HemisphereLight(0xdfe6ff, 0x1a1510, 1.15))
  const sun = new THREE.DirectionalLight(0xfff0da, 2.6)
  sun.position.set(-50, 90, 45)
  sun.castShadow = true
  sun.shadow.mapSize.set(4096, 4096)
  sun.shadow.bias = -.0006
  Object.assign(sun.shadow.camera, { left: -reach, right: reach, top: reach, bottom: -reach, near: 1, far: 300 })
  scene.add(sun)
}

/** One warehouse, played with one method. The simulator's (x, y) floor becomes (x, z) here, centred on the building. */
export class WarehouseView {
  constructor(day, method) {
    this.day = day
    this.root = new THREE.Group()
    this.width = (day.aisles - 1) * day.metresBetweenAisles
    this.depth = day.backCorridor

    this.floor = block(this.root, materials.floor, [this.width + 7, .3, this.depth + 7], [0, -.15, 0])
    this.floor.castShadow = false
    block(this.root, materials.station, [2.6, .5, 1.5], [this.sceneX(0) - 2.3, .25, this.sceneZ(0) + .4])
    this.addShelves()

    this.route = new THREE.Mesh(new THREE.BufferGeometry(), new THREE.MeshBasicMaterial({ color: VEST, side: THREE.DoubleSide }))
    this.route.visible = false
    this.root.add(this.route)
    this.targets = new THREE.Group()
    this.root.add(this.targets)
    this.play(day, method)
  }

  /** Shows another day in the same building. There may be more pickers and more orders than before. */
  play(day, method) {
    this.day = day
    this.method = method
    this.pickers?.forEach(picker => this.root.remove(picker.root))
    this.pickers = method.pickers.map(picker => new PickerView(this, picker))
    if (this.queue) { this.root.remove(this.queue); this.queue.dispose() }
    this.queue = new THREE.InstancedMesh(cube, materials.box, day.arrivals.length)
    this.queue.castShadow = this.queue.receiveShadow = true
    this.queue.frustumCulled = false
    this.queue.setColorAt(0, CARDBOARD)
    this.root.add(this.queue)
  }

  sceneX(x) { return x - this.width / 2 }
  sceneZ(y) { return this.depth / 2 - y }

  addShelves() {
    const { aisles, positionsPerAisle, metresBetweenAisles, metresBetweenPositions } = this.day
    const goods = this.goods = new THREE.InstancedMesh(cube, material(0xffffff), aisles * positionsPerAisle * 2)
    goods.castShadow = goods.receiveShadow = true
    const matrix = new THREE.Matrix4()
    let index = 0
    for (let aisle = 0; aisle < aisles; aisle++) {
      for (const side of [-1, 1]) {
        const x = this.sceneX(aisle * metresBetweenAisles) + side * SHELF_OFFSET
        block(this.root, materials.rack, [.62, .9, positionsPerAisle * metresBetweenPositions], [x, .45, 0])
        for (let position = 1; position <= positionsPerAisle; position++) {
          const height = .35 + scatter(index) * .55
          matrix.makeScale(.5, height, .8 * metresBetweenPositions).setPosition(x, .9 + height / 2, this.sceneZ(position * metresBetweenPositions))
          goods.setMatrixAt(index, matrix)
          index++
        }
      }
    }
    this.root.add(goods)
    this.colourShelves(null)
  }

  /** Shows how much each position sells, given as [aisle, position, items a day], or plain goods for null. */
  colourShelves(sales) {
    const { positionsPerAisle } = this.day, count = this.goods.count
    for (let index = 0; index < count; index++) {
      this.goods.setColorAt(index, sales ? HEAT[0] : GOODS[Math.floor(scatter(index + .5) * GOODS.length)])
    }
    for (const [aisle, position, items] of sales ?? []) {
      const left = (aisle - 1) * 2 * positionsPerAisle + position - 1
      for (const index of [left, left + positionsPerAisle]) this.goods.setColorAt(index, heatOf(items))
    }
    this.goods.instanceColor.needsUpdate = true
  }

  /** Moves everything to this moment. [ease] goes from 0 (stay) to 1 (jump there). */
  update(now, ease) {
    this.pickers.forEach(picker => picker.update(now, ease))
    this.updateQueue(now)
  }

  updateQueue(now) {
    const matrix = new THREE.Matrix4(), alreadyThere = new Map(), pileSize = new Map()
    const waits = waitingAt(this.method, now).sort((a, b) => b.from - a.from) // the oldest in front, where late ones show
    waits.forEach(wait => pileSize.set(wait.x, (pileSize.get(wait.x) ?? 0) + 1))
    waits.forEach((wait, index) => {
      const rank = alreadyThere.get(wait.x) ?? 0
      alreadyThere.set(wait.x, rank + 1)
      // Three boxes wide and four high. Past eight rows, the pile grows higher instead of longer.
      const levels = Math.max(4, Math.ceil(pileSize.get(wait.x) / 24))
      const column = rank % 3, level = Math.floor(rank / 3) % levels, row = Math.floor(rank / 3 / levels)
      matrix.makeScale(1, .8, 1).setPosition(
        this.sceneX(wait.x) + (column - 1) * 1.12 - (wait.x === 0 ? 1.1 : 0), .4 + level * .83, this.sceneZ(0) + 2.7 + row * 1.12,
      )
      this.queue.setMatrixAt(index, matrix)
      this.queue.setColorAt(index, this.day.isLate(wait.order, now) ? LATE : CARDBOARD)
    })
    this.queue.count = waits.length
    this.queue.instanceMatrix.needsUpdate = true
    this.queue.instanceColor.needsUpdate = true
  }

  /** Draws the whole trip of a picker on the floor, and marks the shelves still to visit. */
  showTrip(picker, now) {
    const trip = picker?.trip
    this.route.visible = this.targets.visible = !!trip
    if (!trip) { this.drawnTrip = null; return }
    if (this.drawnTrip !== trip) {
      this.drawnTrip = trip
      this.route.geometry.dispose()
      this.route.geometry = ribbon(corners(trip).map(p => [this.sceneX(p.x) + picker.lane, this.sceneZ(p.y) + picker.lane]))
      this.targets.clear()
      for (const [, aisle, position] of trip.picks) {
        const mark = new THREE.Mesh(cube, this.route.material)
        const x = this.sceneX((aisle - 1) * this.day.metresBetweenAisles)
        mark.scale.set(.6, .16, .9)
        mark.position.set(x + (position % 2 ? 1 : -1) * SHELF_OFFSET, 1.95, this.sceneZ(position * this.day.metresBetweenPositions))
        this.targets.add(mark)
      }
    }
    trip.picks.forEach(([time], i) => { this.targets.children[i].visible = time > now })
  }
}

const SHELF_OFFSET = 1.18 // from the middle of the aisle

/** A square root, so that ordinary products can still be told apart below the best sellers. */
function heatOf(items) {
  const heat = Math.sqrt(Math.min(1, items / HOTTEST)) * (HEAT.length - 1)
  const step = Math.min(HEAT.length - 2, Math.floor(heat))
  return HEAT[step].clone().lerp(HEAT[step + 1], heat - step)
}

/** A number from 0 to 1 that looks random but is the same at every visit. */
const scatter = n => { const wave = Math.sin(n * 12.9898) * 43758.5453; return wave - Math.floor(wave) }

class PickerView {
  constructor(warehouse, picker) {
    this.warehouse = warehouse
    this.picker = picker
    this.trip = null
    // Pickers walk slightly apart. The model lets them cross freely, so this only avoids drawing one inside another.
    this.rank = picker.number - (warehouse.day.pickers + 1) / 2
    this.lane = this.rank * .34 * Math.min(1, 4 / warehouse.day.pickers)

    this.root = new THREE.Group()
    this.root.scale.setScalar(1.75) // larger than life, to be seen from far away
    this.legs = [-.14, .14].map(x => block(this.root, materials.trousers, [.2, .8, .22], [x, .4, 0]))
    block(this.root, materials.vest, [.56, .7, .34], [0, 1.13, 0])
    this.arms = [-.36, .36].map(x => block(this.root, materials.vest, [.14, .6, .16], [x, 1.12, .22]))
    const head = new THREE.Mesh(headShape, materials.skin)
    head.position.y = 1.68
    const helmet = new THREE.Mesh(helmetShape, materials.helmet)
    helmet.position.y = 1.72
    this.root.add(head, helmet, this.createCart())

    // An invisible volume, easier to click than the person.
    this.target = new THREE.Mesh(targetShape, materials.hidden)
    this.target.position.set(0, 1, .3)
    this.root.add(this.target)
    warehouse.root.add(this.root)
  }

  createCart() {
    const cart = new THREE.Group()
    cart.position.z = .95
    block(cart, materials.cart, [.74, .07, 1.05], [0, .3, 0])
    block(cart, materials.cart, [.7, .06, .06], [0, 1, -.52])
    for (const x of [-.32, .32]) block(cart, materials.cart, [.06, .75, .06], [x, .65, -.52])
    this.boxes = Array.from({ length: this.warehouse.day.ordersPerBatch }, (_, i) =>
      block(cart, materials.freshBox, [.34, .34, .44], [i % 2 ? .18 : -.18, .52 + Math.floor(i / 4) * .36, i % 4 < 2 ? .24 : -.24]))
    return cart
  }

  update(now, ease) {
    const { day } = this.warehouse
    this.trip = tripAt(this.picker.trips, now)
    let x, z, heading = 0, walking = false, picking = false
    if (this.trip) {
      const place = positionAt(this.trip, now)
      walking = place.dx !== 0 || place.dy !== 0
      picking = activityAt(this.trip, now) === 'picking'
      heading = walking ? Math.atan2(place.dx, -place.dy) : this.root.rotation.y
      x = this.warehouse.sceneX(place.x)
      z = this.warehouse.sceneZ(place.y)
    } else {
      // Free pickers line up beside the packing station, or stand at the front of their own zone.
      const { home } = this.picker
      const sharesHome = this.warehouse.method.pickers.some(other => other !== this.picker && other.home.x === home.x)
      x = this.warehouse.sceneX(home.x) + (sharesHome ? .05 + (this.picker.number - 1) * 2.1 : 0)
      z = this.warehouse.sceneZ(home.y) + .6
    }

    const { position, rotation } = this.root
    position.x += (x + this.lane - position.x) * ease
    position.z += (z + this.lane - position.z) * ease
    const turn = heading - rotation.y
    rotation.y += Math.atan2(Math.sin(turn), Math.cos(turn)) * ease

    const stride = walking ? Math.sin(now * .00115 + this.rank) * .55 : 0
    this.legs.forEach((leg, i) => { leg.rotation.x = i ? -stride : stride; leg.position.z = (i ? .35 : -.35) * stride })
    this.arms[0].rotation.x = -.9
    this.arms[1].rotation.x = picking ? -1.2 + Math.sin(now * .0009) * .5 : -.9

    this.boxes.forEach((box, i) => {
      const order = this.trip && now < this.trip.deliveredAt ? this.trip.orders[i] : undefined
      box.visible = order !== undefined
      if (box.visible) box.material = day.isLate(order, now) ? materials.lateBox : materials.freshBox
    })
  }
}

/** A flat line of constant width through these floor points. Each stretch follows an axis. */
function ribbon(points) {
  const half = .13, vertices = []
  for (let i = 0; i + 1 < points.length; i++) {
    const [ax, az] = points[i], [bx, bz] = points[i + 1]
    const left = Math.min(ax, bx) - half, right = Math.max(ax, bx) + half
    const back = Math.min(az, bz) - half, front = Math.max(az, bz) + half
    vertices.push(left, .05, back, right, .05, back, right, .05, front, left, .05, back, right, .05, front, left, .05, front)
  }
  return new THREE.BufferGeometry().setAttribute('position', new THREE.Float32BufferAttribute(vertices, 3))
}
