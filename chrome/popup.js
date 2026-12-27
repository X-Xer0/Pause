import { landscape } from './landscape.js'

const { api, sites, origins, total, weekEnding, localDay, emptyDay, Dwell } = Pause
const $ = id => document.getElementById(id)
const all = selector => document.querySelectorAll(selector)

function element(tag, ...children) {
  const node = document.createElement(tag)
  node.append(...children)
  return node
}

function svg(name) {
  const icon = document.createElementNS('http://www.w3.org/2000/svg', 'svg')
  const use = document.createElementNS(icon.namespaceURI, 'use')
  use.setAttribute('href', 'assets/icons.svg#' + name)
  icon.setAttribute('aria-hidden', 'true')
  icon.append(use)
  return icon
}
for (const el of all('[data-icon]')) el.append(svg(el.dataset.icon))

let state, current = 'today', selected, noticeTimer
const today = () => state.days[state.day] ?? emptyDay
const visits = n => n + (n === 1 ? ' visit' : ' visits')
const correction = n => 'Manual adjustment  ' + (n > 0 ? '+' : '') + n
const dateLabel = (day, format = { month: 'short', day: 'numeric' }) =>
  new Date(day + 'T12:00:00').toLocaleDateString('en-US', format)
function duration(seconds) {
  if (seconds > 0 && seconds < 60) return seconds + 's'
  const minutes = Math.floor(seconds / 60)
  if (minutes < 60) return minutes + ' min'
  return Math.floor(minutes / 60) + 'h' + (minutes % 60 ? ' ' + minutes % 60 + 'm' : '')
}

function notify(text) {
  clearTimeout(noticeTimer)
  $('notice').textContent = text
  $('notice').hidden = false
  noticeTimer = setTimeout(() => { $('notice').hidden = true }, 3000)
}

async function request(type, payload = {}) {
  const reply = await api.runtime.sendMessage({ type, ...payload })
  if (!reply || reply.error) throw new Error('Pause could not complete that action.')
  return reply
}

async function update(type = 'read', payload) {
  try {
    const next = await request(type, payload)
    if (next.day !== state?.day) selected = next.day
    state = next
    document.body.classList.toggle('reduce', state.settings.reduceMotion)
    if (current === 'today') showToday()
    if (current === 'week') showWeek()
    if (current === 'settings') showSettings()
    if (current === 'limits') previewLimits()
    return true
  } catch {
    notify('Couldn’t update Pause. Reopen the popup to try again.')
    return false
  }
}

function navigate(page) {
  current = page
  for (const section of all('main > section')) section.hidden = section.id !== page
  for (const button of all('nav button')) {
    if (button.dataset.page === page) button.setAttribute('aria-current', 'page')
    else button.removeAttribute('aria-current')
  }
  document.querySelector('main').scrollTop = 0
  if (page === 'today') showToday()
  if (page === 'week') showWeek()
  if (page === 'limits') showLimits()
  if (page === 'settings') showSettings()
}

function stats(row) {
  function metric(name, seconds, title) {
    const label = element('div', element('b', duration(seconds)), element('small', title))
    const item = element('div', svg(name), label)
    item.className = 'metric'
    return item
  }
  const panel = element('div', metric('Clock', row.seconds, 'Est. viewing'),
    metric('Timer', row.longest, 'Longest session'))
  panel.className = 'panel stats'
  return panel
}

function breakdown(row, live = false) {
  const detected = row.instagram + row.youtube
  return sites.map(site => {
    const [name, icon] = site === 'instagram' ? ['Instagram Reels', 'Instagram'] : ['YouTube Shorts', 'YouTube']
    const off = live && !state.sites.includes(site)
    const bar = element('progress')
    bar.setAttribute('aria-hidden', 'true')
    bar.max = detected || 1
    bar.value = row[site]
    const item = element('div', element('i', svg(icon)), element('div', name, bar))
    item.className = 'row source'
    item.dataset.icon = icon
    if (off) item.append(element('small', 'Off'))
    item.append(element('b', row[site]))
    return item
  })
}

function showToday() {
  const row = today(), count = total(row)
  const { limits: { remind, goal }, paused } = state.settings
  const manual = !state.sites.length
  $('statusText').textContent = manual ? 'Manual' : paused ? 'Paused' : 'Counting'
  $('status').classList.toggle('enabled', !manual && !paused)
  $('countLabel').textContent = remind ? 'Today' : 'Reels & Shorts'
  if ($('count').textContent !== String(count)) {
    $('count').textContent = count
    $('count').classList.remove('changed')
    requestAnimationFrame(() => $('count').classList.add('changed'))
  }
  $('count').style.fontSize = Math.min(66, 201 / String(count).length) + 'px'
  $('remaining').textContent = !remind ? (count === 1 ? 'visit today' : 'visits today') :
    count >= goal ? 'Daily goal reached' : `${goal - count} of ${goal} left`
  landscape($('sky'), 0, remind ? (goal ? Math.min(count / goal, 1) : 1) : null)
  $('todayStats').replaceChildren(stats(row))
  $('todaySources').replaceChildren(...breakdown(row, true))
  $('setup').hidden = !manual
  $('active').hidden = manual
  $('correction').hidden = !row.correction && row.previous === null
  $('correction').querySelector('span').textContent = $('delta').textContent = correction(row.correction)
  $('adjusted').textContent = count
  for (const button of all('[data-adjust="undo"]')) button.hidden = row.previous === null
  document.querySelector('[data-adjust="-1"]').disabled = !count
}

function showWeek() {
  const days = weekEnding(state.day)
  const rows = Object.values(state.days)
  const peak = Math.max(1, ...rows.map(total))
  const sum = rows.reduce((sum, row) => sum + total(row), 0)
  $('range').textContent = dateLabel(days[0]) + ' – ' + dateLabel(state.day)
  $('average').textContent = rows.length ? visits(Math.round(sum / rows.length)) : '–'
  $('averageInfo').textContent = rows.length ? 'Includes partial days. A dash means no data.' :
    'Your first visit or adjustment will start your week.'
  $('playRecap').disabled = !rows.length
  $('bars').replaceChildren()
  for (const date of days) {
    const row = state.days[date]
    const button = document.createElement('button')
    button.setAttribute('aria-pressed', date === selected)
    button.setAttribute('aria-label', dateLabel(date) + ', ' + (row ? visits(total(row)) : 'no data'))
    const track = element('span')
    track.className = 'track'
    button.append(row ? total(row) : '–', track, dateLabel(date, { weekday: 'short' }))
    if (row) {
      const bar = document.createElement('span')
      bar.style.height = total(row) / peak * 100 + '%'
      track.append(bar)
    }
    button.onclick = () => {
      selected = date
      showWeek()
      $('bars').querySelector('[aria-pressed=true]').focus({ preventScroll: true })
    }
    $('bars').append(button)
  }
  const row = state.days[selected]
  $('dayTitle').textContent = selected === state.day ? 'Today' :
    dateLabel(selected, { weekday: 'long', month: 'short', day: 'numeric' })
  $('dayCount').textContent = row ? visits(total(row)) : ''
  if (row) {
    $('dayDetails').replaceChildren(stats(row), ...breakdown(row))
    if (row.correction) $('dayDetails').append(element('p', correction(row.correction)))
  } else {
    $('dayDetails').replaceChildren(element('p', 'No data for this day. It’s left out of the average.'))
  }
}

function showLimits() {
  const limits = state.settings.limits
  $('goal').max = Math.max(150, limits.goal)
  for (const field of ['goal', 'start', 'end', 'breakMinutes']) $(field).value = limits[field]
  $('quiet').checked = limits.quiet
  $(limits.remind ? 'remind' : 'countOnly').checked = true
  previewLimits()
}
function previewLimits() {
  const goal = $('goal').valueAsNumber, remaining = goal - total(today())
  const quiet = $('quiet').checked
  const invalid = quiet && $('start').value === $('end').value
  $('goalValue').value = goal
  $('goalNote').textContent = !$('remind').checked ? 'Daily limit off' :
    goal === 0 ? 'Reminder on entry' : remaining > 0 ? remaining + ' left today' : 'Daily goal reached'
  $('interval').value = Number($('breakMinutes').value) ? $('breakMinutes').value + ' min' : 'Off'
  document.querySelector('.times').hidden = !quiet
  $('start').disabled = $('end').disabled = !quiet
  $('limitNote').textContent = invalid ? 'Choose different start and end times.' :
    'Reminders appear on the badge. You stay in control of playback.'
  $('saveLimits').disabled = invalid
}
$('limitForm').oninput = previewLimits
for (const button of all('[data-step]')) button.onclick = () => {
  const goal = $('goal'), value = goal.valueAsNumber + Number(button.dataset.step)
  goal.max = Math.min(10000, Math.max(150, value))
  goal.value = value
  previewLimits()
}
$('limitForm').onsubmit = async event => {
  event.preventDefault()
  const limits = {
    goal: $('goal').valueAsNumber, remind: $('remind').checked, quiet: $('quiet').checked,
    start: $('start').value, end: $('end').value, breakMinutes: $('breakMinutes').valueAsNumber
  }
  if (await update('settings', { patch: { limits } })) {
    navigate('today')
    notify('Limits saved')
  }
}

function showSettings() {
  for (const site of sites) {
    $(site).checked = state.sites.includes(site)
    $(site + 'Info').textContent = `${today()[site]} detected today`
  }
  $('countingOption').hidden = !state.sites.length
  $('counting').checked = !state.settings.paused
  $('reduceMotion').checked = state.settings.reduceMotion
  $('returnToday').firstChild.textContent = state.sites.length ? 'Back to Today ' : 'Continue without access '
  for (const field of ['size', 'opacity', 'corner']) $(field).value = state.settings.badge[field]
  landscape($('previewSky'), 1)
  previewBadge()
}
function previewBadge() {
  const pill = $('previewPill')
  pill.dataset.corner = $('corner').value
  pill.style.fontSize = $('sizeValue').value = $('size').value + 'px'
  pill.style.opacity = $('opacity').value / 100
  $('opacityValue').value = $('opacity').value + '%'
  pill.querySelector('b').textContent = total(today())
}

for (const site of sites) {
  $(site).onchange = async () => {
    const input = $(site)
    input.disabled = true
    const permission = { origins: origins(site) }
    try {
      if (input.checked) {
        if (!await api.permissions.request(permission)) notify('Access declined. This site stays off.')
      } else {
        await api.permissions.remove(permission)
      }
    } catch { notify('Couldn’t change site access. Check your browser’s extension settings.') }
    await update('sync')
    input.disabled = false
  }
}
$('counting').onchange = () => update('settings', { patch: { paused: !$('counting').checked } })
$('reduceMotion').onchange = () => update('settings', { patch: { reduceMotion: $('reduceMotion').checked } })
for (const field of ['size', 'opacity', 'corner']) {
  $(field).oninput = previewBadge
  $(field).onchange = () => {
    const badge = { size: $('size').valueAsNumber, opacity: $('opacity').valueAsNumber, corner: $('corner').value }
    update('settings', { patch: { badge } })
  }
}
$('export').onclick = async () => {
  try {
    const { csv } = await request('export')
    const link = document.createElement('a')
    link.download = `pause-${state.day}.csv`
    link.href = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }))
    link.click()
    setTimeout(() => URL.revokeObjectURL(link.href), 1000)
  } catch { notify('Couldn’t export your history.') }
}
$('confirmErase').onclick = async () => {
  $('erase').close()
  if (await update('erase')) {
    navigate('today')
    notify('Data erased and site access removed')
  }
}

// Offline example uses the real dwell rule and no storage or permission calls.
let sampleTimer, sampleDwell, sampleIndex, sampleCount
function exampleClip(index) {
  clearInterval(sampleTimer)
  sampleIndex = index
  landscape($('clipSky'), index)
  function tick() {
    if (sampleDwell.sample(index, performance.now())) sampleCount++
    const pending = sampleDwell.pending
    $('exampleCount').textContent = sampleCount + (pending ? '  +1…' : '')
    $('exampleNote').textContent = pending ? 'One second to count…' : 'This clip is already counted.'
    if (!pending) clearInterval(sampleTimer)
  }
  sampleTimer = setInterval(tick, 100)
  tick()
}
$('example').onclose = () => clearInterval(sampleTimer)
$('nextClip').onclick = () => exampleClip(sampleIndex + 1)
$('replay').onclick = () => exampleClip(sampleIndex)

function recap(index) {
  const rows = Object.values(state.days)
  const sum = key => rows.reduce((n, row) => n + row[key], 0)
  const count = sum('instagram') + sum('youtube') + sum('correction')
  const longest = Math.max(...rows.map(row => row.longest))
  const peak = Math.max(...rows.map(total))
  const days = weekEnding(state.day).filter(date => state.days[date] && total(state.days[date]) === peak)
  const cards = [
    ['This week', count, count === 1 ? 'visit' : 'visits', `Across ${rows.length} of 7 days, including partial days.`],
    ['Busiest day', peak, peak === 1 ? 'visit' : 'visits', days.map(d => dateLabel(d)).join(', ')],
    ['Estimated viewing', duration(sum('seconds')), 'in total', `Longest session · ${duration(longest)}`],
    ['Reels & Shorts', sum('instagram') + sum('youtube'), 'detected', `Instagram Reels · ${sum('instagram')}\nYouTube Shorts · ${sum('youtube')}`]
  ]
  const [title, value, unit, note] = cards[index]
  $('recapDates').textContent = $('range').textContent
  $('recapStep').textContent = `Weekly recap · ${index + 1} of ${cards.length}`
  $('recapText').replaceChildren(element('h2', title), element('strong', value), element('h2', unit), element('p', note))
  $('recapText').querySelector('strong').style.fontSize = String(value).length > 6 ? '44px' : ''
  $('recapScene').style.setProperty('--paper', ['#ffbd83', '#bfaeff', '#82dfc8', '#ff998d'][index])
  $('recapSun').setAttribute('transform', `translate(${[256, 152, 288, 208][index]} 99)`)
  $('previous').disabled = index === 0
  $('previous').onclick = () => recap(index - 1)
  const end = index === cards.length - 1
  $('nextCard').textContent = end ? 'Done' : 'Next'
  if (!end) $('nextCard').append(svg('Arrow'))
  $('nextCard').onclick = () => end ? $('recap').close() : recap(index + 1)
}

for (const button of all('[data-page]')) button.onclick = () => navigate(button.dataset.page)
for (const button of all('[data-close]')) button.onclick = () => button.closest('dialog').close()
for (const button of all('[data-open]')) button.onclick = () => {
  const id = button.dataset.open
  $(id).showModal()
  if (id === 'recap') recap(0)
  if (id === 'example') {
    sampleDwell = new Dwell()
    sampleCount = 0
    exampleClip(0)
  }
}
$('adjust').onclick = () => $('adjustment').showModal()
for (const button of all('[data-adjust]')) button.onclick = () => {
  const value = button.dataset.adjust
  update('adjust', { day: state.day, delta: value === 'undo' ? value : Number(value) })
}

await update('sync')
api.storage.onChanged.addListener((changes, area) => {
  if (area === 'local' && state && changes[state.day] && current !== 'settings') update()
})
setInterval(() => {
  if (state?.day !== localDay()) update()
}, 1000)
