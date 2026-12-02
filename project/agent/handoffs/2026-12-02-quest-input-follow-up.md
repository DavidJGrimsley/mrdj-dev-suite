# Quest input follow-up — 2026-12-02

Branch: `feat/quest-depth-foundation`, based on HEAD `71d8da8f81a261cf12c0f2d7e7f6af38f584c796`. Preserve the existing uncommitted changes and untracked Gradle caches. Do not treat this branch as ready to close until the headset checks pass.

## Device observations

- Quest 3S `3487C10J3706TQ` is connected. The existing package is `com.mrdj.i2companion.spatial`; both old and current hand-tracking permissions were reported granted.
- The user reported an initial black space that required quitting and reopening the app. On the diagnostic build, the user could see hands and controllers but reported no pointing ray from either. Reaching the panel and touching the message field also did nothing. Hand tracking works in the Quest system menus.
- Device logs showed an active, focused XR session, hand and controller sources becoming active, the Interaction SDK initializing, and its panel being created. The diagnostic pointer observer recorded no pointer events during the reported interaction. These observations do not establish the root cause.

## Earlier candidate (failed)

APK `15a0b7d427155e6b23fc6a12c61b2790d227fb262d74d3e64f55e9349c6b0839` created the panel visible at its tracked pose. The user's headset result: no controller or hand rays, touching the panel does nothing, panel too far away, and black space on app entry until quit and reopen. Hand and controller models were visible. It is superseded by the section below.

## Current candidate: panel facing, distance, startup (hardware result pending)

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

### Remaining headset checks

1. Launch i2 while worn, **first entry without reopening**: panel visible, readable, not mirrored, about 0.75 m away.
2. Controller rays from both hands, then trigger on the message field and Recenter. Then hands: ray, pinch, and fingertip touch. Switch controllers to hands and back.
3. Keyboard: type several characters, Send, Enter. **Not fixed or verified by this change**; the earlier stuck-`H` cause is unknown. The already-present `overlay_keyboard` declaration was added to the manifest after that clip and is untested. SDK `PanelDisplayBase.dispatchEvent` drops panel pointer events while its InputMethodManager accepts text; if Send or Recenter stop working while the field is focused, that guard is the first suspect.
4. Recenter, walking around, pause/resume, state round-trip.
5. If it still fails, capture at once (the log buffer is only 256 KB): `adb logcat -s I2SpatialHost:I`. `pointer_event` absent with `panelSurface=0.7x0.52` points to facing or native hit testing; `panelSurface=missing` means no interaction surface was created. `placed_panel ... dot=1` only shows the intended geometry was applied; it does not prove which physical side is the front.

## Earlier checks (previous candidate; historical)

- Spatial host build and four native unit tests passed. Focused spatial host tests passed 7/7. The companion suite passed 35/35; typecheck, lint, and `mds doctor --fast` passed, with the existing SEO warning. The shared spatial panel build and its two browser tests passed. Quest Home Proof and Viro debug builds passed.
- Expo Doctor passed 20/21 checks and reported seven SDK 57 patch mismatches. Dependencies were not changed.
- Verify both rays, controller selection, tracked hands, hand pointing and pinch, and switching between input modes on the candidate. Capture the app's pointer logs and compare the installed APK hash before drawing conclusions. If the candidate fails, continue diagnosis rather than claiming a fix.
- Verify keyboard multi-character input and submission once panel selection works. Check the reported black startup, panel appearance, state round-trip, orientation and recentering, movement, and pause/resume. A separate phone build remains unverified in this session.
- Preserve the original package identity and phone/Viro paths. No commit, push, merge, or release was made during this follow-up.
