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

    // After a completion, the next sign-in runs the lesson again, as a replay that
    // stores nothing new. Home follows only its end.
    val relaunchWrites = ArrayList<PersistedOnboarding>()
    val relaunched = MeetInfieState(saved.last()) { relaunchWrites.add(it) }
    assertEquals(ExperienceMode.MEET_INFIE, relaunched.mode)
    assertEquals(MeetInfieSteps.FIRST, relaunched.stepId)
    assertTrue(relaunched.replay)
    assertEquals(1, relaunched.persisted.level)
    assertEquals(MeetInfieStatus.COMPLETED, relaunched.persisted.status)
    assertFalse(relaunched.acceptsChat())
    assertFalse(relaunched.startReplay())
    walkToEnd(relaunched)
    assertTrue(relaunched.complete())
    assertEquals(ExperienceMode.HOME, relaunched.mode)
    assertTrue(relaunchWrites.isEmpty())
    assertEquals(1, relaunched.persisted.level)
    // Replay from Home runs it again, also storing nothing new.
    assertTrue(relaunched.startReplay())
    assertTrue(relaunched.replay)
    walkToEnd(relaunched)
    assertTrue(relaunched.complete())
    assertTrue(relaunchWrites.isEmpty())
  }

  /**
   * The user's report: with a stored completion, sign-in showed Home as if the tutorial
   * were over. Every sign-in starts the lesson; a stored finish or skip only makes it a
   * replay. This compiles against the 8401d22 logic, where it fails (mode was HOME).
   */
  @Test
  fun meetInfieStartsOnEverySignInAndReplaysAfterAFinishOrSkip() {
    // Never seen: the lesson, as a first run.
    val fresh = MeetInfieState(PersistedOnboarding()) {}
    assertEquals(ExperienceMode.MEET_INFIE, fresh.mode)
    assertEquals(MeetInfieSteps.FIRST, fresh.stepId)
    assertFalse(fresh.replay)
    assertEquals("meet-infie", fresh.experienceJson(reducedMotion = false).getString("mode"))

    // Stored completion or skip, read back through the persistence path: the lesson too,
    // as a replay, with what was stored kept intact.
    for ((status, level) in listOf("completed" to 1, "skipped" to 0)) {
      val writes = ArrayList<PersistedOnboarding>()
      val stored = PersistedOnboarding.fromStored(SpatialHostConfig.PREFS_SCHEMA, status, level, "reduce")
      val state = MeetInfieState(stored) { writes.add(it) }
      assertEquals(status, ExperienceMode.MEET_INFIE, state.mode)
      assertEquals(MeetInfieSteps.FIRST, state.stepId)
      assertTrue(status, state.replay)
      assertEquals(level, state.persisted.level)
      assertEquals(MotionPreference.REDUCE, state.persisted.motion)
      assertFalse("Home must not open before the lesson ends", state.acceptsChat() && state.stepId != "chat")
      val experience = state.experienceJson(reducedMotion = true)
      assertEquals("meet-infie", experience.getString("mode"))
      assertEquals("intro", experience.getString("stepId"))
      assertEquals(status, experience.getString("status"))
      assertEquals(level, experience.getInt("level"))
      assertTrue(experience.getBoolean("replay"))
      // Starting it writes nothing: completion data stays as it was.
      assertTrue(writes.isEmpty())
    }

    // An unknown schema or status counts as never seen: the lesson, as a first run.
    for (unknown in listOf(PersistedOnboarding.fromStored(0, "completed", 1, null), PersistedOnboarding.fromStored(1, "bogus", 1, null))) {
      val state = MeetInfieState(unknown) {}
      assertEquals(ExperienceMode.MEET_INFIE, state.mode)
      assertFalse(state.replay)
    }
  }

  /**
   * Repeated sign-ins share stored preferences, as on the headset. Each launch runs the
   * lesson; level 1 is written once, however often it is finished, skipped or exited.
   */
  @Test
  fun relaunchLoopRunsTheLessonEveryTimeAndAwardsTheLevelOnce() {
    var prefs = mapOf<String, Any?>()
    var saves = 0
    fun launch(): MeetInfieState {
      val stored = PersistedOnboarding.fromStored(
        schema = prefs["schema"] as Int? ?: 0,
        status = prefs["status"] as String?,
        level = prefs["level"] as Int? ?: 0,
        motion = prefs["motion"] as String?,
      )
      return MeetInfieState(stored) { next ->
        saves++
        prefs = mapOf("schema" to SpatialHostConfig.PREFS_SCHEMA, "status" to next.status.wire, "level" to next.level, "motion" to next.motion.wire)
      }
    }
    // First launch: skip.
    launch().also {
      assertEquals(ExperienceMode.MEET_INFIE, it.mode)
      assertFalse(it.replay)
      assertTrue(it.skip())
      assertEquals(ExperienceMode.HOME, it.mode)
    }
    assertEquals(1, saves)
    assertEquals("skipped", prefs["status"])
    assertEquals(0, prefs["level"])
    // Second: the lesson again, as a replay; exiting it writes nothing.
    launch().also {
      assertEquals(ExperienceMode.MEET_INFIE, it.mode)
      assertTrue(it.replay)
      assertTrue(it.skip())
    }
    assertEquals(1, saves)
    // Third: finishing it awards the first level, once.
    launch().also {
      assertEquals(ExperienceMode.MEET_INFIE, it.mode)
      walkToEnd(it)
      assertTrue(it.complete())
    }
    assertEquals(2, saves)
    assertEquals("completed", prefs["status"])
    assertEquals(1, prefs["level"])
    // Fourth and fifth: the lesson every time; finishing or exiting stores nothing new.
    repeat(2) { round ->
      launch().also {
        assertEquals(ExperienceMode.MEET_INFIE, it.mode)
        assertTrue(it.replay)
        assertEquals(1, it.persisted.level)
        if (round == 0) {
          walkToEnd(it)
          assertTrue(it.complete())
        } else {
          assertTrue(it.skip())
        }
        assertEquals(ExperienceMode.HOME, it.mode)
      }
    }
    assertEquals(2, saves)
    assertEquals(1, prefs["level"])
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

    // A relaunch after a first-run skip runs the lesson again as a replay at level 0.
    // Finishing it still awards the first level.
    val afterSkip = ArrayList<PersistedOnboarding>()
    val skipped = MeetInfieState(PersistedOnboarding(MeetInfieStatus.SKIPPED, 0)) { afterSkip.add(it) }
    assertEquals(ExperienceMode.MEET_INFIE, skipped.mode)
    assertTrue(skipped.replay)
    assertEquals(0, skipped.persisted.level)
    assertTrue(afterSkip.isEmpty())
    assertFalse(skipped.startReplay())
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

    assertFalse(session.signIn("dev@i2.app", "wrong"))
    assertTrue(session.rejected)
    assertEquals(SessionStage.SIGN_IN, session.stage)
    assertEquals("""{"stage":"sign-in","rejected":true}""", session.json().toString())

    assertTrue(session.signIn(" Dev@i2.app ", "password"))
    assertFalse(session.rejected)
    assertEquals(SessionStage.ENTRANCE, session.stage)
    assertFalse(session.isReady())
    // Already signed in: a second attempt changes nothing.
    assertFalse(session.signIn("dev@i2.app", "password"))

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
    assertEquals(EntranceKind.TUTORIAL, session.entranceKind)
    assertEquals(InfieEntrance.duration(reducedMotion = false), session.entranceSeconds, 1f / 72f + 1e-4f)
    assertEquals(SessionStage.READY, session.stage)
    assertTrue(session.isReady())
    assertEquals(1f, session.infieOpacity(reducedMotion = false), 0f)
    assertFalse(session.tick(60f, reducedMotion = false, lessonSurfaceReady = true))
    assertEquals("""{"stage":"ready","rejected":false}""", session.json().toString())

    // Reduced motion: no fade or flight, but the one-second beat before the first message stays.
    val reduced = HostSession()
    assertTrue(reduced.signIn("dev@i2.app", "password"))
    assertEquals(1f, reduced.infieOpacity(reducedMotion = true), 0f)
    var reducedTicks = 0
    while (!reduced.tick(0.05f, reducedMotion = true, lessonSurfaceReady = true)) reducedTicks++
    assertEquals(SpatialHostConfig.REDUCED_ENTRANCE_S, reduced.entranceSeconds, 0.05f + 1e-4f)
    assertTrue(InfieEntrance.duration(reducedMotion = true) < InfieEntrance.duration(reducedMotion = false))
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

    // Orbit: a full 360-degree turn around the viewer and on to her landing spot. Leftward
    // first, never reversing, never too close to the head, no faster than before.
    val o = orbitPath(anchor, viewer)
    assertEquals(false, o.wentRightFirst)
    assertTrue("she must pass behind the viewer", o.visitedBehind)
    assertEquals(InfieEntrance.ORBIT_SWEEP_RAD, o.unwrapped, 0.02f)
    assertTrue("a full turn is at least 360 degrees, was ${abs(o.unwrapped) * 180f / PI.toFloat()}", abs(o.unwrapped) >= 2f * PI.toFloat())
    assertTrue("the turn reverses: ${o.maxReverseStep}", o.maxReverseStep <= 1e-5f)
    // After the full turn she comes back in from the viewer's right and crosses straight ahead.
    assertTrue("never crossed straight ahead after the full turn", o.crossedAheadFromRight)
    // Lands 15 degrees left of center, slowing to a stop.
    assertEquals(SpatialHostConfig.INFIE_LAND_YAW_RAD, o.finalAngle, 0.5f * PI.toFloat() / 180f)
    assertTrue("still moving ${o.lastStepMeters} m at landing", o.lastStepMeters < 0.001f)
    // The earlier 345-degree, 7.5 s orbit peaked at about 1.198 m/s; this one is no faster.
    assertTrue("peak speed ${o.peakSpeed} m/s", o.peakSpeed <= 1.20f)
    assertVec(landing, InfieEntrance.stand(InfieEntrance.LANDED_AT, false, anchor, viewer, EntranceKind.TUTORIAL).position)
    assertEquals("landed", InfieEntrance.phase(InfieEntrance.LANDED_AT, reducedMotion = false, EntranceKind.TUTORIAL))
    for (i in 0..400) {
      val t = InfieEntrance.ORBIT_START + SpatialHostConfig.ORBIT_S * i / 400
      val p = InfieEntrance.stand(t, false, anchor, viewer, EntranceKind.TUTORIAL).position
      val radius = YawFollower.horizontalLength(p.x - viewer.x, p.z - viewer.z)
      assertTrue("orbit came within $radius m of the head", radius >= SpatialHostConfig.MIN_HEAD_CLEARANCE_M)
      assertTrue(radius <= SpatialHostConfig.ORBIT_RADIUS_M + 1e-3f)
      assertTrue(p.y - anchor.position.y <= SpatialHostConfig.ORBIT_LIFT_M + 1e-4f)
    }
    val steps = 400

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

  private data class OrbitPath(
    val unwrapped: Float,
    val wentRightFirst: Boolean?,
    val visitedBehind: Boolean,
    val maxReverseStep: Float,
    val crossedAheadFromRight: Boolean,
    val finalAngle: Float,
    val lastStepMeters: Float,
    val peakSpeed: Float,
  )

  /**
   * Samples the orbit at 400 steps around a still, nominal viewer, where the angle around
   * them is the path's own yaw. Angles are from straight ahead (+Z here), positive toward
   * the viewer's right (-X).
   */
  private fun orbitPath(anchor: PanelPlacement, viewer: Vec3): OrbitPath {
    val steps = 400
    var unwrapped = 0f
    var lastAngle = 0f
    var wentRightFirst: Boolean? = null
    var visitedBehind = false
    var maxReverse = 0f
    var crossedAhead = false
    var lastStep = 0f
    var peak = 0f
    var last: Vec3? = null
    val dt = SpatialHostConfig.ORBIT_S / steps
    for (i in 0..steps) {
      val t = InfieEntrance.ORBIT_START + dt * i
      val p = InfieEntrance.stand(t, false, anchor, viewer, EntranceKind.TUTORIAL).position
      val dx = p.x - viewer.x
      val dz = p.z - viewer.z
      val angle = atan2(-dx, dz)
      if (i > 0) {
        var delta = angle - lastAngle
        if (delta > PI.toFloat()) delta -= 2f * PI.toFloat()
        if (delta < -PI.toFloat()) delta += 2f * PI.toFloat()
        val before = unwrapped
        unwrapped += delta
        if (wentRightFirst == null && abs(unwrapped) > 0.05f) wentRightFirst = unwrapped > 0f
        // Leftward is negative: any positive step is a reversal.
        maxReverse = maxOf(maxReverse, delta)
        if (before > -2f * PI.toFloat() && unwrapped <= -2f * PI.toFloat()) crossedAhead = true
        val prev = last!!
        lastStep = YawFollower.horizontalLength(p.x - prev.x, p.z - prev.z)
        peak = maxOf(peak, lastStep / dt)
      }
      if (dz < -0.3f) visitedBehind = true
      lastAngle = angle
      last = p
    }
    return OrbitPath(unwrapped, wentRightFirst, visitedBehind, maxReverse, crossedAhead, unwrapped + 2f * PI.toFloat(), lastStep, peak)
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
      assertEquals(InfieEntrance.duration(reduced), run.readyAt, 1f / 72f + 1e-4f)
    }
  }

  /**
   * The user's device: stored completed (and the skipped case). Sign-in must fly the
   * whole tutorial entrance, land on the lesson's first message, and reach Home only
   * through the lesson's own end, never automatically.
   */
  @Test
  fun everySignInFliesTheTutorialIntoTheLessonThenHomeOnlyAtItsEnd() {
    val stores = listOf(
      PersistedOnboarding(),
      PersistedOnboarding.fromStored(SpatialHostConfig.PREFS_SCHEMA, "completed", 1, "system"),
      PersistedOnboarding.fromStored(SpatialHostConfig.PREFS_SCHEMA, "skipped", 0, "system"),
      PersistedOnboarding.fromStored(0, "completed", 1, null),
    )
    for (stored in stores) {
      for (reduced in listOf(false, true)) {
        val run = runSignIn(stored, reduced, bridgeReadyAt = 0f)
        val label = "${stored.status} reduced=$reduced phases=${run.phases}"
        assertEquals(label, EntranceKind.TUTORIAL, run.kind)
        assertEquals(label, if (reduced) listOf("landed") else listOf("fade", "swirl", "orbit", "landed"), run.phases)
        assertEquals(label, HostLayout.LESSON, run.layoutAfter)
        assertEquals(label, MeetInfieSteps.FIRST, run.state.stepId)
        assertEquals(label, stored.status != MeetInfieStatus.NONE, run.state.replay)
        assertEquals(label, InfieEntrance.duration(reduced), run.readyAt, 1f / 72f + 1e-4f)
        // What both pages get on the landing tick: ready, in the lesson, on its first step.
        val snapshot = JSONObject(BoundedChatState().snapshotJson(run.state.experienceJson(reduced), run.session.json()))
        assertEquals("ready", snapshot.getJSONObject("session").getString("stage"))
        assertEquals("meet-infie", snapshot.getJSONObject("experience").getString("mode"))
        assertEquals("intro", snapshot.getJSONObject("experience").getString("stepId"))
        // Continue through every step: the layout stays the lesson until Enter Home.
        val layout = { HostLayout.of(run.session.stage, run.state.mode == ExperienceMode.MEET_INFIE) }
        while (run.state.stepId != MeetInfieSteps.LAST) {
          assertEquals(label, HostLayout.LESSON, layout())
          assertFalse(run.state.complete())
          if (run.state.stepId == "targeting") assertTrue(run.state.target())
          assertTrue(run.state.next())
        }
        assertEquals(label, HostLayout.LESSON, layout())
        assertTrue(run.state.complete())
        assertEquals(label, HostLayout.HOME, layout())
        assertEquals(label, 1, run.state.persisted.level)
        assertEquals(label, MeetInfieStatus.COMPLETED, run.state.persisted.status)
      }
    }
    // Infie fades in from nothing on every sign-in, a returning user's too.
    val session = HostSession()
    assertTrue(session.signIn("dev@i2.app", "password"))
    assertEquals(0f, session.infieOpacity(reducedMotion = false), 0f)
    repeat(4) { session.tick(SpatialHostConfig.INFIE_FADE_S / 8f, reducedMotion = false, lessonSurfaceReady = true) }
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
      assertEquals(HostLayout.LESSON, run.layoutAfter)
      // Exit tutorial is the user's way to Home.
      assertFalse(state.startReplay())
      assertTrue(state.skip())
      assertEquals(HostLayout.HOME, HostLayout.of(session.stage, state.mode == ExperienceMode.MEET_INFIE))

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
    // Reduced motion: a replay from Home keeps her visible and goes straight to the lesson.
    val calm = runSignIn(PersistedOnboarding(MeetInfieStatus.COMPLETED, 1), reduced = true, bridgeReadyAt = 0f)
    assertTrue(calm.state.skip())
    assertTrue(calm.state.startReplay())
    assertTrue(calm.session.startReplayEntrance())
    assertEquals(1f, calm.session.infieOpacity(reducedMotion = true), 0f)
    assertEquals("landed", InfieEntrance.phase(0f, reducedMotion = true, EntranceKind.REPLAY))
    assertVec(landing, InfieEntrance.stand(0f, true, anchor, viewer, EntranceKind.REPLAY).position)
    var calmTicks = 0
    while (!calm.session.tick(1f / 72f, reducedMotion = true, lessonSurfaceReady = true)) assertTrue(++calmTicks < 72 * 5)
    assertEquals(HostLayout.LESSON, HostLayout.of(calm.session.stage, calm.state.mode == ExperienceMode.MEET_INFIE))
  }

  /** Whatever was stored, motion, or when the messages page connects: sign-in always ends in the lesson, never Home. */
  @Test
  fun signInNeverLandsInHome() {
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
          assertEquals(label, HostLayout.LESSON, run.layoutAfter)
          assertEquals(label, MeetInfieSteps.FIRST, run.state.stepId)
          assertEquals(label, EntranceKind.TUTORIAL, run.kind)
        }
      }
    }
  }

  /** A messages page that connects late holds Infie on her spot; it never lands on an empty scene. */
  @Test
  fun tutorialWaitsOnItsSpotForALateMessagesBridge() {
    val flight = InfieEntrance.duration(false)
    for (stored in listOf(PersistedOnboarding(), PersistedOnboarding(MeetInfieStatus.COMPLETED, 1))) {
      val late = runSignIn(stored, reduced = false, bridgeReadyAt = flight + 2f)
      assertTrue(late.waited)
      assertEquals(flight + 2f, late.readyAt, 2f / 72f)
      assertEquals(HostLayout.LESSON, late.layoutAfter)
      // Lesson commands stay refused while she waits, so nothing can skip past the first message.
      assertTrue(late.waitedWhileNotReady)
    }
    // Reduced motion waits for the page the same way.
    val calm = runSignIn(PersistedOnboarding(MeetInfieStatus.COMPLETED, 1), reduced = true, bridgeReadyAt = 3f)
    assertTrue(calm.waited)
    assertEquals(3f, calm.readyAt, 2f / 72f)
    assertEquals(HostLayout.LESSON, calm.layoutAfter)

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
   * Signs in the way SpatialHostActivity does (every sign-in runs the tutorial), then
   * ticks at 72 Hz. The messages page's bridge connects at
   * [bridgeReadyAt] seconds of entrance time, or never when null.
   */
  private fun runSignIn(stored: PersistedOnboarding, reduced: Boolean, bridgeReadyAt: Float?): SignInRun {
    val anchor = PanelPlacement(Vec3(0f, 1.31f, SpatialHostConfig.WORKSPACE_DISTANCE_M), HorizontalDir(0f, -1f))
    val viewer = StageLayout.nominalViewer(anchor)
    val landing = StageLayout.infieLanding(anchor).position
    val state = MeetInfieState(stored) {}
    val session = HostSession()
    assertEquals(HostLayout.SIGN_IN, HostLayout.of(session.stage, state.mode == ExperienceMode.MEET_INFIE))
    assertTrue(session.signIn("dev@i2.app", "password"))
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
