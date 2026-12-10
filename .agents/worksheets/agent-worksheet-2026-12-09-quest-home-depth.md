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
