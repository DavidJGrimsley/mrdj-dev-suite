// Local demo sign-in: prefilled demo credentials, no stored password, Meet Infie once per browser.
import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import test from 'node:test'
import {
  DEMO_ACCOUNTS_KEY,
  DEMO_SIGN_IN_EMAIL,
  DEMO_SIGN_IN_PASSWORD,
  demoSignInError,
  hasDemoAccount,
  hasMetInfie,
  normalizeDemoEmail,
  rememberDemoAccount,
} from '../../src/app/auth/demoAccount.ts'
import { sessionFeedbackPayload, SESSION_FEEDBACK_SUBJECT } from '../../src/app/onboarding/sessionFeedback.ts'

function memoryStorage() {
  const data = new Map()
  return {
    getItem: (key) => (data.has(key) ? data.get(key) : null),
    setItem: (key, value) => data.set(key, String(value)),
  }
}

test('empty sign-in says which field is missing', () => {
  assert.equal(demoSignInError('', ''), 'Enter an email and a password.')
  assert.equal(demoSignInError('   ', '   '), 'Enter an email and a password.')
  assert.equal(demoSignInError('', 'secret'), 'Enter an email.')
  assert.equal(demoSignInError('ada@studio.dev', '  '), 'Enter a password.')
  assert.equal(demoSignInError('ada@studio.dev', 'secret'), null)
  assert.equal(demoSignInError('', '').includes('Invalid email or password'), false)
})

test('the first email is new and the same email is remembered without storing a password', () => {
  const storage = memoryStorage()
  assert.equal(hasDemoAccount('  Ada@Studio.dev ', storage), false)
  assert.equal(hasMetInfie(storage), false)
  rememberDemoAccount('  Ada@Studio.dev ', storage)
  assert.equal(normalizeDemoEmail('  Ada@Studio.dev '), 'ada@studio.dev')
  assert.equal(hasDemoAccount('ada@studio.dev', storage), true)
  assert.equal(hasDemoAccount('other@studio.dev', storage), false)
  assert.equal(hasMetInfie(storage), true)
  const saved = JSON.parse(storage.getItem(DEMO_ACCOUNTS_KEY))
  assert.deepEqual(saved, { 'ada@studio.dev': { signedIn: true } })
  assert.equal(JSON.stringify(saved).toLowerCase().includes('password'), false)
  assert.equal(JSON.stringify(saved).includes('secret'), false)
})

test('Meet Infie is once per browser, including the shared demo address', () => {
  assert.equal(DEMO_SIGN_IN_EMAIL, 'demo@isquared.dev')
  assert.equal(DEMO_SIGN_IN_PASSWORD, 'demo')
  const here = memoryStorage()
  assert.equal(hasMetInfie(here), false)
  rememberDemoAccount(DEMO_SIGN_IN_EMAIL, here)
  assert.equal(hasMetInfie(here), true)
  assert.equal(hasDemoAccount('ada@studio.dev', here), false)
  const elsewhere = memoryStorage()
  assert.equal(hasMetInfie(elsewhere), false)
  assert.equal(hasDemoAccount(DEMO_SIGN_IN_EMAIL, elsewhere), false)
})

test('sign-in and create account share the prefilled demo form', () => {
  const app = fs.readFileSync(path.join(import.meta.dirname, '../../src/app/App.tsx'), 'utf8')
  assert.match(app, /useState\(DEMO_SIGN_IN_EMAIL\)/)
  assert.match(app, /useState\(DEMO_SIGN_IN_PASSWORD\)/)
  assert.match(app, /const firstTime = !hasMetInfie\(window\.localStorage\)/)
  assert.match(app, /Nothing is emailed, and everything stays in this browser/)
  assert.match(app, /data-testid="create-account-button"[\s\S]*?onClick=\{enter\}/)
  assert.match(app, /whichever email you type/)
  assert.doesNotMatch(app, /Remember the email and password you typed/)
})

test('session feedback payload names the rating, note, and session', () => {
  const body = sessionFeedbackPayload({
    rating: 4,
    feedback: 'Smooth session',
    sessionName: 'Experiment schema and screens',
    honey: 'bot',
  })
  assert.equal(body._subject, SESSION_FEEDBACK_SUBJECT)
  assert.equal(body._subject, '[i² Feedback] Session completion')
  assert.equal(body._template, 'table')
  assert.equal(body._honey, '')
  assert.equal(body.rating, 4)
  assert.equal(body.feedback, 'Smooth session')
  assert.equal(body.sessionName, 'Experiment schema and screens')
})
