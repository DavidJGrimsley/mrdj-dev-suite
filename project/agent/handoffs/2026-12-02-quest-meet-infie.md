# Quest Meet Infie — coordinator handoff

Task mapping: Unmapped. The user selected the next branch in the attached plan; no exact Quest Meet Infie checkbox was found in the control roadmap. Do not mark a broader roadmap task complete.

Control repository: `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/project`; roadmap: `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/project/todo.md`. Source remote: https://github.com/DavidJGrimsley/mrdj-dev-suite. The control repository remote is not verified.

Dependency and provenance: [PR #96](https://github.com/DavidJGrimsley/mrdj-dev-suite/pull/96) merged `feat/quest-depth-foundation` into `i2-companion` at `c7c0db54f1e3928543ed24c829bd848cf31e57ae`. Draft [PR #94](https://github.com/DavidJGrimsley/mrdj-dev-suite/pull/94) has head `i2-companion` at that SHA and targets `main`. Immutable task base: `origin/i2-companion` at `c7c0db54f1e3928543ed24c829bd848cf31e57ae`. The user selected the supplied plan and its integration-branch sequence.

Branch: `feat/quest-meet-infie`. Worktree: `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/mrdj-dev-suite-quest-meet-infie`. Goal: implement the independent VR onboarding experience described below.

Required artifact destinations: generated non-app artifacts `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/generated/`; generated test apps `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/test-apps/`. Source changes belong in the worktree. Preserve secrets; do not read or disclose env-file contents.

Desktop visual references: `C:/Users/DJLeg/Pictures/Screenshots/Screenshot 2026-11-23 171712.png`, `C:/Users/DJLeg/Pictures/Screenshots/Screenshot 2026-11-23 165637.png`, `C:/Users/DJLeg/Pictures/Screenshots/Screenshot 2026-11-23 171729.png`. Full plan: `C:/Users/DJLeg/Downloads/iSquared_VR_Depths_Branch_Prompts.md`.

Read root and applicable nested AGENTS.md, relevant Expo and official Quest skills, and `docs/quest/AGENT_WORKFLOW.md` / `docs/quest/QUEST_REFERENCE_MAP.md`. Preserve the existing Depth foundation, phone path, and Viro variant. Do not implement full Home, Project, or Session Depths or claim unsupported live capabilities. Respect the user's coordination boundary; no agent has been started as part of branch setup.

Validation: run `npm run typecheck`, `npm run test:unit`, `npm run lint`, and `npm run expo-doctor` from `apps/i2-companion`, plus applicable Android build and phone/legacy regression checks. Before any commit, run `mds doctor --fast` per root AGENTS.md. Run `git diff --check`. Report exact commands and results, Quest screenshot/video and device test evidence, deviations, commit, risks, and unverified criteria. Do not claim Quest interaction or visual acceptance without on-device evidence.

Recommended worker: Tier 3 — gpt-6.2-astra — native XR onboarding, animation, accessibility, persistence and device verification require cross-cutting judgment.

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


## Branch 2 — `feat/quest-meet-infie`

### Paste into coding agent

```text
Build the real 'Meet Infie' VR tutorial as a separate ONBOARDING EXPERIENCE, not a Depth, on the verified Meta Spatial SDK host. Branch `feat/quest-meet-infie` from updated `i2-companion`.

Inspect the desktop Meet Infie/onboarding flows in `apps/i2-ide-prototype/src/app/onboarding/` and any existing tutorial/Infie state machines in `apps/i2-companion/src/features/infie/`, `src/stores/tutorial-store.ts`, and `src/features/tutorials/`. Reuse actual copy, brand language, artwork, timings, model assets, and real completed-state semantics. Do not fabricate tutorial content or generic 'Spatial SDK proof' labels.

3D Infie is MANDATORY here. Use current supplied GLBs, prioritizing `infie-mist.glb`, while verifying animation and correct lighting/scale/orientation. Position Infie as a friendly separate entity near a readable tutorial panel, not trapped inside a 2D rectangle. The model must not intercept panel clicks. Keep the tutorial panel upright and facing the user, with controlled movement. Show real HTML/CSS speech bubbles and controls matching i2; do not render UI prose as 3D meshes.

Implement a small, deliberate progression that introduces Infie, facing/recentering, targeting/selecting a panel, chat input, window grasp/move (if branch 4 is not yet implemented, explain without faking a completed action; defer an interactive window lesson to a later addition), and entering Home Depth. Include Skip, Back, Next where appropriate, controller-accessible controls, reduced-motion path, and persisted completion so users are not forced through it on every launch. Keep it extendable: later window-interaction exercises can be appended after window management lands.

Done when: animated 3D Infie + readable real tutorial panels appear as distinct spatial entities, user can complete or skip the tutorial in Quest, completion persists, Home navigation fires an actual route/state transition, and screenshots/video show correct layout and orientation. No diagnostic or developer-facing copy in the experience.
```
