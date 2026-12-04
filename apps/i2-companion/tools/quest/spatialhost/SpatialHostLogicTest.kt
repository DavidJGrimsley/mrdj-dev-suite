package com.mrdj.i2companion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.json.JSONObject
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

class SpatialHostLogicTest {
  @Test
  fun originAndPanelAssetScopeIsolateSpatialPanel() {
    assertTrue(
      SpatialOriginPolicy.isTrustedOrigin(
        scheme = "https",
        host = SpatialHostConfig.ASSET_HOST,
        port = -1,
        userInfo = null,
        path = "",
      ),
    )
    assertTrue(
      SpatialOriginPolicy.isTrustedOrigin(
        scheme = "https",
        host = SpatialHostConfig.ASSET_HOST,
        port = 443,
        userInfo = null,
        path = "/",
      ),
    )
    assertFalse(
      SpatialOriginPolicy.isTrustedOrigin(
        scheme = "https",
        host = SpatialHostConfig.ASSET_HOST,
        port = 443,
        userInfo = "attacker",
        path = "/",
      ),
    )
    assertFalse(
      SpatialOriginPolicy.isTrustedOrigin(
        scheme = "http",
        host = SpatialHostConfig.ASSET_HOST,
        port = 80,
        userInfo = null,
        path = "/",
      ),
    )

    assertTrue(
      SpatialOriginPolicy.isPanelAssetUrl(
        scheme = "https",
        host = SpatialHostConfig.ASSET_HOST,
        port = -1,
        userInfo = null,
        path = "/assets/spatial-panel/index.html",
      ),
    )
    assertTrue(
      SpatialOriginPolicy.isPanelDocumentUrl(
        scheme = "https",
        host = SpatialHostConfig.ASSET_HOST,
        port = 443,
        userInfo = null,
        path = "/assets/spatial-panel/index.html",
      ),
    )
    assertFalse(
      SpatialOriginPolicy.isPanelDocumentUrl(
        scheme = "https",
        host = SpatialHostConfig.ASSET_HOST,
        port = 443,
        userInfo = null,
        path = "/assets/spatial-panel/assets/panel.js",
      ),
    )
    assertFalse(
      SpatialOriginPolicy.isPanelAssetUrl(
        scheme = "https",
        host = SpatialHostConfig.ASSET_HOST,
        port = -1,
        userInfo = null,
        path = "/assets/homeproof/index.html",
      ),
    )
    assertFalse(
      SpatialOriginPolicy.isPanelAssetUrl(
        scheme = "https",
        host = SpatialHostConfig.ASSET_HOST,
        port = -1,
        userInfo = null,
        path = "/assets/spatial-panel/../homeproof/index.html",
      ),
    )
    assertEquals("spatial-panel/index.html", SpatialOriginPolicy.relativePanelAssetPath("index.html"))
    assertNull(SpatialOriginPolicy.relativePanelAssetPath("../homeproof/index.html"))
  }

  @Test
  fun boundedChatStateNeverExceedsSnapshotCap() {
    val state = BoundedChatState()
    val escapedPayload = "\u0001".repeat(SpatialHostConfig.CHAT_TEXT_MAX_CHARS - 1) + "a"
    for (i in 1..40) {
      assertTrue("message $i should succeed", state.appendMessage(escapedPayload))
      val json = state.snapshotJson()
      assertTrue(
        "snapshot length ${json.length} exceeded cap",
        json.length <= SpatialHostConfig.SNAPSHOT_MAX_CHARS,
      )
    }
    assertTrue(state.size() in 1..SpatialHostConfig.CHAT_MESSAGE_MAX_COUNT)

    // Room for the fixed envelope (including the experience object) plus one short line.
    val envelopeChars = BoundedChatState().snapshotJson().length
    val tinyCapState = BoundedChatState(maxCount = 50, maxSnapshotChars = envelopeChars + 60)
    assertTrue(tinyCapState.appendMessage("hello"))
    assertFalse(tinyCapState.appendMessage("x".repeat(200)))
    assertEquals(1, tinyCapState.size())
    assertTrue(tinyCapState.snapshotJson().contains("hello"))
  }

  @Test
  fun yawFollowerUsesHysteresisAndSettlesWithinOneDegree() {
    val follower = YawFollower()
    val dt = 1f / 72f

    // Zero dt (pause/resume first frame) is a no-op
    assertNull(follower.stepDirection(0f, -1f, 1f, 0f, 0f))
    assertFalse(follower.isFollowing)

    // Small 5 deg offset stays inside 10 deg start dead zone
    val fiveDeg = (5.0 * PI / 180.0).toFloat()
    assertNull(follower.stepDirection(0f, -1f, sin(fiveDeg), -cos(fiveDeg), dt))

    // Walk 90 deg around panel: follower latches and converges within 1 deg without stopping at 10 deg
    var fx = 0f
    var fz = -1f
    val targetX = 1f
    val targetZ = 0f
    var steps = 0
    while (steps < 300) {
      val next = follower.stepDirection(fx, fz, targetX, targetZ, dt) ?: break
      fx = next.x
      fz = next.z
      steps += 1
    }
    assertTrue("expected multiple smoothed frames, got $steps", steps > 20)
    val finalAngleErr = abs(atan2(fx * targetZ - fz * targetX, fx * targetX + fz * targetZ))
    assertTrue(
      "expected final yaw error <= 1.1 deg, was ${finalAngleErr * 180.0 / PI} deg",
      finalAngleErr <= (1.1 * PI / 180.0),
    )
    assertFalse(follower.isFollowing)

    // Walk slowly past 10 deg: once settled, small jitter does not ratchet immediately
    val sixDeg = (6.0 * PI / 180.0).toFloat()
    assertNull(follower.stepDirection(fx, fz, sin(PI.toFloat() / 2f - sixDeg), cos(PI.toFloat() / 2f - sixDeg), dt))
  }

  @Test
  fun panelPlacementPlacesInFrontAndFacesViewer() {
    // Untracked origin pose keeps initial spawn pose
    assertNull(
      PanelPlacementCalculator.computeFrontPose(
        viewerPos = Vec3(0f, 0f, 0f),
        viewerLookForward = Vec3(0f, 0f, 1f),
      ),
    )
    // Pure vertical look has no horizontal forward vector
    assertNull(
      PanelPlacementCalculator.computeFrontPose(
        viewerPos = Vec3(0f, 1.4f, 0f),
        viewerLookForward = Vec3(0f, 1f, 0f),
      ),
    )
    val placed = PanelPlacementCalculator.computeFrontPose(
      viewerPos = Vec3(0.5f, 1.50f, -0.25f),
      viewerLookForward = Vec3(1f, -0.3f, 1f),
    )
    assertNotNull(placed)
    val nonNull = placed!!
    val dx = nonNull.position.x - 0.5f
    val dz = nonNull.position.z - (-0.25f)
    val dist = YawFollower.horizontalLength(dx, dz)
    assertEquals(SpatialHostConfig.WORKSPACE_DISTANCE_M, dist, 0.001f)
    assertEquals(1.50f - SpatialHostConfig.PANEL_BELOW_EYE_M, nonNull.position.y, 0.001f)
    // Panel front points back toward viewer (opposite horizontal look)
    val dotWithLook = (dx / dist) * nonNull.forwardToViewer.x + (dz / dist) * nonNull.forwardToViewer.z
    assertEquals(-1f, dotWithLook, 0.001f)
  }

  @Test
  fun panelOutOfViewDetectsDistanceAndHeading() {
    val viewer = Vec3(0f, 1.4f, 0f)
    val look = Vec3(0f, 0f, 1f)
    val inFront = Vec3(0f, 1.36f, SpatialHostConfig.WORKSPACE_DISTANCE_M)
    assertFalse(PanelPlacementCalculator.isOutOfView(viewer, look, inFront))
    assertTrue(PanelPlacementCalculator.isOutOfView(viewer, look, Vec3(0f, 1.36f, 2f)))
    assertTrue(PanelPlacementCalculator.isOutOfView(viewer, look, Vec3(0f, 1.36f, -0.75f)))
    assertTrue(PanelPlacementCalculator.isOutOfView(viewer, look, Vec3(0.75f, 1.36f, 0f)))
  }
  @Test
  fun panelProtocolAcceptsOnlyExactOnboardingCommands() {
    assertEquals(PanelCommand.OnboardingNext, PanelProtocol.parseCommand("""{"version":1,"type":"onboarding.next"}"""))
    assertEquals(PanelCommand.OnboardingBack, PanelProtocol.parseCommand("""{"version":1,"type":"onboarding.back"}"""))
    assertEquals(PanelCommand.OnboardingTarget, PanelProtocol.parseCommand("""{"version":1,"type":"onboarding.target"}"""))
    assertEquals(PanelCommand.OnboardingComplete, PanelProtocol.parseCommand("""{"version":1,"type":"onboarding.complete"}"""))
    assertEquals(PanelCommand.OnboardingSkip, PanelProtocol.parseCommand("""{"version":1,"type":"onboarding.skip"}"""))
    assertEquals(PanelCommand.OnboardingReplay, PanelProtocol.parseCommand("""{"version":1,"type":"onboarding.replay"}"""))
    assertEquals(
      PanelCommand.ReducedMotion(MotionPreference.REDUCE),
      PanelProtocol.parseCommand("""{"version":1,"type":"prefs.reducedMotion","value":"reduce"}"""),
    )
    assertEquals(
      PanelCommand.ReducedMotion(MotionPreference.MOTION),
      PanelProtocol.parseCommand("""{"version":1,"type":"prefs.reducedMotion","value":"motion"}"""),
    )
    assertEquals(PanelCommand.Ready, PanelProtocol.parseCommand("""{"version":1,"type":"panel.ready"}"""))
    assertEquals(PanelCommand.Submit("Hi"), PanelProtocol.parseCommand("""{"version":1,"type":"chat.submit","text":"Hi"}"""))
    val signIn = PanelProtocol.parseCommand("""{"version":1,"type":"auth.signIn","email":"dev@i2.app","password":"password"}""")
    assertEquals(PanelCommand.SignIn("dev@i2.app", "password"), signIn)
    // Typed values never reach a log line through toString.
    assertEquals("SignIn(redacted)", signIn.toString())
    // Empty fields still reach the host, which answers with the generic rejection.
    assertEquals(
      PanelCommand.SignIn("", ""),
      PanelProtocol.parseCommand("""{"version":1,"type":"auth.signIn","email":"","password":""}"""),
    )
    for (raw in listOf(
      """{"version":1,"type":"onboarding.next","stepId":"enter-home"}""",
      """{"version":1,"type":"onboarding.step","stepId":"enter-home"}""",
      """{"version":2,"type":"onboarding.next"}""",
      """{"version":1,"type":"prefs.reducedMotion","value":"system"}""",
      """{"version":1,"type":"prefs.reducedMotion","value":true}""",
      """{"version":1,"type":"prefs.reducedMotion"}""",
      """{"version":1,"type":"layout.recenter","depth":"onboarding"}""",
      """{"version":1,"type":"window.create"}""",
      """{"version":1,"type":"chat.submit","text":"   "}""",
      """{"version":1,"type":"auth.signIn","email":"dev@i2.app"}""",
      """{"version":1,"type":"auth.signIn","email":"dev@i2.app","password":1}""",
      """{"version":1,"type":"auth.signIn","email":"dev@i2.app","password":"password","remember":true}""",
      """{"version":1,"type":"auth.signIn","email":"${"a".repeat(DemoAccount.EMAIL_MAX_CHARS + 1)}","password":"p"}""",
      """{"version":1,"type":"auth.signIn","email":"a","password":"${"p".repeat(DemoAccount.PASSWORD_MAX_CHARS + 1)}"}""",
      """{"version":1,"type":"auth.signUp"}""",
    )) {
      assertNull(raw, PanelProtocol.parseCommand(raw))
    }
  }

  @Test
  fun persistedOnboardingFallsBackToFreshOnUnknownData() {
    assertEquals(PersistedOnboarding(), PersistedOnboarding.fromStored(0, "completed", 1, "reduce"))
    assertEquals(PersistedOnboarding(), PersistedOnboarding.fromStored(1, "finished", 1, "reduce"))
    assertEquals(
      PersistedOnboarding(MeetInfieStatus.COMPLETED, 1, MotionPreference.REDUCE),
      PersistedOnboarding.fromStored(1, "completed", 0, "reduce"),
    )
    assertEquals(
      PersistedOnboarding(MeetInfieStatus.SKIPPED, 0, MotionPreference.SYSTEM),
      PersistedOnboarding.fromStored(1, "skipped", 7, "sideways"),
    )
  }

  @Test
  fun meetInfieFirstCompletionAwardsLevelAndPersists() {
    val saved = ArrayList<PersistedOnboarding>()
    val state = MeetInfieState(PersistedOnboarding()) { saved.add(it) }
    assertEquals(ExperienceMode.MEET_INFIE, state.mode)
    assertEquals("intro", state.stepId)
    assertFalse(state.back())
    assertFalse(state.complete())
    assertTrue(state.next())
    assertEquals("facing", state.stepId)
    // Facing is gated on an explicit recenter that actually moved the panel.
    assertFalse(state.next())
    assertFalse(state.target())
    assertTrue(state.noteRecentered())
    assertTrue(state.next())
    assertEquals("targeting", state.stepId)
    assertFalse(state.noteRecentered())
    assertFalse(state.next())
    assertTrue(state.target())
    assertTrue(state.next())
    assertEquals("chat", state.stepId)
    assertTrue(state.acceptsChat())
    state.noteChatSent()
    assertTrue(state.chatted)
    assertTrue(state.back())
    assertEquals("targeting", state.stepId)
    assertFalse(state.acceptsChat())
    assertTrue(state.next())
    assertTrue(state.next())
    assertEquals("windows", state.stepId)
    assertFalse(state.complete())
    assertTrue(state.next())
    assertEquals("enter-home", state.stepId)
    assertFalse(state.next())
    assertTrue(saved.isEmpty())
    assertTrue(state.complete())
    assertEquals(ExperienceMode.HOME, state.mode)
    assertEquals(listOf(PersistedOnboarding(MeetInfieStatus.COMPLETED, 1)), saved)
    assertTrue(state.acceptsChat())
    assertFalse(state.next())
    assertFalse(state.skip())

    // A relaunch after completion opens Home.
    assertEquals(ExperienceMode.HOME, MeetInfieState(saved.last()) {}.mode)
  }

  @Test
  fun meetInfieSkipAndReplayNeverLowerTheLevel() {
    val saved = ArrayList<PersistedOnboarding>()
    val state = MeetInfieState(PersistedOnboarding()) { saved.add(it) }
    assertTrue(state.skip())
    assertEquals(ExperienceMode.HOME, state.mode)
    assertEquals(listOf(PersistedOnboarding(MeetInfieStatus.SKIPPED, 0)), saved)

    // A skipped first run can still earn the first level from Home.
    assertTrue(state.startReplay())
    assertTrue(state.replay)
    assertFalse(state.startReplay())
    walkToEnd(state)
    assertTrue(state.complete())
    assertEquals(PersistedOnboarding(MeetInfieStatus.COMPLETED, 1), saved.last())

    // Replaying after completion stores nothing, whether finished or left early.
    val writes = saved.size
    assertTrue(state.startReplay())
    assertFalse(state.recentered)
    assertTrue(state.skip())
    assertTrue(state.startReplay())
    walkToEnd(state)
    assertTrue(state.complete())
    assertEquals(writes, saved.size)
    assertEquals(1, state.persisted.level)
    assertEquals(MeetInfieStatus.COMPLETED, state.persisted.status)
  }

  @Test
  fun reducedMotionFollowsOverrideThenSystem() {
    val saved = ArrayList<PersistedOnboarding>()
    val state = MeetInfieState(PersistedOnboarding()) { saved.add(it) }
    assertTrue(state.reducedMotion(systemAnimationsOff = true))
    assertFalse(state.reducedMotion(systemAnimationsOff = false))
    state.setMotion(MotionPreference.REDUCE)
    assertTrue(state.reducedMotion(systemAnimationsOff = false))
    state.setMotion(MotionPreference.MOTION)
    assertFalse(state.reducedMotion(systemAnimationsOff = true))
    state.setMotion(MotionPreference.MOTION)
    assertEquals(2, saved.size)
    assertEquals(MeetInfieStatus.NONE, saved.last().status)
  }

  @Test
  fun snapshotCarriesExperienceBesideHomeDepthWithinCap() {
    val state = MeetInfieState(PersistedOnboarding()) {}
    val chat = BoundedChatState()
    repeat(SpatialHostConfig.CHAT_MESSAGE_MAX_COUNT + 5) {
      assertTrue(chat.appendMessage("\u0000".repeat(SpatialHostConfig.CHAT_TEXT_MAX_CHARS)))
    }
    val raw = chat.snapshotJson(state.experienceJson(reducedMotion = true), HostSession().json())
    assertTrue(raw.length <= SpatialHostConfig.SNAPSHOT_MAX_CHARS)
    val json = JSONObject(raw)
    assertEquals(setOf("version", "type", "context", "session", "experience", "messages"), json.keyNames())
    assertEquals("""{"stage":"sign-in","rejected":false}""", json.getJSONObject("session").toString())
    assertEquals("""{"depth":"home"}""", json.getJSONObject("context").toString())
    val experience = json.getJSONObject("experience")
    assertEquals(
      setOf("mode", "stepId", "status", "level", "replay", "reducedMotion", "gates"),
      experience.keyNames(),
    )
    assertEquals("meet-infie", experience.getString("mode"))
    assertEquals("intro", experience.getString("stepId"))
    assertEquals("none", experience.getString("status"))
    assertEquals(0, experience.getInt("level"))
    assertTrue(experience.getBoolean("reducedMotion"))
    assertEquals(setOf("recenter", "target", "chat"), experience.getJSONObject("gates").keyNames())
  }

  @Test
  fun demoSignInMatchesThePrototypeRules() {
    assertTrue(DemoAccount.matches("dev@i2.app", "password"))
    assertTrue(DemoAccount.matches("  DEV@I2.APP  ", "password"))
    assertFalse(DemoAccount.matches("dev@i2.app", "PASSWORD"))
    assertFalse(DemoAccount.matches("dev@i2.app", " password"))
    assertFalse(DemoAccount.matches("someone@i2.app", "password"))
    assertFalse(DemoAccount.matches("", ""))
  }

  @Test
  fun sessionSignsInOnceThenRevealsInfieBeforeThePanel() {
    val session = HostSession()
    val second = 1_000_000_000L
    assertEquals(SessionStage.SIGN_IN, session.stage)
    assertEquals(0f, session.infieOpacity(0L, reducedMotion = false), 0f)
    assertFalse(session.advance(10 * second))

    assertFalse(session.signIn("dev@i2.app", "wrong", 0L))
    assertTrue(session.rejected)
    assertEquals(SessionStage.SIGN_IN, session.stage)
    assertEquals("""{"stage":"sign-in","rejected":true}""", session.json().toString())

    val start = 5 * second
    assertTrue(session.signIn(" Dev@i2.app ", "password", start))
    assertFalse(session.rejected)
    assertEquals(SessionStage.ENTRANCE, session.stage)
    assertFalse(session.isReady())
    // Already signed in: a second attempt changes nothing.
    assertFalse(session.signIn("dev@i2.app", "password", start))

    // Infie fades in over INFIE_FADE_S; the panel waits for PANEL_REVEAL_DELAY_S.
    assertEquals(0f, session.infieOpacity(start, reducedMotion = false), 0f)
    val halfFade = start + (SpatialHostConfig.INFIE_FADE_S * 0.5f * second).toLong()
    assertEquals(0.5f, session.infieOpacity(halfFade, reducedMotion = false), 0.01f)
    assertEquals(1f, session.infieOpacity(halfFade, reducedMotion = true), 0f)
    assertTrue(SpatialHostConfig.INFIE_FADE_S < SpatialHostConfig.PANEL_REVEAL_DELAY_S)
    assertFalse(session.advance(start + (0.9f * second).toLong()))
    assertEquals(SessionStage.ENTRANCE, session.stage)
    assertTrue(session.advance(start + (SpatialHostConfig.PANEL_REVEAL_DELAY_S * second).toLong()))
    assertEquals(SessionStage.READY, session.stage)
    assertTrue(session.isReady())
    assertEquals(1f, session.infieOpacity(start, reducedMotion = false), 0f)
    assertFalse(session.advance(start + 60 * second))
    assertEquals("""{"stage":"ready","rejected":false}""", session.json().toString())
  }

  @Test
  fun stageLayoutPutsInfieFrontAndCenterAndThePanelOnTheViewersRight() {
    // Viewer at the origin looking along +Z. Spatial SDK is right-handed with +Y up,
    // so this viewer's right is world -X.
    val viewer = Vec3(0f, 1.35f, 0f)
    val anchor = Vec3(0f, 1.31f, SpatialHostConfig.WORKSPACE_DISTANCE_M)
    val front = HorizontalDir(0f, -1f)
    assertDir(HorizontalDir(-1f, 0f), StageLayout.viewerRight(front))
    // A viewer looking along -Z (the SDK's default forward) has +X on their right.
    assertDir(HorizontalDir(1f, 0f), StageLayout.viewerRight(HorizontalDir(0f, 1f)))

    val stand = InfiePlacementCalculator.stand(anchor, front, 0f, viewer)
    assertEquals(anchor, stand.position)
    // Eyes (+Z) aim at the viewer: fromDirection gets the direction toward the viewer.
    val facing = InfiePlacementCalculator.facingDirection(stand.faceX, stand.faceZ)
    assertEquals(0f, facing.x, 1e-5f)
    assertEquals(-1f, facing.z, 1e-5f)

    val slot = StageLayout.panelBeside(anchor, front)
    assertTrue("panel must be on the viewer's right (world -X here), was ${slot.x}", slot.x < -0.3f)
    assertEquals(anchor.y, slot.y, 0f)
    // Same reading distance as the sign-in panel.
    assertEquals(
      SpatialHostConfig.WORKSPACE_DISTANCE_M,
      YawFollower.horizontalLength(slot.x - viewer.x, slot.z - viewer.z),
      1e-4f,
    )
    // The panel turns to face the viewer from its slot.
    val slotFront = StageLayout.panelBesideFront(front)
    val toX = viewer.x - slot.x
    val toZ = viewer.z - slot.z
    val toLength = YawFollower.horizontalLength(toX, toZ)
    assertEquals(toX / toLength, slotFront.x, 1e-4f)
    assertEquals(toZ / toLength, slotFront.z, 1e-4f)

    // Seen from the viewer, the panel's left edge clears Infie's widest point.
    val distance = SpatialHostConfig.WORKSPACE_DISTANCE_M
    val infieHalfWidth = SpatialHostConfig.INFIE_HALF_WIDTH_UNITS * SpatialHostConfig.INFIE_SCALE
    val infieEdgeRad = atan2(infieHalfWidth, distance)
    val panelEdgeRad = SpatialHostConfig.PANEL_BESIDE_YAW_RAD - atan2(SpatialHostConfig.PANEL_WIDTH_M / 2f, distance)
    val gapDeg = (panelEdgeRad - infieEdgeRad) * 180f / PI.toFloat()
    assertTrue("gap between Infie and the panel was $gapDeg deg", gapDeg >= 2f)
    // A viewer facing Infie does not count the panel as out of view.
    assertFalse(PanelPlacementCalculator.isOutOfView(viewer, Vec3(0f, 0f, 1f), slot))

    // The layout turns with the anchor: rotate the whole scene 90 degrees.
    val turnedFront = HorizontalDir(1f, 0f)
    val turnedAnchor = Vec3(-distance, 1.31f, 0f)
    val turnedSlot = StageLayout.panelBeside(turnedAnchor, turnedFront)
    assertEquals(
      distance,
      YawFollower.horizontalLength(turnedSlot.x - viewer.x, turnedSlot.z - viewer.z),
      1e-4f,
    )
    val right = StageLayout.viewerRight(turnedFront)
    assertTrue((turnedSlot.x - turnedAnchor.x) * right.x + (turnedSlot.z - turnedAnchor.z) * right.z > 0.3f)

    // At the entrance the layout re-aims at where the viewer now stands.
    val placed = PanelPlacement(anchor, front)
    val moved = StageLayout.reaim(placed, Vec3(0.75f, 1.35f, 0.75f))
    assertEquals(anchor, moved.position)
    assertEquals(1f, moved.forwardToViewer.x, 1e-5f)
    assertEquals(0f, moved.forwardToViewer.z, 1e-5f)
    assertEquals(placed, StageLayout.reaim(placed, Vec3(0.01f, 1.35f, 0.75f)))

    // Untracked or behind the layout: Infie falls back to the anchor front, never her back.
    val untracked = InfiePlacementCalculator.stand(anchor, front, 0f, null)
    assertDir(front, HorizontalDir(untracked.faceX, untracked.faceZ))
    val behind = InfiePlacementCalculator.stand(anchor, front, 0f, Vec3(0f, 1.35f, 2f))
    assertDir(front, HorizontalDir(behind.faceX, behind.faceZ))
  }

  @Test
  fun infieFadeRestoresEachGlbMaterial() {
    assertEquals(4, InfieMaterials.ORIGINALS.size)
    assertTrue(InfieMaterials.ORIGINALS[InfieMaterials.TEXTURED_INDEX].translucent)
    for (index in InfieMaterials.ORIGINALS.indices) {
      val original = InfieMaterials.ORIGINALS[index]
      val faded = InfieMaterials.albedo(index, 0.25f)
      assertEquals(0.25f, faded[3], 0f)
      val restored = InfieMaterials.albedo(index, 1f)
      assertEquals(listOf(original.r, original.g, original.b, 1f), restored.toList())
      assertEquals(0f, InfieMaterials.albedo(index, -1f)[3], 0f)
    }
  }

  @Test
  fun infieBobStopsForReducedMotion() {
    assertEquals(0f, InfiePlacementCalculator.bob(1.5f, reducedMotion = true), 0f)
    assertEquals(0f, InfiePlacementCalculator.bob(0f, reducedMotion = false), 0f)
    val peak = InfiePlacementCalculator.bob(SpatialHostConfig.INFIE_BOB_PERIOD_S / 4f, reducedMotion = false)
    assertEquals(SpatialHostConfig.INFIE_BOB_AMPLITUDE_M, peak, 1e-5f)
  }

  private fun assertDir(expected: HorizontalDir, actual: HorizontalDir) {
    assertEquals(expected.x, actual.x, 1e-5f)
    assertEquals(expected.z, actual.z, 1e-5f)
  }

  private fun JSONObject.keyNames(): Set<String> = keys().asSequence().toSet()

  private fun walkToEnd(state: MeetInfieState) {
    while (state.stepId != MeetInfieSteps.LAST) {
      when (state.stepId) {
        "facing" -> state.noteRecentered()
        "targeting" -> state.target()
      }
      assertTrue(state.next())
    }
  }
}
