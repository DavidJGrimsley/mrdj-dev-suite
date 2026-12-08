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
 * Installs a stateful mock of the native host. It mirrors HostSession and
 * MeetInfieState in SpatialHostLogic.kt: host-checked demo sign-in, the tutorial
 * entrance before anything is shown, and then the lesson after EVERY sign-in, whatever
 * was stored (a stored finish or skip makes it a replay: "Exit tutorial", no new
 * level). Home follows only the lesson's own end or Skip/Exit; Replay there runs the
 * entrance again and then the lesson. Host-owned steps and gates, first completion
 * awards level 1, and the controller's A is forwarded as input.continue only while the
 * lesson shows. Tests of Home itself start with mode: 'home'.
 */
function installMockHost({
  status = 'completed',
  level = status === 'completed' ? 1 : 0,
  reducedMotion = false,
  stage = 'ready',
  mode = 'meet-infie',
  replay = mode === 'meet-infie' && status !== 'none',
  revealDelayMs = 60,
} = {}) {
  const steps = ['intro', 'targeting', 'chat', 'windows', 'enter-home']
  const gateFor = { targeting: 'target' }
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
  const clearGates = () => { host.gates = { target: false, chat: false } }
  const goHome = () => { host.mode = 'home'; host.replay = false; host.stepId = 'intro'; clearGates() }
  const snapshot = () => JSON.stringify({
    version: 1,
    type: 'state.snapshot',
    context: { depth: 'home' },
    session: { ...session },
    experience: { ...host, gates: { ...host.gates } },
    messages,
  })
  const publish = () => { const snap = snapshot(); queueMicrotask(() => window.i2Host.onmessage?.({ data: snap })) }
  window.__posted = []
  window.__entrances = []
  window.__host = host
  window.__session = session
  window.__setFailNextPost = (v) => { failNext = v }
  window.__publish = publish
  // The native host forwards a rising-edge A press only while the lesson's messages show.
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
              // EntranceKind: every sign-in flies the tutorial entrance into the lesson.
              window.__entrances.push('tutorial')
              session.stage = 'entrance'
              setTimeout(() => { session.stage = 'ready'; publish() }, revealDelayMs)
            }
          }
          break
        case 'chat.submit':
          if (!lesson || host.stepId === 'chat') {
            messages.push({ id: nextId++, role: 'user', text: cmd.text })
            if (lesson) host.gates.chat = true
          }
          break
        case 'onboarding.next': {
          const gate = gateFor[host.stepId]
          if (lesson && (!gate || host.gates[gate]) && index < steps.length - 1) host.stepId = steps[index + 1]
          break
        }
        case 'onboarding.back':
          if (lesson && index > 0) host.stepId = steps[index - 1]
          break
        case 'onboarding.target':
          if (lesson && host.stepId === 'targeting') host.gates.target = true
          break
        case 'onboarding.complete':
          if (lesson && host.stepId === 'enter-home') {
            if (host.status !== 'completed') { host.status = 'completed'; host.level = 1 }
            goHome()
          }
          break
        case 'onboarding.skip':
          if (lesson) {
            if (host.status === 'none') host.status = 'skipped'
            goHome()
          }
          break
        case 'onboarding.replay':
          // Replay is the whole tutorial again: its entrance, then the lesson.
          if (!lesson) {
            host.mode = 'meet-infie'; host.replay = true; host.stepId = 'intro'; clearGates()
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
 * Records every start of the main panel's one-time fade (data-reveal turning "true")
 * with the animation applied at that moment, so tests do not race the 0.6 s fade.
 */
function trackReveals() {
  window.__reveals = []
  new MutationObserver((records) => {
    for (const record of records) {
      const el = record.target
      if (el.dataset.reveal === 'true' && record.oldValue !== 'true') {
        window.__reveals.push(getComputedStyle(el).animationName)
      }
    }
  }).observe(document, { subtree: true, attributes: true, attributeFilter: ['data-reveal'], attributeOldValue: true })
}

/**
 * The messages panel uses MASKED alpha: transparent pixels are cut out and there is
 * no partial alpha. Lists anything drawn that would not come out as intended: a
 * translucent fill, or a translucent border on a cut-out backdrop, a glow, a faded
 * element, or text with no opaque fill behind it.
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
      if (style.display === 'none' || el.closest('.sr-only')) continue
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

test('spatial contracts enforce bounds and reject malformed inputs', () => {
  assert.deepEqual(parsePanelMessage(JSON.stringify({ version: 1, type: 'panel.ready' })), {
    version: 1,
    type: 'panel.ready',
  })
  assert.equal(parsePanelMessage(JSON.stringify({ version: 1, type: 'chat.submit', text: 'x'.repeat(CHAT_TEXT_MAX_CHARS + 1) })), null)
  const experience = {
    mode: 'home',
    stepId: 'intro',
    status: 'completed',
    level: 1,
    replay: false,
    reducedMotion: false,
    gates: { target: false, chat: false },
  }
  const session = { stage: 'ready', rejected: false }
  assert.equal(parseHostSnapshot(JSON.stringify({
    version: 1,
    type: 'state.snapshot',
    context: { depth: 'home' },
    session,
    experience,
    messages: Array.from({ length: CHAT_MESSAGE_MAX_COUNT }, (_, i) => ({ id: i + 1, role: 'user', text: 'ok' })),
  }))?.messages.length, CHAT_MESSAGE_MAX_COUNT)
  // A snapshot without onboarding state, or with onboarding posing as a depth, is rejected.
  assert.equal(parseHostSnapshot(JSON.stringify({
    version: 1, type: 'state.snapshot', context: { depth: 'home' }, messages: [],
  })), null)
  assert.equal(parseHostSnapshot(JSON.stringify({
    version: 1, type: 'state.snapshot', context: { depth: 'meet-infie' }, experience, messages: [],
  })), null)
  assert.equal(parsePanelMessage(JSON.stringify({ version: 1, type: 'onboarding.step', stepId: 'enter-home' })), null)
  // Sign-in state is required and exact; sign-in messages carry only email and password.
  const base = { version: 1, type: 'state.snapshot', context: { depth: 'home' }, session, experience, messages: [] }
  assert.deepEqual(parseHostSnapshot(JSON.stringify(base))?.session, session)
  for (const bad of [
    { ...base, session: undefined },
    { ...base, session: { stage: 'signed-in', rejected: false } },
    { ...base, session: { stage: 'ready' } },
    { ...base, session: { ...session, user: 'dev@i2.app' } },
  ]) {
    assert.equal(parseHostSnapshot(JSON.stringify(bad)), null)
  }
  assert.deepEqual(
    parsePanelMessage(JSON.stringify({ version: 1, type: 'auth.signIn', email: 'dev@i2.app', password: 'password' })),
    { version: 1, type: 'auth.signIn', email: 'dev@i2.app', password: 'password' },
  )
  assert.equal(parsePanelMessage(JSON.stringify({ version: 1, type: 'auth.signIn', email: 'dev@i2.app' })), null)
  assert.equal(parsePanelMessage(JSON.stringify({ version: 1, type: 'auth.signIn', email: 'a', password: 'p', remember: true })), null)
  assert.equal(parsePanelMessage(JSON.stringify({ version: 1, type: 'auth.signUp' })), null)
  // The forced recenter gate is gone from the contract.
  assert.equal(parseHostSnapshot(JSON.stringify({ ...base, experience: { ...experience, gates: { recenter: false, target: false, chat: false } } })), null)
  assert.equal(parseHostSnapshot(JSON.stringify({ ...base, experience: { ...experience, stepId: 'facing' } })), null)
  // Controller input from the host is exact and is never a panel command.
  assert.deepEqual(parseHostInput(JSON.stringify({ version: 1, type: 'input.continue' })), { version: 1, type: 'input.continue' })
  for (const bad of [
    { version: 2, type: 'input.continue' },
    { version: 1, type: 'input.continue', button: 'A' },
    { version: 1, type: 'input.back' },
  ]) {
    assert.equal(parseHostInput(JSON.stringify(bad)), null)
  }
  assert.equal(parseHostInput('not json'), null)
  assert.equal(parsePanelMessage(JSON.stringify({ version: 1, type: 'input.continue' })), null)
  assert.equal(parseHostSnapshot(JSON.stringify({ version: 1, type: 'input.continue' })), null)
})

test('browser: spatial panel fonts, typed bridge, draft preservation, and debug gate', async () => {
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
  try {
    const context = await browser.newContext({ viewport: { width: 532, height: 395 } })

    // 1. Missing bridge shows error alert and disables composer
    const noBridgePage = await context.newPage()
    noBridgePage.on('pageerror', (err) => pageErrors.push(err.message))
    await noBridgePage.goto(`http://127.0.0.1:${port}/index.html`, { waitUntil: 'networkidle' })
    const alertText = await noBridgePage.locator('[role="alert"]').textContent()
    assert.match(alertText, /Unable to connect/)
    assert.equal(await noBridgePage.getByRole('button', { name: 'Recenter' }).isDisabled(), true)
    // The entrance is sign-in; it cannot be submitted without the host.
    assert.equal(await noBridgePage.getByRole('region', { name: 'Sign in' }).count(), 1)
    assert.equal(await noBridgePage.getByRole('button', { name: /Sign In/ }).isDisabled(), true)
    assert.equal(await noBridgePage.getByLabel('Talk to Infie').count(), 0)

    // 2. Without debugMode=1, ?debug=1 and Alt+Shift+D cannot reveal DebugInstrumentPanel
    await noBridgePage.goto(`http://127.0.0.1:${port}/index.html?debug=1`, { waitUntil: 'networkidle' })
    await noBridgePage.keyboard.press('Alt+Shift+D')
    assert.equal(await noBridgePage.locator('[aria-label="Debug diagnostics"]').count(), 0)

    // 3. Connected bridge with ?debugMode=1: fonts, round-trip, draft preservation, debug toggle
    const page = await context.newPage()
    page.on('pageerror', (err) => pageErrors.push(err.message))
    await page.addInitScript(installMockHost, { status: 'completed', mode: 'home' })
    await page.goto(`http://127.0.0.1:${port}/index.html?debugMode=1`, { waitUntil: 'networkidle' })

    // Verify fonts loaded
    const fonts = await page.evaluate(async () => {
      await document.fonts.ready
      return [...document.fonts].filter((f) => f.status === 'loaded').map((f) => `${f.family}:${f.weight}`)
    })
    assert.ok(fonts.some((f) => f.startsWith('Space Grotesk:500')), `Missing Space Grotesk 500 in ${fonts}`)
    assert.ok(fonts.some((f) => f.startsWith('Space Grotesk:700')), `Missing Space Grotesk 700 in ${fonts}`)
    assert.ok(fonts.some((f) => f.startsWith('Rounded Mplus 1c:400')), `Missing Rounded Mplus 1c 400 in ${fonts}`)

    // Focus indicator + submit round-trip blurs input after send
    const input = page.getByPlaceholder(/Talk to Infie/)
    await input.click()
    assert.equal(await page.locator('.spatial-panel').getAttribute('data-focused'), 'true')
    await input.fill('Hello Infie from test')
    await input.press('Enter')
    await page.getByText('Hello Infie from test').waitFor({ timeout: 4000 })
    assert.equal(await input.inputValue(), '')
    assert.equal(await page.evaluate(() => document.activeElement?.tagName), 'BODY')

    // Bridge throw preserves draft and surfaces error notice
    await input.fill('Keep my draft on error')
    await page.evaluate(() => window.__setFailNextPost(true))
    await page.getByRole('button', { name: 'Send message' }).click()
    assert.equal(await input.inputValue(), 'Keep my draft on error')
    assert.match(await page.locator('[role="alert"]').textContent(), /Unable to send/)

    // Recenter command
    await page.getByRole('button', { name: 'Recenter' }).click()
    const postedTypes = await page.evaluate(() => window.__posted.map((s) => JSON.parse(s).type))
    assert.ok(postedTypes.includes('panel.ready'))
    assert.ok(postedTypes.includes('chat.submit'))
    assert.ok(postedTypes.includes('layout.recenter'))

    // Debug panel hidden by default, toggled by Alt+Shift+D under debugMode=1
    assert.equal(await page.locator('[aria-label="Debug diagnostics"]').count(), 0)
    await page.keyboard.press('Alt+Shift+D')
    await page.locator('[aria-label="Debug diagnostics"]').waitFor({ state: 'visible' })

    // Home after completion: level, replay entry, and no lesson controls.
    assert.equal(await page.locator('.level-pill').textContent(), 'Lvl. 1')
    assert.equal(await page.getByRole('button', { name: 'Replay Meet Infie' }).count(), 1)
    assert.equal(await page.getByRole('button', { name: 'Skip tutorial' }).count(), 0)
    assert.deepEqual(pageErrors, [])
  } finally {
    await browser.close()
    await close(server)
  }
})

test('browser: Meet Infie floating messages complete by pointer and controller A, skip, replay, and keep typing and motion safe', async () => {
  const chromePath = process.env.CHROME_PATH || path.join(process.env.ProgramFiles || 'C:/Program Files', 'Google/Chrome/Application/chrome.exe')
  const pwPath = path.join(workspaceRoot, 'temp', 'exact-upstream', 'node_modules', 'playwright-core')
  const { chromium } = await import(pathToFileURL(path.join(pwPath, 'index.mjs')).href)
  const server = createStaticServer(spatialBuild)
  const port = await listen(server)
  const browser = await chromium.launch({ executablePath: chromePath, headless: true })
  const pageErrors = []
  const url = `http://127.0.0.1:${port}/index.html?surface=messages&blend=premultiplied`
  const posted = async (page) => page.evaluate(() => window.__posted.map((raw) => JSON.parse(raw).type))
  const shotDir = process.env.SPATIAL_SHOT_DIR
  const shot = async (page, name) => {
    if (shotDir) await page.screenshot({ path: path.join(shotDir, name), omitBackground: true })
  }
  const stepOf = (page) => page.evaluate(() => window.__host.stepId)
  // The panel treats two continues within 400 ms as one press, so space presses like a person.
  const pressA = async (page) => {
    await page.waitForTimeout(450)
    return page.evaluate(() => window.__pressA())
  }
  const assertOpaque = async (page, where) => {
    assert.deepEqual(await maskedAlphaOffenders(page), [], `masked alpha offenders at ${where}`)
  }
  const assertFits = async (page, where) => {
    const fit = await page.evaluate(() => {
      const meta = document.querySelector('.floating-meta')
      const nav = document.querySelector('.floating-nav')
      const lesson = document.querySelector('.floating-lesson')
      return {
        meta: meta.getBoundingClientRect().right <= window.innerWidth,
        nav: [...nav.children].every((el) => el.getBoundingClientRect().right <= window.innerWidth),
        height: lesson.scrollHeight <= window.innerHeight,
        // No message is cut off at the top of the stack.
        messages: (() => {
          const stack = document.querySelector('.floating-stack').getBoundingClientRect()
          return [...document.querySelectorAll('.floating-message')].every((el) => {
            const r = el.getBoundingClientRect()
            return r.top >= stack.top - 0.5 && r.bottom <= stack.bottom + 0.5
          })
        })(),
      }
    })
    assert.deepEqual(fit, { meta: true, nav: true, height: true, messages: true }, `layout overflow at ${where}`)
  }
  try {
    // The messages panel: 0.52 x 0.42 m at 760 dp per meter.
    const context = await browser.newContext({ viewport: { width: 395, height: 319 } })

    // First run: the full lesson by pointer and by the controller's A.
    const page = await context.newPage()
    page.on('pageerror', (err) => pageErrors.push(err.message))
    await page.addInitScript(installMockHost, { status: 'none' })
    await page.goto(url, { waitUntil: 'networkidle' })
    assert.equal(await page.evaluate(() => document.documentElement.dataset.surface), 'messages')
    const lesson = page.getByRole('region', { name: 'Meet Infie' })
    await lesson.waitFor()
    // Independent messages, no panel chrome: no header, brand, or Home.
    assert.equal(await page.locator('header').count(), 0)
    assert.equal(await page.locator('.spatial-panel').count(), 0)
    assert.equal(await page.getByText('Hey! Infie here', { exact: false }).count(), 0)
    assert.match(await page.locator('.floating-step').textContent(), /Meet Infie · 1 of 5/)
    assert.equal(await page.getByRole('button', { name: 'Back' }).count(), 0)
    assert.equal(await page.getByRole('button', { name: 'Skip tutorial' }).count(), 1)
    // Screen readers get the whole line at once while it reveals.
    const intro = "Hey it's nice to see you again, Null."
    assert.equal((await page.locator('[role="status"]').first().textContent()).trim(), intro)
    assert.equal(await page.getByText("I'm your orchestrator", { exact: false }).count(), 0)
    assert.equal(await page.locator('[data-slot="infie-message"]').count(), 1)
    // Like desktop, Continue appears once the (short) opening line has revealed on its own.
    const next = page.getByRole('button', { name: /Continue/ })
    await next.waitFor()
    assert.equal((await page.locator('[data-revealed-text]').textContent()).trim(), intro)
    assert.equal(await stepOf(page), 'intro')
    // Continue shows the Quest A button and says so to screen readers.
    assert.equal(await next.locator('.a-badge').textContent(), 'A')
    assert.equal(await next.getAttribute('aria-describedby'), 'floating-a-hint')
    assert.match(await page.locator('#floating-a-hint').textContent(), /press A on the right controller/)
    await assertOpaque(page, 'intro')
    await assertFits(page, 'intro')
    await shot(page, '10-messages-intro.png')

    // A advances exactly like the visible button. A click and an A press together count once.
    await page.evaluate(() => {
      document.querySelector('.floating-button--continue').click()
      window.__pressA()
    })
    await page.waitForFunction(() => window.__host.stepId === 'targeting')
    assert.equal((await posted(page)).filter((type) => type === 'onboarding.next').length, 1)
    // There is no recenter step or gate; Recenter stays available as a control.
    assert.equal(await page.getByText('use Recenter', { exact: false }).count(), 0)
    await page.getByRole('button', { name: 'Recenter' }).click()
    assert.ok((await posted(page)).includes('layout.recenter'))
    assert.equal(await stepOf(page), 'targeting')

    // Targeting: Continue and A both wait for the target to be selected by pointer.
    // A press during a longer line's reveal finishes the text first, without continuing.
    await page.locator('[data-slot="infie-message"]', { hasText: 'Point at the glowing button' }).waitFor()
    assert.equal(await page.getByRole('button', { name: /Continue/ }).count(), 0)
    assert.equal(await pressA(page), true)
    await next.waitFor()
    assert.equal(await stepOf(page), 'targeting')
    assert.equal(await next.isDisabled(), true)
    await pressA(page)
    assert.equal(await stepOf(page), 'targeting')
    await page.getByRole('button', { name: 'Select me' }).click()
    await page.getByRole('button', { name: 'Selected' }).waitFor()
    assert.equal(await next.isDisabled(), false)
    await assertOpaque(page, 'targeting selected')
    await assertFits(page, 'targeting')
    await shot(page, '11-messages-target.png')

    // Back keeps the earned gate; the pointer Continue returns.
    await page.getByRole('button', { name: 'Back' }).click()
    await page.waitForFunction(() => window.__host.stepId === 'intro')
    await page.locator('.floating-step', { hasText: '1 of 5' }).waitFor()
    await next.waitFor()
    await page.waitForTimeout(450)
    await next.click()
    await page.getByRole('button', { name: 'Selected' }).waitFor()
    // The target only shows once the line is revealed, so this A press continues.
    await pressA(page)
    await page.waitForFunction(() => window.__host.stepId === 'chat')

    // Chat: the composer works with the headset keyboard; A never interrupts typing.
    await page.locator('[data-slot="infie-message"]', { hasText: 'Here you can talk with me about whatever you want' }).waitFor()
    // The composer appears once the line has revealed on its own.
    const input = page.getByLabel('Talk to Infie')
    await input.click()
    assert.equal(await stepOf(page), 'chat')
    await input.fill('Hi from the lesson')
    await pressA(page)
    assert.equal(await stepOf(page), 'chat')
    assert.equal(await input.inputValue(), 'Hi from the lesson')
    assert.equal(await page.evaluate(() => document.activeElement?.getAttribute('aria-label')), 'Talk to Infie')
    await input.press('Enter')
    await page.getByText('Hi from the lesson').waitFor()
    assert.equal(await page.evaluate(() => document.activeElement?.tagName), 'BODY')
    assert.match(await lesson.textContent(), /Infie is not connected yet/)
    await assertOpaque(page, 'chat')
    await assertFits(page, 'chat')
    await shot(page, '12-messages-chat.png')
    // A host-driven step change ends any edit in progress.
    await input.click()
    await page.evaluate(() => { window.__host.stepId = 'windows'; window.__publish() })
    await page.locator('[data-slot="infie-message"]', { hasText: "Grabbing and moving windows isn't available yet." }).waitFor()
    assert.equal(await page.evaluate(() => document.activeElement?.tagName), 'BODY')
    const windowsText = await lesson.textContent()
    // Earlier lines stay above as dimmed history, like desktop, as far as they fit.
    await next.waitFor()
    assert.ok((await page.locator('[data-slot="infie-message-history"]').count()) >= 1)
    assert.ok((await page.locator('[data-slot="infie-message-history"]').last().textContent()).includes('Here you can talk with me'))
    assert.doesNotMatch(windowsText, /grabbed|moved it|you did it/i)
    assert.equal(await page.getByLabel('Talk to Infie').count(), 0)
    await next.waitFor()
    await pressA(page)
    await page.waitForFunction(() => window.__host.stepId === 'enter-home')

    // Enter Home: B21 with the first level; A finishes the lesson, then the host shows Home.
    await page.locator('[data-slot="infie-message"]', { hasText: "There's your first level." }).waitFor()
    await pressA(page)
    const enterHome = page.getByRole('button', { name: /Enter Home/ })
    await enterHome.waitFor()
    assert.equal(await enterHome.locator('.a-badge').textContent(), 'A')
    assert.equal(await page.locator('.level-pill').textContent(), 'Lvl. 1')
    assert.equal(await page.locator('.level-pill').getAttribute('data-earned'), 'true')
    await assertOpaque(page, 'enter-home')
    await assertFits(page, 'enter-home')
    await shot(page, '13-messages-enter-home.png')
    await pressA(page)
    await page.waitForFunction(() => window.__host.mode === 'home')
    assert.equal(await page.evaluate(() => window.__host.status), 'completed')
    assert.ok((await posted(page)).includes('onboarding.complete'))
    // Once Home shows, this surface draws nothing and A is no longer forwarded.
    await lesson.waitFor({ state: 'detached' })
    assert.equal(await page.evaluate(() => document.querySelector('.floating-surface').children.length), 0)
    assert.equal(await pressA(page), false)

    // A later sign-in after completion runs the lesson again, as a replay: Exit tutorial,
    // level kept, and A still continues.
    const replayPage = await context.newPage()
    replayPage.on('pageerror', (err) => pageErrors.push(err.message))
    await replayPage.addInitScript(installMockHost, { status: 'completed', reducedMotion: true })
    await replayPage.goto(url, { waitUntil: 'networkidle' })
    await replayPage.getByRole('button', { name: 'Exit tutorial' }).waitFor()
    assert.equal(await replayPage.evaluate(() => window.__host.mode), 'meet-infie')
    assert.equal(await replayPage.evaluate(() => window.__host.replay), true)
    assert.equal(await replayPage.getByRole('button', { name: 'Skip tutorial' }).count(), 0)
    // Reduced motion: the whole line and Continue appear at once, with no animation.
    assert.equal((await replayPage.locator('[data-revealed-text]').textContent()).trim(), intro)
    await replayPage.getByRole('button', { name: /Continue/ }).waitFor()
    assert.equal(await replayPage.locator('.floating-surface').getAttribute('data-reduced-motion'), 'true')
    assert.equal(await replayPage.locator('.floating-message').first().evaluate((el) => getComputedStyle(el).animationName), 'none')
    const toggle = replayPage.getByRole('button', { name: 'Reduce motion' })
    assert.equal(await toggle.getAttribute('aria-pressed'), 'true')
    await toggle.click()
    await replayPage.waitForFunction(() => document.querySelector('.floating-surface').dataset.reducedMotion === 'false')
    const prefs = await replayPage.evaluate(() => window.__posted.map((raw) => JSON.parse(raw)).filter((m) => m.type === 'prefs.reducedMotion'))
    assert.deepEqual(prefs, [{ version: 1, type: 'prefs.reducedMotion', value: 'motion' }])
    await replayPage.getByRole('button', { name: 'Exit tutorial' }).click()
    await replayPage.waitForFunction(() => window.__host.mode === 'home')
    assert.equal(await replayPage.evaluate(() => JSON.stringify({ status: window.__host.status, level: window.__host.level })), JSON.stringify({ status: 'completed', level: 1 }))

    // Skip on first run: Home at level 0.
    const skipPage = await context.newPage()
    skipPage.on('pageerror', (err) => pageErrors.push(err.message))
    await skipPage.addInitScript(installMockHost, { status: 'none' })
    await skipPage.goto(url, { waitUntil: 'networkidle' })
    await skipPage.getByRole('button', { name: 'Skip tutorial' }).click()
    await skipPage.waitForFunction(() => window.__host.mode === 'home')
    assert.equal(await skipPage.evaluate(() => JSON.stringify({ status: window.__host.status, level: window.__host.level })), JSON.stringify({ status: 'skipped', level: 0 }))
    await skipPage.locator('.floating-lesson').waitFor({ state: 'detached' })

    // A later sign-in after that skip runs the lesson again too, as a replay that A continues.
    const afterSkip = await context.newPage()
    afterSkip.on('pageerror', (err) => pageErrors.push(err.message))
    await afterSkip.addInitScript(installMockHost, { status: 'skipped' })
    await afterSkip.goto(url, { waitUntil: 'networkidle' })
    await afterSkip.getByRole('button', { name: 'Exit tutorial' }).waitFor()
    assert.equal(await afterSkip.evaluate(() => window.__host.mode), 'meet-infie')
    assert.equal(await afterSkip.evaluate(() => window.__pressA()), true)

    // No developer-facing copy in any lesson step.
    const lessonCopy = windowsText + (await page.locator('body').textContent())
    for (const forbidden of ['Spatial Home Proof', 'Meta Spatial SDK', 'OpenXR', 'Viro', 'layer slots', 'Submitted:']) {
      assert.equal(lessonCopy.includes(forbidden), false)
    }
    assert.deepEqual(pageErrors, [])
  } finally {
    await browser.close()
    await close(server)
  }
})

/**
 * Records every state the main panel shows (stage and experience), tagged with whether
 * the lesson had been ended (onboarding.complete or onboarding.skip posted) by then, so a
 * test can prove Home never appears after sign-in before the lesson ends.
 */
function trackMainFrames() {
  window.__mainFrames = []
  const record = () => {
    const panel = document.querySelector('.spatial-panel')
    if (!panel) return
    const ended = (window.__posted || []).some((raw) => /"onboarding\.(complete|skip)"/.test(raw))
    const frame = `${panel.dataset.stage}:${panel.dataset.experience}:${ended ? 'after-end' : 'before-end'}`
    if (window.__mainFrames.at(-1) !== frame) window.__mainFrames.push(frame)
  }
  document.addEventListener('DOMContentLoaded', () => {
    new MutationObserver(record).observe(document.body, { subtree: true, childList: true, attributes: true })
    record()
  })
}

test('browser: sign-in entrance is prefilled, explains account creation, and always runs the lesson before Home, even after a stored finish or skip', async () => {
  const chromePath = process.env.CHROME_PATH || path.join(process.env.ProgramFiles || 'C:/Program Files', 'Google/Chrome/Application/chrome.exe')
  const pwPath = path.join(workspaceRoot, 'temp', 'exact-upstream', 'node_modules', 'playwright-core')
  const { chromium } = await import(pathToFileURL(path.join(pwPath, 'index.mjs')).href)
  const server = createStaticServer(spatialBuild)
  const port = await listen(server)
  const browser = await chromium.launch({ executablePath: chromePath, headless: true })
  const pageErrors = []
  const url = `http://127.0.0.1:${port}/index.html`
  const shotDir = process.env.SPATIAL_SHOT_DIR
  const shot = async (page, name) => {
    if (shotDir) await page.screenshot({ path: path.join(shotDir, name) })
  }
  try {
    const context = await browser.newContext({ viewport: { width: 532, height: 395 } })
    const page = await context.newPage()
    page.on('pageerror', (err) => pageErrors.push(err.message))
    await page.addInitScript(installMockHost, { status: 'completed', stage: 'sign-in', revealDelayMs: 400 })
    await page.addInitScript(trackReveals)
    await page.addInitScript(trackMainFrames)
    await page.goto(url, { waitUntil: 'networkidle' })

    // Entrance: the prototype's sign-in copy, prefilled with the demo account.
    const signIn = page.getByRole('region', { name: 'Sign in' })
    await signIn.waitFor()
    assert.equal(await page.locator('.spatial-panel').getAttribute('data-stage'), 'sign-in')
    for (const copy of ['Infinite Intelligence', 'Welcome back', 'new to i2?', 'Create an account']) {
      assert.ok((await signIn.textContent()).includes(copy), `missing ${copy}`)
    }
    assert.match(await signIn.textContent(), /Demo account prefilled\. Sign-in is checked on this headset only\./)
    const email = page.getByLabel('Email address')
    const password = page.getByLabel('Password')
    assert.equal(await email.inputValue(), 'dev@i2.app')
    assert.equal(await password.inputValue(), 'password')
    assert.equal(await password.getAttribute('type'), 'password')
    // No lesson, Home, or Infie speech before sign-in.
    assert.equal(await page.getByRole('region', { name: 'Meet Infie' }).count(), 0)
    assert.equal(await page.getByLabel('Talk to Infie').count(), 0)
    assert.equal(await page.locator('header').count(), 0)
    // The whole view fits the 0.70 m panel.
    assert.equal(await page.evaluate(() => {
      const auth = document.querySelector('.auth')
      return auth.scrollHeight <= auth.clientHeight && auth.scrollWidth <= auth.clientWidth
    }), true)
    await shot(page, '01-sign-in-prefilled.png')

    // Create an account: another view explains accounts start in the desktop app.
    await page.getByRole('button', { name: 'Create an account' }).click()
    const create = page.getByRole('region', { name: 'Create an account' })
    await create.waitFor()
    assert.match(await create.textContent(), /Accounts are created in the i2 desktop app\./)
    assert.match(await create.textContent(), /Create yours there first, then come back here to sign in\./)
    assert.equal(await page.getByLabel('Password').count(), 0)
    const postedBefore = await page.evaluate(() => window.__posted.map((raw) => JSON.parse(raw).type))
    assert.equal(postedBefore.includes('auth.signIn'), false)
    await shot(page, '02-create-account-desktop.png')
    await page.getByRole('button', { name: 'Back to sign in' }).click()
    await signIn.getByRole('button', { name: /Sign In/ }).waitFor()
    assert.equal(await page.getByLabel('Email address').inputValue(), 'dev@i2.app')

    // A wrong password is refused by the host with the prototype's generic error.
    await page.getByLabel('Password').fill('wrong')
    await page.getByRole('button', { name: /Sign In/ }).click()
    const alert = page.locator('.auth-error[role="alert"]')
    await alert.waitFor()
    assert.equal((await alert.textContent()).trim(), 'Invalid email or password.')
    assert.equal(await page.getByLabel('Password').getAttribute('aria-invalid'), 'true')
    assert.equal(await page.evaluate(() => window.__session.stage), 'sign-in')
    assert.equal(await page.evaluate(() => document.activeElement?.tagName), 'BODY')
    assert.equal(await page.evaluate(() => document.querySelector('.auth').scrollHeight <= document.querySelector('.auth').clientHeight), true)
    await shot(page, '03-sign-in-rejected.png')
    // Lesson commands are refused before sign-in.
    await page.evaluate(() => window.i2Host.postMessage(JSON.stringify({ version: 1, type: 'onboarding.next' })))
    assert.equal(await page.evaluate(() => JSON.stringify({ mode: window.__host.mode, stepId: window.__host.stepId, status: window.__host.status })), JSON.stringify({ mode: 'meet-infie', stepId: 'intro', status: 'completed' }))
    assert.deepEqual(await page.evaluate(() => window.__entrances), [])
    // Editing clears the error, as in the prototype.
    await page.getByLabel('Password').fill('password')
    assert.equal(await alert.count(), 0)

    // Sign in after an earlier completion (the user's device state): the panel hides for
    // the tutorial entrance, and then the lesson runs again as a replay. Never Home.
    await page.getByRole('button', { name: /Sign In/ }).click()
    await page.waitForFunction(() => document.querySelector('.spatial-panel').dataset.stage === 'entrance')
    assert.equal(await page.locator('.spatial-panel').evaluate((el) => getComputedStyle(el).opacity), '0')
    const signInMessages = await page.evaluate(() => window.__posted.map((raw) => JSON.parse(raw)).filter((m) => m.type === 'auth.signIn'))
    assert.deepEqual(signInMessages.at(-1), { version: 1, type: 'auth.signIn', email: 'dev@i2.app', password: 'password' })
    await page.waitForFunction(() => document.querySelector('.spatial-panel').dataset.stage === 'ready')
    assert.equal(await page.locator('.spatial-panel').getAttribute('data-experience'), 'meet-infie')
    assert.deepEqual(await page.evaluate(() => window.__entrances), ['tutorial'])
    // The lesson shows as the floating messages; this panel shows no Home or chat meanwhile.
    await page.getByText('Meet Infie is showing beside Infie.').waitFor()
    assert.equal(await page.getByText('Hey! Infie here', { exact: false }).count(), 0)
    assert.equal(await page.getByLabel('Talk to Infie').count(), 0)
    assert.deepEqual(await page.evaluate(() => window.__reveals), [])
    assert.equal(await page.evaluate(() => JSON.stringify({ status: window.__host.status, level: window.__host.level, replay: window.__host.replay })), JSON.stringify({ status: 'completed', level: 1, replay: true }))
    // The lesson runs to its end (as the messages page drives it); only then does Home fade in.
    await page.waitForTimeout(300)
    assert.equal(await page.locator('.spatial-panel').getAttribute('data-experience'), 'meet-infie')
    for (const type of ['onboarding.next', 'onboarding.target', 'onboarding.next', 'onboarding.next', 'onboarding.next', 'onboarding.complete']) {
      await page.evaluate((t) => window.i2Host.postMessage(JSON.stringify({ version: 1, type: t })), type)
    }
    await page.getByText('Hey! Infie here', { exact: false }).waitFor()
    assert.equal(await page.locator('.spatial-panel').getAttribute('data-experience'), 'home')
    await page.waitForFunction(() => window.__reveals.length === 1)
    assert.deepEqual(await page.evaluate(() => window.__reveals), ['panel-reveal'])
    assert.equal(await page.locator('.depth').textContent(), 'Home')
    assert.equal(await page.locator('.level-pill').textContent(), 'Lvl. 1')
    await page.getByLabel('Talk to Infie').waitFor()
    // Finishing a replay stores nothing new: still completed at level 1.
    assert.equal(await page.evaluate(() => JSON.stringify({ status: window.__host.status, level: window.__host.level, replay: window.__host.replay })), JSON.stringify({ status: 'completed', level: 1, replay: false }))
    // Home never showed between sign-in and the lesson's end.
    const mainFrames = await page.evaluate(() => window.__mainFrames)
    assert.equal(mainFrames.some((f) => f.startsWith('ready:home:before-end')), false, JSON.stringify(mainFrames))
    assert.ok(mainFrames.includes('ready:meet-infie:before-end'), JSON.stringify(mainFrames))
    // The fade runs once and then clears, so Home settles fully shown.
    await page.waitForFunction(() => {
      const panel = document.querySelector('.spatial-panel')
      return panel.dataset.reveal === 'false' && getComputedStyle(panel).opacity === '1'
    })
    assert.equal(await page.locator('.spatial-panel').evaluate((el) => getComputedStyle(el).animationName), 'none')
    await shot(page, '04-home-after-lesson.png')

    // Regression: toggling reduced motion on and then off after Home settles must not
    // replay the fade or hide Home, even for a moment.
    await page.evaluate(() => {
      const panel = document.querySelector('.spatial-panel')
      window.__minOpacity = 1
      const sample = () => {
        window.__minOpacity = Math.min(window.__minOpacity, Number(getComputedStyle(panel).opacity))
        window.__sampling = requestAnimationFrame(sample)
      }
      sample()
    })
    const motionToggle = page.getByRole('button', { name: 'Reduce motion' })
    await motionToggle.click()
    await page.waitForFunction(() => document.querySelector('.spatial-panel').dataset.reducedMotion === 'true')
    await motionToggle.click()
    await page.waitForFunction(() => document.querySelector('.spatial-panel').dataset.reducedMotion === 'false')
    await page.waitForTimeout(700)
    await page.evaluate(() => cancelAnimationFrame(window.__sampling))
    assert.equal(await page.locator('.spatial-panel').getAttribute('data-reveal'), 'false')
    assert.equal(await page.locator('.spatial-panel').evaluate((el) => getComputedStyle(el).animationName), 'none')
    assert.equal(await page.evaluate(() => window.__minOpacity), 1)
    assert.deepEqual(await page.evaluate(() => window.__reveals), ['panel-reveal'])

    // Replay stays available from Home and runs as a replay that keeps the level.
    await page.getByRole('button', { name: 'Replay Meet Infie' }).click()
    await page.waitForFunction(() => document.querySelector('.spatial-panel').dataset.experience === 'meet-infie')
    assert.equal(await page.evaluate(() => window.__host.replay), true)
    // The tutorial's entrance plays first; the main panel stays hidden through it.
    assert.deepEqual(await page.evaluate(() => window.__entrances), ['tutorial', 'replay'])
    await page.waitForFunction(() => document.querySelector('.spatial-panel').dataset.stage === 'ready')
    for (const type of ['onboarding.next', 'onboarding.target', 'onboarding.next', 'onboarding.next', 'onboarding.next', 'onboarding.complete']) {
      await page.evaluate((t) => window.i2Host.postMessage(JSON.stringify({ version: 1, type: t })), type)
    }
    await page.waitForFunction(() => document.querySelector('.spatial-panel').dataset.experience === 'home')
    assert.equal(await page.evaluate(() => JSON.stringify({ status: window.__host.status, level: window.__host.level })), JSON.stringify({ status: 'completed', level: 1 }))
    // Ending a replay still fades Home in once more.
    await page.waitForFunction(() => window.__reveals.length === 2)
    assert.deepEqual(await page.evaluate(() => window.__reveals), ['panel-reveal', 'panel-reveal'])
    assert.equal(await page.evaluate(() => window.__host.replay), false)
    assert.equal(await page.locator('.level-pill').textContent(), 'Lvl. 1')

    // A first-time user still gets the lesson after sign-in; when it ends, Home fades in once.
    const firstRun = await context.newPage()
    firstRun.on('pageerror', (err) => pageErrors.push(err.message))
    await firstRun.addInitScript(installMockHost, { status: 'none', stage: 'sign-in', revealDelayMs: 300 })
    await firstRun.addInitScript(trackReveals)
    await firstRun.goto(url, { waitUntil: 'networkidle' })
    await firstRun.getByRole('button', { name: /Sign In/ }).click()
    await firstRun.waitForFunction(() => document.querySelector('.spatial-panel').dataset.stage === 'ready')
    assert.equal(await firstRun.locator('.spatial-panel').getAttribute('data-experience'), 'meet-infie')
    assert.equal(await firstRun.locator('.spatial-panel').getAttribute('data-reveal'), 'false')
    assert.equal(await firstRun.evaluate(() => window.__host.replay), false)
    assert.equal(await firstRun.getByLabel('Talk to Infie').count(), 0)
    assert.equal(await firstRun.getByRole('button', { name: /Continue/ }).count(), 0)
    for (const type of ['onboarding.next', 'onboarding.target', 'onboarding.next', 'onboarding.next', 'onboarding.next', 'onboarding.complete']) {
      await firstRun.evaluate((t) => window.i2Host.postMessage(JSON.stringify({ version: 1, type: t })), type)
    }
    await firstRun.getByText('Hey! Infie here', { exact: false }).waitFor()
    await firstRun.waitForFunction(() => window.__reveals.length === 1)
    assert.deepEqual(await firstRun.evaluate(() => window.__reveals), ['panel-reveal'])
    // Reduced motion turned on during the fade cancels it for good: turning motion back
    // on does not restart it.
    await firstRun.evaluate(() => window.i2Host.postMessage(JSON.stringify({ version: 1, type: 'prefs.reducedMotion', value: 'reduce' })))
    await firstRun.waitForFunction(() => document.querySelector('.spatial-panel').dataset.reveal === 'false')
    await firstRun.evaluate(() => window.i2Host.postMessage(JSON.stringify({ version: 1, type: 'prefs.reducedMotion', value: 'motion' })))
    await firstRun.waitForFunction(() => document.querySelector('.spatial-panel').dataset.reducedMotion === 'false')
    assert.equal(await firstRun.locator('.spatial-panel').getAttribute('data-reveal'), 'false')
    assert.equal(await firstRun.locator('.spatial-panel').evaluate((el) => getComputedStyle(el).animationName), 'none')
    assert.equal(await firstRun.locator('.spatial-panel').evaluate((el) => getComputedStyle(el).opacity), '1')
    assert.deepEqual(await firstRun.evaluate(() => window.__reveals), ['panel-reveal'])
    assert.equal(await firstRun.locator('.level-pill').textContent(), 'Lvl. 1')
    assert.equal(await firstRun.getByRole('button', { name: 'Replay Meet Infie' }).count(), 1)

    // After an earlier skip: sign-in runs the lesson again as a replay, never Home. Exit
    // tutorial is the user's own choice; it opens Home at level 0 with Meet Infie on offer.
    const skipped = await context.newPage()
    skipped.on('pageerror', (err) => pageErrors.push(err.message))
    await skipped.addInitScript(installMockHost, { status: 'skipped', stage: 'sign-in' })
    await skipped.addInitScript(trackMainFrames)
    await skipped.goto(url, { waitUntil: 'networkidle' })
    await skipped.getByRole('button', { name: /Sign In/ }).click()
    await skipped.waitForFunction(() => document.querySelector('.spatial-panel').dataset.stage === 'ready')
    assert.equal(await skipped.locator('.spatial-panel').getAttribute('data-experience'), 'meet-infie')
    assert.equal(await skipped.getByText('Hey! Infie here', { exact: false }).count(), 0)
    assert.equal(await skipped.evaluate(() => JSON.stringify({ replay: window.__host.replay, status: window.__host.status })), JSON.stringify({ replay: true, status: 'skipped' }))
    await skipped.evaluate(() => window.i2Host.postMessage(JSON.stringify({ version: 1, type: 'onboarding.skip' })))
    await skipped.getByText('Hey! Infie here', { exact: false }).waitFor()
    assert.equal(await skipped.locator('.level-pill').textContent(), 'Lvl. 0')
    assert.equal(await skipped.evaluate(() => window.__host.status), 'skipped')
    assert.equal((await skipped.evaluate(() => window.__mainFrames)).some((f) => f.startsWith('ready:home:before-end')), false)
    await skipped.getByRole('button', { name: 'Meet Infie', exact: true }).click()
    await skipped.waitForFunction(() => document.querySelector('.spatial-panel').dataset.experience === 'meet-infie')
    assert.equal(await skipped.evaluate(() => JSON.stringify({ replay: window.__host.replay, status: window.__host.status })), JSON.stringify({ replay: true, status: 'skipped' }))

    // The messages surface draws nothing during sign-in and the entrance (so no Skip can
    // be pressed mid-flight), then shows the lesson after landing, for a returning user too.
    const messagesPage = await context.newPage()
    messagesPage.on('pageerror', (err) => pageErrors.push(err.message))
    await messagesPage.addInitScript(installMockHost, { status: 'completed', stage: 'sign-in', revealDelayMs: 300 })
    await messagesPage.goto(`${url}?surface=messages&blend=premultiplied`, { waitUntil: 'networkidle' })
    assert.equal(await messagesPage.evaluate(() => document.querySelector('.floating-surface').children.length), 0)
    assert.equal(await messagesPage.evaluate(() => window.__pressA()), false)
    await messagesPage.evaluate(() => window.i2Host.postMessage(JSON.stringify({ version: 1, type: 'auth.signIn', email: 'dev@i2.app', password: 'password' })))
    await messagesPage.waitForFunction(() => document.querySelector('.floating-surface').dataset.stage === 'entrance')
    assert.equal(await messagesPage.evaluate(() => document.querySelector('.floating-surface').children.length), 0)
    assert.equal(await messagesPage.getByRole('button', { name: /Skip tutorial|Exit tutorial/ }).count(), 0)
    await messagesPage.getByRole('region', { name: 'Meet Infie' }).waitFor()
    await messagesPage.getByRole('button', { name: 'Exit tutorial' }).waitFor()
    assert.equal(await messagesPage.evaluate(() => window.__pressA()), true)
    const firstMessages = await context.newPage()
    firstMessages.on('pageerror', (err) => pageErrors.push(err.message))
    await firstMessages.addInitScript(installMockHost, { status: 'none', stage: 'sign-in', revealDelayMs: 300 })
    await firstMessages.goto(`${url}?surface=messages&blend=premultiplied`, { waitUntil: 'networkidle' })
    await firstMessages.evaluate(() => window.i2Host.postMessage(JSON.stringify({ version: 1, type: 'auth.signIn', email: 'dev@i2.app', password: 'password' })))
    await firstMessages.getByRole('region', { name: 'Meet Infie' }).waitFor()
    await firstMessages.getByRole('button', { name: 'Skip tutorial' }).waitFor()

    // Reduced motion: the lesson after sign-in, then no reveal animation when Home appears.
    const calm = await context.newPage()
    calm.on('pageerror', (err) => pageErrors.push(err.message))
    await calm.addInitScript(installMockHost, { status: 'completed', stage: 'sign-in', reducedMotion: true })
    await calm.goto(url, { waitUntil: 'networkidle' })
    await calm.getByRole('button', { name: /Sign In/ }).click()
    await calm.waitForFunction(() => document.querySelector('.spatial-panel').dataset.stage === 'ready')
    assert.equal(await calm.locator('.spatial-panel').getAttribute('data-experience'), 'meet-infie')
    await calm.evaluate(() => window.i2Host.postMessage(JSON.stringify({ version: 1, type: 'onboarding.skip' })))
    await calm.getByText('Hey! Infie here', { exact: false }).waitFor()
    assert.equal(await calm.locator('.spatial-panel').getAttribute('data-experience'), 'home')
    assert.equal(await calm.locator('.spatial-panel').getAttribute('data-reveal'), 'false')
    assert.equal(await calm.locator('.spatial-panel').evaluate((el) => getComputedStyle(el).animationName), 'none')
    assert.equal(await calm.locator('.level-pill').textContent(), 'Lvl. 1')

    for (const forbidden of ['Spatial Home Proof', 'Meta Spatial SDK', 'OpenXR', 'Viro', 'layer slots', 'Submitted:']) {
      assert.equal((await page.locator('body').textContent()).includes(forbidden), false)
    }
    assert.deepEqual(pageErrors, [])
  } finally {
    await browser.close()
    await close(server)
  }
})

/**
 * Records every rendered state of the messages surface (stage, mode, and whether the
 * lesson and its first line are drawn) so a test can prove no blank or Home frame
 * appears between the entrance and the first message.
 */
function trackMessagesFrames() {
  window.__frames = []
  const record = () => {
    const surface = document.querySelector('.floating-surface')
    if (!surface) return
    const lesson = surface.querySelector('.floating-lesson')
    const frame = JSON.stringify({
      stage: surface.dataset.stage,
      experience: surface.dataset.experience,
      lesson: Boolean(lesson),
      step: lesson?.dataset.step ?? null,
      firstLine: surface.querySelector('[data-slot="infie-message"] .sr-only')?.textContent ?? null,
    })
    if (window.__frames.at(-1) !== frame) window.__frames.push(frame)
  }
  document.addEventListener('DOMContentLoaded', () => {
    new MutationObserver(record).observe(document.body, { subtree: true, childList: true, attributes: true, characterData: true })
    record()
  })
}

test('browser: the first Meet Infie message shows as soon as the tutorial entrance lands, for first run, a late-loading messages page, and every sign-in after a finish or skip', async () => {
  const chromePath = process.env.CHROME_PATH || path.join(process.env.ProgramFiles || 'C:/Program Files', 'Google/Chrome/Application/chrome.exe')
  const pwPath = path.join(workspaceRoot, 'temp', 'exact-upstream', 'node_modules', 'playwright-core')
  const { chromium } = await import(pathToFileURL(path.join(pwPath, 'index.mjs')).href)
  const server = createStaticServer(spatialBuild)
  const port = await listen(server)
  const browser = await chromium.launch({ executablePath: chromePath, headless: true })
  const pageErrors = []
  const url = `http://127.0.0.1:${port}/index.html?surface=messages&blend=premultiplied`
  const intro = "Hey it's nice to see you again, Null."
  const frames = async (page) => (await page.evaluate(() => window.__frames)).map((raw) => JSON.parse(raw))
  // Once ready, the surface must show the lesson on its first step in the same render; it
  // must never sit empty or show anything else while the host says the lesson is on.
  const assertHandover = (list, label) => {
    const readyFrames = list.filter((f) => f.stage === 'ready' && f.experience === 'meet-infie')
    assert.ok(readyFrames.length > 0, `${label}: never reached the lesson`)
    for (const f of readyFrames) {
      assert.equal(f.lesson, true, `${label}: blank lesson frame ${JSON.stringify(f)}`)
    }
    assert.equal(readyFrames[0].step, 'intro', `${label}: first lesson step`)
    assert.equal(readyFrames[0].firstLine, intro, `${label}: first message`)
    for (const f of list.filter((x) => x.stage !== 'ready')) {
      assert.equal(f.lesson, false, `${label}: lesson drawn before landing ${JSON.stringify(f)}`)
    }
  }
  try {
    const context = await browser.newContext({ viewport: { width: 395, height: 319 } })

    // First run: the page is loaded before sign-in, as the host creates it hidden.
    const first = await context.newPage()
    first.on('pageerror', (err) => pageErrors.push(err.message))
    await first.addInitScript(installMockHost, { status: 'none', stage: 'sign-in', revealDelayMs: 250 })
    await first.addInitScript(trackMessagesFrames)
    await first.goto(url, { waitUntil: 'networkidle' })
    await first.evaluate(() => window.i2Host.postMessage(JSON.stringify({ version: 1, type: 'auth.signIn', email: 'dev@i2.app', password: 'password' })))
    await first.waitForFunction(() => document.querySelector('.floating-surface').dataset.stage === 'ready')
    await first.getByRole('button', { name: 'Skip tutorial' }).waitFor()
    assert.deepEqual(await first.evaluate(() => window.__entrances), ['tutorial'])
    assertHandover(await frames(first), 'first run')
    // The real controller A path: finish the line, then continue to step 2.
    await first.waitForTimeout(450)
    assert.equal(await first.evaluate(() => window.__pressA()), true)
    await first.getByRole('button', { name: /Continue/ }).waitFor()
    await first.waitForTimeout(450)
    assert.equal(await first.evaluate(() => window.__pressA()), true)
    await first.waitForFunction(() => window.__host.stepId === 'targeting')

    // Late load: the messages page connects only after Infie has landed (the host is
    // already ready in the lesson). Its first snapshot must show the first message.
    const late = await context.newPage()
    late.on('pageerror', (err) => pageErrors.push(err.message))
    await late.addInitScript(installMockHost, { status: 'none', stage: 'ready' })
    await late.addInitScript(trackMessagesFrames)
    await late.goto(url, { waitUntil: 'networkidle' })
    await late.getByRole('button', { name: 'Skip tutorial' }).waitFor()
    const lateFrames = await frames(late)
    assertHandover(lateFrames, 'late page')
    // Before the host's first snapshot the page draws nothing, never Home or sign-in.
    assert.ok(lateFrames.every((f) => f.experience !== 'home'), JSON.stringify(lateFrames))
    assert.deepEqual(await late.evaluate(() => window.__posted.map((raw) => JSON.parse(raw).type)), ['panel.ready'])

    // A stored finish or skip (the user's headset had "completed"): sign-in still flies
    // the tutorial entrance and lands on the first message, as a replay. Exit tutorial
    // then opens Home, and Replay there lands on the first message again.
    for (const status of ['completed', 'skipped']) {
      const returning = await context.newPage()
      returning.on('pageerror', (err) => pageErrors.push(err.message))
      await returning.addInitScript(installMockHost, { status, stage: 'sign-in', revealDelayMs: 250 })
      await returning.addInitScript(trackMessagesFrames)
      await returning.goto(url, { waitUntil: 'networkidle' })
      await returning.evaluate(() => window.i2Host.postMessage(JSON.stringify({ version: 1, type: 'auth.signIn', email: 'dev@i2.app', password: 'password' })))
      await returning.waitForFunction(() => document.querySelector('.floating-surface').dataset.stage === 'ready')
      await returning.getByRole('button', { name: 'Exit tutorial' }).waitFor()
      assert.deepEqual(await returning.evaluate(() => window.__entrances), ['tutorial'])
      assertHandover(await frames(returning), `${status} sign-in`)
      assert.equal(await returning.evaluate(() => window.__host.replay), true)
      await returning.getByRole('button', { name: 'Exit tutorial' }).click()
      await returning.waitForFunction(() => window.__host.mode === 'home')
      await returning.locator('.floating-lesson').waitFor({ state: 'detached' })
      await returning.evaluate(() => { window.__frames = [] })
      await returning.evaluate(() => window.i2Host.postMessage(JSON.stringify({ version: 1, type: 'onboarding.replay' })))
      await returning.waitForFunction(() => document.querySelector('.floating-surface').dataset.stage === 'entrance')
      assert.equal(await returning.evaluate(() => document.querySelector('.floating-surface').children.length), 0)
      await returning.getByRole('button', { name: 'Exit tutorial' }).waitFor()
      assert.deepEqual(await returning.evaluate(() => window.__entrances), ['tutorial', 'replay'])
      assertHandover(await frames(returning), `${status} replay`)
    }

    assert.deepEqual(pageErrors, [])
  } finally {
    await browser.close()
    await close(server)
  }
})

/**
 * Records each start of the messages surface's fade-in (data-reveal turning "true") with
 * the animation applied at that moment.
 */
function trackLessonReveals() {
  window.__lessonReveals = []
  new MutationObserver((records) => {
    for (const record of records) {
      const el = record.target
      if (el.classList?.contains('floating-surface') && el.dataset.reveal === 'true' && record.oldValue !== 'true') {
        window.__lessonReveals.push(getComputedStyle(el).animationName)
      }
    }
  }).observe(document, { subtree: true, attributes: true, attributeFilter: ['data-reveal'], attributeOldValue: true })
}

/**
 * The user's report: after sign-in the installed app showed Home and Infie as if the
 * tutorial were over. For a fresh, a finished and a skipped user, and again on the next
 * sign-in with whatever the run stored: sign-in -> the tutorial entrance -> the floating
 * messages fade in on the first message -> the real A path reveals and continues through
 * every step -> Enter Home -> only then Home. Levels are never awarded twice.
 */
test('browser: every sign-in runs the tutorial to its end before Home, from fresh, completed and skipped, on repeated sign-ins', async () => {
  const chromePath = process.env.CHROME_PATH || path.join(process.env.ProgramFiles || 'C:/Program Files', 'Google/Chrome/Application/chrome.exe')
  const pwPath = path.join(workspaceRoot, 'temp', 'exact-upstream', 'node_modules', 'playwright-core')
  const { chromium } = await import(pathToFileURL(path.join(pwPath, 'index.mjs')).href)
  const server = createStaticServer(spatialBuild)
  const port = await listen(server)
  const browser = await chromium.launch({ executablePath: chromePath, headless: true })
  const pageErrors = []
  const base = `http://127.0.0.1:${port}/index.html?surface=messages`
  const blended = `${base}&blend=premultiplied`
  const intro = "Hey it's nice to see you again, Null."
  const steps = ['intro', 'targeting', 'chat', 'windows', 'enter-home']
  const pressA = async (page) => {
    await page.waitForTimeout(450)
    return page.evaluate(() => window.__pressA())
  }
  // Drives the lesson only with the controller's A (plus the pointer for the target).
  // A first finishes a line that is still revealing, then continues.
  const walkWithA = async (page) => {
    const seen = []
    for (let guard = 0; guard < 20; guard++) {
      const { mode, stepId } = await page.evaluate(() => ({ mode: window.__host.mode, stepId: window.__host.stepId }))
      if (mode !== 'meet-infie') return seen
      if (seen.at(-1) !== stepId) seen.push(stepId)
      await page.locator(`.floating-lesson[data-step="${stepId}"]`).waitFor()
      const go = page.locator('.floating-button--continue')
      if ((await go.count()) === 0) {
        assert.equal(await pressA(page), true)
        await go.waitFor()
      }
      if (stepId === 'targeting' && !(await page.evaluate(() => window.__host.gates.target))) {
        await page.getByRole('button', { name: 'Select me' }).click()
        await page.getByRole('button', { name: 'Selected' }).waitFor()
      }
      assert.equal(await pressA(page), true)
      await page.waitForFunction((s) => window.__host.mode !== 'meet-infie' || window.__host.stepId !== s, stepId)
    }
    throw new Error(`lesson never ended: ${seen}`)
  }
  const signIn = (page) => page.evaluate(() => window.i2Host.postMessage(JSON.stringify({ version: 1, type: 'auth.signIn', email: 'dev@i2.app', password: 'password' })))
  try {
    const context = await browser.newContext({ viewport: { width: 395, height: 319 } })
    const expectations = {
      // status before -> [first run's label, status and level after finishing, label on the next sign-in]
      none: ['Skip tutorial', 'completed', 1],
      completed: ['Exit tutorial', 'completed', 1],
      skipped: ['Exit tutorial', 'completed', 1],
    }
    for (const [status, [label, finalStatus, finalLevel]] of Object.entries(expectations)) {
      const page = await context.newPage()
      page.on('pageerror', (err) => pageErrors.push(err.message))
      await page.addInitScript(installMockHost, { status, stage: 'sign-in', revealDelayMs: 250 })
      await page.addInitScript(trackMessagesFrames)
      await page.addInitScript(trackLessonReveals)
      await page.goto(blended, { waitUntil: 'networkidle' })
      const startLevel = await page.evaluate(() => window.__host.level)
      await signIn(page)
      // During the entrance nothing is drawn and nothing can be skipped or continued.
      await page.waitForFunction(() => document.querySelector('.floating-surface').dataset.stage === 'entrance')
      assert.equal(await page.evaluate(() => document.querySelector('.floating-surface').children.length), 0)
      assert.equal(await page.evaluate(() => window.__pressA()), false)
      // Landing: the lesson, its first message, and one fade-in of the whole surface.
      await page.getByRole('button', { name: label }).waitFor()
      assert.deepEqual(await page.evaluate(() => window.__entrances), ['tutorial'], status)
      assert.equal((await page.locator('[role="status"]').first().textContent()).trim(), intro)
      assert.deepEqual(await page.evaluate(() => window.__lessonReveals), ['lesson-reveal'], `${status}: fade`)
      await page.waitForFunction(() => {
        const surface = document.querySelector('.floating-surface')
        return surface.dataset.reveal === 'false' && getComputedStyle(surface).opacity === '1'
      })
      assert.equal(await page.locator('.floating-surface').evaluate((el) => getComputedStyle(el).animationName), 'none')
      // A and Continue through every step; Home is never reached before Enter Home.
      assert.deepEqual(await walkWithA(page), steps, status)
      const frames = (await page.evaluate(() => window.__frames)).map((raw) => JSON.parse(raw))
      const firstHome = frames.findIndex((f) => f.experience === 'home')
      const lessonFrames = frames.filter((f) => f.experience === 'meet-infie' && f.stage === 'ready')
      assert.ok(lessonFrames.some((f) => f.step === 'enter-home'), `${status}: never reached Enter Home`)
      assert.ok(firstHome > frames.findIndex((f) => f.step === 'enter-home'), `${status}: Home before the lesson ended ${JSON.stringify(frames)}`)
      assert.ok((await page.evaluate(() => window.__posted.map((raw) => JSON.parse(raw).type))).includes('onboarding.complete'))
      await page.locator('.floating-lesson').waitFor({ state: 'detached' })
      const stored = await page.evaluate(() => ({ status: window.__host.status, level: window.__host.level }))
      assert.deepEqual(stored, { status: finalStatus, level: finalLevel }, status)
      // Steps change without fading the surface again.
      assert.deepEqual(await page.evaluate(() => window.__lessonReveals), ['lesson-reveal'], `${status}: one fade per arrival`)
      await page.close()

      // The next sign-in starts from what this run stored: the tutorial again, as a
      // replay that awards nothing new. Exit tutorial is the user's way out early.
      const again = await context.newPage()
      again.on('pageerror', (err) => pageErrors.push(err.message))
      await again.addInitScript(installMockHost, { ...stored, stage: 'sign-in', revealDelayMs: 250 })
      await again.addInitScript(trackLessonReveals)
      await again.goto(blended, { waitUntil: 'networkidle' })
      await signIn(again)
      await again.getByRole('button', { name: 'Exit tutorial' }).waitFor()
      assert.deepEqual(await again.evaluate(() => window.__entrances), ['tutorial'])
      assert.deepEqual(await again.evaluate(() => window.__lessonReveals), ['lesson-reveal'])
      assert.equal(await again.evaluate(() => window.__host.replay), true)
      assert.deepEqual(await walkWithA(again), steps, `${status}: second sign-in`)
      assert.deepEqual(await again.evaluate(() => ({ status: window.__host.status, level: window.__host.level })), stored)
      assert.ok(finalLevel >= startLevel)
      await again.close()
    }

    // A masked (cut-out) panel cannot blend, so the messages appear at once: no fade.
    const masked = await context.newPage()
    masked.on('pageerror', (err) => pageErrors.push(err.message))
    await masked.addInitScript(installMockHost, { status: 'completed', stage: 'sign-in', revealDelayMs: 100 })
    await masked.addInitScript(trackLessonReveals)
    await masked.goto(base, { waitUntil: 'networkidle' })
    assert.equal(await masked.locator('.floating-surface').getAttribute('data-blend'), 'masked')
    await signIn(masked)
    await masked.getByRole('button', { name: 'Exit tutorial' }).waitFor()
    assert.deepEqual(await masked.evaluate(() => window.__lessonReveals), [])
    assert.equal(await masked.locator('.floating-surface').evaluate((el) => getComputedStyle(el).opacity), '1')

    // Reduced motion: no fade, and turning motion back on mid-lesson never starts one.
    const calm = await context.newPage()
    calm.on('pageerror', (err) => pageErrors.push(err.message))
    await calm.addInitScript(installMockHost, { status: 'completed', stage: 'sign-in', reducedMotion: true, revealDelayMs: 100 })
    await calm.addInitScript(trackLessonReveals)
    await calm.goto(blended, { waitUntil: 'networkidle' })
    await signIn(calm)
    await calm.getByRole('button', { name: 'Exit tutorial' }).waitFor()
    assert.deepEqual(await calm.evaluate(() => window.__lessonReveals), [])
    assert.equal(await calm.locator('.floating-surface').evaluate((el) => getComputedStyle(el).animationName), 'none')
    await calm.getByRole('button', { name: 'Reduce motion' }).click()
    await calm.waitForFunction(() => document.querySelector('.floating-surface').dataset.reducedMotion === 'false')
    await calm.waitForTimeout(300)
    assert.deepEqual(await calm.evaluate(() => window.__lessonReveals), [])
    assert.equal(await calm.locator('.floating-surface').evaluate((el) => getComputedStyle(el).opacity), '1')

    // Replay from Home fades the messages in again when Infie lands.
    const replay = await context.newPage()
    replay.on('pageerror', (err) => pageErrors.push(err.message))
    await replay.addInitScript(installMockHost, { status: 'completed', stage: 'sign-in', revealDelayMs: 150 })
    await replay.addInitScript(trackLessonReveals)
    await replay.goto(blended, { waitUntil: 'networkidle' })
    await signIn(replay)
    await replay.getByRole('button', { name: 'Exit tutorial' }).click()
    await replay.waitForFunction(() => window.__host.mode === 'home')
    await replay.evaluate(() => window.i2Host.postMessage(JSON.stringify({ version: 1, type: 'onboarding.replay' })))
    await replay.getByRole('button', { name: 'Exit tutorial' }).waitFor()
    assert.deepEqual(await replay.evaluate(() => window.__lessonReveals), ['lesson-reveal', 'lesson-reveal'])

    // A page that cannot reach the host says so on the messages surface, on an opaque fill.
    const orphan = await context.newPage()
    orphan.on('pageerror', (err) => pageErrors.push(err.message))
    await orphan.goto(blended, { waitUntil: 'networkidle' })
    const alert = orphan.locator('.floating-surface [role="alert"]')
    await alert.waitFor()
    assert.equal((await alert.textContent()).trim(), 'Unable to connect. Please reopen the app.')
    assert.equal(await alert.evaluate((el) => getComputedStyle(el).backgroundColor), 'rgb(10, 8, 20)')
    assert.equal(await orphan.getByText('Connecting', { exact: false }).count(), 0)

    assert.deepEqual(pageErrors, [])
  } finally {
    await browser.close()
    await close(server)
  }
})
