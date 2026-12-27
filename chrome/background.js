// Firefox's event page loads core.js from the manifest before this script.
if (typeof importScripts === 'function') importScripts('core.js')
const { api, sites, origins, source, clip, localDay, weekEnding, defaults, emptyDay, total, adjust, csv } = Pause
const files = ['core.js', 'viewer.js']
const storage = api.storage.local
const settings = async () => (await storage.get('settings')).settings ?? defaults
const record = async day => (await storage.get(day))[day] ?? emptyDay

// Use the browser's grants as the source switches. Pausing preserves the
// grants but removes the scripts. No content scripts run on a fresh install.
async function grantedSites() {
  const { origins: granted = [] } = await api.permissions.getAll()
  return sites.filter(site => origins(site).every(pattern => granted.includes(pattern)))
}

async function reconcile(refresh = false) {
  const active = (await settings()).paused ? [] : await grantedSites()
  const registered = await api.scripting.getRegisteredContentScripts()
  const ids = registered.map(script => script.id).filter(id => !active.includes(id))
  if (ids.length) {
    await api.scripting.unregisterContentScripts({ ids })
    // Unregistering doesn't stop existing documents. After revocation their
    // URLs may be unavailable, so address the scripts by tab ID alone.
    const tabs = await api.tabs.query({})
    await Promise.allSettled(tabs.map(tab => api.tabs.sendMessage(tab.id, { type: 'stop', ids })))
  }

  for (const id of active) {
    const exists = registered.some(script => script.id === id)
    if (!exists) {
      await api.scripting.registerContentScripts([{ id, matches: origins(id), js: files }])
    }
    if (!exists || refresh) {
      const tabs = await api.tabs.query({ url: origins(id) })
      await Promise.allSettled(tabs.filter(tab => !tab.incognito && !tab.discarded)
        .map(tab => api.scripting.executeScript({ target: { tabId: tab.id }, files })))
    }
  }
}

async function popup(message) {
  const day = localDay()
  switch (message.type) {
    case 'sync':
      await reconcile()
      break
    case 'settings': {
      const current = await settings()
      await storage.set({ settings: { ...current, ...message.patch } })
      if ('paused' in message.patch) await reconcile()
      break
    }
    case 'adjust': {
      if (message.day !== day || ![1, -1, 'undo'].includes(message.delta)) break
      const before = await record(day)
      const after = adjust(before, message.delta)
      if (after !== before) await storage.set({ [day]: after })
      break
    }
    case 'export': {
      const { settings: _, ...days } = await storage.get(null)
      return { csv: csv(days) }
    }
    case 'erase': {
      await storage.clear()
      const { origins = [] } = await api.permissions.getAll()
      if (origins.length) await api.permissions.remove({ origins })
      await reconcile()
      break
    }
    case 'read': break
    default: throw new Error('Unknown action')
  }
  const days = await storage.get(weekEnding(day))
  return { day, days, sites: await grantedSites(), settings: await settings() }
}

// Only aggregate increments leave a viewer. Do not trust a site, day or
// visit total supplied by a tab. Recheck the active tab at settlement.
async function viewer(message, sender) {
  const site = source(sender.url)
  if (!site || sender.frameId !== 0 || !sender.tab || sender.tab.incognito ||
      message.type !== 'sample') return { stop: true }
  const prefs = await settings()
  if (prefs.paused || !await api.permissions.contains({ origins: origins(site) })) {
    return { stop: true }
  }
  const day = localDay()
  const today = await record(day)
  if (message.day === day) {
    if (message.visit) {
      const tab = await api.tabs.get(sender.tab.id)
      if (!tab.active || source(tab.url) !== site || !clip(tab.url) ||
          !(await api.windows.get(tab.windowId)).focused) return { rejected: true }
    }
    const seconds = Number.isInteger(message.seconds) && message.seconds > 0 && message.seconds <= 10
      ? message.seconds : 0
    if (seconds || message.visit) {
      const next = { ...today, seconds: today.seconds + seconds }
      if (message.visit) next[site]++
      if (Number.isInteger(message.session)) {
        next.longest = Math.max(today.longest, Math.min(message.session, next.seconds))
      }
      await storage.set({ [day]: next })
      return { count: total(next), limits: prefs.limits, badge: prefs.badge }
    }
  }
  return { count: total(today), limits: prefs.limits, badge: prefs.badge }
}

// Serialize read-modify-write across simultaneous tabs and popup corrections.
let pending = storage.setAccessLevel?.({ accessLevel: 'TRUSTED_CONTEXTS' }) ?? Promise.resolve()
function enqueue(work) {
  const result = pending.then(work)
  pending = result.catch(() => {})
  return result
}

api.runtime.onInstalled.addListener(() => enqueue(() => reconcile(true)))
api.runtime.onStartup.addListener(() => enqueue(() => reconcile()))
api.permissions.onAdded.addListener(() => enqueue(() => reconcile()))
api.permissions.onRemoved.addListener(() => enqueue(() => reconcile()))
api.runtime.onMessage.addListener((message, sender, reply) => {
  const trusted = sender.url === api.runtime.getURL('popup.html')
  enqueue(() => trusted ? popup(message) : viewer(message, sender))
    .then(reply, () => reply({ error: true }))
  return true
})
