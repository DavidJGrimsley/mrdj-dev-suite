# Infie form transformations — implementation handoff

Task mapping: Unmapped. The user explicitly requested a new task between the current Quest Home Depth branch and the next planned branch. Do not mark an unrelated roadmap checkbox complete.

Control project: `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/project`; roadmap: `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/project/todo.md`. Source repository: https://github.com/DavidJGrimsley/mrdj-dev-suite (the control repository remote has not been verified).

## Task and sequencing

The user requests a way for Infie to transform between her forms, including Mist and Surge, during individual tutorial beats and at other times, controlled through state and callable functions. Inspect the existing product terminology, designs, assets and implementation before deciding the interaction details; preserve the intended form identities. Make the behavior reusable rather than embedding it exclusively in a tutorial.

This branch is intentionally stacked on the current unmerged Home branch: [draft PR #98](https://github.com/DavidJGrimsley/mrdj-dev-suite/pull/98), head `feat/quest-home-depth`, target `i2-companion`, in `DavidJGrimsley/mrdj-dev-suite`. At creation, its verified local and remote head was `6d26cc47e39945501f588b1e963fcbe239262d0f`. Task branch `infie-form-transformations`; immutable task base `feat/quest-home-depth` at that SHA. The user explicitly chose this sequence and intends to rebase later before merging this branch into `i2-companion`. Do not rebase, push, create a PR, merge, or modify the Home branch as part of setup; follow the user's later instructions.

Worktree: `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/mrdj-dev-suite-infie-form-transformations`. Source changes belong in this worktree. Generated non-app artifacts: `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/generated/`. Generated test apps: `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/test-apps/`. Do not read or disclose env-file contents or other secrets.

## Starting evidence and scope

- Existing companion form assets include `apps/i2-companion/assets/infie/infie-mist.glb`, `infie_glyph_realtime.glb`, `infie_surge_realtime.glb`, and `infie_compile_realtime.glb`; `infie-controller.glb` also exists. `apps/i2-companion/src/features/infie/infie-assets.ts`, `infie-state-machine.ts`, and `src/types/infie.ts` define existing forms and transition behavior. Inspect whether and how those paths apply to the Meta Spatial host before reuse.
- `apps/i2-ide-prototype/src/app/onboarding/revealLedger.ts` has a desktop beat-to-form map. Inspect actual Quest tutorial behavior and map beats deliberately to existing product intent; do not assume the desktop and Quest beat IDs align.
- Inspect `apps/i2-companion/tools/quest/spatialhost/SpatialHostActivity.kt`, `SpatialHostLogic.kt`, `SpatialHostLogicTest.kt`, `apps/i2-ide-prototype/src/spatial/meetInfie.ts`, `contracts.ts`, `panel.tsx`, the actual Quest tutorial, and `docs/quest/INFIE_MOTION.md`. Preserve the startup-crash fix, Meta Spatial SDK system ordering, existing mist rig and motion, Home Depth, tutorial completion/replay, reduced-motion behavior, phone path, and Viro alternate. Do not run competing XR sessions.
- Read applicable AGENTS.md, the project's Quest workflow and Meta SDK 0.15.0 documentation/skills. Find actual model animation clips and transition assets before choosing a transition strategy. A static cut or absent asset should not be misrepresented as a finished animated transformation; report limitations honestly.

## Expected result

Implement a coherent form state and callable transition interface that tutorial beats and future triggers can use. Support the actual available forms and existing product rules; handle transitions, repeated or interrupted requests, lifecycle, and reduced motion deliberately. Wire real Quest tutorial beats to it using verified mappings and demonstrate at least one non-tutorial invocation or an independently exercised API. Keep form appearance, orientation, animation, loading/error handling and performance safe on device. Preserve user-facing copy and existing behavior outside the task.

Validate meaningful state transitions including repeats, interrupted requests, tutorial beat changes, replay and reduced motion, as applicable. Run `npm run typecheck`, `npm run test:unit`, `npm run lint`, and `npm run expo-doctor` from `apps/i2-companion`; run the spatial panel build and browser tests from `apps/i2-ide-prototype`, relevant native/JVM tests and a Quest build. Run `git diff --check` and the required `mds doctor --fast` before commits. Capture on-headset video/screenshots of the actual transformations and test input/lifecycle where available; explicitly report device and build limitations rather than claiming unverified behavior. Follow project artifact-location rules.

Recommended worker: Tier 3 — GPT-6.3 Astra, high reasoning — 3D animation, native lifecycle, form state contracts, accessibility and device performance require coordinated judgment. Increase to xhigh if asset compatibility or motion/debugging proves difficult. The user will start the implementation session.
