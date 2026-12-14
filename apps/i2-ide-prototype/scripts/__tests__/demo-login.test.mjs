// Local demo sign-in: any non-empty email and password, no stored password, Meet Infie once per email.
import assert from 'node:assert/strict'
import test from 'node:test'
import {
  DEMO_ACCOUNTS_KEY,
  demoSignInError,
  hasDemoAccount,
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
  rememberDemoAccount('  Ada@Studio.dev ', storage)
  assert.equal(normalizeDemoEmail('  Ada@Studio.dev '), 'ada@studio.dev')
  assert.equal(hasDemoAccount('ada@studio.dev', storage), true)
  assert.equal(hasDemoAccount('other@studio.dev', storage), false)
  const saved = JSON.parse(storage.getItem(DEMO_ACCOUNTS_KEY))
  assert.deepEqual(saved, { 'ada@studio.dev': { signedIn: true } })
  assert.equal(JSON.stringify(saved).toLowerCase().includes('password'), false)
  assert.equal(JSON.stringify(saved).includes('secret'), false)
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
