# Quest Depth foundation

- Status: BLOCKED (on-headset Quest verification pending; Quest device in use by another task)
- Task source: `project/agent/handoffs/2026-11-23-quest-depth-foundation.md`, Branch 1. Unmapped on the control roadmap.
- Base: `928735bf75a607cd7d8c845ae96f2cda0f2ddbb4` on `feat/quest-depth-foundation` (handoff), parent `29a674d602f99b4954710c4d2fa461ba12aa27ec`.
- Prior implementation commits: `08334c971a0938961e41d949ef4289fd7d0bf58c` (implementation), `79ec0afe71ea328405ff4423f5a34d06c2873b9e` (docs).
- Contrarian review addressed: `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/generated/quest-depth-foundation-contrarian-review-2026-11-23-gemini-neon.md` (Gemini 4 Neon).
- Worker: Gemini Hydrogen continuation session, sole writer. Headset left untouched (not installed, launched, captured, interrupted, or polled).

## Accepted plan

Deliver the Branch 1 minimal vertical slice on `feat/quest-depth-foundation` and resolve all validated contrarian-review findings without introducing private `PanelDisplayBase.imm` reflection until headset-tested:
- One Meta Spatial SDK 0.15.0 `AppSystemActivity` (`SpatialHostActivity`) owns XR for `com.mrdj.i2companion.spatial` (`spatialhost` buildType), skipping React Native/Viro boot while preserving `homeproof`, Viro `debug`, and phone builds.
- Share the real desktop `HomeChatComposer` and `INFIE_HOME_GREETING` via `apps/i2-ide-prototype/vite.spatial.config.ts` -> `dist-spatial-panel/`, resolving shared `Space Grotesk` + `Rounded Mplus 1c` fonts from `apps/i2-companion/assets/fonts/` (`@companion-fonts`) without duplicating 3.6 MB of font binaries in git.
- Isolate `WebViewAssetLoader` and `SpatialOriginPolicy` strictly to `https://appassets.androidplatform.net/assets/spatial-panel/`, move `homeproof` assets out of `src/main/assets` into `homeproof`-scoped generated assets, disable/unexport unused `DevLauncher` activities in `spatialhost`, and harden WebView lifecycle (`FrameLayout` detach before `destroy()` after `super.onDestroy()`, `onReceivedHttpError`, `onRenderProcessGone`, locked-down `showUnavailable`).
- Smooth yaw-only facing with hysteresis (`YawFollower`: 10 deg start, 1 deg settle, 120 deg/s cap, `dt <= 0` no-op) and wire `VrActivity.onRecenter(Boolean)`.
- Bound serialized host snapshots (`BoundedChatState`), preserve client draft on failed `postMessage`, show validation feedback, and gate `DebugInstrumentPanel` behind `import.meta.env.DEV || ?debugMode=1` (`BuildConfig.DEBUG`).

## Contrarian review resolution (`quest-depth-foundation-contrarian-review-2026-11-23-gemini-neon.md`)

- **HIGH-1 (IME / `PanelDisplayBase.imm` focus drop)**: Verified in `meta-spatial-sdk-0.15.0` `PanelDisplayBase.dispatchEvent` bytecode (`imm?.isAcceptingText() == true` returns early). Per handoff and user constraint, private reflection on `PanelDisplayBase.imm` was NOT added without headset proof. Added public `presentation?.window?.setBackgroundDrawable(...)`, `onPause()` `hideSoftInputFromWindow`, and panel-side `<input>` blur on `chat.submit` / `Escape` (desktop `App.tsx` unchanged). Tradeoff documented: controller clicks on `Send`, `Recenter`, or scroll while `<input>` holds focus remain expected to drop until `<input>` blurs; headset testing must verify virtual keyboard open and whether `PanelDisplayBase.imm` clearing is necessary.
- **HIGH-2 (Yaw hysteresis & `onRecenter`)**: Accepted & fixed in `SpatialHostLogic.kt` (`YawFollower`) and `SpatialHostActivity.kt` (`override fun onRecenter`). Verified by JVM unit test `yawFollowerUsesHysteresisAndSettlesWithinOneDegree`.
- **HIGH-3 (`short-cmake.gradle` `npm ci` rebuild & `%TEMP%\nrq-cxx` collision)**: Accepted & fixed. Default `cxxRoot` now uses `%TEMP%\nrq-cxx-<checkoutKey>`; managed junctions target workspace `temp/nrq-nm-<checkoutKey>` when `<= 259` chars (else `<drive>:\nrq-nm-<checkoutKey>`) with `.nrq-nm-managed` marker cleanup on `npm ci` replacement. Verified on a 317-char probe + simulated `npm ci` re-run (`short_cmake_junction_test=PASS`) and isolated phone build (`nrq-cxx-8aa92504` vs `nrq-cxx-75b106f9`).
- **MEDIUM-1 (Snapshot size wedge & draft preservation)**: Accepted & fixed via `BoundedChatState` (verified by `boundedChatStateNeverExceedsSnapshotCap`), `HomeChatComposer` optional `maxLength`/`inputRef`, validation notice, `try/catch` around `postMessage` keeping `draft` on failure, and rejected-snapshot tracking (verified in `spatial-panel.test.mjs`).
- **MEDIUM-2 (WebView lifecycle, 404 HTTP error, renderer crash, `showUnavailable`)**: Accepted & fixed via `FrameLayout` wrapper, `super.onDestroy()` before `webView.destroy()`, `onReceivedHttpError`, `onRenderProcessGone`, and `detachBridgeListener` + locked-down `WebViewClient` in `showUnavailable`. (Runtime execution of Android WebView callbacks pending device test.)
- **MEDIUM-3 (AssetLoader origin scope, `homeproof` asset bleed, DevLauncher manifest)**: Accepted & fixed via `SpatialOriginPolicy`, `homeproof`-scoped `syncHomeProofAssets` (`app-spatialhost.apk` has `homeproof_assets=0`, `infie_assets=0`, `font_assets=0`), `tools:node="removeAll"`, and `DevLauncherActivity`/`AuthActivity`/`DevLauncherErrorActivity` disabled/unexported in `spatialhost` merged manifest.
- **MEDIUM-4 (Test gaps, CRLF prebuild corruption, Gradle task hygiene)**: Accepted & fixed via committed `spatial-panel.test.mjs`, `SpatialHostLogicTest.kt`, expanded `quest-spatial-host.test.ts` (CRLF & `installFiles` idempotence), `$buildDir/generated/spatialPanelAssets/spatialhost` with `inputs`/`outputs`, `vite.spatial.config.ts` in `tsconfig.json`, and hosted desktop browser tests (`home-import-pricing.test.mjs`).
- **LOW-1 (Duplicate fonts, un-gated debug panel, desktop alignment)**: Accepted & fixed by removing 3 duplicate `.ttf` binaries from `src/spatial/fonts/` (aliased via `@companion-fonts`), gating debug access behind `BuildConfig.DEBUG` (`?debugMode=1`) / `import.meta.env.DEV`, preserving `line-height: 1.5` in `homeChatComposer.css`, and aligning `#0a0814` radial surface + `#abefa3` `[∞ i2]` header pill with `Screenshot 2026-11-23 165637.png` (leaving `theme.css`/`I2Logo` separate for Branch 1).

## Validation evidence (all run after final code edits)

- `apps/i2-ide-prototype`:
  - `npm run build:spatial`: PASS (`dist-spatial-panel/` with `index.html`, JS, CSS, `SpaceGrotesk-Medium`, `SpaceGrotesk-Bold`, `MPLUSRounded1c-Regular`, `ellipsis-latin`)
  - `npm run build`: PASS (`dist-spatial-panel/` intact)
  - `npx tsc --noEmit`: `0` errors in `src/spatial/*`, `src/app/home/*`, and `vite.spatial.config.ts` (pre-existing errors remain in `App.tsx` and `src/imports/stylist-screen.tsx`)
  - `node scripts/build-hosted.mjs --base / --no-pet-previews`: PASS (43 files, 55.8 MiB)
  - `node --test scripts/__tests__/spatial-panel.test.mjs scripts/__tests__/home-import-pricing.test.mjs scripts/__tests__/source-asset-urls.test.mjs scripts/__tests__/hosted-build.test.mjs`: PASS (`12/12` — fonts loaded, typed bridge round-trip, draft preservation on throw, debug gate off without `debugMode=1` and toggled via `Alt+Shift+D` with `debugMode=1`, desktop Home chat + import/tutorial regression). Preview saved at `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/generated/quest-depth-spatial-panel-preview.png`.
- `apps/i2-companion`:
  - `npm run typecheck`: PASS (`0` errors)
  - `npm run test:unit`: PASS (`35/35` across 6 suites; includes CRLF idempotence, `installFiles` idempotence, `SpatialHostActivity`/`SpatialHostLogic` invariants)
  - `npm run lint`: PASS (`eslint`: `0` errors, `10` pre-existing warnings; `prettier -c`: clean)
  - `npm run expo-doctor`: `20/21` PASS, `1/21` FAIL (same 6 pre-existing Expo SDK 57 patch mismatches per `docs/quest/AGENT_WORKFLOW.md`)
  - `npm run build:web`: PASS (`Exported: dist`)
  - `QUEST_BUILD=1 npx expo prebuild --platform android --no-install`: PASS
  - `.\gradlew.bat :app:testSpatialhostUnitTest -I ..\tools\quest\short-cmake.gradle`: PASS (`3/3` in `SpatialHostLogicTest`)
  - `.\gradlew.bat :app:assembleSpatialhost -I ..\tools\quest\short-cmake.gradle`: PASS (`app-spatialhost.apk`, `195,866,659` B; `libopenxr_loader.so` SHA-256 `4eb8b73a8d3e7eed03abd28b7c42fc39de9c1e4ee6a50173d4ad3efaf9b83b97`; `spatial_assets=7`, `homeproof_assets=0`, `infie_assets=0`, `font_assets=0`; merged manifest disables `.MainActivity`, `.VRActivity`, `DevLauncherActivity`, `AuthActivity`, `DevLauncherErrorActivity` and leaves `.SpatialHostActivity` as sole launcher/VR activity)
  - `.\gradlew.bat :app:assembleHomeproof -I ..\tools\quest\short-cmake.gradle`: PASS (`app-homeproof.apk`, `200,475,568` B; `openxr_sha256=4eb8b73a...`, `homeproof_assets=1`, `infie_assets=1`, `font_assets=6`)
  - `.\gradlew.bat :app:assembleDebug -I ..\tools\quest\short-cmake.gradle`: PASS (`app-debug.apk`, `174,675,153` B; Viro `openxr_sha256=5a685337...`)
- `short-cmake.gradle` 317-char probe + simulated `npm ci` re-run test: PASS (`short_cmake_junction_test=PASS`, cleaned up)
- Isolated clean phone check (`../temp/i2-companion-phone-check`, `QUEST_BUILD` unset, removed after check):
  - `npx expo prebuild --platform android --no-install`: PASS (`PHONE_HAS_SPATIAL=False`, `PHONE_HAS_HOMEPROOF=False`, `PHONE_HAS_VR_MAIN=False`)
  - `.\gradlew.bat :app:assembleDebug -I ...\tools\quest\short-cmake.gradle`: PASS (`307,197,994` B; isolated `%TEMP%\nrq-cxx-8aa92504`)
- Repo / MDS:
  - `npx mds doctor --fast` in `apps/i2-companion`: PASS (`95/100`, `0` errors, `1` warning)
  - `npx mds doctor --fast` in `apps/i2-ide-prototype`: PASS (`65/100`, `0` errors, `7` warnings)
  - `git diff --check`: PASS

## Blockers and next action

- **Blocker**: Quest 3S headset is in use by another task; on-device install, launch, controller/keyboard input, `PanelDisplayBase.imm` Send/Recenter/scroll behavior while `<input>` is focused, yaw-only facing & 90/180 deg walk-around / `onRecenter`, pause/resume, WebView error/crash recovery on device, and native Quest screenshots/logs remain **UNVERIFIED**.
- **Next action**: When the Quest 3S is free, install `apps/i2-companion/android/app/build/outputs/apk/spatialhost/app-spatialhost.apk` (`com.mrdj.i2companion.spatial`), verify all Gate 4/5/7 items on headset, capture native Quest screenshots/logs to `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/generated/`, and verify whether `PanelDisplayBase.imm` clearing is needed on Quest 3S.
