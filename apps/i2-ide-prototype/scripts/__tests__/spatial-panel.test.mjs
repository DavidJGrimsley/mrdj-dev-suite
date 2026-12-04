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
 * MeetInfieState in SpatialHostLogic.kt: host-checked demo sign-in, an entrance
 * before the panel is shown, host-owned steps and gates, first completion awards level 1.
 */
function installMockHost({
  status = 'completed',
  level = status === 'completed' ? 1 : 0,
  reducedMotion = false,
  stage = 'ready',
  revealDelayMs = 60,
} = {}) {
  const steps = ['intro', 'facing', 'targeting', 'chat', 'windows', 'enter-home']
  const gateFor = { facing: 'recenter', targeting: 'target' }
  const messages = []
  let nextId = 1
  let failNext = false
  const host = {
    mode: status === 'none' ? 'meet-infie' : 'home',
    stepId: 'intro',
    status,
    level,
    replay: false,
    reducedMotion,
    gates: { recenter: false, target: false, chat: false },
  }
  const session = { stage, rejected: false }
  const clearGates = () => { host.gates = { recenter: false, target: false, chat: false } }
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
  window.__host = host
  window.__session = session
  window.__setFailNextPost = (v) => { failNext = v }
  window.__publish = publish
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
        case 'layout.recenter':
          // The native host confirms the facing gate only after the panel has moved.
          if (lesson && host.stepId === 'facing') setTimeout(() => { host.gates.recenter = true; publish() }, 30)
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
          if (!lesson) { host.mode = 'meet-infie'; host.replay = true; host.stepId = 'intro'; clearGates() }
          break
        case 'prefs.reducedMotion':
          host.reducedMotion = cmd.value === 'reduce'
          break
      }
      publish()
    },
  }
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
    gates: { recenter: false, target: false, chat: false },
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
    await page.addInitScript(installMockHost, { status: 'completed' })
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

test('browser: Meet Infie lesson completes, skips, replays, and keeps keyboard and motion safe', async () => {
  const chromePath = process.env.CHROME_PATH || path.join(process.env.ProgramFiles || 'C:/Program Files', 'Google/Chrome/Application/chrome.exe')
  const pwPath = path.join(workspaceRoot, 'temp', 'exact-upstream', 'node_modules', 'playwright-core')
  const { chromium } = await import(pathToFileURL(path.join(pwPath, 'index.mjs')).href)
  const server = createStaticServer(spatialBuild)
  const port = await listen(server)
  const browser = await chromium.launch({ executablePath: chromePath, headless: true })
  const pageErrors = []
  const url = `http://127.0.0.1:${port}/index.html`
  const posted = async (page) => page.evaluate(() => window.__posted.map((raw) => JSON.parse(raw).type))
  try {
    const context = await browser.newContext({ viewport: { width: 532, height: 395 } })

    // First run: the full lesson, then Home.
    const page = await context.newPage()
    page.on('pageerror', (err) => pageErrors.push(err.message))
    await page.addInitScript(installMockHost, { status: 'none' })
    await page.goto(url, { waitUntil: 'networkidle' })
    const lesson = page.getByRole('region', { name: 'Meet Infie' })
    await lesson.waitFor()
    await page.getByText("I'm your orchestrator, coordinator, question-answerer, and maybe friend.", { exact: false }).waitFor()
    assert.equal(await page.locator('.depth').textContent(), 'Meet Infie')
    assert.equal(await page.locator('.level-pill').textContent(), 'Lvl. 0')
    assert.equal(await page.getByRole('button', { name: 'Back' }).count(), 0)
    assert.equal(await page.getByRole('button', { name: 'Skip tutorial' }).count(), 1)
    assert.equal(await page.getByLabel('Step 1 of 6').count(), 1)
    // The header fits the 0.70 m panel without overflow.
    assert.equal(await page.evaluate(() => {
      const header = document.querySelector('header')
      return header.scrollWidth <= header.clientWidth
    }), true)
    const next = page.getByRole('button', { name: 'Continue' })
    await next.click()

    // Facing: Continue waits for the host to confirm a real recenter.
    await page.getByText('use Recenter', { exact: false }).waitFor()
    assert.equal(await page.locator('.recenter').getAttribute('data-highlight'), 'true')
    assert.equal(await next.isDisabled(), true)
    await page.getByRole('button', { name: 'Recenter' }).click()
    await page.waitForFunction(() => !document.querySelector('.nav-button--primary').disabled)
    assert.equal(await page.locator('.recenter').getAttribute('data-highlight'), 'false')
    await next.click()

    // Targeting: select the glowing target with the pointer.
    await page.getByText('Point at the glowing button', { exact: false }).waitFor()
    assert.equal(await next.isDisabled(), true)
    await page.getByRole('button', { name: 'Select me' }).click()
    await page.getByRole('button', { name: 'Selected' }).waitFor()
    assert.equal(await next.isDisabled(), false)

    // Back keeps earned gates; Next returns.
    await page.getByRole('button', { name: 'Back' }).click()
    await page.getByText('use Recenter', { exact: false }).waitFor()
    assert.equal(await next.isDisabled(), false)
    await next.click()
    await page.getByRole('button', { name: 'Selected' }).waitFor()
    await next.click()

    // Chat: the real composer posts chat.submit and blurs afterwards.
    await page.getByText('Here you can talk with me about whatever you want', { exact: false }).waitFor()
    const input = page.getByLabel('Talk to Infie')
    await input.click()
    await input.fill('Hi from the lesson')
    await input.press('Enter')
    await page.getByText('Hi from the lesson').waitFor()
    assert.equal(await page.evaluate(() => document.activeElement?.tagName), 'BODY')
    // A host-driven step change ends any edit in progress.
    await input.click()
    assert.equal(await page.evaluate(() => document.activeElement?.getAttribute('aria-label')), 'Talk to Infie')
    await page.evaluate(() => { window.__host.stepId = 'windows'; window.__publish() })
    await page.getByText("Grabbing and moving windows isn't available yet.", { exact: false }).waitFor()
    assert.equal(await page.evaluate(() => document.activeElement?.tagName), 'BODY')
    // Nothing claims a grab happened.
    const windowsText = await lesson.textContent()
    assert.doesNotMatch(windowsText, /grabbed|moved it|you did it/i)
    assert.equal(await page.getByLabel('Talk to Infie').count(), 0)
    await next.click()

    // Enter Home: the first level appears with B21 and is stored on completion.
    await page.getByText("There's your first level.", { exact: false }).waitFor()
    assert.equal(await page.locator('.level-pill').textContent(), 'Lvl. 1')
    assert.equal(await page.locator('.level-pill').getAttribute('data-earned'), 'true')
    await page.getByRole('button', { name: 'Enter Home' }).click()
    await page.getByText('Hey! Infie here', { exact: false }).waitFor()
    assert.equal(await page.locator('.depth').textContent(), 'Home')
    assert.equal(await page.locator('.level-pill').textContent(), 'Lvl. 1')
    assert.equal(await page.evaluate(() => window.__host.status), 'completed')
    assert.ok((await posted(page)).includes('onboarding.complete'))

    // Replay: same lesson, Exit tutorial instead of Skip, level stays.
    await page.getByRole('button', { name: 'Replay Meet Infie' }).click()
    await page.getByRole('button', { name: 'Exit tutorial' }).waitFor()
    assert.equal(await page.locator('.level-pill').textContent(), 'Lvl. 1')
    await page.getByRole('button', { name: 'Exit tutorial' }).click()
    await page.getByRole('button', { name: 'Replay Meet Infie' }).waitFor()
    assert.equal(await page.evaluate(() => ({ status: window.__host.status, level: window.__host.level })).then(JSON.stringify), JSON.stringify({ status: 'completed', level: 1 }))

    // Skip on first run: Home at level 0, lesson still available.
    const skipPage = await context.newPage()
    skipPage.on('pageerror', (err) => pageErrors.push(err.message))
    await skipPage.addInitScript(installMockHost, { status: 'none' })
    await skipPage.goto(url, { waitUntil: 'networkidle' })
    await skipPage.getByRole('button', { name: 'Skip tutorial' }).click()
    await skipPage.getByText('Hey! Infie here', { exact: false }).waitFor()
    assert.equal(await skipPage.locator('.level-pill').textContent(), 'Lvl. 0')
    assert.equal(await skipPage.getByRole('button', { name: 'Meet Infie' }).count(), 1)
    assert.equal(await skipPage.evaluate(() => window.__host.status), 'skipped')

    // Reduced motion: host state drives the page; the toggle posts the preference.
    const motionPage = await context.newPage()
    motionPage.on('pageerror', (err) => pageErrors.push(err.message))
    await motionPage.addInitScript(installMockHost, { status: 'none', reducedMotion: true })
    await motionPage.goto(url, { waitUntil: 'networkidle' })
    await motionPage.getByRole('region', { name: 'Meet Infie' }).waitFor()
    assert.equal(await motionPage.locator('.spatial-panel').getAttribute('data-reduced-motion'), 'true')
    assert.equal(await motionPage.locator('.bubble.speech').evaluate((el) => getComputedStyle(el).animationName), 'none')
    const toggle = motionPage.getByRole('button', { name: 'Reduce motion' })
    assert.equal(await toggle.getAttribute('aria-pressed'), 'true')
    await toggle.click()
    await motionPage.waitForFunction(() => document.querySelector('.spatial-panel').dataset.reducedMotion === 'false')
    const prefs = await motionPage.evaluate(() => window.__posted.map((raw) => JSON.parse(raw)).filter((m) => m.type === 'prefs.reducedMotion'))
    assert.deepEqual(prefs, [{ version: 1, type: 'prefs.reducedMotion', value: 'motion' }])

    // No developer-facing copy in any lesson step.
    const lessonCopy = (await motionPage.getByRole('region', { name: 'Meet Infie' }).textContent()) + windowsText
    for (const forbidden of ['Spatial Home Proof', 'Meta Spatial SDK', 'OpenXR', 'Viro', 'layer slots', 'Submitted:']) {
      assert.equal(lessonCopy.includes(forbidden), false)
    }
    assert.deepEqual(pageErrors, [])
  } finally {
    await browser.close()
    await close(server)
  }
})

test('browser: sign-in entrance is prefilled, explains account creation, and reveals the tutorial after the host entrance', async () => {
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
    await page.addInitScript(installMockHost, { status: 'none', stage: 'sign-in', revealDelayMs: 400 })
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
    await page.evaluate(() => window.i2Host.postMessage(JSON.stringify({ version: 1, type: 'onboarding.skip' })))
    assert.equal(await page.evaluate(() => window.__host.status), 'none')
    // Editing clears the error, as in the prototype.
    await page.getByLabel('Password').fill('password')
    assert.equal(await alert.count(), 0)

    // Sign in: the panel hides for the entrance, then fades in with the lesson.
    await page.getByRole('button', { name: /Sign In/ }).click()
    await page.waitForFunction(() => document.querySelector('.spatial-panel').dataset.stage === 'entrance')
    assert.equal(await page.locator('.spatial-panel').evaluate((el) => getComputedStyle(el).opacity), '0')
    const signInMessages = await page.evaluate(() => window.__posted.map((raw) => JSON.parse(raw)).filter((m) => m.type === 'auth.signIn'))
    assert.deepEqual(signInMessages.at(-1), { version: 1, type: 'auth.signIn', email: 'dev@i2.app', password: 'password' })
    await page.waitForFunction(() => document.querySelector('.spatial-panel').dataset.stage === 'ready')
    assert.equal(await page.locator('.spatial-panel').getAttribute('data-reveal'), 'true')
    assert.equal(await page.locator('.spatial-panel').evaluate((el) => getComputedStyle(el).animationName), 'panel-reveal')
    await page.getByRole('region', { name: 'Meet Infie' }).waitFor()
    await page.getByText("I'm your orchestrator, coordinator, question-answerer, and maybe friend.", { exact: false }).waitFor()
    assert.equal(await page.getByLabel('Step 1 of 6').count(), 1)
    await page.waitForFunction(() => getComputedStyle(document.querySelector('.spatial-panel')).opacity === '1')
    await shot(page, '04-tutorial-after-entrance.png')
    // The tutorial continues as before.
    await page.getByRole('button', { name: 'Continue' }).click()
    await page.getByText('use Recenter', { exact: false }).waitFor()

    // Reduced motion: no reveal animation after the entrance.
    const calm = await context.newPage()
    calm.on('pageerror', (err) => pageErrors.push(err.message))
    await calm.addInitScript(installMockHost, { status: 'completed', stage: 'sign-in', reducedMotion: true })
    await calm.goto(url, { waitUntil: 'networkidle' })
    await calm.getByRole('button', { name: /Sign In/ }).click()
    await calm.getByText('Hey! Infie here', { exact: false }).waitFor()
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
