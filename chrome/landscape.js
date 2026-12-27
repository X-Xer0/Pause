// Canvas translation of ui/Landscape.kt. All artwork is drawn in 400-wide units.
const skies = [
  ['#10111b', '#514477', '#f47d80', '#ffce85', '#c46578', '#774568', '#322847'],
  ['#101c38', '#225b80', '#60b9bd', '#ffe5a3', '#599197', '#315f7a', '#1d354e'],
  ['#1a1538', '#644aa6', '#cf85da', '#ffbf9f', '#a66fb6', '#5a438d', '#332957'],
  ['#271b35', '#8b416a', '#ff8061', '#ffd472', '#c85956', '#813551', '#432843']
]
const night = '#10111b'

export function landscape(canvas, index = 0, gauge = undefined) {
  const header = gauge !== undefined
  const width = canvas.clientWidth
  if (!width || !canvas.clientHeight) return
  canvas.width = width * devicePixelRatio
  canvas.height = canvas.clientHeight * devicePixelRatio
  const c = canvas.getContext('2d')
  const unit = canvas.width / 400
  c.scale(unit, unit)
  const h = canvas.height / unit
  const horizon = h * (header ? .815 : .68)
  const lake = h - horizon
  const [top, dusk, glow, light, peaks, hills, forest] = skies[index % 4]
  let seed = index + 232
  const random = () => (seed = seed * 16807 % 2147483647) / 2147483647
  const x = header ? 200 : [222, 158, 252, 186][index % 4]
  const r = header ? 18 : Math.min(55, h * .135)
  const y = header ? horizon - r * .22 : horizon * .58

  function gradient(brush, stops) {
    for (const [offset, color] of stops) brush.addColorStop(offset, color)
    return brush
  }
  function disc(x, y, r, ink) {
    c.fillStyle = ink
    c.beginPath()
    c.arc(x, y, r, 0, Math.PI * 2)
    c.fill()
  }
  function shape(ink, path) {
    c.fillStyle = ink
    c.fill(new Path2D(path))
  }
  c.fillStyle = gradient(c.createLinearGradient(0, 0, 0, horizon),
    [[header ? .2 : 0, top], [header ? .64 : .46, dusk], [.88, glow], [1, light]])
  c.fillRect(0, 0, 400, h)
  for (let i = 0; i < 130; i++) {
    const px = random() * 400, py = random() * horizon * .82
    c.globalAlpha = random() * (header && Math.abs(px - 200) < 108 ? .26 : .8)
    disc(px, py, .28 + random() * .74, '#fff8f0')
    if (i % 11 === 0) {
      c.fillRect(px - 2.8, py - .3, 5.6, .6)
      c.fillRect(px - .3, py - 2.8, .6, 5.6)
    }
  }
  c.globalAlpha = 1
  const halo = r * (header ? 4.3 : 3.3)
  disc(x, y, halo, gradient(c.createRadialGradient(x, y, 0, x, y, halo),
    [[0, '#fff0bcdb'], [.5, light + '66'], [1, glow + '00']]))
  disc(x, y, r, gradient(c.createLinearGradient(0, y - r, 0, y + r),
    [[0, '#fff8f0'], [1, '#fff0bc']]))
  if (header) {
    disc(200, h * .58, 64, gradient(c.createRadialGradient(200, h * .58, 0, 200, h * .58, 64),
      [[0, night + 'aa'], [.55, night + '7a'], [1, night + '00']]))
  } else if (h > 200) {
    c.save()
    c.translate(x > 200 ? 70 : 270, y * .86)
    c.strokeStyle = forest
    c.lineWidth = 2
    c.stroke(new Path2D('M0 0q7 0 10 5q4 -5 10 -6M29 -16q6 0 9 5q3 -5 9 -6M51 5q5 0 8 4q3 -4 8 -5'))
    c.restore()
  }
  for (let i = 0; i < 25; i++) {
    const px = random() * 400
    if (!header || px < 80 || px > 270) {
      c.fillStyle = '#fff0bc24'
      c.fillRect(px, horizon * (.7 + random() * .26), random() * 65 + 10, .5 + random())
    }
  }

  c.save()
  c.translate(0, horizon)
  c.scale(1, Math.min(1.8, horizon / (header ? 340 : 245)))
  shape(peaks, 'M0 0V-80L42 -56 63 -62 83 -48 99 -51 114 -38 131 -33 148 -21 159 -23 194 -3 202 0 228 -10 254 -31 268 -28 299 -54 318 -46 332 -62 347 -67 375 -94 400 -72V0Z')
  shape(hills, 'M0 0V-71L28 -81 57 -56 78 -49 96 -33 120 -29 156 -11 177 -7 191 0 207 0 243 -10 272 -29 284 -25 315 -41 337 -44 361 -65 373 -61 400 -80V0Z')
  shape(forest, 'M0 0V-54L42 -38 92 -19 119 -15 172 0 228 0 271 -11 301 -16 354 -40 400 -52V0Z')
  c.restore()
  c.fillStyle = gradient(c.createLinearGradient(0, horizon, 0, h), [[0, light], [.24, glow], [.67, hills], [1, night]])
  c.fillRect(0, horizon, 400, lake)
  for (let i = 0; i < 230; i++) {
    const k = random()
    const spread = i % 3 ? r * (1.3 + k) : 400
    c.fillStyle = `rgba(255,240,188,${(.26 + .74 * random()) * (1 - k)})`
    c.fillRect(x + (random() - .5) * spread - 5, horizon + lake * k, 5 + 16 * random(), .4 + 1.8 * random())
  }
  for (const side of [1, -1]) {
    c.save()
    c.translate(side > 0 ? 0 : 400, horizon)
    c.scale(side, 1)
    const reach = side > 0 ? 122 : 105
    const depth = Math.min(h * .25, 120)
    for (const near of [false, true]) {
      const w = reach * (near ? .84 : 1.2)
      const bottom = lake * (near ? .19 : .045)
      const height = depth * (near ? .32 : .39)
      c.fillStyle = near ? night : '#211e35'
      c.beginPath()
      c.moveTo(0, -height)
      c.quadraticCurveTo(w * .6, bottom, w, bottom)
      c.lineTo(0, bottom + lake * .08)
      c.fill()
      for (let i = 0; i < 100; i++) {
        const f = random(), taper = 1 - f
        const tx = w * f, ty = bottom - (height + bottom) * taper ** 2 * .85
        const tree = depth * (.08 + random() * (near ? .72 : .26)) * taper
        c.beginPath()
        for (let j = 1; j <= 5; j++) {
          const ry = ty - tree * (5 - j) / 6
          c.moveTo(tx, ry - tree * .37)
          c.lineTo(tx + tree * .022 * j, ry)
          c.lineTo(tx - tree * .022 * j, ry)
        }
        c.fill()
      }
    }
    c.scale(reach, lake)
    const bend = side > 0 ? .46 : .61
    shape(night, `M0 0L.35 .23 .21 .26Q1 ${bend - .09} 1.21 ${bend}L.76 ${bend + .06} Q1.2 .72 1.9 1H0Z`)
    c.restore()
  }
  c.fillStyle = gradient(c.createLinearGradient(0, horizon + lake * .28, 0, h), [[0, night + '00'], [1, night]])
  c.fillRect(0, horizon, 400, lake)
  if (header) dial(c, h, gauge)
}

function dial(c, height, progress) {
  const radius = height * .296
  c.translate(200, height * .52)
  c.lineCap = 'round'
  const angle = t => (150 + 240 * t) * Math.PI / 180
  const at = (a, r) => [Math.cos(a) * r, Math.sin(a) * r]
  for (let i = 0; i <= 60; i++) {
    const major = i % 5 === 0
    const a = angle(i / 60)
    c.strokeStyle = progress !== null && i / 60 <= progress ? '#ffbd83' : major ? '#fff8f0aa' : '#fff8f055'
    c.lineWidth = major ? 1.5 : 1
    c.beginPath()
    c.moveTo(...at(a, radius * 1.07))
    c.lineTo(...at(a, radius * (major ? 1.14 : 1.1)))
    c.stroke()
  }
  if (progress === null) return
  const ink = c.createLinearGradient(-radius, 0, radius, 0)
  ink.addColorStop(0, '#ff8a7a')
  ink.addColorStop(.5, '#ffbd83')
  ink.addColorStop(1, '#ffe9a1')
  c.lineWidth = 4.5
  for (const [t, color] of [[1, '#fff8f02e'], [progress, ink]]) {
    c.strokeStyle = color
    c.beginPath()
    c.arc(0, 0, radius, angle(0), angle(t))
    c.stroke()
  }
  for (const [size, color] of [[11, '#ffbd8333'], [5, '#fff8f0']]) {
    c.fillStyle = color
    c.beginPath()
    c.arc(...at(angle(progress), radius), size, 0, Math.PI * 2)
    c.fill()
  }
}
