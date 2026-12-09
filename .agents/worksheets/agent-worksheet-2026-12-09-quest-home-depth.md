# Quest Home Depth Implementation

- Status: ACTIVE
- Task source: user-approved Quest Home Depth plan at https://chatgpt.com/space/page_d3509bfe273081919a20cc4c14da381d
- Starting commit: `a7a34f7391f5b4d1b3d08ba22c5c37dfc004e43b` on `feat/quest-home-depth`
- Workspace: source worktree `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/mrdj-dev-suite-quest-home-depth`; non-app artifacts go in `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/generated/`; test apps go in `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/test-apps/`.

## Accepted requirements

- Finish the three Quest Home areas: Active Projects, the New Project row, and the seven desktop Header controls.
- Arrange chat on the left, projects and New Project row on the right, 3D Infie high near center, and the Control Panel below.
- Start with Pet Show and Tell (`pet`) and Not Hotdog (`nothotdog`). Project cards and Project control must share the selected project ID.
- Generate and Import remain visible and explain Quest availability when selected. They do not change Active Projects.
- Project selection animates Home elements past and behind the viewer, then brings in one card reading `Project depth for <project>`. Preserve ID. Calm mode lands with a simple fade.
- Keep broader Project Depth content, full generation/import flows, widgets gallery, and unrelated desktop flows for later work.
- Preserve Meet Infie, sign-in, phone path, legacy Viro path, startup behavior, and product-facing UI standards from the handoff.
- Inspect the actual desktop source and supplied screenshot. Verify as much as possible with source checks, spatial/browser/native builds, and tests. Report worn-headset items that need user/device interaction without claiming them complete.

## Findings and gates

- Inspected `project/agent/handoffs/2026-12-09-quest-home-depth.md`, root and nested `AGENTS.md`, `docs/quest/AGENT_WORKFLOW.md`, `docs/quest/QUEST_REFERENCE_MAP.md`, `docs/quest/INFIE_MOTION.md`, Meta Quest skills (`hz-spatial-sdk`, `metavr-cli`), desktop screenshots (`Screenshot 2026-11-23 165637.png`, `171712.png`, `171729.png`), and actual Vite/Spatial SDK source before editing.
- Implementation complete locally; no staging, commits, pushes, PRs, branch switches, or extra worktrees performed.
- A Quest 3S is connected. The Quest Spatialhost APK was installed and cold-launched successfully; the CLI crash scan found no crash signal.
- JamSession implementation used Gemini 4 Neon (Google/Antigravity); no OpenAI model was used as a JamSession worker. The worker completed, and Codex made a final scope/copy pass afterward.
- The initial `:app:assembleSpatialhost` attempt hit `java.io.IOException: There is not enough space on the disk` during CMake/NDK native compilation on `F:`. Retrying with `QUEST_CXX_ROOT=D:\QuestHomeDepthCxx` succeeded. `:app:compileSpatialhostKotlin` and all 46 `:app:testSpatialhostUnitTest` JVM tests passed cleanly.

## Plan

1. [x] Inspect the current Home/native host and desktop UI and preserve the existing user flow.
2. [x] Add the project area, New Project availability states, and all seven Control Panel actions.
3. [x] Add project-ID navigation and the Home-to-Project landing animation, including Calm mode and input/focus handling.
4. [x] Run scoped project checks and builds, inspect the diff, and record headset-only follow-up.

## Files changed

- `apps/i2-ide-prototype/src/spatial/contracts.ts` — live `project` depth context (`pet` | `nothotdog`), `DepthTransitionState`, `depth.openProject`, and `depth.home` contract validation.
- `apps/i2-ide-prototype/src/spatial/homeData.ts` — desktop-grounded Active Projects catalog (`pet`, `nothotdog`), framework picker items, and honest Quest availability/status copy.
- `apps/i2-ide-prototype/src/spatial/panel.tsx` — `Surface.PROJECTS` (Active Projects + Generate New Project split button + framework picker + Import Project), `Surface.PROJECT` (single `Project depth for <project>` landing card with `Back to Home`), updated `Surface.CONTROLS` (all 7 desktop Header actions with inline tray, excluding `SCREEN 1 / SCREEN 2`), and Motion/Calm fade + duplicate-input/focus gating.
- `apps/i2-ide-prototype/src/spatial/panel.css` — desktop-inspired opaque-fill styles for `AlphaMode.PREMULTIPLIED`, Motion/Calm depth fade keyframes, and high-contrast active/hover control states.
- `apps/i2-companion/tools/quest/with-quest-spatial-host.cjs` — idempotent `ids.xml` registration for `spatial_host_projects` and `spatial_host_project`.
- `apps/i2-companion/tools/quest/spatialhost/SpatialHostLogic.kt` — Home Depth spatial slots (chat left `-26°`, projects right `+27°`, 3D Infie high near center `0°`/`+0.32 m`, centered Control Panel `0.66 × 0.148 m` below), `HomeProjects`, `DepthMode`, and `DepthNavigator` (Motion fly-past + approaching card, Calm stationary simple fade, duplicate rejection, pause freeze, mid-transition recenter).
- `apps/i2-companion/tools/quest/spatialhost/SpatialHostActivity.kt` — `Surface.PROJECTS` and `Surface.PROJECT` flat-quad panels, cross-panel IME dismissal observer on `projectsEntity`, Lesson-to-Home glide, Home-to-Project Motion/Calm transitions without touching camera/viewOrigin, multi-panel yaw following, and recenter/pause recovery.
- `apps/i2-ide-prototype/scripts/__tests__/spatial-panel.test.mjs` — updated contract/browser tests + new Quest Home Depth browser test covering Active Projects, New Project availability, all 7 Header actions, and Motion/Calm Home-to-Project transitions.
- `apps/i2-companion/tests/quest-spatial-host.test.ts` — updated contract, plugin `ids.xml`, flat-quad input routing, and forbidden-string assertions for all 5 surfaces and `homeData.ts`.
- `apps/i2-companion/tools/quest/spatialhost/SpatialHostLogicTest.kt` — added JVM tests for `depth.openProject`/`depth.home` protocol, Home Depth spatial clearances, and `DepthNavigator` Motion/Calm/duplicate/pause/recenter behavior.
- `.agents/worksheets/agent-worksheet-2026-12-09-quest-home-depth.md` — this worksheet.

## Validation and handoff

- `apps/i2-ide-prototype`:
  - `npm run build:spatial` — PASS (built `dist-spatial-panel` in 1.10s).
  - `npm run build` — PASS (desktop Vite build succeeded in 3.32s).
  - `node --test scripts/__tests__/spatial-panel.test.mjs` — PASS (6/6 passed after final scope/copy fixes).
  - `node --test --test-name-pattern='Quest Home Depth' scripts/__tests__/spatial-panel.test.mjs` with `SPATIAL_SHOT_DIR=F:/SoftwareDev/mrdj-dev-suite-i2Workspace/generated/quest-home-depth-captures` — PASS (1/1 passed); refreshed `11-project-depth-pet.png` and visually confirmed the compact title + Back to Home card.
- `apps/i2-companion`:
  - `npm run typecheck` — PASS (0 errors).
  - `npm run test:unit` — PASS (38/38 passed, 0 failed).
  - `npm run lint` — PASS (0 ESLint errors, 10 pre-existing warnings, Prettier clean).
  - `npm run expo-doctor` — PASS (21/21 checks passed).
  - `npx mds doctor --fast` — PASS (`score 95/100`, 0 errors, 1 warning: web SEO metadata).
  - Phone/web regression check (`QUEST_BUILD` unset): `npx expo config --json` resolved `name="i2 Companion"`, `orientation="default"`, `has_quest_spatial=False`; `npm run build:web` — PASS.
  - Quest Android prebuild (`QUEST_BUILD=1`, `npx expo prebuild --platform android --no-install`) — PASS.
  - Gradle JVM suite (`.\gradlew.bat :app:testSpatialhostUnitTest -I ..\tools\quest\short-cmake.gradle --no-build-cache`) — PASS (`:app:compileSpatialhostKotlin` + all 46/46 `SpatialHostLogicTest` JVM tests passed, including SDK 0.15.0 `SystemManager.sortSystems` startup ordering).
  - Gradle APK assembly (`:app:assembleSpatialhost -I ..\tools\quest\short-cmake.gradle --no-build-cache`, `QUEST_CXX_ROOT=D:\QuestHomeDepthCxx`) — PASS (`BUILD SUCCESSFUL` in 1m 48s); APK size 187.9 MB.
  - MetaVR install to Quest 3S (`metavr app install ... --replace`) — PASS.
  - Cold launch (`metavr app launch com.mrdj.i2companion.spatial --cold-start --wait-for-idle --verify --verify-window 5`) — PASS; focused and idle in 363 ms, no crash signal in logcat.
  - Device screenshot via both MetaCam and Android screencap returned black, so the app launch is verified but its rendered in-headset visuals were not confirmed by capture.
- Repo hygiene:
  - `git diff --check` — PASS (exit 0).
- Pending owner/headset verification (NOT claimed passed):
  - Inspect the app in the worn Quest 3S: desktop-vs-Quest capture comparison, left chat / right projects / high-center 3D Infie / lower Control Panel framing and legibility, controller ray + hand poke + soft keyboard dismissal, Motion fly-past behind viewer + approaching card comfort, Calm simple fade, recenter, 90°/180° turning, room movement, pause/resume, and PR #97's still-pending worn-headset Infie mist rendering acceptance.
- Keep the worksheet ACTIVE while APK assembly and worn-headset verification remain.
