// Text reveal keeps its character pace when a timer tick arrives late, which is
// what happens once the B06 transformation video is playing.
import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import test from 'node:test'
import { revealedLengthAfter, textRevealSpeedMs } from '../../src/app/widgets/textRevealPace.ts'

const appRoot = path.resolve(import.meta.dirname, '..', '..')

test('normal speed is 18ms per character and a late tick reveals every character that came due', () => {
  assert.equal(textRevealSpeedMs(1), 18)
  assert.equal(textRevealSpeedMs(0), 38)
  assert.equal(textRevealSpeedMs(2), 6)
  assert.equal(revealedLengthAfter(0, 100, 18, 18), 1)
  // One video frame is about 30ms. A one-step timer would stay at 1 character.
  assert.equal(revealedLengthAfter(0, 200, 30, 18), 1)
  assert.equal(revealedLengthAfter(0, 200, 54, 18), 3)
  // 540ms of video playback is 30 characters at the normal pace, not 18 one-per-frame steps.
  assert.equal(revealedLengthAfter(0, 200, 540, 18), 30)
  assert.equal(revealedLengthAfter(10, 100, 180, 18), 20)
  assert.equal(revealedLengthAfter(0, 5, 10_000, 18), 5)
  assert.equal(revealedLengthAfter(8, 8, 500, 18), 8)
})

test('B06 video frames do not dispatch a React update unless the caption turn advances', () => {
  const source = fs.readFileSync(path.join(appRoot, 'src/app/onboarding/OnboardingStage.tsx'), 'utf8')
  assert.match(source, /if \(turn <= b06MediaTurnRef\.current\) return/)
  assert.match(source, /b06MediaTurnRef\.current = turn/)
  const reveal = fs.readFileSync(path.join(appRoot, 'src/app/widgets/infiePreferencesContext.tsx'), 'utf8')
  assert.match(reveal, /revealedLengthAfter\(/)
  assert.doesNotMatch(reveal, /window\.setInterval\(/)
})

test('text reveal pauses its clock while the document is hidden', () => {
  const reveal = fs.readFileSync(path.join(appRoot, 'src/app/widgets/infiePreferencesContext.tsx'), 'utf8')
  assert.match(reveal, /document\.addEventListener\("visibilitychange", onVisibilityChange\)/)
  assert.match(reveal, /startedAt \+= performance\.now\(\) - hiddenAt/)
  assert.match(reveal, /if \(document\.hidden\) return/)
  // Visible late ticks still catch up via revealedLengthAfter; only hidden time is skipped.
  assert.match(reveal, /revealedLengthAfter\(/)
})
