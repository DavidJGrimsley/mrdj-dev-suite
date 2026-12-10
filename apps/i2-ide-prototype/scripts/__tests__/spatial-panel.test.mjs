import test from 'node:test'
import assert from 'node:assert/strict'
import http from 'node:http'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath, pathToFileURL } from 'node:url'

const testDir = path.dirname(fileURLToPath(import.meta.url))
const appRoot = path.resolve(testDir, '..', '..')
const workspaceRoot = path.resolve(appRoot, '../../..')
const spatialBuild = path.join(appRoot, 'dist-spatial-panel')

const {
  CHAT_MESSAGE_MAX_COUNT,
  CHAT_TEXT_MAX_CHARS,
  MEET_INFIE_STEP_IDS,
  parseHostInput,
  parseHostReveal,
  parseHostSnapshot,
  parsePanelMessage,
} = await import('../../src/spatial/contracts.ts')

function createStaticServer(distDir) {
  const types = {
    '.html': 'text/html',
    '.js': 'application/javascript',
    '.css': 'text/css',
    '.json': 'application/json',
    '.svg': 'image/svg+xml',
    '.png': 'image/png',
    '.woff2': 'font/woff2',
    '.ttf': 'font/ttf',
  }
  return http.createServer((req, res) => {
    const url = new URL(req.url, 'http://127.0.0.1')
    let sub = decodeURIComponent(url.pathname)
    if (sub === '/' || sub.endsWith('/')) sub += 'index.html'
    const filePath = path.join(distDir, sub)
    if (filePath.startsWith(distDir) && fs.existsSync(filePath) && fs.statSync(filePath).isFile()) {
      res.writeHead(200, { 'Content-Type': types[path.extname(filePath).toLowerCase()] || 'application/octet-stream' })
      fs.createReadStream(filePath).pipe(res)
    } else {
      res.writeHead(404)
      res.end('Not found')
    }
  })
}

/**
 * Installs a stateful mock of the native host mirroring HostSession, MeetInfieState,
 * and BoundedChatState in SpatialHostLogic.kt:
 * - 5 steps: ['intro', 'teach', 'targeting', 'chat', 'enter-home'] (no 'windows').
 * - replay starts false on every sign-in (never conflated with stored status), and
 *   becomes true only on explicit onboarding.replay from Home.
 * - onboarding.skip is accepted only when replay === true.
 * - onboarding.back is accepted only on 'teach' and 'targeting', popping the undone line.
 * - Host owns chronological assistant + user messages seamlessly across tutorial -> Home.
 */
function installMockHost({
  status = 'completed',
  level = status === 'completed' ? 1 : 0,
  reducedMotion = false,
  stage = 'ready',
  mode = 'meet-infie',
  replay = false,
  revealDelayMs = 60,
} = {}) {
  const steps = ['intro', 'teach', 'targeting', 'chat', 'enter-home']
  const backAllowed = new Set(['teach', 'targeting'])
  const chatSteps = new Set(['chat', 'enter-home'])
  const gateFor = { targeting: 'target' }
  const copy = {
    intro: "Hey it's nice to see you again, Null.",
    teach: "I'm going to teach you how to use this VR experience and build projects in a whole new way.",
    targeting: 'Point at the glowing button and select it. When using hand tracking, a tap will also work.',
    chat: 'Here you can talk with me about whatever you want, or use our conversation in a project.',
    firstLevel: "There's your first level. I hope you enjoyed this tutorial, and if you didn't, I don't really care. I got paid either way. Toodles for now.",
    repeatClosing: "I hope you enjoyed this tutorial, and if you didn't, I don't really care. I got paid either way. Toodles for now.",
    homeArrived: "And now we're Home",
    homePrompt: 'Ask me anything, or open a project to get started.',
  }
  const messages = []
  let nextId = 1
  let failNext = false
  const host = {
    mode,
    stepId: 'intro',
    status,
    level,
    replay,
    reducedMotion,
    gates: { target: false, chat: false },
  }
  const session = { stage, rejected: false }
  const context = { depth: 'home' }
  const transition = { active: false, from: 'home', to: 'home', calm: false }
  const stepLine = (stepId) => {
    if (stepId === 'enter-home') return host.status === 'completed' ? copy.repeatClosing : copy.firstLevel
    return copy[stepId] || copy.intro
  }
  const appendMsg = (role, text, tag = null) => {
    messages.push({ id: nextId++, role, text, tag })
  }
  const startTutorialStream = () => {
    messages.length = 0
    appendMsg('assistant', copy.intro, 'step:intro')
  }
  if (stage === 'ready') {
    if (mode === 'meet-infie') startTutorialStream()
    else appendMsg('assistant', copy.homePrompt, 'home:prompt')
  }
  const clearGates = () => { host.gates = { target: false, chat: false } }
  const goHome = () => { host.mode = 'home'; host.replay = false; host.stepId = 'intro'; clearGates() }
  const snapshot = () => JSON.stringify({
    version: 1,
    type: 'state.snapshot',
    context: { ...context },
    transition: { ...transition },
    session: { ...session },
    experience: { ...host, gates: { ...host.gates } },
    messages: messages.map(({ id, role, text }) => ({ id, role, text })),
  })
  const publish = () => { const snap = snapshot(); queueMicrotask(() => window.i2Host.onmessage?.({ data: snap })) }
  window.__posted = []
  window.__entrances = []
  window.__host = host
  window.__session = session
  window.__setFailNextPost = (v) => { failNext = v }
  window.__publish = publish
  window.__pressA = () => {
    if (session.stage !== 'ready' || host.mode !== 'meet-infie') return false
    window.i2Host.onmessage?.({ data: JSON.stringify({ version: 1, type: 'input.continue' }) })
    return true
  }
  window.i2Host = {
    onmessage: null,
    postMessage(raw) {
      window.__posted.push(raw)
      if (failNext) {
        failNext = false
        throw new Error('bridge disconnected')
      }
      const cmd = JSON.parse(raw)
      const lesson = host.mode === 'meet-infie'
      const index = steps.indexOf(host.stepId)
      const open = ['panel.ready', 'layout.recenter', 'auth.signIn', 'prefs.reducedMotion']
      if (session.stage !== 'ready' && !open.includes(cmd.type)) {
        publish()
        return
      }
      switch (cmd.type) {
        case 'auth.signIn':
          if (session.stage === 'sign-in') {
            const ok = cmd.email.trim().toLowerCase() === 'dev@i2.app' && cmd.password === 'password'
            session.rejected = !ok
            if (ok) {
              startTutorialStream()
              window.__entrances.push('tutorial')
              session.stage = 'entrance'
              setTimeout(() => { session.stage = 'ready'; publish() }, revealDelayMs)
            }
          }
          break
        case 'chat.submit':
          if (!lesson || chatSteps.has(host.stepId)) {
            appendMsg('user', cmd.text)
            if (lesson) host.gates.chat = true
          }
          break
        case 'onboarding.next': {
          const gate = gateFor[host.stepId]
          if (lesson && (!gate || host.gates[gate]) && index < steps.length - 1) {
            host.stepId = steps[index + 1]
            const tag = `step:${host.stepId}`
            if (messages.at(-1)?.tag !== tag) appendMsg('assistant', stepLine(host.stepId), tag)
          }
          break
        }
        case 'onboarding.back':
          if (lesson && backAllowed.has(host.stepId) && index > 0) {
            const leavingTag = `step:${host.stepId}`
            host.stepId = steps[index - 1]
            if (messages.at(-1)?.tag === leavingTag) messages.pop()
          }
          break
        case 'onboarding.target':
          if (lesson && host.stepId === 'targeting') host.gates.target = true
          break
        case 'onboarding.complete':
          if (lesson && host.stepId === 'enter-home') {
            if (host.status !== 'completed') { host.status = 'completed'; host.level = 1 }
            goHome()
            appendMsg('assistant', copy.homeArrived, 'home:arrived')
            appendMsg('assistant', copy.homePrompt, 'home:prompt')
          }
          break
        case 'onboarding.skip':
          if (lesson && host.replay) {
            goHome()
            if (messages.at(-1)?.text !== copy.homePrompt) {
              appendMsg('assistant', copy.homePrompt, 'home:prompt')
            }
          }
          break
        case 'onboarding.replay':
          if (!lesson) {
            host.mode = 'meet-infie'; host.replay = true; host.stepId = 'intro'; clearGates()
            startTutorialStream()
            window.__entrances.push('replay')
            session.stage = 'entrance'
            setTimeout(() => { session.stage = 'ready'; publish() }, revealDelayMs)
          }
          break
        case 'prefs.reducedMotion':
          host.reducedMotion = cmd.value === 'reduce'
          break
      }
      publish()
    },
  }
}

/**
 * Node-side authoritative mock of SpatialHostActivity bridging multiple Playwright pages
 * (`messages` and `controls`) over the exact same WebMessage protocol as Quest:
 * - Broadcasts `state.snapshot` to all connected surfaces.
 * - Relays `onboarding.revealed` from `messages` to `controls` as `state.reveal`.
 * - Debounces physical controller A (`input.continue`) and controls-bar Continue taps
 *   (`onboarding.continue` -> `input.continue` with `source: "tap"`) through one shared 300ms gate.
 */
function createSharedMockHost({
  status = 'completed',
  level = status === 'completed' ? 1 : 0,
  reducedMotion = false,
  stage = 'ready',
  mode = 'meet-infie',
  replay = false,
  revealDelayMs = 60,
} = {}) {
  const steps = ['intro', 'teach', 'targeting', 'chat', 'enter-home']
  const backAllowed = new Set(['teach', 'targeting'])
  const chatSteps = new Set(['chat', 'enter-home'])
  const gateFor = { targeting: 'target' }
  const copy = {
    intro: "Hey it's nice to see you again, Null.",
    teach: "I'm going to teach you how to use this VR experience and build projects in a whole new way.",
    targeting: 'Point at the glowing button and select it. When using hand tracking, a tap will also work.',
    chat: 'Here you can talk with me about whatever you want, or use our conversation in a project.',
    firstLevel: "There's your first level. I hope you enjoyed this tutorial, and if you didn't, I don't really care. I got paid either way. Toodles for now.",
    repeatClosing: "I hope you enjoyed this tutorial, and if you didn't, I don't really care. I got paid either way. Toodles for now.",
    homeArrived: "And now we're Home",
    homePrompt: 'Ask me anything, or open a project to get started.',
  }
  const messages = []
  let nextId = 1
  let revealedMessageId = 0
  let lastContinueAt = Number.NEGATIVE_INFINITY
  const posted = []
  const pages = new Map()
  let inFlight = 0
  const track = async (work) => {
    inFlight += 1
    try {
      return await work()
    } finally {
      inFlight -= 1
    }
  }
  const host = {
    mode,
    stepId: 'intro',
    status,
    level,
    replay,
    reducedMotion,
    gates: { target: false, chat: false },
  }
  const session = { stage, rejected: false }
  const context = { depth: 'home' }
  const transition = { active: false, from: 'home', to: 'home', calm: false }
  const validProjectIds = new Set(['pet', 'nothotdog'])
  const stepLine = (stepId) => {
    if (stepId === 'enter-home') return host.status === 'completed' ? copy.repeatClosing : copy.firstLevel
    return copy[stepId] || copy.intro
  }
  const appendMsg = (role, text, tag = null) => {
    messages.push({ id: nextId++, role, text, tag })
  }
  const startTutorialStream = () => {
    revealedMessageId = 0
    messages.length = 0
    appendMsg('assistant', copy.intro, 'step:intro')
  }
  if (stage === 'ready') {
    if (mode === 'meet-infie') startTutorialStream()
    else appendMsg('assistant', copy.homePrompt, 'home:prompt')
  }
  const clearGates = () => { host.gates = { target: false, chat: false } }
  const goHome = () => { host.mode = 'home'; host.replay = false; host.stepId = 'intro'; clearGates() }
  const snapshotJson = () => JSON.stringify({
    version: 1,
    type: 'state.snapshot',
    context: { ...context },
    transition: { ...transition },
    session: { ...session },
    experience: { ...host, gates: { ...host.gates } },
    messages: messages.map(({ id, role, text }) => ({ id, role, text })),
  })
  const deliver = async (surface, raw) => {
    const page = pages.get(surface)
    if (!page || page.isClosed()) return
    await page.evaluate((payload) => {
      window.i2Host?.onmessage?.({ data: payload })
    }, raw).catch(() => {})
  }
  const publishAll = async () => {
    const snap = snapshotJson()
    await Promise.all([...pages.keys()].map((s) => deliver(s, snap)))
    if (revealedMessageId > 0) {
      await deliver('controls', JSON.stringify({ version: 1, type: 'state.reveal', messageId: revealedMessageId }))
    }
  }
  const forwardContinue = async (fromTap) => {
    if (session.stage !== 'ready' || host.mode !== 'meet-infie') return false
    const now = performance.now()
    if (now - lastContinueAt < 300) return false
    lastContinueAt = now
    const payload = fromTap
      ? JSON.stringify({ version: 1, type: 'input.continue', source: 'tap' })
      : JSON.stringify({ version: 1, type: 'input.continue' })
    await deliver('messages', payload)
    return true
  }
  const handleMessage = async (surface, raw) => {
    posted.push({ surface, raw })
    const cmd = JSON.parse(raw)
    const lesson = host.mode === 'meet-infie'
    const index = steps.indexOf(host.stepId)
    const open = ['panel.ready', 'layout.recenter', 'auth.signIn', 'prefs.reducedMotion']
    if (session.stage !== 'ready' && !open.includes(cmd.type)) {
      await publishAll()
      return
    }
    switch (cmd.type) {
      case 'panel.ready':
        await publishAll()
        return
      case 'auth.signIn':
        if (session.stage === 'sign-in') {
          const ok = cmd.email.trim().toLowerCase() === 'dev@i2.app' && cmd.password === 'password'
          session.rejected = !ok
          if (ok) {
            startTutorialStream()
            session.stage = 'entrance'
            setTimeout(() => { session.stage = 'ready'; void track(publishAll) }, revealDelayMs)
          }
        }
        break
      case 'chat.submit':
        if (!lesson || chatSteps.has(host.stepId)) {
          appendMsg('user', cmd.text)
          if (lesson) host.gates.chat = true
        }
        break
      case 'onboarding.continue':
        await forwardContinue(true)
        return
      case 'onboarding.revealed':
        if (surface === 'messages' && cmd.messageId !== revealedMessageId) {
          revealedMessageId = cmd.messageId
          await deliver('controls', JSON.stringify({ version: 1, type: 'state.reveal', messageId: revealedMessageId }))
        }
        return
      case 'onboarding.next': {
        const gate = gateFor[host.stepId]
        if (lesson && (!gate || host.gates[gate]) && index < steps.length - 1) {
          host.stepId = steps[index + 1]
          const tag = `step:${host.stepId}`
          if (messages.at(-1)?.tag !== tag) appendMsg('assistant', stepLine(host.stepId), tag)
        }
        break
      }
      case 'onboarding.back':
        if (lesson && backAllowed.has(host.stepId) && index > 0) {
          const leavingTag = `step:${host.stepId}`
          host.stepId = steps[index - 1]
          if (messages.at(-1)?.tag === leavingTag) messages.pop()
        }
        break
      case 'onboarding.target':
        if (lesson && host.stepId === 'targeting') host.gates.target = true
        break
      case 'onboarding.complete':
        if (lesson && host.stepId === 'enter-home') {
          if (host.status !== 'completed') { host.status = 'completed'; host.level = 1 }
          goHome()
          appendMsg('assistant', copy.homeArrived, 'home:arrived')
          appendMsg('assistant', copy.homePrompt, 'home:prompt')
        }
        break
      case 'onboarding.skip':
        if (lesson && host.replay) {
          goHome()
          if (messages.at(-1)?.text !== copy.homePrompt) {
            appendMsg('assistant', copy.homePrompt, 'home:prompt')
          }
        }
        break
      case 'onboarding.replay':
        if (!lesson && !transition.active && context.depth === 'home') {
          host.mode = 'meet-infie'; host.replay = true; host.stepId = 'intro'; clearGates()
          startTutorialStream()
          session.stage = 'entrance'
          setTimeout(() => { session.stage = 'ready'; void track(publishAll) }, revealDelayMs)
        }
        break
      case 'prefs.reducedMotion':
        host.reducedMotion = cmd.value === 'reduce'
        if (transition.active && host.reducedMotion) transition.calm = true
        break
      case 'depth.openProject':
        if (!lesson && validProjectIds.has(cmd.projectId) && !transition.active && context.depth === 'home') {
          transition.from = context.depth
          transition.to = 'project'
          transition.active = true
          transition.calm = host.reducedMotion
          context.depth = 'project'
          context.projectId = cmd.projectId
          setTimeout(() => {
            transition.active = false
            transition.from = 'project'
            transition.to = 'project'
            void track(publishAll)
          }, host.reducedMotion ? 80 : 140)
        }
        break
      case 'depth.home':
        if (!lesson && !transition.active && context.depth === 'project') {
          transition.from = 'project'
          transition.to = 'home'
          transition.active = true
          transition.calm = host.reducedMotion
          delete context.projectId
          context.depth = 'home'
          setTimeout(() => {
            transition.active = false
            transition.from = 'home'
            transition.to = 'home'
            void track(publishAll)
          }, host.reducedMotion ? 80 : 140)
        }
        break
    }
    await publishAll()
  }
  const attachPage = async (surface, page) => {
    pages.set(surface, page)
    await page.exposeFunction('__mockPost', (raw) => {
      inFlight += 1
      setTimeout(() => {
        void handleMessage(surface, raw).finally(() => { inFlight -= 1 })
      }, 0)
    })
    await page.addInitScript(() => {
      window.i2Host = {
        onmessage: null,
        postMessage(raw) {
          void window.__mockPost(raw)
        },
      }
    })
  }
  return {
    host,
    session,
    context,
    transition,
    posted,
    attachPage,
    /** Resolves once every queued command and delivery has reached the pages and painted. */
    settle: async () => {
      while (inFlight > 0) await new Promise((r) => setTimeout(r, 10))
      await Promise.all([...pages.values()].filter((page) => !page.isClosed()).map((page) =>
        page.evaluate(() => new Promise((r) => requestAnimationFrame(() => requestAnimationFrame(() => r())))).catch(() => {}),
      ))
    },
    pressA: () => track(() => forwardContinue(false)),
    signIn: () => handleMessage('main', JSON.stringify({ version: 1, type: 'auth.signIn', email: 'dev@i2.app', password: 'password' })),
  }
}

/**
 * Checks that every visible drawn element on .floating-surface uses opaque fills
 * (no translucent backgrounds/box-shadows on cut-out transparent space).
 */
/**
 * Motion/Calm lives in the Home bar's Settings tray (it is no longer a bar button).
 * Opens Settings when needed, then presses the Calm mode toggle with [press].
 */
/** True when the controls dock fits its viewport with no horizontal overflow. */
async function dockFits(page) {
  return page.evaluate(() => {
    const dock = document.querySelector('.controls-dock')
    if (!dock) return false
    const r = dock.getBoundingClientRect()
    return r.left >= -0.5 && r.right <= window.innerWidth + 0.5 && dock.scrollWidth <= dock.clientWidth + 1
  })
}

/**
 * Measures the Home dock as laid out and asserts: depth tiles on the left, Learn / Widgets /
 * Games hugging the fixed right cluster (one 18 px dock gap), no overlap or clipping inside the
 * dock, the Project tile's name shown in full, and >= 54 px tall hand-poke targets. Returns the
 * header-link and right-cluster x positions so callers can prove they never move between states.
 */
async function assertHomeDockLayout(page, label) {
  const m = await page.evaluate(() => {
    const rect = (el) => {
      const r = el.getBoundingClientRect()
      return { left: r.left, right: r.right, top: r.top, bottom: r.bottom, width: r.width, height: r.height }
    }
    const dock = document.querySelector('.controls-dock')
    const left = dock.querySelector('.controls-dock-left')
    const center = dock.querySelector('.controls-dock-center')
    const right = dock.querySelector('.controls-dock-right')
    const style = getComputedStyle(dock)
    const targets = [...dock.querySelectorAll('[data-depth-tile], .controls-dock-center button, .controls-dock-right button')]
    const labels = [...dock.querySelectorAll('.controls-depth-label, .controls-header-link span')]
    return {
      dock: rect(dock),
      padLeft: parseFloat(style.paddingLeft),
      padRight: parseFloat(style.paddingRight),
      left: rect(left),
      center: rect(center),
      right: rect(right),
      targets: targets.map((el) => ({ name: el.dataset.depthTile ?? el.dataset.headerAction, ...rect(el) })),
      clippedLabels: labels.filter((el) => el.scrollWidth > el.clientWidth + 0.5).map((el) => el.textContent),
      fixed: Object.fromEntries(
        [...dock.querySelectorAll('[data-header-action="learn"], [data-header-action="widgets"], [data-header-action="games"], [data-header-action="notifications"], [data-header-action="settings"]')]
          .map((el) => [el.dataset.headerAction, Math.round(el.getBoundingClientRect().left * 10) / 10]),
      ),
    }
  })
  const where = `${label}: ${JSON.stringify(m)}`
  assert.ok(m.left.left >= m.dock.left + m.padLeft - 0.5, `depth tiles start inside the dock (${where})`)
  assert.ok(m.left.right + 18 <= m.center.left + 0.5, `depth tiles keep >= 18 px clear of Learn (${where})`)
  assert.ok(Math.abs(m.right.left - m.center.right - 18) <= 0.5, `Learn/Widgets/Games hug the right cluster (${where})`)
  assert.ok(m.right.right <= m.dock.right - m.padRight + 0.5, `right cluster stays inside the dock (${where})`)
  for (const t of m.targets) {
    assert.ok(t.left >= m.dock.left - 0.5 && t.right <= m.dock.right + 0.5, `${t.name} is not clipped (${where})`)
    assert.ok(t.height >= 54, `${t.name} keeps a >= 54 px tall poke target (${where})`)
  }
  const sorted = [...m.targets].sort((a, b) => a.left - b.left)
  for (let i = 1; i < sorted.length; i += 1) {
    assert.ok(sorted[i].left >= sorted[i - 1].right - 0.5, `${sorted[i - 1].name} and ${sorted[i].name} overlap (${where})`)
  }
  assert.deepEqual(m.clippedLabels, [], `no truncated dock labels (${where})`)
  return m.fixed
}

/** The i² / Project / Session tiles as rendered: depth flag, visible text, and icon presence. */
async function depthTileState(page) {
  return page.locator('[data-depth-tile]').evaluateAll((tiles) =>
    tiles.map((tile) => ({
      id: tile.dataset.depthTile,
      active: tile.dataset.depthActive === 'true',
      text: tile.textContent.trim(),
      icon: tile.querySelector('svg.controls-depth-icon') !== null,
    })),
  )
}

async function setCalmViaSettings(page, calm, press = (locator) => locator.click()) {
  assert.equal(await page.locator('.controls-dock .controls-motion').count(), 0, 'Home bar must not show Motion')
  const tray = page.locator('.controls-tray[data-tray="settings"]')
  if ((await tray.count()) === 0) await press(page.getByRole('button', { name: 'Settings' }))
  await tray.waitFor({ state: 'visible' })
  await press(tray.getByRole('button', { name: calm ? 'Calm mode: Off' : 'Calm mode: On' }))
}

async function maskedAlphaOffenders(page) {
  return page.evaluate(() => {
    const alpha = (color) => {
      const m = color.match(/rgba?\(([^)]+)\)/)
      if (!m) return 1
      const parts = m[1].split(',').map((x) => x.trim())
      return parts.length === 4 ? Number(parts[3]) : 1
    }
    const root = document.querySelector('.floating-surface')
    const offenders = []
    const hasOpaqueBehind = (el) => {
      for (let node = el; node && node !== root.parentElement; node = node.parentElement) {
        if (alpha(getComputedStyle(node).backgroundColor) === 1) return true
      }
      return false
    }
    for (const el of root.querySelectorAll('*')) {
      const style = getComputedStyle(el)
      if (style.display === 'none' || style.visibility === 'hidden' || el.closest('.sr-only')) continue
      if (el.closest('[data-dissolving="true"]') || el.dataset.morphOut === 'true') continue
      const rect = el.getBoundingClientRect()
      if (rect.width === 0 || rect.height === 0) continue
      const name = typeof el.className === 'string' && el.className ? el.className : el.tagName
      if (style.opacity !== '1') offenders.push(`${name}: opacity ${style.opacity}`)
      if (style.boxShadow !== 'none') offenders.push(`${name}: box-shadow`)
      const bg = alpha(style.backgroundColor)
      if (bg !== 0 && bg !== 1) offenders.push(`${name}: background alpha ${bg}`)
      if (!hasOpaqueBehind(el) && style.borderTopStyle !== 'none' && parseFloat(style.borderTopWidth) > 0) {
        const border = alpha(style.borderTopColor)
        if (border !== 0 && border !== 1) offenders.push(`${name}: border alpha ${border} on a cut-out backdrop`)
      }
      const ownText = [...el.childNodes].some((n) => n.nodeType === 3 && n.textContent.trim())
      if (ownText && !hasOpaqueBehind(el)) offenders.push(`${name}: text without an opaque fill`)
    }
    const surfaceBg = getComputedStyle(document.body).backgroundColor
    if (alpha(surfaceBg) !== 0) offenders.push(`body background ${surfaceBg}`)
    if (alpha(getComputedStyle(root).backgroundColor) !== 0) offenders.push('surface background')
    const lesson = root.querySelector('.floating-lesson')
    if (lesson && alpha(getComputedStyle(lesson).backgroundColor) !== 0) offenders.push('an enclosing lesson card')
    return offenders
  })
}

const listen = (server) => new Promise((resolve) => server.listen(0, '127.0.0.1', () => resolve(server.address().port)))
const close = (server) => new Promise((resolve) => server.close(resolve))

test('spatial contracts enforce bounds, assistant+user roles, new teach step, and reject windows', () => {
  assert.deepEqual([...MEET_INFIE_STEP_IDS], ['intro', 'teach', 'targeting', 'chat', 'enter-home'])
  assert.deepEqual(parsePanelMessage(JSON.stringify({ version: 1, type: 'panel.ready' })), {
    version: 1,
    type: 'panel.ready',
  })
  assert.equal(parsePanelMessage(JSON.stringify({ version: 1, type: 'chat.submit', text: 'x'.repeat(CHAT_TEXT_MAX_CHARS + 1) })), null)
  const experience = {
    mode: 'home',
    stepId: 'teach',
    status: 'completed',
    level: 1,
    replay: false,
    reducedMotion: false,
    gates: { target: false, chat: false },
  }
  const session = { stage: 'ready', rejected: false }
  const transition = { active: false, from: 'home', to: 'home', calm: false }
  const parsed = parseHostSnapshot(JSON.stringify({
    version: 1,
    type: 'state.snapshot',
    context: { depth: 'home' },
    transition,
    session,
    experience,
    messages: [
      { id: 1, role: 'assistant', text: "Hey it's nice to see you again, Null." },
      { id: 2, role: 'user', text: 'Hello' },
    ],
  }))
  assert.equal(parsed?.messages.length, 2)
  assert.equal(parsed?.messages[0].role, 'assistant')
  assert.equal(parsed?.messages[1].role, 'user')

  const parsedProject = parseHostSnapshot(JSON.stringify({
    version: 1,
    type: 'state.snapshot',
    context: { depth: 'project', projectId: 'pet' },
    transition: { active: true, from: 'home', to: 'project', calm: false },
    session,
    experience,
    messages: [],
  }))
  assert.deepEqual(parsedProject?.context, { depth: 'project', projectId: 'pet' })
  assert.deepEqual(parsedProject?.transition, { active: true, from: 'home', to: 'project', calm: false })

  assert.deepEqual(parsePanelMessage(JSON.stringify({ version: 1, type: 'depth.openProject', projectId: 'pet' })), {
    version: 1,
    type: 'depth.openProject',
    projectId: 'pet',
  })
  assert.deepEqual(parsePanelMessage(JSON.stringify({ version: 1, type: 'depth.openProject', projectId: 'nothotdog' })), {
    version: 1,
    type: 'depth.openProject',
    projectId: 'nothotdog',
  })
  assert.equal(parsePanelMessage(JSON.stringify({ version: 1, type: 'depth.openProject', projectId: 'other' })), null)
  assert.deepEqual(parsePanelMessage(JSON.stringify({ version: 1, type: 'depth.home' })), { version: 1, type: 'depth.home' })

  const base = { version: 1, type: 'state.snapshot', context: { depth: 'home' }, transition, session, experience, messages: [] }
  for (const bad of [
    { version: 1, type: 'state.snapshot', context: { depth: 'home' }, messages: [] },
    { version: 1, type: 'state.snapshot', context: { depth: 'meet-infie' }, transition, session, experience, messages: [] },
    { ...base, context: { depth: 'project', projectId: 'unknown' } },
    { ...base, context: { depth: 'session', projectId: 'pet', sessionId: 's1' } },
    { ...base, transition: undefined },
    { ...base, transition: { active: true, from: 'home', to: 'session', calm: false } },
    { ...base, session: undefined },
    { ...base, session: { stage: 'signed-in', rejected: false } },
    { ...base, experience: { ...experience, stepId: 'windows' } },
    { ...base, experience: { ...experience, stepId: 'facing' } },
    { ...base, experience: { ...experience, gates: { recenter: false, target: false, chat: false } } },
    { ...base, messages: [{ id: 1, role: 'system', text: 'no' }] },
    { ...base, messages: Array.from({ length: CHAT_MESSAGE_MAX_COUNT + 1 }, (_, i) => ({ id: i, role: 'user', text: 'n' })) },
  ]) {
    assert.equal(parseHostSnapshot(JSON.stringify(bad)), null)
  }
  assert.deepEqual(parseHostInput(JSON.stringify({ version: 1, type: 'input.continue' })), { version: 1, type: 'input.continue' })
  assert.deepEqual(parseHostInput(JSON.stringify({ version: 1, type: 'input.continue', source: 'tap' })), { version: 1, type: 'input.continue', source: 'tap' })
  assert.equal(parseHostInput(JSON.stringify({ version: 1, type: 'input.continue', source: 'keyboard' })), null)
  assert.equal(parsePanelMessage(JSON.stringify({ version: 1, type: 'input.continue' })), null)
  assert.deepEqual(parsePanelMessage(JSON.stringify({ version: 1, type: 'onboarding.continue' })), { version: 1, type: 'onboarding.continue' })
  assert.deepEqual(parsePanelMessage(JSON.stringify({ version: 1, type: 'onboarding.revealed', messageId: 4 })), { version: 1, type: 'onboarding.revealed', messageId: 4 })
  assert.equal(parsePanelMessage(JSON.stringify({ version: 1, type: 'onboarding.revealed', messageId: 0 })), null)
  assert.deepEqual(parseHostReveal(JSON.stringify({ version: 1, type: 'state.reveal', messageId: 4 })), { version: 1, type: 'state.reveal', messageId: 4 })
  assert.equal(parseHostReveal(JSON.stringify({ version: 1, type: 'state.reveal', messageId: -1 })), null)
})

test('browser: Sign-In has reduced-motion toggle with hover and focus-visible tooltip, no Recenter button, fonts, and debug gate', async () => {
  const chromePath = process.env.CHROME_PATH || path.join(process.env.ProgramFiles || 'C:/Program Files', 'Google/Chrome/Application/chrome.exe')
  const pwPath = path.join(workspaceRoot, 'temp', 'exact-upstream', 'node_modules', 'playwright-core')
  assert.ok(fs.existsSync(chromePath), `Chrome missing at ${chromePath}`)
  assert.ok(fs.existsSync(pwPath), `playwright-core missing at ${pwPath}`)
  assert.ok(fs.existsSync(path.join(spatialBuild, 'index.html')), `Spatial build missing at ${spatialBuild}`)

  const { chromium } = await import(pathToFileURL(path.join(pwPath, 'index.mjs')).href)
  const server = createStaticServer(spatialBuild)
  const port = await listen(server)
  const browser = await chromium.launch({ executablePath: chromePath, headless: true })
  const pageErrors = []
  const shotDir = process.env.SPATIAL_SHOT_DIR
  const shot = async (page, name) => {
    if (shotDir) await page.screenshot({ path: path.join(shotDir, name) })
  }
  try {
    const context = await browser.newContext({ viewport: { width: 532, height: 395 } })

    // 1. Missing bridge shows error alert, disables Sign In and Reduce motion, and has no Recenter button.
    const noBridgePage = await context.newPage()
    noBridgePage.on('pageerror', (err) => pageErrors.push(err.message))
    await noBridgePage.goto(`http://127.0.0.1:${port}/index.html`, { waitUntil: 'networkidle' })
    assert.match(await noBridgePage.locator('[role="alert"]').textContent(), /Unable to connect/)
    assert.equal(await noBridgePage.getByRole('button', { name: 'Recenter' }).count(), 0)
    assert.equal(await noBridgePage.getByRole('button', { name: 'Reduce motion' }).isDisabled(), true)
    assert.equal(await noBridgePage.getByRole('button', { name: /Sign In/ }).isDisabled(), true)

    // 2. Without debugMode=1, ?debug=1 and Alt+Shift+D cannot reveal DebugInstrumentPanel.
    await noBridgePage.goto(`http://127.0.0.1:${port}/index.html?debug=1`, { waitUntil: 'networkidle' })
    await noBridgePage.keyboard.press('Alt+Shift+D')
    assert.equal(await noBridgePage.locator('[aria-label="Debug diagnostics"]').count(), 0)

    // 3. Connected Sign-In with ?debugMode=1: fonts, reduced-motion control + hover/focus tooltip before sign-in.
    const page = await context.newPage()
    page.on('pageerror', (err) => pageErrors.push(err.message))
    await page.addInitScript(installMockHost, { status: 'completed', stage: 'sign-in', revealDelayMs: 120 })
    await page.goto(`http://127.0.0.1:${port}/index.html?debugMode=1`, { waitUntil: 'networkidle' })

    const fonts = await page.evaluate(async () => {
      await document.fonts.ready
      return [...document.fonts].filter((f) => f.status === 'loaded').map((f) => `${f.family}:${f.weight}`)
    })
    assert.ok(fonts.some((f) => f.startsWith('Space Grotesk:500')), `Missing Space Grotesk 500 in ${fonts}`)
    assert.ok(fonts.some((f) => f.startsWith('Space Grotesk:700')), `Missing Space Grotesk 700 in ${fonts}`)
    assert.ok(fonts.some((f) => f.startsWith('Rounded Mplus 1c:400')), `Missing Rounded Mplus 1c 400 in ${fonts}`)

    const signIn = page.getByRole('region', { name: 'Sign in' })
    await signIn.waitFor()
    assert.equal(await page.getByRole('button', { name: 'Recenter' }).count(), 0)

    // Reduced-motion toggle sits cleanly in top-right corner, works BEFORE intro starts, and has hover + focus-visible tooltip.
    const motionBtn = page.getByRole('button', { name: 'Reduce motion' })
    const signInMotionBox = await motionBtn.boundingBox()
    assert.ok(signInMotionBox && signInMotionBox.x > 420 && signInMotionBox.y < 30, `Sign-In Reduce motion must be pinned top-right, got ${JSON.stringify(signInMotionBox)}`)
    const tooltipId = await motionBtn.getAttribute('aria-describedby')
    assert.ok(tooltipId, 'Reduce motion button must link tooltip via aria-describedby')
    const tooltip = page.locator(`[id="${tooltipId}"][role="tooltip"]`)
    assert.equal(await tooltip.isVisible(), false)

    // Hover opens tooltip inside viewport bounds.
    await motionBtn.hover()
    await tooltip.waitFor({ state: 'visible' })
    assert.match((await tooltip.textContent()).trim(), /Reduce motion/)
    const tipBox = await tooltip.boundingBox()
    assert.ok(tipBox && tipBox.x >= 0 && tipBox.y >= 0 && tipBox.x + tipBox.width <= 532 && tipBox.y + tipBox.height <= 395)
    await shot(page, '01-sign-in-reduced-motion-tooltip.png')

    // Moving pointer away hides tooltip.
    await page.mouse.move(10, 10)
    await tooltip.waitFor({ state: 'hidden' })

    // Keyboard focus (:focus-visible) opens tooltip; Escape dismisses it.
    await page.keyboard.press('Tab')
    await page.waitForFunction(() => document.activeElement?.getAttribute('aria-label') === 'Reduce motion')
    await tooltip.waitFor({ state: 'visible' })
    await page.keyboard.press('Escape')
    await tooltip.waitFor({ state: 'hidden' })

    // Clicking toggles reducedMotion before intro starts and does NOT stick tooltip open after pointer leaves.
    await motionBtn.click()
    await page.waitForFunction(() => document.querySelector('.spatial-panel').dataset.reducedMotion === 'true')
    assert.equal(await motionBtn.getAttribute('aria-pressed'), 'true')
    await page.mouse.move(10, 10)
    await tooltip.waitFor({ state: 'hidden' })
    const prefs = await page.evaluate(() => window.__posted.map((s) => JSON.parse(s)).filter((m) => m.type === 'prefs.reducedMotion'))
    assert.deepEqual(prefs, [{ version: 1, type: 'prefs.reducedMotion', value: 'reduce' }])

    // Prefilled demo account, wrong password rejection, Create account note, and debug toggle.
    assert.equal(await page.getByLabel('Email address').inputValue(), 'dev@i2.app')
    assert.equal(await page.getByLabel('Password').inputValue(), 'password')
    await page.getByRole('button', { name: 'Create an account' }).click()
    await page.getByRole('region', { name: 'Create an account' }).waitFor()
    await page.getByRole('button', { name: 'Back to sign in' }).click()

    await page.getByLabel('Password').fill('wrong')
    await page.getByRole('button', { name: /Sign In/ }).click()
    await page.locator('.auth-error[role="alert"]').waitFor()
    await page.getByLabel('Password').fill('password')
    assert.equal(await page.locator('.auth-error').count(), 0)

    await page.keyboard.press('Alt+Shift+D')
    await page.locator('[aria-label="Debug diagnostics"]').waitFor({ state: 'visible' })

    // Signing in hides Sign-In on main surface cleanly (unified floating surface owns post-sign-in).
    await page.getByRole('button', { name: /Sign In/ }).click()
    await page.waitForFunction(() => document.querySelector('.spatial-panel').dataset.stage === 'entrance')
    await page.waitForFunction(() => document.querySelector('.spatial-panel').dataset.stage === 'ready')
    assert.equal(await page.locator('.surface-inactive').count(), 1)
    assert.deepEqual(pageErrors, [])
  } finally {
    await browser.close()
    await close(server)
  }
})

test('browser: separated messages and centered controls surfaces synchronize tutorial, tap targets, IME typing, seamless Home morph, and explicit replay', async () => {
  const chromePath = process.env.CHROME_PATH || path.join(process.env.ProgramFiles || 'C:/Program Files', 'Google/Chrome/Application/chrome.exe')
  const pwPath = path.join(workspaceRoot, 'temp', 'exact-upstream', 'node_modules', 'playwright-core')
  const { chromium } = await import(pathToFileURL(path.join(pwPath, 'index.mjs')).href)
  const server = createStaticServer(spatialBuild)
  const port = await listen(server)
  const browser = await chromium.launch({ executablePath: chromePath, headless: true })
  const pageErrors = []
  const messagesUrl = `http://127.0.0.1:${port}/index.html?surface=messages&blend=premultiplied`
  const controlsUrl = `http://127.0.0.1:${port}/index.html?surface=controls&blend=premultiplied`
  const shotDir = process.env.SPATIAL_SHOT_DIR
  const shot = async (page, name) => {
    if (shotDir) await page.screenshot({ path: path.join(shotDir, name), omitBackground: true })
  }
  // The mock host flips its state before snapshots reach the pages; settle before asserting.
  let settle = async () => {}
  const waitUntil = async (fn, label, timeoutMs = 4000) => {
    const start = Date.now()
    while (Date.now() - start < timeoutMs) {
      if (await fn()) {
        await settle()
        return
      }
      await new Promise((r) => setTimeout(r, 25))
    }
    throw new Error(`Timed out waiting for ${label}`)
  }
  const assertOpaque = async (page, where) => {
    assert.deepEqual(await maskedAlphaOffenders(page), [], `masked alpha offenders at ${where}`)
  }
  const assertMessagesFit = async (page, where) => {
    const fit = await page.evaluate(() => {
      const lesson = document.querySelector('.floating-lesson')
      const stack = document.querySelector('.floating-stack')
      const stackRect = stack.getBoundingClientRect()
      const activeBubbles = [...document.querySelectorAll('.floating-message')].filter(
        (el) => !el.closest('[data-dissolving="true"]'),
      )
      return {
        noEmbeddedControls: document.querySelector('.floating-controls, .controls-dock') === null,
        height: lesson.scrollHeight <= window.innerHeight + 1,
        bubbleCountOk: activeBubbles.length <= 3,
        bubblesUnclipped: activeBubbles.every((el) => {
          const r = el.getBoundingClientRect()
          return r.top >= stackRect.top - 1 && r.bottom <= stackRect.bottom + 1 && Number(getComputedStyle(el).opacity) >= 0.99
        }),
      }
    })
    assert.deepEqual(
      fit,
      { noEmbeddedControls: true, height: true, bubbleCountOk: true, bubblesUnclipped: true },
      `messages layout failure at ${where}`,
    )
  }
  const assertControlsTapFriendly = async (page, where) => {
    const check = await page.evaluate(() => {
      const dock = document.querySelector('.controls-dock')
      if (!dock) return { missingDock: true }
      const dockRect = dock.getBoundingClientRect()
      const buttons = [...dock.querySelectorAll('button')].filter(
        (el) => getComputedStyle(el).display !== 'none' && el.dataset.morphOut !== 'true',
      )
      const undersized = []
      const clipped = []
      for (const btn of buttons) {
        const r = btn.getBoundingClientRect()
        if (r.height < 54 || r.width < 54) undersized.push(`${btn.textContent?.trim()}:${Math.round(r.width)}x${Math.round(r.height)}`)
        if (r.left < -0.5 || r.right > window.innerWidth + 0.5 || r.top < -0.5 || r.bottom > window.innerHeight + 0.5) {
          clipped.push(`${btn.textContent?.trim()}:${Math.round(r.left)}..${Math.round(r.right)}`)
        }
      }
      const forbidden = []
      if (/\bHome\b/i.test(dock.textContent || '')) forbidden.push(`Home in text: ${dock.textContent}`)
      if (/\bRecenter\b/i.test(dock.textContent || '')) forbidden.push('Recenter in dock')
      if (dock.querySelector('input, textarea')) forbidden.push('text input inside controls dock')
      if (dock.querySelector('[role="tooltip"]')) forbidden.push('clipped tooltip inside controls bar')
      return {
        fitsViewport: dockRect.left >= -0.5 && dockRect.right <= window.innerWidth + 0.5 && dockRect.top >= -0.5 && dockRect.bottom <= window.innerHeight + 0.5,
        noOverflow: dock.scrollWidth <= dock.clientWidth + 1,
        buttonCount: buttons.length > 0,
        undersized,
        clipped,
        forbidden,
      }
    })
    assert.deepEqual(
      check,
      { fitsViewport: true, noOverflow: true, buttonCount: true, undersized: [], clipped: [], forbidden: [] },
      `controls tap-friendly layout failure at ${where}`,
    )
  }

  try {
    const host = createSharedMockHost({ status: 'none' })
    settle = host.settle
    // Messages surface: 0.58 x 0.46 m at 760 dp/m -> 441 x 350 px.
    const msgContext = await browser.newContext({ viewport: { width: 441, height: 350 } })
    // Controls surface: 0.80 x 0.148 m at 1280 dp/m -> 1024 x 189 px.
    const ctrlContext = await browser.newContext({ viewport: { width: 1024, height: 189 } })
    const msgPage = await msgContext.newPage()
    const ctrlPage = await ctrlContext.newPage()
    msgPage.on('pageerror', (err) => pageErrors.push(`messages: ${err.message}`))
    ctrlPage.on('pageerror', (err) => pageErrors.push(`controls: ${err.message}`))
    await host.attachPage('messages', msgPage)
    await host.attachPage('controls', ctrlPage)
    await Promise.all([
      msgPage.goto(messagesUrl, { waitUntil: 'networkidle' }),
      ctrlPage.goto(controlsUrl, { waitUntil: 'networkidle' }),
    ])

    // Track log container identity and newly added announcements on messages surface.
    await msgPage.evaluate(() => {
      const log = document.querySelector('[role="log"]')
      window.__logNode = log
      window.__addedMessageIds = []
      new MutationObserver((records) => {
        for (const rec of records) {
          for (const node of rec.addedNodes) {
            if (node instanceof HTMLElement && node.dataset.messageId && !node.closest('[data-dissolving="true"]')) {
              window.__addedMessageIds.push(node.dataset.messageId)
            }
          }
        }
      }).observe(log, { childList: true })
    })

    await msgPage.getByRole('region', { name: 'Meet Infie' }).waitFor()
    await ctrlPage.getByRole('navigation', { name: 'Controls' }).waitFor()

    // Exit/Skip tutorial and Back hidden on intro in normal flow.
    assert.equal(await ctrlPage.getByRole('button', { name: /Exit tutorial|Skip tutorial/ }).count(), 0)
    assert.equal(await ctrlPage.getByRole('button', { name: 'Back' }).count(), 0)
    // Intro bar centers its buttons when left controls are absent.
    assert.equal(await ctrlPage.locator('.controls-dock').getAttribute('data-has-left'), 'false')

    // Step 1: intro — Continue on controls unlocks automatically once messages finishes revealing!
    const nextBtn = ctrlPage.getByRole('button', { name: /Continue/ })
    await ctrlPage.waitForFunction(() => !document.querySelector('.floating-button--continue')?.disabled)
    assert.equal((await msgPage.locator('[data-slot="infie-message"] .sr-only').textContent()).trim(), "Hey it's nice to see you again, Null.")
    await assertOpaque(msgPage, 'messages intro')
    await assertOpaque(ctrlPage, 'controls intro')
    await assertMessagesFit(msgPage, 'intro')
    await assertControlsTapFriendly(ctrlPage, 'intro')
    await shot(msgPage, '02-messages-intro.png')
    await shot(ctrlPage, '02-controls-intro.png')

    // Advance via controls Continue tap + simultaneous physical A -> counts ONCE (shared debounce!) -> Step 2: teach.
    await ctrlPage.evaluate(() => document.querySelector('.floating-button--continue').click())
    await host.pressA()
    await waitUntil(() => host.host.stepId === 'teach', 'step teach')
    // Verify controls Continue emitted onboarding.continue (never onboarding.next directly).
    const ctrlPostedTypes = host.posted.filter((p) => p.surface === 'controls').map((p) => JSON.parse(p.raw).type)
    assert.ok(ctrlPostedTypes.includes('onboarding.continue'))
    assert.equal(ctrlPostedTypes.includes('onboarding.next'), false)

    await ctrlPage.waitForFunction(() => !document.querySelector('.floating-button--continue')?.disabled)
    assert.equal(
      (await msgPage.locator('[data-slot="infie-message"] .sr-only').textContent()).trim(),
      "I'm going to teach you how to use this VR experience and build projects in a whole new way.",
    )
    assert.equal(await msgPage.locator('.floating-message').count(), 2)
    // Back works from controls surface and pops teach without duplicating when stepping forward again.
    await ctrlPage.getByRole('button', { name: 'Back' }).click()
    await waitUntil(() => host.host.stepId === 'intro', 'back to intro')
    assert.equal(await msgPage.locator('.floating-message').count(), 1)
    await ctrlPage.waitForFunction(() => !document.querySelector('.floating-button--continue')?.disabled)
    await new Promise((r) => setTimeout(r, 420))
    await nextBtn.click()
    await waitUntil(() => host.host.stepId === 'teach', 'forward to teach again')
    await new Promise((r) => setTimeout(r, 420))
    await host.pressA() // finish reveal on teach
    await ctrlPage.waitForFunction(() => !document.querySelector('.floating-button--continue')?.disabled)
    await assertMessagesFit(msgPage, 'teach')
    await assertControlsTapFriendly(ctrlPage, 'teach')
    await shot(ctrlPage, '03-controls-teach.png')

    // Step 3: targeting (3 messages retained on messages; target button enables Continue on controls).
    await new Promise((r) => setTimeout(r, 420))
    await host.pressA()
    await waitUntil(() => host.host.stepId === 'targeting', 'step targeting')
    await new Promise((r) => setTimeout(r, 420))
    await host.pressA() // finish reveal on targeting
    assert.equal(await msgPage.locator('.floating-message').count(), 3)
    assert.equal(await nextBtn.isDisabled(), true)
    await msgPage.getByRole('button', { name: 'Select me' }).click()
    await msgPage.getByRole('button', { name: 'Selected' }).waitFor()
    await ctrlPage.waitForFunction(() => !document.querySelector('.floating-button--continue')?.disabled)
    await assertMessagesFit(msgPage, 'targeting')
    await assertControlsTapFriendly(ctrlPage, 'targeting')
    await shot(msgPage, '04-messages-targeting.png')
    await shot(ctrlPage, '04-controls-targeting.png')

    // Step 4: chat — Back removed on controls; composer visible immediately on messages!
    await new Promise((r) => setTimeout(r, 420))
    await nextBtn.click()
    await waitUntil(() => host.host.stepId === 'chat', 'step chat')
    assert.equal(await ctrlPage.getByRole('button', { name: 'Back' }).count(), 0)
    const input = msgPage.getByLabel('Talk to Infie')
    await input.waitFor({ state: 'visible' })
    assert.equal(await msgPage.getByText('Messages are kept for this session only.').count(), 0, 'session-only notice was removed')
    await new Promise((r) => setTimeout(r, 420))
    await host.pressA() // finish reveal on chat
    await ctrlPage.waitForFunction(() => !document.querySelector('.floating-button--continue')?.disabled)
    await new Promise((r) => setTimeout(r, 280))
    assert.equal(await msgPage.locator('.floating-message').count(), 3)

    // Composition-safe Send + physical A blocked while typing vs controls tap still works preserving draft!
    await input.click()
    await input.evaluate((el) => {
      el.dispatchEvent(new CompositionEvent('compositionstart', { data: 'Hello', bubbles: true }))
    })
    await input.fill('Hello Infie by voice')
    await input.press('Enter')
    assert.equal(await msgPage.locator('[data-slot="user-message"]').count(), 0)
    await input.evaluate((el) => {
      el.dispatchEvent(new CompositionEvent('compositionend', { data: 'Hello Infie by voice', bubbles: true }))
    })
    // Physical A while editing text must NOT advance.
    await new Promise((r) => setTimeout(r, 420))
    await host.pressA()
    assert.equal(host.host.stepId, 'chat')
    const sendBtn = msgPage.getByRole('button', { name: 'Send message' })
    await sendBtn.click()
    await msgPage.locator('[data-slot="user-message"]', { hasText: 'Hello Infie by voice' }).waitFor()
    assert.equal(await input.inputValue(), '')
    await new Promise((r) => setTimeout(r, 280))
    assert.equal(await msgPage.locator('.floating-message').count(), 3)
    await assertOpaque(msgPage, 'messages chat')
    await assertMessagesFit(msgPage, 'chat after send')
    await assertControlsTapFriendly(ctrlPage, 'chat after send')
    await shot(msgPage, '05-messages-chat.png')

    // Cross-surface Continue tap while composer has focus: advances to enter-home & keeps typed draft!
    await input.click()
    await input.fill('Draft kept across Home')
    await new Promise((r) => setTimeout(r, 420))
    await nextBtn.click()
    await waitUntil(() => host.host.stepId === 'enter-home', 'step enter-home via controls tap while input focused')
    assert.equal(await input.inputValue(), 'Draft kept across Home', 'controls tap must preserve draft')
    await new Promise((r) => setTimeout(r, 420))
    await host.pressA() // finish reveal on enter-home
    await ctrlPage.waitForFunction(() => !document.querySelector('.floating-button--continue')?.disabled)
    await new Promise((r) => setTimeout(r, 280))
    assert.equal(await ctrlPage.locator('.level-pill').textContent(), 'Lvl. 1')
    assert.equal(await ctrlPage.locator('.level-pill').getAttribute('data-earned'), 'true')
    const sendBoxBefore = await sendBtn.boundingBox()
    await assertControlsTapFriendly(ctrlPage, 'enter-home')
    await shot(ctrlPage, '06-controls-enter-home.png')

    // Seamless final transition across BOTH surfaces:
    // "And now we're Home" -> i2 logo + Continue morph-out on controls + stationary promoted Send on messages -> prompt line.
    await new Promise((r) => setTimeout(r, 420))
    await nextBtn.click()
    await waitUntil(() => host.host.mode === 'home', 'mode home')
    await msgPage.locator('.floating-message', { hasText: "And now we're Home" }).waitFor()
    assert.equal(await msgPage.locator('.floating-message', { hasText: 'Ask me anything, or open a project to get started.' }).count(), 0)
    assert.equal(await input.inputValue(), 'Draft kept across Home')

    await ctrlPage.locator('.controls-brand[data-logo-visible="true"]').waitFor({ timeout: 1500 })
    assert.equal(await sendBtn.getAttribute('data-promoted'), 'true')
    const sendBoxAfter = await sendBtn.boundingBox()
    assert.ok(Math.abs(sendBoxAfter.x - sendBoxBefore.x) < 1 && Math.abs(sendBoxAfter.y - sendBoxBefore.y) < 1)

    await msgPage.locator('.floating-message', { hasText: 'Ask me anything, or open a project to get started.' }).waitFor({ timeout: 2000 })
    await new Promise((r) => setTimeout(r, 320))
    assert.equal(await ctrlPage.locator('.floating-button--continue').count(), 0)
    assert.equal(await msgPage.locator('.floating-message').count(), 3)
    assert.equal(await msgPage.evaluate(() => document.querySelector('[role="log"]') === window.__logNode), true)
    const addedIds = await msgPage.evaluate(() => window.__addedMessageIds)
    assert.equal(new Set(addedIds).size, addedIds.length)
    assert.equal(await host.pressA(), false)
    await assertOpaque(msgPage, 'messages home')
    await assertOpaque(ctrlPage, 'controls home')
    await assertMessagesFit(msgPage, 'home')
    await assertControlsTapFriendly(ctrlPage, 'home')
    await shot(msgPage, '07-messages-home.png')
    await shot(ctrlPage, '07-controls-home.png')

    // Motion/Calm is no longer a bar button; the Settings tray toggles reducedMotion cleanly.
    await setCalmViaSettings(ctrlPage, true)
    await waitUntil(() => host.host.reducedMotion === true, 'reducedMotion on')
    assert.equal(await ctrlPage.getByRole('button', { name: 'Calm mode: On' }).getAttribute('aria-pressed'), 'true')
    await setCalmViaSettings(ctrlPage, false)
    await waitUntil(() => host.host.reducedMotion === false, 'reducedMotion off')
    await ctrlPage.getByRole('button', { name: 'Close panel' }).click()

    // Sending the preserved draft works right away in Home!
    await sendBtn.click()
    await msgPage.locator('[data-slot="user-message"]', { hasText: 'Draft kept across Home' }).waitFor()

    // Explicit Replay from Home (via Learn header action) sets replay=true and SHOWS Exit tutorial on controls!
    await ctrlPage.getByRole('button', { name: 'Learn' }).click()
    await ctrlPage.getByRole('button', { name: 'Replay Meet Infie' }).click()
    await waitUntil(() => host.session.stage === 'entrance', 'replay entrance')
    assert.equal(await msgPage.evaluate(() => document.querySelector('.floating-surface').children.length), 0)
    assert.equal(await ctrlPage.evaluate(() => document.querySelector('.floating-surface').children.length), 0)
    await ctrlPage.getByRole('button', { name: 'Exit tutorial' }).waitFor()
    assert.equal(host.host.replay, true)
    // Step into teach during replay so Back + Exit tutorial + Motion + Continue all coexist cleanly with zero overflow!
    await ctrlPage.waitForFunction(() => !document.querySelector('.floating-button--continue')?.disabled)
    await new Promise((r) => setTimeout(r, 420))
    await nextBtn.click()
    await waitUntil(() => host.host.stepId === 'teach', 'replay teach')
    await assertControlsTapFriendly(ctrlPage, 'replay teach worst-case width')
    await shot(ctrlPage, '08-controls-replay-max-buttons.png')
    await ctrlPage.getByRole('button', { name: 'Exit tutorial' }).click()
    await waitUntil(() => host.host.mode === 'home', 'early exit home')
    assert.equal(host.host.replay, false)
    assert.equal(host.host.level, 1)
    // The host flips state before its snapshot reaches the page; wait for the rendered Home bar.
    await ctrlPage.locator('.controls-brand[data-logo-visible="true"]').waitFor()
    assert.equal(await ctrlPage.locator('.controls-brand[data-logo-visible="true"]').count(), 1)
    assert.equal(await msgPage.locator('.floating-message', { hasText: "And now we're Home" }).count(), 0)

    assert.deepEqual(pageErrors, [])
    await msgContext.close()
    await ctrlContext.close()
  } finally {
    await browser.close()
    await close(server)
  }
})

test('browser: every Home control bar button and the Select me target take physical ray (mouse) and hand (touch) presses after the tutorial, including a controls page initialized after the transition', async () => {
  const chromePath = process.env.CHROME_PATH || path.join(process.env.ProgramFiles || 'C:/Program Files', 'Google/Chrome/Application/chrome.exe')
  const pwPath = path.join(workspaceRoot, 'temp', 'exact-upstream', 'node_modules', 'playwright-core')
  const { chromium } = await import(pathToFileURL(path.join(pwPath, 'index.mjs')).href)
  const server = createStaticServer(spatialBuild)
  const port = await listen(server)
  const browser = await chromium.launch({ executablePath: chromePath, headless: true })
  const pageErrors = []
  const messagesUrl = `http://127.0.0.1:${port}/index.html?surface=messages&blend=premultiplied`
  const controlsUrl = `http://127.0.0.1:${port}/index.html?surface=controls&blend=premultiplied`
  const sleep = (ms) => new Promise((r) => setTimeout(r, ms))
  let settle = async () => {}
  const waitUntil = async (fn, label, timeoutMs = 5000) => {
    const start = Date.now()
    while (Date.now() - start < timeoutMs) {
      if (await fn()) {
        await settle()
        return
      }
      await sleep(25)
    }
    throw new Error(`Timed out waiting for ${label}`)
  }
  const postedFrom = (host, surface) => host.posted.filter((p) => p.surface === surface).map((p) => JSON.parse(p.raw))
  /**
   * Presses a control the way the headset does: at its on-screen center, through whatever
   * element is actually on top there. `ray` is a mouse press (controller ray / pinch);
   * `hand` is a touch tap (direct hand poke). Fails if the control is disabled, covered,
   * click-through, or off the panel.
   */
  const physicalPress = async (page, locator, via) => {
    await locator.waitFor({ state: 'visible' })
    const box = await locator.boundingBox()
    assert.ok(box, 'control must have a box on the panel')
    const x = box.x + box.width / 2
    const y = box.y + box.height / 2
    const viewport = page.viewportSize()
    assert.ok(x > 0 && y > 0 && x < viewport.width && y < viewport.height, 'control center must lie on the panel')
    const hit = await locator.evaluate((el, [px, py]) => {
      const top = document.elementFromPoint(px, py)
      const style = getComputedStyle(el)
      return {
        onTop: Boolean(top && (top === el || el.contains(top))),
        disabled: Boolean(el.disabled) || el.getAttribute('aria-disabled') === 'true',
        clickThrough: style.pointerEvents === 'none',
        invisible: Number(style.opacity) < 0.5 || style.visibility === 'hidden',
      }
    }, [x, y])
    assert.deepEqual(hit, { onTop: true, disabled: false, clickThrough: false, invisible: false }, 'control must be pressable')
    if (via === 'hand') await page.touchscreen.tap(x, y)
    else await page.mouse.click(x, y)
  }

  try {
    const host = createSharedMockHost({ status: 'none' })
    settle = host.settle
    const msgContext = await browser.newContext({ viewport: { width: 441, height: 350 }, hasTouch: true })
    const ctrlContext = await browser.newContext({ viewport: { width: 1024, height: 189 }, hasTouch: true })
    const msgPage = await msgContext.newPage()
    const ctrlPage = await ctrlContext.newPage()
    msgPage.on('pageerror', (err) => pageErrors.push(`messages: ${err.message}`))
    ctrlPage.on('pageerror', (err) => pageErrors.push(`controls: ${err.message}`))
    await host.attachPage('messages', msgPage)
    await host.attachPage('controls', ctrlPage)
    await Promise.all([
      msgPage.goto(messagesUrl, { waitUntil: 'networkidle' }),
      ctrlPage.goto(controlsUrl, { waitUntil: 'networkidle' }),
    ])
    await ctrlPage.getByRole('navigation', { name: 'Controls' }).waitFor()
    const continueBtn = ctrlPage.getByRole('button', { name: /Continue/ })
    // Waits until the bar shows `step` (its snapshot arrived) and Continue is enabled for it.
    const continueEnabled = (step) =>
      ctrlPage.waitForFunction(
        (expected) =>
          document.querySelector('.controls-dock')?.dataset.step === expected &&
          !document.querySelector('.floating-button--continue')?.disabled,
        step,
      )

    // Lesson: Continue on the separate controls panel advances with a hand tap and a ray press.
    await continueEnabled('intro')
    await physicalPress(ctrlPage, continueBtn, 'hand')
    await waitUntil(() => host.host.stepId === 'teach', 'teach via hand tap on controls')
    await continueEnabled('teach')
    await sleep(360)
    await physicalPress(ctrlPage, continueBtn, 'ray')
    await waitUntil(() => host.host.stepId === 'targeting', 'targeting via ray press on controls')

    // Targeting: exact requested copy, then the glowing Select me target takes a physical hand tap.
    await msgPage.locator('.floating-message', {
      hasText: 'Point at the glowing button and select it. When using hand tracking, a tap will also work.',
    }).waitFor()
    assert.equal(
      await msgPage.locator('.floating-message', { hasText: 'A controller ray, a pinch, or a tap all work.' }).count(),
      0,
    )
    await sleep(360)
    await host.pressA() // finish the reveal so the target shows
    const target = msgPage.getByRole('button', { name: 'Select me' })
    await physicalPress(msgPage, target, 'hand')
    await waitUntil(() => host.host.gates.target === true, 'Select me via hand tap')
    assert.deepEqual(postedFrom(host, 'messages').filter((m) => m.type === 'onboarding.target').length, 1)
    await continueEnabled('targeting')
    await sleep(360)
    await physicalPress(ctrlPage, continueBtn, 'ray')
    await waitUntil(() => host.host.stepId === 'chat', 'chat')

    // Chat: the user starts typing (keyboard up), then presses Continue on the bar: the press is
    // delivered, editing ends, and the draft survives into Home.
    const input = msgPage.getByRole('textbox')
    await physicalPress(msgPage, input, 'hand')
    await input.fill('Draft through Home')
    await continueEnabled('chat')
    await sleep(360)
    await physicalPress(ctrlPage, continueBtn, 'hand')
    await waitUntil(() => host.host.stepId === 'enter-home', 'enter-home while composer was focused')
    assert.equal(await msgPage.evaluate(() => document.activeElement?.tagName), 'BODY', 'bar press must end editing')
    await continueEnabled('enter-home')
    await sleep(360)
    await physicalPress(ctrlPage, continueBtn, 'ray')
    await waitUntil(() => host.host.mode === 'home', 'Home after the tutorial')
    assert.equal(await input.inputValue(), 'Draft through Home')

    // Home: the bar's controls are live (cross-surface state reached the separate panel).
    await ctrlPage.getByRole('button', { name: 'Learn' }).waitFor()
    await ctrlPage.waitForFunction(() => document.querySelector('.controls-dock')?.dataset.mode === 'home')
    await ctrlPage.waitForFunction(() => !document.querySelector('.floating-button--continue'))

    // Settings > Calm via hand taps, then back via ray press, while the composer is being edited again.
    await physicalPress(msgPage, input, 'hand')
    await setCalmViaSettings(ctrlPage, true, (loc) => physicalPress(ctrlPage, loc, 'hand'))
    await waitUntil(() => host.host.reducedMotion === true, 'Calm via hand tap in Home')
    await setCalmViaSettings(ctrlPage, false, (loc) => physicalPress(ctrlPage, loc, 'ray'))
    await waitUntil(() => host.host.reducedMotion === false, 'Motion via ray press in Home')
    assert.equal(await input.inputValue(), 'Draft through Home')

    // Send on the messages panel still takes a hand tap in Home.
    await physicalPress(msgPage, msgPage.getByRole('button', { name: /Send/ }), 'hand')
    await msgPage.locator('[data-slot="user-message"]', { hasText: 'Draft through Home' }).waitFor()

    // Bridge initialization after the transition: a controls page that (re)loads in Home starts
    // from panel.ready, receives Home state, and its buttons work immediately.
    await ctrlContext.close()
    const lateContext = await browser.newContext({ viewport: { width: 1024, height: 189 }, hasTouch: true })
    const latePage = await lateContext.newPage()
    latePage.on('pageerror', (err) => pageErrors.push(`late controls: ${err.message}`))
    const readyBefore = postedFrom(host, 'controls').filter((m) => m.type === 'panel.ready').length
    await host.attachPage('controls', latePage)
    await latePage.goto(controlsUrl, { waitUntil: 'networkidle' })
    await waitUntil(
      () => postedFrom(host, 'controls').filter((m) => m.type === 'panel.ready').length === readyBefore + 1,
      'late controls page sends panel.ready',
    )
    await latePage.waitForFunction(() => document.querySelector('.controls-dock')?.dataset.mode === 'home')
    const lateLearn = latePage.getByRole('button', { name: 'Learn' })
    await lateLearn.waitFor()
    await setCalmViaSettings(latePage, true, (loc) => physicalPress(latePage, loc, 'ray'))
    await waitUntil(() => host.host.reducedMotion === true, 'Calm from late controls page')
    await setCalmViaSettings(latePage, false, (loc) => physicalPress(latePage, loc, 'hand'))
    await waitUntil(() => host.host.reducedMotion === false, 'Motion from late controls page')

    // Replay Meet Infie via Learn hand tap starts the explicit replay; Exit tutorial (ray) returns Home.
    await physicalPress(latePage, lateLearn, 'hand')
    await physicalPress(latePage, latePage.getByRole('button', { name: 'Replay Meet Infie' }), 'hand')
    await waitUntil(() => host.host.mode === 'meet-infie' && host.host.replay === true, 'replay via hand tap in Home')
    await waitUntil(() => host.session.stage === 'ready', 'replay landed')
    await physicalPress(latePage, latePage.getByRole('button', { name: 'Exit tutorial' }), 'ray')
    await waitUntil(() => host.host.mode === 'home', 'Exit tutorial via ray press')
    await latePage.getByRole('button', { name: 'Learn' }).waitFor()

    const controlsTypes = postedFrom(host, 'controls').map((m) => m.type)
    for (const type of ['onboarding.continue', 'prefs.reducedMotion', 'onboarding.replay', 'onboarding.skip']) {
      assert.ok(controlsTypes.includes(type), `controls panel must post ${type}`)
    }
    assert.deepEqual(pageErrors, [])
    await msgContext.close()
    await lateContext.close()
  } finally {
    await browser.close()
    await close(server)
  }
})

test('browser: every sign-in runs normal tutorial flow (Exit hidden even after stored completion), reduced motion skips animations, and offline error stays opaque on both surfaces', async () => {
  const chromePath = process.env.CHROME_PATH || path.join(process.env.ProgramFiles || 'C:/Program Files', 'Google/Chrome/Application/chrome.exe')
  const pwPath = path.join(workspaceRoot, 'temp', 'exact-upstream', 'node_modules', 'playwright-core')
  const { chromium } = await import(pathToFileURL(path.join(pwPath, 'index.mjs')).href)
  const server = createStaticServer(spatialBuild)
  const port = await listen(server)
  const browser = await chromium.launch({ executablePath: chromePath, headless: true })
  const pageErrors = []
  const msgBase = `http://127.0.0.1:${port}/index.html?surface=messages`
  const msgBlended = `${msgBase}&blend=premultiplied`
  const ctrlBlended = `http://127.0.0.1:${port}/index.html?surface=controls&blend=premultiplied`
  const waitUntil = async (fn, label, timeoutMs = 4000) => {
    const start = Date.now()
    while (Date.now() - start < timeoutMs) {
      if (await fn()) return
      await new Promise((r) => setTimeout(r, 25))
    }
    throw new Error(`Timed out waiting for ${label}`)
  }

  try {
    // Returning user with stored status='completed' or 'skipped': automatic sign-in is STILL normal flow (replay=false, Exit hidden!).
    for (const status of ['completed', 'skipped']) {
      const host = createSharedMockHost({ status, stage: 'sign-in', reducedMotion: true, revealDelayMs: 80 })
      const msgCtx = await browser.newContext({ viewport: { width: 441, height: 350 } })
      const ctrlCtx = await browser.newContext({ viewport: { width: 1024, height: 189 } })
      const msgPage = await msgCtx.newPage()
      const ctrlPage = await ctrlCtx.newPage()
      msgPage.on('pageerror', (err) => pageErrors.push(err.message))
      ctrlPage.on('pageerror', (err) => pageErrors.push(err.message))
      await host.attachPage('messages', msgPage)
      await host.attachPage('controls', ctrlPage)
      await Promise.all([
        msgPage.goto(msgBlended, { waitUntil: 'networkidle' }),
        ctrlPage.goto(ctrlBlended, { waitUntil: 'networkidle' }),
      ])
      await host.signIn()
      await msgPage.getByRole('region', { name: 'Meet Infie' }).waitFor()
      await ctrlPage.getByRole('navigation', { name: 'Controls' }).waitFor()
      assert.equal(host.host.replay, false, `${status} sign-in must keep replay=false`)
      assert.equal(await ctrlPage.getByRole('button', { name: /Exit tutorial|Skip tutorial/ }).count(), 0)
      assert.equal(await msgPage.locator('.floating-surface').getAttribute('data-reduced-motion'), 'true')
      assert.equal(await ctrlPage.locator('.floating-surface').getAttribute('data-reduced-motion'), 'true')
      assert.equal(await msgPage.locator('.floating-surface').evaluate((el) => getComputedStyle(el).animationName), 'none')
      assert.equal(await ctrlPage.locator('.floating-surface').evaluate((el) => getComputedStyle(el).animationName), 'none')
      // Walk to completion via Continue on controls (reduced motion enables Continue immediately).
      for (const expectedStep of ['teach', 'targeting', 'chat', 'enter-home']) {
        await new Promise((r) => setTimeout(r, 420))
        await ctrlPage.getByRole('button', { name: /Continue/ }).click()
        await waitUntil(() => host.host.stepId === expectedStep, `step ${expectedStep}`)
        if (expectedStep === 'targeting') {
          await msgPage.getByRole('button', { name: 'Select me' }).click()
          await msgPage.getByRole('button', { name: 'Selected' }).waitFor()
        }
      }
      await new Promise((r) => setTimeout(r, 420))
      await ctrlPage.getByRole('button', { name: /Continue/ }).click()
      await waitUntil(() => host.host.mode === 'home', 'home')
      await ctrlPage.locator('.controls-brand[data-logo-visible="true"]').waitFor()
      await msgPage.locator('.floating-message', { hasText: "And now we're Home" }).waitFor()
      await msgPage.locator('.floating-message', { hasText: 'Ask me anything, or open a project to get started.' }).waitFor()
      assert.equal(await ctrlPage.locator('.floating-button--continue').count(), 0)
      assert.equal(host.host.level, 1)
      await msgCtx.close()
      await ctrlCtx.close()
    }

    // Masked blend skips fade-in animation.
    const ctx = await browser.newContext({ viewport: { width: 441, height: 350 } })
    const masked = await ctx.newPage()
    masked.on('pageerror', (err) => pageErrors.push(err.message))
    await masked.addInitScript(installMockHost, { status: 'none', stage: 'sign-in', revealDelayMs: 80 })
    await masked.goto(msgBase, { waitUntil: 'networkidle' })
    assert.equal(await masked.locator('.floating-surface').getAttribute('data-blend'), 'masked')
    await masked.evaluate(() => window.i2Host.postMessage(JSON.stringify({ version: 1, type: 'auth.signIn', email: 'dev@i2.app', password: 'password' })))
    await masked.getByRole('region', { name: 'Meet Infie' }).waitFor()
    assert.equal(await masked.locator('.floating-surface').evaluate((el) => getComputedStyle(el).opacity), '1')
    await masked.close()

    // Unreachable host shows opaque error alert on both messages and controls.
    for (const orphanUrl of [msgBlended, ctrlBlended]) {
      const orphan = await ctx.newPage()
      orphan.on('pageerror', (err) => pageErrors.push(err.message))
      await orphan.goto(orphanUrl, { waitUntil: 'networkidle' })
      const alert = orphan.locator('.floating-surface [role="alert"]')
      await alert.waitFor()
      assert.equal((await alert.textContent()).trim(), 'Unable to connect. Please reopen the app.')
      assert.equal(await alert.evaluate((el) => getComputedStyle(el).backgroundColor), 'rgb(10, 8, 20)')
      await orphan.close()
    }
    await ctx.close()

    assert.deepEqual(pageErrors, [])
  } finally {
    await browser.close()
    await close(server)
  }
})

test('browser: Quest Home Depth shows Active Projects, New Project availability, all 7 Header actions, and Motion/Calm Home-to-Project transitions with stable IDs', async () => {
  const chromePath = process.env.CHROME_PATH || path.join(process.env.ProgramFiles || 'C:/Program Files', 'Google/Chrome/Application/chrome.exe')
  const pwPath = path.join(workspaceRoot, 'temp', 'exact-upstream', 'node_modules', 'playwright-core')
  const { chromium } = await import(pathToFileURL(path.join(pwPath, 'index.mjs')).href)
  const server = createStaticServer(spatialBuild)
  const port = await listen(server)
  const browser = await chromium.launch({ executablePath: chromePath, headless: true })
  const pageErrors = []
  const shotDir = process.env.SPATIAL_SHOT_DIR
  const shot = async (page, name) => {
    if (shotDir) await page.screenshot({ path: path.join(shotDir, name), omitBackground: true })
  }
  const urlFor = (surface) => `http://127.0.0.1:${port}/index.html?surface=${surface}&blend=premultiplied`
  const waitUntil = async (fn, settle, label, timeoutMs = 4000) => {
    const start = Date.now()
    while (Date.now() - start < timeoutMs) {
      if (await fn()) {
        await settle()
        return
      }
      await new Promise((r) => setTimeout(r, 20))
    }
    throw new Error(`Timed out waiting for ${label}`)
  }

  try {
    const host = createSharedMockHost({ status: 'completed', stage: 'ready', mode: 'home', reducedMotion: false })
    const msgCtx = await browser.newContext({ viewport: { width: 441, height: 350 } })
    const projectsCtx = await browser.newContext({ viewport: { width: 576, height: 414 } })
    const ctrlCtx = await browser.newContext({ viewport: { width: 1024, height: 189 } })
    const projectCtx = await browser.newContext({ viewport: { width: 486, height: 319 } })

    const msgPage = await msgCtx.newPage()
    const projectsPage = await projectsCtx.newPage()
    const ctrlPage = await ctrlCtx.newPage()
    const projectPage = await projectCtx.newPage()
    for (const [name, p] of [['messages', msgPage], ['projects', projectsPage], ['controls', ctrlPage], ['project', projectPage]]) {
      p.on('pageerror', (err) => pageErrors.push(`${name}: ${err.message}`))
      await host.attachPage(name, p)
    }

    await Promise.all([
      msgPage.goto(urlFor('messages'), { waitUntil: 'networkidle' }),
      projectsPage.goto(urlFor('projects'), { waitUntil: 'networkidle' }),
      ctrlPage.goto(urlFor('controls'), { waitUntil: 'networkidle' }),
      projectPage.goto(urlFor('project'), { waitUntil: 'networkidle' }),
    ])
    await host.settle()

    // 1. Active Projects cards on projects surface match desktop Pet Show and Tell (pet) & Not Hotdog (nothotdog).
    await projectsPage.getByRole('region', { name: 'Active Projects' }).waitFor()
    const petCard = projectsPage.locator('.project-card[data-project-id="pet"]')
    const hotdogCard = projectsPage.locator('.project-card[data-project-id="nothotdog"]')
    assert.match(await petCard.textContent(), /Pet Show and Tell.*Pet photo sharing social app.*Expo.*1 session.*Now/)
    assert.match(await hotdogCard.textContent(), /Not Hotdog.*Image classification app.*Expo.*0 sessions.*1w ago/)
    assert.deepEqual(await maskedAlphaOffenders(projectsPage), [], 'projects surface must stay opaque for premultiplied blend')
    assert.deepEqual(await maskedAlphaOffenders(ctrlPage), [], 'controls surface must stay opaque for premultiplied blend')
    await shot(projectsPage, '09-home-projects.png')
    await shot(ctrlPage, '09-home-controls.png')

    // 2. Generate New Project + framework picker + Import Project explain Quest availability without mutating Active Projects.
    await projectsPage.getByRole('button', { name: 'Choose project framework' }).click()
    await shot(projectsPage, '10-home-projects-picker.png')
    await projectsPage.getByRole('menuitemradio', { name: /Expo/ }).click()
    assert.match(await projectsPage.locator('.generate-primary').textContent(), /Generate new Expo Project/)
    await projectsPage.locator('.generate-primary').click()
    assert.match(await projectsPage.locator('.projects-availability').textContent(), /not available on Quest yet/)
    assert.equal(await projectsPage.locator('.project-card').count(), 2)
    await projectsPage.getByRole('button', { name: 'Import Project' }).click()
    assert.match(await projectsPage.locator('.projects-availability').textContent(), /Importing existing projects is not available on Quest yet/)
    assert.equal(await projectsPage.locator('.project-card').count(), 2)
    await projectsPage.getByRole('button', { name: 'Dismiss notice' }).click()
    assert.equal(await projectsPage.locator('.projects-availability').count(), 0)

    // 3. All seven desktop Header actions exist on Control Panel with available action or clear status (no SCREEN 1 / SCREEN 2).
    const dockText = await ctrlPage.locator('.controls-dock').textContent()
    assert.doesNotMatch(dockText, /SCREEN 1|SCREEN 2|Emulators/i)
    for (const [action, expected] of [
      ['session', /Session depth is not available on Quest yet/],
      ['widgets', /Widgets gallery is not available on Quest yet/],
      ['games', /Games unlock at Level 5!/],
      ['notifications', /Notifications are not available on Quest yet.*Global To-Do in the i2 desktop app/],
      ['settings', /Calm mode:/],
      ['learn', /Replay Meet Infie/],
    ]) {
      await ctrlPage.locator(`[data-header-action="${action}"]`).click()
      const tray = ctrlPage.locator(`.controls-tray[data-tray="${action}"]`)
      await tray.waitFor({ state: 'visible' })
      assert.match(await tray.textContent(), expected)
      assert.deepEqual(await maskedAlphaOffenders(ctrlPage), [], `controls tray ${action} must stay opaque`)
    }

    // 3b. Home: only the i² tile is mint even while the Session tray is open; tiles share i²'s size and
    // radius; i² uses a superscript two; Motion is in Settings, not on the bar.
    await ctrlPage.locator('[data-header-action="session"]').click()
    await ctrlPage.locator('.controls-tray[data-tray="session"]').waitFor({ state: 'visible' })
    assert.deepEqual(await depthTileState(ctrlPage), [
      { id: 'home', active: true, text: 'i2', icon: false },
      { id: 'project', active: false, text: 'Project', icon: false },
      { id: 'session', active: false, text: 'Session', icon: false },
    ])
    await ctrlPage.mouse.move(1, 1)
    await new Promise((r) => setTimeout(r, 260)) // let hover transitions settle
    const tileStyles = await ctrlPage.locator('[data-depth-tile]').evaluateAll((tiles) =>
      tiles.map((tile) => {
        const style = getComputedStyle(tile)
        return { height: tile.getBoundingClientRect().height, radius: style.borderTopLeftRadius, bg: style.backgroundColor }
      }),
    )
    assert.equal(new Set(tileStyles.map((t) => `${t.height}|${t.radius}`)).size, 1, `tiles share size/radius: ${JSON.stringify(tileStyles)}`)
    assert.equal(tileStyles[0].bg, 'rgb(171, 239, 163)')
    assert.equal(tileStyles[1].bg, tileStyles[2].bg)
    assert.notEqual(tileStyles[1].bg, 'rgb(171, 239, 163)')
    assert.equal(await ctrlPage.locator('[data-depth-tile="home"] sup').textContent(), '2')
    assert.equal(await ctrlPage.locator('[data-depth-tile="home"]').getAttribute('aria-label'), 'i² Home')
    assert.equal(await ctrlPage.locator('.controls-dock .controls-motion').count(), 0)
    assert.doesNotMatch(await ctrlPage.locator('.controls-dock').textContent(), /Motion|Calm/)
    // Real layout: Learn/Widgets/Games hug the fixed right cluster; record their x positions.
    const homeNavX = await assertHomeDockLayout(ctrlPage, 'home, Session tray open')
    assert.deepEqual(Object.keys(homeNavX), ['learn', 'widgets', 'games', 'notifications', 'settings'])
    await ctrlPage.getByRole('button', { name: 'Close panel' }).click()
    assert.equal(await dockFits(ctrlPage), true, 'home bar must fit without overflow')
    assert.deepEqual(await assertHomeDockLayout(ctrlPage, 'home'), homeNavX, 'nav must not move when a tray closes')

    // 3c. New Project row has breathing room above it.
    const gridBottom = await projectsPage.locator('.home-projects-grid').evaluate((el) => el.getBoundingClientRect().bottom)
    const rowTop = await projectsPage.locator('.new-project-row').evaluate((el) => el.getBoundingClientRect().top)
    assert.ok(rowTop - gridBottom >= 28, `Generate/Import row needs >= 28 px above it, got ${rowTop - gridBottom}`)

    // 3d. Infie action previews (What's Next / Approve Plan) explain where the real action lives and send nothing.
    const previews = msgPage.getByRole('group', { name: 'Infie actions (preview)' })
    await previews.waitFor({ state: 'visible' })
    assert.match(await previews.textContent(), /What's Next.*Approve Plan.*Add Comments.*PLAN REVIEW · Pet Show and Tell/)
    const postedBefore = host.posted.length
    const messagesBefore = await msgPage.locator('.floating-message').count()
    await previews.getByRole('button', { name: /What's Next/ }).click()
    const actionNotice = msgPage.locator('.infie-actions-notice')
    assert.match(await actionNotice.textContent(), /What's Next is a preview on Quest.*i2 desktop app/)
    await previews.getByRole('button', { name: /Approve Plan/ }).click()
    assert.match(await actionNotice.textContent(), /Approve Plan is a preview on Quest.*nothing was approved/)
    assert.equal(
      await previews.getByRole('button', { name: /Approve Plan/ }).getAttribute('aria-describedby'),
      await actionNotice.getAttribute('id'),
    )
    assert.equal(host.posted.length, postedBefore, 'previews never message the host')
    assert.equal(await msgPage.locator('.floating-message').count(), messagesBefore, 'previews never add chat messages')
    assert.deepEqual(await maskedAlphaOffenders(msgPage), [], 'messages surface with previews must stay opaque')
    await shot(msgPage, '09-home-messages-previews.png')
    await msgPage.getByRole('button', { name: 'Dismiss preview notice' }).click()
    assert.equal(await actionNotice.count(), 0)

    // 4. Selecting Pet Show and Tell from Active Projects carries stable ID "pet" through Motion transition -> single card.
    // Control bar DOM stays mounted and never fades during the transition.
    await ctrlPage.evaluate(() => { window.__dockNode = document.querySelector('.controls-dock') })
    await petCard.click()
    await waitUntil(() => host.context.depth === 'project' && host.context.projectId === 'pet', host.settle, 'open pet')
    assert.equal(await ctrlPage.locator('.floating-surface').getAttribute('data-depth-transition'), 'idle')
    assert.equal(await ctrlPage.locator('.floating-surface').evaluate((el) => getComputedStyle(el).animationName), 'none')
    assert.equal(await ctrlPage.locator('.controls-dock').count(), 1)
    assert.equal(await projectsPage.locator('.floating-surface').getAttribute('data-depth-transition'), 'exiting')
    // Duplicate click during transition is ignored (only 1 depth.openProject sent).
    await hotdogCard.click({ force: true }).catch(() => {})
    assert.equal(
      host.posted.map((p) => JSON.parse(p.raw)).filter((m) => m.type === 'depth.openProject').length,
      1,
    )
    await waitUntil(() => !host.transition.active, host.settle, 'pet transition settled')
    const landingCard = projectPage.locator('.project-landing-card[data-project-id="pet"]')
    await landingCard.waitFor({ state: 'visible' })
    assert.equal((await landingCard.locator('.project-landing-title').textContent()).trim(), 'Project depth for Pet Show and Tell')
    assert.equal(await landingCard.locator(':scope > *').count(), 2, 'placeholder contains only its title and Back to Home action')
    assert.deepEqual(await maskedAlphaOffenders(projectPage), [], 'project landing card must stay opaque')
    await shot(projectPage, '11-project-depth-pet.png')
    // Home side panels are hidden once settled in Project depth, while the Control Panel stays mounted & interactive!
    assert.equal(await projectsPage.locator('.home-projects-panel').count(), 0)
    assert.equal(await msgPage.locator('.floating-lesson').count(), 0)
    assert.equal(await ctrlPage.locator('.controls-dock').count(), 1)
    assert.equal(await ctrlPage.evaluate(() => document.querySelector('.controls-dock') === window.__dockNode), true)

    // 4a. Exactly one depth tile is mint: Project, now named for the open project with its folder icon.
    assert.deepEqual(await depthTileState(ctrlPage), [
      { id: 'home', active: false, text: 'i2', icon: false },
      { id: 'project', active: true, text: 'Pet Show and Tell', icon: true },
      { id: 'session', active: false, text: 'Session', icon: false },
    ])
    assert.equal(await ctrlPage.locator('[data-depth-tile="home"]').getAttribute('aria-label'), 'Back to i² Home')

    assert.equal(await dockFits(ctrlPage), true, 'project-named bar must fit without overflow')
    await ctrlPage.mouse.move(1, 1)
    assert.deepEqual(
      await assertHomeDockLayout(ctrlPage, 'Pet Show and Tell active'),
      homeNavX,
      'Learn/Widgets/Games and the right controls must not move when the Project tile shows a name',
    )
    await shot(ctrlPage, '11-project-depth-controls.png')

    // 4b. In Project depth: Settings (with Motion/Calm) and status controls remain active; Project & Learn/Replay act safely (no Project-to-Project or Replay).
    await setCalmViaSettings(ctrlPage, true)
    await waitUntil(() => host.host.reducedMotion === true, host.settle, 'calm mode enabled in project depth')
    await setCalmViaSettings(ctrlPage, false)
    await waitUntil(() => host.host.reducedMotion === false, host.settle, 'motion mode restored in project depth')
    for (const [action, expected] of [
      ['session', /Session depth is not available on Quest yet/],
      ['widgets', /Widgets gallery is not available on Quest yet/],
      ['games', /Games unlock at Level 5!/],
      ['notifications', /Notifications are not available on Quest yet/],
      ['settings', /Calm mode:/],
    ]) {
      await ctrlPage.locator(`[data-header-action="${action}"]`).click()
      const tray = ctrlPage.locator(`.controls-tray[data-tray="${action}"]`)
      await tray.waitFor({ state: 'visible' })
      assert.match(await tray.textContent(), expected)
    }
    await ctrlPage.locator('[data-header-action="learn"]').click()
    const projectLearnTray = ctrlPage.locator('.controls-tray[data-tray="learn"]')
    await projectLearnTray.waitFor({ state: 'visible' })
    assert.equal(await projectLearnTray.getByRole('button', { name: /Replay Meet Infie/ }).isDisabled(), true)
    assert.match(await projectLearnTray.textContent(), /Return to Home to replay Meet Infie/)
    await ctrlPage.locator('[data-header-action="project"]').click()
    const projectDepthTray = ctrlPage.locator('.controls-tray[data-tray="project"]')
    await projectDepthTray.waitFor({ state: 'visible' })
    assert.equal(await projectDepthTray.locator('[data-project-id]').count(), 0)
    assert.match(await projectDepthTray.textContent(), /Viewing Pet Show and Tell\. Return Home to open another project/)
    await projectDepthTray.getByRole('button', { name: 'Back to Home' }).click()
    await waitUntil(() => host.context.depth === 'home', host.settle, 'return Home from controls Project tray')
    assert.equal(await ctrlPage.locator('.floating-surface').getAttribute('data-depth-transition'), 'idle')
    await waitUntil(() => !host.transition.active, host.settle, 'return Home settled')

    // 5. Switch to Calm mode, and select Not Hotdog via Header Project action -> same landing via calm fade with controls kept visible.
    await setCalmViaSettings(ctrlPage, true)
    await waitUntil(() => host.host.reducedMotion === true, host.settle, 'calm mode enabled')
    await ctrlPage.locator('[data-header-action="project"]').click()
    const projectTray = ctrlPage.locator('.controls-tray[data-tray="project"]')
    await projectTray.waitFor({ state: 'visible' })
    await shot(ctrlPage, '12-home-controls-project-tray.png')
    assert.equal(await projectTray.locator('[data-project-id="pet"]').count(), 1)
    assert.equal(await projectTray.locator('[data-project-id="nothotdog"]').count(), 1)
    await projectTray.locator('[data-project-id="nothotdog"]').click()
    await waitUntil(() => host.context.depth === 'project' && host.context.projectId === 'nothotdog', host.settle, 'open nothotdog via header Project')
    assert.equal(host.transition.calm, true)
    assert.equal(await ctrlPage.locator('.floating-surface').getAttribute('data-depth-transition'), 'idle')
    await waitUntil(() => !host.transition.active, host.settle, 'nothotdog calm transition settled')
    assert.equal(await ctrlPage.locator('.controls-dock').count(), 1)
    const hotdogLanding = projectPage.locator('.project-landing-card[data-project-id="nothotdog"]')
    await hotdogLanding.waitFor({ state: 'visible' })
    assert.equal((await hotdogLanding.locator('.project-landing-title').textContent()).trim(), 'Project depth for Not Hotdog')
    assert.equal(await hotdogLanding.locator(':scope > *').count(), 2, 'placeholder contains only its title and Back to Home action')
    assert.equal((await depthTileState(ctrlPage))[1].text, 'Not Hotdog')
    await ctrlPage.mouse.move(1, 1)
    assert.deepEqual(await assertHomeDockLayout(ctrlPage, 'Not Hotdog active'), homeNavX, 'nav stays put for Not Hotdog')

    // 5b. The i² tile returns Home from another depth (one depth.home) and becomes the only mint tile.
    const homeMessagesBefore = host.posted.map((p) => JSON.parse(p.raw)).filter((m) => m.type === 'depth.home').length
    await ctrlPage.locator('[data-depth-tile="home"]').click()
    await waitUntil(() => host.context.depth === 'home' && !host.transition.active, host.settle, 'i² tile returns Home')
    assert.equal(
      host.posted.map((p) => JSON.parse(p.raw)).filter((m) => m.type === 'depth.home').length,
      homeMessagesBefore + 1,
    )
    await ctrlPage.waitForFunction(() => document.querySelector('[data-depth-tile="home"]')?.dataset.depthActive === 'true')
    assert.deepEqual(await depthTileState(ctrlPage), [
      { id: 'home', active: true, text: 'i2', icon: false },
      { id: 'project', active: false, text: 'Project', icon: false },
      { id: 'session', active: false, text: 'Session', icon: false },
    ])
    assert.deepEqual(await assertHomeDockLayout(ctrlPage, 'back Home via i²'), homeNavX, 'nav returns to the same place at Home')
    // Pressing the active i² tile at Home never sends another navigation.
    await ctrlPage.locator('[data-depth-tile="home"]').click()
    await host.settle()
    assert.equal(
      host.posted.map((p) => JSON.parse(p.raw)).filter((m) => m.type === 'depth.home').length,
      homeMessagesBefore + 1,
    )

    // 6. Debug-only curve calibration strip only renders under debugMode=1&curveCal=... and stays opaque.
    assert.equal(await ctrlPage.locator('.controls-cal-bar').count(), 0)
    const calPage = await ctrlCtx.newPage()
    calPage.on('pageerror', (err) => pageErrors.push(`cal: ${err.message}`))
    await host.attachPage('controls', calPage)
    await calPage.goto(`http://127.0.0.1:${port}/index.html?surface=controls&blend=premultiplied&debugMode=1&curveCal=cylinder-axis`, { waitUntil: 'networkidle' })
    await host.settle()
    await calPage.locator('.controls-cal-bar[data-curve-cal="cylinder-axis"]').waitFor({ state: 'visible' })
    assert.deepEqual(await maskedAlphaOffenders(calPage), [], 'calibration bar must stay opaque')
    await calPage.close()

    assert.deepEqual(pageErrors, [])
    await Promise.all([msgCtx.close(), projectsCtx.close(), ctrlCtx.close(), projectCtx.close()])
  } finally {
    await browser.close()
    await close(server)
  }
})
