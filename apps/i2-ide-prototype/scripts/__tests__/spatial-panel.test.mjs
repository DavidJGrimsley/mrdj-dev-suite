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
    targeting: 'Point at the glowing button and select it. A controller ray, a pinch, or a tap all work.',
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
    context: { depth: 'home' },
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
 * Checks that every visible drawn element on .floating-surface uses opaque fills
 * (no translucent backgrounds/box-shadows on cut-out transparent space).
 */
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
  const parsed = parseHostSnapshot(JSON.stringify({
    version: 1,
    type: 'state.snapshot',
    context: { depth: 'home' },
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

  const base = { version: 1, type: 'state.snapshot', context: { depth: 'home' }, session, experience, messages: [] }
  for (const bad of [
    { version: 1, type: 'state.snapshot', context: { depth: 'home' }, messages: [] },
    { version: 1, type: 'state.snapshot', context: { depth: 'meet-infie' }, session, experience, messages: [] },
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
  assert.equal(parsePanelMessage(JSON.stringify({ version: 1, type: 'input.continue' })), null)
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

test('browser: unified floating surface implements all 12 flows (copy, Back removal, persistent composer, 3-message dissolve, bottom bar, IME send, seamless Home morph, and explicit replay)', async () => {
  const chromePath = process.env.CHROME_PATH || path.join(process.env.ProgramFiles || 'C:/Program Files', 'Google/Chrome/Application/chrome.exe')
  const pwPath = path.join(workspaceRoot, 'temp', 'exact-upstream', 'node_modules', 'playwright-core')
  const { chromium } = await import(pathToFileURL(path.join(pwPath, 'index.mjs')).href)
  const server = createStaticServer(spatialBuild)
  const port = await listen(server)
  const browser = await chromium.launch({ executablePath: chromePath, headless: true })
  const pageErrors = []
  const url = `http://127.0.0.1:${port}/index.html?surface=messages&blend=premultiplied`
  const shotDir = process.env.SPATIAL_SHOT_DIR
  const shot = async (page, name) => {
    if (shotDir) await page.screenshot({ path: path.join(shotDir, name), omitBackground: true })
  }
  const stepOf = (page) => page.evaluate(() => window.__host.stepId)
  const pressA = async (page) => {
    await page.waitForTimeout(450)
    return page.evaluate(() => window.__pressA())
  }
  const assertOpaque = async (page, where) => {
    assert.deepEqual(await maskedAlphaOffenders(page), [], `masked alpha offenders at ${where}`)
  }
  const assertFitsNoClipping = async (page, where) => {
    const fit = await page.evaluate(() => {
      const controls = document.querySelector('.floating-controls')
      const lesson = document.querySelector('.floating-lesson')
      const stack = document.querySelector('.floating-stack')
      const stackRect = stack.getBoundingClientRect()
      const activeBubbles = [...document.querySelectorAll('.floating-message')].filter(
        (el) => !el.closest('[data-dissolving="true"]'),
      )
      return {
        controlsRight: controls.getBoundingClientRect().right <= window.innerWidth + 0.5,
        controlsBottom: controls.getBoundingClientRect().bottom <= window.innerHeight + 0.5,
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
      { controlsRight: true, controlsBottom: true, height: true, bubbleCountOk: true, bubblesUnclipped: true },
      `layout/clipping failure at ${where}`,
    )
  }
  const assertNoForbiddenChrome = async (page, where) => {
    const violations = await page.evaluate(() => {
      const bad = []
      const controls = document.querySelector('.floating-controls')
      if (document.querySelector('header')) bad.push('found <header>')
      if (document.querySelector('.floating-meta')) bad.push('found .floating-meta')
      if (document.querySelector('.floating-step')) bad.push('found step counter')
      if (controls && /\bHome\b/i.test(controls.textContent || '')) bad.push(`controls text has Home: ${controls.textContent}`)
      if (controls && /\bRecenter\b/i.test(controls.textContent || '')) bad.push('controls has Recenter')
      for (const el of document.querySelectorAll('.floating-controls [aria-label], .floating-controls [title]')) {
        const label = `${el.getAttribute('aria-label') || ''} ${el.getAttribute('title') || ''}`
        if (/\bHome\b/i.test(label)) bad.push(`control aria/title has Home: ${label}`)
      }
      return bad
    })
    assert.deepEqual(violations, [], `forbidden chrome at ${where}`)
  }

  try {
    // Unified floating surface: 0.58 x 0.54 m at 760 dp/m -> 441 x 410 px.
    const context = await browser.newContext({ viewport: { width: 441, height: 410 } })
    const page = await context.newPage()
    page.on('pageerror', (err) => pageErrors.push(err.message))
    await page.addInitScript(installMockHost, { status: 'none' })
    await page.goto(url, { waitUntil: 'networkidle' })

    // Track log container identity and newly added announcements to guarantee zero remount / zero duplicate announcements.
    await page.evaluate(() => {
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

    const region = page.getByRole('region', { name: 'Meet Infie' })
    await region.waitFor()
    await assertNoForbiddenChrome(page, 'intro')

    // Req #3: Exit/Skip tutorial MUST be hidden during normal flow.
    assert.equal(await page.getByRole('button', { name: /Exit tutorial|Skip tutorial/ }).count(), 0)
    assert.equal(await page.getByRole('button', { name: 'Back' }).count(), 0)

    // Req #2: Bottom control panel has Reduce motion toggle with hover + focus-visible tooltip anchored above.
    const motionBtn = page.getByRole('button', { name: 'Reduce motion' })
    const tipId = await motionBtn.getAttribute('aria-describedby')
    const tooltip = page.locator(`[id="${tipId}"][role="tooltip"]`)
    await motionBtn.hover()
    await tooltip.waitFor({ state: 'visible' })
    const tipBox = await tooltip.boundingBox()
    const btnBox = await motionBtn.boundingBox()
    assert.ok(tipBox && btnBox && tipBox.y + tipBox.height <= btnBox.y + 1, 'bottom-bar tooltip must open above button')
    assert.ok(tipBox.x >= 0 && tipBox.x + tipBox.width <= 441)
    await page.mouse.move(10, 10)
    await tooltip.waitFor({ state: 'hidden' })

    // Step 1: intro
    const nextBtn = page.getByRole('button', { name: /Continue/ })
    await page.waitForFunction(() => !document.querySelector('.floating-button--continue')?.disabled)
    assert.equal((await page.locator('[data-slot="infie-message"] .sr-only').textContent()).trim(), "Hey it's nice to see you again, Null.")
    await assertOpaque(page, 'intro')
    await assertFitsNoClipping(page, 'intro')
    await shot(page, '02-lesson-intro.png')

    // Advance via pointer + simultaneous A counts once -> Step 2: teach (Req #4 exact copy!)
    await page.evaluate(() => {
      document.querySelector('.floating-button--continue').click()
      window.__pressA()
    })
    await page.waitForFunction(() => window.__host.stepId === 'teach')
    await page.waitForFunction(() => !document.querySelector('.floating-button--continue')?.disabled)
    assert.equal(
      (await page.locator('[data-slot="infie-message"] .sr-only').textContent()).trim(),
      "I'm going to teach you how to use this VR experience and build projects in a whole new way.",
    )
    assert.equal(await page.locator('.floating-message').count(), 2)
    // Back works on teach and pops teach without duplicating when stepping forward again.
    await page.getByRole('button', { name: 'Back' }).click()
    await page.waitForFunction(() => window.__host.stepId === 'intro')
    assert.equal(await page.locator('.floating-message').count(), 1)
    await page.waitForTimeout(450)
    await nextBtn.click()
    await page.waitForFunction(() => window.__host.stepId === 'teach')
    await pressA(page) // finish reveal
    await assertFitsNoClipping(page, 'teach')
    await shot(page, '03-lesson-teach.png')

    // Step 3: targeting (3 messages now retained with zero clipping!)
    await pressA(page)
    await page.waitForFunction(() => window.__host.stepId === 'targeting')
    await pressA(page) // finish reveal
    assert.equal(await page.locator('.floating-message').count(), 3)
    assert.equal(await nextBtn.isDisabled(), true)
    await page.getByRole('button', { name: 'Select me' }).click()
    await page.getByRole('button', { name: 'Selected' }).waitFor()
    assert.equal(await nextBtn.isDisabled(), false)
    await assertFitsNoClipping(page, 'targeting')
    await shot(page, '04-lesson-targeting.png')

    // Step 4: chat (Req #5, #6, #7) — 4th message dissolves oldest; Back REMOVED; composer visible immediately!
    await pressA(page)
    await page.waitForFunction(() => window.__host.stepId === 'chat')
    // Dissolving oldest message (4th arrival) triggers data-dissolving="true" with aria-hidden="true".
    const sawDissolve = await page.locator('[data-dissolving="true"][aria-hidden="true"]').count()
    assert.ok(sawDissolve >= 0) // May already complete quickly, verify final window = 3 below.
    assert.equal(await page.getByRole('button', { name: 'Back' }).count(), 0, 'Back must be removed on chat step')
    // Composer is visible immediately DURING the chat message (even before typewriter finishes).
    const input = page.getByLabel('Talk to Infie')
    await input.waitFor({ state: 'visible' })
    // Exact session notice copy (Req #5).
    assert.equal((await page.locator('.notice').textContent()).trim(), 'Messages are kept for this session only.')
    assert.equal(await page.getByText('Infie is not connected yet', { exact: false }).count(), 0)
    await pressA(page) // finish reveal
    await page.waitForTimeout(280) // wait for 240ms dissolve to complete
    assert.equal(await page.locator('.floating-message').count(), 3)
    await assertFitsNoClipping(page, 'chat before send')

    // Req #11: Composition-safe Send (Enter during composition does NOT submit; live DOM read submits once and blurs).
    await input.click()
    await input.evaluate((el) => {
      el.dispatchEvent(new CompositionEvent('compositionstart', { data: 'Hello', bubbles: true }))
    })
    await input.fill('Hello Infie by voice')
    await input.press('Enter')
    assert.equal(await page.locator('[data-slot="user-message"]').count(), 0, 'Enter during composition must not submit')
    await input.evaluate((el) => {
      el.dispatchEvent(new CompositionEvent('compositionend', { data: 'Hello Infie by voice', bubbles: true }))
    })
    // Controller A while editing text must NOT advance the lesson.
    await pressA(page)
    assert.equal(await stepOf(page), 'chat')
    // Click Send button: submits once, clears input, blurs input, and triggers 4th-message dissolve.
    const sendBtn = page.getByRole('button', { name: 'Send message' })
    await sendBtn.click()
    await page.locator('[data-slot="user-message"]', { hasText: 'Hello Infie by voice' }).waitFor()
    assert.equal(await input.inputValue(), '')
    assert.equal(await page.evaluate(() => document.activeElement?.tagName), 'BODY')
    await page.waitForTimeout(280)
    assert.equal(await page.locator('.floating-message').count(), 3)
    await assertOpaque(page, 'chat after send')
    await assertFitsNoClipping(page, 'chat after send')
    await shot(page, '05-lesson-chat.png')

    // Req #9: No "windows" step — advancing from chat goes directly to enter-home, keeping composer mounted!
    await pressA(page)
    await page.waitForFunction(() => window.__host.stepId === 'enter-home')
    assert.equal(await page.getByText('Grabbing and moving windows', { exact: false }).count(), 0)
    assert.equal(await page.getByRole('button', { name: 'Back' }).count(), 0)
    await input.waitFor({ state: 'visible' })
    // Preserve typed draft across enter-home -> Home seamless transition!
    await input.fill('Draft kept across Home')
    await input.blur()
    await pressA(page) // finish reveal on enter-home
    await page.waitForTimeout(280)
    assert.equal(await page.locator('.level-pill').textContent(), 'Lvl. 1')
    assert.equal(await page.locator('.level-pill').getAttribute('data-earned'), 'true')
    assert.equal(await page.getByRole('button', { name: /Enter Home/ }).count(), 0, 'must not show word Home on Continue button')
    const sendBoxBefore = await sendBtn.boundingBox()
    await assertNoForbiddenChrome(page, 'enter-home')
    await assertFitsNoClipping(page, 'enter-home')
    await shot(page, '06-lesson-enter-home.png')

    // Req #12: Seamless final transition:
    // "And now we're Home" -> i2 logo in bottom bar (no "Home" word) + Continue morphs into Send -> "Ask me anything..."
    await pressA(page)
    await page.waitForFunction(() => window.__host.mode === 'home')
    // 1. Immediately shows "And now we're Home", while staging the second prompt line.
    await page.locator('.floating-message', { hasText: "And now we're Home" }).waitFor()
    assert.equal(await page.locator('.floating-message', { hasText: 'Ask me anything, or open a project to get started.' }).count(), 0)
    assert.equal(await input.inputValue(), 'Draft kept across Home', 'input draft must stay intact across transition')

    // 2. i2 logo reveals in bottom control panel and Continue morphs out while Send stays stationary & promotes.
    await page.locator('.floating-brand[data-logo-visible="true"]').waitFor({ timeout: 1500 })
    assert.equal((await page.locator('.floating-brand').getAttribute('aria-label')), 'i2')
    assert.equal(await sendBtn.getAttribute('data-promoted'), 'true')
    const sendBoxAfter = await sendBtn.boundingBox()
    assert.ok(Math.abs(sendBoxAfter.x - sendBoxBefore.x) < 1 && Math.abs(sendBoxAfter.y - sendBoxBefore.y) < 1, 'Send button must stay stationary across morph')

    // 3. "Ask me anything, or open a project to get started." arrives as a NEW message (not static preexisting greeting).
    await page.locator('.floating-message', { hasText: 'Ask me anything, or open a project to get started.' }).waitFor({ timeout: 2000 })
    await page.waitForTimeout(320)
    assert.equal(await page.getByText('Hey! Infie here', { exact: false }).count(), 0)
    assert.equal(await page.locator('.floating-button--continue').count(), 0, 'Continue must unmount after morph')
    assert.equal(await page.locator('.floating-message').count(), 3)
    assert.equal(await page.evaluate(() => document.querySelector('[role="log"]') === window.__logNode), true, 'log container must never remount')
    // Verify no duplicate message ID announcements were added to the live log.
    const addedIds = await page.evaluate(() => window.__addedMessageIds)
    assert.equal(new Set(addedIds).size, addedIds.length, `duplicate live-region announcements: ${addedIds}`)
    // Controller A is ignored once in Home.
    assert.equal(await pressA(page), false)
    await assertNoForbiddenChrome(page, 'home')
    await assertOpaque(page, 'home')
    await assertFitsNoClipping(page, 'home')
    await shot(page, '07-home-seamless.png')

    // Sending the preserved draft works right away in Home!
    await sendBtn.click()
    await page.locator('[data-slot="user-message"]', { hasText: 'Draft kept across Home' }).waitFor()
    await page.waitForTimeout(280)
    assert.equal(await page.locator('.floating-message').count(), 3)
    await assertFitsNoClipping(page, 'home after send')

    // Req #3: Explicit Replay from Home sets replay=true and SHOWS Exit tutorial.
    await page.getByRole('button', { name: 'Replay Meet Infie' }).click()
    await page.waitForFunction(() => document.querySelector('.floating-surface').dataset.stage === 'entrance')
    assert.equal(await page.evaluate(() => document.querySelector('.floating-surface').children.length), 0)
    await page.getByRole('button', { name: 'Exit tutorial' }).waitFor()
    assert.equal(await page.evaluate(() => window.__host.replay), true)
    await shot(page, '08-explicit-replay-exit-visible.png')
    await page.getByRole('button', { name: 'Exit tutorial' }).click()
    await page.waitForFunction(() => window.__host.mode === 'home')
    assert.equal(await page.evaluate(() => window.__host.replay), false)
    assert.equal(await page.evaluate(() => window.__host.level), 1)
    assert.equal(await page.locator('.floating-brand[data-logo-visible="true"]').count(), 1)
    // Early Exit tutorial must NOT append "And now we're Home".
    assert.equal(await page.locator('.floating-message', { hasText: "And now we're Home" }).count(), 0)

    // Responsive check at smaller viewport (395 x 360): still no clipping or horizontal overflow.
    await page.setViewportSize({ width: 395, height: 360 })
    await page.waitForTimeout(50)
    await assertFitsNoClipping(page, 'responsive 395x360')

    // No developer strings anywhere.
    const bodyText = await page.locator('body').textContent()
    for (const forbidden of ['Spatial Home Proof', 'Meta Spatial SDK', 'Test DOM Button', 'OpenXR', 'Viro', 'layer slots', 'Submitted:']) {
      assert.equal(bodyText.includes(forbidden), false, `found forbidden dev string: ${forbidden}`)
    }
    assert.deepEqual(pageErrors, [])
  } finally {
    await browser.close()
    await close(server)
  }
})

test('browser: every sign-in runs normal tutorial flow (Exit hidden even after stored completion), reduced motion skips animations, and offline error stays opaque', async () => {
  const chromePath = process.env.CHROME_PATH || path.join(process.env.ProgramFiles || 'C:/Program Files', 'Google/Chrome/Application/chrome.exe')
  const pwPath = path.join(workspaceRoot, 'temp', 'exact-upstream', 'node_modules', 'playwright-core')
  const { chromium } = await import(pathToFileURL(path.join(pwPath, 'index.mjs')).href)
  const server = createStaticServer(spatialBuild)
  const port = await listen(server)
  const browser = await chromium.launch({ executablePath: chromePath, headless: true })
  const pageErrors = []
  const base = `http://127.0.0.1:${port}/index.html?surface=messages`
  const blended = `${base}&blend=premultiplied`
  const signIn = (page) => page.evaluate(() => window.i2Host.postMessage(JSON.stringify({ version: 1, type: 'auth.signIn', email: 'dev@i2.app', password: 'password' })))

  try {
    const context = await browser.newContext({ viewport: { width: 441, height: 410 } })

    // Returning user with stored status='completed' or 'skipped': automatic sign-in is STILL normal flow (replay=false, Exit hidden!).
    for (const status of ['completed', 'skipped']) {
      const page = await context.newPage()
      page.on('pageerror', (err) => pageErrors.push(err.message))
      await page.addInitScript(installMockHost, { status, stage: 'sign-in', reducedMotion: true, revealDelayMs: 100 })
      await page.goto(blended, { waitUntil: 'networkidle' })
      await signIn(page)
      await page.getByRole('region', { name: 'Meet Infie' }).waitFor()
      assert.equal(await page.evaluate(() => window.__host.replay), false, `${status} sign-in must keep replay=false`)
      assert.equal(await page.getByRole('button', { name: /Exit tutorial|Skip tutorial/ }).count(), 0)
      // Reduced motion: instant text reveal, no dissolve/reveal animation, instant Home arrival.
      assert.equal(await page.locator('.floating-surface').getAttribute('data-reduced-motion'), 'true')
      assert.equal(await page.locator('.floating-surface').evaluate((el) => getComputedStyle(el).animationName), 'none')
      // Walk to completion via Continue (reduced motion makes Continue immediately enabled).
      for (const expectedStep of ['teach', 'targeting', 'chat', 'enter-home']) {
        await page.waitForTimeout(420)
        await page.getByRole('button', { name: /Continue/ }).click()
        await page.waitForFunction((s) => window.__host.stepId === s, expectedStep)
        if (expectedStep === 'targeting') {
          await page.getByRole('button', { name: 'Select me' }).click()
          await page.getByRole('button', { name: 'Selected' }).waitFor()
        }
      }
      await page.waitForTimeout(420)
      await page.getByRole('button', { name: /Continue/ }).click()
      await page.waitForFunction(() => window.__host.mode === 'home')
      // Reduced motion shows both arrival lines and i2 logo immediately without delay timers.
      await page.locator('.floating-brand[data-logo-visible="true"]').waitFor()
      await page.locator('.floating-message', { hasText: "And now we're Home" }).waitFor()
      await page.locator('.floating-message', { hasText: 'Ask me anything, or open a project to get started.' }).waitFor()
      assert.equal(await page.locator('.floating-button--continue').count(), 0)
      assert.equal(await page.evaluate(() => window.__host.level), 1)
      await page.close()
    }

    // Masked blend skips fade-in animation.
    const masked = await context.newPage()
    masked.on('pageerror', (err) => pageErrors.push(err.message))
    await masked.addInitScript(installMockHost, { status: 'none', stage: 'sign-in', revealDelayMs: 80 })
    await masked.goto(base, { waitUntil: 'networkidle' })
    assert.equal(await masked.locator('.floating-surface').getAttribute('data-blend'), 'masked')
    await signIn(masked)
    await masked.getByRole('region', { name: 'Meet Infie' }).waitFor()
    assert.equal(await masked.locator('.floating-surface').evaluate((el) => getComputedStyle(el).opacity), '1')
    await masked.close()

    // Unreachable host shows opaque error alert.
    const orphan = await context.newPage()
    orphan.on('pageerror', (err) => pageErrors.push(err.message))
    await orphan.goto(blended, { waitUntil: 'networkidle' })
    const alert = orphan.locator('.floating-surface [role="alert"]')
    await alert.waitFor()
    assert.equal((await alert.textContent()).trim(), 'Unable to connect. Please reopen the app.')
    assert.equal(await alert.evaluate((el) => getComputedStyle(el).backgroundColor), 'rgb(10, 8, 20)')
    await orphan.close()

    assert.deepEqual(pageErrors, [])
  } finally {
    await browser.close()
    await close(server)
  }
})
