# Quest input regressions

- Status: ACTIVE.
- Task source: user request in Codex chat, 2026-12-02. Preserve the now-visible controller rays and working keyboard opening; restore hand tracking/hand interaction and make keyboard text entry reliable. Do not introduce unrelated changes or rename the app. User requested one Ping-Pong Planning round and explicitly prohibited Astra. Earlier standing preference in this thread also excludes OpenAI models and prefers Gemini Hydrogen and Grok 4.7.
- Branch/base: `feat/quest-depth-foundation`, HEAD `71d8da8f81a261cf12c0f2d7e7f6af38f584c796`.
- Workspace: `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/mrdj-dev-suite-quest-depth-foundation`. Generated artifacts belong in `../generated/`; test-only apps in `../test-apps/` (no new app requested). Package/name stay `com.mrdj.i2companion.spatial` / i².
- Preserve pre-existing dirty changes at task start: `apps/i2-companion/tools/quest/spatialhost/SpatialHostActivity.kt`, `AndroidManifest.xml`, `tests/quest-spatial-host.test.ts`; pre-existing untracked native `.gradle/` cache directories remain untouched. Do not revert, stage, commit, or modify unrelated state.

## Verified evidence

- Quest 3S `3487C10J3706TQ` is connected; both physical controllers report `CONNECTED_ACTIVE`. Spatial package is installed; current installed build's last update is 2026-12-02 10:25:10.
- Current activity sets `VRFeature(inputSystemType = VrInputSystemType.SIMPLE_CONTROLLER, handMicrogestureLocomotion = false)`, enables legacy `InputSystem`, and sets `AvatarSystem.setShowHands(true)`. The visible rays and keyboard opening were confirmed by the user; do not undo them without an equally working replacement.
- Current Meta docs verified via `metavr vr_docs_search` and fetched:
  - `https://developers.meta.com/vr/documentation/spatial-sdk/spatial-sdk-isdk-overview`: default Interaction SDK unifies hand/controller input, supports ray/pinch/direct panel touch; `SIMPLE_CONTROLLER` opts out to the legacy ray-only InputSystem, described as controller-centric.
  - `https://developers.meta.com/vr/documentation/spatial-sdk/spatial-sdk-inputs-controllers`: raw `Controller` data includes HAND and CONTROLLER types, and ButtonX/A are hand index pinches; this alone does not prove equivalent ISDK panel behavior.
  - `https://developers.meta.com/vr/documentation/spatial-sdk/spatial-sdk-ui-input`: SpatialTextField/SpatialSearchBar are documented spatial panel input components; this app currently uses a real web React composer in WebView.
- Prior durable device evidence in `.agents/worksheets/agent-worksheet-2026-11-23-quest-depth-foundation.md`: panel and native keyboard open on headset; controller clicks while the input holds focus were a documented risk because SDK `PanelDisplayBase.dispatchEvent` returns early when `imm.isAcceptingText()`. Private reflection was previously rejected pending headset proof. Distinguish this pointer-click risk from actual missing/partial keyboard text input; diagnose before changing.
- Current WebView implementation includes `dispatchKeyEvent` forwarding to WebView, `requestFocus()` on page finish, `onPause()` hides IME, and development touch/hover logs. Inspect actual React composer and native SDK path before proposing changes.
- Independent implementation baseline is dirty. The planning panel is read-only; executor must preserve the three listed source changes and validate against current diff.

## Plan and acceptance

1. Complete one PPP round using currently available non-OpenAI providers only: independent drafts, challenge a shared candidate, integrate supported corrections. Requested models: Gemini 4 Hydrogen and Grok 4.7; no Astra. If a requested provider cannot actually execute, record its precise status and stop for that seat rather than silently switching to OpenAI.
2. Inspect current code and authoritative SDK/API evidence. Make the smallest complete change that preserves controller rays, restores hand tracking/interaction, and fixes actual keyboard text delivery. No private SDK reflection or custom parallel pointer/input injection without concrete evidence and an on-device need.
3. Run relevant unit/native build checks, assemble and install the single `spatialhost` APK on the connected Quest, then verify on headset as far as the device allows. Do not claim the fix until actual input behavior is observed.
4. Preserve branch, package id, app label, other build variants, and user changes. Do not stage or commit.

## User clarification and clip evidence

- Latest user direction: this is a new app and must use Meta's current supported input SDK, not legacy `InputSystem`/`SIMPLE_CONTROLLER`; the attached Quest capture is the evidence for the keyboard problem.
- Clip reviewed locally (11.08 s): the system keyboard opens, the visible ray/hover dot lands on several keyboard keys, but the field remains `H` across those frames. A previous `aYo, what's up MP` message is already present. This points to key activation/text delivery even though keyboard visibility and ray visuals work. The recording was not shared with external planning agents.
- Updated PPP challenge must use only the current Interaction SDK/default `VRFeature` route and identify how to retain standard controller aiming through supported current APIs. Do not propose re-enabling the legacy InputSystem. Meta's current overview recommends Interaction SDK for most apps; it also labels this feature experimental, while InputSystem's v0.15.0 API page marks it deprecated. Be precise about that maturity distinction.

## Investigation update

- Current SDK choice is a likely cause of the missing hand interactions: Meta describes `SIMPLE_CONTROLLER` as opting out of Interaction SDK, which is the default unified hand/controller system. Retaining visible standard controller rays while restoring full hand input is the core architecture decision for PPP.
- Current keyboard renderer opens the Horizon OS keyboard from a controlled React `<input>` inside Android WebView, then updates `draft` in React `onChange`; `chat.submit` is a separate WebMessage bridge. Meta's Spatial SDK keyboard guidance specifically documents Compose `SpatialTextField`/`SpatialSearchBar`, while general Android Apps guidance says to use the standard Android input framework. The docs fetched so far do not directly establish supported WebView IME behavior, so do not treat either React state or WebView as proven fault.
- The old worksheet's `PanelDisplayBase.dispatchEvent` early-return is a ray-click/focus limitation, distinct from text composition delivery. Do not add private reflection on that basis alone.
- No APK screenshot was taken during this investigation; no UI screenshot is useful until the app is confirmed foreground and tracked.

## Jam Session log

## Claude Opus 5.5 direct fix, 2026-12-02 (installed; hardware verification pending)

The user's later instruction made Opus 5.5 the sole writer; the earlier provider and planning notes above are historical.

### Findings

- **Root-cause candidate, evidence from the SDK itself.** Decompiled Spatial SDK 0.15.0 `GrabbableSystem.getFacing` returns -1 for every `PanelSceneObject`, so the SDK aims a panel's local +Z *away* from the head; Meta's spawn doc example (identity rotation at z=+5) is consistent with that. This app aimed +Z *at* the viewer, which by that convention shows the panel's back. A Mesh panel is a box (`SceneMesh.box`), so the back can look normal, and the legacy InputSystem could still hit it.
- **Inference, not proven:** the Interaction SDK panel surface is one-sided, so ray and touch from the back produce no events and therefore no laser (the SDK draws a laser only from pointer events). Native code was not disassembled to confirm it. `quest/homeproof` uses the opposite facing with a compositor Layer panel and a comment saying +Z is the visible side, which conflicts; it was not changed.
- **Older than the latest candidate:** the user's 2026-12-01 19:05 capture shows tracked hands and no ray. Its exact build is not identified; it postdates `c5e41f4` (2026-12-01 12:38), which used the default Interaction SDK. The 2026-12-02 12:08 capture shows a ray and the field staying at `H` during key presses; the worksheet attributes the ray to SIMPLE_CONTROLLER.
- **Not supported as causes by reading the SDK:** the locomotion gate (`Disabled` does not block `IsdkSystem`), system order, and a Mesh panel lacking a shape config.

### Changes

- `apps/i2-companion/tools/quest/spatialhost/SpatialHostActivity.kt`: panel front is local -Z (`PANEL_FRONT_AXIS`, `panelRotationFacing`) for startup, recenter and yaw follow. Panel is created visible in `onSceneReady` at a default pose, then moved by the first tracked pose (replaces the failed "create at tracked pose" candidate, which showed nothing while tracking was missing). After VR-ready or a non-user system recenter it is re-placed only if over 1.5 m away or over 60 degrees off heading. Debug logs add `panelSurface=` (Interaction SDK panel size or `missing`) and `panel_text_event` (event name, inputType, value length; never text).
- `SpatialHostLogic.kt` / `SpatialHostLogicTest.kt` (same folder): distance 1.40 m to 0.75 m; `isOutOfView` plus a test. 0.75 m is a chosen compromise: near arm's reach, while the SDK hides the hand laser within about 0.2 m of the panel.
- `apps/i2-companion/tests/quest-spatial-host.test.ts`: assertions follow the new facing. Interaction SDK route, manifest and package identity unchanged by this pass; no SIMPLE_CONTROLLER/InputSystem, no reflection.

### Checks

- `gradlew.bat :app:testSpatialhostUnitTest :app:assembleSpatialhost -I ../tools/quest/short-cmake.gradle`: BUILD SUCCESSFUL, unit tests 5/5. (A first attempt without the init script failed in two CMake tasks, `build.ninja still dirty`.)
- Companion `test:unit` 35/35, `typecheck` passed, `lint` 0 errors (10 warnings), `mds doctor --fast` 0 errors / 1 warning, `build:spatial` passed. Android sources were synced with the plugin's `installFiles`; a full `expo prebuild` was not rerun. HomeProof, Viro/debug and phone builds, and the spatial panel browser tests, were not rerun.
- Installed with `adb install -r` (2026-12-02 15:31:14, first install 2026-11-23 preserved). Device APK hash equals local.
- APK: `apps/i2-companion/android/app/build/outputs/apk/spatialhost/app-spatialhost.apk`, 198,459,407 B, SHA-256 `4f4fe22717b367d728104a9152be7e15e835a13ecbc1cd1f50559c8f5484c7c9`, package `com.mrdj.i2companion.spatial`.

### Device state

- **The new build has not been run.** Earlier, with the previous build, a temporary virtual-proximity broadcast was used to wake the off-head headset and the app was force-stopped (ending the running instance) and relaunched. The relaunch stalled while Horizon's sensor lock screen was up, which was not bypassed. Proximity was restored (`Virtual proximity state: DISABLED`) and the headset is asleep. `logcat -c` was run during that attempt; the previous build's app logs had already rotated out. Two of the app's own recordings were copied to temp for review and the copies deleted.

### Remaining

1. Launch i2 while worn, **first entry without reopening**: panel visible, readable, not mirrored, about 0.75 m away.
2. Controller rays from both hands, then trigger on the message field and Recenter. Then hands: ray, pinch, and fingertip touch. Switch controllers to hands and back.
3. Keyboard: type several characters, Send, Enter. **Not fixed or verified by this change**; the earlier stuck-`H` cause is unknown. The already-present `overlay_keyboard` declaration was added to the manifest after that clip and is untested. SDK `PanelDisplayBase.dispatchEvent` drops panel pointer events while its InputMethodManager accepts text; if Send or Recenter stop working while the field is focused, that guard is the first suspect.
4. Recenter, walking around, pause/resume, state round-trip.
5. If it still fails, capture at once (the log buffer is only 256 KB): `adb logcat -s I2SpatialHost:I`. `pointer_event` absent with `panelSurface=0.7x0.52` points to facing or native hit testing; `panelSurface=missing` means no interaction surface was created. `placed_panel ... dot=1` only shows the intended geometry was applied; it does not prove which physical side is the front.
