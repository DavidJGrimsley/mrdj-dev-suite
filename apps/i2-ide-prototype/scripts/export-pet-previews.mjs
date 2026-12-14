// Rebuilds the Pet Show and Tell web previews the hosted prototype embeds.
// Pins are the Add Comments baseline and the comments commit. This script clones
// those commits, runs that repo's export, and copies the result into pet-web-exports/.
// It does not commit, push, or otherwise change pet-show-and-tell.
//
//   node scripts/export-pet-previews.mjs
//
// v1 6e177950bfbfb36a8769e67fac72d838a791da8e
//   Branch `test`. The prototype's baseline ("add-comments from 6e17795").
//   Parent of the comments commit. main's tree matches this commit.
// v2 77cba3db22ff204c86a6398b3922367c85286fa5
//   Branch `add-comments`, "Add local comments and comment reactions".
//   Direct child of v1. Nine files, +1156 −39, matching the replay diff.
import { spawnSync } from 'node:child_process'
import fs from 'node:fs'
import os from 'node:os'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const PET_REPO = 'https://github.com/DavidJGrimsley/pet-show-and-tell.git'

export const PET_PREVIEW_REFS = {
  v1: '6e177950bfbfb36a8769e67fac72d838a791da8e',
  v2: '77cba3db22ff204c86a6398b3922367c85286fa5',
}

const appRoot = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const outRoot = path.join(appRoot, 'pet-web-exports')

function run(command, args, options) {
  const result = spawnSync(command, args, { stdio: 'inherit', ...options })
  if (result.status !== 0) {
    throw new Error(`${command} ${args.join(' ')} exited ${result.status}`)
  }
}

function assertAssetBase(webDir, basePath) {
  const indexPath = path.join(webDir, 'index.html')
  const metaPath = path.join(webDir, 'metadata.json')
  if (!fs.existsSync(indexPath)) throw new Error(`Missing ${indexPath}`)
  if (!fs.existsSync(metaPath)) throw new Error(`Missing ${metaPath}`)
  JSON.parse(fs.readFileSync(metaPath, 'utf8'))
  const html = fs.readFileSync(indexPath, 'utf8')
  const urls = [...html.matchAll(/\b(?:src|href)=["']([^"']+)["']/g)].map((match) => match[1])
  if (urls.length === 0) throw new Error(`${indexPath} has no asset URLs`)
  for (const url of urls) {
    if (/^(?:[a-z][a-z0-9+.-]*:|#|data:)/i.test(url) || url.startsWith('//')) continue
    if (!url.startsWith(`${basePath}/`) && url !== basePath) {
      throw new Error(`${indexPath}: "${url}" is not under ${basePath}/`)
    }
  }
}

function copyTree(src, dest) {
  fs.rmSync(dest, { recursive: true, force: true })
  fs.cpSync(src, dest, { recursive: true, dereference: true })
}

function exportVersion(checkout, version) {
  const basePath = `/prototype/preview/pet-show-and-tell/${version}`
  const webDir = path.join(checkout, 'dist-web', 'web')
  const manifestPath = path.join(checkout, 'dist-web', 'manifest.json')
  fs.rmSync(path.join(checkout, 'dist-web'), { recursive: true, force: true })
  run(process.execPath, ['scripts/export-web.mjs'], {
    cwd: checkout,
    env: {
      ...process.env,
      CI: '1',
      EXPO_NO_TELEMETRY: '1',
      PET_WEB_BASE_PATH: `${basePath}/`,
    },
  })
  assertAssetBase(webDir, basePath)
  const destRoot = path.join(outRoot, version)
  fs.mkdirSync(destRoot, { recursive: true })
  copyTree(webDir, path.join(destRoot, 'web'))
  fs.copyFileSync(manifestPath, path.join(destRoot, 'manifest.json'))
  const bytes = walkBytes(path.join(destRoot, 'web'))
  console.log(`[export-pet-previews] ${version} ${PET_PREVIEW_REFS[version]} -> pet-web-exports/${version}/web (${(bytes / 1048576).toFixed(2)} MiB)`)
}

function walkBytes(dir) {
  let total = 0
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name)
    if (entry.isDirectory()) total += walkBytes(full)
    else total += fs.statSync(full).size
  }
  return total
}

function ensureCheckout() {
  const checkout = path.join(os.tmpdir(), 'pet-show-and-tell-preview-export')
  if (!fs.existsSync(path.join(checkout, '.git'))) {
    fs.rmSync(checkout, { recursive: true, force: true })
    run('git', ['clone', '--no-checkout', PET_REPO, checkout])
  }
  run('git', ['fetch', '--depth', '2', 'origin', PET_PREVIEW_REFS.v1, PET_PREVIEW_REFS.v2], { cwd: checkout })
  return checkout
}

function main() {
  const checkout = ensureCheckout()
  const parent = spawnSync('git', ['rev-parse', `${PET_PREVIEW_REFS.v2}^`], {
    cwd: checkout,
    encoding: 'utf8',
  })
  if (parent.status !== 0 || parent.stdout.trim() !== PET_PREVIEW_REFS.v1) {
    throw new Error(`v2 ${PET_PREVIEW_REFS.v2} is not a direct child of v1 ${PET_PREVIEW_REFS.v1}`)
  }
  if (!fs.existsSync(path.join(checkout, 'node_modules', 'expo', 'package.json'))) {
    run('npm', ['ci', '--no-audit', '--no-fund'], { cwd: checkout, env: { ...process.env, CI: '1' } })
  }
  for (const version of ['v2', 'v1']) {
    run('git', ['checkout', '--detach', PET_PREVIEW_REFS[version]], { cwd: checkout })
    exportVersion(checkout, version)
  }
  console.log('[export-pet-previews] done')
}

const isDirectRun = process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)
if (isDirectRun) main()
