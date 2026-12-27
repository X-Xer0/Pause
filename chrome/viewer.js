(() => {
  const { api, source, clip, Dwell, localDay, reminder } = Pause
  if (globalThis.pauseRunning || api.extension.inIncognitoContext || window !== top) return
  const site = source(location.href)
  if (!site) return
  globalThis.pauseRunning = true

  function visible(element) {
    if (!element.checkVisibility({ checkOpacity: true, checkVisibilityCSS: true })) return false
    const rect = element.getBoundingClientRect()
    return rect.width > 0 && rect.height > 0 && rect.bottom > 0 && rect.right > 0 &&
      rect.top < innerHeight && rect.left < innerWidth
  }

  function dominant(video) {
    if (video.readyState < 2 || !visible(video)) return false
    const r = video.getBoundingClientRect()
    const width = Math.min(r.right, innerWidth) - Math.max(0, r.left)
    const height = Math.min(r.bottom, innerHeight) - Math.max(0, r.top)
    return width >= Math.min(150, innerWidth * 0.45) && height >= innerHeight * 0.4 &&
      width * height >= r.width * r.height * 0.65
  }

  const actions = [
    '#comments-button', '#like-button', '#share-button', 'ytm-like-button-renderer',
    'button[aria-label]', '[role="button"][aria-label]', 'svg[aria-label]'
  ].join(',')
  function controls(player) {
    let comment = false, other = false
    for (const element of player.querySelectorAll(actions)) {
      if (!visible(element)) continue
      const label = (element.getAttribute('aria-label') || '').slice(0, 64)
      if (element.id === 'comments-button' || /\bcomments?\b/i.test(label)) comment = true
      if (element.matches('#like-button, #share-button, ytm-like-button-renderer') ||
          /^(?:unlike|like|share)\b/i.test(label)) other = true
      if (comment && other) return true
    }
    return false
  }

  function sponsored(player) {
    if (player.querySelector('.ad-showing, .ad-interrupting')) return true
    const markers = player.querySelectorAll(
      'ytd-ad-slot-renderer, .ytp-ad-badge, [aria-label="Sponsored" i], [aria-label="Advertisement" i]')
    if (Array.from(markers).some(visible)) return true
    // Instagram can render a plain label without an ad-specific selector.
    for (const el of player.querySelectorAll('span, yt-formatted-string')) {
      const node = el.firstChild
      if (node?.nodeType === Node.TEXT_NODE && node.length <= 20 &&
          /^(sponsored|advertisement)$/i.test(node.data.trim()) && visible(el)) return true
    }
    return false
  }

  function verified() {
    if (document.pictureInPictureElement) return false
    const videos = Array.from(document.querySelectorAll('video')).filter(dominant)
    if (videos.length !== 1) return false
    const video = videos[0]
    const player = video.closest('ytd-reel-video-renderer, ytm-reel-item-renderer, article, [role="dialog"]') ||
      video.closest('ytd-shorts, ytm-shorts, main, [role="main"]')
    if (!player || !controls(player) || sponsored(player)) return false
    for (const dialog of document.querySelectorAll('dialog[open], [role="dialog"], [aria-modal="true"]')) {
      if (!dialog.contains(video) && visible(dialog)) return false
    }
    return true
  }

  // The page can observe the presence of the badge. Keep its contents in
  // a closed shadow tree and leave all clicks and keyboard events untouched.
  const host = document.createElement('div')
  const root = host.attachShadow({ mode: 'closed' })
  const pill = document.createElement('span')
  const sun = document.createElementNS('http://www.w3.org/2000/svg', 'svg')
  sun.setAttribute('viewBox', '0 0 32 32')
  sun.style.cssText = 'width:1.25em;height:1.25em'
  for (const [d, fill] of [
    ['M2 17a14 14 0 1 1 28 0v1H2ZM10 9v6h3V9ZM19 9v6h3V9Z', '#ffbd83'],
    ['M2 21H30V24H2Z', '#ff996d'], ['M8 26H24V29H8Z', '#ff7f72']
  ]) {
    const path = document.createElementNS(sun.namespaceURI, 'path')
    path.setAttribute('d', d)
    path.setAttribute('fill', fill)
    path.setAttribute('fill-rule', 'evenodd')
    sun.append(path)
  }
  const text = document.createTextNode('')
  pill.append(sun, text)
  root.append(pill)

  let dwell = new Dwell()
  let day = localDay()
  let previousTime = null, elapsed = 0, sentSeconds = 0
  let timer, state, stopped = false
  let lastStyle
  const seconds = () => Math.floor(elapsed / 1000)

  function render() {
    if (!state || previousTime === null || stopped) return
    const { badge, count, limits } = state
    const [vertical, horizontal] = badge.corner.split('-')
    const note = reminder(limits, count, seconds())
    const label = String(count) + (dwell.pending ? '  +1…' : '') + (note ? ' · ' + note : '')
    if (label !== text.data) text.data = label
    const container = document.fullscreenElement || document.documentElement
    if (host.parentNode !== container) container.append(host)
    const style = [badge.corner, badge.opacity, badge.size, note].join('/')
    if (style === lastStyle) return
    lastStyle = style
    host.style.cssText = `all:initial!important;position:fixed!important;${vertical}:18px!important;
      ${horizontal}:18px!important;z-index:2147483647!important;pointer-events:none!important`
    pill.style.cssText = `display:flex;align-items:center;gap:6px;border:1px solid #ffffff2e;
      background:#10111b;color:${note ? '#ffbd83' : '#fff8f0'};opacity:${badge.opacity / 100};
      padding:6px 12px;border-radius:50px;font:700 ${badge.size}px/1.3 system-ui;white-space:pre`
  }

  async function report(visit = false) {
    const session = seconds()
    const message = { type: 'sample', day, visit, seconds: session - sentSeconds, session }
    sentSeconds = session
    try {
      const result = await api.runtime.sendMessage(message)
      if (stopped || day !== message.day) return
      if (!result || result.stop || result.error) return stop()
      if (result.rejected) {
        dwell.last = null
        return gap()
      }
      state = result
      render()
    } catch { stop() }
  }

  function gap() {
    if (seconds() > sentSeconds) report()
    previousTime = null
    elapsed = sentSeconds = 0
    dwell.sample(null, performance.now())
    host.remove()
  }

  function scan() {
    clearTimeout(timer)
    if (stopped) return
    if (!api.runtime?.id) return stop()
    const key = clip(location.href)
    const focused = !document.hidden && document.hasFocus()
    if (!key || !focused) {
      gap()
      if (!key) dwell = new Dwell()
      // Firefox versions without the Navigation API need a path-only recheck.
      if (focused && !window.navigation) timer = setTimeout(scan, 500)
      return
    }
    timer = setTimeout(scan, 200)
    if (day !== localDay()) {
      gap()
      day = localDay()
      dwell = new Dwell()
      state = null
    }
    if (!verified()) return gap()
    const now = performance.now()
    if (previousTime !== null && now - previousTime > 750) gap()
    const entering = previousTime === null
    if (!entering) elapsed += now - previousTime
    previousTime = now
    const visit = dwell.sample(key, now)
    if (entering || visit || seconds() - sentSeconds >= 5) report(visit)
    render()
  }

  const events = new AbortController()
  const listen = (target, type, fn) => target.addEventListener(type, fn, { signal: events.signal })
  function suspend() {
    clearTimeout(timer)
    gap()
  }
  function onMessage(message) {
    if (message.type === 'stop' && message.ids.includes(site)) stop()
  }
  function stop() {
    stopped = true
    clearTimeout(timer)
    host.remove()
    events.abort()
    if (api.runtime?.id) api.runtime.onMessage.removeListener(onMessage)
    globalThis.pauseRunning = false
  }
  api.runtime.onMessage.addListener(onMessage)
  listen(window, 'pagehide', suspend)
  listen(window, 'blur', suspend)
  listen(window, 'focus', scan)
  listen(window, 'pageshow', scan)
  listen(document, 'visibilitychange', scan)
  // SPA entry from a feed must work without inspecting that feed's DOM.
  if (window.navigation) listen(window.navigation, 'currententrychange', scan)
  scan()
})()
