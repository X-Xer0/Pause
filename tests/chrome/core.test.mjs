import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import '../../chrome/core.js'

const { source, origins, sites, clip, localDay, weekEnding, total, emptyDay, defaults, Dwell, adjust, csv, reminder } = globalThis.Pause

test('manual install needs no websites, no private windows or broad access', () => {
  const manifest = JSON.parse(readFileSync(new URL('../../chrome/manifest.json', import.meta.url)))
  assert.equal(manifest.manifest_version, 3)
  assert.equal(manifest.incognito, 'not_allowed')
  assert.deepEqual(manifest.permissions, ['storage', 'scripting'])
  assert.equal(manifest.host_permissions, undefined)
  assert.equal(manifest.content_scripts, undefined)
  assert.deepEqual(manifest.optional_host_permissions.sort(), sites.flatMap(origins).sort())
  assert.equal(defaults.limits.remind, false)
})

test('accepts direct HTTPS routes and ignores query parameters', () => {
  for (const site of sites) {
    for (const origin of origins(site)) {
      const url = origin.replace('*', site === 'youtube' ? 'shorts/abc_12-' : 'reels/abc_12-')
      assert.equal(source(url), site)
      assert.equal(clip(url + '/?ref=foo#t=1'), 'abc_12-')
    }
  }
  assert.equal(clip('https://instagram.com/reel/Def3/'), 'Def3')
})

test('rejects unrelated hosts, credentials, deceptive paths, previews and feeds', () => {
  for (const url of [
    'http://youtube.com/shorts/abc', 'https://www.youtube.com:8080/shorts/abc',
    'https://www.youtube.com.other.test/shorts/abc', 'https://other.test@youtube.com/shorts/abc',
    'https://music.youtube.com/shorts/abc', 'https://youtu.be/abc', 'https://youtube.com/watch?v=shorts/abc',
    'https://instagram.com/reels/', 'https://instagram.com/p/abc',
    'https://instagram.com/stories/abc', 'https://instagram.com/reel/abc/comments/',
    'https://instagram.com/reel/ab%2Fcd', 'https://youtube.com/shorts/ab',
    'https://instagram.com/shorts/abc', 'https://youtube.com/reels/abc', 'invalid'
  ]) assert.equal(clip(url), null, url)
})

test('one full second, no replay, a revisit after another settled clip counts', () => {
  const d = new Dwell()
  assert.equal(d.sample('a', 0), false)
  assert.equal(d.pending, true)
  d.sample('a', 500)
  assert.equal(d.sample('a', 999), false)
  assert.equal(d.sample('a', 1000), true)
  assert.equal(d.pending, false)
  assert.equal(d.sample('a', 3000), false)
  d.sample('b', 3050)
  d.sample('b', 3700)
  assert.equal(d.sample('b', 4050), true)
  d.sample('a', 4300)
  d.sample('a', 4800)
  assert.equal(d.sample('a', 5300), true)
})

test('quick changes, ads, focus loss and suspended timers reset the pending second', () => {
  const d = new Dwell()
  for (const [key, time] of [
    ['a', 0], ['a', 600], ['b', 850], [null, 1300], ['b', 1750], ['b', 2000],
    ['b', 5000], ['b', 5500], ['b', 5999]
  ]) assert.equal(d.sample(key, time), false)
  assert.equal(d.sample('b', 6000), true)
  d.sample(null, 6100)
  d.sample('b', 6300)
  assert.equal(d.pending, false)
  d.sample('b', 6800)
  assert.equal(d.sample('b', 7300), false)
})

test('undo restores the prior correction and keeps later detections', () => {
  const row = { ...emptyDay, instagram: 2, youtube: 3 }
  const corrected = adjust(row, -1)
  assert.equal(total(corrected), 4)
  const undone = adjust({ ...corrected, youtube: 4 }, 'undo')
  assert.equal(total(undone), 6)
  assert.equal(undone.previous, null)
  assert.equal(total(adjust(row, -10)), 0)
  assert.equal(total(adjust(emptyDay, -1)), 0)
  assert.equal(total(adjust(emptyDay, 1)), 1)
})

test('local calendar week crosses month, leap day, year and DST boundaries', () => {
  assert.equal(localDay(new Date(2026, 0, 1, 0, 1)), '2026-01-01')
  assert.equal(weekEnding('2026-01-01')[0], '2025-12-26')
  assert.equal(weekEnding('2024-03-06')[0], '2024-02-29')
  assert.deepEqual(weekEnding('2026-03-11'), ['2026-03-05', '2026-03-06', '2026-03-07', '2026-03-08',
    '2026-03-09', '2026-03-10', '2026-03-11'])
})

test('count only, goal zero, early warning, session reminders and overnight quiet hours', () => {
  const note = (overrides, count, seconds, hour) =>
    reminder({ ...defaults.limits, ...overrides }, count, seconds, new Date(2026, 0, 1, hour))
  assert.equal(note({}, 500, 500, 10), '')
  assert.equal(note({ remind: true, goal: 0 }, 0, 0, 10), 'Daily goal reached')
  assert.equal(note({ remind: true }, 19, 0, 10), '1 left')
  assert.equal(note({ remind: true }, 20, 0, 10), 'Daily goal reached')
  assert.equal(note({ breakMinutes: 5 }, 1, 299, 10), '')
  assert.equal(note({ breakMinutes: 5 }, 1, 300, 10), 'Take a break')
  assert.equal(note({ quiet: true }, 1, 0, 22), 'Quiet hours')
  assert.equal(note({ quiet: true }, 1, 0, 6), 'Quiet hours')
  assert.equal(note({ quiet: true }, 1, 0, 7), '')
  assert.equal(note({ quiet: true, start: '06:00' }, 1, 0, 6), 'Quiet hours')
  assert.equal(note({ quiet: true, start: '07:00' }, 1, 0, 7), '')
})

test('CSV is ordered and contains adjusted totals and aggregate fields only', () => {
  const data = { '2026-01-03': { ...emptyDay, instagram: 2, correction: -1, seconds: 18, longest: 9 },
    '2026-01-01': { ...emptyDay, youtube: 3, extra: 'ignore' } }
  assert.deepEqual(csv(data).split('\r\n').slice(1), [
    '2026-01-01,3,0,3,0,0,0', '2026-01-03,1,2,0,-1,18,9', ''
  ])
})
