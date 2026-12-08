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
    assertFalse(state.replay)
    // There is no recenter step: intro goes straight to the target.
    assertFalse(state.target())
    assertTrue(state.next())
    assertEquals("targeting", state.stepId)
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

    // After a completion, a later sign-in reaches Home without running the lesson.
    val relaunchWrites = ArrayList<PersistedOnboarding>()
    val relaunched = MeetInfieState(saved.last()) { relaunchWrites.add(it) }
    assertEquals(ExperienceMode.HOME, relaunched.mode)
    assertFalse(relaunched.replay)
    assertEquals(1, relaunched.persisted.level)
    assertEquals(MeetInfieStatus.COMPLETED, relaunched.persisted.status)
    assertTrue(relaunched.acceptsChat())
    assertFalse(relaunched.next())
    assertFalse(relaunched.skip())
    assertFalse(relaunched.complete())
    // Replay is still there, runs as a replay, and stores nothing new.
    assertTrue(relaunched.startReplay())
    assertEquals(ExperienceMode.MEET_INFIE, relaunched.mode)
    assertEquals(MeetInfieSteps.FIRST, relaunched.stepId)
    assertTrue(relaunched.replay)
    walkToEnd(relaunched)
    assertTrue(relaunched.complete())
    assertEquals(ExperienceMode.HOME, relaunched.mode)
    assertTrue(relaunchWrites.isEmpty())
    assertEquals(1, relaunched.persisted.level)
  }

  @Test
  fun meetInfieStartsOnlyForFirstTimeUsersAfterSignIn() {
    // Never seen: the lesson, as a first run.
    val fresh = MeetInfieState(PersistedOnboarding()) {}
    assertEquals(ExperienceMode.MEET_INFIE, fresh.mode)
    assertEquals(MeetInfieSteps.FIRST, fresh.stepId)
    assertFalse(fresh.replay)
    assertEquals("meet-infie", fresh.experienceJson(reducedMotion = false).getString("mode"))

    // Stored completion or skip, read back through the persistence path: Home.
    for ((status, level) in listOf("completed" to 1, "skipped" to 0)) {
      val stored = PersistedOnboarding.fromStored(SpatialHostConfig.PREFS_SCHEMA, status, level, "reduce")
      val state = MeetInfieState(stored) {}
      assertEquals(ExperienceMode.HOME, state.mode)
      assertFalse(state.replay)
      assertEquals(level, state.persisted.level)
      assertEquals(MotionPreference.REDUCE, state.persisted.motion)
      val experience = state.experienceJson(reducedMotion = true)
      assertEquals("home", experience.getString("mode"))
      assertEquals(status, experience.getString("status"))
      assertEquals(level, experience.getInt("level"))
      assertFalse(experience.getBoolean("replay"))
    }

    // An unknown schema or status counts as never seen, so the lesson runs.
    assertEquals(ExperienceMode.MEET_INFIE, MeetInfieState(PersistedOnboarding.fromStored(0, "completed", 1, null)) {}.mode)
    assertEquals(ExperienceMode.MEET_INFIE, MeetInfieState(PersistedOnboarding.fromStored(1, "bogus", 1, null)) {}.mode)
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
    assertFalse(state.targeted)
    assertTrue(state.skip())
    assertTrue(state.startReplay())
    walkToEnd(state)
    assertTrue(state.complete())
    assertEquals(writes, saved.size)
    assertEquals(1, state.persisted.level)
    assertEquals(MeetInfieStatus.COMPLETED, state.persisted.status)

    // A relaunch after a first-run skip lands in Home at level 0. Replay there can
    // still award the first level on finishing.
    val afterSkip = ArrayList<PersistedOnboarding>()
    val skipped = MeetInfieState(PersistedOnboarding(MeetInfieStatus.SKIPPED, 0)) { afterSkip.add(it) }
    assertEquals(ExperienceMode.HOME, skipped.mode)
    assertFalse(skipped.replay)
    assertEquals(0, skipped.persisted.level)
    assertTrue(afterSkip.isEmpty())
    assertTrue(skipped.startReplay())
    assertTrue(skipped.replay)
    walkToEnd(skipped)
    assertTrue(skipped.complete())
    assertEquals(listOf(PersistedOnboarding(MeetInfieStatus.COMPLETED, 1)), afterSkip)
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
    assertEquals(setOf("target", "chat"), experience.getJSONObject("gates").keyNames())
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
  fun sessionSignsInOnceThenRunsTheEntranceOnActiveTime() {
    val session = HostSession()
    assertEquals(SessionStage.SIGN_IN, session.stage)
    assertEquals(0f, session.infieOpacity(reducedMotion = false), 0f)
    assertFalse(session.tick(10f, reducedMotion = false, lessonSurfaceReady = true))

    assertFalse(session.signIn("dev@i2.app", "wrong", lessonFollows = true))
    assertTrue(session.rejected)
    assertEquals(SessionStage.SIGN_IN, session.stage)
    assertEquals("""{"stage":"sign-in","rejected":true}""", session.json().toString())

    assertTrue(session.signIn(" Dev@i2.app ", "password", lessonFollows = true))
    assertFalse(session.rejected)
    assertEquals(SessionStage.ENTRANCE, session.stage)
    assertFalse(session.isReady())
    // Already signed in: a second attempt changes nothing.
    assertFalse(session.signIn("dev@i2.app", "password", lessonFollows = true))

    // Infie fades in over INFIE_FADE_S of active time.
    assertEquals(0f, session.infieOpacity(reducedMotion = false), 0f)
    // Frames advance at most 0.1 s each, so step there in frame-sized ticks.
    repeat(4) { session.tick(SpatialHostConfig.INFIE_FADE_S * 0.125f, reducedMotion = false, lessonSurfaceReady = true) }
    assertEquals(0.5f, session.infieOpacity(reducedMotion = false), 0.01f)
    assertEquals(1f, session.infieOpacity(reducedMotion = true), 0f)
    // A long hitch (a pause, a dropped frame) advances at most 0.1 s.
    session.tick(30f, reducedMotion = false, lessonSurfaceReady = true)
    assertEquals(SpatialHostConfig.INFIE_FADE_S * 0.5f + 0.1f, session.entranceSeconds, 1e-4f)

    // Ready only once the whole flight and settle have run.
    var ticks = 0
    while (!session.tick(1f / 72f, reducedMotion = false, lessonSurfaceReady = true)) {
      ticks++
      assertTrue("entrance never ended", ticks < 72 * 60)
    }
    assertEquals(InfieEntrance.duration(reducedMotion = false, EntranceKind.TUTORIAL), session.entranceSeconds, 1f / 72f + 1e-4f)
    assertEquals(SessionStage.READY, session.stage)
    assertTrue(session.isReady())
    assertEquals(1f, session.infieOpacity(reducedMotion = false), 0f)
    assertFalse(session.tick(60f, reducedMotion = false, lessonSurfaceReady = true))
    assertEquals("""{"stage":"ready","rejected":false}""", session.json().toString())

    // Reduced motion: no fade or flight, but the one-second beat before the first message stays.
    val reduced = HostSession()
    assertTrue(reduced.signIn("dev@i2.app", "password", lessonFollows = true))
    assertEquals(1f, reduced.infieOpacity(reducedMotion = true), 0f)
    var reducedTicks = 0
    while (!reduced.tick(0.05f, reducedMotion = true, lessonSurfaceReady = true)) reducedTicks++
    assertEquals(SpatialHostConfig.REDUCED_ENTRANCE_S, reduced.entranceSeconds, 0.05f + 1e-4f)
    assertTrue(InfieEntrance.duration(reducedMotion = true, EntranceKind.TUTORIAL) < InfieEntrance.duration(reducedMotion = false, EntranceKind.TUTORIAL))
  }

  @Test
  fun stageLayoutPutsInfieLeftAndTheMessagesAndHomePanelOnHerRight() {
    // Viewer at the origin looking along +Z. Spatial SDK is right-handed with +Y up,
    // so this viewer's right is world -X.
    val viewer = Vec3(0f, 1.35f, 0f)
    val distance = SpatialHostConfig.WORKSPACE_DISTANCE_M
    val front = HorizontalDir(0f, -1f)
    val anchor = PanelPlacement(Vec3(0f, 1.31f, distance), front)
    assertDir(HorizontalDir(-1f, 0f), StageLayout.viewerRight(front))
    // A viewer looking along -Z (the SDK's default forward) has +X on their right.
    assertDir(HorizontalDir(1f, 0f), StageLayout.viewerRight(HorizontalDir(0f, 1f)))
    assertVec(viewer, StageLayout.nominalViewer(anchor))
    // Yaw 0 is the anchor itself.
    assertVec(anchor.position, StageLayout.slot(anchor, 0f).position)

    val landing = StageLayout.infieLanding(anchor)
    val messages = StageLayout.messages(anchor)
    val home = StageLayout.homePanel(anchor)
    // Infie lands left of center (world +X here); messages and Home are on the viewer's right.
    assertTrue("Infie must land on the viewer's left, was ${landing.position.x}", landing.position.x > 0.1f)
    assertTrue("messages must be on the viewer's right, was ${messages.position.x}", messages.position.x < -0.1f)
    assertTrue(home.position.x < messages.position.x)
    for (slot in listOf(landing, messages, home)) {
      // Same reading distance and height as the sign-in panel, facing the viewer.
      assertEquals(anchor.position.y, slot.position.y, 0f)
      assertEquals(
        distance,
        YawFollower.horizontalLength(slot.position.x - viewer.x, slot.position.z - viewer.z),
        1e-4f,
      )
      val toX = viewer.x - slot.position.x
      val toZ = viewer.z - slot.position.z
      val toLength = YawFollower.horizontalLength(toX, toZ)
      assertEquals(toX / toLength, slot.forwardToViewer.x, 1e-4f)
      assertEquals(toZ / toLength, slot.forwardToViewer.z, 1e-4f)
      // A viewer facing ahead does not count any of them as out of view.
      assertFalse(PanelPlacementCalculator.isOutOfView(viewer, Vec3(0f, 0f, 1f), slot.position))
    }

    // Seen from the viewer, each panel's left edge clears Infie's widest point.
    val infieHalfWidth = SpatialHostConfig.INFIE_HALF_WIDTH_UNITS * SpatialHostConfig.INFIE_SCALE
    val infieRightEdge = SpatialHostConfig.INFIE_LAND_YAW_RAD + atan2(infieHalfWidth, distance)
    for ((name, yaw, width) in listOf(
      Triple("messages", SpatialHostConfig.MESSAGES_YAW_RAD, SpatialHostConfig.MESSAGES_WIDTH_M),
      Triple("home", SpatialHostConfig.HOME_PANEL_YAW_RAD, SpatialHostConfig.PANEL_WIDTH_M),
    )) {
      val leftEdge = yaw - atan2(width / 2f, distance)
      val gapDeg = (leftEdge - infieRightEdge) * 180f / PI.toFloat()
      assertTrue("gap between Infie and the $name panel was $gapDeg deg", gapDeg >= 2f)
    }

    // The layout turns with the anchor: rotate the whole scene 90 degrees.
    val turned = PanelPlacement(Vec3(-distance, 1.31f, 0f), HorizontalDir(1f, 0f))
    val right = StageLayout.viewerRight(turned.forwardToViewer)
    val turnedMessages = StageLayout.messages(turned).position
    val turnedLanding = StageLayout.infieLanding(turned).position
    assertTrue((turnedMessages.x - turned.position.x) * right.x + (turnedMessages.z - turned.position.z) * right.z > 0.1f)
    assertTrue((turnedLanding.x - turned.position.x) * right.x + (turnedLanding.z - turned.position.z) * right.z < -0.1f)

    // At the entrance the layout re-aims at where the viewer now stands.
    val moved = StageLayout.reaim(anchor, Vec3(0.75f, 1.35f, 0.75f))
    assertEquals(anchor.position, moved.position)
    assertEquals(1f, moved.forwardToViewer.x, 1e-5f)
    assertEquals(0f, moved.forwardToViewer.z, 1e-5f)
    assertEquals(anchor, StageLayout.reaim(anchor, Vec3(0.01f, 1.35f, 0.75f)))

    // Untracked or behind the layout: Infie falls back to the anchor front, never her back.
    val stand = InfiePlacementCalculator.stand(anchor.position, front, 0f, viewer)
    val facing = InfiePlacementCalculator.facingDirection(stand.faceX, stand.faceZ)
    assertEquals(0f, facing.x, 1e-5f)
    assertEquals(-1f, facing.z, 1e-5f)
    val untracked = InfiePlacementCalculator.stand(anchor.position, front, 0f, null)
    assertDir(front, HorizontalDir(untracked.faceX, untracked.faceZ))
    val behind = InfiePlacementCalculator.stand(anchor.position, front, 0f, Vec3(0f, 1.35f, 2f))
    assertDir(front, HorizontalDir(behind.faceX, behind.faceZ))
  }

  @Test
  fun entranceFadesSwirlsCirclesTheViewerOnceAndLandsLeft() {
    val distance = SpatialHostConfig.WORKSPACE_DISTANCE_M
    val anchor = PanelPlacement(Vec3(0f, 1.31f, distance), HorizontalDir(0f, -1f))
    val viewer = StageLayout.nominalViewer(anchor)
    val landing = StageLayout.infieLanding(anchor).position

    // Fade: front and center, looking at the viewer.
    val fading = InfieEntrance.stand(SpatialHostConfig.INFIE_FADE_S / 2f, false, anchor, viewer, EntranceKind.TUTORIAL)
    assertVec(anchor.position, fading.position)
    assertDir(HorizontalDir(0f, -1f), HorizontalDir(fading.faceX, fading.faceZ))
    assertEquals("fade", InfieEntrance.phase(0f, reducedMotion = false, EntranceKind.TUTORIAL))

    // Swirl: leaves the center, stays near it, and returns to it.
    var maxOffset = 0f
    for (i in 0..100) {
      val t = InfieEntrance.SWIRL_START + SpatialHostConfig.SWIRL_S * i / 100f
      val p = InfieEntrance.stand(t, false, anchor, viewer, EntranceKind.TUTORIAL).position
      val dx = p.x - anchor.position.x
      val dy = p.y - anchor.position.y
      val dz = p.z - anchor.position.z
      val offset = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)
      // The loop rises as it turns, so its reach is at most 2/sqrt(3) of the radius.
      assertTrue("swirl offset $offset", offset <= SpatialHostConfig.SWIRL_RADIUS_M * 1.155f + 1e-4f)
      maxOffset = maxOf(maxOffset, offset)
    }
    assertTrue("swirl never left the center: $maxOffset", maxOffset > 0.05f)
    assertEquals("swirl", InfieEntrance.phase(InfieEntrance.SWIRL_START + 0.1f, reducedMotion = false, EntranceKind.TUTORIAL))
    assertVec(anchor.position, InfieEntrance.stand(InfieEntrance.ORBIT_START, false, anchor, viewer, EntranceKind.TUTORIAL).position)

    // Orbit: one full turn around the viewer, rightward first, never too close to the head.
    var unwrapped = 0f
    var lastAngle = 0f
    var wentRightFirst: Boolean? = null
    var visitedBehind = false
    val steps = 400
    for (i in 0..steps) {
      val t = InfieEntrance.ORBIT_START + SpatialHostConfig.ORBIT_S * i / steps
      val p = InfieEntrance.stand(t, false, anchor, viewer, EntranceKind.TUTORIAL).position
      val dx = p.x - viewer.x
      val dz = p.z - viewer.z
      val radius = YawFollower.horizontalLength(dx, dz)
      assertTrue("orbit came within $radius m of the head", radius >= SpatialHostConfig.MIN_HEAD_CLEARANCE_M)
      assertTrue(radius <= SpatialHostConfig.ORBIT_RADIUS_M + 1e-3f)
      assertTrue(p.y - anchor.position.y <= SpatialHostConfig.ORBIT_LIFT_M + 1e-4f)
      // Angle from straight ahead (+Z), positive toward the viewer's right (-X).
      val angle = atan2(-dx, dz)
      if (i > 0) {
        var delta = angle - lastAngle
        if (delta > PI.toFloat()) delta -= 2f * PI.toFloat()
        if (delta < -PI.toFloat()) delta += 2f * PI.toFloat()
        unwrapped += delta
        if (wentRightFirst == null && abs(unwrapped) > 0.05f) wentRightFirst = unwrapped > 0f
      }
      if (dz < -0.3f) visitedBehind = true
      lastAngle = angle
    }
    assertEquals(true, wentRightFirst)
    assertTrue("she must pass behind the viewer", visitedBehind)
    assertEquals(InfieEntrance.ORBIT_SWEEP_RAD, unwrapped, 0.02f)
    assertTrue("a full turn is at least 330 degrees, was ${unwrapped * 180f / PI.toFloat()}", unwrapped >= 330f * PI.toFloat() / 180f)
    assertVec(landing, InfieEntrance.stand(InfieEntrance.LANDED_AT, false, anchor, viewer, EntranceKind.TUTORIAL).position)
    assertEquals("landed", InfieEntrance.phase(InfieEntrance.LANDED_AT, reducedMotion = false, EntranceKind.TUTORIAL))

    // A viewer who leans in toward her path still keeps the clearance.
    val leaning = Vec3(viewer.x - 0.2f, viewer.y, viewer.z + 0.1f)
    for (i in 0..steps) {
      val t = InfieEntrance.ORBIT_START + SpatialHostConfig.ORBIT_S * i / steps
      val p = InfieEntrance.stand(t, false, anchor, leaning, EntranceKind.TUTORIAL).position
      assertTrue(YawFollower.horizontalLength(p.x - leaning.x, p.z - leaning.z) >= SpatialHostConfig.MIN_HEAD_CLEARANCE_M - 1e-4f)
    }

    // Reduced motion: at the landing spot from the first frame, still facing the viewer.
    for (t in listOf(0f, 0.5f, 5f)) {
      val reduced = InfieEntrance.stand(t, true, anchor, viewer, EntranceKind.TUTORIAL)
      assertVec(landing, reduced.position)
      assertEquals("landed", InfieEntrance.phase(t, reducedMotion = true, EntranceKind.TUTORIAL))
    }
    // Lost tracking: she keeps flying the nominal path and faces the nominal viewer.
    val lost = InfieEntrance.stand(InfieEntrance.ORBIT_START + 1f, false, anchor, null, EntranceKind.TUTORIAL)
    val nominal = InfieEntrance.stand(InfieEntrance.ORBIT_START + 1f, false, anchor, viewer, EntranceKind.TUTORIAL)
    assertVec(nominal.position, lost.position)
  }

  /**
   * The reported regression: Infie spun around after sign-in and then Home (an Infie
   * chat) showed instead of the lesson. The orbit is the start of Meet Infie, so every
   * entrance that flies must land straight into the lesson's first message.
   */
  @Test
  fun firstRunEntranceLandsStraightIntoTheFirstLessonMessage() {
    for (reduced in listOf(false, true)) {
      val run = runSignIn(PersistedOnboarding(), reduced, bridgeReadyAt = 0f)
      assertEquals(EntranceKind.TUTORIAL, run.kind)
      if (!reduced) {
        assertEquals(listOf("fade", "swirl", "orbit", "landed"), run.phases)
      } else {
        assertEquals(listOf("landed"), run.phases)
      }
      assertEquals(HostLayout.LESSON, run.layoutAfter)
      assertEquals(ExperienceMode.MEET_INFIE, run.state.mode)
      assertEquals(MeetInfieSteps.FIRST, run.state.stepId)
      assertFalse(run.state.replay)
      // What both pages receive on the landing tick: ready, in the lesson, on its first step.
      val snapshot = JSONObject(
        BoundedChatState().snapshotJson(run.state.experienceJson(reduced), run.session.json()),
      )
      assertEquals("ready", snapshot.getJSONObject("session").getString("stage"))
      assertEquals("meet-infie", snapshot.getJSONObject("experience").getString("mode"))
      assertEquals("intro", snapshot.getJSONObject("experience").getString("stepId"))
      assertEquals(InfieEntrance.duration(reduced, EntranceKind.TUTORIAL), run.readyAt, 1f / 72f + 1e-4f)
    }
  }

  @Test
  fun storedFinishOrSkipNeverFliesTheOrbitAndOpensHome() {
    for ((status, level) in listOf("completed" to 1, "skipped" to 0)) {
      for (reduced in listOf(false, true)) {
        val stored = PersistedOnboarding.fromStored(SpatialHostConfig.PREFS_SCHEMA, status, level, "system")
        // The messages page never connecting must not hold up Home.
        val run = runSignIn(stored, reduced, bridgeReadyAt = null)
        assertEquals(EntranceKind.RETURN, run.kind)
        assertFalse("$status reduced=$reduced flew ${run.phases}", run.phases.any { it in FLIGHT_PHASES })
        assertTrue("Infie must stay on her landing spot", run.alwaysAtLanding)
        assertEquals(HostLayout.HOME, run.layoutAfter)
        assertEquals(ExperienceMode.HOME, run.state.mode)
        assertEquals(level, run.state.persisted.level)
        val expected = if (reduced) SpatialHostConfig.REDUCED_ENTRANCE_S else SpatialHostConfig.INFIE_FADE_S + SpatialHostConfig.LAND_SETTLE_S
        assertEquals(expected, run.readyAt, 1f / 72f + 1e-4f)
      }
    }
    // Arriving for Home still fades her in, without the flight.
    val session = HostSession()
    assertTrue(session.signIn("dev@i2.app", "password", lessonFollows = false))
    assertEquals(0f, session.infieOpacity(reducedMotion = false), 0f)
    repeat(4) { session.tick(SpatialHostConfig.INFIE_FADE_S / 8f, reducedMotion = false, lessonSurfaceReady = false) }
    assertEquals(0.5f, session.infieOpacity(reducedMotion = false), 0.01f)
  }

  @Test
  fun replayFromHomeFliesTheEntranceAgainThenRunsTheLesson() {
    val distance = SpatialHostConfig.WORKSPACE_DISTANCE_M
    val anchor = PanelPlacement(Vec3(0f, 1.31f, distance), HorizontalDir(0f, -1f))
    val viewer = StageLayout.nominalViewer(anchor)
    val landing = StageLayout.infieLanding(anchor).position
    for (status in listOf("completed", "skipped")) {
      val stored = PersistedOnboarding.fromStored(SpatialHostConfig.PREFS_SCHEMA, status, if (status == "completed") 1 else 0, null)
      val run = runSignIn(stored, reduced = false, bridgeReadyAt = 0f)
      val session = run.session
      val state = run.state
      assertEquals(HostLayout.HOME, run.layoutAfter)

      // Replay is refused until Home is ready, and starts the tutorial's entrance there.
      assertFalse(HostSession().startReplayEntrance())
      assertTrue(state.startReplay())
      assertTrue(session.startReplayEntrance())
      assertFalse(session.startReplayEntrance())
      assertEquals(EntranceKind.REPLAY, session.entranceKind)
      assertEquals(HostLayout.ENTRANCE, HostLayout.of(session.stage, state.mode == ExperienceMode.MEET_INFIE))
      // She is already visible: no fade, and the flight starts exactly where she stands.
      assertEquals(1f, session.infieOpacity(reducedMotion = false), 0f)
      assertVec(landing, InfieEntrance.stand(0f, false, anchor, viewer, EntranceKind.REPLAY).position)
      assertVec(anchor.position, InfieEntrance.stand(InfieEntrance.SWIRL_START, false, anchor, viewer, EntranceKind.REPLAY).position)
      assertVec(landing, InfieEntrance.stand(InfieEntrance.LANDED_AT, false, anchor, viewer, EntranceKind.REPLAY).position)

      val phases = ArrayList<String>()
      var ticks = 0
      while (!session.tick(1f / 72f, reducedMotion = false, lessonSurfaceReady = true)) {
        val phase = InfieEntrance.phase(session.entranceSeconds, false, session.entranceKind)
        if (phases.lastOrNull() != phase) phases.add(phase)
        assertTrue(++ticks < 72 * 60)
      }
      assertEquals(listOf("glide", "swirl", "orbit", "landed"), phases)
      assertEquals(HostLayout.LESSON, HostLayout.of(session.stage, state.mode == ExperienceMode.MEET_INFIE))
      assertEquals(MeetInfieSteps.FIRST, state.stepId)
      assertTrue(state.replay)
    }
  }

  /** Whatever was stored, motion, or when the messages page connects: a flight always ends in the lesson. */
  @Test
  fun theOrbitNeverPlaysWithoutTheLessonAfterIt() {
    val stores = listOf(
      PersistedOnboarding(),
      PersistedOnboarding(MeetInfieStatus.COMPLETED, 1),
      PersistedOnboarding(MeetInfieStatus.SKIPPED, 0),
      PersistedOnboarding.fromStored(0, "completed", 1, null),
    )
    for (stored in stores) {
      for (reduced in listOf(false, true)) {
        for (bridgeReadyAt in listOf(0f, 3f, 14f, null)) {
          val run = runSignIn(stored, reduced, bridgeReadyAt)
          val label = "$stored reduced=$reduced bridge=$bridgeReadyAt phases=${run.phases}"
          if (run.phases.any { it in FLIGHT_PHASES }) {
            assertEquals(label, HostLayout.LESSON, run.layoutAfter)
            assertEquals(label, MeetInfieSteps.FIRST, run.state.stepId)
          }
          val lessonFollows = stored.status == MeetInfieStatus.NONE
          assertEquals(label, if (lessonFollows) HostLayout.LESSON else HostLayout.HOME, run.layoutAfter)
        }
      }
    }
  }

  /** A messages page that connects late holds Infie on her spot; it never lands on an empty scene. */
  @Test
  fun tutorialWaitsOnItsSpotForALateMessagesBridge() {
    val flight = InfieEntrance.duration(false, EntranceKind.TUTORIAL)
    val late = runSignIn(PersistedOnboarding(), reduced = false, bridgeReadyAt = flight + 2f)
    assertTrue(late.waited)
    assertEquals(flight + 2f, late.readyAt, 2f / 72f)
    assertEquals(HostLayout.LESSON, late.layoutAfter)
    // Lesson commands stay refused while she waits, so nothing can skip past the first message.
    assertTrue(late.waitedWhileNotReady)

    // Connected before she lands: no wait at all.
    val early = runSignIn(PersistedOnboarding(), reduced = false, bridgeReadyAt = 3f)
    assertFalse(early.waited)
    assertEquals(flight, early.readyAt, 1f / 72f + 1e-4f)

    // Never connects: after the cap the lesson layout shows anyway, so a load error is visible.
    val never = runSignIn(PersistedOnboarding(), reduced = false, bridgeReadyAt = null)
    assertTrue(never.waited)
    assertEquals(flight + SpatialHostConfig.LESSON_SURFACE_WAIT_MAX_S, never.readyAt, 2f / 72f)
    assertEquals(HostLayout.LESSON, never.layoutAfter)
  }

  private data class SignInRun(
    val session: HostSession,
    val state: MeetInfieState,
    val kind: EntranceKind,
    val phases: List<String>,
    val readyAt: Float,
    val layoutAfter: HostLayout,
    val alwaysAtLanding: Boolean,
    val waited: Boolean,
    val waitedWhileNotReady: Boolean,
  )

  /**
   * Signs in the way SpatialHostActivity does (the lesson follows only when the stored
   * state starts in it), then ticks at 72 Hz. The messages page's bridge connects at
   * [bridgeReadyAt] seconds of entrance time, or never when null.
   */
  private fun runSignIn(stored: PersistedOnboarding, reduced: Boolean, bridgeReadyAt: Float?): SignInRun {
    val anchor = PanelPlacement(Vec3(0f, 1.31f, SpatialHostConfig.WORKSPACE_DISTANCE_M), HorizontalDir(0f, -1f))
    val viewer = StageLayout.nominalViewer(anchor)
    val landing = StageLayout.infieLanding(anchor).position
    val state = MeetInfieState(stored) {}
    val session = HostSession()
    assertEquals(HostLayout.SIGN_IN, HostLayout.of(session.stage, state.mode == ExperienceMode.MEET_INFIE))
    assertTrue(session.signIn("dev@i2.app", "password", lessonFollows = state.mode == ExperienceMode.MEET_INFIE))
    val kind = session.entranceKind
    val phases = ArrayList<String>()
    var alwaysAtLanding = true
    var waited = false
    var waitedWhileNotReady = true
    var ticks = 0
    while (true) {
      assertEquals(HostLayout.ENTRANCE, HostLayout.of(session.stage, state.mode == ExperienceMode.MEET_INFIE))
      val bridge = bridgeReadyAt != null && session.entranceSeconds >= bridgeReadyAt
      if (session.tick(1f / 72f, reduced, lessonSurfaceReady = bridge)) break
      val phase = InfieEntrance.phase(session.entranceSeconds, reduced, kind)
      if (phases.lastOrNull() != phase) phases.add(phase)
      val stand = InfieEntrance.stand(session.entranceSeconds, reduced, anchor, viewer, kind)
      val dx = stand.position.x - landing.x
      val dz = stand.position.z - landing.z
      if (abs(dx) > 1e-4f || abs(dz) > 1e-4f || abs(stand.position.y - landing.y) > 1e-4f) alwaysAtLanding = false
      if (session.waitingForLesson) {
        waited = true
        // While she waits she holds her landing spot.
        assertVec(landing, stand.position)
        if (session.isReady()) waitedWhileNotReady = false
      }
      assertTrue("entrance never ended", ++ticks < 72 * 60)
    }
    if (phases.lastOrNull() != "landed") phases.add("landed")
    return SignInRun(
      session = session,
      state = state,
      kind = kind,
      phases = phases,
      readyAt = session.entranceSeconds,
      layoutAfter = HostLayout.of(session.stage, state.mode == ExperienceMode.MEET_INFIE),
      alwaysAtLanding = alwaysAtLanding,
      waited = waited,
      waitedWhileNotReady = waitedWhileNotReady,
    )
  }

  @Test
  fun controllerAContinuesOncePerPressOnlyDuringTheLesson() {
    val input = JSONObject(PanelProtocol.CONTINUE_INPUT)
    assertEquals(setOf("version", "type"), input.keyNames())
    assertEquals(1, input.getInt("version"))
    assertEquals("input.continue", input.getString("type"))
    // The panel cannot send it back as a command.
    assertNull(PanelProtocol.parseCommand(PanelProtocol.CONTINUE_INPUT))
    val gate = ContinueButtonGate()
    assertFalse(gate.accept(pressed = false, nowSeconds = 1f, lessonShowing = true))
    assertFalse(gate.accept(pressed = true, nowSeconds = 1f, lessonShowing = false))
    assertTrue(gate.accept(pressed = true, nowSeconds = 1f, lessonShowing = true))
    // A second press inside the debounce window is ignored.
    assertFalse(gate.accept(pressed = true, nowSeconds = 1f + SpatialHostConfig.CONTINUE_DEBOUNCE_S / 2f, lessonShowing = true))
    assertTrue(gate.accept(pressed = true, nowSeconds = 1.01f + SpatialHostConfig.CONTINUE_DEBOUNCE_S, lessonShowing = true))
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

  private fun assertVec(expected: Vec3, actual: Vec3) {
    assertEquals(expected.x, actual.x, 1e-4f)
    assertEquals(expected.y, actual.y, 1e-4f)
    assertEquals(expected.z, actual.z, 1e-4f)
  }

  private fun assertDir(expected: HorizontalDir, actual: HorizontalDir) {
    assertEquals(expected.x, actual.x, 1e-5f)
    assertEquals(expected.z, actual.z, 1e-5f)
  }

  private fun JSONObject.keyNames(): Set<String> = keys().asSequence().toSet()

  private companion object {
    /** Phases where Infie flies; they belong to the lesson. */
    val FLIGHT_PHASES = setOf("glide", "swirl", "orbit")
  }

  private fun walkToEnd(state: MeetInfieState) {
    while (state.stepId != MeetInfieSteps.LAST) {
      if (state.stepId == "targeting") state.target()
      assertTrue(state.next())
    }
  }
}
