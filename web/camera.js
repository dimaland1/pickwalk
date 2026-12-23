import * as THREE from 'three'

const HEIGHT_ANGLE = .86
const clamp = (value, low, high) => Math.min(high, Math.max(low, value))

/** Looks down at the warehouses from above, at an angle. */
export class OverheadCamera {
  constructor() {
    this.camera = new THREE.OrthographicCamera(-1, 1, 1, -1, 1, 700)
    this.turn = 0
    this.resetZoom()
  }

  get portrait() { return innerWidth < innerHeight }
  get baseAngle() { return this.portrait ? .21 : .42 }

  resetZoom() {
    this.zoom = 1
    this.pan = { x: 0, z: 0 }
  }

  /** Moves so that a floor area of this size, around this point, fills the window. */
  aimAt(x, z, width, height, immediately = false) {
    this.goal = { x, z, width, height }
    if (immediately || !this.view) this.view = { ...this.goal }
  }

  rotate(turn) { this.turn = clamp(turn, -1.1, .7) }

  /** Zooms while keeping this floor point under the pointer. */
  zoomTowards(point, factor) {
    const before = this.zoom
    this.zoom = clamp(before * factor, 1, 4)
    if (this.zoom === 1) { this.resetZoom(); return }
    const share = 1 - before / this.zoom
    this.pan.x += (point.x - this.view.x - this.pan.x) * share
    this.pan.z += (point.z - this.view.z - this.pan.z) * share
  }

  update(ease) {
    for (const key in this.view) this.view[key] += (this.goal[key] - this.view[key]) * ease
    const ratio = innerWidth / innerHeight, angle = this.baseAngle + this.turn
    const half = Math.max(this.view.width / ratio, this.view.height) / 2 / this.zoom
    Object.assign(this.camera, { left: -half * ratio, right: half * ratio, top: half, bottom: -half })
    this.camera.updateProjectionMatrix()
    const x = this.view.x + this.pan.x, z = this.view.z + this.pan.z
    this.camera.position.set(
      x + Math.sin(angle) * Math.cos(HEIGHT_ANGLE) * 300, Math.sin(HEIGHT_ANGLE) * 300, z + Math.cos(angle) * Math.cos(HEIGHT_ANGLE) * 300,
    )
    this.camera.lookAt(x, 0, z)
    this.camera.updateMatrixWorld()
  }

  /** Where a point of the scene falls in the window, in pixels. */
  toScreen(point) {
    const p = point.clone().project(this.camera)
    return { x: (p.x + 1) / 2 * innerWidth, y: (1 - p.y) / 2 * innerHeight }
  }
}
