import { HOUR, MINUTE, queueCurve } from './playback.js'

/** The bar at the bottom: how many orders wait with each method, all day long. Drag it to change the time. */
export class Timeline {
  constructor(element, onSeek) {
    this.canvas = element.querySelector('canvas')
    this.input = element.querySelector('input')
    this.input.oninput = () => onSeek(Number(this.input.value))
  }

  play(day) {
    this.day = day
    this.curves = day.methods.map(method => queueCurve(method, day.end))
    this.highest = Math.max(1, ...this.curves.flat())
    this.input.max = Math.floor(day.end)
  }

  /** The curves only change with the size or the chosen warehouse, so they are drawn once and kept. */
  drawCurves(chosen) {
    const { clientWidth: width, clientHeight: height } = this.canvas, ratio = Math.min(devicePixelRatio, 2)
    this.curvesImage = Object.assign(document.createElement('canvas'), { width: width * ratio, height: height * ratio })
    const pen = this.curvesImage.getContext('2d')
    pen.scale(ratio, ratio)
    const base = height - 22, x = time => time / this.day.end * width, y = count => base - count / this.highest * (base - 16)

    this.curves.forEach((curve, i) => {
      const bright = chosen === null || chosen === i
      pen.beginPath()
      curve.forEach((count, minute) => pen.lineTo(x(minute * MINUTE), y(count)))
      pen.strokeStyle = bright ? '#cfcac1' : '#3b3935'
      pen.lineWidth = 1.5
      pen.stroke()
      pen.lineTo(width, base)
      pen.lineTo(0, base)
      pen.fillStyle = bright ? '#f2efe91a' : '#f2efe908'
      pen.fill()
    })

    pen.fillStyle = '#3b3935'
    pen.fillRect(0, base, width, 1)
    pen.fillStyle = '#8b8780'
    pen.font = `13px ${getComputedStyle(document.body).fontFamily}`
    pen.fillText(`Orders waiting, up to ${this.highest}`, 0, 13)
    pen.textAlign = 'center'
    const step = Math.ceil(48 / x(HOUR)) // hours between two labels, so that they never touch
    for (let hour = 0; hour * HOUR < this.day.end; hour += step) {
      pen.fillText(`${(this.day.openingHour + hour) % 24}:00`, Math.min(width - 18, Math.max(16, x(hour * HOUR))), height - 4)
    }
  }

  drawCursor(now) {
    const { canvas, curvesImage } = this
    if (canvas.width !== curvesImage.width) canvas.width = curvesImage.width
    if (canvas.height !== curvesImage.height) canvas.height = curvesImage.height
    const pen = canvas.getContext('2d'), ratio = canvas.width / canvas.clientWidth
    pen.clearRect(0, 0, canvas.width, canvas.height)
    pen.drawImage(curvesImage, 0, 0)
    pen.fillStyle = '#ffd21f'
    pen.fillRect(now / this.day.end * canvas.width - ratio, 0, 2 * ratio, canvas.height - 20 * ratio)
    this.input.value = now
  }
}
