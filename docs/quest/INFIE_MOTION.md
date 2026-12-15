# Infie forms, entrance and trail

The `spatialhost` build owns the Quest entrance. Phone, Home Proof and Viro keep
their existing model paths and behavior. The supplied `infie-mist.glb` is unchanged
(SHA-256 `a1448ea483302fc32a9a58f6d6a8863b05483d5c103bb5c67556b79d9f8273b4`).

## Requesting a form

Call `meetInfie.forms.requestForm(InfieForm.SURGE)` on the host to request any of
`MIST`, `GLYPH`, `SURGE` or `COMPILE`. The target is volatile. Only the late scene
pass advances the reveal on active time. Repeated requests leave the clock alone.
Retargeting retracts the active details to Mist, or reverses them immediately if
the current layer is requested again. Each full leg takes 460 ms. Calm mode
applies the destination on the next active frame. No level or form is persisted
by this API.

| Quest step | Form |
| --- | --- |
| Entrance and intro | Mist |
| Teach | Glyph |
| Targeting | Surge |
| Chat (desktop B12) | Compile |
| Enter Home (desktop B21), Home and replay entrance | Mist |

The host requests forms when an accepted lesson change sets the step, including
Back and early exit. Panel snapshots, targeting attempts and chat messages leave
the request alone. No panel command or controller transformation is involved.

## Model assembly

`buildSpatialInfie` runs `tools/quest/build-infie.cjs` during the spatialhost build.
The resulting `infie/infie-forms.glb` lives outside the WebView assets. It has one
face, loop, tail and six-second Idle. Glyph and Compile use their exported scene-space
tracks. An unanimated child under each mark or cube scales around its own center
in a staggered wave. Surge retains arcs, veins, sparks and alternate filaments
under the core. It omits the transparent shells and secondary tail streamers.
The normal reveal expands the electrical detail slightly while varying its
intensity. A scale reveal is used when the material probes fail.

The eyes remain visible throughout a form change. The shared loop dims to
the authored 30% under the assembled Compile cubes. Depth and entrance opacity
multiply the form opacity. Material names and shader uniforms are checked
before use. A failed detail rig logs `infie_forms_unavailable` and attempts
to restore Mist. Keep the original five source assets unchanged when rebuilding.

## Entrance and trail

The tutorial follows one continuous arc-length corkscrew from 11.5 m into a full
leftward orbit and the existing landing slot. The wide loops unwind into the orbit;
there is no approach/orbit branch. Flight plus the 0.2 s settle is about 14.46 active
seconds, leaving room for the existing 0.5 s message reveal. JVM tests exercise the
real `HostSession` clock against a 15 s cap, including
72/90 Hz and jitter. Pauses freeze active time. A missing messages bridge is a separate
error path which can wait another 5 s at the landing spot. Replay retains its 8 s
glide/swirl/orbit. The idle bob eases in with continuous position and velocity, then
keeps the existing 6 mm, 6 s cycle on active time.

The mist uses the five original `Tail_Wisp_*` mesh nodes. They have identity local
TRS and animated morph weights under an animated `Tail_Control` parent. Runtime
rotation and scale writes preserve the parent's sway, morph animation, opacity
texture and entity scale. The build narrows the upper wisp vertices across all
shape keys, softens their endpoints with a UV falloff and adds a curl at the tips.
A separate pair of translucent surfaces follows the core's lower edge and shares
its morph timing. Their opacity peaks under the crossing and tapers outward.

`FaceUserSystem` remains the sole entity-placement writer, in NORMAL priority before
the SDK's data-model synchronization. `MistTrailSystem` is registered with
`registerLateSystem`. SDK 0.15.0's `mustRunBefore` lists prerequisites and
`mustRunAfter` lists successors. The actual order is FaceUser → TickDataModel →
SceneUpdateTickTime → TickAnimation → TickTransform → MistTrail, followed by the
SDK's fixed end-of-tick cleanup and frame submission. The clock update begins the
SDK's late chain; it is not a render fence. Mist reads the current queued pose/scale/dt
after synchronization and the current animated parent matrix in the same tick.
This preserves panel ordering without the stale one-frame placement assumption.

Session 11's NORMAL mist registration and inverted dependencies caused the observed
`VrActivity.onPostResume` priority exception. JVM regressions now call the real SDK
`SystemManager.sortSystems`, exercise the production registration across insertion
orders, check the sorted SDK systems, and reproduce the exact old exception. The
Activity logs `activity_post_resume_complete` only after `super.onPostResume` returns.

Measured world velocity at the actual tail attachment drives staggered critically
damped lag. The current entity and animated-parent rotations convert that world lag
into each wisp's local frame. Ordinary near/far entrance speeds produce different
inclinations, capped at 40°. Axial motion stretches the plumes without flipping
them through the core. Each wisp can lengthen by up to 68% and narrows as it
stretches. Each batch packs qw, qx, qy, qz, sx, sy, sz for each node.

The full authored Idle attachment speed plus host bob is below the 0.04 m/s deadband.
After motion, the wisps settle to exact identity and native writes stop. Resume,
replay, tracking changes, reduced-motion transitions, sign-in reaim, recenter and
landing recovery invalidate the velocity sample. Layout frame changes rotate retained
world lag; teleports are discarded instead of becoming full-strength impulses.
Reduced motion explicitly restores identity. The idle bob clock also freezes on pause.

The API is verified against installed Meta Spatial SDK 0.15.0 and its
[SceneObject reference](https://developers.meta.com/vr/reference/spatial-sdk/v0.15.0/com_meta_spatial_runtime_sceneobject/).
An asynchronous mesh load is retried; missing nodes, persistent unavailable live
matrices or a runtime API failure restore any writable override and disable the
trail with a diagnostic log.
Even a transient missing parent matrix clears the solver's bend, rate and velocity
baseline when the mesh is restored to identity. Reacquisition starts from identity
and samples fresh velocity, so a stale pre-gap bend cannot reappear.

Ordering and lifecycle APIs were checked against the installed SDK and the official
[SystemDependencies](https://developers.meta.com/vr/reference/spatial-sdk/v0.15.0/com_meta_spatial_core_systemdependencies/),
[SystemManager](https://developers.meta.com/vr/reference/spatial-sdk/v0.15.0/com_meta_spatial_core_systemmanager/)
and [VrActivity](https://developers.meta.com/vr/reference/spatial-sdk/v0.15.0/com_meta_spatial_runtime_vractivity/)
references on 2026-12-09.

## Device checks

Watch each form build and retract from both sides, including rapid Back, early
exit, Calm mid-reveal, replay and Home-to-Project. Check the loops for trail
intrusion, look for seams at the lower rim and watch the tips stretch and
settle on turns. Verify frame time with all retained Idle tracks running,
including while details are scaled down. Collect debug `infie_form`, `infie_mist_ready`, `infie_mist_motion` (speed,
inclination, rest state and native matrix read-back error), and any
`infie_mist_unavailable` lines. Observe the actual translucent tips trailing on both
sides of a turn, responding differently to speed, reversing after a short lag and
settling without a pop. Check pause/resume, recenter mid-flight, immediate Replay,
Calm/Motion transitions and Home controls with controller ray and direct hand poke.
An offline GLB render, JVM result or successful matrix write does not establish
headset visibility, frame ordering or comfort. Those require a running worn scene.

The controls bar stays flat. The requested curved-panel investigation is a separate
generated report at `../generated/curvedControlPanelReport.md`, outside source.
