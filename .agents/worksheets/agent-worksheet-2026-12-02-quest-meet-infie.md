# Quest Meet Infie — Agent Worksheet

## Wrap Up (2026-12-09)

- Status: **ACTIVE**. User invoked MDS Wrap Up after testing. Merge into `i2-companion` requires explicit user instruction; recorded worn-headset acceptance remains incomplete. This section records the wrap-up owner, separate from the historical implementation sessions below.
- Accountable execution owner: OpenAI/Codex, direct execution with no delegated implementation or additional provider sessions. Original coordinator remains read-only. Read the exact installed `mr-djs-dev-suite/0.1.25/skills/workflow-wrap-up/SKILL.md`, root/nested instructions, Session 12, and the branch handoff. Available PATH CLI is `mds` 0.3.0; `gh` is available. No required guided MCP capability is missing for this CLI workflow.
- Verified source `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/mrdj-dev-suite-quest-meet-infie`, sibling `project/mds.workspace.json`, generated destination `../generated/` and test-app destination `../test-apps/`. Evidence is `../generated/quest-meet-infie/wrap-up-2026-12-09/`; no test app was created.
- Rechecked clean starting HEAD `0d2d421eda9b6b7b7a0c40a4b4550c1067f842d6`, branch `feat/quest-meet-infie`, source origin `DavidJGrimsley/mrdj-dev-suite`, and matching remote head. Draft PR #97 targets `i2-companion` at `c7c0db54f1e3928543ed24c829bd848cf31e57ae`. Baseline Doctor and Packages checks both succeeded; no review submissions, inline threads, or conversation comments were present. Check annotations concern deprecated Node 20 Actions runners, not failed jobs.
- Mapping remains **Unmapped**. Source and control `project/todo.md` are preserved byte-for-byte; no broader checkbox or PR link was added. No `project/release-policy.json` exists at the source, companion, or control project. The user's integration sequence overrides the companion's generic test-to-main flow. The skill's default "Auto-merge to `test`: enabled." does not authorize merging this base; no retarget, new PR, ready transition, merge, or app publication is authorized by that default.
- Scoped wrap-up fixes: replace the prototype's committed `allowBuilds` placeholders with explicit `true` values for its existing `@tailwindcss/oxide` and `esbuild` build dependencies; move the spatial panel's receipt flag from render to the validated host snapshot handler. Timer cleanup already exists for all three Home choreography timers; its advisory was checked rather than suppressed. The native bridge callback is bound to the trusted host object, with the Android origin restriction unchanged.
- Initial Doctor CI: root **59/100, 0 errors / 2 warnings**; companion **98/100, 0 errors / 1 warning**. Prototype initially **12/100, 2 errors / 8 warnings** because pnpm rejected unreviewed build placeholders; after that fix, build passed but the full desktop browser suite exceeded the 120-second script limit (**26/100, 1 error / 8 warnings**). Its surviving tutorial test worker was stopped after the timed-out run. A third run uses the supported `--timeout-ms 600000` option. Test artifact paths already resolve into the sibling workspace; an unnecessary temporary source `generated` junction was created during diagnosis and removed with a guarded link-only unlink, preserving the sibling evidence. Shell removal had been rejected by automatic review; the safer non-traversing unlink succeeded.
- Cycle 3 completed without timeout but exposed two failing desktop source-contract tests in `scripts/__tests__/review-followup.test.mjs`. Verified identical Git blob IDs for that test, `revealLedger.ts`, and `OnboardingStage.tsx` at both the integration base and starting HEAD: these failures predate this branch. Updated three obsolete copy assertions to the exact existing canonical `tutorial-script.md`/ledger wording and matched the scroller's JSX opening tag instead of the earlier JavaScript selector string. No desktop product copy or layout changed. The two tests now pass; cycle 4 reruns the full prototype CI with the same 600-second limit and TAP reporting only to retain an exact suite summary.
- Final prototype cycle 4: **41/100, 0 errors / 8 warnings**, full test script and production build passed. Focused spatial contracts/browser suite reran **5/5 with no failures or skips** against the rebuilt bundle. Final root CI also passed again, **59/100, 0 errors / 2 warnings**. Final fast gates: root **95/100, 0 errors / 1 warning**, companion **95/100, 0 errors / 1 warning**, prototype **65/100, 0 errors / 7 warnings**. Inclusion review found exactly the four intended worksheet/config/test/panel files, no untracked source files and no intentional omissions. Both todo hashes still match the baseline. GitHub validation for the wrap-up commit is recorded in the external final delivery rather than claimed in advance here.
- Final root CI after the receipt fix: **59/100, 0 errors / 2 warnings**, including lint, typecheck, tests and build. React Doctor is advisory under MDS: root aggregate findings decreased from 51 to 50 errors; unrelated warnings remain. Companion unit tests reran **38/38**, no failures/skips. Spatial bundle rebuilt successfully. Precommit fast gates: root **95/100, 0 errors / 1 warning**; companion **95/100, 0 errors / 1 warning**.
- User testing is acknowledged as the trigger for wrap-up. The previously confirmed flat bar/input feedback does not establish acceptance of Session 12's rendered mist, active frame timing, comfort, controller ray, or direct hand poke. Session 12's actual resume/sort result remains valid for its recorded installed APK. No new headset capture, installation, phone APK, or native build was performed in this wrap-up; the changed panel bundle is not claimed to be installed.
- Final gate results, intended git inclusion, commit/push, latest-head CI/review poll and policy-limited outcome are recorded in the evidence directory's `delivery.json` and `report.md`.

## Session 11 startup (2026-12-08): shorter entrance and velocity-driven mist

- Current status: implementation validated; 38 companion / 39 JVM / 5 spatial browser tests pass. Entrance 14.460706 active seconds. Flat bar unchanged. Quest disconnected at both install checkpoints; APK ready, not installed. Exact commit and final draft PR state are recorded in ../generated/quest-meet-infie/s11/delivery.json.

- Sole accountable implementation owner: OpenAI `gpt-6.1-sol`, `xhigh`, native Codex session `01a25876-3be0-7fc2-8ced-43ca7932e204` (verified own session metadata/turn_context). Parent read-only; no other writer. Starting clean HEAD `f96e9a811fb8820d777c3d7272460c2c06b35889`.
- Current explicit user authority supersedes historical provider restrictions below: ONLY OpenAI and Anthropic Claude for this task's planning/execution; no Google/Grok/other providers or failover. Task-scoped source/assets only; secrets, credentials, env-file contents and unrelated private data excluded.
- Re-verified source root and sibling `../project/mds.workspace.json`, schemaVersion 1, `mrdj-dev-suite-` prefix. Generated destination `../generated/` (resolved `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/generated/`), planning evidence `../generated/quest-meet-infie/s11/`, test-app destination `../test-apps/` (resolved `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/test-apps/`). No new test app planned.
- Read required council/summon/orchestration, Quest verify-first/Spatial SDK, Expo overview/animation skills, root/nested instructions, Quest workflow/reference and full prior worksheet. Read exact Expo 56 docs required by nested AGENTS and installed Expo 57 docs. Initial doctors: companion 95/100, 0 errors/1 warning; prototype 65/100, 0 errors/7 warnings.
- Owner verified actual supplied GLBs (inspection JSON in s11), original prototype mist artwork, exact official SceneObject 0.15.0 docs and installed jar signatures. `infie-mist.glb` has no skins, animated root/Tail_Control, five child wisp meshes with only morph animation. Per-instance rotation-only node updates exist in installed SDK; no asset edit chosen yet. Original asset hash `a1448ea483302fc32a9a58f6d6a8863b05483d5c103bb5c67556b79d9f8273b4`.
- Fresh `jamsession status`: codex and claude authenticated/ready; unrelated providers were not launched. `jamsession list codex` unsupported on Windows (native control requires Unix sockets), not evidence of a failed fresh CLI launch. Read-only planning seats follow, exact outputs/session IDs to be recorded.

### Session 11 Council ×1 completed

| Seat | Actual provider/model/effort/access | Session ID | Rounds |
|---|---|---|---|
| OpenAI | Codex `gpt-6.2-astra`, `xhigh`, enforced `read` | `01a2587a-7214-7d60-be69-f1d8025514d5` | Independent R0, resumed R1 challenge, resumed final integration |
| Anthropic | Claude `claude-opus-5-5`, `high`, mechanically read-only plan mode | `c5c82412-dd7d-432b-93ee-d255888c6949` | Independent R0, resumed R1 challenge |

- Common brief: `../generated/quest-meet-infie/s11/ppp-brief.md`. R0/R1 outputs, candidate, owner adjudication and final synthesis retained there. No provider failover or implementation delegation. No seat source writes; Git still listed only the owner's worksheet edit when council ended.
- OpenAI's fresh session could not use its Windows local tool runtime and could not obtain browser-reader approval. It then completed R0/R1/integration from owner-verified inline evidence in the **same read-only session**, with no tools or broader permissions. Claude read scoped source/assets directly. That evidence-access asymmetry is explicit; no invented direct inspection by OpenAI.
- Planning log appended manually because prior worksheet documents Windows `--worksheet`/recall `fcntl` failures. Exact direct commands, prompts, stdout/stderr and session IDs are retained in generated artifacts and the native owner tool record. Claude's unrelated permissions.allow/trust warning did not prevent read-only completion; trust/settings were not modified.
- Adjudicated: continuous 11m/1.5-loop/2m-radius spiral at 2.1m/s far/1.05near; owner port predicts 14.4507s including settle, Kotlin decides. Preserve existing comfort assertions. No runtime normalizer/init crash. Keep FaceUser/panel ordering, add post-animation mist system using prior synchronized host pose/scale and actual parent matrix. Five original wisp child rotations only, bounded40deg, signed axial modulation, world lag, explicit lifecycle rebasing/rest identity; no material/asset mutation. Worn native visibility/frame acceptance remains pending.
- Geometry inspection: exact GLB base/morph vertices and Idle TRS at sampled phases; maximum Idle attachment speed 0.01207m/s plus host bob max0.00628m/s, below proposed0.04m/s deadband. Nearest-vertex distance is small even at rest (0.00126 model units), so it cannot certify collision clearance; wisps intentionally overlap near attachment. Retain conservative40deg bound and require worn visual review. Actual GLB renders and raw geometry metrics are saved in s11.
- Before implementation phase: doctors rerun to logs, companion95/0 errors/1 warning, prototype65/0 errors/7 warnings. `git diff --check` clean. No app code changed before completed council.

- Previous status: SESSION 10 (2026-12-08, Anthropic Claude Opus 5.5 owner): The user confirmed the Session 9 flat bar and inputs work. They asked why the bar can't be curved and wanted a longer, more dramatic tutorial entrance. (1) The bar **stays flat**. The Session 8 curved bar most likely took no presses because its ISDK touch surface did not sit where its curve was drawn. That is not proven, and a curved bar is not impossible; it needs a headset-verified calibration build first (see Session 10). (2) The tutorial entrance is now one continuous ~17.1 s arc-length corkscrew. It starts 13 m away at 30% size, makes 2 m wide corkscrew loops that unwind as she closes in, and flows into a single ≥360° leftward turn around the player with no phase seam. JUnit 31/31, unit 36/36, spatial browser 5/5, expo-doctor 21/21, builds, APK `67D91949…`, mds doctor 0 errors. Upgrade-installed on the asleep, unworn Quest 3S, hash verified, prefs byte-identical. **The worn feel of the entrance is pending the user.** Previous: SESSION 9 (2026-12-08, Anthropic Claude Opus 5.5 owner after Gemini quota stop): Fixed the inert Home control bar. The Session 8 curved cylinder controls panel (custom mesh + `IsdkCurvedPanel` + collision priority 1) delivered no WebView input (the original claim that it "received ISDK hits" was wrong; see the Session 10 correction). It is replaced by a flat, centered, low, 24°-tilted quad on the device-proven messages-panel input path. The slight curve is dropped as a temporary fallback and is NOT verified. `hideSoftKeyboard` now really blurs the focused DOM field, and debug `controls_pointer`/`panel_click` diagnostics were added. The targeting copy is exactly "Point at the glowing button and select it. When using hand tracking, a tap will also work." New physical ray/hand browser test, native bridge contract, and JVM Home-command tests were added, with negative controls. Results: unit 36/36, JUnit 28/28, spatial browser 5/5, expo-doctor 21/21, builds, APK `85BE425E…`, mds doctor 0 errors. Upgrade-installed on the asleep, unworn Quest 3S with the hash verified and prefs byte-identical. **Worn ray/poke verification is pending the user.** Previous: SESSION 8 (2026-12-08, Google Gemini 4 Neon owner + Cross-Family PPP with Anthropic Claude Opus 5.5 and Google Gemini 4 Hydrogen): Fixed both user-reported regressions from `99fd413` with binary-level proof and native Spatial SDK 0.15.0 verification. (1) **Restored Infie's soft translucent GLB appearance** without modifying `infie-mist.glb`: proved via ARM64 disassembly that `SceneMaterial.setAlbedoColor()` overwrote `albedoSampler` (`Infie_MistOpacity.png`) with a 1×1 solid sRGB texture and squared/darkened diffuse albedo; removed every `setAlbedoColor()` call, moved fade to shader UBO constants (`albedoFactor`, `emissiveFactor` using raw glTF values without unsupported `KHR_materials_emissive_strength`, and `alphaParams`/`minAlphaAlphaCutoff` for opaque parts only, leaving `GLB_Tail`'s blend/depth/sort/render order untouched), enforced zero-touch native GLB steady state + scale-ramp fallback if runtime uniforms are missing, and clamped panel render order to `-1` (inside SDK `-3..+3`). (2) **Built an independent centered, low-FOV, subtly curved, tap-friendly control bar (`R.id.spatial_host_controls`, `?surface=controls&blend=premultiplied`)** detached from chat (`messages` resized to `0.58 × 0.46 m` with zero embedded footer): uses native `CylinderShapeOptions` (`0.56 × 0.094 m`, `R = 0.80 m`, `40.1°` concave arc, `4.85 cm` sagitta, `24°` upward tilt at `0.50 m` reach / `0.30 m` below eye, `1000 dp/m` where `1 px = 1 mm`, custom `SceneMesh.cylinderSurface(..., null)` omitting the SDK's hardcoded `0.8f` white backplate while preserving `PanelShapeType.CYLINDER` and native ISDK `IsdkCurvedPanel` + `PokeInteractable` + `PokeLimitedHand`), `>= 58 mm` tap targets, fixed to `stageAnchor` (no finger-drift yaw-follow), shared thread-safe `ContinueButtonGate` + `onboarding.continue` / `onboarding.revealed` / `state.reveal` cross-surface sync, and `IsdkSystem.registerInteractableObserver(controls)` Select-only IME dismissal preserving typed/dictated drafts. All unit (35/35), Kotlin JVM (26/26), dual-surface Playwright (4/4), lint, expo-doctor (21/21), desktop/web builds, `assembleSpatialhost`, `compileHomeproofKotlin`, and `mds doctor --fast` (0 errors) passed. **Safely upgrade-installed (`adb install -r`) onto connected Quest 3S (`3487C10J3706TQ`, asleep/off-head, zero other apps interrupted, SharedPreferences 100% preserved). Worn-headset visual, curved-surface UV, and direct hand-poke verification remain pending wearing the headset.** Previous: SESSION 7 (2026-12-08, Google Gemini 4 Neon owner takeover after Claude Opus 5.5 5-hour usage limit): Implemented all 12 requested Quest Meet Infie improvements (cursor render-order fix over bubbles/buttons, accessible hover/focus Reduce Motion tooltip + Sign-In toggle, explicit `replay` boolean hiding Exit tutorial in normal flow, inserted `"teach"` copy, exact session-only copy, 3-message rolling history with smooth dissolve and zero clipping, Chat step without Back + persistent composer, unified single floating bottom control panel removing counter/on-screen Recenter/Home label, removed windows step, C¹ far-away swirl + shorter magical 360° orbit + GLB fade material-name fix, honest OS-dictation mic handling + composition-safe Send, seamless tutorial→Home transition with `"And now we're Home"` → `i2` logo + Continue→Send morph → `"Ask me anything, or open a project to get started."`). Previous: SESSION 6 (2026-12-07): EVERY sign-in runs the tutorial. Previous: SESSION 5 (2026-12-07). Previous: SESSION 3 (2026-12-04). Previous: SESSION 2 (2026-12-03); draft PR [#97](https://github.com/DavidJGrimsley/mrdj-dev-suite/pull/97) to `i2-companion`.
- Task source: `project/agent/handoffs/2026-12-02-quest-meet-infie.md` (Branch 2 — `feat/quest-meet-infie`) and `C:/Users/DJLeg/Downloads/iSquared_VR_Depths_Branch_Prompts.md`. Unmapped on control roadmap (`project/todo.md`).
- Starting Git commit: `dbbc5cb3` (`chore: prepare Quest Meet Infie handoff`) above base `c7c0db54` (`Add i² Quest Depth foundation and keyboard input fixes (#96)`).
- Accountable owner (history):
  - Google Gemini 4 Neon (XHigh), owner session `ceda9fda-2e79-4793-8a58-39b9d1166098`: verified the context, ran the Round 0 seats, then stopped when its host telemetry PreToolUse hook failed with 0xc0000142. Safeguards were not bypassed.
  - **Session 2–6 owner (2026-12-03 to 2026-12-07):** Anthropic Claude Opus 5.5 (`claude-opus-5-5`, Claude Code), sole writer in `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/mrdj-dev-suite-quest-meet-infie`.
  - **Current owner (Session 7–8, 2026-12-08):** Google Antigravity Gemini 4 Neon XHigh (`agy` / `gemini-4-neon-xhigh`), sole writer in `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/mrdj-dev-suite-quest-meet-infie`. Session 8 ran genuine cross-family PPP with **Anthropic Claude Opus 5.5** (`claude-opus-5-5`) and **Google Antigravity Gemini 4 Hydrogen XHigh** (`gemini-4-hydrogen-xhigh`). Only Anthropic Claude and Google Antigravity Gemini models were authorized (zero OpenAI, Grok, or other unapproved models; zero automatic failover).
- Artifact destinations:
  - Source changes: `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/mrdj-dev-suite-quest-meet-infie`
  - Generated non-app artifacts: `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/generated/quest-meet-infie/`
  - Generated test apps (if any): `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/test-apps/`
- Explicit model constraints:
  - **ALL OpenAI models FORBIDDEN** for both planning and execution (no `codex`, `gpt-*`, `astra`, `sol`, `terra`, `luna`; no automatic failover routes that could select OpenAI).
  - Non-OpenAI model families authorized for JamSession PPP & bounded supporting work: Anthropic/Claude (`claude`), Google/Gemini (`agy`), xAI/Grok (`grok`). Exclude secrets, credentials, env-file contents, and unrelated private data.
  - Prefer efficient models with escalation when stuck.

## Verified initial findings

- Workspace manifest verified at `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/project/mds.workspace.json`.
- Git worktree clean on `feat/quest-meet-infie` at `dbbc5cb3`.
- Connected hardware observed (read-only): Quest 3S (`3487C10J3706TQ`, `panther`, Android 14 / SDK 34) via `npx -y metavr device list` / `device info`. `metavr docs search` hit local TLS inspection (`CN=antigravity CA`); verified Spatial SDK `0.15.0` APIs directly against local skill references (`hz-spatial-sdk/references/*.md`) and cached `meta-spatial-sdk-toolkit-0.15.0-api.jar` (`Animated`, `PlaybackState`, `PlaybackType`, `Mesh`, `MeshCollision`, `Scale`, `Visible`).
- `infie-mist.glb` (1,341,364 B) inspected: animation track 0 = `"Idle"`; 11 meshes, 16 nodes; `Core_Control` at `Y=+1.10` with `EyeControl_L`/`EyeControl_R` at `Z=+0.23`; `Tail_Control` at `Y=+0.72` down to `-1.73`; X width `4.356` units (`MIST_SCALE = 0.0551` yields ~24 cm width).
- Existing `SpatialHostActivity.kt` (Branch 1, user-accepted on Quest 3S) uses `PanelRenderMode.Mesh()`, `PANEL_FRONT_AXIS = Vector3(0, 0, -1)` (`panelRotationFacing`), `IsdkSystem` + `IsdkDefaultCursorSystem`, `AvatarSystem` (controllers + hands), `PanelWebView` focus-loss guard for Quest OS keyboard, `WebViewAssetLoader` locked to `/assets/spatial-panel/`, and `WebViewCompat.addWebMessageListener("i2Host")`.
- Worktree currently needs `npm ci` in `apps/i2-ide-prototype` and `apps/i2-companion`, plus `QUEST_BUILD=1 npx expo prebuild --platform android --no-install`.

## Ping-Pong Planning (PPP) log

Council ×1 is complete: Round 0 had three independent seats and Round 1 had two challenge seats. The owner integrated the results. No OpenAI model was used. Artifacts are in `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/generated/quest-meet-infie/`.

| Seat | Provider / model / effort | Session ID | Round 0 | Round 1 |
|---|---|---|---|---|
| 1 | Anthropic Claude Opus 5.5 (owner) | this Claude Code session | Evidence checks and candidate: `ppp-r0-seat1-claude-challenge-and-candidate.md` | Integration: `ppp-final-synthesis.md` |
| 2 | Google `agy` Gemini 4 Neon xhigh (edit transport, no-writes instruction) | `615fb5f9-9f92-41c1-a90d-4e4fc41a6bb3` | `ppp-r0-seat2-gemini-neon.md` (prior owner) | Challenge: `../temp/qmi-r1-gemini.txt` |
| 3 | xAI Grok `grok-4.7` high (read via no-edits instruction) | `ea103694-cc00-4edb-a8ca-a2029df69fed` | Prior owner's step-142 log | Challenge: `../temp/qmi-r1-grok.txt` |

- **Read-only check.** Before Round 1 the tree was `abe414ba` and the worksheet SHA-256 was `7ecfa30d…`. After Round 1, `git status` listed only files the owner had edited plus this untracked worksheet, and the worksheet hash was unchanged.
- **Settled by inspection.** These points were checked directly, not decided by vote.
  - `PlaybackState.PAUSED` exists, per `javap` on the 0.15.0 toolkit jar.
  - `infie-mist.glb` bounds at scale 0.0551 are 24.4 × 21.6 × 8.7 cm, with Y from −0.095 to +0.121 m. Its eyes sit at glTF +Z.
  - Infie faces with `fromDirection(+toViewer)`. This is the opposite of the panel and matches Home Proof.
  - Desktop has no first-run Skip; Exit appears only on replays.
- **Corrections accepted from Round 1.**
  - Scale is 0.038. The perch is panel-local (−0.20, +0.36, 0.04 toward the viewer), with a ±6 mm bob.
  - Progress belongs to the host: `next`/`back`/`target` commands and host-held gates.
  - The facing gate is set only by a successful recenter placement while on that step.
  - The chat step does not block Continue.
  - Skipping and later finishing still awards level 1.
  - Intro copy is B07. The final step uses B21 without "Speaking of…".
  - The panel follows the host's reduced-motion flag.
  - Gradle fails fast if the GLB is missing.
- **Disagreements kept.**
  - Protocol stays at version 1, rejecting Gemini's v2 proposal.
  - The perch uses Y 0.36 with the smaller scale, not Grok's 0.45.
  - `prefs.reducedMotion` has no `system` value.

## Implementation & verification

### What changed
- `apps/i2-companion/tools/quest/spatialhost/SpatialHostLogic.kt`
  - Adds the Meet Infie protocol: `onboarding.next`, `onboarding.back`, `onboarding.target`, `onboarding.complete`, `onboarding.skip`, `onboarding.replay`, and `prefs.reducedMotion`. All use exact key sets.
  - Adds `MeetInfieSteps` (ordered, with gates), `PersistedOnboarding`, `MeetInfieState` (desktop `finishTutorial` semantics) and `InfiePlacementCalculator`.
  - The snapshot gains an `experience` object beside the unchanged `context: {depth: "home"}`. The chat cap is computed against the largest possible experience object.
- `apps/i2-companion/tools/quest/spatialhost/SpatialHostActivity.kt`
  - Adds a separate Infie entity: `Mesh(infie/infie-mist.glb, MeshCollision.NoCollision)`, `Scale(0.038)`, and `Animated(track 0, LOOP, PLAYING or PAUSED)`. It has no parent, collider or grab component.
  - Her pose follows the panel every tick, and she faces the viewer.
  - State persists in `SharedPreferences` `i2_spatial_host` (schema 1).
  - Reduced motion is an override, otherwise taken from `ANIMATOR_DURATION_SCALE`.
  - The keyboard is dismissed on lesson transitions. Chat is accepted only on the chat step or in Home.
- `apps/i2-companion/tools/quest/with-quest-spatial-host.cjs`: `syncSpatialHostAssets` copies `infie-mist.glb` to `spatialhost/infie/`, outside the WebView-served `spatial-panel/`.
- `apps/i2-ide-prototype/src/spatial/contracts.ts`: the matching TypeScript contract. `Depth` is unchanged.
- `apps/i2-ide-prototype/src/spatial/meetInfie.ts` (new): the step registry and copy.
- `apps/i2-ide-prototype/src/spatial/panel.tsx` and `panel.css`:
  - Lesson UI with Back, Skip tutorial (Exit tutorial on replay), Continue and Enter Home.
  - Progress bar, speech bubbles and a glowing target.
  - The header highlights Recenter on the facing step.
  - `Lvl. N` pill, a Reduce motion toggle and a Replay Meet Infie entry in Home.
  - The page blurs the active field on every step or mode change.
- Tests:
  - `SpatialHostLogicTest.kt`: 8 new JVM tests. The tiny-cap case now measures the envelope instead of assuming 120 characters.
  - `tests/quest-spatial-host.test.ts`: contract allowlist, GLB sync isolation, and native guards.
  - `scripts/__tests__/spatial-panel.test.mjs`: a stateful mock host and a full lesson-flow browser test.

### Commands and results (2026-12-03)
- **Baselines before any change:** companion `typecheck` passed; `test:unit` 35/35; `lint` 0 errors / 10 warnings; spatial panel tests 2/2.
- **After the change, companion:**
  - `npm run typecheck`: pass.
  - `npm run test:unit`: 35/35.
  - `npm run lint`: 0 errors / 10 existing warnings. Prettier fixed the test file's formatting.
  - `npm run expo-doctor`: 21/21.
- **After the change, prototype:**
  - `npm run build:spatial`: pass.
  - `node --test scripts/__tests__/spatial-panel.test.mjs`: 3/3.
  - `tsc` reports 313 errors in the prototype, none in `src/spatial`.
  - Full `npm test`: 104 pass / 13 fail. All failures predate this change. 11 browser tests need `pnpm build:hosted`, which was not run because the disk was full. 2 source-contract tests read only desktop files this branch did not touch.
- **Android, Quest tree:** `QUEST_BUILD=1 npx expo prebuild --platform android --no-install` passed.
- **Spatialhost build and native tests:** `gradlew :app:testSpatialhostUnitTest :app:assembleSpatialhost -I ../tools/quest/short-cmake.gradle` reported BUILD SUCCESSFUL with 13/13 JVM tests.
  - Two earlier attempts failed and were fixed. The first used `JSONObject.keySet` (not in `android.jar`). The second hit the old 120-character tiny-cap test.
  - APK `app-spatialhost.apk`: 196,919,500 B, SHA-256 `ae11cb6d0d9ccf3c98ccce96ea584fb7843b9ad086591a550daa4238167bd1c5`.
  - It contains `assets/infie/infie-mist.glb` and the current panel bundle (`index-t-fnTUdZ.js`), and no Home Proof assets.
- **Legacy builds:**
  - `:app:assembleHomeproof`: BUILD SUCCESSFUL. That APK contains `assets/homeproof/index.html` and its own `infie-mist.glb`, with no `spatial-panel/`.
  - `:app:assembleDebug` (Viro): the first attempt failed with "not enough space on the disk". After the Home Proof variant's generated intermediates were removed, it reported BUILD SUCCESSFUL. Its APK has no `infie/`, `spatial-panel/` or `homeproof/` assets.
- **Phone build:** not rerun. It needs a separate clean non-Quest Android tree, and F: had under 1 GB free. Phone code is untouched: the Quest plugins load only when `QUEST_BUILD === '1'`, and the phone suite passes.
- `git diff --check`: clean.
- `mds doctor --fast apps/i2-companion`: score 95, 0 errors, 1 warning (the existing SEO metadata warning).
- **Desktop Chrome renders** of all 8 lesson and Home states at the panel's 532×395 size: `generated/quest-meet-infie/desktop-renders/`.

### Device evidence (Quest 3S `3487C10J3706TQ`)
- `adb install -r app-spatialhost.apk`: Success. This replaced the previously accepted APK and kept app data. The Meet Infie preferences are new, so the next launch opens the lesson.
- The headset was asleep and off-head. After a `KEYCODE_WAKEUP` and `am start`, Horizon's `SensorLockActivity` stayed on top, so the app could not run and logged nothing. The headset was put back to sleep. Proximity and other device settings were not changed.
- **No Quest screenshot, video or worn interaction exists for this build.**

### Unverified (needs the user wearing the headset)
1. 3D Infie appears above the panel's upper-left, with eyes toward the user. This also checks glTF import handedness.
2. Scale and perch are comfortable, and the Idle animation loops. With Reduce motion on, she holds a paused pose.
3. Rays and pinches reach header buttons near Infie.
4. Each lesson step works by controller and by hand: the Recenter gate, the target, typing on the chat step with the keyboard, and Skip, Back, Continue and Enter Home.
5. Completion persists across a force-stop. Replay keeps `Lvl. 1`. A first-run Skip opens Home at `Lvl. 0`.
6. Turning 90° and 180°, walking around, recentering, pause/resume and cold start.
7. Compare a Quest capture with the desktop renders.

### Risks
- F: is full (about 0.5 GB free, and free space keeps dropping while other processes write). Builds and commits can fail without warning.
- The perch math assumes the SDK's head and rotation frames treat +X as right. JVM tests cover the math but not the SDK's conventions.
- The panel is still the 0.70 m Mesh box. Infie floats 4 cm in front of its plane and above its top edge.

### Commit
- Local commit on top of `dbbc5cb3` on `feat/quest-meet-infie` (`git log -1`). Not pushed, merged or published.

## Session 2 (2026-12-03): sign-in entrance and Infie entrance

- Owner: Anthropic Claude Opus 5.5 (`claude-opus-5-5`, Claude Code), sole writer in this worktree. No OpenAI model was used, and no other agent was started. The existing PPP synthesis was reused; planning was not rerun.
- Request: at app entrance, show a sign-in view like the iSquared prototype with the fields prefilled. "Create an account" explains that accounts are created in the desktop app first. After sign-in, a large Infie fades in front and center; about a second later the conversation panel fades in beside her on the right; then the existing tutorial continues. Open a DRAFT PR to `i2-companion`.
- Start: `d19ad21` on `feat/quest-meet-infie`, clean tree. Workspace manifest re-verified at `project/mds.workspace.json`. F: had about 8.4 GB free.

### Inspected before changing anything
- Prototype sign-in: `apps/i2-ide-prototype/src/app/App.tsx` `AuthScreen`.
  - Copy: "Infinite Intelligence", "Welcome back", placeholder `you@studio.dev`, "Sign In", "new to i2?", "Create an account".
  - Fields start empty. It accepts only `dev@i2.app` (trimmed, lowercased) / `password` (exact). On failure it shows the generic "Invalid email or password.".
  - Its "Create an account" starts the desktop onboarding, which ends by showing that same email and password.
  - Captured from the hosted build at `generated/quest-meet-infie/sign-in-renders/prototype-auth-screen-1280x800.png`. The handoff's three desktop screenshots show Home, not sign-in.
- Existing auth in the companion: a plainly simulated local demo login. `src/data/seeded-workspace.ts` holds `DEMO_AUTH_EMAIL`, `DEMO_AUTH_PASSWORD` and `DEMO_AUTH_ERROR`; `src/features/auth/AuthScreen.tsx` prefills the email. There is no account server. The spatial host is a separate native activity with no access to the companion's SQLite session, so it had no sign-in at all. No secrets or env files were read.
- Spatial SDK 0.15.0 (via `javap` on the cached jars and `npx -y metavr docs`):
  - The coordinate system is right-handed, +Y up, -Z forward.
  - `SceneObject.materials` exposes per-object `SceneMaterial`s with `setBlendMode` and `setAlbedoColor`. The original colors cannot be read back.
  - `PanelRenderMode.Mesh()` takes no blend options.
  - There is no opacity component; `Visible` is on/off only.

### What changed
- **Host sign-in** (`SpatialHostLogic.kt`, `SpatialHostActivity.kt`):
  - A new `auth.signIn {email, password}` message. The host checks it against `DemoAccount` (the prototype pair, same normalization rules).
  - `HostSession` holds the stage: `sign-in` → `entrance` → `ready`, plus a `rejected` flag. The snapshot gains a `session` object beside `context`; the protocol stays at version 1.
  - Sign-in lasts until the activity is destroyed and is not persisted. Typed values are never logged (`SignIn.toString()` is redacted).
  - Lesson, chat and replay commands are refused until `ready`. Recenter and reduced motion stay open.
- **Entrance** (activity):
  - The sign-in panel sits front and center. Infie is created hidden.
  - On sign-in, the anchor (where the sign-in panel was) is re-aimed at the viewer. The panel is hidden and moved to the beside slot. Infie becomes visible on the anchor at scale 0.05 (about 22 × 20 cm at 0.75 m) and fades in over 0.8 s.
  - At 1.0 s the panel is shown again and the panel's HTML fades in over 0.6 s.
  - The Idle animation, ±6 mm bob, facing the viewer, the yaw-follow, Recenter (which re-places the whole layout) and the recover-on-out-of-view all continue to work.
  - The beside slot is on the same 0.75 m arc around the viewer, 38° to the viewer's right. "Right" is computed in world space as f × up.
- **Infie fade**: albedo alpha with `BlendMode.TRANSLUCENT`, using `infie-mist.glb`'s four glTF materials in glTF order. At full opacity each material's own baseColorFactor and blend mode (opaque, or translucent for the BLEND tail) are put back.
  - It runs only when the loaded object reports four materials and the tail material is textured. Otherwise she simply appears, and a debug line `infie_fade_materials count=N usable=false` is logged.
  - Reduced motion skips the fade entirely and never touches her materials. The 1 s beat before the panel appears is kept.
- **Panel** (`src/spatial/panel.tsx`, `panel.css`, new `signIn.ts`, `contracts.ts`):
  - The prototype `AuthScreen` copy, colors and hierarchy, compacted for the 532 × 395 px panel.
  - The fields are prefilled with `dev@i2.app` and a masked `password`, with the note "Demo account prefilled. Sign-in is checked on this headset only."
  - A Recenter button sits in the corner. Autocomplete is off, so the headset does not offer to save a password.
  - "Create an account" opens a separate view: "Accounts are created in the i2 desktop app. Create yours there first, then come back here to sign in." It has a "Back to sign in" button and sends nothing to the host.
  - The panel's content is transparent during `entrance` and fades in once on `entrance → ready`; it does not fade with reduced motion. The speech-bubble tail now points left toward Infie.
- **Copy**: in `meetInfie.ts` the windows line now reads "Recenter brings me and this panel back in front of you", which matches the new layout.
- **Tests**:
  - Kotlin: 16 JVM tests, 5 of them new. They cover sign-in rules, stage timing, protocol, snapshot shape, the stage layout including handedness, the gap between Infie and the panel, re-aiming, and restoring materials.
  - `tests/quest-spatial-host.test.ts`: session and sign-in contract, native guards, and a check that the demo account and error copy match the companion's `seeded-workspace.ts`.
  - `spatial-panel.test.mjs`: the mock host has session state, plus a new browser test covering prefill, create-account, rejection, refused lesson commands before sign-in, the entrance, the reveal, the tutorial continuing, and reduced motion.

### Finding about the committed perch (d19ad21)
- Under the documented right-handed frame, a panel rotated by `fromDirection(-front)` has its local +X on the **viewer's left**. So the old `INFIE_PERCH_RIGHT_M = -0.20` along panel +X put Infie above the panel's upper-**right**, not upper-left as intended. The old JVM test assumed +X was the viewer's right.
- The new layout no longer uses panel-local axes, so this is replaced rather than patched. Headset confirmation is still needed.

### Commands and results (session 2)
- Companion:
  - `npm run typecheck`: pass.
  - `npm run test:unit`: 35/35.
  - `npm run lint`: 0 errors / 10 existing warnings, after Prettier fixed the test file.
  - `npm run expo-doctor`: 21/21.
- Prototype:
  - `npm run build:spatial`: pass.
  - `node --test scripts/__tests__/spatial-panel.test.mjs`: 4/4.
  - `npm run build:hosted`: OK (131 files, 69.5 MiB, verification passed). This was deferred last session.
  - Full `npm test`: 167 tests, 162 pass, 4 fail, 1 skipped (log: `generated/quest-meet-infie/prototype-full-test.log`). Before the hosted build there were 13 failures.
  - The 4 failures are desktop-only and predate this change: the two R01–R15 source-contract tests (onboarding copy and `overflow-y-auto`), and the What's Next browser tests (a strict-mode duplicate "Scanning your open projects…"). The hosted bundle contains no spatial sign-in code.
- Android, Quest tree:
  - `QUEST_BUILD=1 npx expo prebuild --platform android --no-install`: twice, synced, no tracked changes.
  - `gradlew :app:testSpatialhostUnitTest :app:assembleSpatialhost -I ../tools/quest/short-cmake.gradle`: BUILD SUCCESSFUL, 16/16. The first run had 1 failure, a `-0.0` vs `0.0` data-class compare in a new test, fixed with a tolerance.
  - APK `app-spatialhost.apk`: 196,921,848 B, SHA-256 `ed8ae366b6d96d02aa3c16561c2e4db901743b1506f583629dc57001ef002b97`. It contains `assets/infie/infie-mist.glb` and the new panel bundle `index-D8DzaVFU.js`. A copy is at `generated/quest-meet-infie/app-spatialhost-signin.apk`.
- Legacy builds: `gradlew :app:assembleHomeproof :app:assembleDebug`: BUILD SUCCESSFUL.
  - The Home Proof APK has `assets/homeproof/index.html` and its own `assets/infie/` from the unchanged plugin, with no `spatial-panel/`.
  - The Viro debug APK has no `infie/` or `spatial-panel/`.
- Phone build, previously deferred: run this session.
  - A separate worktree would have needed its own `node_modules`, which did not fit. Instead the generated tree was regenerated cleanly without `QUEST_BUILD`, using `EXPO_NO_GIT_STATUS=1 CI=1 npx expo prebuild --platform android --clean --no-install`. That tree had no spatialhost or Home Proof variants.
  - `gradlew :app:assembleDebug -I ../tools/quest/short-cmake.gradle`: BUILD SUCCESSFUL in 4m 21s. `app-debug.apk` is 312,359,178 B, with no `infie/`, `spatial-panel/` or `homeproof/` assets and no Quest manifest entries.
  - The Quest tree was then restored with `QUEST_BUILD=1 ... prebuild --platform android --clean --no-install`. It has the spatialhost, Home Proof and testSpatialhost source sets again.
  - Free space on F: briefly fell to about 0.55 GB while the regenerated tree was being deleted, then recovered to about 4.4 GB. Nothing outside this session's outputs was deleted.
- `git diff --check`: clean.
- `mds doctor --fast apps/i2-companion`: 95, 0 errors, 1 warning (the existing SEO one). `mds doctor --fast apps/i2-ide-prototype`: 65, 0 errors, 7 warnings (repo config and docs).
- Renders at the panel's 532 × 395 size, in `generated/quest-meet-infie/sign-in-renders/`: `01-sign-in-prefilled.png`, `02-create-account-desktop.png`, `03-sign-in-rejected.png`, `04-tutorial-after-entrance.png`, and the prototype reference.

### Device evidence (session 2)
- Quest 3S `3487C10J3706TQ`: connected over adb; `dumpsys power` reported `mWakefulness=Asleep`, and the headset was not being worn.
- `adb install -r app-spatialhost-signin.apk`: Success (lastUpdateTime 2026-12-03 19:16:10). App data was kept. It was not launched. Last session, waking the headset while it was not worn left Horizon's `SensorLockActivity` on top.
- **There is no Quest screenshot, video, logcat of the entrance, or worn interaction for this build.**

### Unverified (needs the user wearing the headset)
1. Sign-in panel: readable, front and center, prefilled. The headset keyboard opens on the email and password fields and typing works. "Sign In" is reachable by controller ray and pinch. A wrong password shows the error. Create an account → explanation → Back.
2. Entrance:
   - The panel disappears and Infie fades in, large, where the panel was, with no full-opacity flash.
   - About 1 s later the panel fades in on the viewer's right (it was computed in world space and needs to be seen).
   - Check `infie_fade_materials count=… usable=…` in logcat. If it says `usable=false`, she appears without a fade.
   - Her colors after the fade must match the pre-change build. Material order is assumed from glTF order.
3. The tutorial then continues: Recenter gate (Recenter brings back Infie and the panel together), target, chat with keyboard, windows explanation, Enter Home, Skip/Exit, Replay. Completion persists across a force-stop. A cold start asks for sign-in again, then goes to Home or the lesson according to the stored status.
4. Reduced motion (panel toggle, or animator scale 0): no fades, the 1 s beat is kept, the Idle animation is paused, no bob.
5. Comfort: the panel sits 38° to the right of Infie. Check head turns of 90° and 180°, walking around, pause/resume during the entrance, and whether the panel ever shows its back.
6. The black scene background makes the panel's HTML fade look like a whole-panel fade. The panel quad itself (#0a0814) is not translucent.

### Risks (session 2)
- The material-alpha fade relies on the SDK listing the GLB's materials in glTF order. It has two guards, the material count and the textured tail, and falls back to no fade. A wrong order would tint her parts after the fade.
- The panel is hidden with `Visible(false)` during the entrance. Its WebView keeps rendering, but the texture update after showing it again has not been seen on a device.
- Sign-in is a local demo check, not authentication. It reuses the public prototype demo pair, stores nothing, and is not connected to any account server.
- The 38° offset is wide for long Home sessions. `PANEL_BESIDE_YAW_RAD` and `INFIE_SCALE` are the single places to tune it.
- F: has little free space. A full rebuild across all trees needs about 4–5 GB.

### Commit and PR (session 2)
- `f29c3b2` "Add sign-in entrance and Infie fade-in to the i² Quest spatial host", on top of `d19ad21`, which is preserved.
- `mds doctor --fast` was run immediately before the commit: 0 errors.
- Pushed `feat/quest-meet-infie` to `origin` (https://github.com/DavidJGrimsley/mrdj-dev-suite.git), after verifying the remote and that `origin/i2-companion` (`c7c0db5`) is an ancestor.
- Draft PR: https://github.com/DavidJGrimsley/mrdj-dev-suite/pull/97 (base `i2-companion`). Not merged or published.

## Session 3 (2026-12-03): always-on tutorial, orbit entrance, floating messages, controller A

- Owner: Anthropic Claude Opus 5.5 (`claude-opus-5-5`, Claude Code), sole writer in this worktree. No OpenAI model used. Prior PPP synthesis reused; no new seats started.
- Start: `4bb546a` on `feat/quest-meet-infie`, clean tree, draft PR #97 → `i2-companion`. Manifest re-verified (`../project/mds.workspace.json`, worktree prefix `mrdj-dev-suite-`). F: 4.4 GB free.
- Request (user, via coordinator): keep sign-in; after sign-in always enter the tutorial (no landing on the Home panel); after the fade, Infie swirls in front of the view, does a full 360° around the player, lands front slightly left of center with room for messages on her right; replace the whole tutorial panel with floating INDEPENDENT messages like the desktop prototype (keep copy and progression, remove the forced recenter step); Continue shows the Quest A icon and the real controller A advances; pointer/hand/keyboard still work; show the full panel at the end; keep reduced motion; no faked capabilities.

### Verified before design
- Baseline (unchanged tree): `node --test scripts/__tests__/spatial-panel.test.mjs` 4/4 after `npm run build:spatial`.
- Desktop prototype: `src/app/onboarding/FloatingPrimitives.tsx` ("Floating means unboxed": thin teal border, transparent interior, no enclosing card), `OnboardingStage.tsx` message stack (latest border `rgba(45,212,191,0.45)`, 13.5px Rounded Mplus, Continue appears after text reveal), `FloatingContinueButton` (teal 0.14 fill, 0.45 border, Space Grotesk 13/600), `RevealingInfieText` (Normal speed 18 ms/char, click to reveal, full text for screen readers).
- Spatial SDK 0.15.0 (javap on cached jars + `npx -y metavr docs fetch` of v0.15.0 `PanelConfigOptions`, `AlphaMode`, `PanelStyleOptions`, "Layer blending modes", "Layer and mesh rendering modes"):
  - `PanelConfigOptions` defaults: `alphaMode = MASKED` (documented cutout of alpha-0 pixels, recommended for text), `includeGlass = true` ("glass frame effect"), `clickButtons = DEFAULT_CLICK_BUTTONS`.
  - `DEFAULT_CLICK_BUTTONS` includes `ButtonBits.ButtonA` (bytecode of `PanelConfigOptions.<clinit>`): pointing at a panel and pressing A already simulates a click.
  - `enableTransparent` is documented for **layer** panels (hole-punch shader). This host uses mesh panels (layer quad was invisible on device in Branch 1), so the documented mesh path is `MASKED` cutout.
  - `toolkit.Controller`: `buttonState`, `changedButtons`, `isActive`, `type` (CONTROLLER/HAND/EYES); `isPressed(bits)` = down AND changed this frame (rising edge). `runtime.ButtonBits.ButtonA` exists.
  - The skill reference's `getController(Handedness.RIGHT).isButtonJustPressed(...)` does not exist in the 0.15.0 jars; not used.

### Decisions
- Two mesh panels, one WebView bundle: the existing main panel (sign-in, final Home panel, unchanged config) and a new messages panel (`?surface=messages`) with `includeGlass = false`, `alphaMode = MASKED`, transparent window/WebView/page, and `clickButtons = DEFAULT_CLICK_BUTTONS and ButtonA.inv()` so A is only Continue there.
- MASKED is a binary alpha test, so every visible message pixel is opaque: each bubble/button keeps the desktop rgba border/fill layered over an opaque `#0a0814` base (what the desktop bubble sits on). No glows outside elements.
- Controller A: host reads `Controller.isPressed(ButtonA)` on active controllers each tick, gated to ready + lesson + debounce, and posts `{version:1,type:"input.continue"}` to the messages surface. The panel treats it exactly like the visible Continue: finishes a running text reveal, otherwise activates Continue/Enter Home; ignored while a text field is focused. Host gates still decide progression.
- Entrance (host-driven, paused with the activity): fade 0.8 s at center → swirl in front → full orbit around the player (rightward first, ends arriving from the left) → land 15° left of center at 0.75 m → messages panel 15° right. Reduced motion: no fade/swirl/orbit; Infie appears at the landing spot; 1 s beat kept.
- Always-on tutorial: `MeetInfieState` starts in the lesson for every sign-in; a prior completion makes it a replay (no second level, "Exit tutorial").
- Final step: "Enter Home" (A) opens the full Home panel (the panel shown after the tutorial today).

### Session 3 continued (2026-12-04): resumed after the usage limit
- Owner: Anthropic Claude Opus 5.5 (`claude-opus-5-5`, Claude Code), fresh session continuing `d7c368eb-47fa-4d83-989f-26f1469c5f37`, sole writer. No OpenAI model was used and no other agent was started.
- `jamsession recall claude d7c368eb…` failed on Windows (`ModuleNotFoundError: No module named 'fcntl'` in `jamsession_recall.py`). The prior transcript (`~/.claude/projects/…/d7c368eb-….jsonl`) was read directly instead.
- The prior session had stopped after editing `SpatialHostLogic.kt`, rewriting `SpatialHostActivity.kt` and patching `with-quest-spatial-host.cjs`. Those edits were kept, not reset or stashed. Its Python edits had left four files with CRLF endings; they were normalized back to LF, matching the index.

#### What changed (session 3 total)
- **Host logic** (`SpatialHostLogic.kt`):
  - Every sign-in starts the lesson. After a stored completion or skip it runs as a replay: "Exit tutorial", and no second level.
  - The `facing` step, the `RECENTER` gate and `noteRecentered` are removed. Recenter stays as a control.
  - `HostSession` runs the entrance on active tick time (`tick(dt, reducedMotion)`, at most 0.1 s per tick), so it pauses with the app.
  - `InfieEntrance` is a pure path:
    - 0.8 s fade at center.
    - 1.8 s swirl in front of the viewer, a 1.5-turn loop of at most 12 cm that returns to center.
    - 7.5 s orbit around the viewer that sweeps 345°: rightward first, behind them, and in from the left to land 15° left of center. Its radius swells from 0.75 to 0.95 m, with a 5 cm lift.
    - 0.4 s settle.
    - The orbit's center eases toward a viewer who stepped aside, by at most 0.6 m. She never comes within 0.5 m of the head horizontally.
  - `StageLayout`: on one 0.75 m arc around the nominal viewer, Infie lands at −15°, the messages at +15° and the Home panel at +22°.
  - `ContinueButtonGate`: 0.3 s debounce, lesson only. `PanelProtocol.CONTINUE_INPUT` = `{version:1,type:"input.continue"}`, host to panel only.
- **Activity** (`SpatialHostActivity.kt`):
  - There are two mesh panels from one bundle. The main panel (`?` none) shows sign-in and the end Home panel, with its config unchanged.
  - The new messages panel (`R.id.spatial_host_messages`, `?surface=messages`) is 0.52 × 0.42 m, with `includeGlass = false`, `alphaMode = MASKED`, a transparent window, WebView and page, and `clickButtons = DEFAULT_CLICK_BUTTONS and ButtonA.inv()`.
  - Layouts are SIGN_IN, ENTRANCE (all panels hidden while Infie flies), LESSON (messages) and HOME (full panel).
  - Each tick, a rising-edge `Controller.isPressed(ButtonBits.ButtonA)` on an active `ControllerType.CONTROLLER` is posted to the messages page while LESSON is showing. The debounce clock counts from activity start, so its Float seconds stay precise.
- **Plugin** (`with-quest-spatial-host.cjs`): `ids.xml` gets both panel ids, idempotently. Only these lines changed. An accidental Prettier reformat of the `.cjs` was reverted.
- **Panel** (`src/spatial/panel.tsx`, `panel.css`, `contracts.ts`, `meetInfie.ts`):
  - On the `messages` surface, `FloatingLesson` shows independent floating messages like desktop `OnboardingStage`. There is no card or header.
    - The latest line reveals at 18 ms/char, while screen readers get the full line at once.
    - Up to 2 dimmed history lines appear above it, dropped oldest-first when they do not fit, so no message is cut off.
    - Then come the step's target or composer, Back, Skip/Exit tutorial, and Continue (or Enter Home), which shows a Quest **A** badge. Continue's `aria-describedby` reads "Or press A on the right controller."
    - A small meta pill holds "Meet Infie · N of 5", progress, Lvl on the last step, Reduce motion and Recenter.
  - `input.continue` first finishes a running reveal and otherwise acts as the visible button. It is ignored while a text field is focused, and the host's gates still decide.
  - A pointer click and an A press within 400 ms count once (a module-level guard). This protects against the system pointer also clicking with A.
  - MASKED has no partial alpha, so every drawn element on that surface is opaque. The desktop teal tints are pre-blended over `#0a0814`. There are no glows or opacity fades.
  - The main surface shows Home once the lesson ends, fading in once unless motion is reduced. While the lesson runs it is hidden.
  - Copy: the recenter line is removed. The windows line now reads "…Recenter brings me and these messages back in front of you."
  - Contract: steps are `intro, targeting, chat, windows, enter-home`, gates are `{target, chat}`, and `parseHostInput` was added.
- **Tests**:
  - Kotlin: 18 JVM tests. They cover the always-on lesson and replay, relaunching after a skip, entrance timing on active time, reduced motion, the layout (left/right, the same arc, the gap from Infie to each panel ≥ 2°, and turning with the anchor), and the flight. The flight checks cover the swirl staying near center and returning, the orbit going rightward first, passing behind, a 345° sweep, head clearance even when leaning in, landing, reduced motion and lost tracking. They also cover the A gate and the input shape.
  - `tests/quest-spatial-host.test.ts`: both ids, the contract (no recenter gate or facing step, exact `input.continue`), and native guards (messages panel config, A polling, no `isButtonJustPressed`/`getController(`, no `noteRecentered`).
  - `spatial-panel.test.mjs`:
    - The mock host forwards A only while the lesson shows.
    - A new floating-lesson browser test runs at 395 × 319 (0.52 × 0.42 m at 760 dp/m). It covers A revealing and then continuing, click plus A counting once, Recenter with no gate, the target gate blocking A, A ignored while typing, the keyboard blur, history, A doing Enter Home, the surface going empty and A no longer forwarded in Home, the replay with reduced motion, and skip.
    - A MASKED-alpha check runs on every lesson step: no translucent fills, no translucent borders on a cut-out backdrop, no glow, opacity 1, no text without an opaque fill, a transparent body, and no enclosing card. Fit checks confirm nothing overflows and no message is clipped.
    - The sign-in test now covers always-lesson-after-sign-in, the Home reveal at the end, and an empty messages surface during sign-in and the entrance.

#### Commands and results (2026-12-04)
- Companion:
  - `npm run typecheck`: pass.
  - `npm run test:unit`: 35/35.
  - `npm run lint`: 0 errors / 10 existing warnings; all files pass Prettier.
  - `npm run expo-doctor`: 21/21.
- Prototype:
  - `npm run build:spatial`: pass (`index-Dhyyuc6h.js`).
  - `node --test scripts/__tests__/spatial-panel.test.mjs`: 4/4 on three consecutive runs before the history-fit change and two after it.
  - `tsc --noEmit -p .`: 313 errors, all pre-existing and none in `src/spatial`.
- Failures on the way, all fixed:
  - Two browser locator issues: a strict-mode duplicate from the screen-reader copy, and a race between Back and A.
  - A double A press in the test.
  - The 400 ms guard correctly blocking headless clicks 78 ms apart, confirmed by tracing. Tests now space A presses 450 ms apart.
  - Three JVM test mistakes: the `tick` clamp, org.json key order, and a float edge at 1.3 − 1.0.
  - The first Gradle reruns used a stale test copy, because prebuild installs the `.kt` files.
- Android, Quest tree:
  - `QUEST_BUILD=1 EXPO_NO_GIT_STATUS=1 npx expo prebuild --platform android --no-install`: pass. `ids.xml` has `spatial_host_panel` and `spatial_host_messages`.
  - `gradlew :app:testSpatialhostUnitTest :app:assembleSpatialhost :app:assembleHomeproof :app:assembleDebug -I ../tools/quest/short-cmake.gradle`: BUILD SUCCESSFUL in 2m 33s, with JVM tests 18/18 (0 failures, 0 errors). Log: `generated/quest-meet-infie/s3-gradle-quest.log`.
  - The Kotlin compiled against the 0.15.0 jars, which confirms these APIs exist: `PanelConfigOptions.DEFAULT_CLICK_BUTTONS`, mutable `includeGlass`/`alphaMode`, `AlphaMode.MASKED`, `PanelSettings`, `Controller.isPressed/isActive/type`, `ControllerType.CONTROLLER` and `ButtonBits.ButtonA`.
- APKs:
  - `app-spatialhost.apk`: 196,939,692 B, SHA-256 `28b43b9c1f54e7fcea53579dc423056904fd571a3b6cbbe4904ce99db31e4835`. It contains `assets/infie/infie-mist.glb` and `assets/spatial-panel/assets/index-Dhyyuc6h.js`.
  - The Home Proof APK has `assets/homeproof/index.html` and no `spatial-panel/`.
  - The Viro debug APK has no `infie/`, `spatial-panel/` or `homeproof/` assets.
  - No APK copy was added to `generated/`, to save disk space.
- Phone build: **not rerun. Blocker:** F: had 2.4 GB free, and the last clean phone-tree regeneration dipped from 4.4 GB to 0.55 GB. Phone code is untouched: the changed files are only `tools/quest/**`, the Quest plugin (loaded only when `QUEST_BUILD === '1'`, `app.config.ts`), the prototype `src/spatial/**` and tests. The companion's phone suite (35/35) passes.
- `git diff --check`: clean.
- `mds doctor --fast apps/i2-companion`: 95, 0 errors, 1 warning. `mds doctor --fast apps/i2-ide-prototype`: 65, 0 errors, 7 warnings (all existing).
- Desktop renders at 395 × 319 (transparent PNG) and 532 × 395, in `generated/quest-meet-infie/floating-renders/`: `10-messages-intro`, `11-messages-target`, `12-messages-chat`, `13-messages-enter-home`, `04-home-after-lesson`, and sign-in `01`–`03`.

#### Device evidence (session 3)
- Quest 3S `3487C10J3706TQ` over adb: `mWakefulness=Asleep`, not worn.
- `adb install -r app-spatialhost.apk`: Success. `com.mrdj.i2companion.spatial` lastUpdateTime 2026-12-04 13:15:00; app data was kept. It was **not launched**.
- **No Quest screenshot, video, logcat or worn interaction exists for this build.** Nothing below is verified on the headset.

#### Unverified (needs the user wearing the headset)
1. The messages panel's transparency: only the bubbles and buttons draw, with no glass frame or dark rectangle. If a dark quad shows, MASKED cutout is not being applied to this WebView texture.
2. The entrance: fade, then swirl, then a full circle (passing behind you), then landing slightly left; she always faces you. Then the messages appear on her right. Check comfort, speed (peak about 1.3 m/s on the orbit), and that nothing comes too close. Logcat `entrance_phase …` and `entrance_landed`.
3. The real **A** advances (logcat `controller_continue step=…`). Pointing at Continue and pulling the trigger also works, and one A press never skips two steps. Hand pinch on the buttons works. Typing in the chat composer with the headset keyboard works, and A does nothing while the field is focused.
4. Enter Home (A) shows the full Home panel on the right. Replay from Home runs the floating lesson again.
5. Reduced motion (the toggle, or animator scale 0): Infie appears at her landing spot with no fade or flight, the 1 s beat is kept, text and Continue appear at once, and the Idle animation is paused.
6. A cold start always asks for sign-in and then runs the lesson, as a replay after an earlier finish. A force-stop keeps completion and level.

#### Risks (session 3)
- MASKED cutout of a transparent mesh-panel WebView is documented, but not yet seen on this device. Branch 1 saw a layer-panel quad go invisible, which is why mesh panels are used.
- A hidden (`Visible(false)`) messages panel is expected to keep its WebView loaded and bridged. This has not been seen on the device.
- If the user turns away during the orbit, landing triggers the existing out-of-view recovery, which re-places the layout in front of them, so Infie may hop once after landing.
- The A badge shows even when only hands are tracked. Its hint names the right controller, and the button itself works by pinch.

#### Commit and PR (session 3)
- `40b9bf1` "Run Meet Infie as floating messages with an orbit entrance and controller A", on top of `4bb546a`. `git diff --check` and `mds doctor --fast apps/i2-companion` (95, 0 errors) were run immediately before.
- Pushed `feat/quest-meet-infie` to `origin` (`4bb546a..40b9bf1`).
- Draft PR [#97](https://github.com/DavidJGrimsley/mrdj-dev-suite/pull/97): title and body updated for session 3. It is still OPEN and a draft, with head `40b9bf1` and base `i2-companion`. Not merged or published.

## Session 4 (2026-12-05): returning users land in Home; new opening line

- Owner: Anthropic Claude Opus 5.5 (`claude-opus-5-5`, Claude Code) via Jam Session, sole writer in this worktree. The user's request for this task explicitly permits Claude and OpenAI, superseding the earlier OpenAI restriction. No other agent was started. Not committed, pushed or merged; left for coordinated independent review.
- Request: (1) after a stored completion **or** skip, sign-in reaches Home without running the lesson; first-time users still get it and Replay stays available. (2) The opening tutorial line becomes exactly `Hey it's nice to see you again, Null.`

### What changed
- `SpatialHostLogic.kt` `MeetInfieState`: starts in `MEET_INFIE` only when the stored status is `none` (including unknown schema or status), otherwise in `HOME`; `replay` starts `false`. Completion, skip, level, `startReplay` and persistence are unchanged. The activity already maps `READY` + Home to the Home layout, so it needed no change; the entrance still plays.
- `meetInfie.ts`: new `INTRO_LINE` used for the `intro` step instead of desktop B07 (B07 itself is untouched).
- `panel.tsx`: the main panel's one-time fade also runs on `entrance → ready` straight into Home (it previously ran only when a lesson ended), so returning users do not see Home snap in. Reduced motion still skips it.
- Tests:
  - Kotlin: 19 JVM tests (1 new: first run vs stored `completed`/`skipped` through `fromStored`, motion kept, unknown schema/status → lesson; updated: relaunch after completion/skip lands in Home, Replay runs as a replay with no new writes, skip-then-replay still awards level 1).
  - `quest-spatial-host.test.ts`: source contract for the new start mode, `replay = false`, `startReplay` guard, exact `INTRO_LINE` and no B07.
  - `spatial-panel.test.mjs`: the mock host mirrors the new start mode. Covered: exact intro copy on first run and replay; returning completed user (entrance → Home fade, Lvl. 1, no lesson commands, messages surface empty, A not forwarded, Replay keeps level); first-time user still gets the lesson and the end fade; returning skipped user (Home, Lvl. 0, "Meet Infie" replay); reduced motion (no fade). "A finishes the reveal" moved to the longer targeting line because the new intro reveals in ~0.7 s.

### Commands and results (2026-12-05)
- Prototype: `npm run build:spatial` pass; `node --test scripts/__tests__/spatial-panel.test.mjs` 4/4 on three consecutive runs (first run had 2 failures from test timing, fixed in the tests).
- Companion: `npm run typecheck` pass; `npm run test:unit` 35/35; `npm run lint` 0 errors / 10 existing warnings (after Prettier on the test file).
- `QUEST_BUILD=1 EXPO_NO_GIT_STATUS=1 npx expo prebuild --platform android --no-install`: pass, sources synced. `gradlew :app:testSpatialhostUnitTest -I ../tools/quest/short-cmake.gradle`: BUILD SUCCESSFUL, 19/19. APKs were not rebuilt (F: 2.4 GB free).
- `git diff --check`: clean. `mds doctor --fast`: companion 95, 0 errors, 1 warning; prototype 65, 0 errors, 7 warnings (all existing).

### Device evidence
- None. No APK was built or installed; nothing was run on the Quest. Unverified on headset: returning user after a cold start reaches Home after the entrance; Replay from Home; first-time lesson with the new line.

### Review fix (2026-12-05, after the OpenAI review)
- Finding: once the Home fade finished, `reveal` stayed `true`; turning reduced motion on then off reapplied `panel-reveal` and briefly hid Home. The same applied to the older lesson-end fade.
- Fix (`panel.tsx` only): `onAnimationEnd` on the main panel clears `reveal` when its own `panel-reveal` ends, and a snapshot with reduced motion clears it too (a removed animation never fires `animationend`). When and how the fade starts is unchanged.
- Tests (`spatial-panel.test.mjs`): a `MutationObserver` records each fade start and its animation, so the checks no longer race the 0.6 s fade. New checks:
  - a returning user's Home settles with `data-reveal="false"`, `animation: none` and opacity 1;
  - toggling Reduce motion on and off after that never drops opacity below 1 (sampled every frame) and starts no second fade;
  - turning reduced motion on during the first-run fade cancels it for good;
  - ending a replay still fades Home once more.
- Negative control: with the fix removed, the sign-in test fails, first at the settle wait and, with that wait relaxed, at the post-toggle `data-reveal` check (`'true'`).
- Results: `build:spatial` pass; panel tests 4/4 on three runs; companion typecheck pass, `test:unit` 35/35; prototype `tsc` has no `src/spatial` errors; `git diff --check` clean; `mds doctor --fast` companion 95 / 0 errors / 1 warning, prototype 65 / 0 errors / 7 warnings. No Kotlin change, so the 19/19 JVM run still stands. No device evidence.

## Session 5 (2026-12-07): the orbit always hands over to the tutorial

- Owner: Anthropic Claude Opus 5.5 (`claude-opus-5-5`, Claude Code), JamSession execution owner and sole writer in this worktree. No OpenAI model was used. No other agent was started, and no planning seats were run (the fix is scoped and evidence-driven).
- Start: `069198d` (`fix: remember Quest tutorial completion`, from another chat) on `feat/quest-meet-infie`, clean tree. Its intent is preserved: completion and skip are remembered, a returning user lands in Home, and the `INTRO_LINE`, the Home fade and the reveal clean-up all stay. Nothing was reset, stashed or rewritten. Manifest re-verified (`../project/mds.workspace.json`, prefix `mrdj-dev-suite-`).
- User observation: "after Infie spins around, the Meet Infie tutorial did not start." The spin is part of the tutorial.

### Cause (traced on the real headset, read-only)
- **Installed build = HEAD `069198d`.** The device APK SHA-256 `13ed556a…7c0f` equals the local `app-spatialhost.apk` built 2026-12-06 09:22 (bundle `index-BOTmWvHk.js`, which contains the new `INTRO_LINE`).
- **Stored state** (`run-as … shared_prefs/i2_spatial_host.xml`): `meet_infie_status=completed`, `meet_infie_level=1`, `reduced_motion=system`.
- **Live state of the running app**, read through WebView DevTools (`Runtime.evaluate`, read-only). The app was in the foreground.
  - Main surface: `data-stage=ready`, `data-experience=home`, showing "HOME · Lvl. 1 · Replay Meet Infie" and the Infie Home greeting with the chat composer (the "Infie chat" the user saw).
  - Messages surface: `stage=ready`, `experience=home`, empty.
  - Evidence file: `generated/quest-meet-infie/s5-device-evidence/before-fix-live-state.txt`.
- **Conclusion.** In `069198d`, `MeetInfieState` starts in `HOME` for a stored completion. `HostSession` still ran the full tutorial entrance (fade, swirl, 345° orbit) on every sign-in, and then `READY` + Home mapped to the Home layout. So the orbit played detached from the tutorial and handed over to Home. That is exactly what the user observed.
- **Bridge delivery ruled out.** Both pages had received host snapshots, and their `data-stage` and `data-experience` matched the host, so the hidden messages WebView was loaded and bridged. This was not a bridge or render failure. No logcat of the original run survived: the 256 KB main buffer had rotated, keeping only `device_model_state` lines.

### Fix
- `SpatialHostLogic.kt`:
  - New `EntranceKind`:
    - `TUTORIAL`: first sign-in; fade, swirl, orbit, then the lesson.
    - `REPLAY`: Replay from Home. Infie is already visible, so she glides from her spot to center (no fade), then swirls and orbits, then the lesson.
    - `RETURN`: stored finish or skip. A 0.8 s fade at her landing spot plus a 0.4 s settle, with no flight, then Home.
  - `HostSession.signIn(email, password, lessonFollows)` picks the kind. `startReplayEntrance()` runs it again from `READY`.
  - `InfieEntrance.duration`, `phase`, `stand` and the new `flies()` take the kind. Only kinds where `lessonFollows` is true ever fly.
  - `tick(dt, reducedMotion, lessonSurfaceReady)`: a tutorial entrance lands only once the messages page's bridge is connected, so the first message shows on the landing frame. While waiting, Infie holds her landing spot and lesson commands stay refused. After `LESSON_SURFACE_WAIT_MAX_S = 5 s` it shows the lesson layout anyway, so a failed page shows its error rather than an empty scene.
  - The layout decision moved into a pure `HostLayout.of(stage, lessonMode)`, so the JVM tests check the same rule the activity uses.
  - `MeetInfieState`'s completion semantics are unchanged.
- `SpatialHostActivity.kt`:
  - Passes `lessonFollows = meetInfie.mode == MEET_INFIE` at sign-in.
  - Replay calls `session.startReplayEntrance()`. A replay keeps the layout's anchor, so the flight starts where she stands.
  - `replyProxy` is `@Volatile`; the messages surface's proxy is the "lesson surface ready" signal.
  - New logs: `entrance=…` on `signed_in` and `meet_infie_replay`, `entrance_landed kind=… lesson=… messagesBridge=…`, and `entrance_waiting_for_messages_bridge`.
- Panel (`panel.tsx`): no change was needed. The bundle hash is unchanged (`index-BOTmWvHk.js`). It already renders the lesson on the first `ready`+`meet-infie` snapshot, and handles `entrance` again after Replay.
- Phone and legacy paths: untouched. Only `tools/quest/spatialhost/**` changed (plus tests).

### Tests added (regressions for this exact failure)
- Kotlin (`SpatialHostLogicTest.kt`, now 24 tests, 5 new). The helper signs in exactly as the activity does and ticks at 72 Hz.
  - `firstRunEntranceLandsStraightIntoTheFirstLessonMessage`: the phases are fade, swirl, orbit, landed; the layout becomes LESSON on the `intro` step; the snapshot both pages get reads `ready`/`meet-infie`/`intro`. Reduced motion is also covered.
  - `storedFinishOrSkipNeverFliesTheOrbitAndOpensHome`: completed and skipped, each with and without reduced motion. No swirl or orbit; she stays on her landing spot; HOME follows; the level is kept; Home is not held up when the messages page never connects.
  - `replayFromHomeFliesTheEntranceAgainThenRunsTheLesson`: the flight starts exactly where she stands; glide, swirl, orbit, landed; then LESSON on `intro` with `replay=true`. Replay is refused before ready.
  - `theOrbitNeverPlaysWithoutTheLessonAfterIt`: every stored state (including an unknown schema) × motion × bridge timing (0 s, 3 s, 14 s, never). Any flight ends in LESSON on `intro`.
  - `tutorialWaitsOnItsSpotForALateMessagesBridge`: with the bridge late, she waits on her spot and becomes ready when it connects. With it early, there is no wait. With it never connecting, she gives up at the 5 s cap and shows the LESSON layout.
- Negative controls, run on the prebuild copy only and then restored:
  - Forcing `TUTORIAL` on every sign-in (the `069198d` behavior) fails `storedFinishOrSkipNeverFliesTheOrbitAndOpensHome` and `theOrbitNeverPlaysWithoutTheLessonAfterIt` (`generated/quest-meet-infie/s5-negative-control.log`).
  - Removing the bridge wait fails `tutorialWaitsOnItsSpotForALateMessagesBridge` (`s5-negative-control-bridge.log`).
- Browser (`spatial-panel.test.mjs`): the mock host mirrors `EntranceKind`, and Replay goes through `entrance`.
  - New test: a `MutationObserver` records every rendered frame of the messages surface. It checks that no `ready`+`meet-infie` frame is ever blank, that the first lesson frame is `intro` with the real `INTRO_LINE`, and that no lesson is drawn before landing.
  - It covers three cases: a first run with the page loaded before sign-in (then the real A path: finish the reveal, then Continue to `targeting`); a page that connects late after landing (its only post is `panel.ready`, and it never shows Home); and completed and skipped users (Home with an empty surface and no flight, then Replay → `entrance` → first message with "Exit tutorial").
  - The existing Home replay check now waits for the replay entrance before driving the lesson.
- Source contract (`quest-spatial-host.test.ts`): `lessonFollows` wiring, Replay → `startReplayEntrance`, the bridge-ready tick, `@Volatile replyProxy`, the kind passed to `stand`, `HostLayout.of`, `RETURN(lessonFollows = false)` and `flies()`.

### Commands and results (2026-12-07)
- Prototype:
  - `npm run build:spatial`: pass, unchanged `index-BOTmWvHk.js`.
  - `node --test scripts/__tests__/spatial-panel.test.mjs`: 5/5.
- Companion:
  - `npm run typecheck`: pass.
  - `npm run test:unit`: 35/35. The first run had a regex-escaping slip in my test edit; it was fixed.
  - `npm run lint`: 0 errors / 10 existing warnings.
  - `npm run expo-doctor`: 21/21.
- `QUEST_BUILD=1 EXPO_NO_GIT_STATUS=1 npx expo prebuild --platform android --no-install`: pass; the `.kt` files are synced.
- `gradlew :app:testSpatialhostUnitTest :app:assembleSpatialhost :app:assembleHomeproof :app:assembleDebug -I ../tools/quest/short-cmake.gradle`: BUILD SUCCESSFUL, JVM tests 24/24. Logs: `generated/quest-meet-infie/s5-gradle-spatialhost.log`, `s5-gradle-all.log`.
  - `app-spatialhost.apk`: 196,936,544 B, SHA-256 `8bf20238d0c81eb77cd77be8c213ce9b00ea537ccb58df28495bf7fbffcf13bc`. It contains `assets/infie/infie-mist.glb` and `assets/spatial-panel/assets/index-BOTmWvHk.js`.
  - Home Proof APK: `assets/homeproof/index.html` plus its own `infie/`, and no `spatial-panel/`.
  - Viro debug APK: no `infie/`, `spatial-panel/` or `homeproof/`.
  - Both legacy APKs were deleted after inspection, because F: fell to about 300 MB free.
- Phone build: not rerun, for lack of disk space (F: had 0.3–3.8 GB free). The phone code is untouched.
- `git diff --check`: clean.
- `mds doctor --fast`: companion 95, 0 errors, 1 warning; prototype 65, 0 errors, 7 warnings (all existing).

### Device evidence (Quest 3S `3487C10J3706TQ`)
- Before the fix: see Cause (APK hash, stored prefs, live DOM state of both surfaces).
- `adb install -r app-spatialhost.apk`: Success. The device APK hash equals `8bf20238…13bc`. App data was kept, so `completed`/level 1 is still stored. The install ended the app process that had been running.
- The headset was asleep. After `KEYCODE_WAKEUP` and `am start`, Horizon's `SensorLockActivity` stayed on top. The activity stayed paused, no WebViews were created, and no `I2SpatialHost` lines were logged. The headset was put back to sleep. Proximity and other device settings were not changed, and no app data was cleared.
- **The new flow has not been seen on the headset.** No screenshot, logcat or worn interaction exists for this build.

### Unverified (needs the user wearing the headset)
1. With the stored completion (this device): sign-in, then Infie fades in at her spot with **no spin**, then Home. Logcat: `signed_in … entrance=RETURN` and `entrance_landed kind=RETURN`.
2. Replay Meet Infie: the Home panel hides, Infie glides to center, swirls, circles you and lands, and the first message "Hey it's nice to see you again, Null." appears immediately. Logcat: `meet_infie_replay entrance=REPLAY`, then `entrance_landed kind=REPLAY lesson=true messagesBridge=true` and `layout_applied from=ENTRANCE to=LESSON`. Then controller A reveals and continues (`controller_continue step=…`), and Exit tutorial returns to Home with Lvl. 1 kept.
3. First run (needs app data cleared, which only the user may approve): fade, swirl, orbit, then the first message.
4. `entrance_waiting_for_messages_bridge` should never appear in normal runs. If it does, the messages WebView was slow to connect.

### Commit
- See `git log` on `feat/quest-meet-infie` after `069198d`. Pushed to `origin`; draft PR #97 updated. Not merged or published.

## Session 6 (2026-12-07): user correction, the tutorial runs on every sign-in

- **Owner:** Anthropic Claude Opus 5.5 (`claude-opus-5-5`, Claude Code), the JamSession implementation owner and sole writer in this worktree. No OpenAI model was used, and no automatic failover was used.
- **Start:** `8401d22` on `feat/quest-meet-infie`, clean tree. Manifest re-verified (`../project/mds.workspace.json`, prefix `mrdj-dev-suite-`). Nothing was reset, stashed or rewritten.
- **User correction (takes precedence over sessions 4-5 and 069198d/8401d22):** the user tested the installed build, which was 8401d22 with stored `completed`. After sign-in it showed Home and Infie as if the tutorial were over. The required behavior applies on every sign-in, even with a stored completion or skip:
  - sign-in;
  - Infie fades in, swirls in front, and orbits a full 360° around the player;
  - she lands slightly left;
  - the floating messages fade in;
  - Continue/A through the Meet Infie messages;
  - then Home.
  - Completion data is kept and rewards are not duplicated.

### Ping-Pong Planning (Council ×1), artifacts in `generated/quest-meet-infie/s6-ppp/`
- **Brief:** `brief.md`. The settled user outcome was marked not up for debate, and only task-scoped repository code was shared.
- **Round 0 (independent):**

  | Seat | Provider / model / effort | Session ID | Output |
  |---|---|---|---|
  | Owner | Anthropic Claude Opus 5.5 (this session) | n/a | `r0-owner-opus.md`, written before reading any seat |
  | Anthropic | Claude Opus 5.5 high, read | `178ba0d3-c4d2-4463-b687-e822a3342f95` | `r0-claude.txt` |
  | Google | Gemini 4 Neon xhigh (agy, edit transport, no-writes instruction) | `4f7759bf-6e41-4061-bd6c-3c1e6296d7fd` | `r0-gemini.txt` |
  | Google | Gemini 4 Hydrogen xhigh (agy, edit transport, no-writes instruction) | `157be658-a096-40a9-97c4-ea4e7e918865` | `r0-hydrogen.txt` |

- **Round 1:**
  - All three seats were resumed to challenge `candidate-r1.md`: `r1-claude.txt`, `r1-gemini.txt`, `r1-hydrogen.txt`.
  - The owner adjudicated by inspection: `r1-adjudication.md`.
  - The Claude seat integrated the result: `r1-synthesis-claude.txt`, copied to `final-plan.md`.
- **Providers that were unavailable (fresh evidence from the actual launches):**
  - xAI Grok `grok-4.7`: HTTP 402 "Grok Build usage balance exhausted" (`r0-grok.err`).
  - Anthropic Fable 5.2: "requires usage credits" (`r0-fable.err`).
  - Consequence: **only two provider families (Anthropic, Google) took part.** It was a complete Round 0 and Round 1 over three seats, but not three distinct families.
- **Tooling notes:**
  - JamSession's `--worksheet` logging, `recall` and `@latest` resolution fail on Windows (`ModuleNotFoundError: fcntl`), so there is no `## Jam Session log` entry. Exact model IDs were used instead.
  - The agy runs exited 1 after finishing. Their final answers were taken verbatim from each session's `transcript_full.jsonl`.
  - Read-only check: before and after each round the tree was clean at `8401d22`, with index hash `2c4726c2…be28f` unchanged.
- **Settled by inspection:**
  - From center, going rightward can only stop at −15° after 345° or 705°. A leftward −375° sweep is the only single-turn, no-reversal path of at least 360°.
  - SDK `shaders.zip` uber shader: with alpha test it discards `pixel.a < cutoff`; otherwise it writes `outColor.a = max(minAlpha, pixel.a)`. The per-AlphaMode blend function is native and cannot be verified from Java or GLSL.
  - Setting `lessonMode = true` before `startReplayEntrance()` would flash LESSON for one frame (Neon). It was dropped.
  - `WebView.invalidate()` from `applyLayout` would run on the system thread (all three seats). It now posts to the UI thread.
  - The messages surface could not show a bridge error (both Gemini seats).
  - The reduced-motion CSS selector missed `.floating-surface` itself (both Gemini seats).
- **Rejected:**
  - Reloading the messages WebView after the bridge cap: it cannot be exercised off-device, and the page now shows its own error.
  - A shared lock over state: ordering fixes the race.
  - Logging the panel material count.

### What changed
- **`SpatialHostLogic.kt`:**
  - `MeetInfieState`: `mode = MEET_INFIE` always; `replay = initial.status != NONE`. `complete()`, `skip()` and `startReplay()` are unchanged:
    - a stored COMPLETED gets no writes and no new level;
    - SKIPPED followed by a finish awards level 1 once;
    - Exit from a replay writes nothing.
  - `EntranceKind` is reduced to `{TUTORIAL, REPLAY}`. `RETURN` and `lessonFollows` are deleted, and `HostSession.signIn(email, password)` always starts TUTORIAL. The messages-bridge wait (5 s cap) always applies, and the cap ends in the LESSON layout, never Home.
  - `InfieEntrance.ORBIT_SWEEP_RAD = -2π + INFIE_LAND_YAW_RAD` (−375°). Infie goes left first, passes behind, comes back in from the right, crosses straight ahead and eases to a stop 15° left. `ORBIT_S` went from 7.5 to 8.2 s, so the peak speed (~1.19 m/s) is no faster than before (~1.198 m/s).
  - `duration(reduced)` and `flies(reduced)` no longer take a kind.
  - New `MESSAGES_BLEND = "premultiplied"`.
- **`SpatialHostActivity.kt`:**
  - Sign-in calls `session.signIn(email, password)`. The log reads `signed_in … lesson=… status=… replay=… entrance=TUTORIAL`.
  - The messages panel uses `alphaMode = AlphaMode.PREMULTIPLIED` (from `MESSAGES_BLEND`). `includeGlass = false` is unchanged.
  - The messages page URL is `?surface=messages&blend=premultiplied`.
  - New logs: `messages_panel_config alphaMode=PREMULTIPLIED …` and `entrance_lesson_surface_timeout`.
  - `lastPhase` is reset when an entrance is applied.
  - `invalidateSurface()` runs on the UI thread when LESSON or HOME is shown.
- **`panel.tsx`, `panel.css`:**
  - The Home fade no longer fires on `entrance → ready` (that was the Home-first path). Home fades only when the lesson ends.
  - The messages surface fades in once per arrival (`lesson-reveal`, opacity 0→1, 0.5 s, `both`):
    - after Infie lands from sign-in or Replay, or on a late page's first lesson snapshot;
    - only when `blend=premultiplied`;
    - never per step, never under reduced motion;
    - cleared on `animationend`.
  - The messages surface shows "Unable to connect. Please reopen the app." on an opaque fill when there is no bridge.
  - Bubble styles are unchanged: they are opaque and pre-blended.
- Phone, Home Proof and Viro code is untouched.

### Tests
- **JVM (`SpatialHostLogicTest.kt`):** 25 tests, all passing.
  - New or rewritten:
    - `meetInfieStartsOnEverySignInAndReplaysAfterAFinishOrSkip`;
    - `relaunchLoopRunsTheLessonEveryTimeAndAwardsTheLevelOnce` (shared fake prefs and a save counter across five launches: skip, exit, finish, finish, exit, with exactly 2 writes);
    - `everySignInFliesTheTutorialIntoTheLessonThenHomeOnlyAtItsEnd` (none, completed, skipped and unknown schema × motion; phases fade/swirl/orbit/landed; LESSON on `intro`; Continue through every step stays LESSON until `complete`, then HOME);
    - `signInNeverLandsInHome` (four stores × motion × bridge timing at 0, 3 and 14 s and never);
    - a full-turn orbit check inside `entranceFadesSwirlsCirclesTheViewerOnceAndLandsLeft`: left first, |sweep| ≥ 360°, no reversal step > 1e-5, crosses straight ahead from the right, lands at −15° ± 0.5°, last step < 1 mm, peak ≤ 1.20 m/s, head clearance;
    - reduced-motion REPLAY;
    - a late bridge with a stored completion.
- **Source contracts (`quest-spatial-host.test.ts`):** no `lessonFollows` or `RETURN`; the new initializers; the −2π sweep and `ORBIT_S`; PREMULTIPLIED from the constant; the blend query; the UI-thread invalidate; Skip still gated until ready; no `previous === "entrance"`; the `lesson-reveal` CSS.
- **Browser (`spatial-panel.test.mjs`):** 6 tests, all passing. The mock host mirrors the new host. New test: *every sign-in runs the tutorial to its end before Home, from fresh, completed and skipped, on repeated sign-ins*. It checks:
  - nothing is drawn and A is not forwarded during the entrance;
  - one `lesson-reveal` on landing, settling at opacity 1;
  - the intro line;
  - the real A path through all 5 steps;
  - Home only after Enter Home, proven from recorded frames;
  - the stored level;
  - a second sign-in from what was persisted: the tutorial again as a replay, with no new writes.
  - Also covered: masked blend (no fade), reduced motion (no fade, and toggling never starts one), Replay fading again, and the missing-bridge alert.
  - The sign-in test now proves the main panel never shows `ready:home` before the lesson ends, for both a stored completed and a stored skipped user.
- **Negative controls (logs in `generated/quest-meet-infie/`):**
  - **JVM:** HEAD 8401d22's `SpatialHostLogic.kt` and `SpatialHostActivity.kt` went into the prebuild copy only, with a HEAD-compilable `NegativeControlTest`. Both `storedFinishOrSkipStartsTheLesson` and `orbitIsAFullTurnLeftwardLandingLeft` fail (`s6-negative-control.log`). The same file passes on the new sources (`s6-negative-control-positive.log`). The prebuild copy was restored afterwards and diffed identical.
  - **Browser:** the 8401d22 panel was built, and the new tests were run with the old mock start rule. Both regression tests fail: "waiting for Exit tutorial" (Home after a completed sign-in), and "none: fade" (`s6-browser-negative-control.log`). The sources were restored and rebuilt to the same `index-DpW9dSTR.js`.

### Commands and results
- **Prototype:**
  - `npm run build:spatial`: `index-DpW9dSTR.js`.
  - `node --test scripts/__tests__/spatial-panel.test.mjs`: 6/6 (`s6-browser-tests.log`).
  - `tsc --noEmit -p .`: 313 existing errors, none in `src/spatial`.
- **Companion:**
  - `typecheck`: pass.
  - `test:unit`: 35/35.
  - `lint`: 0 errors / 10 existing warnings (Prettier fixed the contract test).
  - `expo-doctor`: 21/21.
- **Android:**
  - `QUEST_BUILD=1 EXPO_NO_GIT_STATUS=1 npx expo prebuild --platform android --no-install`: pass; the `.kt` files are synced identically.
  - `gradlew :app:testSpatialhostUnitTest :app:assembleSpatialhost -I ../tools/quest/short-cmake.gradle`: BUILD SUCCESSFUL, JVM 25/25 (`s6-gradle-spatialhost.log`).
  - `app-spatialhost.apk`: 196,937,048 B, SHA-256 `9ed6004cb0456bde44d32534122dd5d98c8eadbc27cc5b7b34b86fc852d1fceb`. It contains `assets/spatial-panel/assets/index-DpW9dSTR.js` and `assets/infie/infie-mist.glb`.
- **Legacy:**
  - `:app:assembleHomeproof :app:assembleDebug`: BUILD SUCCESSFUL (`s6-gradle-legacy.log`).
  - The Home Proof APK has `assets/homeproof/index.html` and its own `infie/`, with no `spatial-panel/`.
  - The Viro debug APK has no `infie/`, `spatial-panel/` or `homeproof/`.
  - F: fell to 258 MB, so both legacy APKs and their `merged_native_libs`/`stripped_native_libs` intermediates (regenerable build outputs of this worktree) were deleted afterwards. Free space went back to about 1.9 GB.
- **Phone build:** not rerun, for lack of disk space (a clean phone tree needs about 4 GB). Phone code is untouched.
- `git diff --check`: clean.
- `mds doctor --fast`: companion 95 (0 errors, 1 warning); prototype 65 (0 errors, 7 warnings), all existing.

### Device evidence (Quest 3S `3487C10J3706TQ`)
- **Before install:**
  - The headset was **awake** and the foreground app was `com.djleg.neorobots/.VRActivity` (another app; the user was in it).
  - The old i² process (8401d22) was running in the background.
  - Stored prefs: `meet_infie_status=completed`, `meet_infie_level=1`, `reduced_motion=system`.
- `adb install -r app-spatialhost.apk`: Success (lastUpdateTime 2026-12-07 21:58:10).
  - The device `base.apk` SHA-256 equals `9ed6004c…1fceb`.
  - The prefs are unchanged (completed / level 1).
  - No data was cleared and no device setting was changed.
- **i² was not launched,** to avoid taking over the app the user was in.
- A background `adb logcat` capture of `I2SpatialHost` runs to `generated/quest-meet-infie/s6-device-logcat.txt` for about 50 minutes.
- **No worn screenshot, video or interaction exists for this build.** Nothing below is verified on the headset.

### Unverified on the headset (for the user's test)
1. With the stored completion, sign-in shows:
   - fade, swirl, a full turn around you (leftward first, behind you, back in from your right), and landing slightly left;
   - the messages fade in on her right with "Hey it's nice to see you again, Null." and Exit tutorial;
   - A continues;
   - Enter Home shows Home, at Lvl. 1 with no new level.
   - Logcat: `signed_in … status=completed replay=true entrance=TUTORIAL`, `entrance_phase` fade/swirl/orbit/landed, `entrance_landed kind=TUTORIAL … messagesBridge=true`, `layout_applied from=ENTRANCE to=LESSON`, `controller_continue step=…`, `meet_infie_completed level=1`, `layout_applied from=LESSON to=HOME`.
2. Transparency under PREMULTIPLIED:
   - only the bubbles and buttons show, with no faint quad (the shader's `minAlpha`) and no dark halo mid-fade;
   - if a dark rectangle or no fade appears, the fallback is `MESSAGES_BLEND = "masked"` (the page then shows the messages without a fade).
   - Logcat: `messages_panel_config alphaMode=PREMULTIPLIED`.
3. Comfort of the 8.2 s, 375° orbit.
4. Reduced motion: no flight, no fade, the 1 s beat, then the lesson.
5. A cold start or force-stop signs in again and runs the tutorial again. Only a new process asks for sign-in: a resumed background app keeps its state.

### Limitations
- The Home panel (main surface) keeps the SDK's default alpha mode. Its CSS fade at the end of the lesson may show as a pop on the device; it is not claimed as a blend.
- Running the tutorial on every sign-in is intentional for now (user decision). Exit tutorial is the only way to Home before the end.

## Session 7 (2026-12-08): 12 Quest Meet Infie polish, cursor depth, seamless Home, and entrance improvements

- **Owner:** Google Antigravity Gemini 4 Neon XHigh (`agy` / `gemini-4-neon-xhigh`), user-authorized JamSession owner and sole writer in `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/mrdj-dev-suite-quest-meet-infie` after Claude Opus 5.5 refused at launch due to its 5-hour usage limit (resetting 1:10am America/New_York).
- **Provider compliance:** Strictly Anthropic Claude and Google Antigravity Gemini models authorized (zero OpenAI, Grok, or other unapproved providers; zero automatic failover). Claude was NOT invoked so no usage reset was consumed.
- **Start:** `a6deadd` (`fix: run the Quest Meet Infie tutorial on every sign-in`) on `feat/quest-meet-infie`, clean tree. Workspace manifest re-verified at `../project/mds.workspace.json` (`mrdj-dev-suite-` prefix); generated artifacts routed strictly to `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/generated/quest-meet-infie/`.
- **Objective:** Implement all 12 user-requested Quest Meet Infie improvements after live headset testing while preserving the every-sign-in tutorial sequence, saved completion/level-once semantics, existing demo sign-in, real controller A input, and phone/legacy paths.

### Ping-Pong Planning (Same-Family Google Antigravity Gemini Council)
- **Same-Family Disclosure:** Because Anthropic Claude was rate-limited until 1:10am America/New_York and no third provider is authorized, Session 7 ran an **independent multi-seat same-family Google Antigravity (`agy`) Gemini planning council** rather than a cross-family PPP round. Artifacts are in `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/generated/quest-meet-infie/s7-ppp/` (`brief.md`, `r0-owner-neon.md`, `r0-hydrogen.md`, `candidate-r1.md`, `final-plan.md`).
- **Read-only integrity check:** Before Round 0, after Round 0, and after Round 1, `HEAD = a6deadd14bebaaa33768f0c21db82fcda3e1303a`, tree hash `edc076a71065ccb53bc33c83e7452647d3e773d5`, `git status --porcelain` empty.

| Round | Seat | Provider / model / effort | Session ID | Outcome |
|---|---|---|---|---|
| Round 0 | Seat 1 (Owner) | Google `agy` `gemini-4-neon-xhigh` | this session | Completed (`r0-owner-neon.md`) |
| Round 0 | Seat 2 | Google `agy` `gemini-4-hydrogen-high` (invoked `gemini-4-hydrogen-xhigh` + `high`, mapped by CLI to `gemini-4-hydrogen-high`) | `8bcca139-59e9-4e37-84a5-c37c22b2bd13` | Completed (`r0-hydrogen.md`) |
| Round 0 | Seat 3 | Google `agy` `gemini-4-carbon-high` | `0ac33025-bb2b-442b-a00f-df42e903c0f0` | Stalled at step 73 (7+ min) during bytecode inspection; cancelled cleanly |
| Round 1 (attempt 1) | Seat 2 resume / Seat 3 | `8bcca139-...` (past 250K tokens) / `agy` `gemini-4-carbon-medium` (`0559af15-671e-4f35-8bbd-e3e896b17a78`) | see left | Hit provider output stops / stalled after CSS read; both cancelled cleanly |
| Round 1 (completed) | Seat 2b | Google `agy` `gemini-4-hydrogen-medium` | `ca7e546b-60e5-4900-8a1d-524ce7f5815f` | Completed (exit 0, 42 s): resolved Tensions A–E + a11y/IME/logo audit |
| Round 1 (completed) | Seat 3b | Google `agy` `gemini-4-neon-medium` | `8348462f-956b-429f-9be3-ee4a35bed9f0` | Completed (exit 0, 1m 21 s): adversarial review catching sticky focus tooltip, dissolve height-collapse, synchronous live DOM read before blur, and `wasPressed` transition seeding |

- **Settled by inspection & Round 1 adjudication:**
  - Spatial SDK `0.15.0` bytecode inspection (`IsdkDefaultCursorSystem`, `PanelConfigOptions`, `SceneMaterial`, `SceneMesh`): cursor (`cursor_unified_morph`, `cursor_morph`, `pointerlaser`) renders in `SortOrder.TRANSLUCENT`, `DepthWrite.DISABLE`, `renderOrder = 0`; floating `PREMULTIPLIED` panel also used `TRANSLUCENT`/`renderOrder = 0`, causing center-distance sorting to hide the cursor dot behind off-center bubbles/buttons. Fix: keep panel in `TRANSLUCENT` (not `PREPROCESS`, which draws behind opaque 3D meshes) and apply `@OptIn(SpatialSDKExperimentalAPI::class)` `SceneMaterial.setRenderOrder(-10)` via both a `PanelConfigOptions.sceneMeshCreator` wrapper (survives `reshape()`) and `panelSetupWithRootView`, plus `renderOrder = -20` on Infie's translucent `GLB_Tail` and fade materials.
  - Real-device GLB fade bug root cause: `SceneObject.getMaterials()` wraps native handles with `SceneMaterial(long handle)` leaving `.texture == null` (explaining Session 6's `usable=false` fallback). Fix: resolve materials by glTF name via `SceneMesh.getMaterialName(index)` (`GLB_Eyes`, `GLB_Core`, `GLB_Silver`, `GLB_Tail`) with index fallback, toggling `SortOrder.TRANSLUCENT`/`BlendMode.TRANSLUCENT`/`DepthWrite.DISABLE`/`renderOrder = -20` while `opacity < 1f` and restoring `OPAQUE`/`DepthWrite.ENABLE`/`renderOrder = 0` at `opacity >= 1f`, plus deferring `Visible(true)` at entrance start until opacity 0 applies.
  - Unify BOTH `HostLayout.LESSON` and `HostLayout.HOME` onto the single `R.id.spatial_host_messages` floating surface (`0.58 × 0.54 m`, `441 × 410 dp` at `760 dp/m`, `EXPERIENCE_YAW_RAD = 18°`, `3.40° >= 2°` clear gap from Infie at `-15°`), keeping `R.id.spatial_host_panel` exclusively for Sign-In. Skipping transform/yaw-follower reset on `LESSON → HOME` guarantees zero jump, flicker, or history loss.
  - Render `stagedPromptId`, `logoVisible`, and `showContinueSlot` synchronously during render and keep ONE unified `renderList` with stable `key={msg.id}` across active and dissolving items so `[role="log"]` never emits duplicate screen-reader announcements.

### What changed (all 12 items)
1. **Cursor ray dot over bubbles & buttons (`SpatialHostActivity.kt`, `SpatialHostLogic.kt`):** Added `PANEL_MESH_RENDER_ORDER = -10` and `INFIE_TRANSLUCENT_RENDER_ORDER = -20`. Applied `setRenderOrder(-10)` on `spatial_host_messages` materials and `spatial_host_panel` translucent/additive glass materials via `PanelConfigOptions.sceneMeshCreator` and `panelSetupWithRootView`, logging `panel_render_order`.
2. **Reduced motion control + accessible tooltip + Sign-In toggle (`panel.tsx`, `panel.css`):** Identified Sparkles/Pause toggle as Reduce motion (`aria-label="Reduce motion"`, `aria-pressed`, `aria-describedby` linked to custom `role="tooltip"` with `pointer-events: none`). Tooltip opens on `:hover` and `:focus-visible` (never sticky after click; dismisses on click/`Escape`). Added identical live control to the top-right corner of Sign-In before entrance starts; honors Android `ANIMATOR_DURATION_SCALE` when `MotionPreference.SYSTEM`.
3. **Explicit `replay` boolean & hidden Exit tutorial (`SpatialHostLogic.kt`, `panel.tsx`):** `MeetInfieState.replay` ALWAYS starts `false` on sign-in regardless of stored `COMPLETED`/`SKIPPED` status and becomes `true` ONLY via `startReplay()`. `skip()` (`onboarding.skip`) is accepted ONLY when `replay == true`. `"Exit tutorial"` renders ONLY when `experience.replay === true` and is hidden in normal sign-in flow. Level 1 still awarded once via `persisted.status`.
4. **Exact inserted copy after greeting (`meetInfie.ts`, `SpatialHostLogic.kt`):** Added `"teach"` step immediately after `"intro"` with exact copy: `"I'm going to teach you how to use this VR experience and build projects in a whole new way."`
5. **Exact session notice copy (`meetInfie.ts`, `panel.tsx`):** Updated chat notice to exact string: `"Messages are kept for this session only."`
6. **3-message rolling retention, dissolve on 4th, zero clipping (`SpatialHostLogic.kt`, `panel.tsx`, `panel.css`):** Host-authoritative chronological `BoundedChatState` (`role: "assistant" | "user"` + optional `stepId`, monotonic `id`). Unified `0.58 × 0.54 m` (`441 × 410 dp`) surface retains up to 3 active messages; when a 4th arrives, oldest marks `data-dissolving="true"` (`aria-hidden="true"`, smooth CSS height/opacity collapse over `220 ms`, instant in reduced motion) with `flex: 1; min-height: 0; overflow-y: auto` + `overflow-wrap: anywhere` so neither top/header clipping nor oversized-message overflow occurs and all text stays high-contrast readable.
7. **Chat step without Back + persistent composer (`SpatialHostLogic.kt`, `meetInfie.ts`, `panel.tsx`):** Removed `Back` on `"chat"` and `"enter-home"` (`back()` permitted only on `"teach"` and `"targeting"`, popping the undone step's assistant line cleanly). `<HomeChatComposer>` mounts on `"chat"` and remains visible and stationary through `"enter-home"` and `HOME` (`acceptsChat()` allows `"chat"`, `"enter-home"`, and `HOME`; focus/draft preserved across `chat → enter-home → HOME`).
8. **Single floating bottom control panel & system recenter (`SpatialHostActivity.kt`, `SpatialHostLogic.kt`, `panel.tsx`, `panel.css`):** Removed top headers, step counter (`Meet Infie · N of M`), on-screen `Recenter` button everywhere (including Sign-In), and EVERY visible/accessible `"Home"` chrome label (final step button is `"Continue"`, not `"Enter Home"`). Tutorial and Home share the exact same `.floating-controls` bottom bar.
   - **System Recenter Verification:** Native `VrActivity.onRecenter(true)` routes Quest Meta-button long-press and right-hand palm Meta pinch-hold directly to `recenterRequested.set(true)` -> `placeInFrontOfViewer("recenter")`, updating `stageAnchor` across `SIGN_IN`, `ENTRANCE`, `LESSON`, and `HOME` (including mid-entrance without resetting `infieClockStart`) and respecting user position + head orientation; `onRecenter(false)` triggers `recoverRequested`. **Conclusion:** an on-screen Recenter button is NOT needed.
9. **Removed grabbing/moving windows step (`SpatialHostLogic.kt`, `meetInfie.ts`, `contracts.ts`):** Deleted `"windows"` step and `WINDOWS_LINE` completely. Steps are now `["intro", "teach", "targeting", "chat", "enter-home"]`.
10. **Far-away swirling approach + shorter magical 360° orbit + GLB fade fix (`SpatialHostLogic.kt`, `SpatialHostActivity.kt`):**
    - Continuous C¹ `TUTORIAL` entrance (`8.4 s` total vs old `14 s`): starts `5.0 m` away (`+0.25 m` above anchor), fades `0 → 1` over `0..1.0 s` while swirling inward (`APPROACH_S = 2.4f`, exact tangential velocity continuity into orbit entry), flows seamlessly into shortened `-375°` full 360° orbit (`ORBIT_S = 5.8f`, Hermite `k = 0.50f`, peak `~1.16 m/s`, `>= 0.5 m` head clearance enforced by `keepClearOfHead`), settles over `0.2 s`.
    - `REPLAY` entrance: `0.6 s` glide + `1.4 s` swirl + `5.8 s` orbit + `0.2 s` settle (`8.0 s`).
    - Reduced motion: `1.0 s` instant at landing, `opacity = 1f`, zero flight/bob.
    - Fixed `infieMaterials()` via `SceneMesh.getMaterialName(index)` + `Visible(true)` gating until opacity 0 applies.
11. **Microphone ownership & composition-safe Send (`HomeChatComposer.tsx`, `panel.tsx`, `SpatialHostActivity.kt`):**
    - **Actual ownership audit:** App declares ZERO `RECORD_AUDIO` permission and owns no microphone/speech recognizer. Real Quest logcat (`generated/quest-meet-infie/s6-device-logcat.txt`, lines 688–695) proves voice dictation is Horizon OS system keyboard dictation (`oculus.software.overlay_keyboard`).
    - **Implemented:** `HomeChatComposer` gains optional backward-compatible `inputRef` / `onSubmitLiveValue` props (desktop unaffected); `panel.tsx` tracks `onCompositionStart`/`onCompositionEnd`, ignores `Enter` during active composition, reads live `inputRef.current.value` synchronously *before* blur, guards against duplicate submit (450 ms window), clears/blurs focus, and `SpatialHostActivity` handles `PanelCommand.Submit` via `hideSoftKeyboard()` + `PanelWebView.endEditing()` (releasing held focus loss without `restartInput()`).
    - **Honest OS limitation:** Horizon OS owns the overlay keyboard's microphone and offers no supported Android/Spatial SDK API for an app WebView to force-mute or stop system keyboard dictation beyond dismissing IME / ending `InputConnection`.
    - **Future voice feasibility assessment (NOT implemented now):**
      - *Controller-trigger push-to-talk (recommended future option):* Request `android.permission.RECORD_AUDIO` only on user opt-in, bind a dedicated hold button (e.g., grip/trigger when not targeting UI) in `SpatialHostActivity` to capture PCM via `AudioRecord` into an authorized STT backend or on-device recognizer, and terminate capture deterministically on release or Send. Gives clear Horizon OS mic privacy UX, deterministic stop-on-Send, low battery overhead, and straightforward Horizon Store privacy review.
      - *Always-on microphone (not recommended):* Keeps the Horizon OS orange mic indicator persistently active, burns Quest battery on continuous DSP/VAD/wake-word listening, risks false triggers from room audio, and adds steep Meta Horizon Store privacy/VRC scrutiny.
12. **Seamless final transition to Home (`SpatialHostLogic.kt`, `panel.tsx`, `panel.css`):**
    - Pressing `Continue` (or `A`) on `"enter-home"` stays on the exact same `Surface.MESSAGES` entity, size, DOM, and message history (preserving input draft); awards level 1 once; appends `"And now we're Home"` (`home-arrived`) and `"Ask me anything, or open a project to get started."` (`home-prompt`).
    - Choreography: `"And now we're Home"` displays immediately → at `320 ms` (`0 ms` reduced motion) `i2` logo (`InfinityIcon` + `i2`, NO `"Home"` word) appears in bottom control panel and `Continue` smoothly shrinks/fades upward into the stationary promoted `Send` button → at `700 ms` (`0 ms` reduced motion) `"Ask me anything, or open a project to get started."` appears as a new message (not a static preexisting greeting).
    - Explicit replay `Exit tutorial` transitions quietly without `"And now we're Home"`, reveals `i2` logo, morphs `Continue` out, and appends `"Ask me anything..."` only if not already latest.
    - `ContinueButtonGate` seeds `wasPressed` across layout/mode transitions so held `A` never auto-fires.

### Commands and results (2026-12-08)
- **Prototype (`apps/i2-ide-prototype`):**
  - `npm run build:spatial`: PASS (`dist-spatial-panel/assets/index-CGeB4iGI.js`, 1.10 s; zero TS errors in `src/spatial/` or `HomeChatComposer.tsx`).
  - `npm run build`: PASS (full desktop prototype non-regression, 3.52 s).
  - `node --test scripts/__tests__/spatial-panel.test.mjs`: **4/4 PASS** (0 failures, 0 page errors, 0 masked-alpha offenders, 0 duplicate live-region announcements). Covers Sign-In Reduce motion toggle + top-right bounding-box + hover/focus-visible tooltip + click/Escape dismiss, explicit replay `Exit tutorial` gating, all 5 exact steps (`intro`, `teach`, `targeting`, `chat`, `enter-home`, no `windows`), 3-message rolling retention + dissolve on 4th + zero clipping, Chat step without Back + persistent composer/draft, composition-safe Send + duplicate guard, unified bottom control panel with zero step counter / zero Recenter / zero `"Home"` chrome, and seamless `And now we're Home` → `i2` logo + Continue→Send morph → `Ask me anything...` choreography.
  - **Desktop Chrome visual renders** (`generated/quest-meet-infie/s7-renders/01..08`, all visually inspected): Sign-In + tooltip (`01`), intro (`02`), teach (`03`), targeting (`04`), chat (`05`), enter-home (`06`), seamless Home (`07`), explicit replay with `Exit tutorial` (`08`). Caught and fixed a CSS specificity bug where Sign-In `.motion-control` overlapped the `i2` logo; re-rendered and verified clean.
- **Companion (`apps/i2-companion`):**
  - `npm run typecheck`: PASS (0 errors).
  - `npm run test:unit`: **35/35 PASS** (including updated `tests/quest-spatial-host.test.ts` contract + native guards).
  - `npm run lint`: PASS (0 errors, 10 existing warnings; Prettier 100% clean).
  - `npm run expo-doctor`: **21/21 PASS**.
  - `npm run build:web`: PASS (phone/web Expo Router bundle export non-regression).
- **Quest Android & Native:**
  - `QUEST_BUILD=1 EXPO_NO_GIT_STATUS=1 npx expo prebuild --platform android --no-install`: PASS (sources synced).
  - `.\gradlew.bat :app:testSpatialhostUnitTest :app:assembleSpatialhost -I ..\tools\quest\short-cmake.gradle`: **BUILD SUCCESSFUL** (1m 11s), JVM JUnit **25/25 PASS** (0 failures, 0 errors).
  - APK `apps/i2-companion/android/app/build/outputs/apk/spatialhost/app-spatialhost.apk`: **196,938,804 B**, SHA-256 `fc337daaef1eed0f3d73a40d4b87c141ee391b88a060c777f4f7eae397c24efb`. Verified ZIP contents include `assets/infie/infie-mist.glb` and `assets/spatial-panel/assets/index-CGeB4iGI.js` (`index-BKcKLbPy.css`), with zero `assets/homeproof/` files.
- **Legacy / Phone:**
  - `.\gradlew.bat :app:compileHomeproofKotlin -I ..\tools\quest\short-cmake.gradle`: **BUILD SUCCESSFUL** (33 s; Expo Router Android bundle + Home Proof manifest + Kotlin compile).
  - Clean non-Quest Android phone APK (`:app:assembleDebug` via `--clean`) was not rerun to preserve `F:` free space (`3.56 GB` free); phone/non-Quest source code is untouched and verified by `test:unit` (35/35) and `build:web`.
- **Hygiene:**
  - `git diff --check`: clean (exit 0).
  - `mds doctor --fast apps/i2-companion`: **95/100 | 0 errors | 1 existing warning**.
  - `mds doctor --fast apps/i2-ide-prototype`: **65/100 | 0 errors | 7 existing warnings**.

### Device evidence (Session 7)
- Quest 3S was **not attached over USB/ADB** during Session 7 (`adb devices -l` returned an empty device list on repeated checks; `metavr` CLI is not on `PATH`).
- **The new APK (`fc337daa...`) has NOT been installed onto the Quest 3S yet, and no worn-headset screenshot, logcat, or interaction exists for this build.**
- To install while preserving all app data and settings once Quest 3S is connected:
  ```powershell
  & "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r apps/i2-companion/android/app/build/outputs/apk/spatialhost/app-spatialhost.apk
  ```

### Unverified on the headset (pending next worn test)
1. **Cursor ray dot over bubbles & buttons (`#1`):** Verify the Quest controller/hand cursor dot renders cleanly ON TOP of every bubble, input field, and bottom-bar button (logcat `panel_render_order ... order=-10`).
2. **Sign-In Reduce motion toggle & hover/focus tooltip (`#2`):** Verify Sparkles/Pause toggle in top-right of Sign-In opens tooltip on ray hover, toggles cleanly before entrance begins, and honors Android `ANIMATOR_DURATION_SCALE`.
3. **GLB fade & far-away swirl + 5.8 s 360° orbit (`#10`):** Verify logcat `infie_fade_materials count=4 usable=true` (no 1-frame full-opacity pop), smooth fade from 5 m away while swirling inward, smooth C¹ handoff into the shorter 360° orbit around the player, head clearance, and comfortable speed; also verify reduced-motion 1 s instant landing.
4. **Live system Meta-button / palm-pinch recenter (`#8`):** Verify walking/turning and long-pressing Meta button (or right palm Meta pinch) repositions Sign-In, mid-entrance flight, tutorial, and Home cleanly in front of the player without needing an on-screen Recenter button.
5. **Horizon OS keyboard dictation on Send (`#11`):** Verify tapping Send dismisses the soft keyboard, submits final dictated text cleanly without dropped words or duplicate sends, and observe whether Horizon OS keeps or releases its overlay keyboard mic after `hideSoftKeyboard()` + `endEditing()`.
6. **Unified 3-message rolling chat, dissolve animation, and seamless Home morph (`#3–#7, #9, #12`):** Verify no `Exit tutorial` on normal sign-in, `Exit tutorial` visible on explicit Replay, exact copy on all 5 steps (no windows step), smooth 4th-message dissolve with zero top clipping, persistent composer from `chat` through Home, and `"And now we're Home"` → `i2` logo + Continue→Send morph → `"Ask me anything, or open a project to get started."` with zero jump or flicker.

### Limitations
- **Same-family PPP:** Session 7 planning seats were all Google Antigravity Gemini models because Anthropic Claude hit its 5-hour usage limit and no third provider was authorized.
- **Horizon OS dictation microphone boundary:** Because dictation is owned by Horizon OS's system overlay keyboard (`oculus.software.overlay_keyboard`), the app cannot force-mute the OS mic through a supported API beyond dismissing IME and ending the WebView `InputConnection`. True deterministic stop-on-Send mic control requires future app-owned capture (recommended: controller-trigger push-to-talk).
- **No Quest device attached during Session 7:** APK is built and locally verified; live headset install and visual/interaction sign-off are still pending.

### Commit and PR (Session 7)
- Committed on `feat/quest-meet-infie` (`99fd413`) above `a6deadd`, pushed to `origin`, and draft PR #97 updated. Not merged or published.

---

## Session 8 (2026-12-08): Infie Material Restoration & Independent Centered Curved Tap-Friendly Control Bar

- **Owner:** Google Antigravity Gemini 4 Neon (`agy`), accountable JamSession owner and sole writer in `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/mrdj-dev-suite-quest-meet-infie` (`HEAD` at start: `99fd41305a121b18af6259023930fe9bfefc7724`).
- **Provider compliance:** Strictly **Anthropic Claude** and **Google Antigravity Gemini** models only; **zero OpenAI, Grok, or other providers; zero `--failover`**. Only task-relevant Quest Meet Infie source files and the 3 user-supplied PNG screenshots were shared with planning seats (zero secrets, credentials, `.env` files, or unrelated private data).
- **Workspace contract verified:** `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/project/mds.workspace.json` (`schemaVersion: 1`, `worktreePrefix: "mrdj-dev-suite-"`). Non-app artifacts stored under `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/generated/quest-meet-infie/` (`s8-inspect/`, `s8-ppp/`, `s8-renders/`).

### Root-Cause Evidence (User-Reported Regressions from `99fd413`)
1. **Why Infie became solid opaque bright teal in `99fd413` (binary-proven from `libMetaSpatialSDK.so` + `infie-mist.glb`):**
   - `apps/i2-companion/assets/infie/infie-mist.glb` (`1,341,364 B`, SHA-256 `A1448EA483302FC32A9A58F6D6A8863B05483D5C103BB5C67556B79D9F8273B4`) is unchanged since `5141761`. Its `GLB_Tail` material (`alphaMode: BLEND`) carries `Infie_MistOpacity.png` (256×256 RGBA: RGB=255 everywhere, alpha min=0, max=135/255=53%, avg=20.3/255=8%) for wispy mist translucency across all 5 `Tail_Wisp_*` meshes.
   - Pre-`99fd413` (`a6deadd`), `infieMaterials()` checked `materials[3].texture != null`, which was always false on native handle wrappers, so Infie's GLB materials were never mutated.
   - `99fd413` switched to `SceneMesh.getMaterialName(index)`, causing `applyInfieOpacity()` to run `material.setAlbedoColor(Color.valueOf(r, g, b, a))` on all 4 materials even at `opacity = 1f`.
   - ARM64 disassembly of `GraphicsHSR::SceneMaterialSetAlbedoColor` (`0x0114d83c` in `libMetaSpatialSDK.so`) proved `setAlbedoColor` creates a **1×1 solid sRGB texture (`Format 43`)** and calls `MaterialInstance::setTexture("albedo", solid1x1)` — **permanently replacing and destroying `Infie_MistOpacity.png`** on `GLB_Tail` and squaring/gamma-darkening diffuse albedo (`sRGB_to_linear(baseColorFactor) * baseColorFactor`) on all 4 materials while leaving flat `emissiveFactor` unattenuated.
   - Additionally, `SceneMaterialSetSortOrder` (`0x01151140`) and `SceneMaterialSetRenderOrder` (`0x01151170`) both write the same `setRenderOrderOffset(int8)` vtable slot (`+0x70`), where Meta Spatial SDK 0.15.0 documents valid `renderOrder` values as `-3..+3` (`99fd413` passed `-10` and `-20`).
   - Binary string inspection of `libMetaSpatialSDK.so` also proved `KHR_materials_emissive_strength` / `emissiveStrength` occurs **0 times** in SDK 0.15.0 (only `KHR_materials_unlit`, `KHR_texture_transform`, `KHR_materials_pbrSpecularGlossiness` are parsed), so native GLB emissive uses raw glTF `emissiveFactor` directly.
2. **Native Curved Panel + Real Direct Hand Poke Proof (Meta Spatial SDK 0.15.0 + ISDK):**
   - Verified via `metavr --allow-tls-interception docs`, `javap` on 0.15.0 API jars, and ARM64 disassembly of `TriangleRenderMesh::makeCylinderSurface` (`0x01868044`), `SceneMeshCreateCylinderSurfaceWithMaterial` (`0x01157b58`), and `libMetaSpatialSDKIsdk.so` (`AetherCurvedPanel`, `CurvedPanelCompositeSurface`, `CylinderSurface`, `PokeInteractor`, `PokeInteractable`, `PokeLimitedHand`):
     - `CylinderShapeOptions(radius, width, height)` with `PanelShapeType.CYLINDER` natively wires `IsdkPanelDimensions` + `IsdkCurvedPanel` (`fieldOfView = width / (2*PI*radius) * 360f`) for both real direct hand touch/poke (with finger touch-limiting) and controller rays.
     - Both the visual mesh and ISDK's `CylinderSurface` (`byte #512 == 0`, `NormalFacing::Inward`) share the exact same entity-local frame: cylinder axis at `(0, 0, 0)`, concave arc midpoint (`u = 0.5`) at `(0, 0, +R)` facing local `-Z`, matching flat quads' `u/v` UV direction and CCW winding identically. Placing `entityOrigin = surfaceCenter + frontDir * R` with `Quaternion.fromDirection(-frontDir.x, -frontDir.y, -frontDir.z)` positions the visible & pokeable arc midpoint cleanly at `surfaceCenter` tilted upward toward the viewer's eyes.
     - `PanelShapeConfig.cylinderMeshCreator` bytecode ignores `includeGlass = false` and attaches a translucent `Color(1,1,1,0.8f)` backplate material; overriding `sceneMeshCreator` to call `SceneMesh.cylinderSurface(r, height, arcFraction, contentMat, null)` while preserving `PanelShapeType.CYLINDER` cleanly eliminates that white shell.

### Cross-Family Ping-Pong Planning (PPP) Log (Session 8)
Genuine cross-family PPP (Anthropic Claude + Google Antigravity Gemini) completed cleanly with verified read-only integrity before and after both rounds (`HEAD = 99fd41305a121b18af6259023930fe9bfefc7724`, `git write-tree = 27c5da7b128bc70d4739a0f7706b0568de0a4481`, clean tree). Artifacts in `F:/SoftwareDev/mrdj-dev-suite-i2Workspace/generated/quest-meet-infie/s8-ppp/` (`round-0-brief.md`, `r0-owner-neon.md`, `r0-claude.txt`, `r0-hydrogen.txt`, `candidate-r1.md`, `r1-claude.txt`, `r1-hydrogen.txt`, `final-plan.md`).

| Seat | Provider / Model / Effort | Session ID | Round 0 | Round 1 |
|---|---|---|---|---|
| Owner | Google `agy` Gemini 4 Neon (this session, sole writer) | `648b48c8-9b2a-4452-bcb2-48d74522bc05` | `r0-owner-neon.md` (written before reading external seats) | `candidate-r1.md`, `final-plan.md` |
| Seat A (Anthropic) | `claude` / `claude-opus-5-5` / `high` (`read`) | `95e51072-10b3-48a7-8c49-97898bad7f78` | `r0-claude.txt` (exit 0) | `r1-claude.txt` (exit 0) |
| Seat B (Google) | `agy` / `gemini-4-hydrogen-xhigh` / `xhigh` (`edit` transport, strict read-only prompt) | `f3ec7fdf-1e36-4b1f-804c-6f5433493540` | `r0-hydrogen.txt` (exit 0) | `r1-hydrogen.txt` (exit 0) |

Key defects caught and resolved by cross-family PPP before a single line of code was written:
1. **Anthropic Claude Opus 5.5:** Proved `KHR_materials_emissive_strength` has 0 occurrences in `libMetaSpatialSDK.so` (preventing 3.2× over-bright eyes on fade restore); recommended leaving `GLB_Tail` blend/depth/sort/order completely untouched, keeping `DepthWrite.ENABLE` on fading opaque parts, strict name-only material resolution, scale-ramp fallback, `source: "tap"` bypass for `isEditingText()` on cross-surface `Continue`, thread-safe `AtomicBoolean` + `acceptTap` on `ContinueButtonGate`, fixed-to-`stageAnchor` controls (no finger-drift yaw-follow), and checking raised curved wingtip edge clearance (`sagitta * sin(pitch)`).
2. **Google Gemini 4 Hydrogen XHigh:** Proved from `PanelShapeConfig.cylinderMeshCreator` bytecode that SDK 0.15.0 ignores `includeGlass = false` and attaches a `0.8f` white backplate unless `SceneMesh.cylinderSurface(..., null)` is used directly; verified 1:1 UV/handedness alignment between `makeCylinderSurface`, `addBox`, and ISDK `CylinderSurface::calculateHitUv`; caught `onPause` UI-thread material race and unconditional fallback `Scale` restoration; caught `486 px` horizontal overflow with `54 px` buttons and `placement="left"` tooltip overlap -> converged on `560 × 94 px` (`1 px = 1 mm`) with self-labelled `Motion`/`Calm` tap button; caught `recoverPanelIfOutOfView` `+18°` Messages bias -> switched to centered `stageAnchor.position`; verified `PanelDisplayBase.dispatchEvent` shared `imm.isAcceptingText()` drop behavior so `Select` observer dismisses IME cleanly while truthfully documenting the 2-tap first interaction if OS marks `imm.isAcceptingText() == true`.

### Summary of Changes (Session 8)
- **Plugin (`apps/i2-companion/tools/quest/with-quest-spatial-host.cjs`):** Added `'spatial_host_controls'` to `SPATIAL_HOST_PANEL_IDS`.
- **Native Logic (`apps/i2-companion/tools/quest/spatialhost/SpatialHostLogic.kt`):**
  - Replaced `InfieMaterials` with raw glTF linear constants (`baseColorFactor` + raw `emissiveFactor`), strict `specByName` resolution, pure `planFade()` (zero-touch `NoOp` steady state, UBO-only fade preserving `albedoSampler` / `Infie_MistOpacity.png`, `GLB_Tail` blend/depth/order never mutated, exact raw restoration at `opacity >= 1f`), and `fallbackScale()` ramp.
  - Clamped `PANEL_MESH_RENDER_ORDER = -1` (valid `-3..+3`, below ISDK cursor `0`); trimmed `MESSAGES_HEIGHT_M = 0.46f`.
  - Added `CurvedPanelPlacement` + `StageLayout.controls(anchor)` (`0.56 × 0.094 m`, `R = 0.80 m`, `40.1°` arc, `4.85 cm` sagitta, `0.50 m` reach, `0.30 m` below eye, `24°` upward tilt, exact `surfacePoint(u, v)` evaluator), `HostLayout.showsControls`, `PanelCommand.OnboardingContinue` / `OnboardingRevealed`, `PanelProtocol.CONTINUE_TAP_INPUT` / `revealStateJson`, and `ContinueButtonGate.acceptTap()`.
- **Native Activity (`apps/i2-companion/tools/quest/spatialhost/SpatialHostActivity.kt`):**
  - Deleted every `setAlbedoColor` call; wired runtime `getAttributeIndex` probing (`albedoFactor`, `emissiveFactor`, `alphaParams`/`minAlphaAlphaCutoff`) + `InfieMaterials.planFade` + unconditional `setInfieScale` restoration on the system thread only.
  - Added `Surface.CONTROLS`, `FloatingControlsPanelSettings` (`CylinderShapeOptions`, `PanelShapeType.CYLINDER`, `SceneMesh.cylinderSurface(..., null)`, `AlphaMode.PREMULTIPLIED`, `ButtonA` excluded), `controlsEntity` anchored stably to `stageAnchor`, `IsdkSystem.setPanelCollisionPriority(controls, 1f)`, `IsdkSystem.registerInteractableObserver(controls)` (Select-only IME dismissal preserving draft, unregistered in `onDestroy`), `IsdkCurvedPanel.fieldOfView` telemetry in `reportDeviceModels()`, `stageAnchor.position` out-of-view recovery, and shared `continueTapRequested` + `revealedMessageId` cross-surface sync.
- **Spatial Web Panel (`apps/i2-ide-prototype/src/spatial/{contracts.ts,panel.tsx,panel.css}`):**
  - Added `onboarding.continue`, `onboarding.revealed`, `state.reveal`, and `input.continue` `source?: "tap"` validation.
  - Removed `.floating-controls` from `SURFACE === "messages"`; added `SURFACE === "controls"` rendering `<FloatingControlsBar>` inside a sleek opaque rounded pill (`.controls-dock`, `560 × 94 px` at `1 px = 1 mm`, `>= 58 mm` tall pill buttons, tactile hover/active/focus states, self-labelled `Motion`/`Calm` tap toggle, centered when no left buttons, synchronized `useHomeChoreography` across both surfaces).
- **Targeted Tests (`SpatialHostLogicTest.kt`, `quest-spatial-host.test.ts`, `spatial-panel.test.mjs`):**
  - Added JVM tests for Infie fade/restore/zero-touch/fallback/raw-emissive, full 3D & angular edge-clearance across `(u, v)` on the tilted concave bar vs Infie and Messages across multiple headings/recenters, `HostLayout.showsControls`, and shared `ContinueButtonGate` tap+A debounce.
  - Added contract/native guards enforcing zero `setAlbedoColor` calls, valid `-1` render order, `spatial_host_controls` ID, `CylinderShapeOptions` + `SceneMesh.cylinderSurface(..., null)`, `IsdkCurvedPanel`, `registerInteractableObserver`, and new wire contracts.
  - Upgraded `spatial-panel.test.mjs` to a dual-surface (`messages` + `controls`) shared-host Playwright integration suite verifying detached controls, `>= 54 mm` tap targets, zero overflow/clipping, `maskedAlphaOffenders == []`, cross-surface reveal sync, simultaneous tap+A debounce, typing/IME draft continuity when tapping controls `Continue`, seamless Home transition, and explicit Replay.

### Commands and Results (Session 8, 2026-12-08)
- **Prototype (`apps/i2-ide-prototype`):**
  - `npm run build:spatial`: PASS (`dist-spatial-panel/assets/index-BeWzX9Y7.js`, `index-BaRlsu9n.css`, 1.43 s).
  - `node --test scripts/__tests__/spatial-panel.test.mjs` (with `SPATIAL_SHOT_DIR=.../generated/quest-meet-infie/s8-renders`): **4/4 PASS** (0 page errors, 0 masked-alpha offenders). Visual PNGs (`01..08`, both `messages` and `controls`) visually inspected — zero clipping/overflow even in worst-case 4-button Replay state.
  - `npm run build`: PASS (desktop non-regression, 3.59 s).
- **Companion (`apps/i2-companion`):**
  - `npm run typecheck`: PASS (0 errors).
  - `npm run test:unit`: **35/35 PASS**.
  - `npm run lint`: PASS (0 errors, 10 pre-existing warnings; Prettier 100% clean).
  - `npm run expo-doctor`: **21/21 PASS**.
  - `npm run build:web`: PASS (phone/web non-regression).
- **Quest Android & Native:**
  - `QUEST_BUILD=1 EXPO_NO_GIT_STATUS=1 npx expo prebuild --platform android --no-install`: PASS.
  - `.\gradlew.bat :app:testSpatialhostUnitTest :app:assembleSpatialhost :app:compileHomeproofKotlin -I ..\tools\quest\short-cmake.gradle`: **BUILD SUCCESSFUL** (2m 27s); JUnit **26/26 PASS** (`0 skipped, 0 failures, 0 errors`).
  - APK: `apps/i2-companion/android/app/build/outputs/apk/spatialhost/app-spatialhost.apk` (`196,956,216 B`, SHA-256 `E9F4D47773068A13B271B8698C8D15CFF39321ED15264370B4B908BAEC187B11`). Verified `assets/infie/infie-mist.glb` SHA-256 (`A1448EA483302FC32A9A58F6D6A8863B05483D5C103BB5C67556B79D9F8273B4`) is byte-identical to source, updated `assets/spatial-panel/` bundle present, zero `homeproof` leakage. `F:` free space after build: `3.31 GB`.
- **Hygiene:**
  - `git diff --check`: PASS (exit 0).
  - `mds doctor --fast apps/i2-companion`: **95/100 | 0 errors | 1 existing warning**.
  - `mds doctor --fast apps/i2-ide-prototype`: **65/100 | 0 errors | 7 existing warnings**.

### Device Evidence & Exact Installation State (Session 8)
- Connected Quest 3S (`3487C10J3706TQ`, `panther`, Android 14 / SDK 34) verified asleep/off-head (`mWakefulness=Asleep`, `mHoldingDisplaySuspendBlocker=false`), no other app interrupted.
- Upgrade-installed via `adb -s 3487C10J3706TQ install -r apps/i2-companion/android/app/build/outputs/apk/spatialhost/app-spatialhost.apk` -> **`Performing Streamed Install / Success` (exit 0)**.
- Post-install verification on device:
  - Installed APK path: `/data/app/~~QUopX5OsEl9wnxVmomzTxA==/com.mrdj.i2companion.spatial-lgdbEece1JRlv8guYFoqVg==/base.apk`
  - Installed APK SHA-256: `e9f4d47773068a13b271b8698c8d15cff39321ed15264370b4b908baec187b11` (exact match).
  - `shared_prefs/i2_spatial_host.xml` preserved intact (`schema=1`, `meet_infie_status=completed`, `reduced_motion=motion`, `meet_infie_level=1`).
  - App was **not** launched while asleep, and no other apps were force-stopped or cleared.

### Unverified on Worn Headset (Pending User Wearing Quest 3S)
Headless browser renders and JVM tests do **NOT** constitute worn-headset visual or ergonomic acceptance. The following must still be verified while wearing the Quest 3S:
1. **Infie's live visual fidelity & fade:** Confirm Infie's wispy translucent teal mist tail (`Infie_MistOpacity.png`), soft silver ribbons, core, eyes, lighting, and Idle animation look identical to pre-`99fd413`, and check logcat `infie_fade_materials` to confirm whether `albedoFactor`/`emissiveFactor`/`alphaParams` (or `minAlphaAlphaCutoff`) resolved (`usable=true`) or used the scale-ramp fallback (`usable=false`).
2. **Curved control bar visuals, UV orientation & ergonomics:** Confirm the `0.56 × 0.094 m` (`R = 0.80 m`, `40.1°` arc, `24°` upward pitch) control bar appears centered low in FOV, curves subtly concavely toward the player with non-mirrored left-to-right text and crisp premultiplied pill edges (no white backplate), and clears Infie and the `messages` panel comfortably without visual or physical collision.
3. **Real direct hand poke + controller ray interaction:** Put down controllers and poke every control (`Back`, `Exit tutorial`, `Motion`/`Calm`, `Continue`, `Replay Meet Infie`) directly with bare hands to verify ISDK `CurvedPanelCompositeSurface` + `PokeInteractable` + `PokeLimitedHand` feel accurate on the tilted cylinder (check `device_model_state` `controlsCurvedFov` and debug `panel_web_touch surface=CONTROLS` `x` coordinates for left-to-right poke hit accuracy).
4. **Live typing + OS voice dictation + control bar interaction:** Confirm tapping `Talk to Infie...`, speaking with the Quest overlay keyboard dictation mic, submitting, and poking the curved control bar while keyboard is open (`controls_select_dismissed_ime` log — note if Horizon OS reports Activity `imm.isAcceptingText() == true`, Tap 1 cleanly dismisses the soft keyboard preserving the draft and Tap 2 actuates the control).
5. **Live recenter, turning & full tutorial/Home flow:** Verify Meta-button / palm-pinch recenter repositions Infie, Messages, and Centered Curved Controls cleanly together across turns, and confirm seamless `LESSON -> HOME` choreography and explicit Replay.

### Commit and PR (Session 8)
- Committed on `feat/quest-meet-infie` above `99fd413`, pushed to `origin`, and draft PR #97 title and body updated. Not merged or published.

## Session 9 (2026-12-08): Home control bar inert after the tutorial; exact targeting copy

Owner: Anthropic Claude Opus 5.5 (user-authorized follow-up JamSession execution agent). The original coordinator stayed read-only.

### Custody
- The previous owner, Google Antigravity Gemini session `1b53a8fd-…` (agy.exe PID 42148), ended on a provider quota `429`. Before editing I verified that no agy, wrapper, or jamsession processes remained and that HEAD `7a51b85` was clean and equal to `origin/feat/quest-meet-infie`. A read-only pre-takeover note is in `generated/quest-meet-infie/s9-claude/pre-takeover-analysis.md`.
- Task data was shared only with user-authorized Anthropic Claude / Google Antigravity Gemini models. No secrets, credentials, or env-file contents were shared.

### User feedback
- "the control panel isn't clickable after the tutorial. none of the buttons work ... please get all this shit fixed so we can wrap up this PR"
- Exact copy: "Point at the glowing button and select it. When using hand tracking, a tap will also work."

### Root-cause findings
1. **The curved controls panel is the input regression.** Session 8 replaced the device-proven flat quad (S6 logs show ray and poke both delivered to flat panels) with an SDK-0.15.0 `CylinderShapeOptions` panel. That panel had a custom `SceneMesh.cylinderSurface` mesh creator, `IsdkCurvedPanel`, and `setPanelCollisionPriority(controls, 1f)`. In the 13:20 logcat, the controls WebView produced **zero** `panel_web_touch`/hover callbacks. *(Session 10 correction: this section originally said ISDK hit the controls entity. The logged hits are all on entity `…502`, which is most likely the messages panel because a MESSAGES hover followed 57 ms later. There is no evidence that ISDK ever hit the curved bar.)* The cylinder plus the collision priority was the only input-relevant change shared by both Session 8 regressions (inert Home bar, unreliable poke on "Select me"). The SDK and the web handlers are unchanged. The native `OnboardingReplay`/`ReducedMotion` handlers and the web `onClick` wiring are valid. Every Home button failing together therefore points to input delivery, not command handling.
2. **Why it surfaced "after the tutorial".** Controller A is polled natively and bypasses the panel pointer pipeline. The whole tutorial can be finished with A plus "Select me" on the messages surface without ever landing a working press on the controls panel. In Home, only panel presses remain (Replay, Motion/Calm), so the inert bar becomes visible there.
3. **The keyboard gate never really closed.** SDK 0.15.0 bytecode shows that the panel display's `dispatchEvent` returns early ("Software Keyboard was shown") while the activity `InputMethodManager.isAcceptingText()` is true. Every ray and poke press goes through `PanelInputListener.onInput` → `dispatchEvent`, and `onPointerEvent` only handles scroll. `hideSoftKeyboard()` hid the window and ended the Kotlin editing flag, but it never blurred the DOM field. A focused composer kept its `InputConnection`, so the Session 8 claim that "tap 1 dismisses the IME, tap 2 actuates" was not guaranteed. Whether the activity IMM reports panel fields on VirtualDisplay presentations is still unproven on device (see Unverified).

### Changes
- `SpatialHostActivity.kt` / `SpatialHostLogic.kt`:
  - The control bar is now a **flat quad panel** (`QuadShapeOptions(0.56 × 0.094 m)`). Its input, glass, alpha, and render-order config is identical to the messages panel. The mesh creator, `IsdkCurvedPanel`, and the collision-priority override were removed.
  - The bar keeps its size, centered low placement (0.50 m reach, 0.30 m below eye), and 24° upward tilt through `TiltedPanelPlacement` / `tiltedPanelPose`. `CurvedPanelPlacement`, `CONTROLS_RADIUS_M`, and the cylinder-axis entity origin are gone. The setup log now reports `shape=quad`.
  - `hideSoftKeyboard()` now also runs `BLUR_FOCUSED_FIELD_JS` on every page, blurring the focused input, textarea, or contenteditable field, and calls `clearFocus()`. This ends the WebView `InputConnection` while keeping the typed or dictated draft.
  - Debug-only diagnostics: `controls_pointer type= pointerType= u= v= distance=` for non-Move ISDK events on the bar, and `panel_click <surface> target=<label> disabled=` from injected DOM `pointerdown`/`click` listeners. Release builds log nothing.
  - `MeetInfieCopy.TARGETING_LINE` is the exact requested copy.
- `apps/i2-ide-prototype/src/spatial/meetInfie.ts`: `TARGET_LINE` is the exact requested copy.
- Kept: typing, OS voice dictation, reduced motion, replay, controller A, Infie's restored GLB materials, recenter, and the shared `ContinueButtonGate` and cross-surface bridge.
- **Tradeoff:** the subtle curve ("I think I'd like it slightly curved") was dropped in favor of the input path the device has already proven. The bar stays centered, low, and tilted toward the player. A curve can return once the SDK curved-panel input path is device-verified.

### Tests added (each fails when Home buttons are inert after the tutorial)
- Browser (`spatial-panel.test.mjs`): "every Home control bar button and the Select me target take physical ray (mouse) and hand (touch) presses after the tutorial, including a controls page initialized after the transition."
  - Uses real `mouse.click` (ray) and `touchscreen.tap` (hand) at the element's center after an `elementFromPoint`, disabled, `pointer-events`, and opacity check.
  - Walks the tutorial, checks the exact targeting copy, and taps Select me by hand.
  - Types a draft, then presses Continue on controls; editing ends and the draft survives.
  - In Home: Motion/Calm by hand and ray while the composer is being edited, then Send.
  - Closes the controls page and opens a **late** controls page. `panel.ready` gives Home state, and its buttons work.
  - Replay by hand, Exit tutorial by ray. Asserts that the controls surface posted `continue`, `reducedMotion`, `replay`, and `skip`.
  - The mock host now tracks in-flight snapshots (`settle()`), which also fixed two pre-existing races in the dual-surface test (logo count, Back count).
- Native source contract (`quest-spatial-host.test.ts`): "Home control bar presses route through the proven flat panel input path to the shared bridge". It covers:
  - controls and messages settings are both `QuadShapeOptions` with identical input/glass/alpha/render order; no cylinder, mesh creator, or collision priority
  - `tiltedPanelPose`
  - controls created via `createPanelView(context, Surface.CONTROLS)`
  - `i2Host` bridge, `replyProxy`, and `panel.ready` → publish snapshot + controls reveal
  - replay and ReducedMotion not surface-gated (ReducedMotion `needsSignedIn=false`)
  - `hideSoftKeyboard` blurs and clears focus; the Select observer calls it
  - debug diagnostics present
  - exact copy in both Kotlin and TypeScript, old copy absent
- JVM (`SpatialHostLogicTest.kt`):
  - `centeredFlatControlBarPoseTiltNonOverlapAndRecenterHoldAcrossHeadings` covers pitch, center, viewer-facing front, coplanar corners, width span, and clearance across headings.
  - `homeControlBarCommandsWorkAfterTheTutorialEnds` covers walk to end → complete → HOME (controls shown, experience mode `home`), parse/apply `prefs.reducedMotion` both ways, `onboarding.replay` → replay, `onboarding.skip` → Home, and replay again.
  - `targetingCopyIsTheExactRequestedHandTrackingLine`.
- **Negative controls** (both now restored and byte-verified):
  - With a CSS rule that makes the Home buttons click-through (`pointer-events:none`), the new browser test fails with `control must be pressable … clickThrough: true` (`negative-control-inert-home.log`).
  - With the Session 8 cylinder Activity restored, the native contract tests fail on `CylinderShapeOptions|…` and `shape = QuadShapeOptions(` (2 failing, `negative-control-cylinder-activity.log`).

### Commands and results (2026-12-08)
- Companion (`apps/i2-companion`):
  - `npm run test:unit`: **36/36 pass**.
  - `npm run typecheck`: pass.
  - `npm run lint`: 0 errors, 10 pre-existing warnings in untouched files (`infie-assets.ts`, `QuestCockpitScene.native.tsx`, `settings-screen.tsx`). Prettier is clean after formatting the test file.
  - `npm run expo-doctor`: **21/21 pass**.
- Prototype (`apps/i2-ide-prototype`):
  - `npm run build:spatial`: pass (`index-DtSyDu0r.js`, `index-BaRlsu9n.css`).
  - `npm run build`: pass.
  - `node --test scripts/__tests__/spatial-panel.test.mjs`: **5/5 pass**.
  - Full `npm test`: 163 pass / 4 fail. All failures are pre-existing and unrelated: `review-followup` R01–R15 source contracts, "diagnosed corrections", and What's Next "Scanning…" strict-mode locator. A clean HEAD `7a51b85` worktree (same node_modules and Playwright) fails 5, a superset of these (plus Experimemo acceptance), so this branch adds no regressions.
  - `npm run build:web` (companion; phone/web regression): pass.
- Quest Android:
  - `QUEST_BUILD=1 EXPO_NO_GIT_STATUS=1 npx expo prebuild --platform android --no-install`: pass. The generated `SpatialHostLogic.kt` is byte-identical to `tools/quest/spatialhost/SpatialHostLogic.kt`.
  - `.\gradlew.bat :app:testSpatialhostUnitTest :app:assembleSpatialhost :app:compileHomeproofKotlin -I ..\tools\quest\short-cmake.gradle`: **BUILD SUCCESSFUL in 2m 25s**. JUnit **28/28 pass** (0 skipped/failures/errors), including the three new tests. Log: `generated/quest-meet-infie/s9-claude/gradle-build.log`.
  - APK: `apps/i2-companion/android/app/build/outputs/apk/spatialhost/app-spatialhost.apk`, `196,956,192 B`, SHA-256 `85BE425EA414186E297917CF88054978EEAF7A511B64D0DCEF477FC8045E43DF`.
  - APK contents checked:
    - The panel bundle `assets/spatial-panel/assets/index-DtSyDu0r.js` is this session's build and contains the new copy, not the old one.
    - The app dex has the new `TARGETING_LINE` and `BLUR_FOCUSED_FIELD_JS`. `CylinderShapeOptions`/`IsdkCurvedPanel` strings appear only in the SDK's own dex.
    - `assets/infie/infie-mist.glb` is byte-identical to source (`a1448ea4…`).
    - No `homeproof` entries.
  - `F:` free space after the build: 3.6 GB.
- Hygiene:
  - `git diff --check`: exit 0.
  - `mds doctor --fast apps/i2-companion`: **95/100, 0 errors**, 1 existing warning (SEO).
  - `mds doctor --fast apps/i2-ide-prototype`: **65/100, 0 errors**, 7 existing warnings.

### Device install (Quest 3S `3487C10J3706TQ`)
- Preconditions: `mWakefulness=Asleep`, `mProximityPositive=false` (not worn), resumed activity `com.oculus.vrshell/.HomeActivity` only, and `com.mrdj.i2companion.spatial` not running. Previously installed: the Session 8 APK `e9f4d477…`, updated 13:01.
- `adb -s 3487C10J3706TQ install -r …/app-spatialhost.apk` → `Performing Streamed Install / Success` (`s9-claude/install.log`).
- Verified on device:
  - The installed `base.apk` SHA-256 is `85be425e…45e43df` (**exact match**), `lastUpdateTime=2026-12-08 18:04:21`.
  - `shared_prefs/i2_spatial_host.xml` is **byte-identical** before and after (`schema=1`, `meet_infie_status=completed`, `reduced_motion=motion`, `meet_infie_level=1`; copies in `s9-claude/prefs-before.xml` / `prefs-after.xml`).
  - The device was still asleep on Quest Home afterwards. The app was not launched and nothing else was stopped or cleared.

### Unverified on the worn headset (the user must test)
No physical ray, poke, or tap on the headset has been observed this session. The browser tests use real mouse and touch input on the web surfaces, and the native and JVM tests prove configuration and state. Neither replaces a worn test.
1. **Home control bar after the tutorial**: finish Meet Infie (try at least once *without* pressing A). In Home, press `Replay Meet Infie` and `Motion`/`Calm` with **(a)** the controller ray + trigger and **(b)** a bare-hand poke. Repeat after Replay for `Back`, `Exit tutorial`, and `Continue`.
2. **"Select me"**: select it with the ray, and with a bare-hand tap after putting the controllers down. Confirm the new line reads exactly "Point at the glowing button and select it. When using hand tracking, a tap will also work."
3. **Keyboard / voice**: type or dictate into "Talk to Infie…", then press a control-bar button while the keyboard is open. The draft must survive, and the press should actuate on the first or at worst the second press. Send must still work.
4. **Regression checks**: A still advances, reduced motion persists, recenter moves all three surfaces together, and Infie's translucent mist looks as restored in Session 8.
5. **Logs to collect if anything is inert** (`adb logcat -s SpatialHost:* chromium:*` on this debug build):
   - `controls_pointer type=… u=… v=…` means ISDK hit the bar.
   - `panel_web_touch surface=CONTROLS` means the WebView received the MotionEvent.
   - `panel_click controls target=<label> disabled=…` means the DOM got the click.
   - SDK `Software Keyboard was shown` means the IME gate is still dropping presses.

   The first missing step locates the break.

### Limitations and tradeoff
- **The bar is flat, not curved.** This is a temporary, technically justified fallback: the Session 8 curved cylinder panel is the evidenced input regression, and the flat quad is the device-proven input path. Size, centering, low placement, and the 24° tilt are kept. The user's preferred slight curve is **not** delivered and **not** verified. Bringing it back needs a device-verified SDK curved-panel input path, for example a hit-tested curved-panel sample on the headset before adoption.
- Whether the activity IMM reports `isAcceptingText()` for VirtualDisplay panel fields is still unproven on device. The DOM blur covers that case if it does happen.
- Full prototype `npm test` keeps pre-existing unrelated failures (see above). They are present on clean HEAD too.

### Commit and PR (Session 9)
- Committed on `feat/quest-meet-infie` above `7a51b85`, pushed, and draft PR #97 updated. Not merged or published.

## Session 10 (2026-12-08): why the bar isn't curved; a longer, more dramatic Meet Infie entrance

Owner: Anthropic Claude Opus 5.5 (JamSession execution owner, sole writer). The coordinator stayed read-only. No delegation was used. Task data was not shared with any other provider, and no secrets, credentials, or env-file contents were read or shared.

### User feedback
- "ok that all seems to work. but why can't the bar be curved? and during the infie tutorial, she needs to start smaller/further back, and swirl more dramatically, the sequence should be longer and the swirl spiral should be so large and dramatic that the transition between that and the spiral around the player is not something you should be able to catch."

### Why the bar isn't curved (evidence, not "impossible")
A curved bar is supported by the SDK: Meta Spatial SDK 0.15.0 ships `CylinderShapeOptions` and ISDK `IsdkCurvedPanel` ("panel is shaped as if wrapped around a cylinder"). Session 8's curved bar failed for a specific, most likely placement reason. Session 9 replaced it with a flat bar, and the user has confirmed every Home control works on that flat bar.

- **Corrected evidence (supersedes the Session 9 claim).** The raw logcat covers only 13:20:15–28, with hits throttled to 1/s, and every logged ISDK hit is on entity `…502`. A MESSAGES hover enter/exit followed 57 ms after the first hit, so `…502` is most likely the messages panel, not the bar. Session 9's statement that the curved bar "received ISDK hits" is not supported and has been corrected in the worksheet, the source KDoc, and the PR.
- **Video evidence.** Frames from the user's recording show bare hands passing through the drawn curved bar with a poke glow but no touch limiting:
  - `generated/quest-meet-infie/video-131702/contact-sheet-3fps.jpg`
  - `crops/poke_continue_08.jpg` and `crops/poke_continue_14.jpg`

  This fits a touch surface that is not where the curve is drawn.
- **SDK and native findings** (`generated/quest-meet-infie/s10-claude/sdk/`, `docs/`):
  - The SDK's own `cylinderMeshCreator` builds `SceneMesh.cylinderSurface(r = max(radius, width/2π), …)` with the **cylinder axis at the entity origin**. The Session 8 custom mesh was identical apart from the white back material.
  - ISDK's curved surface comes from `libMetaSpatialSDKIsdk.so`. Disassembly of the JNI glue that feeds `CurvedPanelCompositeSurface::setPose` (call at `0x2285a0`) shows that, when a config flag is set, the glue rotates a radius-length vector by the panel rotation and **adds it to the entity position** before building the `CylinderSurface`. So ISDK can place its touch cylinder one radius (0.80 m for Session 8) along the panel's local Z from where the mesh was drawn.
  - Session 8 put the entity at the cylinder axis (`entityOrigin`) and raised the bar's collision priority, which leaves the two plausibly a full radius apart.
  - No official doc states which point of a curved panel the Transform represents (`isdk-panels.md`, `isdkcurvedpanel.md`, `cylindershapeoptions.md`).
- **Uncertainty.** The exact mechanism is unproven. There is no public ISDK raycast API, and `Scene.lineSegmentIntersect` only tests meshes, so the collider position cannot be checked headlessly. That is why the fix needs a worn calibration test, not another guess.
- **Decision.** Keep the proven flat, centered, low, 24°-tilted bar and do not ship another visibly curved bar that may be dead.
- **Follow-up (separate build, worn verification before adoption).** A debug calibration toggle that tries the SDK default cylinder (no custom mesh, no collision-priority override) in two pose modes (entity at the cylinder axis vs at the arc midpoint). The user would press each with ray and bare-hand poke while `controls_pointer` / `panel_web_touch` / `panel_click` logs are captured. Adopt only the mode where all three log lines fire at the touched button.
- **Alternative.** A faceted bar made of 3–5 flat quads angled to approximate the curve. Each facet uses the proven flat input path, at the cost of more panels and WebView pages.

### Entrance redesign (tutorial only; replay unchanged)
One trajectory replaces the old "approach, then orbit" pair. It has a path shape `P(s)` and a separate speed profile `v(s)`. Time is found by integrating `t(s) = ∫|P'(s)|/v(s) ds` into a 20 000-step table, built once and inverted each frame by binary search. Because the "orbit" is part of the same curve, there is no seam to catch.

**Path, relative to the nominal viewer (`SpatialHostConfig.SPIRAL_*`):**
- Distance: `d = 0.75 + (13 − 0.75)(1 − s)³`, starting **13 m** away (was 5 m).
- Yaw around the player: `ψ = (−2π − 15°) · x³(2.5 − 1.5x)` with `x = (s − 0.42)/0.58`.
  - The turn starts at about 9.5 s, while she is still about 3.1 m away, and lands at the existing −15° slot.
  - Yaw progress keeps a nonzero slope at landing, so there is no cusp.
- Corkscrew perpendicular to the line of sight:
  - Amplitude `2.0 m · (1 − smoother(s/0.6))`.
  - Spin `2π · 2 · xa(2 − xa)`, two loops that slow to a stop as they unwind.
  - Vertical factor 0.56.
  - Lift `0.5 m · (1 − smoother(s/0.6))`.
- Speed:
  - 2.0 m/s when far (d ≥ 6 m) and 1.05 m/s near the head (d ≤ 1.8 m), with a log-smootherstep blend between.
  - Starts already moving at 55% and eases up over the first 4% of the path.
  - Finite-time stop at landing (`√(1 − e^{−(1−s)/0.035})`).
- Scale: she starts at **30%** of `INFIE_SCALE` and grows smoothly (smootherstep) to 100% by mid-flight. This works with both the material fade and the scale-fallback fade.
- Timing: flight **≈17.09 s** plus the 0.2 s settle, against the old 8.4 s. Phases are `fade-approach` 0–1.5 s, `swirl` to ≈9.5 s, `orbit` to ≈17.1 s, then `landed`.
- Kept: recenter follow (the center eases from nominal toward the live viewer during the turn, capped by `ORBIT_CENTER_FOLLOW_MAX_M`), the `keepClearOfHead` guard, the reduced-motion 1 s fade-in at the landing spot, replay's short glide→swirl→orbit (unchanged, including its existing brief ease at the glide/swirl join), the restored mist materials, the copy, and the sign-in → tutorial → Home flow.

**Prototype metrics (90 Hz, `s10-claude/traj/arc.py`, final params in `final-params-s10.json`):**

| Metric | Value |
|---|---|
| Flight time | 17.09 s |
| Minimum horizontal clearance | 0.75 m |
| Peak speed | 2.0 m/s |
| Speed within 1.6 m | ≤ 1.05 m/s |
| Minimum speed (2 s to 0.95T) | 0.8 m/s, no pause |
| Peak acceleration | 4.5 m/s² while far |
| Acceleration within 2 m | ≤ 1.41 m/s² |
| Heading change | ≤ 1.44° per frame |
| Angular speed as seen from the eyes | ≤ 77°/s |
| Height relative to the anchor | −0.58 to +1.62 m (≈0 near the head) |
| Continuous leftward turn within 2.5 m | 376.5° |
| Yaw backtrack within 3 m | ≤ 0.02° |
| Landing yaw | exactly −15° |

Render: `s10-claude/traj/spiral-final.png` (top-down whole flight, zoomed near-viewer turn, first-person yaw/elevation).

**Rejected designs:**
- **Epicycle around a moving center.** It produced a hairpin: speed dipped to 0.24 m/s and yaw reversed at t ≈ 6.9 s. The new JVM test caught it ("heading snapped 3.30° in one frame"); see `spiral.png`.
- **Non-integer turn counts.** They land at the wrong yaw.
- **Two full turns.** 19–21 s with long stretches behind the player.

### Tests (JVM, `SpatialHostLogicTest.kt`; replace the old fade-from-far-away test)
- `tutorialEntranceIsOneLongDramaticCorkscrewFromATinyDistantGlint`:
  - flight 16.5–18 s and ≥ 1.9 × 8.4 s
  - starts ≥ 13 m away within 10° of straight ahead, above the anchor, at a 0.3 scale that grows monotonically to exactly 1
  - visible corkscrew swings sideways and vertically
- `tutorialSpiralHasNoSeamPauseOrDirectionChangeIntoTheFullTurnAroundTheViewer`, sampled at 90 Hz:
  - minimum speed ≥ 0.6 m/s before landing
  - acceleration ≤ 6 m/s² overall and ≤ 2 m/s² within 2 m
  - heading ≤ 2° per frame
  - at the old orbit start, the position, velocity (< 0.03 m/s jump), and acceleration (< 0.5 m/s² jump) all carry through
- `tutorialSpiralWrapsAFullTurnAroundTheViewerAndLandsLeftAtRest`:
  - ≥ 360° continuous leftward turn within 2.5 m that passes behind, left, and right
  - the turn begins more than 2 m away
  - no turning back within 3 m
  - lands exactly at the −15° slot, at rest (< 0.05 m/s in the last frame), phase `landed`
- `tutorialSpiralKeepsHeadClearanceComfortableSpeedsAndHeightsAndFollowsRecenter`: clearance, leaning viewer ≥ 0.5 m, height bounds, near-head speed, recenter invariance, lost tracking, and reduced motion.
- The first Gradle run failed two strict thresholds: near-head acceleration of 3.14 m/s² and 0.051 m/s in the final frame. Both came from the 6 000-step time table's linear interpolation of the final stop. Raising the table to 20 000 steps (160 KB, built once) fixed both, and the thresholds were not loosened.
- Native contract (`quest-spatial-host.test.ts`): updated for `SPIRAL_START_DISTANCE_M = 13.0f`, the table-derived `SPIRAL_FLIGHT_S`, the tutorial `spiral()` branch, and the Activity scale growth. The old `APPROACH_S` / `ENTRANCE_START_*` constants must be absent.

### Commands and results (2026-12-08)
- Companion:
  - `npm run test:unit`: **36/36 pass**.
  - `npm run typecheck`: pass.
  - `npm run lint`: 0 errors, the same 10 pre-existing warnings, Prettier clean.
  - `npx expo-doctor`: **21/21 pass**.
  - `npm run build:web`: pass.
- Prototype:
  - `npm run build:spatial` (`index-DtSyDu0r.js`, unchanged) and `npm run build`: pass.
  - `node --test scripts/__tests__/spatial-panel.test.mjs`: **5/5 pass**, including the physical ray/hand Home control test.
- Quest Android:
  - `QUEST_BUILD=1 EXPO_NO_GIT_STATUS=1 npx expo prebuild --platform android --no-install`: pass. The generated `SpatialHostLogic.kt` is byte-identical to source.
  - `gradlew.bat :app:testSpatialhostUnitTest :app:assembleSpatialhost :app:compileHomeproofKotlin -I ../tools/quest/short-cmake.gradle`: **BUILD SUCCESSFUL in 2m 24s**, JUnit **31/31** (0 failures, errors, or skips). Log: `s10-claude/gradle-build.log`.
  - APK `app-spatialhost.apk`, 196,956,340 B, SHA-256 `67D91949C0CF589E5294970B6C9AA581DD1FB06771999F93C93C393C41F06044`. Contents:
    - The dex contains the exact targeting copy.
    - `assets/infie/infie-mist.glb` is still `a1448ea4…`.
    - No `homeproof` entries.
- Hygiene:
  - `git diff --check`: clean.
  - `mds doctor --fast apps/i2-companion`: **95/100, 0 errors** (1 existing SEO warning).
  - `mds doctor --fast apps/i2-ide-prototype`: **65/100, 0 errors** (7 existing warnings).
  - F: free space is about 3.4 GB.

### Device install (Quest 3S `3487C10J3706TQ`)
- Preconditions: `mWakefulness=Asleep`, no resumed activity reported, and the app was not in the foreground.
- `adb install -r`: `Success`. The installed `base.apk` SHA-256 is `67d91949…41f06044` (**exact match**), `lastUpdateTime=2026-12-08 19:38:36`.
- All app `shared_prefs` are **byte-identical** before and after (`s10-claude/prefs-before.xml` / `prefs-after.xml`).
- The device was still asleep afterwards. The app was not launched, so no headset interaction evidence was captured this session.

### Unverified on the worn headset (the user must test)
1. **Entrance feel.** Sign in and watch the whole entrance:
   - She should start as a small, distant glint.
   - The wide corkscrew loops should be clearly visible.
   - There should be no moment where the swirl "hands over" to the turn around you, with no pause, snap, or change of direction.
   - The turn should feel comfortable as it passes behind you.
   - She should land softly to your left.
   - Her growth from small to full size should look natural, and the mist material should look as restored.
2. **Comfort.** Note any discomfort from the far loops (up to 2 m/s, about 77°/s as seen from the eyes) or the near pass (about 1.05 m/s, 0.75 m away).
3. **Reduced motion.** With "Calm" on, she fades in at her spot with no flight.
4. **Replay.** Replay Meet Infie keeps the short glide/swirl/orbit.
5. **Recenter and pause** during the flight. Then confirm the Home control bar still works (ray and hand) after the longer tutorial.

### Limitations
- The bar is flat by design this session (see above). A curved bar needs the calibration build verified while worn.
- Replay's entrance still has its original short glide→swirl join, which eases to a stop. It was out of scope for the tutorial request.
- The full prototype `npm test` still has the pre-existing, unrelated failures documented in Session 9. It was not re-run in full this session.

### Commit and PR (Session 10)
- Committed on `feat/quest-meet-infie` above `c8f8f1f`, pushed, and draft PR #97 updated. Not merged or published.

## Session 11 implementation and validation (2026-12-08)

Owner remains native OpenAI **gpt-6.1-sol xhigh**, session `01a25876-3be0-7fc2-8ced-43ca7932e204`, sole writer. Required read-only Council ×1 details appear at the top of this worksheet. Only OpenAI and Anthropic were used for planning. No implementation agent, provider failover or settings/trust change was used.

### Delivered behavior and decisions

- `../generated/curvedControlPanelReport.md` is the requested documentation-only investigation. It distinguishes observed missing controls delivery from the unproven radius-frame hypothesis, corrects the unsupported ISDK-hit claim, covers the actual SDK surface/display/input/shape layers, collision/IME issues, prior trials, supported default-cylinder calibration and segmented-flat alternatives, risks and a real ray/poke/keyboard/recenter protocol. **No bar shape/configuration/input behavior was changed.**
- Tutorial: same continuous shape family, wide 2 m radius corkscrew unwinding into a full leftward orbit. Final tuning starts 11.5 m away with 1.5 far loops, far speed 2.15 m/s beyond 5 m, near speed 1.05 m/s unchanged. Kotlin measures **14.260706 s flight + 0.2 s settle = 14.460706 s**, with room for the existing 0.5 s message reveal and a normal 72 Hz tick inside15s. No silent normalizer or duration-only reporting workaround. Actual `HostSession` is exercised at 72 Hz / 90 Hz and with zero-dt pauses/hitches. The missing-bridge error wait remains separately bounded at +5 s.
- The first 11 m candidate failed the existing 10° opening-angle assertion (10.304847°). Fixed the geometry to 11.5 m, then slightly tuned distant speed for reveal headroom; **no comfort/continuity assertion was loosened**. Full orbit, head clearance, near speeds, acceleration, heading and position/velocity seams remain checked. Replay retains 8 s. Idle bob now joins at zero position/velocity and uses active time, preserving 6 mm / 6 s steady behavior without a pause re-phase jump.
- **Real mist implementation:** existing five `Tail_Wisp_*` mesh nodes receive native `SceneObject.setLocalNodeTransformsBatch(..., TRANSFORM_ROTATION)` updates. The actual attachment's measured world velocity drives staggered exact critically damped lag; current entity rotation and live animated `Tail_Control` rotation convert it into child-local rotations. There is no report-only/fake effect, shader replacement or unrelated flutter.
- `MistTrailSystem` runs after existing FaceUser and SDK TickAnimation, before SceneUpdateTickTime. Existing panel/FaceUser ordering and the single entity-pose writer are retained. The prior host-written pose/scale/dt is captured before the next placement, pairing the already-synchronized entity pose with current animated parent matrices. SDK quaternion/fromDirection/decomposition conventions were exercised directly on JVM.
- Anchor and epoch are sampled atomically. Sign-in reaim, recenter, forced landing recovery, pause/resume, Replay, tracking transitions and motion toggles rebase velocity history. Layout-frame rotations preserve the relative lag shape; discontinuities are discarded rather than clamped into a full-strength impulse. Calm explicitly restores identity. Normal stop decays to exact identity and stops native writes. Runtime failure restores writable overrides (including partial writes), logs honestly and disables; pending mesh load is distinct. Debug native matrix read-back is optional evidence, not a claimed observation.
- Max 40° inclination, distinct response at ordinary 1.05 / 2.1 m/s speeds, signed axial modulation. Pure axial movement remains stable; this rotation-only rig does not stretch or form a full upward plume through the core during straight descent. No original model edit was necessary. All five supplied GLBs retain exact hashes; source and packaged mist GLB remain `a1448ea483302fc32a9a58f6d6a8863b05483d5c103bb5c67556b79d9f8273b4`. Original 0.05 entity scale, materials, alpha texture, root/parent animation and morphs are preserved.
- Versioned implementation/verification note: `docs/quest/INFIE_MOTION.md`. Actual GLB renders using the Kotlin solver's sampled rotations and original Idle, geometry inspection, timing studies, council outputs and logs are under `../generated/quest-meet-infie/s11/`. Offline renders are **not** worn Quest acceptance.

### Verification evidence

- Companion: `npm run test:unit` **38/38**, typecheck pass, lint 0 errors / 10 existing warnings, Expo Doctor **21/21**, `npm run build:web` pass.
- Prototype: `npm run build:spatial` and desktop `npm run build` pass; spatial browser **5/5**. These mouse/touch DOM tests preserve the flat controls regressions; they do not establish real Quest ray/direct poke. Full unrelated prototype suite was not rerun; its prior failures remain documented in Session 9.
- Quest: `expo prebuild --platform android --no-install` with QUEST_BUILD1 passed. Expo reported clearing/regenerating its Android tree even though no `--clean` flag was supplied. No manual broad filesystem/cache cleanup was used. Subsequent focused edits were copied only into the owned generated Kotlin test/build copies, then byte-verified identical to selected source.
- Native: **39/39 JVM tests**, no skips/failures/errors. `:app:assembleSpatialhost`, `:app:compileHomeproofKotlin`, and `:app:compileDebugKotlin` pass. Final native guard changes were rebuilt/retested; `gradle-final.log` and `build-evidence.json` carry final results/source hashes. The APK contains real mist classes and the unchanged panel bundle, original mist bytes and no Home Proof assets.
- Negative controls only in the generated native source copy: old trajectory fails actual HostSession cap at 17.291924 s; reversing measured velocity fails visible trailing direction. Both were restored byte-identical before the final build. Installed SDK math probe passes; it is included in the 39 final tests.
- F: about 3.47 GB free after checks. A fresh clean phone APK tree previously required about 4 GB; it was not regenerated. Phone/web path and conditional Quest isolation pass unit/typecheck/web export; archived Home Proof/Viro Kotlin compile. No fresh phone APK or archived APK execution is claimed. No new test app was created.
- Final doctors/diff/source/APK evidence and delivery SHA are recorded in `../generated/quest-meet-infie/s11/` (see `build-evidence.json`, `delivery.json` and precommit doctor logs). Source/build copies are byte-identical, and all errors in the requested scope were resolved.

### Device and remaining acceptance

- Startup device query saw Quest 3S `3487C10J3706TQ`/panther. At the install checkpoint, the fresh list was **empty**, and state queries failed with no devices/emulators. The owner asked asynchronously for reconnect while continuing checks. No install, wake, launch, data clear or unrelated app interruption occurred at that checkpoint.
- Device installation state is finalized in `delivery.json`; if disconnected, the built APK is ready but **not installed**, and the current installed hash is unavailable rather than assumed from Session 10. There is no new worn capture or real controller/poke/keyboard/recenter acceptance for this follow-up. Native visibility/frame behavior, translucency in the headset renderer and comfort must be checked on a running worn scene using the documented logs.
- Commit/push/update existing draft PR #97 only; no merge or publication. The exact delivered commit, push and draft state are in the final generated delivery record and final response.

## Session 12 (2026-12-09): real Quest startup crash and SDK ordering correction

Accountable owner: resumed OpenAI/Codex implementation owner; user requested GPT-6.1-Sol XHigh. Implemented personally, with no delegated implementation, manager session, provider failover, reset, stash or discarded work. Only task-relevant context was used; no secrets, credentials or env-file contents were read or shared.

### Verified scope and baseline

- Clean source branch `feat/quest-meet-infie`, HEAD `0617a522fc5df1e8b8c5d013936a4aedfbd49738`, existing draft PR #97. Verified sibling `project/mds.workspace.json` names this source-worktree family.
- Generated evidence: `../generated/quest-meet-infie/s12-startup-crash/`. Test-app destination: `../test-apps/<app-name>/`; no new test app was needed.
- Quest 3S `3487C10J3706TQ` is connected. The actual app is **`com.mrdj.i2companion.spatial`**, not the archived Viro base package.
- Installed APK before the fix: SHA-256 `feb869f03037291abda6ce5d7aed52c9a21b1a1129e20def5b8b18584c60ad33`, exactly the Session 11 build. Original crash buffer preserved without clearing it (`crash-before.log`): three fatal activity-resume failures at 09:51:21, 09:51:31 and 09:52:20. `SystemDAG.checkIfDependencyIsInSamePriorityGroup` rejects `SceneUpdateTickTimeSystem` in LATE as a prerequisite of `SpatialHostActivity$MistTrailSystem` in NORMAL, during `VrActivity.onPostResume`.

### Corrected implementation and superseded Session 11 assumptions

- Verified official SDK 0.15.0 SystemDependencies, SystemManager, SystemDAG and VrActivity docs through Meta's documentation tools, plus installed ToolkitFeature/TickAnimation/SystemManager/VrActivity bytecode. In this SDK, **`mustRunBefore` contains systems that run before this system; `mustRunAfter` contains successors**. Session 11 interpreted these backwards.
- The SDK registers SceneUpdateTickTime, TickAnimation and TickTransform in LATE. Its dependency chain is **clock update → animation → transform synchronization**. SceneUpdateTickTime is a clock update, not a render fence. Existing FaceUser NORMAL ordering is before TickDataModel and TickTransform, not after them. Therefore the earlier worksheet/document's previous-frame synchronization explanation was also incorrect.
- Extracted the actual production FaceUser/Mist systems and registration into `SpatialHostSystems.kt`, with Activity callbacks owning behavior. FaceUser retains NORMAL registration and its original dependencies. Mist uses the supported **`registerLateSystem`**, with FaceUser, TickAnimation and TickTransform as prerequisites. Current order: FaceUser → TickDataModel → SceneUpdateTickTime → TickAnimation → TickTransform → MistTrail → SDK fixed end-of-tick cleanup/frame submission. No unsupported hooks, manual SDK ticks, unordered lateExecute workaround, swallowed sorting failure or second pose writer.
- Mist now reads the **current** queued pose/scale/dt after the same tick's SDK synchronization, together with the live animated parent. Removed the stale previous-frame capture. Original velocity response, five rotation-only GLB node updates, materials/morphs, scale, 14.460706 s tutorial bound, replay, Calm, pause/recenter and controls remain covered.
- Confirmed and fixed the transient-parent defect: the old path restored mesh identity but retained solver lag/rate, allowing the old bend to pop back on matrix recovery. It now resets solver lag, rate, speed and sample/frame history alongside identity restoration. Recovery starts at rest, takes a fresh baseline, then responds to fresh motion.
- Added `activity_post_resume_complete systemsSorted=true` **after** `super.onPostResume()` returns; the real SDK failure is not caught or bypassed. Updated the versioned motion documentation with the corrected order and lifecycle.

### Regression and build results

- **44/44 JVM tests**, 0 failures/errors/skips. New tests use actual SDK SystemManager registration/sorting and real TickDataModel/SceneUpdateTickTime/TickAnimation/TickTransform systems, with the production registration function and production host systems. Four host/SDK insertion-order permutations prove ordering and current-frame callbacks. The exact old priority/dependency fixture throws the device exception; accidental NORMAL registration of the corrected mist also fails. Additional tests cover zero-dt resume and missing-parent recovery with opposite fresh motion. No graph mock or string-only substitute.
- SDK native frame execution is intentionally not invoked on JVM. Tests inspect the sorted manager list and its separate fixed cleanup list; they clear the SDK's process-global introspection registry between managers. Initial harness failures exposed duplicate diagnostic registrations and the separate cleanup list; both were corrected without changing production ordering assertions. Logs: `jvm-first.log`, `gradle-second.log`, `gradle-final.log`.
- Companion: typecheck pass; unit **38/38**; lint 0 errors / 10 existing warnings, formatting clean; Expo Doctor **21/21**; web export pass.
- Prototype: spatial build pass; real mouse/touch spatial browser suite **5/5**. These remain browser input tests, not Quest hand/controller acceptance.
- Quest Gradle `:app:testSpatialhostUnitTest :app:assembleSpatialhost :app:compileHomeproofKotlin :app:compileDebugKotlin -I ../tools/quest/short-cmake.gradle`: **BUILD SUCCESSFUL**. Existing generated Quest tree preserved; the config plugin's targeted installFiles sync copied owned sources, and all four source/test copies were byte-verified. No broad prebuild/cache deletion or clean phone tree was needed.
- Root `pnpm build` and `pnpm test`: success using the shared worktree Turbo cache (7/7 and 12/12 cached tasks); these are cached checks, not newly executed root suites. Companion, spatial browser and changed JVM checks above executed in this checkout.
- `build-evidence.json` verifies final APK class markers, source/generated hashes, unchanged panel bundle, original packaged mist GLB hash `a1448ea483302fc32a9a58f6d6a8863b05483d5c103bb5c67556b79d9f8273b4`, no Home Proof asset leakage, JVM counts and measured entrance timing. APK: **199,548,720 bytes**, SHA-256 **`92076bbbb23519fb153d7d5f5243fc9b785b497612766eb834f94a74fc597a33`**.
- Doctors before implementation and final validation: companion **95/100, 0 errors**; prototype **65/100, 0 errors**. An intermediate companion doctor caught formatting in the edited TypeScript test; fixed and rerun. Final precommit logs and diff check are recorded in the evidence directory. F: retains about 3.5 GB free.

### Actual device result and precise limits

- Before install/launch, only Quest Home was resumed; headset `mWakefulness=Asleep`, `mProximityPositive=false`. No unrelated foreground app was stopped or interrupted; no wake, Guardian/proximity override, uninstall or data-clear command was used.
- Upgrade install with replacement enabled succeeded: on-device **base.apk hash exactly matches `92076bbb…fc597a33`**, lastUpdateTime `2026-12-09 10:06:34`, original firstInstallTime `2026-11-23 23:26:41`. Hash of `shared_prefs/i2_spatial_host.xml` is identical before installation, after installation and after launch (`e2f0b0e2…34c6959`). Preference contents, credentials and unrelated user data were not read.
- Authorized real activity launch started **PID 21686**. At **10:07:36.505**, `I2SpatialHost` logged **`activity_post_resume_complete systemsSorted=true`** after the real `VrActivity.onPostResume` returned. `activity_created` precedes it. The process remained alive at the follow-up observation, and its crash buffer is empty. This directly verifies the reported resume/sort crash is absent on the corrected device install, beyond compile/JVM evidence.
- **Not a worn/rendering acceptance.** The headset remained asleep/unworn; OpenXR reached only `XR_SESSION_STATE_IDLE` and the Activity became STOPPED without finishing. No `scene_ready`, `vr_ready`, `infie_mist_ready` or live mist sample was observed. Native logs include readiness/predicted-state errors and an internal missing ShaderAsset warning during idle startup; no fatal followed. They do not establish a rendered scene or prove whether that shader warning would matter in an active session. The SDK also logs an early introspection-native entry-point lookup before its JNI library loads; subsequent JNI registration and actual resume complete. No speculative SDK/native changes were made for these nonfatal diagnostics.
- **User follow-up:** wear and unlock the headset, launch **i²**, then test sign-in/tutorial/Replay. Confirm the entrance lands within 14.46 active seconds, translucent mist trails/reverses/settles, Calm works, pause/recenter/replay remain sound, and Home controls work with controller ray and direct hand poke. Capture `I2SpatialHost` logs if the active scene fails or shows `infie_mist_unavailable`. Physical interaction, rendered mist/frame timing and comfort remain unverified here.
- Commit, push and draft-PR update only; no merge, ready-for-review transition or publication. Final delivery metadata is in the generated `delivery.json`.
