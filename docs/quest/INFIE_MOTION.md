# Infie entrance and mist motion

The `spatialhost` build owns the Quest entrance. Phone, Home Proof and Viro keep
their existing model paths and behavior. The supplied `infie-mist.glb` is unchanged
(SHA-256 `a1448ea483302fc32a9a58f6d6a8863b05483d5c103bb5c67556b79d9f8273b4`).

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
rotation-only writes preserve those morphs, the parent's sway, original materials,
opacity texture and entity scale. There are no replacement particles or new assets.

`FaceUserSystem` remains the sole entity-placement writer. It captures the prior
pose/scale/dt before queuing the next placement. `MistTrailSystem` runs after both
FaceUser and the SDK's `TickAnimationSystem`, so the captured synchronized entity pose
is paired with the current live animated parent matrix. This accounts for the host's
existing one-frame ECS transform synchronization without changing panel ordering.

Measured world velocity at the actual tail attachment drives staggered critically
damped lag. The current entity and animated-parent rotations convert that world lag
into each wisp's local frame. Ordinary near/far entrance speeds produce different
inclinations, capped at 40°. Signed axial velocity changes inclination; pure axial
motion does not invent a sideways direction. This rotation-only rig cannot stretch
or form a completely upward plume through Infie's core during a straight descent.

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
effect with an honest log. No material mutation or rest-pose approximation substitutes
for a working effect.

For a worn check, collect debug `infie_mist_ready`, `infie_mist_motion` (speed,
inclination, rest state and native matrix read-back error), and any
`infie_mist_unavailable` lines. Observe the actual translucent tips trailing on both
sides of a turn, responding differently to speed, reversing after a short lag and
settling without a pop. Check pause/resume, recenter mid-flight, immediate Replay,
Calm/Motion transitions and Home controls with controller ray and direct hand poke.
An offline GLB render, JVM result or successful matrix write does not establish
headset visibility, frame ordering or comfort. Those require a running worn scene.

The controls bar stays flat. The requested curved-panel investigation is a separate
generated report at `../generated/curvedControlPanelReport.md`, outside source.
