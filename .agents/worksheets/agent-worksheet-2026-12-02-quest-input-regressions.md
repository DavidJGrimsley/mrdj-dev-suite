# Quest input regressions

- Status: COMPLETE for the reported input regression — user accepted the installed keyboard/input fix; local MDS Wrap Up checks and independent contrarian review passed. Publication and remote-check status are tracked in PR #96, which remains open.
- Task source: user request in Codex chat, 2026-12-02. Preserve the now-visible controller rays and working keyboard opening; restore hand tracking/hand interaction and make keyboard text entry reliable. Do not introduce unrelated changes or rename the app. User requested one Ping-Pong Planning round and explicitly prohibited Astra. Earlier standing preference in this thread also excludes OpenAI models and prefers Gemini Hydrogen and Grok 4.7.
- Branch/base: `feat/quest-depth-foundation`, HEAD `71d8da8f81a261cf12c0f2d7e7f6af38f584c796`.
- Workspace: `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/mrdj-dev-suite-quest-depth-foundation`. Generated artifacts belong in `../generated/`; test-only apps in `../test-apps/` (no new app requested). Package/name stay `com.mrdj.i2companion.spatial` / i².
- Preserve pre-existing dirty changes at task start: `apps/i2-companion/tools/quest/spatialhost/SpatialHostActivity.kt`, `AndroidManifest.xml`, `tests/quest-spatial-host.test.ts`; pre-existing untracked native `.gradle/` cache directories remain untouched. Do not revert, stage, commit, or modify unrelated state.

## Final acceptance and wrap-up

- The user tested the final keyboard build and reported **“ok everything works”**, then requested the PR update, MDS Wrap Up and a Jam Session contrarian review. Earlier planning and initial diagnostics below are historical.
- The accepted installed APK is `1feddfdf93ea59704ad5cc2fb68144e58f95991d4fa9241012c7204b31aeddbe`. The reported input issue is accepted; exhaustive IME methods and unrelated variants are not implied.
- Independent reviewer: Claude Sonnet 5.5 high, read-only, session `b87cc0f8-6e0e-490d-82b1-72a5db2ff52f`. Full branch/keyboard review and the dependency recheck both returned PASS, without blocking findings. OpenAI Sol attempt `01a23993-dc43-7ea3-aabc-44c84f77b764` was blocked by its local execution service and did not review the source.
- MDS Doctor CI after aligning seven SDK 57 patch dependencies: 0 errors, 1 existing SEO warning, score 98; tests 35/35, lint/typecheck, Expo Doctor 21/21 and web build passed. Fast pre-commit Doctor also passed. Native rebuild and tests passed 5/5. A standalone React Doctor parser crash limits that separate tool's coverage; it is recorded in the handoff.
- The dependency-aligned APK `bb722e08299de6f43570ded55f352cb15eb9c50279cf5b9205145cbfa0e15622` was built but not installed. No application interaction code was changed during this patch alignment.
- The user explicitly approved leaving the three generated native `.gradle/` directories untracked. PR [#96](https://github.com/DavidJGrimsley/mrdj-dev-suite/pull/96) targets `i2-companion`; no merge or broader roadmap completion is authorized by this wrap-up. See `project/agent/handoffs/2026-12-02-quest-input-follow-up.md` for residual checks and the debug-sideload limitation.

## Verified evidence (initial diagnostic snapshot)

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
3. Keyboard: type several characters, Send, Enter. **Not fixed by this change; superseded by the keyboard fix section below.** The already-present `overlay_keyboard` declaration was added to the manifest after that clip and is untested. SDK `PanelDisplayBase.dispatchEvent` drops panel pointer events while its InputMethodManager accepts text; if Send or Recenter stop working while the field is focused, that guard is the first suspect.
4. Recenter, walking around, pause/resume, state round-trip.
5. If it still fails, capture at once (the log buffer is only 256 KB): `adb logcat -s I2SpatialHost:I`. `pointer_event` absent with `panelSurface=0.7x0.52` points to facing or native hit testing; `panelSurface=missing` means no interaction surface was created. `placed_panel ... dot=1` only shows the intended geometry was applied; it does not prove which physical side is the front.

## Keyboard fix, 2026-12-02 evening (Claude Opus 5.5; installed, adb-verified, worn check pending)

Base `ed61406`, uncommitted. Scope was keyboard input only. Supersedes the "stuck `H`, cause unknown" notes and the older APK/device-state notes above.

### Diagnosis (reproduced on the Quest 3S with build `4f4fe227...`)

The 16:02 recording shows `U` entered, then every letter, Backspace and Enter ignored while the caret kept blinking. Reproduced with adb taps on i²'s panel display and the keyboard window (empty field, keyboard closed first):

1. The field gets focus, WebView calls `restartInput`, the keyboard opens. This works.
2. The Quest shell starts `FocusPlaceholderActivity` on display 0. The panel window (virtual display) loses focus. WebView logs `onWindowFocusChanged: gainFocus [false]` then `reset`, setting its text type to 0.
3. The first key is inserted. WebView then logs `updateState: type [0->1]` and `restartInput`.
4. No further `StartInput` is recorded. In this device's framework code `hasInputMethodClientFocus` refuses a client whose display is not the focused one, after `InputMethodManager.startInputInner` has deactivated the old connection.
5. Every later key logs `setComposingText on inactive InputConnection`.

Steps 1-3 and 5 were logged. Step 4's absent `StartInput` was observed; the refusal reason comes from reading the device's bytecode. When no `reset` occurred, two keys in a row landed. React is not the cause: no event reached the page after the first key. The `PanelDisplayBase.dispatchEvent` guard was not involved in the reproduction; that it stays inert for real rays is inference.

### Change

- `SpatialHostActivity.kt`: the panel's WebView is now `PanelWebView`, using public `WebView` overrides only. While a text field has an input connection, a window focus loss is held back from WebView; it is delivered when editing ends or the WebView pauses. On pause the active field is blurred, because the first candidate (`f29df07d...`) could not type after a pause mid-edit and resume. Debug builds log `panel_window_focus gained= held=`.
- `quest-spatial-host.test.ts`: three source assertions. No reflection, input injection, manifest, panel web, Interaction SDK, controller, hand or placement change.

### Checks

- `:app:testSpatialhostUnitTest :app:assembleSpatialhost` with `short-cmake.gradle`: BUILD SUCCESSFUL; unit 5/5 on the final build. Companion `test:unit` 35/35, `typecheck` passed, `lint` 0 errors (10 warnings), `mds doctor --fast apps/i2-companion` 0 errors / 1 warning. Sources synced with the plugin's `installFiles`; `expo prebuild`, HomeProof, Viro/debug, phone builds and spatial panel browser tests not rerun.
- APK SHA-256 `1feddfdf93ea59704ad5cc2fb68144e58f95991d4fa9241012c7204b31aeddbe`, installed with `adb install -r` (2026-12-02 16:39:02, first install 2026-11-23 preserved); device hash equals local.
- Final APK on the headset, **adb taps, not worn controllers or hands**: three letters, Backspace, Space plus letter, Enter sends once (`Gj s`), Send sends (`Gj`), Home then return mid-edit keeps the draft and typing continues (`Gjfs`), Enter sends it, Recenter works while editing (`placed_panel trigger=recenter dot=1.0`). Letters go through WebView composition. No inactive-connection warning in the retained log (the 256 KB buffer rotates).
- First candidate only, same input code apart from the pause blur: startup logs (`scene_ready`, `placed_panel dot=1.0`, `panelSurface=0.7x0.52`, `panel_bridge_ready`), caret tap while editing, keyboard preview strip mirroring the text. Startup logs of the final APK had rotated out; only `vr_ready` was retained.
- Observed, unchanged: the keyboard's bottom-right key (taken to be close) sends one Enter and submits the draft.

### Device notes

- One launch at 16:32:10 displaced another app (`com.djleg.neorobots`) for under 30 s because the foreground check and launch were chained. i² was force-stopped, and the same neorobots process resumed. Later launches and taps were gated on Home or i² being in front.
- Two HOME intents were sent while i² was in front, for the pause test. Installing ended the running i² process, and its in-memory chat and draft `U` were lost. Logs were not cleared and proximity was not changed (`CLOSE` was already set on arrival).

### Remaining headset checks (worn)

1. Type several letters, Backspace, Space, Enter and Send with a controller ray, then with hand ray/pinch and direct touch; swap controllers and hands mid-edit.
2. Send and Recenter by ray while the field is focused (this is the `dispatchEvent` guard's path), voice input, suggestions and swipe typing.
3. First worn startup, panel facing and distance, walking around, system recenter: this change does not touch them, but they remain unconfirmed by this session.
4. If typing stops, capture at once: `adb logcat -v time | grep -E "I2SpatialHost|cr_Ime|inactive InputConnection"`.
