# Quest Depth foundation

- Status: BLOCKED (on-headset Quest verification pending; Quest device in use by another task)
- Task source: `project/agent/handoffs/2026-11-23-quest-depth-foundation.md`, Branch 1. Unmapped on the control roadmap.
- Base: `928735bf75a607cd7d8c845ae96f2cda0f2ddbb4` on `feat/quest-depth-foundation` (handoff), parent `29a674d602f99b4954710c4d2fa461ba12aa27ec`.
- Implementation commit: `08334c971a0938961e41d949ef4289fd7d0bf58c` (`feat(quest): implement Quest Depth spatial host foundation`)
- Worker: Gemini Hydrogen continuation session, sole writer. Prior Grok session `70535599-8683-40ab-980a-8eee02731c00` stopped with HTTP 402 usage exhausted. Headset left untouched.

## Accepted plan

Deliver the Branch 1 minimal vertical slice on `feat/quest-depth-foundation`:
- One Meta Spatial SDK 0.15.0 `AppSystemActivity` (`SpatialHostActivity`) owns XR for `com.mrdj.i2companion.spatial` (`spatialhost` buildType), skipping React Native/Viro boot while preserving `homeproof`, Viro `debug`, and phone builds.
- Share the real desktop `HomeChatComposer` and `INFIE_HOME_GREETING` via a dedicated Vite panel bundle (`apps/i2-ide-prototype/vite.spatial.config.ts`) packaged into `dist-spatial-panel` with relative `./` assets and local `Space Grotesk` + `Rounded Mplus 1c` + `ellipsis-latin` fonts.
- Serve assets exclusively over `WebViewAssetLoader` (`https://appassets.androidplatform.net/assets/spatial-panel/index.html`) with file/content/DOM storage disabled and a feature-gated, origin/frame/schema-validated `WebViewCompat.addWebMessageListener` (`i2Host`).
- Upright yaw-only smoothed facing (`FaceUserSystem` + `yawTowardViewer` with 10 deg dead zone, 120 deg/s cap) and explicit `Recenter` action (`placeInFrontOfViewer`).
- Clean panel chrome (`i2` mark + `Home` + `Recenter`), focus border state, loading/error states, and hidden-by-default debug-only instrument panel (`Alt+Shift+D` or `?debug=1`).
- No window manager, Meet Infie tutorial, Project/Session content, or cross-device sync claims.

## Findings and decisions

- **Gradle Windows 260-char junction failure (`short-cmake.gradle`)**: Prior session moved `node_modules/@react-native-async-storage` to `F:\nrq-nm\@react-native-async-storage` and created a directory junction, but on subsequent Gradle runs `probe.canonicalPath.length() <= 259` failed to recognize the junction and threw `Refusing to move ... because F:\nrq-nm\@react-native-async-storage already exists`. Fixed by resolving `packageDir.toPath().toRealPath()` before checking path length and scoping any fresh junction target by checkout path hash (`nrq-nm-<hex>`).
- **Spatial panel output collision (`vite.spatial.config.ts`)**: `dist/spatial-panel` was wiped whenever `apps/i2-ide-prototype` ran `npm run build` (`vite.figma.config.ts` cleans `dist/`). Moved spatial panel output to `dist-spatial-panel/` (matching `dist-hosted/`) and updated `with-quest-spatial-host.cjs` to sync and clean stale assets from `dist-spatial-panel`.
- **ESLint scanning built Android assets (`eslint.config.js`)**: `syncSpatialHostAssets` copies Vite-minified JS into `android/app/src/spatialhost/assets/spatial-panel/assets/`, which triggered 627 ESLint errors until `android/**`, `ios/**`, `.expo/**`, and `native/**` were ignored (matching `.prettierignore`).
- **`PanelDisplayBase.imm` audit (`meta-spatial-sdk-0.15.0` JAR bytecode)**: Verified via `javap -c -p` that `PanelDisplayBase.dispatchEvent(MotionEvent, boolean)` checks `if (imm?.isAcceptingText == true) return` and drops panel touch events while an IME connection is accepting text. Per the handoff constraint to avoid unstable private reflection without tested necessity, `SpatialHostActivity.kt` does NOT reflect on `PanelDisplayBase.imm` (enforced by unit test); this must be verified on headset for Send-button click while `<input>` is focused vs Enter submit.
- **Lifecycle & resilience fixes (`SpatialHostActivity.kt`)**: Added `onResume`/`onPause` forwarding to `hostWebView` and `faceUserSystem.resetTimer()`, added `applyPanelLayerZIndex` retry in `FaceUserSystem.execute()`, retained pending `recenterRequested` until `viewerIsTracked` succeeds, and routed main-frame `onReceivedError` to `showUnavailable`.

## Validation evidence

All checks run after final implementation edits (prior to doc-only handoff commit):
- `apps/i2-ide-prototype`:
  - `npm run build:spatial`: PASS (`dist-spatial-panel/` with `index.html`, JS, CSS, `SpaceGrotesk-Medium`, `SpaceGrotesk-Bold`, `MPLUSRounded1c-Regular`, `ellipsis-latin`)
  - `npm run build`: PASS (`dist-spatial-panel/` preserved)
  - `npx tsc --noEmit`: pre-existing errors in `src/app/App.tsx` and `src/imports/stylist-screen.tsx`; zero errors in `src/spatial/*` or `src/app/home/*`
  - `npm test`: FAIL on pre-existing browser tests requiring `pnpm build:hosted` (`dist-hosted/web` missing)
- Headless Chromium (`playwright-core` + Chrome) against `dist-spatial-panel`:
  - `verify-spatial-panel.mjs`: PASS — verified missing-bridge error alert, `panel.ready` -> `state.snapshot` -> `chat.submit` -> `layout.recenter` round-trip, `Space Grotesk` (500, 700) and `Rounded Mplus 1c` (400) loaded, `data-focused="true"`, debug panel hidden by default and toggled via `Alt+Shift+D`. Preview saved at `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/generated/quest-depth-spatial-panel-preview.png`.
- `apps/i2-companion`:
  - `npm run typecheck`: PASS (`0` errors)
  - `npm run test:unit`: PASS (`34/34` tests across 6 suites)
  - `npm run lint`: PASS (`eslint`: `0` errors, `10` pre-existing warnings; `prettier -c`: all matched files formatted)
  - `npm run expo-doctor`: FAIL `1/21` checks (`20/21` passed; 6 pre-existing SDK 57 patch mismatches left unchanged per version-pin constraint)
  - `npm run build:web`: PASS (`Exported: dist`)
  - `QUEST_BUILD=1 npx expo prebuild --platform android --no-install`: PASS
  - `.\gradlew.bat assembleSpatialhost -I ..\tools\quest\short-cmake.gradle`: PASS (`app-spatialhost.apk`, `202,539,101` bytes; verified `libopenxr_loader.so` SHA-256 matches `meta-spatial-sdk:0.15.0@aar` `4EB8B73A8D3E7EED03ABD28B7C42FC39DE9C1E4EE6A50173D4AD3EFAF9B83B97`, merged manifest enables only `.SpatialHostActivity` and disables `.MainActivity`/`.VRActivity`, `assets/spatial-panel/` packaged)
  - `.\gradlew.bat assembleHomeproof -I ..\tools\quest\short-cmake.gradle`: PASS (`app-homeproof.apk`, `200,475,672` bytes)
  - `.\gradlew.bat assembleDebug -I ..\tools\quest\short-cmake.gradle`: PASS (`app-debug.apk`, `181,347,947` bytes)
- Separate clean phone build check (in `../temp/i2-companion-phone-check`, `QUEST_BUILD` unset, deleted after check):
  - `npx expo prebuild --platform android --no-install`: PASS (`PHONE_HAS_SPATIAL=False`, `PHONE_HAS_HOMEPROOF=False`, `PHONE_HAS_VR_MAIN=False`)
  - `.\gradlew.bat assembleDebug -I ..\tools\quest\short-cmake.gradle`: PASS
- Repo / MDS checks:
  - `npx mds doctor --fast apps/i2-companion`: PASS (`95/100`, `0` errors, `1` warning)
  - `npx mds doctor --fast apps/i2-ide-prototype`: PASS (`65/100`, `0` errors, `7` warnings)
  - `git diff --check`: PASS

## Blockers and next action

- **Blocker**: Quest headset is in use by another task; on-device installation, launch, controller/keyboard input, `PanelDisplayBase.imm` Send-click behavior while input is focused, yaw-only facing / 90 deg & 180 deg walk-around / recenter, pause/resume, and headset screenshots are **UNVERIFIED**.
- **Next action**: When the Quest 3S is free, install `apps/i2-companion/android/app/build/outputs/apk/spatialhost/app-spatialhost.apk` (`com.mrdj.i2companion.spatial`), verify all Gate 4/5/7 items on headset, capture native Quest screenshots/logs to `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/generated/`, and test whether `PanelDisplayBase.imm` blocks Send clicks while `<input>` is focused.
