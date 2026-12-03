# Quest Depth foundation — coordinator handoff

Task mapping: Unmapped. The user explicitly chose Branch 1 in the attached plan. No exact Quest foundation checkbox was found in the control roadmap; do not mark the broader mobile companion task complete.

Control repository: `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/project`; roadmap: `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/project/todo.md`. Source remote: https://github.com/DavidJGrimsley/mrdj-dev-suite (control repository has no independently verified remote).

Dependency and provenance: [PR #95](https://github.com/DavidJGrimsley/mrdj-dev-suite/pull/95) merged `chore/quest-agent-tooling` into `i2-companion` at `29a674d602f99b4954710c4d2fa461ba12aa27ec`. Open draft [PR #94](https://github.com/DavidJGrimsley/mrdj-dev-suite/pull/94) has head `i2-companion` at that same SHA and targets `main`. Immutable task base: `origin/i2-companion` at `29a674d602f99b4954710c4d2fa461ba12aa27ec`. The user explicitly selected this plan and its integration-branch sequence.

Branch: `feat/quest-depth-foundation`. Worktree: `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/mrdj-dev-suite-quest-depth-foundation`. Goal: deliver the single-panel Depth foundation described below. The older direction to delegate implementation is superseded by the user's later instruction to stop Jam Sessions and fix the app directly.

Artifact destinations required by repository instructions: generated non-app artifacts `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/generated/`; generated test apps `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/test-apps/`. Versioned source and task documentation belong in the source worktree. Preserve secrets; do not read or disclose env-file contents.

Desktop visual references: `C:/Users/DJLeg/Pictures/Screenshots/Screenshot 2026-11-23 171712.png`, `C:/Users/DJLeg/Pictures/Screenshots/Screenshot 2026-11-23 165637.png`, `C:/Users/DJLeg/Pictures/Screenshots/Screenshot 2026-11-23 171729.png`. Plan source: `C:/Users/DJLeg/Downloads/iSquared_VR_Depths_Branch_Prompts.md`.

Before work, read root and applicable nested AGENTS.md, Expo overview, and official Quest skills `hz-spatial-sdk` and `hz-quest-verify-first`. Consult `docs/quest/AGENT_WORKFLOW.md`, `docs/quest/QUEST_REFERENCE_MAP.md` and current primary documentation. Preserve SDK and Viro versions and phone builds. Exclude full Home, Project, Session, onboarding, and general window manager. Do not update integration, main, or PR #94. Do not merge, push, publish, or send external messages. Do not install APKs or disturb active device sessions without establishing device readiness. Report actual blockers and continue independent work; never substitute simulation for required headset proof.

Validation: from `apps/i2-companion`, run `npm run typecheck`, `npm run test:unit`, `npm run lint`, `npm run expo-doctor`, Quest build, and existing phone/legacy build checks as appropriate; document commands and exact results. Capture headset screenshots/logs only when the device is ready and document the tested commit. Verify input, text editing, state round-trip, orientation, recenter, pause/resume, and normal movement on headset where possible. Before each commit run `mds doctor --fast` per root AGENTS.md; run `git diff --check`. Report commit, changed files, evidence, deviations, and unverified acceptance criteria; do not claim completion without on-headset proof.

Recommended worker: Tier 3 — capable coding agent — native XR lifecycle, typed bridge security, React asset packaging and orientation require cross-cutting engineering judgment.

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


## Branch 1 — `feat/quest-depth-foundation`

### Paste into coding agent

```text
Implement the minimal iSquared VR Depth foundation using Meta Spatial SDK as the sole immersive XR owner. Start from the merged tooling branch in `i2-companion`, branch `feat/quest-depth-foundation`. Consult the official Spatial SDK 0.15.0 documentation and the `hz-spatial-sdk` / `hz-quest-verify-first` skills before writing native code.

DO NOT start by rebuilding every screen. Audit `tools/quest/homeproof/HomeProofSpatialActivity.kt`, `index.html`, `with-quest-home-proof.cjs`, the Expo app's native config and React data/state, and the desktop `apps/i2-ide-prototype/src/app/App.tsx` and `styles/index.css`.

Deliver a production-directed `i2 SpatialHost` (name may differ) without destroying the separate proof or Viro variants. Keep one active Meta Spatial SDK `AppSystemActivity` and one OpenXR session. The current Home proof starts with an exclusive runtime and a standalone HTML file; convert a minimal vertical slice to render a REAL shared desktop React/CSS UI component in a live spatial WebView panel, not copied placeholder HTML. Give this bundle a dedicated panel route/entry point, with relative assets and fonts correctly packaged. Prefer AndroidX WebViewAssetLoader or another secure supported local origin; audit JavaScript bridges, disable unnecessary file access, and avoid exposing unrestricted native methods.

Define shared TypeScript contracts: `Depth = home | project | session`, `DepthContext`, `SpatialWindowDescriptor`, `WidgetDescriptor`, and a typed message bridge between React panel(s) and the Android spatial host. Define one authoritative state owner, a validated message schema, and origin/permission checks. Show a live state change initiated from an actual UI control in one panel and reflected back into the shared host/application state. Never claim future i2 Core cross-device sync as implemented.

FIX ORIENTATION NOW. Current `alignWorkspaceToViewerIfNeeded()` is only a one-time placement. Implement an upright yaw-only face-user mode (rotate panel around its vertical axis to face the current head position) with smoothing/dead zone and explicit recenter. Distinguish facing from position following. Test headset movement around and behind the panel. Note that official Meta docs contain inconsistent generic descriptions of handedness; verify the actual Spatial SDK 0.15.0 Scene/Objects API and working Quest orientation, not guessed signs.

Implement a reusable clean panel chrome, focus state, loading/error state, and a debug-only instrument panel; NO production proof headers, status dumps, or compositor jargon. Audit the proof's reflection on private `PanelDisplayBase.imm`; avoid depending on this unstable private API for production without tested and documented necessity.

Done when: (a) a real desktop-derived React component and real font/assets appear in ONE spatial panel, (b) a real button and text input work on Quest, (c) a state event round-trips through a typed bridge, (d) panel fronts face the user during head movement, (e) Viro is not simultaneously running the Meta XR session, (f) legacy/phone builds still work, and (g) on-headset screenshots and logs prove these claims.

Do not implement the full Home, Project, Session, tutorial, or general window manager yet. Submit this slice for review.
```

---

## Implementation status & handoff (2026-11-23; historical snapshot)

- **Branch / commits**: `feat/quest-depth-foundation`, prior implementation `08334c971a0938961e41d949ef4289fd7d0bf58c`, contrarian-review fixes and verification recorded in worksheet `.agents/worksheets/agent-worksheet-2026-11-23-quest-depth-foundation.md`.
- **Status**: All actionable non-hardware defects from `quest-depth-foundation-contrarian-review-2026-11-23-gemini-neon.md` fixed and independently verified; **on-headset Quest verification remains pending/blocked** because the headset is in use by another task (left untouched).

### Files implemented / updated
- `apps/i2-ide-prototype/src/app/home/` (`HomeChatComposer.tsx`, `homeChatComposer.css`, `homeCopy.ts`) and `apps/i2-ide-prototype/src/app/App.tsx` — shared Home composer (optional `maxLength`/`inputRef`, preserved `1.5` line-height) and Infie greeting verified by desktop `home-import-pricing.test.mjs`.
- `apps/i2-ide-prototype/src/spatial/` (`contracts.ts`, `index.html`, `panel.tsx`, `panel.css`, `fonts/ellipsis-latin.ttf`) + `vite.spatial.config.ts`, `tsconfig.json`, `package.json`, `.gitignore`, `scripts/__tests__/spatial-panel.test.mjs` — typed host/panel bridge, `@companion-fonts` alias removing 3.6 MB of duplicate font binaries, draft preservation & validation feedback, `BuildConfig.DEBUG`-gated debug diagnostics (`?debugMode=1`), desktop-aligned `#0a0814` radial backdrop & `#abefa3` `[∞ i2]` pill, and committed headless Chromium test suite.
- `apps/i2-companion/tools/quest/spatialhost/` (`SpatialHostActivity.kt`, `SpatialHostLogic.kt`, `SpatialHostLogicTest.kt`, `AndroidManifest.xml`), `with-quest-spatial-host.cjs`, `with-quest-home-proof.cjs`, `app.config.ts` — exclusive Meta Spatial SDK `0.15.0` `AppSystemActivity` on `spatialhost` (`com.mrdj.i2companion.spatial`), path-scoped `WebViewAssetLoader` (`/assets/spatial-panel/`), `homeproof`-isolated assets, disabled/unexported `DevLauncher` activities in `spatialhost`, `YawFollower` hysteresis + `onRecenter`, `BoundedChatState` snapshot trimming, hardened WebView lifecycle (`FrameLayout` detach before `destroy()`, `onReceivedHttpError`, `onRenderProcessGone`, locked-down `showUnavailable`), and CRLF-safe idempotent Expo config plugins.
- `apps/i2-companion/tools/quest/short-cmake.gradle`, `eslint.config.js`, `tests/quest-spatial-host.test.ts`, `docs/quest/AGENT_WORKFLOW.md` — checkout-scoped `%TEMP%\nrq-cxx-<key>`, workspace `temp/nrq-nm-<key>` + `.nrq-nm-managed` `npm ci` recovery, JVM Kotlin unit tests (`:app:testSpatialhostUnitTest`), and expanded plugin/CRLF/contract tests.

### Verification summary
- `apps/i2-ide-prototype`: `npm run build:spatial` PASS, `npm run build` PASS, `npx tsc --noEmit` 0 errors in `src/spatial/*`, `src/app/home/*`, and `vite.spatial.config.ts` (pre-existing errors in `App.tsx` and `src/imports/stylist-screen.tsx`); `build-hosted` + `spatial-panel.test.mjs` + `home-import-pricing.test.mjs` + `source-asset-urls.test.mjs` + `hosted-build.test.mjs` PASS (`12/12`); preview at `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/generated/quest-depth-spatial-panel-preview.png`.
- `apps/i2-companion`: `npm run typecheck` PASS; `npm run test:unit` PASS (`35/35`); `npm run lint` PASS (ESLint 0 errors / 10 pre-existing warnings, Prettier clean); `npm run build:web` PASS; `npm run expo-doctor` `20/21` PASS, `1/21` FAIL (6 pre-existing SDK 57 patch mismatches).
- Quest native (`QUEST_BUILD=1`): `npx expo prebuild --platform android --no-install` PASS; `:app:testSpatialhostUnitTest` PASS (`3/3` in `SpatialHostLogicTest`); `assembleSpatialhost` PASS (`195,866,659` B, `homeproof_assets=0`); `assembleHomeproof` PASS (`200,475,568` B); `assembleDebug` (Viro) PASS (`174,675,153` B).
- `short-cmake.gradle` 317-char junction + simulated `npm ci` recovery test PASS; isolated clean phone build (`../temp/i2-companion-phone-check`, `QUEST_BUILD` unset, removed after check) PASS (`PHONE_HAS_SPATIAL=False`, `PHONE_HAS_HOMEPROOF=False`, `PHONE_HAS_VR_MAIN=False`, `assembleDebug` `307,197,994` B, separate `%TEMP%\nrq-cxx-8aa92504`).
- Repo/MDS: `npx mds doctor --fast` PASS in `apps/i2-companion` (`95/100`, 0 errors) and `apps/i2-ide-prototype` (`65/100`, 0 errors); `git diff --check` PASS.

### Deviations & IME tradeoff notes
- **Deviation (`dist-spatial-panel` path)**: Spatial panel bundle builds to `dist-spatial-panel/` (matching `dist-hosted/`) so `npm run build` in `apps/i2-ide-prototype` does not erase it.
- **`PanelDisplayBase.imm` IME tradeoff**: `PanelDisplayBase.dispatchEvent` returns early whenever `imm?.isAcceptingText() == true`. Private reflection remains omitted pending headset proof; `panel.tsx` blurs `<input>` on `chat.submit`/`Escape` and `onPause()` hides soft input, leaving Send/Recenter/scroll clicks while `<input>` stays focused as an explicit on-headset test item.

### Unverified on-headset blockers
- Quest 3S install/launch of `app-spatialhost.apk`, actual headset visual comparison against `Screenshot 2026-11-23 165637.png`, controller ray/button/text input & virtual keyboard (`PanelDisplayBase.imm`), live `state.snapshot` round-trip in Quest WebView, yaw-only facing & panel front visibility during 90°/180° walk-around and `onRecenter`, pause/resume, and headset logs/screenshots remain **unverified** until the headset is available.

---

## Latest input follow-up (2026-12-02)

This section supersedes the 2026-11-23 device-status statement above for the current `spatialhost` build. This branch is **not accepted as working on headset**.

### What changed in this follow-up

- Updated `SpatialHostActivity` to use the current default Interaction SDK route through `VRFeature` (removed the explicit `SIMPLE_CONTROLLER` / legacy `InputSystem` selection).
- Explicitly activates `IsdkSystem` and enables `IsdkDefaultCursorSystem` input with its public `enableInput(true)` API.
- Removed the Activity's custom `dispatchKeyEvent` forwarding so the focused WebView follows Android's normal key dispatch.
- Added the optional `oculus.software.handtracking` feature declaration; the manifest already requests `com.oculus.permission.HAND_TRACKING`.
- Updated `tests/quest-spatial-host.test.ts` to assert the selected input path and hand-tracking declarations.

These are source/configuration changes only; they do **not** prove that the input works in the headset.

### Build and install evidence

- `npm run typecheck` — PASS.
- `tests/quest-spatial-host.test.ts` — PASS, 7/7 focused assertions.
- `npm run build:spatial` in `apps/i2-ide-prototype` — PASS.
- `QUEST_BUILD=1 npx expo prebuild --platform android --no-install` — PASS.
- `:app:assembleSpatialhost` — PASS; APK built at `apps/i2-companion/android/app/build/outputs/apk/spatialhost/app-spatialhost.apk`.
- Installed as an update to the existing package `com.mrdj.i2companion.spatial`; no new package or app name was created. Android reported the update at `2026-12-02 13:11:36`.

### Current headset result and blocker

- **User-reported failure after the update:** there is no usable pointing ray from the hand/controller again. Treat this as a blocking regression; do not describe the ray as fixed or hand the build over as ready to test. Whether hand tracking itself remains active and whether controller buttons can still select the panel were not independently verified.
- Keyboard text entry on this updated build is **not verified**. Earlier video evidence showed the OS keyboard and ray, but typed text did not reliably change; that older evidence does not establish the current build's behavior.
- The only screenshot captured during the update showed Horizon OS's sensor/privacy lock screen, not the app. It is not evidence of app rendering or input behavior. No further device polling or screenshot was performed after that check.
- Reliable multi-character text entry and send/submit also remain **unverified on the current build**.

### Remaining work before calling this slice usable

1. Diagnose and restore a visible, usable controller ray while retaining the requested hand tracking; verify both controller and hand interaction rather than inferring success from enabled systems or manifest entries.
2. Verify repeated keyboard key presses and text composition actually update the React input, then verify submit. The pointer/key activation issue and Android/WebView IME delivery must be distinguished with on-device evidence.
3. Only report a build as ready after the app is visibly foregrounded and these interactions pass on the headset. Capture evidence only when the app itself is confirmed visible; do not use an OS lock-screen capture as app proof.
4. Complete the original headset acceptance still outstanding: visual comparison, typed bridge round-trip, panel orientation/recenter while moving around it, and pause/resume. Preserve the existing phone/Viro variants and app identity.

**Current disposition:** source changes compile and the update is installed, but the user's latest report says the ray is missing. The app is **not ready for acceptance**; the device interaction defect remains open. No claim of completion is justified by the build or static tests.
