// Shared by the isolated viewer script, popup and background scripts.
globalThis.Pause = (() => {
  // Firefox exposes promise-based extension APIs under browser.
  const api = globalThis.browser ?? globalThis.chrome
  const sites = ['instagram', 'youtube']
  const origins = site => ['', 'www.', 'm.'].map(prefix => `https://${prefix}${site}.com/*`)

  function source(address) {
    let url
    try { url = new URL(address) } catch { return null }
    if (url.protocol !== 'https:' || url.username || url.password || url.port) return null
    return sites.find(site => origins(site).includes(url.origin + '/*')) ?? null
  }

  // Only the viewer keeps the path, in memory. Ignore query strings and fragments.
  function clip(address) {
    const site = source(address)
    if (!site) return null
    const pattern = site === 'instagram'
      ? /^\/reels?\/([\w-]{3,100})\/?$/
      : /^\/shorts\/([\w-]{3,100})\/?$/
    return pattern.exec(new URL(address).pathname)?.[1] ?? null
  }

  class Dwell {
    last = null
    candidate = null
    get pending() { return this.candidate != null && this.candidate !== this.last }

    // Only a fresh observation can settle a visit. Ads and focus gaps cancel
    // the pending second but keep the last settled clip to suppress replays.
    sample(key, now) {
      if (key !== this.candidate || now - this.time > 750 || now < this.time) {
        this.candidate = key
        this.since = now
      }
      this.time = now
      if (!this.pending || now - this.since < 1000) return false
      this.last = key
      return true
    }
  }

  function localDay(date = new Date()) {
    const pad = n => String(n).padStart(2, '0')
    return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
  }

  function weekEnding(day) {
    return Array.from({ length: 7 }, (_, i) => {
      const date = new Date(day + 'T12:00:00')
      date.setDate(date.getDate() + i - 6)
      return localDay(date)
    })
  }

  const defaults = {
    paused: false, reduceMotion: false,
    limits: { remind: false, goal: 20, quiet: false, start: '22:00', end: '07:00', breakMinutes: 0 },
    badge: { corner: 'top-right', size: 16, opacity: 90 }
  }
  const emptyDay = { instagram: 0, youtube: 0, correction: 0, previous: null, seconds: 0, longest: 0 }
  const total = day => day.instagram + day.youtube + day.correction

  function adjust(day, delta) {
    if (delta === 'undo') {
      return { ...day, correction: day.previous ?? day.correction, previous: null }
    }
    const correction = Math.max(-day.instagram - day.youtube, day.correction + delta)
    if (correction === day.correction) return day
    return { ...day, previous: day.correction, correction }
  }

  function reminder(limits, count, sessionSeconds, date = new Date()) {
    const { start, end, quiet, remind, goal, breakMinutes } = limits
    const time = date.toTimeString().slice(0, 5)
    if (quiet && (start < end ? start <= time && time < end :
      start > end && (start <= time || time < end))) return 'Quiet hours'
    if (breakMinutes && sessionSeconds >= breakMinutes * 60) return 'Take a break'
    if (remind && count >= goal) return 'Daily goal reached'
    if (remind && goal > 1 && count === goal - 1) return '1 left'
    return ''
  }

  function csv(days) {
    const lines = ['date,visits,instagram_reels,youtube_shorts,manual_adjustment,viewing_seconds,longest_session_seconds']
    for (const date of Object.keys(days).sort()) {
      const row = days[date]
      lines.push([date, total(row), row.instagram, row.youtube, row.correction, row.seconds, row.longest].join(','))
    }
    return lines.join('\r\n') + '\r\n'
  }

  return { api, sites, origins, source, clip, Dwell, localDay, weekEnding, defaults, emptyDay, total, adjust, reminder, csv }
})()
