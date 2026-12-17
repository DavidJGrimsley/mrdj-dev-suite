// Focused checks for Meet Infie auto-advance, the widgets host project, and chat drafts.
import test from 'node:test'
import assert from 'node:assert/strict'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const testDir = path.dirname(fileURLToPath(import.meta.url))
const onboardingDir = path.resolve(testDir, '../../src/app/onboarding')
const learnDir = path.resolve(testDir, '../../src/app/learn')

const esbuild = await import('esbuild')
const built = await esbuild.build({
  stdin: {
    contents: `
      export * from './onboardingTiming.ts';
      export * from './widgetsTourProject.ts';
      export * from './chatDraftMemory.ts';
      export * from '../learn/tutorialCompletion.ts';
    `,
    resolveDir: onboardingDir,
    loader: 'ts',
  },
  bundle: true,
  write: false,
  format: 'esm',
  platform: 'neutral',
  define: { 'import.meta.env.BASE_URL': '"/"' },
})
const mod = await import(`data:text/javascript;base64,${Buffer.from(built.outputFiles[0].text).toString('base64')}`)
void learnDir

const ACTION_BUTTONS = "I'll present Action Buttons specific to the next steps of your projects to save you time typing."
const JOKE = "I don't do much coding myself. I'll bet you don't either, or we wouldn't be talking. i² helps you focus on the big picture, but I won't hide your files or make them hard to edit by hand. Your ideas and abilities are what make you special and awesome. I'm here to amplify that."
const KEYBOARD = 'You can control this IDE in a number of ways. Of course you can use the keyboard and mouse.'
const GAMEPAD = "Or pick up a gamepad if that's more your groove."
const JOYSTICK = 'Prefer a joystick and programmable keypad? You can do that too.'

test('96 characters is short enough to auto-advance, and the cutoff is inclusive', () => {
  assert.equal(mod.MEET_INFIE_SHORT_LINE_CHARS, 96)
  assert.equal(ACTION_BUTTONS.length, 96)
  assert.equal('This is i² Home.'.length < 96, true)
  assert.ok(JOKE.length > 96)
  assert.equal(KEYBOARD.length <= 96, true)
  const qualifies = (line, extras = {}) => mod.meetInfieAutoAdvance({
    activeTutorial: 'meet-infie',
    beat: 'B12',
    readingTurn: true,
    consecutiveAutos: 0,
    line,
    ...extras,
  })
  assert.equal(qualifies(ACTION_BUTTONS), true)
  assert.equal(qualifies('x'.repeat(97)), false)
  assert.equal(qualifies('What a noob.', { beat: 'B03' }), true)
  assert.equal(qualifies('N'.repeat(160), { beat: 'B03', consecutiveAutos: 0 }), true)
  assert.equal(qualifies('What a noob.', { beat: 'B03', consecutiveAutos: 2 }), false)
  assert.equal(qualifies('Short line.', { activeTutorial: 'project-session' }), false)
  assert.equal(qualifies('Short line.', { readingTurn: false }), false)
})

test('reading dwell is halved while B06 transform video device dwell and still floor stay unchanged', () => {
  const ORCHESTRATOR = "I'm your agent orchestrator, worktree coordinator, and take the boring stuff out of building by showing you what you need when you need it."
  assert.equal(mod.readingDwellMs('What a noob.'), 300)
  assert.equal(mod.readingDwellMs('one two three four five six'), 330)
  assert.equal(mod.readingDwellMs(ACTION_BUTTONS), 935)
  assert.equal(mod.readingDwellMs(ORCHESTRATOR), 1320)
  assert.equal(mod.b06DeviceDwellMs('What a noob.'), 400)
  assert.equal(mod.b06DeviceDwellMs(KEYBOARD), 1330)
  assert.equal(mod.b06DeviceDwellMs('hi', 1600), 1600)
})

test('Meet Infie auto-advances B06 joystick and B07 orchestrator while treating interactive gates as resets', () => {
  const ORCHESTRATOR = "I'm your agent orchestrator, worktree coordinator, and take the boring stuff out of building by showing you what you need when you need it."
  const B07_TECH = "How technical should I be with you?"
  const B07_PARTNER = "I help manage your tasks and projects, even after weeks away. I know version control like Git, Perforce and Diversion, but you don't need it to use i². Think of me as an extension of yourself."
  const B07_HOTKEY = "Hold Alt and click this sentence. I'll explain it the way you just picked."
  const B08_NAV = "These three move you around. Click Project."
  const B10_MODELS = "Session Agents do the coding. Pick who you want on the team. I'm already included."
  const B11_BELL = "Your alerts, notifications and settings live here. I'll also help you manage the Global To-Do list which is for chores that aren't tied to a project — like updating SSL certificates on MyWebsite.com and has your tasks grouped by project and session. Click the bell to check it out."
  const B12_ORIGIN = "Are you starting something new, or bringing a project with you?"
  const B12_ACTION = "When something needs you next, I'll put a button for it right here."

  // Every new interactive gate refuses auto-advance even if readingTurn were passed true.
  for (const [beat, turnIndex, line] of [
    ['B07', 1, B07_TECH],
    ['B07', 3, B07_HOTKEY],
    ['B08', 0, B08_NAV],
    ['B10', 0, B10_MODELS],
    ['B11', 1, B11_BELL],
    ['B12', 2, B12_ORIGIN],
  ]) {
    assert.equal(mod.isMeetInfieInteractiveGate({ activeTutorial: 'meet-infie', beat, turnIndex }), true)
    assert.equal(mod.meetInfieAutoAdvance({
      activeTutorial: 'meet-infie',
      beat,
      turnIndex,
      readingTurn: true,
      consecutiveAutos: 0,
      line,
    }), false)
  }

  const lines = [
    ['B12', 0, 'Let me scoot over and make some room.'],
    ['B12', 1, 'This is i² Home.'],
    ['B12', 2, B12_ORIGIN],
    ['B12', 3, B12_ACTION],
    ['B20', 0, "Learn has the other tutorials whenever you're ready. Now go build cool stuff."],
    ['B06', 1, KEYBOARD],
    ['B06', 2, GAMEPAD],
    ['B06', 3, JOYSTICK],
    ['B07', 0, ORCHESTRATOR],
    ['B07', 1, B07_TECH],
    ['B07', 2, B07_PARTNER],
    ['B07', 3, B07_HOTKEY],
  ]
  let consecutive = 0
  const autos = []
  for (const [beat, turnIndex, line] of lines) {
    if (beat === 'B06' && line === KEYBOARD) consecutive = 0
    if (beat === 'B07' && turnIndex === 0) consecutive = 0
    const interactive = mod.isMeetInfieInteractiveGate({ activeTutorial: 'meet-infie', beat, turnIndex })
    const auto = mod.meetInfieAutoAdvance({
      activeTutorial: 'meet-infie',
      beat,
      turnIndex,
      readingTurn: !interactive,
      consecutiveAutos: consecutive,
      line,
    })
    autos.push(auto)
    consecutive = interactive ? 0 : auto ? consecutive + 1 : consecutive
  }
  assert.deepEqual(autos, [
    true, true, false, true, false,
    true, true, true,
    true, false, false, false,
  ])
})

test('hotkey try explanations adapt to Technical Level (plain language vs experienced/above jargon)', () => {
  const plain = mod.hotkeyExplanationForTechnicalLevel(0)
  assert.match(plain, /plain everyday words/i)
  assert.doesNotMatch(plain, /modifier|symbol|import/i)
  assert.ok(mod.hotkeyExplanationDwellMs(plain) >= 3500)
  assert.ok(mod.hotkeyExplanationDwellMs(plain) >= mod.readingDwellMs(plain) * 3)
  for (const idx of [2, 3, 4]) {
    const technical = mod.hotkeyExplanationForTechnicalLevel(idx)
    assert.match(technical, /modifier/i)
    assert.match(technical, /symbol/i)
    assert.match(technical, /import/i)
  }
})

test('Learn completion helpers: Meet Infie always Replay, others Replay only after completion with storage persistence', () => {
  const store = new Map()
  const fakeStorage = {
    getItem: (k) => (store.has(k) ? store.get(k) : null),
    setItem: (k, v) => store.set(k, v),
  }
  const initial = mod.readCompletedTutorials(fakeStorage)
  assert.equal(mod.tutorialActionLabel('meet-infie', initial), 'Replay')
  assert.equal(mod.tutorialActionLabel('project-session', initial), 'Start')
  assert.equal(mod.tutorialActionLabel('widgets', initial), 'Start')
  assert.equal(mod.tutorialActionLabel('generate', initial), 'Start')
  assert.equal(mod.tutorialActionLabel('import', initial), 'Start')

  const afterWidgets = mod.markTutorialCompleted(initial, 'widgets')
  mod.writeCompletedTutorials(afterWidgets, fakeStorage)
  const reloaded = mod.readCompletedTutorials(fakeStorage)
  assert.equal(mod.tutorialActionLabel('meet-infie', reloaded), 'Replay')
  assert.equal(mod.tutorialActionLabel('widgets', reloaded), 'Replay')
  assert.equal(mod.tutorialActionLabel('import', reloaded), 'Start')
})

test('the widgets host is the first active usable project', () => {
  const projects = [
    { id: 'experimemo', active: true, wired: true },
    { id: 'pet', active: true, wired: true },
    { id: 'nothotdog', wired: true },
    { id: 'field-notes', active: true, wired: true },
    { id: 'tutorial-demo', active: true, wired: true },
  ]
  const options = {
    demoProjectId: 'tutorial-demo',
    isImported: (id) => id === 'field-notes',
  }
  assert.equal(mod.firstActiveUsableProject(projects, options).id, 'experimemo')
  assert.equal(mod.firstActiveUsableProject(projects.slice(1), options).id, 'pet')
  assert.equal(mod.firstActiveUsableProject([
    { id: 'field-notes', active: true, wired: true },
    { id: 'tutorial-demo', active: true, wired: true },
    { id: 'nothotdog', wired: true },
  ], options), null)
})

test('chat drafts survive a screen change and an empty draft is kept', () => {
  const home = mod.chatDraftKey('home')
  const pet = mod.chatDraftKey('project', 'pet')
  const session = mod.chatDraftKey('session', 'add-comments')
  mod.writeChatDraft(home, 'home note')
  mod.writeChatDraft(pet, 'pet note')
  mod.writeChatDraft(session, 'session note')
  assert.equal(mod.readChatDraft(home), 'home note')
  assert.equal(mod.readChatDraft(pet), 'pet note')
  mod.writeChatDraft(pet, '')
  assert.equal(mod.readChatDraft(pet), '')
  assert.equal(mod.readChatDraft(session), 'session note')
  assert.equal(mod.readChatDraft(mod.chatDraftKey('project', 'other')), '')
})
