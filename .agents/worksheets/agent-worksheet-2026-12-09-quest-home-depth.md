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
- Initial implementation is committed and pushed on `feat/quest-home-depth` as `f6fb690`; draft PR #98 targets `i2-companion`.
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

## Follow-up: orientation and persistent control bar

- User correction: screenshot shows Active Projects on the viewer's left and chat on the right; switch them so chat is left and projects are right.
- Keep the Control Panel visible in both Home and Project depths and throughout transitions. Its spatial pose remains stationary while the other Home elements animate.
- Widen the bar modestly for spacing and revisit a gentle curve using the generated investigation at `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/generated/curvedControlPanelReport.md`.
- User explicitly requested a Claude Opus + Gemini Neon ping-pong plan, followed by Gemini Hydrogen implementation. Keep delegated model work to those providers; no OpenAI models.
- The first Grok request below was a naming misunderstanding; it produced no analysis. User corrected the planner pair to Opus + Neon.
- Current source evidence: signs on `HOME_MESSAGES_YAW_RAD` / `HOME_PROJECTS_YAW_RAD` are opposite the rendered screenshot; `HostLayout.PROJECT` hides controls; `DepthNavigator.frame()` moves and hides controls during Motion/Calm transitions. The curved-panel report records the previous curved input failure as unresolved and recommends a standard SDK cylinder path or segmented flat panels with real headset ray/poke acceptance.
- Starting follow-up revision: PR #98 head `f6fb690fdebef843eabcb3148b4f78a1f6a4e23b`.
- Follow-up plan: [x] complete two-seat ping-pong plan and resolve the curve approach; [x] implement orientation, persistent static controls and debug curve calibration; [x] validate and report worn-input verification limits.

### Planning decisions

- Preserve the existing shared viewer-right convention; change Home chat yaw to +26 degrees and projects yaw to -27 degrees, and reverse fly-past spread according to each slot's sign. Tests must use actual +Z-forward viewer coordinates.
- Widen controls from 0.66 to 0.72 m, increase spacing, and keep the bar visible and static through both directions of Motion and Calm and in Project depth. Remove control fade/DOM unmount, but preserve Home element animation. Protect Project-to-Project and replay actions while allowing Motion, Settings and information trays.
- Maintain clearance between passing panels and the persistent bar, sample motion in tests, and preserve recenter/pause behavior. The Lesson-to-Home chat glide becomes shorter after the sign correction.
- Previous true cylinder input alignment was not proven. Keep flat input as default; provide a debug-only standard SDK cylinder calibration path with flat reference, no custom mesh or collision priority, axis and arc-midpoint hypotheses, radius 2 m, width 0.72 m arc length. Real worn controller-ray and direct-poke acceptance is required before making it default. See `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/generated/curvedControlPanelReport.md`.
- Planning: Claude Opus high/read session `498bbc95-797a-455a-8d12-7e1151d8a110` produced independent draft, challenged the candidate and integrated the plan. Gemini Neon high sessions `a2df2ddc-9661-4cf9-abbd-1c778bb73edf` and `494abde5-8277-4400-80c1-fc058905f92c` produced independent draft and challenge in their transcripts despite exit 1. One challenge round completed. Exact Opus synthesis in that session's final response; automatic worksheet logging is unavailable on Windows due to `fcntl`.

### Follow-up implementation & validation (Gemini Hydrogen)

- Implemented source and test changes:
  - `apps/i2-companion/tools/quest/spatialhost/SpatialHostLogic.kt`: `HOME_MESSAGES_YAW_RAD = 0.4537856f` (+26 deg, viewer-left `-X`), `HOME_PROJECTS_YAW_RAD = -0.4712389f` (-27 deg, viewer-right `+X`), `CONTROLS_WIDTH_M = 0.72f`, `HostLayout.PROJECT.showsControls = true`, stationary `controlsPlacement` in `DepthNavigator.frame()`, bidirectional outward spread + cubic-eased `DEPTH_PASS_LIFT_M = 0.26f` / `DEPTH_PASS_SPREAD_M = 0.48f`, `DepthNavigator.openProject` Home-only guard, and `ControlsCurveCalibrationMode` / `StageLayout.controlsCalibrationOrigin` / `StageLayout.controlsFlatReference`.
  - `apps/i2-companion/tools/quest/spatialhost/SpatialHostActivity.kt`: proven flat `QuadShapeOptions` default, `BuildConfig.DEBUG`-only `CylinderShapeOptions(2.0f, 0.72f, 0.148f)` calibration path with separate axis/midpoint poses + optional `CONTROLS_FLAT_REF`, stationary visible `controlsEntity` through `HostLayout.PROJECT` and transitions, and `IsdkCurvedPanel` diagnostics without custom mesh or priority override.
  - `apps/i2-companion/tools/quest/with-quest-spatial-host.cjs`: `spatial_host_controls_flat_ref` ID registration.
  - `apps/i2-ide-prototype/src/spatial/panel.tsx` and `panel.css`: `922 x 189 px` (0.72 m) controls layout, persistent non-fading controls DOM (`data-depth-transition="idle"`) across transitions & Project depth, Project-depth `Project`/`Learn` safety guards while keeping `Motion`/`Settings`/status trays active, and debug-only `CURVE_CAL_MODE` calibration strip.
  - Tests updated: `apps/i2-ide-prototype/scripts/__tests__/spatial-panel.test.mjs`, `apps/i2-companion/tests/quest-spatial-host.test.ts`, and `apps/i2-companion/tools/quest/spatialhost/SpatialHostLogicTest.kt` (`+Z` viewer coordinates across rotated headings, 90 Hz Home<->Project clearance sampling >= 0.05 m, Lesson-to-Home shorter glide, Project-depth control safety, and calibration origin geometry).
- Meta Spatial SDK 0.15.0 reconciliation:
  - `CylinderShapeOptions(radius, width, height)` uses standard `PanelShapeConfig.generateSceneMeshCreator()` (`cylinderMeshCreator$lambda$5` -> `SceneMesh.cylinderSurface`), and `IsdkComponentCreationSystem`/`IsdkSystem` auto-computes `IsdkCurvedPanel` (`cylinderRadiusToFovDegrees(0.72, 2.0)` ≈ `20.626 deg`).
  - `libMetaSpatialSDKIsdk.so` (`0x22848c`->`0x2285a0`) branches on `[x8 + 0x200] == 1` to apply rotated-radius offset before `CurvedPanelCompositeSurface::setPose`, confirming why both `CYLINDER_AXIS` and `CYLINDER_MIDPOINT` hypotheses are tested in debug calibration while keeping `QuadShapeOptions` default.
- Validation results:
  - `apps/i2-ide-prototype`: `npm run build:spatial` (1.04s), `npm run build` (2.93s), `node --test scripts/__tests__/spatial-panel.test.mjs` — PASS (6/6).
  - `apps/i2-companion`: `npm run lint` (0 errors, 10 pre-existing warnings, Prettier clean), `npm run typecheck` (PASS), `npm run test:unit` (38/38 PASS), `npm run expo-doctor` (21/21 PASS), `npx mds doctor --fast` (95/100, 0 errors, 1 warning: web SEO metadata), phone/web (`QUEST_BUILD` unset) `npx expo config --json` + `npm run build:web` (PASS).
  - Quest Android: `QUEST_BUILD=1 npx expo prebuild --platform android --no-install` (PASS), `.\gradlew.bat :app:testSpatialhostUnitTest -I ..\tools\quest\short-cmake.gradle --no-build-cache --rerun-tasks` (46/46 PASS), `.\gradlew.bat :app:assembleSpatialhost -I ..\tools\quest\short-cmake.gradle --no-build-cache` with `QUEST_CXX_ROOT=D:\QuestHomeDepthCxx` (BUILD SUCCESSFUL).
  - Device install & launch attempt (`3487C10J3706TQ`): `adb install -r ...app-spatialhost.apk` succeeded (`Performing Streamed Install / Success`). Cold launch via `metavr app launch` timed out waiting for focus (`com.oculus.vrshell/com.oculus.panelapp.qam.QuickActionsMenuActivity`) and `dumpsys power` showed `mWakefulness=Asleep` (headset unworn, `pidof` empty after `KEYCODE_WAKEUP` + `am start`).
- Remaining worn-headset acceptance & safety limits (NOT verified on device yet):
  - Worn visual verification of left chat / right projects orientation, `0.72 m` stationary controls across transitions and Project depth, and fly-behind comfort.
  - Worn controller-ray and direct hand-poke verification on the flat `0.72 m` default and on debug `?debugMode=1&curveCal=axis|midpoint|flat` (`CONTROLS_FLAT_REF`) before ever considering cylinder curvature as default.

## Jam Session log

- 2026-12-09: Initial Grok 4.7 high/read request, session `f58d9c77-d701-4325-baef-3b453969c201`, was a provider-name misunderstanding. It produced no analysis and is not a planning seat. The launch returned HTTP 402 `Grok Build usage balance exhausted`. User corrected the intended planner pair to Claude Opus + Gemini Neon. Jam Session's automatic worksheet log failed on Windows (`ModuleNotFoundError: No module named 'fcntl'`); recorded manually. Source, report, and index hashes matched the pre-run baseline; no unexpected writes detected.
- 2026-12-09: Opus alias launch failed before dispatch because `jamsession_failover.py` imported unsupported Windows `fcntl`. Exact `claude-opus-5-5-medium` attempt created session `990de54d-231d-4a81-a13b-8178d2b07e44` but returned provider unavailable because that model could not be confirmed/accessed; model picker also failed on `fcntl`, and Claude Code reported this worktree is not trusted. No analysis was returned. Do not bypass the trust gate or substitute a planner without user direction. Jam Session's worksheet logger again failed on Windows (`ModuleNotFoundError: No module named 'fcntl'`).

## Follow-up: Quest 3S touch/pinch & Projects window lockout investigation and fix

- Preserved foreground device state (`com.mrdj.i2companion.spatial` PID `29164` left untouched; zero `adb logcat -c`, zero install/launch, zero headset settings modified).
- Live evidence analyzed (`F:/SoftwareDev/mrdj-dev-suite-i2Workspace/generated/quest-home-input-2026-12-09.log` and `quest-home-input-system-2026-12-09.log`) + Meta Spatial SDK `0.15.0` bytecode (`IsdkSystem`, `Scene`, `SceneObject`, `PanelSceneObject`, `PanelDisplayBase`, `PanelInputListener`) + `libMetaSpatialSDK.so` (`HandsHSR::update`):
  - **Root Cause 1 (Right-hand index pinch `ButtonA` dropped on floating panels)**: `HandsHSR::update` maps `XrHandTrackingAimStateFB::status` index pinch (`0x4`) to `ButtonBits.ButtonA` (`1` Right) / `ButtonX` (`4` Left) on `Controller` (`type = HAND`). Because floating panel settings previously stripped `ButtonBits.ButtonA` globally from `PanelInputOptions.clickButtons` while `Scene.onInput` still matched `ButtonBits.AllButtonClickMask`, right-hand `ButtonA` pinch switched `Scene` focus (`PROJECTS.stopInput(509)` -> `panel_web_touch surface=PROJECTS action=1`) and delivered `ACTION_HOVER_MOVE` instead of `ACTION_DOWN` on `CONTROLS` (`16:32:58.890`–`16:33:00.589`).
  - **Root Cause 2 (`IsdkSystem.controllerUseCountMap` stuck `selectCount >= 1` after `Cancel` / panel hides)**: `IsdkSystem` updates `selectCount` only on `Select (2)` / `Unselect (3)` and ignores `PointerEventType.Cancel (5)`. Once `selectCount >= 1` leaks for a hand, `IsdkSystem` skips `emitNoIntersectionInput`, synthesizes `buttonState = ButtonTriggerR/L` with `changedButtons = 0` whenever `controller.buttonState == 0`, locks `Scene.lastFocusedSceneObject_[source]` onto `PROJECTS` while hovering `CONTROLS`, and +12–14 ms after right-hand `ButtonA` release triggers `ACTION_MOVE` without `ACTION_DOWN` -> `InputDispatcher` `input_cancel` (`input event injection failed`).
  - **Root Cause 3 (`PanelInputListener` single-owner lockout across `Visible(false)` navigation and multi-source switches)**: `PanelSceneObject.onVisibilityChanged` and `PanelDisplayBase.setVisible` never call `stopInput` or clear `PanelInputListener`'s private `lockedInputEntity_` / `hoveringEntity_` when Home <-> Project navigation hides panels, and `PanelInputListener.onInput` rejects all other sources (`508` left hand and `ControllerType.CONTROLLER`) while any stale `lockedInputEntity_` or `hoveringEntity_` remains set on `PROJECTS`.
  - **Ruled out**: WebView IME focus gate (`dumpsys input_method`: `mActive=false`, `mServedInputConnection=null`), app lifecycle pause (`events` shows zero pause/stop until later `16:34:20.069` screen sleep), CSS/DOM `pointer-events: none` / `.controls-surface[data-depth-transition]` lock, and dead displays (`dumpsys input` queues clean).
- Changes implemented (preserving all uncommitted orientation/controls work, keyboard drafts / `PanelWebView` focus hold, Meet Infie `A`/`B`/Continue flows, and Home <-> Project transitions):
  - `apps/i2-companion/tools/quest/spatialhost/SpatialHostLogic.kt`: added `InputSourceKind`, `PanelDispatchAction`, `PointerLifecycleEffect`, `PanelVisibilityEffect`, and `PanelInputArbiterLogic` (per-source `ButtonA` filtering for `ControllerType.CONTROLLER` on floating panels while preserving hand `ButtonA` pinch, phantom synthesized `ButtonTriggerR/L` neutralization while preserving genuine uncancelled near-field `PokeInteractor` pokes, cross-panel stuck-focus hover redirect, stale lock/hover handoff across hands and controllers, `PointerEventType.Cancel` / visibility / inactive-controller cleanup).
  - `apps/i2-companion/tools/quest/spatialhost/SpatialHostActivity.kt`: restored `PanelConfigOptions.DEFAULT_CLICK_BUTTONS` on floating panels, installed `PanelInputArbiter` on every `SceneObject` (`removeInputListener(0L)` + `addInputListener(arbiter)` delegating directly to `PanelInputListener`), wired `PointerEvent` observers (`main`, `messages`, `projects`, `controls`, `controlsFlatRef`, `project`) in all builds, and synced `syncPanelInputVisibility()` + `pollControllerInputHealth()` inside `updateFacing()` calling `scene.onNoIntersectionInput` when safe.
  - Tests added/updated:
    - `apps/i2-companion/tools/quest/spatialhost/SpatialHostLogicTest.kt`: added 3 regression tests (`rightHandPinchButtonAClicksFloatingPanelsWhileControllerARemainsLessonContinueOnly`, `stuckIsdkSelectCountPhantomTriggerRedirectsHoverCleanlyAndPreservesDirectPoke`, `projectsPanelReleasesLocksOnNavigationHideAndHandOrControllerHandoff`).
    - `apps/i2-companion/tests/quest-spatial-host.test.ts`: updated floating-panel `PanelInputOptions` assertions and added coverage for `PanelInputArbiter` installation, visibility/controller sync, and `scene.onNoIntersectionInput`.
- Verification after final code edits (APK NOT installed or launched on Quest 3S):
  - `apps/i2-ide-prototype`: `npm run build:spatial` (1.07s), `npm run build` (2.91s), `node --test scripts/__tests__/spatial-panel.test.mjs` — PASS (6/6).
  - `apps/i2-companion`: `QUEST_BUILD=1 npx expo prebuild --platform android --no-install` — PASS.
  - Quest Android (`QUEST_CXX_ROOT=D:\QuestHomeDepthCxx`): `.\gradlew.bat :app:testSpatialhostUnitTest :app:assembleSpatialhost -I ..\tools\quest\short-cmake.gradle --no-build-cache` — PASS (`BUILD SUCCESSFUL` in 1m 7s; `SpatialHostLogicTest` 49/49 PASS, 0 failed, 0 skipped; APK `apps/i2-companion/android/app/build/outputs/apk/spatialhost/app-spatialhost.apk`, `197,013,508` bytes).
  - Post-final-edit companion & repo hygiene checks recorded below in final run.
- Verification limits:
  - Newly built APK was intentionally NOT installed or launched on the connected Quest 3S (`3487C10J3706TQ`) so the foreground failure state remains intact for coordination; live worn-headset verification of right-hand `ButtonA` pinch, post-navigation `PROJECTS` touch/controller recovery, and IME draft retention after install remains pending.

- Subsequent user-requested replace install on Quest 3S completed; package info reports last update 2026-12-09 18:44:32. Cold launch was requested but focus verification timed out because the Quest quick settings menu was in front. Worn input verification remains pending.

## Follow-up 2: Direct-poke (`pointerType=5/6`) regression fix from live device evidence

- Live device log analyzed (`F:/SoftwareDev/mrdj-dev-suite-i2Workspace/generated/quest-poke-failure-evidence-2026-12-09.log`):
  - Direct pokes (`pointerType=6` right hand, `pointerType=5` left hand) hit `CONTROLS` at `22:18:52.938` and `22:18:53.138`/`22:18:54.850`, then `controls_pointer type=5` (`PointerEventType.Cancel`) fired on both hands at `22:18:53.817` (`pointerType=6`) and `22:18:53.828` (`pointerType=5`). Both hands went `HAND/active=false` at `22:18:55.108` and returned at `22:18:57.107`.
  - Throughout `22:18:57.518–22:19:21.943` (including `22:19:17.831–22:19:21.943`), `controls_pointer type=2/3 pointerType=5` and `6` repeatedly hit `CONTROLS` on both hands with zero `panel_web_touch` down or `panel_click`; immediately afterward (`22:19:22.334–29`), right/left hand pinches (`ButtonA`/`ButtonX`, `pointerType=18`/`17`) produced `panel_web_touch` and `panel_click` on `CONTROLS`, `PROJECTS`, and `PROJECT`.
- Root causes verified against Meta Spatial SDK `0.15.0` bytecode (`IsdkSystem`, `Scene`, `PanelInputListener`) + `SpatialHostLogic`:
  1. `IsdkSystem.execute()` increments `controllerUseCountMap[source].selectCount` on `Select (2)` and decrements only on `Unselect (3)`, ignoring `Cancel (5)`, panel hides, and source deactivation. Once `selectCount >= 1` leaks for a hand, `IsdkSystem.emitInputEvents()` emits `changedButtons = 0, buttonState = ButtonTriggerL/R` on direct pokes (`pointerType=5/6`), because pinches set hardware `ButtonA`/`ButtonX` while pokes do not.
  2. `Scene.onInput()` short-circuits whenever `maskedChanged == 0 && maskedState != 0`: when `lastFocusedSceneObject_[source]` is `null` (cleared by `scene.onNoIntersectionInput` on `Cancel`/hide/inactivity), `Scene.onInput()` drops the poke `Select`/`Unselect` before `PanelInputArbiter.onInput` is ever called; when `lastFocusedSceneObject_[source]` points to another panel (e.g., `PROJECTS`), `Scene.onInput()` routes the hovered panel's poke to the wrong panel.
  3. `PanelInputArbiterLogic.evaluateDispatch()` checked global `hasGenuineSelect` across all panels instead of checking whether `receiverPanelHandle` itself held the active select/capture (causing `PROJECTS` to swallow `CONTROLS` pokes), and on same-panel `Select`/`Unselect` with `changedButtons == 0`, passed `changedButtons = 0` to `PanelInputListener.onInput` (which emits `ACTION_MOVE` instead of `ACTION_DOWN`).
- Changes implemented (preserving right/left pinch, controller/tutorial `ButtonA`, IME focus/dismissal, and Home <-> Project navigation/recenter recovery):
  - `apps/i2-companion/tools/quest/spatialhost/SpatialHostLogic.kt`: added `synthesizedPokeTransition` on `PanelDispatchAction`, per-source `sourceTriggerBits` and `activeSelectCount(sourceId)` tracking in `PanelInputArbiterLogic`, per-receiver drag check (`receiverHoldsDrag`) for cross-panel routing, and synthesized click edge transitions (`changedButtons` / `buttonState` from `resolvedHandTriggerBit`) when genuine direct-poke `Select`/`Unselect` arrives with `changedButtons == 0`.
  - `apps/i2-companion/tools/quest/spatialhost/SpatialHostActivity.kt`: added cached reflection helpers (`reconcileIsdkSelectCount`) and a non-debug `globalPointerObserver` on `IsdkSystem` to clamp/clear leaked `selectCount` after `Cancel`, `Unselect`, `Hover`/`Unhover`, panel hide, or controller inactivity; queued `pendingPointerDispatches` from `handlePanelPointerEvent` and flushed them in `PanelInputArbiter.onInput` / `updateFacing` (`flushPendingPointerDispatches`) so poke `Select`/`Unselect` events dropped or misrouted by `Scene.onInput()` still dispatch through `PanelInputArbiter` with coherent `activeDownTimes`.
  - Tests updated/added:
    - `apps/i2-companion/tools/quest/spatialhost/SpatialHostLogicTest.kt`: updated `stuckIsdkSelectCountPhantomTriggerRedirectsHoverCleanlyAndPreservesDirectPoke`; added `directPokeRecoversAfterCancelAndInactivityAcrossBothHandsAndPanels` and `crossPanelDragWithActiveSelectPreservesCaptureWhileUnselectedPanelForwardsPoke`.
    - `apps/i2-companion/tests/quest-spatial-host.test.ts`: added source assertions for `flushPendingPointerDispatches()` and `reconcileIsdkSelectCount(`.
- Verification after final code edits (live Quest 3S untouched: zero install, launch, restart, log clear, or headset setting changes):
  - `apps/i2-companion`: `npm run typecheck` — PASS; `npm run test:unit` — PASS (38/38 passed, 0 failed, 0 skipped); `npm run lint` — PASS (0 errors, 10 pre-existing warnings; Prettier passed); `npx mds doctor --fast` — PASS (`score 95/100 | 0 errors | 1 warnings | 13 passed | 6 skipped`); `QUEST_BUILD=1 npx expo prebuild --platform android --no-install` — PASS.
  - Quest Android (`QUEST_CXX_ROOT=D:\QuestHomeDepthCxx`): `.\gradlew.bat :app:testSpatialhostUnitTest :app:assembleSpatialhost -I ..\tools\quest\short-cmake.gradle --no-build-cache --rerun-tasks` — PASS (`BUILD SUCCESSFUL in 3m 3s`; `com.mrdj.i2companion.SpatialHostLogicTest` 51/51 passed, 0 failed, 0 skipped; APK `apps/i2-companion/android/app/build/outputs/apk/spatialhost/app-spatialhost.apk`, `197,029,900` bytes).
  - `git diff --check` — clean (zero whitespace/conflict markers).
- Verification limits & uncertainty:
  - Newly built `app-spatialhost.apk` was NOT installed or launched on the connected Quest 3S per task constraint; worn-headset verification of bilateral direct poke (`pointerType=5/6`) recovery after `Cancel`/`HAND/active=false`, right/left pinch coexistence, IME/navigation recovery, and `IsdkSystem.selectCount` reflection compatibility on the live Meta Horizon OS runtime remains pending install and on-device testing.

- Subsequent replace install of the direct-poke build on Quest 3S succeeded (APK SHA256 `3021FA4835931DDD1AAC5AB70557B2FBCEF573C3548D9B518FD88B83CE9B03F5`). Cold launch reached focused and idle, with no crash signal in a five-second scan. Worn-hand and navigation testing remains pending; unbuffered device input logging continues in `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/generated/quest-input-recording-unbuffered-2026-12-09.log`.
- User reported the installed build "seems to be working" and requested pushing the changes. This is encouraging headset feedback; it does not establish exhaustive input, keyboard, or curved-panel acceptance.

## Follow-up 3: Quest Home refinements (2026-12-10, Claude Opus 5.5 JamSession)

- Starting commit: `a1eae523` on `feat/quest-home-depth` (clean). No staging, commits, pushes, branch switches or resets; no delegation.
- Inputs inspected: `AGENTS.md`, `docs/quest/AGENT_WORKFLOW.md`, this worksheet, `generated/curvedControlPanelReport.md`, owner Quest captures (`codex-clipboard-3c0c030b…png` Home with three green tiles + session-only notice; `codex-clipboard-88f42737…png` Project depth), desktop captures (`Screenshot 2026-11-23 165637.png` Home with What's Next / Approve Plan; `171712.png` Project header), `brand-kit-preview-v0.2.png`, desktop `Header` / `HomeWhatsNext` source in `apps/i2-ide-prototype/src/app/`.

### Changed requirements (owner)

1. Remove "Messages are kept for this session only." — removed from `meetInfie.ts` and `panel.tsx`.
2. More space above Generate/Import — `.new-project-row` `margin-top: 14px` (≥ 28 px measured gap).
3. Row of fake Infie actions inspired by desktop What's Next / Approve Plan, without pretending a backend exists — `HOME_INFIE_ACTIONS` + `InfieActionPreviews` in Home only; a press shows an "is a preview on Quest … i2 desktop app" status and never posts to the host or adds chat messages.
4. Background tinted to the IDE/brand ink with four faint lights orbiting on different axes, slow speeds, comfort/perf/reduced-motion considered — `AmbientBackdrop` + `mesh://skybox` / `mesh://sphere`.
5. Wider bar — `CONTROLS_WIDTH_M` 0.72 → 0.80 m (1024 × 189 CSS px), more dock padding/gaps.
6. Motion removed from the Home bar, kept in Settings ("Calm mode: On/Off"). Decision: the Meet Infie lesson bar keeps its Motion/Calm toggle because Settings does not exist during the tutorial (the most motion-heavy part); flag for owner if that should go too.
7. Exactly one of i² / Project / Session is mint, by actual depth; icons on active Project/Session; same tile size/radius/tint as i² — `headerDepthTiles()` + `DepthTileButton`. Quest has no Session depth, so Session is never active (no invented Session depth/backend). Tray-open state is a teal outline, not mint.
8. Open Project shows its real name on the bar (`Pet Show and Tell` / `Not Hotdog`) with the FolderOpen glyph.
9. i² uses a superscript two; pressing it from Project depth sends one `depth.home`; at Home it is a no-op (`aria-current="page"`).
10. Make the real bar slightly curved (not debug-only) while treating input as a separate proof.

### Curved bar: investigation and decision

- Prior report: the Session 8 cylinder (`CylinderShapeOptions` + `IsdkCurvedPanel` + priority 1) delivered no controls input; leading hypothesis is a visual/input frame mismatch inside the SDK's cylinder path, never proven either way.
- New evidence this session:
  - Meta docs (`metavr docs search 'spatial sdk coordinate system handedness'` → "3D objects > Coordinate system and units"): Spatial SDK is **left-handed**, +X right, +Y up, +Z away from the viewer. (The `StageLayout` comment that called it right-handed was corrected; the Home yaw constants already compensated.)
  - Device log `generated/quest-poke-failure-evidence-2026-12-09.log`: ISDK hit UVs map to WebView pixels as u → x (left→right) and v → y (top→bottom), e.g. `u=0.7956 v=0.6655` → `x=1979 y=340`; right hand pokes land at high u.
  - SDK 0.15.0 bytecode (`PanelShapeConfig.quadMeshCreator`): with `includeGlass = false` the stock panel is `SceneMesh.box(±w/2, ±h/2, ±1e-5)` with `panelSceneMaterial(texture)` = `SceneMaterial(texture, alphaMode, panelShader)` + `setUnlit` + `setStereoMode`. `SceneMesh.meshWithMaterials(positions, normals, uvs, colors, indices, materialRanges, materials, createBVH)` is documented in the 0.15.0 reference.
  - ISDK flat panels take their input surface from `IsdkPanelDimensions` (derived from the shape config), not from the drawn mesh (`IsdkComponentExtensionsKt.updateIsdkComponentProperties`).
- Decision: keep the device-proven flat `QuadShapeOptions` **input** surface and bend only the **drawn mesh** (`ControlsBentSurface`, `withBentControlsMesh`). R = 4.0 m over the 0.80 m chord (20 mm end rise). Each mesh column keeps the flat panel's local X for its u, so there is no sideways error; the flat input plane sits at mid-depth, so the drawn surface is ≤ 10 mm behind it (center) or in front of it (ends). Mesh is double-sided like the stock box; on any mesh-creation exception it falls back to the SDK flat mesh (`controls_bent_mesh_failed fallback=flat`). Debug builds can disable the bend with intent extra `controlsBend=false`; the debug cylinder calibration (`controlsCurve=cylinder-axis|cylinder-midpoint`) and flat reference remain, and the flat reference keeps the stock mesh.
- What this does **not** prove: drawn texture orientation (UV/handedness reasoning above is from docs + logs, not a headset look), finger-limiting feel with up to 10 mm drawn/collision depth offset, and ray/poke acceptance. Those need the worn checks below.

### Panel rendering mode (owner question)

- Current UI does **not** use compositor layers. Every panel (`SignInPanelSettings`, `FloatingMessagesPanelSettings`, `FloatingProjectsPanelSettings`, `FloatingProjectCardPanelSettings`, `FloatingControlsPanelSettings`) sets `rendering = UIPanelRenderOptions(renderMode = PanelRenderMode.Mesh())` in `SpatialHostActivity.kt`, and the sign-in comment records why ("The compositor quad was invisible even while its WebView was drawing"). Setup logs report `hasLayer=${sceneObject.layer != null}`.
- Meta's "Layer and mesh rendering modes" doc (`spatial-sdk-2dpanel-layers`): layers (`PanelRenderMode.Layer()`) are the default and recommended for crisp text; mesh rendering "is not recommended for panels with text or complex UI. They will appear low-resolution compared to layers." Moving to layers is a separate, device-verified change (it would also change how a curved bar is drawn); not attempted here.

### Validation (this follow-up)

- Geometry fallout from widening: the first Quest JVM run failed `centeredFlatControlBarPoseTiltNonOverlapAndRecenterHoldAcrossHeadings`. At 0.80 m the flat bar's far corner reached radial 0.664 m, less than the 10 cm clearance from the Messages arc (limit 0.65 m). Moving the bar closer (`CONTROLS_DISTANCE_M` 0.50 → 0.48 m) fixed that. It then left the eye-line gap below Messages at 2.994°, just under the 3° limit, so `CONTROLS_BELOW_EYE_M` went 0.34 → 0.345 m. The clearance test itself was not loosened. Eye-to-bar reach is now about 0.59 m, inside the test's 0.50–0.65 m comfort range.
- Browser panel (`apps/i2-ide-prototype`):
  - `npm run build:spatial` — PASS.
  - `node --test scripts/__tests__/spatial-panel.test.mjs` — PASS, 6/6. Covers: no session notice; depth tiles (exactly one mint tile, equal size and radius, i² superscript, icon on the active Project tile, real project name, i² → one `depth.home`, active i² is a no-op); no Motion on the Home bar and Calm only through Settings; Generate row gap ≥ 28 px; Infie previews post nothing to the host; dock fits 1024 px. Captures are in `generated/quest-home-refinements-2026-12-10/`.
- Companion (`apps/i2-companion`):
  - `npm run test:unit` — PASS, 38/38, rerun after the geometry fix.
  - `npm run typecheck` — PASS.
  - `npm run lint` — 0 errors. The 10 warnings were already there before this work, and Prettier is clean.
  - `npx mds doctor --fast` — 95/100, 0 errors, 1 warning that predates this work (SEO metadata).
- Quest native, with `QUEST_BUILD=1` and `QUEST_CXX_ROOT=D:\QuestHomeDepthCxx`:
  - `npx expo prebuild --platform android --no-install` — PASS.
  - `.\gradlew.bat :app:testSpatialhostUnitTest :app:assembleSpatialhost -I ..\tools\quest\short-cmake.gradle --no-build-cache` — BUILD SUCCESSFUL. 53/53 JVM tests pass (51 existing + the 2 new bent-surface and backdrop tests).
  - APK `apps/i2-companion/android/app/build/outputs/apk/spatialhost/app-spatialhost.apk`: 197,031,316 bytes, SHA-256 `a6c4dc048f225ca86d5f39abb1e1be8b882bec36f7ce2bf6198f2784e681059d`.
- Device (Quest 3S `3487C10J3706TQ`):
  - Before installing, the headset was `mWakefulness=Asleep` and the only resumed activity was i²'s own `SpatialHostActivity`, so the install interrupted no user work.
  - `adb install -r` — Success (`lastUpdateTime=2026-12-10 01:13:14`).
  - `am start -S -W` cold launch: process 19385 is alive. `I2SpatialHost` logged `controls_calibration mode=flat … width=0.8`, `activity_created`, and `activity_post_resume_complete`. No AndroidRuntime or FATAL lines.
  - Because the headset is asleep, the spatial view never became ready (`Failed to get next predicted state for spatial view`). `onSceneReady` did not run, so `controls_panel_config`, the bent mesh, `ambient_backdrop` and every panel were **not exercised on the device**.
  - Repo hygiene: `git diff --check` — clean. Nothing staged or committed.

### Headset verification status

Not done in the headset this session: nothing visual or interactive. No hand or controller input was accepted or claimed.

Owner follow-up while wearing the headset:

1. Run `adb logcat -s I2SpatialHost` and confirm:
   - `controls_panel_config … shape=quad-input+bent-mesh bend=true bendRadius=4.0`
   - `ambient_backdrop`
   - no `controls_bent_mesh_failed`
2. Bent bar look:
   - The text reads correctly: not mirrored, not upside down.
   - The curve is visible but subtle: ends about 2 cm toward you.
   - Edges are crisp.
3. Bar input with the controller ray:
   - Ray clicks land on the intended tile at the center and both ends.
4. Bar input by hand:
   - Direct poke with **both** hands at the center and both ends; the drawn surface can be up to 10 mm off the input plane.
   - Pinch works.
   - Hover lands where expected.
5. The new reach: the bar is 2 cm closer and 5 mm lower. Check it is comfortable and clears Messages and Infie.
6. Tiles:
   - Exactly one mint tile at Home and at Project depth.
   - Pressing i² from Project returns Home.
   - The real project name shows.
   - The tray outline is distinct from the mint tile.
7. Infie preview row:
   - The notice and Dismiss work.
   - Nothing is approved or sent.
8. Backdrop:
   - The ink colour matches the IDE.
   - The four lights are faint, slow, and comfortable over a few minutes.
   - The lights freeze with Calm mode on.
   - No frame-time regression.
9. Regression pass: keyboard focus, transitions, onboarding, recenter, pause/resume.
10. Optional A/B in a debug build:
    - `controlsBend=false` (flat) vs default.
    - If the bent bar misbehaves, release builds can return to flat by making `controlsBendEnabled()` return false.

Worksheet stays ACTIVE until those worn checks are done.

## Follow-up 4: Visual corrections — nav alignment and soft navy backdrop (2026-12-10, Claude Opus 5.5)

- Same branch and working tree, building on the uncommitted Follow-up 3 changes, which are all preserved. No staging, commits, pushes, branch switches, resets or delegation.
- Owner inputs:
  - `codex-clipboard-4e871b65…png`: current headset capture. Black backdrop and tiny hard dot lights.
  - `codex-clipboard-082e8a66…png`: desktop gradient and Header nav alignment.
  - The previously supplied desktop captures and brand kit.

### Changed requirements

1. Learn / Widgets / Games hug the right side next to the fixed Notifications / Settings / Lvl. cluster. Their positions must not move when the Project tile expands to a project name. Left depth tiles and right controls stay as they are, with no overlap or clipping at Home, with Pet Show and Tell or Not Hotdog, and with i² or Project active. Prove it by real layout measurement, and keep the tap-target sizes.
2. Replace the discrete point/sphere lights with broad, soft, low-contrast radial glows like the desktop's, over a visibly dark navy sky. Keep four glows on different axes and speeds, frozen by Calm mode. Prove that the immersive scene actually shows the backdrop. Keep VR comfort and performance, never intercept input, and avoid bright points, streaks, strobing or fast motion. Keep the curved bar and all existing interaction.

### Finding: why the headset backdrop was black

- I sampled the owner's headset capture with pngjs:
  - The sky is (1,1,1) everywhere.
  - The teal light is (1,27,25) and the purple light is (18,12,50).
- Follow-up 3 passed `srgbToLinear(...)` values to `Material.baseColor`. If the SDK uses `baseColor` as display sRGB, the predicted output is `linear × 255`:
  - sky `#0a0814` → (0.8, 0.6, 1.8), observed (1,1,1)
  - teal → (2.5, 28, 24), observed (1,27,25)
  - purple → (18, 13, 45), observed (18,12,50)
- All three match. So the skybox **did render**: depth, viewer placement and the opaque sky were fine. The colour was effectively black because the sRGB→linear conversion was applied twice.
- SDK 0.15.0 bytecode agrees. `Material` is a plain component with no colour conversion on the JVM side (`MaterialLoader` only parses floats into `Color4`), and the conversion happens in native code. Meta's "Create an environment" doc (`spatial-sdk-environment`) shows a solid-colour skybox as `Material().apply { baseColor = Color4(1f, 1f, 0f, 1f) }` with no linear step, and `unlit = true` for skyboxes.
- Fix: the sky is now navy `#0d1630`, passed as sRGB/255 with no conversion. `srgbToLinear` was removed, and the test asserts that blue leads and that the blue channel is at least 40/255.
- The "faint lights" from Follow-up 3 were 6–9 cm unlit spheres at 8–11.5 m, about 0.5° across, which is why they read as hard points.

### Backdrop implementation

- SDK APIs checked by `javap` on 0.15.0:
  - `SceneTexture(Bitmap, SamplerConfig)` copies the bitmap into a direct buffer.
  - `SamplerConfig` defaults to LINEAR filtering with REPEAT addressing.
  - `SceneMaterial(texture, AlphaMode, shader)` with `setBlendMode`, `setDepthWrite`, `setSortOrder`, `setRenderOrder`.
  - `SceneMaterial.TEXTURED_UNLIT_SHADER` = `data/shaders/unlit/textured`.
  - `AppSystemCommon.registerMeshCreator(String, (Entity) -> SceneMesh)`.
  - `Quaternion.fromDirection`.
- Each of the four glows is a `mesh://i2glow<name>` billboard: a 4-vertex quad wound both ways, built without a BVH.
  - Texture: 128 px generated at runtime. Falloff is `(1 − r²)³` times a low peak of 12–18% of the brand colour; the rim is pure black, and a 4×4 ordered dither prevents banding.
  - Sampling: LINEAR with CLAMP_TO_EDGE.
  - Material: textured-unlit, `AlphaMode.ADDITIVE` + `BlendMode.ADDITIVE`, `DepthWrite.DISABLE`, `SortOrder.TRANSLUCENT`, render order −10 (panels are −1, ISDK cursors 0).
  - Entity: `MeshCollision.NoCollision`.
- What this means for the viewer:
  - Glows add light only and have no visible edges.
  - Draw order cannot cause popping, because additive blending gives the same result in any order.
  - Glows never occlude anything, and opaque Infie, hands and controllers still draw in front of them.
  - Panels draw over them, and they cannot be hit.
- Size and motion: 6–9 m across at 8–11.5 m, about 41–43°. Orbits, periods (150–270 s, ≤ 2.4°/s), directions and tilts are unchanged. Each glow faces the nominal viewer every frame and stays well below the zenith. Calm mode freezes them via `AmbientBackdrop.advance`.
- Cost: one opaque sky plus four quads, about 1 MB of RGBA texture in total, and one transform per glow per frame.
- If a glow mesh fails to build, it logs `ambient_glow_failed` / `ambient_glow_mesh_failed` and the sky still shows. The setup log line is: `ambient_backdrop sky=#0d1630 space=srgb glows=4 texture=128 blend=additive depthWrite=off order=-10`.

### Nav implementation

- `.controls-dock-center { margin-left: auto; flex-shrink: 0 }` and `.controls-dock-center + .controls-dock-right { margin-left: 0 }`. All the free space now sits between the depth tiles and Learn, as on the desktop Header. The lesson-bar layout (left + right only) is unchanged.
- New browser helper `assertHomeDockLayout` measures `getBoundingClientRect` and asserts:
  - depth tiles at least 18 px clear of Learn
  - Learn/Widgets/Games exactly 18 px from the right cluster
  - every target inside the dock, with no overlaps
  - no truncated labels, including the full "Pet Show and Tell"
  - every target at least 54 px tall
- It returns the x positions of Learn, Widgets, Games, Notifications and Settings. Those positions are asserted identical across these states:
  - Home with the Session tray open
  - Home with trays closed
  - Pet Show and Tell active
  - Not Hotdog active (in Calm mode)
  - back Home via the i² tile
- Negative control: with the new CSS rule reverted, the suite fails at "Learn/Widgets/Games hug the right cluster". The fix was then restored and rebuilt.

### Validation (Follow-up 4)

- Browser panel (`apps/i2-ide-prototype`):
  - `npm run build:spatial` — PASS.
  - `SPATIAL_SHOT_DIR=…/generated/quest-home-visual-corrections-2026-12-10 node --test scripts/__tests__/spatial-panel.test.mjs` — PASS, 6/6.
  - Captures in that folder include `09-home-controls.png` and `11-project-depth-controls.png`. I inspected both: the nav hugs the right cluster at Home and with "Pet Show and Tell" active.
- Companion (`apps/i2-companion`):
  - `npm run test:unit` — PASS, 38/38. Backdrop source assertions now cover: skybox and `skyColor()`, glow mesh registration, the additive textured-unlit material, depth write off, render order −10 below panel −1, LINEAR filtering, no BVH, NoCollision, no sphere and no `srgbToLinear`.
  - `npm run typecheck` — PASS.
  - `npm run lint` — 0 errors. The 10 warnings were already there before this work.
  - `npx mds doctor --fast` — 95/100, 0 errors.
- Quest native, with `QUEST_BUILD=1` and `QUEST_CXX_ROOT=D:\QuestHomeDepthCxx`:
  - prebuild, then `.\gradlew.bat :app:testSpatialhostUnitTest :app:assembleSpatialhost -I ..\tools\quest\short-cmake.gradle --no-build-cache` — BUILD SUCCESSFUL.
  - JVM tests 53/53, including the rewritten `ambientBackdropIsNavyWithFourBroadSoftSlowGlowsOnDistinctAxesAndHoldsForReducedMotion`. It checks:
    - the navy sky values
    - falloff that is monotonic, zero at the rim with zero slope there, and broad in the core
    - every texel opaque, the texture rim black, values within the peak, the centre brightest, and neighbouring texels at most 2 code values apart
    - an angular size of 30–50°
    - distance, orbit plane, facing the viewer, below the zenith, a per-frame step under 2 cm, periodicity, distinct speeds and directions
    - Calm freeze
  - APK: 197,031,332 bytes, SHA-256 `5a2b88915089821a6297b200511075da3923c9eed78046a2631a51a2b13d59cc`.
- Device, Quest 3S `3487C10J3706TQ`:
  - Before installing, it was `mWakefulness=Asleep` with only i²'s `SpatialHostActivity` resumed, so the install interrupted no user work.
  - `adb install -r` — Success (`lastUpdateTime=2026-12-10 02:08:22`). App data was not cleared.
  - `am start -S -W` — Status ok. PID 6358 logged `controls_calibration … width=0.8`, `activity_created` and `activity_post_resume_complete`, with no AndroidRuntime errors.
  - The headset is asleep, so the renderer reports `Failed to get next predicted state for spatial view`. `onSceneReady` did not run.
  - App logs from the owner's earlier session had already rotated out of logcat.
- Repo hygiene: `git diff --check` is clean.

### Rendered result: not verified in the headset

- The only headset rendering evidence is the owner's capture of the **previous** build, which this follow-up used to diagnose the colour space.
- The new navy sky and soft glows have **not** been seen rendered in the headset. The headset never woke during this session, and earlier sessions found Android `screencap` and MetaCam returned black for this app.
- No hand or controller input was exercised.

Owner headset checks:

1. Run `adb logcat -s I2SpatialHost` and look for:
   - `ambient_backdrop sky=#0d1630 space=srgb glows=4 …`
   - no `ambient_glow_failed` or `ambient_glow_mesh_failed`
   - `controls_panel_config … bend=true`
2. The sky reads as dark navy, not black, and compares well with `codex-clipboard-082e8a66…png`.
3. The glows:
   - broad and soft, with no visible square edges, points, banding or streaks
   - slow and comfortable over a few minutes, with no flicker when two overlap
   - frozen in Calm mode
4. Panels, Infie, hands and controllers draw over the glows. Rays and pokes pass through the glows to panels behind them.
5. On the bar, Learn/Widgets/Games stay put when opening Pet Show and Tell and Not Hotdog, and nothing is clipped.
6. Repeat the Follow-up 3 checks: bent-bar orientation, ray and both-hand poke at the centre and ends, pinch, keyboard, transitions, onboarding, recenter, pause/resume.
7. If the glows look too strong or too faint, tune `AmbientBackdrop.GLOWS[*].peak` (0.12–0.18) and `SKY_SRGB`. The unit tests bound peak at 0.08–0.20.

Worksheet stays ACTIVE until those worn checks are done.

## Quest Home cylinder and sky, 2026-12-15

The owner requested one JamSession ping-pong round with Gemini Neon and Claude Opus, then coordinator implementation. The Windows worksheet logger failed to import fcntl, so this entry records the sessions manually.

- Google Gemini 4 Neon, xhigh, session `b7d59f0d-5e2c-465c-816e-9cd402db075d`. Its first command exited 1 after saving the draft in the provider transcript. The critique returned normally.
- Anthropic Claude Opus 5.5, high, session `5c2c7919-9e06-4a30-bfb0-b6d0d16d6283`. Draft, critique and integration completed. Both sessions were for planning only.
- Both recommended a stock cylinder for input and display, with a single procedural sky shader. Neon suggested omitting the rear material. The SDK marks it back-sided, so the implementation retains the native mesh. The front view still needs a worn check. Earlier cylinder failure remains undiagnosed.
- This supersedes the old flat reference, intent calibration modes, separate visual bend and baked glow textures. The bar has an 80 cm arc on a 72 cm radius. The new center is 35 cm below eye level to maintain the three-degree clearance at the tips. No collision priority changes. The sky uses eight slow gradients, pitch-black outside their support, with screen-space dithering and a Calm hold.
- Build and install passed on Quest 3S. The APK and installed base.apk SHA256 both measured `aadf89eabc09ff9896758b43aeff6d3b531fecabc203c6f9436b91f49c346495`. Native 53/53, companion 39/39, typecheck, lint, repo tests and build passed. MDS CI flagged animation performance and React Doctor.
- Startup reported a 0.80 x 0.148 m controls surface and 63.661972 degrees for both requested and actual ISDK curvature. The eight-glow sky initialized. Sensor lock paused the activity and an XR runtime error was logged during the wake attempt. Check actual button UVs and radialErrorMm with controller and both hands, including the edges, then verify gradient smoothness and Calm in headset.

## Infie forms in Home, 2026-12-21

Anthropic Claude Opus 5.6, session `9e7be2df-52c0-4c82-b130-e03a140f2f99`, assigned by the owner through JamSession.

- PR #101 merged into `feat/quest-home-depth` at `f4067a9`. The local branch fast-forwarded to it. `origin/i2-companion` (`35bd369`) was already an ancestor, so the rebase had nothing to replay and no history changed.
- Desktop Home shows the current tutorial beat's form and Mist once no tutorial is running. PR #101 already mapped the lesson steps. Home now requests `MeetInfieSteps.HOME_FORM` itself instead of inheriting the form of the reset `intro` step. A companion test compares the Quest forms with the desktop `BEAT_FORM_MAP`.
- Passed: companion 41/41, JVM 61/61, spatial panel 6/6, typecheck, lint with 10 existing warnings, Expo Doctor 21/21. Quest prebuild and `:app:assembleSpatialhost` succeeded.
- APK SHA-256 `4d1589ed1a3bbb5a7ea82192489b347186a324eba1935eaee2fbe669bd73460c`. It is the first build here to combine the curved bar, the sky glows and the forms. It has not been installed. Form changes on the way into Home, the bar, the glows and frame timing still need a worn check.
