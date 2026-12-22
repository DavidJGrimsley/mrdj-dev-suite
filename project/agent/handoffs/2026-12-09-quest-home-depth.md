# Quest Home Depth — coordinator handoff

Task mapping: Unmapped. The user selected the next branch in the Quest plan. No exact Quest Home Depth checkbox was found in the control roadmap; do not mark a broader roadmap item complete.

Control repository: `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/project`; roadmap: `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/project/todo.md`. Source repository: https://github.com/DavidJGrimsley/mrdj-dev-suite. The control repository remote was not verified.

Dependency and provenance: [PR #97](https://github.com/DavidJGrimsley/mrdj-dev-suite/pull/97) merged `feat/quest-meet-infie` into `i2-companion` at `35bd36919e60304b84d36b24c34c889c299b23b6`. Open draft [PR #94](https://github.com/DavidJGrimsley/mrdj-dev-suite/pull/94) has head `i2-companion` at that SHA and targets `main`. Immutable task base: `origin/i2-companion` at `35bd36919e60304b84d36b24c34c889c299b23b6`. The user selected the supplied plan and its integration-branch sequence.

Branch: `feat/quest-home-depth`. Worktree: `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/mrdj-dev-suite-quest-home-depth`. Goal: build the desktop-grounded Quest Home Depth described below. This is an implementation handoff; branch setup did not start any agent.

Required artifact destinations: generated non-app artifacts `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/generated/`; generated test apps `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/test-apps/`. Source changes belong in the selected worktree. Preserve secrets; do not read or disclose env-file contents.

Desktop visual references: `C:/Users/DJLeg/Pictures/Screenshots/Screenshot 2026-11-23 171712.png`, `C:/Users/DJLeg/Pictures/Screenshots/Screenshot 2026-11-23 165637.png`, `C:/Users/DJLeg/Pictures/Screenshots/Screenshot 2026-11-23 171729.png`. Full plan: `C:/Users/DJLeg/Downloads/iSquared_VR_Depths_Branch_Prompts.md`.

Read root and applicable nested AGENTS.md, relevant Expo and official Quest skills, `docs/quest/AGENT_WORKFLOW.md`, `docs/quest/QUEST_REFERENCE_MAP.md` and `docs/quest/INFIE_MOTION.md`. Preserve the existing Meet Infie tutorial, sign-in, reduced motion, phone path, Viro variant, Meta SDK system ordering, and startup-crash fix. PR #97 reports the corrected startup callback was verified on the Quest but worn-headset rendering acceptance remains pending; do not represent that as complete. Do not build the full Project or Session Depth or general spatial window manager in this task. Ensure Home navigation carries the actual project ID without suggesting unavailable backend capabilities are live.

Validation: run `npm run typecheck`, `npm run test:unit`, `npm run lint`, and `npm run expo-doctor` from `apps/i2-companion`; run the spatial panel build and browser tests from `apps/i2-ide-prototype`, plus applicable native and phone/legacy build checks. Run `mds doctor --fast` before any commit per root AGENTS.md and `git diff --check`. Record exact results. Compare desktop-vs-Quest captures, test chat, project navigation, 3D Infie and orientation in headset, and report commit, discrepancies, risks, and unverified criteria. Never claim device interaction or visual acceptance from simulation alone.

Recommended worker: Tier 3 — gpt-6.2-astra — shared React UI, native spatial hosting, navigation and on-device visual behavior require cross-cutting judgment.

**Shared quality gates, every branch:**
1. Inspect the actual source, source-level design tokens, and the user-provided desktop screenshot(s) before producing user-facing UI. Screenshot alone is not enough; code alone is not enough.
2. No internal strings in production UI: `Spatial Home Proof`, `Meta Spatial SDK`, `Test DOM Button`, `Submitted:`, `OpenXR`, `Viro`, `layer slots`, etc. Diagnostics must live in debug-only screens/logs and never masquerade as product copy.
3. No `ViroText`-rendered production UI, no 3D glyph meshes, no duplicate custom UI drawing framework. Use original React/CSS DOM for panels where possible, with fallback to Android view/Compose only when justified.
4. Controller interaction, text editing, scrolling, hover, focus, and keyboard must work IN HEADSET, not merely in Chrome desktop or headless tests.
5. Capture a Quest screenshot or video; compare the flattened UI panel with the corresponding desktop screenshot in layout, font, copy, colors, spacing, and hierarchy. Report deviations; do not claim pixel perfect based only on simulated tests.
6. No invasive refactor beyond the branch scope. Changes to Android native configuration must be idempotent across Expo prebuilds, with one documented Quest build pathway and a preserved phone build pathway.
7. Test cold start, normal use, recenter, turning 90° and 180°, moving around the room, app pause/resume, and controller input. Ensure panels remain readable and never show their backs unexpectedly.
8. Write a concise handoff with commit, files, actual screenshot evidence, passed/failed tests, risks, and next branch prerequisites. One concrete functioning milestone before more abstraction.
9. Use official documentation available to the agent through Expo Skills/MCP and Meta VR CLI/MCP. Do not invent APIs from training data.
10. When blocked by hardware or tooling, report exactly what cannot be verified; do not replace failed integration with placeholder copy that looks like a finished feature.


## Branch 3 — `feat/quest-home-depth`

### Paste into coding agent

```text
Build the production-facing i2 Home Depth, visually grounded in the desktop screenshot supplied by the product owner and the actual Vite source (`apps/i2-ide-prototype/src/app/App.tsx`, `src/app/home/HomeWhatsNext.tsx`, `src/app/onboarding/HomeConversationSlide.tsx`, `src/app/widgets/WidgetDock.tsx`, `src/styles/index.css`). Branch `feat/quest-home-depth` from updated integration.

NO mock 'Spatial Home Proof' panel. Do not show the SDK name, status counters, Test DOM Button, debug logs, or 'Submitted: message'. Do not replace a conversation UI with a text field plus developer log. Render the desktop-derived chat bubble component, actual send/input semantics, Infie presentation, What's Next and Approve Plan actions, Active Projects cards, project import/generation actions, and relevant global navigation. Reuse actual React/CSS wherever feasible: avoid manually recreating i2 cards/buttons in Kotlin Canvas or Viro geometry.

Use the screenshot as visual acceptance: i² logo/header hierarchy, deep dark background, green and teal accents, Space Grotesk/M PLUS Rounded typography, card radius, spacing, project tiles, and conversation composer. The product owner can supply an updated screenshot; store it with a brief visual QA note and compare every visible component. Adapt physical size and grouping to headset legibility while retaining product identity; do not force all desktop pixels into an unreadably tiny panel.

3D Infie is REQUIRED in Home Depth. Position it in the main visual composition, independent of DOM UI, without covering text or blocking buttons. Project and Session will not require it. The default Home experience can initially be one cohesive panel with Infie in 3D, while the future window manager will allow splits.

Connect real navigation: opening a project transitions to Project Depth with correct project ID, chat input yields correctly attributed chat bubbles in the shared state (a mocked assistant response must be explicitly demo-state, not a fake live agent), and other actions preserve currently supported semantics. Exclude desktop-only `SCREEN 1 / SCREEN 2` and screen-simulator toggles. Show suitable user-facing unavailability states where backend features are not implemented.

Done when the Home Depth is recognizably the screenshot, with the same functional project cards/chat conventions, animated 3D Infie, correct user-facing copy, and verified Quest interaction and orientation. Provide desktop-vs-Quest capture and a discrepancy checklist before a PR.
```
