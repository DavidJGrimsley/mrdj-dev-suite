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

const listen = (server) => new Promise((resolve) => server.listen(0, '127.0.0.1', () => resolve(server.address().port)))
const close = (server) => new Promise((resolve) => server.close(resolve))

test('spatial contracts enforce bounds and reject malformed inputs', () => {
  assert.deepEqual(parsePanelMessage(JSON.stringify({ version: 1, type: 'panel.ready' })), {
    version: 1,
    type: 'panel.ready',
  })
  assert.equal(parsePanelMessage(JSON.stringify({ version: 1, type: 'chat.submit', text: 'x'.repeat(CHAT_TEXT_MAX_CHARS + 1) })), null)
  assert.equal(parseHostSnapshot(JSON.stringify({
    version: 1,
    type: 'state.snapshot',
    context: { depth: 'home' },
    messages: Array.from({ length: CHAT_MESSAGE_MAX_COUNT }, (_, i) => ({ id: i + 1, role: 'user', text: 'ok' })),
  }))?.messages.length, CHAT_MESSAGE_MAX_COUNT)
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
    assert.equal(await noBridgePage.getByLabel('Talk to Infie').isDisabled(), true)

    // 2. Without debugMode=1, ?debug=1 and Alt+Shift+D cannot reveal DebugInstrumentPanel
    await noBridgePage.goto(`http://127.0.0.1:${port}/index.html?debug=1`, { waitUntil: 'networkidle' })
    await noBridgePage.keyboard.press('Alt+Shift+D')
    assert.equal(await noBridgePage.locator('[aria-label="Debug diagnostics"]').count(), 0)

    // 3. Connected bridge with ?debugMode=1: fonts, round-trip, draft preservation, debug toggle
    const page = await context.newPage()
    page.on('pageerror', (err) => pageErrors.push(err.message))
    await page.addInitScript(() => {
      const messages = []
      let nextId = 1
      let failNext = false
      window.__posted = []
      window.__setFailNextPost = (v) => { failNext = v }
      window.i2Host = {
        onmessage: null,
        postMessage(raw) {
          window.__posted.push(raw)
          if (failNext) {
            failNext = false
            throw new Error('bridge disconnected')
          }
          const cmd = JSON.parse(raw)
          if (cmd.type === 'chat.submit') {
            messages.push({ id: nextId++, role: 'user', text: cmd.text })
          }
          const snap = JSON.stringify({
            version: 1,
            type: 'state.snapshot',
            context: { depth: 'home' },
            messages,
          })
          queueMicrotask(() => window.i2Host.onmessage?.({ data: snap }))
        },
      }
    })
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
    assert.deepEqual(pageErrors, [])
  } finally {
    await browser.close()
    await close(server)
  }
})
