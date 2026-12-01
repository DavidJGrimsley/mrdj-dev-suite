# Quest Depth foundation

- Status: ACTIVE (black-screen startup fixed and panel visible on Quest 3S; worn controller, keyboard, and movement checks pending).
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

- **Blocker**: Rebuilt `app-spatialhost.apk` has NOT been installed or launched on Quest 3S `3487C10J3706TQ` (active user session `pid 27110` left untouched).
- **Next action**: User installs rebuilt `apps/i2-companion/android/app/build/outputs/apk/spatialhost/app-spatialhost.apk` (`com.mrdj.i2companion.spatial`) on Quest 3S `3487C10J3706TQ`, verifies panel visibility, cursor/controller hover+click (including overlay cursor visibility over the panel), virtual keyboard input, yaw-only facing / `onRecenter`, and pause/resume, and captures fresh `I2SpatialHost` logcat + native Quest screenshot if needed.

## Black-screen investigation & fix (2026-11-24, `de69e74` -> rebuilt `spatialhost`)

### Observed Quest 3S (`3487C10J3706TQ`) runtime state (`pid 27110`, `de69e74`)
- **Headset left untouched**: Read-only queries only while `com.mrdj.i2companion.spatial/com.mrdj.i2companion.SpatialHostActivity` (`pid 27110`) remained foreground.
- **Confirmed healthy XR + WebView substrate before fix**:
  - OpenXR runtime session ran at 90 FPS (`Session Begin`, `User presence changed: true`, `VrFocusService: Immersive App = com.mrdj.i2companion.spatial`).
  - Scene/layer creation succeeded (`AetherEntity` count = 3, `/aether/graphics/layers/count = 1`, `entity_mapped_count = 3`, `object_count = 3`). Note: `aether-27110-latest.log` also recorded `STATIONARY` reference space transitions.
  - Virtual panel `Display 273` (`Window{ccc947e}`, `1197x889`, `HAS_DRAWN`, `FramesLatched: 16..25`) actively rendered HTML UI offscreen (`WebViewAssetLoader` / `MimeUtil` serving `.html`/`.js`/`.css`).
- **Observed failure**: Headset view rendered completely black despite active `Display 273` latching and healthy OpenXR frame pacing.

### Root cause verified in Meta Spatial SDK `0.15.0` binary & bytecode
- **Underlay sort trap + transparent punch shader in empty void scene**:
  - In `libMetaSpatialSDK.so`, `GraphicsHSR::createQuadLayer` (`0x10a3080`) propagates `enableHolePunching(true)` into `AetherLayer->holePunching_` (`[layer+0x5c]`).
  - `AetherManager::sortActiveLayers()` (`0x14c7d6c..0x14c7d84`, comparator `0x14cb3e4..0x14cb400`) forces `sortKey = -127` (compositor underlay **behind** `ProjectionLayer`) whenever `holePunching_ != 0`, ignoring `layer.setZIndex(1)`. When `holePunching_ == 0`, it assigns `sortKey = +1` (compositor overlay **in front of** `ProjectionLayer`).
  - Meanwhile in `meta-spatial-sdk` `0.15.0` `classes.jar`, `UIPanelRenderOptions.applyTo()` leaves `PanelConfigOptions.enableTransparent = true`, causing `PanelShapeConfig.generateSceneMeshCreator()` to downgrade `PanelShapeLayerBlendType.OPAQUE` to `MASKED` (`AlphaMode.MASKED_HOLE_PUNCH`, `SceneMaterial.HOLE_PUNCH_PANEL_ALPHA_SHADER`), and `PanelShape.<init>` binds a zero-alpha `SceneTexture(Color.valueOf(0))`.
  - Unlike `HomeProofSpatialActivity` (which renders 3D `mist` / `grabPill` / `grabHit` meshes in `ProjectionLayer`, implements `onVRReady()`, enables `domStorageEnabled = true`, and attaches `WebChromeClient`), `SpatialHostActivity` has an empty black void `ProjectionLayer` and no 3D meshes, so an underlay (`sortKey = -127`) with `ProjectionLayer` covering the framebuffer left the panel invisible behind opaque black cleared pixels (or unpunched when no 3D punch geometry overlapped).
- **Hypothesis / secondary resilience factors (not independently isolated on headset)**: Missing `Visible(true)` on `panelEntity`, missing `onVRReady()` placement hook, missing `onPause()` -> `onResume()` re-placement (`STATIONARY` refspace/sleep recovery), and `domStorageEnabled = false` / unlogged WebView subresource or console diagnostics.

### Fixes applied
- [`apps/i2-companion/tools/quest/spatialhost/SpatialHostActivity.kt`](apps/i2-companion/tools/quest/spatialhost/SpatialHostActivity.kt):
  - Changed `scene.enableHolePunching(true)` -> `scene.enableHolePunching(false)` in `onSceneReady()` so `PanelSceneObject.layer` renders as a `sortKey = +1` compositor overlay in front of the empty void `ProjectionLayer` (without changing `UIPanelSettings` to unverified `PanelCreator` internals).
  - Added `Visible(true)` component to `panelEntity`.
  - Added `override fun onVRReady()` to place panel immediately once VR is ready if `!hasPlaced`.
  - Added `pausedWhileRunning` tracking across `onPause()`/`onResume()` to queue recenter (`resume_recenter_queued`) and invalidate `hostWebView` on resume.
  - Enabled `domStorageEnabled = true`, added `WebChromeClient.onConsoleMessage` (`panel_console`), logged `panel_page_started` / `panel_page_finished` (`view?.setBackgroundColor(PANEL_BACKGROUND)` + invalidate), and logged non-main-frame subresource errors (`panel_subresource_error`, `panel_subresource_http_error`).
  - Used `PanelPlacementCalculator.computeFrontPose` in `placeInFrontOfViewer()`, plus structured logs (`vr_ready`, `panel_setup_complete`, `scene_ready`, `viewer_pose_untracked`, `placed_panel`).
- [`apps/i2-companion/tools/quest/spatialhost/SpatialHostLogic.kt`](apps/i2-companion/tools/quest/spatialhost/SpatialHostLogic.kt) & [`apps/i2-companion/tools/quest/spatialhost/SpatialHostLogicTest.kt`](apps/i2-companion/tools/quest/spatialhost/SpatialHostLogicTest.kt):
  - Extracted pure `Vec3`, `PanelPlacement`, and `PanelPlacementCalculator.computeFrontPose()` and added JVM regression test `panelPlacementPlacesInFrontAndFacesViewer`.
- [`apps/i2-companion/tests/quest-spatial-host.test.ts`](apps/i2-companion/tests/quest-spatial-host.test.ts):
  - Added source/config regression assertions for `scene.enableHolePunching(false)`, `!scene.enableHolePunching(true)`, `Visible(true)`, `override fun onVRReady()`, `WebChromeClient`, `onConsoleMessage`, and `view?.setBackgroundColor(PANEL_BACKGROUND)`.

### Tradeoff & what remains UNVERIFIED on headset
- **Known overlay cursor tradeoff**: Verified in `meta-spatial-sdk-isdk` `0.15.0` `IsdkDefaultCursorSystem` (`classes.jar`) that the 3D cursor (`singleSidedQuad`) and ray laser (`box`) render as `SceneMesh` objects in `ProjectionLayer`. With `scene.enableHolePunching(false)` (`sortKey = +1` overlay), the 3D cursor dot may render behind the overlay quad over the panel surface while laser edges and DOM `:hover`/`:focus` still apply — needs on-headset evaluation to decide whether to switch to `PanelCreator` (`enableTransparent = false`) + underlay later.
- **Unverified on Quest 3S**: Rebuilt `app-spatialhost.apk` installation, actual visual panel appearance, panel orientation (`+Z` look direction), yaw tracking / walk-around / `onRecenter`, controller ray hover/click & cursor visibility over the panel, virtual keyboard open & `PanelDisplayBase.imm` behavior while `<input>` holds focus, pause/resume recenter, and live `I2SpatialHost` logcat output (`panel_setup_complete`, `vr_ready`, `placed_panel`, `panel_page_finished`, `panel_console`).

### Validation results (after final edits, 2026-11-24)
- `apps/i2-companion`:
  - `QUEST_BUILD=1 npx expo prebuild --platform android --no-install`: PASS
  - `npm run test:unit`: PASS (`35/35`, 0 fail, 0 skipped)
  - `npm run typecheck`: PASS (`0` errors)
  - `npm run lint`: PASS (`eslint`: `0` errors, 10 pre-existing warnings; `prettier -c`: clean)
  - `.\gradlew.bat :app:testSpatialhostUnitTest :app:assembleSpatialhost :app:assembleHomeproof :app:assembleDebug -I ..\tools\quest\short-cmake.gradle --console=plain`: PASS (`BUILD SUCCESSFUL`)
    - `:app:testSpatialhostUnitTest`: PASS (`4/4` in `SpatialHostLogicTest`: `originAndPanelAssetScopeIsolateSpatialPanel`, `yawFollowerUsesHysteresisAndSettlesWithinOneDegree`, `boundedChatStateNeverExceedsSnapshotCap`, `panelPlacementPlacesInFrontAndFacesViewer`)
    - `app-spatialhost.apk`: `195,866,955` B (`openxr_sha256=4eb8b73a8d3e7eed03abd28b7c42fc39de9c1e4ee6a50173d4ad3efaf9b83b97`, `spatial_assets=7`, `homeproof_assets=0`, `infie_assets=0`, `font_assets=0`)
    - `app-homeproof.apk`: `200,475,864` B (`openxr_sha256=4eb8b73a...`, `spatial_assets=0`, `homeproof_assets=1`, `infie_assets=1`, `font_assets=6`)
    - `app-debug.apk`: `174,675,449` B (`openxr_sha256=5a685337...`, Viro intact)
- Note: Existing `npm run expo-doctor` still reports 20/21 PASS, 1/21 FAIL (known 6 pre-existing Expo SDK 57 patch mismatches documented in `docs/quest/AGENT_WORKFLOW.md`).

## Black world retry (2026-11-30)

The user wore installed Spatial host commit `7af1997` and still saw an entirely black world. That observation falsifies `7af1997` as a complete fix. This section does not claim the new build is visible in the headset.

### Facts

- `7af1997` called `scene.enableHolePunching(false)` and `SceneLayer.setZIndex(1)` after the panel existed. Registration was `ViewPanelRegistration`. In Spatial SDK 0.15.0 that type builds `PanelConfigOptions` from `UIPanelSettings` and does not run `PanelRegistration` config modifiers.
- Bytecode in `meta-spatial-sdk-0.15.0` and `meta-spatial-sdk-toolkit-0.15.0`:
  - `UIPanelRenderOptions.applyTo` writes `LayerConfig` with `zIndex` 0 and does not change `enableTransparent`.
  - `PanelShape.createLayer` calls `setZIndex` only when `LayerConfig.zIndex != 0`.
  - `PanelShapeConfig` defaults `enableTransparent` to true. `generateSceneMeshCreator` then changes blend `OPAQUE` to `MASKED` and selects the alpha hole-punch shader. With `enableTransparent` false, feather false, and blend `OPAQUE`, it selects `AlphaMode.HOLE_PUNCH` and `HOLE_PUNCH_SHADER` (full-quad punch).
  - Base `PanelRegistration.panelCreator` runs the init lambda, then `configOptions()` (applies config modifiers), then constructs `PanelSceneObject`. That constructor calls `PanelShapeConfig.init()` before `PanelShape`.
  - `config` and `panel` are extension lambdas. A two-parameter lambda does not compile.
- Official docs fetched 2026-11-30 with `metavr docs` (category `SPATIAL_SDK`): `OPAQUE` ignores texture alpha and `MASKED` cuts out by alpha (`documentation/spatial-sdk/spatial-sdk-2dpanel-layers.md`, page `last_updated` 2026-04-22). The advanced hole-punch sample uses `LayerConfig` `zIndex = -1`. `LayerConfig` in reference `v0.15.0` defaults `zIndex` to 0 and says higher values render on top.
- HomeProof, phone, and Viro sources were not changed. HomeProof still uses `ViewPanelRegistration`, `enableHolePunching(true)`, and runtime `zIndex` 1.
- An older offscreen capture, `generated/quest-webview-live.png`, shows the spatial UI drawing. It is not a worn capture and was not taken this session.
- Placement code is unchanged: `LOCAL_FLOOR`, initial pose 1.40 m forward, yaw-only follower, untracked eye height rejected.

### Hypothesis, not headset-proven

The black world is consistent with an underlay whose reveal punch was turned off, and with a masked alpha punch of a transparent surface. This build sets `enableTransparent = false`, blend `OPAQUE`, feather false, and `LayerConfig.zIndex = 1` before `PanelShape` init, and turns `scene.enableHolePunching(true)` back on. An overlay at z-index 1, or a full-quad punch of a remaining underlay, should show the opaque panel. Neither path has been seen on the Quest.

### Code

- `apps/i2-companion/tools/quest/spatialhost/SpatialHostActivity.kt`: `PanelRegistration` receiver lambda; `configurePanelForCompositor` before construction; hole punching on. Runtime `setZIndex(1)` and opaque `#0A0814` backgrounds stay.
- `apps/i2-companion/tests/quest-spatial-host.test.ts`: asserts hole punching on, `enableTransparent = false`, creation-time z-index, and `PanelRegistration` rather than `ViewPanelRegistration`.

### Checks (2026-11-30)

- `npm --prefix apps/i2-companion run test:unit`: PASS, 35/35, 0 fail.
- `npm --prefix apps/i2-companion run typecheck`: PASS.
- `npx mds doctor --fast apps/i2-companion`: PASS, 0 errors, 1 warning (`seo metadata` missing sitemap/robots). Lint and typecheck passed inside doctor.
- `git diff --check`: no whitespace errors. Git warned that the worksheet LF will be normalized to CRLF.
- `QUEST_BUILD=1 npx expo prebuild --platform android --no-install`: PASS. The first Gradle compile failed on the registration lambda shape; the receiver form above compiled.
- `.\gradlew.bat :app:testSpatialhostUnitTest :app:assembleSpatialhost :app:assembleHomeproof :app:assembleDebug -I ..\tools\quest\short-cmake.gradle --console=plain`: `BUILD SUCCESSFUL` in 28s.
  - `SpatialHostLogicTest`: 4 tests, 0 failures (`originAndPanelAssetScopeIsolateSpatialPanel`, `yawFollowerUsesHysteresisAndSettlesWithinOneDegree`, `boundedChatStateNeverExceedsSnapshotCap`, `panelPlacementPlacesInFrontAndFacesViewer`).
  - `app-spatialhost.apk`: 195,866,651 bytes, SHA-256 `b047e843d50629764f00af5144c33479a125f098b4b33992e92db062448a1312`, `assets/spatial-panel` entries 7, no `assets/infie`, OpenXR loader SHA-256 `4eb8b73a8d3e7eed03abd28b7c42fc39de9c1e4ee6a50173d4ad3efaf9b83b97`.
  - `app-homeproof.apk`: 200,475,564 bytes, SHA-256 `51fd3b2d7d8c19817c4be8d44364a36b3bf4eb743cdb251381f4217ec623faa2`, includes `assets/infie/infie-mist.glb`, same Spatial SDK OpenXR loader hash.
  - `app-debug.apk`: 174,675,149 bytes, SHA-256 `f97d61e9a6f4e60f03baaac7cd34a7e44cf30d24329a9553bcdbe4e214a68f69`, Viro OpenXR loader SHA-256 `5a6853378430b2cbb75ec34a14e7494ed49cb248e516adfa9fe6bd7032eb7750`.
- `res/raw/assets_infie_*.glb` is in both spatialhost and homeproof. That is the main resource set, not the homeproof `assets/infie` pack.

### Install and startup logs (2026-12-01 device time)

- Code commit remains `5d5027b80ba957ae87f36d03fa2ff3e6eeceef0e`. Worksheet commit `0d0477a` did not change the APK. Branch HEAD at install was `0d0477a`. Local APK `apps/i2-companion/android/app/build/outputs/apk/spatialhost/app-spatialhost.apk`, 195,866,651 bytes, mtime `2026-11-30T16:18:50-05:00`, SHA-256 `b047e843d50629764f00af5144c33479a125f098b4b33992e92db062448a1312`.
- Before install, `npx -y metavr -d 3487C10J3706TQ app foreground` reported `com.oculus.vrshell` / `com.oculus.panelapp.controlbar.ControlBarActivity`. That is the system shell, so the spatial host was installed and then launched. No other user app was stopped.
- `npx -y metavr -d 3487C10J3706TQ app install --replace` of that APK: `Installation successful`. `app info` package `com.mrdj.i2companion.spatial`, versionName `1.0.0`, versionCode `1`, `first_install_time` `2026-11-23 23:26:41`, `last_update_time` `2026-12-01 08:23:20`, data dir `/data/user/0/com.mrdj.i2companion.spatial`. Data was kept.
- Installed path `/data/app/~~fRXSJoZ1lqMNxA16rsCqiQ==/com.mrdj.i2companion.spatial-mBiZDwzJR-cNeH940VJX9Q==/base.apk`. Device `sha256sum` equals the local APK: `b047e843d50629764f00af5144c33479a125f098b4b33992e92db062448a1312`.
- Launch `com.mrdj.i2companion.spatial` succeeded. One later foreground read was `com.mrdj.i2companion.spatial` / `com.mrdj.i2companion.SpatialHostActivity`. No screenshot.
- One logcat dump, not a follow. `I2SpatialHost` has a single line: `08:24:21.162 activity_created exclusiveRuntime=true` (pid 18433). No `scene_ready`, `vr_ready`, `panel_setup_complete`, `placed_panel`, or WebView console line was present. No `FATAL EXCEPTION`.
- Same second, pid 18433: `Failed to get next predicted state for spatial view`, `updateBegin(frameContext) = ErrorNotReady -32`, `ErrorNotFound -25`. About a minute later, system logs say `screen is: OFF`, `PT is: OFF`, and `Skipping LSG update due to device being doffed`.
- That startup does not show the worn black world. The panel is created in `onSceneReady`, and that callback had not logged while the display was off. No further code change was made from this trace. The compositor change is still unproven on a worn headset.
- Still unproven: worn panel visibility, facing, yaw follow, recenter, controller hits, and the virtual keyboard. Do not treat the black world as fixed. No further status polling after this dump.

## Black-screen fix verified on Quest (2026-12-01)

- The user reported that the installed `5d5027b` build still showed a black world. On a fresh launch of that build, the live logs showed an active VR scene, a configured compositor layer, a panel pose 1.4 m in front of the viewer, and a loaded WebView.
- The Spatial host now uses `ViewPanelRegistration` with `PanelRenderMode.Mesh()` and draws the WebView texture in the scene. This removes dependence on quad layer ordering, alpha masking, and hole punching for this panel. The app label is `i² Spatial`.
- Expo prebuild, the Spatial host, Home proof and Viro debug APK builds, four native JVM tests, all 35 companion unit tests, lint, typecheck, and `mds doctor --fast` passed. Doctor reported the existing web metadata warning.
- Installed and launched `com.mrdj.i2companion.spatial` on Quest 3S `3487C10J3706TQ`. Installed and built APK SHA-256 matched: `86406598b298b95e218a99fbc4a83732b0c5822ff9ae551cb19d5283e9fd4e18`. Device logs confirmed `mode=mesh hasLayer=false hasDisplay=true`, panel placement, page load, and `panel_bridge_ready`. With the target activity in the foreground, the headset rendered the Home panel with the Infie greeting, Recenter, and the chat field.
- A worn interaction test is still needed for controller hits, keyboard, text submission via controller, walking around the panel, and pause/resume.

## Hand input permission (2026-12-01)

- The user saw hand outlines but could not point at the panel. The installed Spatial host declared the optional hand-tracking feature but did not request Quest's `com.oculus.permission.HAND_TRACKING` permission.
- Added the permission to the Spatial host manifest and installed the rebuilt **i²** APK. The device APK matched the local build and Android reported `granted=true`. The headset was asleep during remote verification, so hand pointing, pinch selection, and physical controller interaction still need a worn test.
