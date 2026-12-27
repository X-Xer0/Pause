// Run explicitly with Playwright's full Chromium browser. No requests reach live sites.
const { test } = require('node:test')
const assert = require('node:assert/strict')
const { cpSync, mkdtempSync, readFileSync, rmSync, writeFileSync } = require('node:fs')
const { tmpdir } = require('node:os')
const { join, resolve } = require('node:path')
const { setTimeout: delay } = require('node:timers/promises')
const { chromium } = require('playwright-core')
const extension = resolve(__dirname, '../../chrome')

async function until(read, expected) {
  for (let i = 0; i < 40; i++) {
    if (await read() === expected) return
    await delay(150)
  }
  assert.equal(await read(), expected)
}

async function launch(t, directory) {
  const context = await chromium.launchPersistentContext('', {
    channel: 'chromium', headless: true,
    viewport: { width: 392, height: 596 },
    args: ['--disable-extensions-except=' + directory, '--load-extension=' + directory]
  })
  const errors = []
  context.on('weberror', error => errors.push(error.error().message))
  t.after(async () => {
    await context.close()
    assert.deepEqual(errors, [])
  })
  const worker = context.serviceWorkers()[0] || await context.waitForEvent('serviceworker')
  const popup = context.pages()[0]
  await popup.goto(worker.url().replace('background.js', 'popup.html'))
  await popup.waitForSelector('#todaySources .source')
  await popup.evaluate(() => document.fonts.ready)
  return { context, worker, popup }
}

test('shipped extension starts offline, keeps examples separate, saves and erases local data', async t => {
  const { worker, popup } = await launch(t, extension)
  const snapshot = () => popup.evaluate(() => chrome.runtime.sendMessage({ type: 'read' }))
  assert.deepEqual((await snapshot()).sites, [])
  assert.deepEqual(await worker.evaluate(() => chrome.scripting.getRegisteredContentScripts()), [])
  assert.equal(await popup.locator('#count').innerText(), '0')
  await popup.click('#setup [data-open="example"]')
  await popup.waitForFunction(() => document.querySelector('#exampleCount').textContent === '1')
  await popup.click('#replay')
  assert.equal(await popup.locator('#exampleCount').innerText(), '1')
  await popup.click('#nextClip')
  await popup.waitForFunction(() => document.querySelector('#exampleCount').textContent === '2')
  await popup.click('#example [data-close]')
  assert.deepEqual((await snapshot()).days, {})

  await popup.click('#adjust')
  await popup.click('[data-adjust="1"]')
  await popup.click('[data-adjust="1"]')
  await popup.click('#adjustment [data-adjust=undo]')
  await popup.click('#adjustment .primary')
  await popup.waitForFunction(() => document.querySelector('#count').textContent === '1')
  await popup.click('nav [data-page=limits]')
  await popup.check('#remind')
  await popup.click('[data-step="-1"]')
  await popup.check('#quiet')
  await popup.fill('#start', '07:00')
  assert.equal(await popup.isDisabled('#saveLimits'), true)
  await popup.fill('#start', '21:00')
  await popup.click('#saveLimits')
  await popup.waitForSelector('#today:visible')
  assert.equal(await popup.locator('#remaining').innerText(), '18 of 19 left')

  await popup.click('nav [data-page=week]')
  assert.equal(await popup.locator('#bars button').count(), 7)
  await popup.click('#bars button:first-child')
  assert.match(await popup.locator('#dayDetails').innerText(), /No data/)
  await popup.click('#playRecap')
  assert.equal(await popup.locator('#recapText strong').innerText(), '1')
  for (let n = 0; n < 4; n++) await popup.click('#nextCard')
  await popup.click('nav [data-page=settings]')
  await popup.selectOption('#corner', 'bottom-left')
  await popup.check('#reduceMotion')
  await popup.reload()
  await popup.waitForSelector('#todaySources .source')
  const { day, days, settings } = await snapshot()
  assert.deepEqual(days[day], { instagram: 0, youtube: 0, correction: 1, previous: null, seconds: 0, longest: 0 })
  assert.equal(settings.limits.start, '21:00')
  assert.equal(settings.badge.corner, 'bottom-left')
  assert.equal(settings.reduceMotion, true)
  await popup.click('nav [data-page=settings]')
  const download = popup.waitForEvent('download')
  await popup.click('#export')
  const file = await download
  assert.equal(file.suggestedFilename(), 'pause-' + day + '.csv')
  assert.ok(readFileSync(await file.path(), 'utf8').includes(day + ',1,0,0,1,0,0'))
  await popup.click('[data-open=erase]')
  await popup.click('#confirmErase')
  await popup.waitForSelector('#today:visible')
  assert.deepEqual(await worker.evaluate(() => chrome.storage.local.get(null)), {})
})

const player = `<!doctype html><main><article>
  <video muted autoplay style="width:300px;height:520px"></video>
  <button aria-label="Comment">Comment</button><button aria-label="Like">Like</button>
  <span hidden>Sponsored</span>
  <video muted autoplay style="position:absolute;top:200vh;width:300px;height:520px"></video>
  </article></main>
  <script>
    const canvas = document.createElement('canvas')
    const stream = canvas.captureStream(15)
    for (const video of document.querySelectorAll('video')) video.srcObject = stream
    setInterval(() => canvas.getContext('2d').fillRect(0,0,24,24), 60)
  </script>`

test('isolated viewers handle SPA navigation, ads, replays, tab changes, pause and both sources', async t => {
  // Headless Chrome cannot accept the native optional-host dialog. Only the
  // temporary fixture promotes those exact origins to pre-granted hosts.
  const directory = mkdtempSync(join(tmpdir(), 'pause-chromium-'))
  cpSync(extension, directory, { recursive: true })
  const path = join(directory, 'manifest.json')
  const manifest = JSON.parse(readFileSync(path, 'utf8'))
  manifest.host_permissions = manifest.optional_host_permissions
  delete manifest.optional_host_permissions
  writeFileSync(path, JSON.stringify(manifest))
  const { context, worker, popup } = await launch(t, directory)
  t.after(() => rmSync(directory, { force: true, recursive: true }))
  const scripts = () => worker.evaluate(() => chrome.scripting.getRegisteredContentScripts())
  assert.equal((await scripts()).length, 2)
  const tab = await context.newPage()
  await tab.route('**/*', route => route.fulfill({ contentType: 'text/html', body: player }))
  await tab.setViewportSize({ width: 800, height: 680 })
  const go = path => tab.evaluate(path => history.pushState({}, '', path), path)
  const row = () => popup.evaluate(async () => {
    const { days, day } = await chrome.runtime.sendMessage({ type: 'read' })
    return days[day] || { instagram: 0, youtube: 0 }
  })
  const waitFor = (site, n) => until(async () => (await row())[site], n)
  await tab.goto('https://www.youtube.com/watch?v=ignore')
  await tab.waitForFunction(() => document.querySelector('video').readyState >= 2)
  await tab.waitForTimeout(1200)
  assert.equal((await row()).youtube, 0)
  await go('/shorts/quick')
  await tab.waitForTimeout(350)
  await go('/shorts/first')
  await waitFor('youtube', 1)
  await go('/shorts/first?t=0')
  await tab.waitForTimeout(1250)
  assert.equal((await row()).youtube, 1)
  await go('/shorts/second')
  await tab.waitForTimeout(350)
  await tab.evaluate(() => { document.querySelector('span').hidden = false })
  await tab.waitForTimeout(1200)
  assert.equal((await row()).youtube, 1)
  await tab.evaluate(() => { document.querySelector('span').hidden = true })
  await tab.waitForTimeout(400)
  assert.equal((await row()).youtube, 1)
  await waitFor('youtube', 2)
  await go('/shorts/first')
  await waitFor('youtube', 3)

  await tab.evaluate(() => { document.querySelector('button').hidden = true })
  await go('/shorts/missing-control')
  await tab.waitForTimeout(1250)
  assert.equal((await row()).youtube, 3)
  await popup.bringToFront()
  await tab.evaluate(() => { document.querySelector('button').hidden = false })
  await go('/shorts/unfocused')
  await tab.waitForTimeout(1200)
  assert.equal((await row()).youtube, 3)
  await popup.click('nav [data-page=settings]')
  await popup.uncheck('#counting')
  await until(async () => (await scripts()).length, 0)
  await tab.bringToFront()
  await tab.waitForTimeout(1300)
  assert.equal((await row()).youtube, 3)
  await popup.bringToFront()
  await popup.check('#counting')
  await until(async () => (await scripts()).length, 2)
  await tab.bringToFront()
  await waitFor('youtube', 4)
  await tab.goto('https://www.instagram.com/reel/only-in-memory/')
  await waitFor('instagram', 1)
  const today = await row()
  assert.equal(today.youtube, 4)
  assert.ok(today.seconds >= 4 && today.longest >= 1)
  const stored = await worker.evaluate(() => chrome.storage.local.get(null))
  assert.doesNotMatch(JSON.stringify(stored), /shorts\/|reel\/|only-in-memory|unfocused|https:/)
})
