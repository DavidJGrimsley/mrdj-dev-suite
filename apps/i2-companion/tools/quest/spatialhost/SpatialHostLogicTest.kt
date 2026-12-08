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
  fun boundedChatStateTracksChronologicalRolesBackPopAndHomeArrivalWithinCap() {
    val state = BoundedChatState()
    state.startTutorialStream()
    assertEquals(1, state.size())
    assertEquals(ChatRole.ASSISTANT, state.lastMessage()?.role)
    assertEquals(MeetInfieCopy.INTRO_LINE, state.lastMessage()?.text)

    assertTrue(state.appendStepLine("teach", MeetInfieStatus.NONE))
    assertEquals(MeetInfieCopy.TEACH_LINE, state.lastMessage()?.text)
    // Back pops only the undone step's trailing assistant line so advancing never duplicates.
    assertTrue(state.popTrailingTag("step:teach"))
    assertEquals(1, state.size())
    assertFalse(state.popTrailingTag("step:teach"))
    assertTrue(state.appendStepLine("teach", MeetInfieStatus.NONE))
    assertTrue(state.appendStepLine("targeting", MeetInfieStatus.NONE))
    assertTrue(state.appendStepLine("chat", MeetInfieStatus.NONE))
    assertTrue(state.appendMessage("Hello Infie", ChatRole.USER))
    assertTrue(state.appendStepLine("enter-home", MeetInfieStatus.NONE))
    state.appendHomeArrival()

    val snap = JSONObject(state.snapshotJson())
    val arr = snap.getJSONArray("messages")
    assertEquals(8, arr.length())
    assertEquals("assistant", arr.getJSONObject(0).getString("role"))
    assertEquals("user", arr.getJSONObject(4).getString("role"))
    assertEquals("Hello Infie", arr.getJSONObject(4).getString("text"))
    assertEquals(MeetInfieCopy.HOME_ARRIVED_LINE, arr.getJSONObject(6).getString("text"))
    assertEquals(MeetInfieCopy.HOME_PROMPT_LINE, arr.getJSONObject(7).getString("text"))

    // Early exit from explicit replay adds the prompt once and never appends "And now we're Home".
    val earlyExit = BoundedChatState()
    earlyExit.startTutorialStream()
    earlyExit.ensureHomePromptAfterEarlyExit()
    earlyExit.ensureHomePromptAfterEarlyExit()
    assertEquals(2, earlyExit.size())
    assertEquals(MeetInfieCopy.HOME_PROMPT_LINE, earlyExit.lastMessage()?.text)

    // Snapshot size cap still holds under worst-case escaped payloads.
    val capState = BoundedChatState()
    val escapedPayload = "\u0001".repeat(SpatialHostConfig.CHAT_TEXT_MAX_CHARS - 1) + "a"
    for (i in 1..40) {
      assertTrue("message $i should succeed", capState.appendMessage(escapedPayload))
      val json = capState.snapshotJson()
      assertTrue(
        "snapshot length ${json.length} exceeded cap",
        json.length <= SpatialHostConfig.SNAPSHOT_MAX_CHARS,
      )
    }
    assertTrue(capState.size() in 1..SpatialHostConfig.CHAT_MESSAGE_MAX_COUNT)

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
    assertEquals(PanelCommand.OnboardingContinue, PanelProtocol.parseCommand("""{"version":1,"type":"onboarding.continue"}"""))
    assertEquals(
      PanelCommand.OnboardingRevealed(3),
      PanelProtocol.parseCommand("""{"version":1,"type":"onboarding.revealed","messageId":3}"""),
    )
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
      """{"version":1,"type":"onboarding.continue","source":"tap"}""",
      """{"version":1,"type":"onboarding.revealed","messageId":0}""",
      """{"version":1,"type":"onboarding.revealed","messageId":-1}""",
      """{"version":1,"type":"onboarding.revealed","messageId":"1"}""",
      """{"version":1,"type":"onboarding.revealed"}""",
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
  fun meetInfieFirstCompletionAwardsLevelAndUsesDistinctExplicitReplay() {
    assertEquals(listOf("intro", "teach", "targeting", "chat", "enter-home"), MeetInfieSteps.IDS)
    assertFalse("windows" in MeetInfieSteps.IDS)
    assertEquals(
      "I'm going to teach you how to use this VR experience and build projects in a whole new way.",
      MeetInfieCopy.TEACH_LINE,
    )

    val saved = ArrayList<PersistedOnboarding>()
    val state = MeetInfieState(PersistedOnboarding()) { saved.add(it) }
    assertEquals(ExperienceMode.MEET_INFIE, state.mode)
    assertEquals("intro", state.stepId)
    assertFalse(state.back())
    assertFalse(state.complete())
    assertFalse(state.replay)
    // Normal flow cannot skip/exit early.
    assertFalse(state.skip())
    assertFalse(state.target())

    // Step 2: teach (inserted after intro, Back allowed).
    assertTrue(state.next())
    assertEquals("teach", state.stepId)
    assertTrue(state.canGoBack())
    assertTrue(state.back())
    assertEquals("intro", state.stepId)
    assertTrue(state.next())
    assertEquals("teach", state.stepId)

    // Step 3: targeting (requires target hit, Back allowed).
    assertTrue(state.next())
    assertEquals("targeting", state.stepId)
    assertFalse(state.next())
    assertTrue(state.target())
    assertTrue(state.canGoBack())
    assertTrue(state.next())

    // Step 4: chat (Back removed; composer opens and stays open through enter-home & Home).
    assertEquals("chat", state.stepId)
    assertFalse(state.canGoBack())
    assertFalse(state.back())
    assertTrue(state.acceptsChat())
    state.noteChatSent()
    assertTrue(state.chatted)

    // Step 5: enter-home (no windows step; Back stays removed; composer stays open).
    assertTrue(state.next())
    assertEquals("enter-home", state.stepId)
    assertFalse(state.canGoBack())
    assertFalse(state.back())
    assertTrue(state.acceptsChat())
    assertFalse(state.next())
    assertTrue(saved.isEmpty())

    // Complete -> Home, awards level 1 once.
    assertTrue(state.complete())
    assertEquals(ExperienceMode.HOME, state.mode)
    assertEquals(listOf(PersistedOnboarding(MeetInfieStatus.COMPLETED, 1)), saved)
    assertTrue(state.acceptsChat())
    assertFalse(state.next())
    assertFalse(state.skip())

    // Repeated sign-in after completion is STILL normal flow (replay = false, skip refused),
    // while keeping stored completion/level 1 intact so level 1 is not awarded again.
    val relaunchWrites = ArrayList<PersistedOnboarding>()
    val relaunched = MeetInfieState(saved.last()) { relaunchWrites.add(it) }
    assertEquals(ExperienceMode.MEET_INFIE, relaunched.mode)
    assertEquals(MeetInfieSteps.FIRST, relaunched.stepId)
    assertFalse("automatic sign-in must not be conflated with explicit replay", relaunched.replay)
    assertFalse(relaunched.skip())
    assertEquals(1, relaunched.persisted.level)
    assertEquals(MeetInfieStatus.COMPLETED, relaunched.persisted.status)
    assertFalse(relaunched.acceptsChat())
    assertFalse(relaunched.startReplay())
    walkToEnd(relaunched)
    assertTrue(relaunched.complete())
    assertEquals(ExperienceMode.HOME, relaunched.mode)
    assertTrue(relaunchWrites.isEmpty())
    assertEquals(1, relaunched.persisted.level)

    // Explicit Replay from Home sets replay = true and enables Exit tutorial (skip).
    assertTrue(relaunched.startReplay())
    assertTrue(relaunched.replay)
    assertTrue(relaunched.skip())
    assertEquals(ExperienceMode.HOME, relaunched.mode)
    assertFalse(relaunched.replay)
    assertTrue(relaunchWrites.isEmpty())
    assertEquals(1, relaunched.persisted.level)

    // Finishing an explicit replay also writes nothing new.
    assertTrue(relaunched.startReplay())
    assertTrue(relaunched.replay)
    walkToEnd(relaunched)
    assertTrue(relaunched.complete())
    assertFalse(relaunched.replay)
    assertTrue(relaunchWrites.isEmpty())
  }

  /**
   * Every sign-in runs the normal tutorial flow (replay = false), even when completion
   * or a prior skip was stored, while preserving stored status and level.
   */
  @Test
  fun meetInfieStartsInNormalFlowOnEverySignInWithoutConflatingStoredCompletion() {
    val fresh = MeetInfieState(PersistedOnboarding()) {}
    assertEquals(ExperienceMode.MEET_INFIE, fresh.mode)
    assertEquals(MeetInfieSteps.FIRST, fresh.stepId)
    assertFalse(fresh.replay)
    assertEquals("meet-infie", fresh.experienceJson(reducedMotion = false).getString("mode"))

    for ((status, level) in listOf("completed" to 1, "skipped" to 0)) {
      val writes = ArrayList<PersistedOnboarding>()
      val stored = PersistedOnboarding.fromStored(SpatialHostConfig.PREFS_SCHEMA, status, level, "reduce")
      val state = MeetInfieState(stored) { writes.add(it) }
      assertEquals(status, ExperienceMode.MEET_INFIE, state.mode)
      assertEquals(MeetInfieSteps.FIRST, state.stepId)
      assertFalse("$status sign-in must keep replay=false", state.replay)
      assertFalse("$status sign-in must not accept early skip", state.skip())
      assertEquals(level, state.persisted.level)
      assertEquals(MotionPreference.REDUCE, state.persisted.motion)
      assertFalse("Home must not open before the lesson ends", state.acceptsChat())
      val experience = state.experienceJson(reducedMotion = true)
      assertEquals("meet-infie", experience.getString("mode"))
      assertEquals("intro", experience.getString("stepId"))
      assertEquals(status, experience.getString("status"))
      assertEquals(level, experience.getInt("level"))
      assertFalse(experience.getBoolean("replay"))
      assertTrue(writes.isEmpty())
    }

    for (unknown in listOf(PersistedOnboarding.fromStored(0, "completed", 1, null), PersistedOnboarding.fromStored(1, "bogus", 1, null))) {
      val state = MeetInfieState(unknown) {}
      assertEquals(ExperienceMode.MEET_INFIE, state.mode)
      assertFalse(state.replay)
    }
  }

  /**
   * Repeated sign-ins share stored preferences, as on the headset. Each launch runs normal
   * tutorial flow; level 1 is written once, and explicit Replay from Home enables Exit tutorial.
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
    // First launch: normal flow completes and awards level 1 once.
    launch().also {
      assertEquals(ExperienceMode.MEET_INFIE, it.mode)
      assertFalse(it.replay)
      assertFalse(it.skip())
      walkToEnd(it)
      assertTrue(it.complete())
      assertEquals(ExperienceMode.HOME, it.mode)
    }
    assertEquals(1, saves)
    assertEquals("completed", prefs["status"])
    assertEquals(1, prefs["level"])

    // Second launch: automatic sign-in is still normal flow (replay=false); finishing writes nothing.
    launch().also {
      assertEquals(ExperienceMode.MEET_INFIE, it.mode)
      assertFalse(it.replay)
      assertFalse(it.skip())
      assertEquals(1, it.persisted.level)
      walkToEnd(it)
      assertTrue(it.complete())
      assertEquals(ExperienceMode.HOME, it.mode)
      // Explicit Replay from Home sets replay=true and allows Exit tutorial without lowering level.
      assertTrue(it.startReplay())
      assertTrue(it.replay)
      assertTrue(it.skip())
      assertEquals(ExperienceMode.HOME, it.mode)
      assertFalse(it.replay)
    }
    assertEquals(1, saves)
    assertEquals(1, prefs["level"])

    // Legacy stored "skipped" preference still runs normal flow on sign-in and awards level 1 on finish.
    val legacySkipped = PersistedOnboarding.fromStored(SpatialHostConfig.PREFS_SCHEMA, "skipped", 0, null)
    val afterSkipWrites = ArrayList<PersistedOnboarding>()
    val afterSkip = MeetInfieState(legacySkipped) { afterSkipWrites.add(it) }
    assertEquals(ExperienceMode.MEET_INFIE, afterSkip.mode)
    assertFalse(afterSkip.replay)
    assertFalse(afterSkip.skip())
    walkToEnd(afterSkip)
    assertTrue(afterSkip.complete())
    assertEquals(listOf(PersistedOnboarding(MeetInfieStatus.COMPLETED, 1)), afterSkipWrites)
  }

  @Test
  fun explicitReplayNeverLowersTheLevel() {
    val saved = ArrayList<PersistedOnboarding>()
    val state = MeetInfieState(PersistedOnboarding(MeetInfieStatus.COMPLETED, 1)) { saved.add(it) }
    walkToEnd(state)
    assertTrue(state.complete())
    assertTrue(saved.isEmpty())

    // Explicit replay: exit early or finish both preserve level 1 without writing.
    assertTrue(state.startReplay())
    assertTrue(state.replay)
    assertFalse(state.targeted)
    assertTrue(state.skip())
    assertFalse(state.replay)
    assertTrue(state.startReplay())
    walkToEnd(state)
    assertTrue(state.complete())
    assertTrue(saved.isEmpty())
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

    // Infie fades in smoothly via smoothstep over INFIE_FADE_S of active time.
    assertEquals(0f, session.infieOpacity(reducedMotion = false), 0f)
    // Frames advance at most 0.1 s each, so step there in frame-sized ticks.
    repeat(10) { session.tick(SpatialHostConfig.INFIE_FADE_S * 0.05f, reducedMotion = false, lessonSurfaceReady = true) }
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
    // Infie lands left of center (world +X here); unified experience surface (Lesson & Home) sits identically on her right.
    assertTrue("Infie must land on the viewer's left, was ${landing.position.x}", landing.position.x > 0.1f)
    assertTrue("messages must be on the viewer's right, was ${messages.position.x}", messages.position.x < -0.1f)
    assertVec(messages.position, home.position)
    assertDir(messages.forwardToViewer, home.forwardToViewer)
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

    // Seen from the viewer, the unified 0.58 x 0.54 m panel's left edge clears Infie's widest point by >= 2 deg.
    val infieHalfWidth = SpatialHostConfig.INFIE_HALF_WIDTH_UNITS * SpatialHostConfig.INFIE_SCALE
    val infieRightEdge = SpatialHostConfig.INFIE_LAND_YAW_RAD + atan2(infieHalfWidth, distance)
    val leftEdge = SpatialHostConfig.EXPERIENCE_YAW_RAD - atan2(SpatialHostConfig.MESSAGES_WIDTH_M / 2f, distance)
    val gapDeg = (leftEdge - infieRightEdge) * 180f / PI.toFloat()
    assertTrue("gap between Infie and unified experience panel was $gapDeg deg", gapDeg >= 2f)

    // System recenter after user walks and turns: computeFrontPose places a fresh anchor and slots follow.
    val walkedViewer = Vec3(2.0f, 1.48f, -1.2f)
    val walkedLook = Vec3(-1f, 0f, 0f)
    val recentered = PanelPlacementCalculator.computeFrontPose(walkedViewer, walkedLook)!!
    val recenteredMessages = StageLayout.messages(recentered)
    val recenteredInfie = StageLayout.infieLanding(recentered)
    assertFalse(PanelPlacementCalculator.isOutOfView(walkedViewer, walkedLook, recenteredMessages.position))
    assertFalse(PanelPlacementCalculator.isOutOfView(walkedViewer, walkedLook, recenteredInfie.position))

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
  fun entranceFadesFromFarAwaySwirlsInContinuouslyOrbits360AndLandsLeft() {
    val distance = SpatialHostConfig.WORKSPACE_DISTANCE_M
    val anchor = PanelPlacement(Vec3(0f, 1.31f, distance), HorizontalDir(0f, -1f))
    val viewer = StageLayout.nominalViewer(anchor)
    val landing = StageLayout.infieLanding(anchor).position

    // Starts far away (ENTRANCE_START_DISTANCE_M ahead of viewer), elevated, looking at viewer.
    val start = InfieEntrance.stand(0f, false, anchor, viewer, EntranceKind.TUTORIAL)
    val startDist = YawFollower.horizontalLength(start.position.x - viewer.x, start.position.z - viewer.z)
    assertEquals(SpatialHostConfig.ENTRANCE_START_DISTANCE_M, startDist, 1e-3f)
    assertEquals(anchor.position.y + SpatialHostConfig.ENTRANCE_START_LIFT_M, start.position.y, 1e-3f)
    assertDir(HorizontalDir(0f, -1f), HorizontalDir(start.faceX, start.faceZ))
    assertEquals("fade-approach", InfieEntrance.phase(0f, reducedMotion = false, EntranceKind.TUTORIAL))

    // Approach: comes closer while swirling laterally and vertically, reaching anchor.position at ORBIT_START.
    var maxSideways = 0f
    var prevDist = startDist
    for (i in 1..100) {
      val t = SpatialHostConfig.APPROACH_S * i / 100f
      val p = InfieEntrance.stand(t, false, anchor, viewer, EntranceKind.TUTORIAL).position
      val alongAhead = p.z - viewer.z
      assertTrue("approach must move monotonically closer at step $i", alongAhead <= prevDist + 1e-4f)
      prevDist = alongAhead
      maxSideways = maxOf(maxSideways, abs(p.x - viewer.x))
    }
    assertTrue("swirling approach must arc laterally, max was $maxSideways", maxSideways > 0.10f)
    assertEquals("swirl", InfieEntrance.phase(SpatialHostConfig.INFIE_FADE_S + 0.1f, reducedMotion = false, EntranceKind.TUTORIAL))
    assertVec(anchor.position, InfieEntrance.stand(InfieEntrance.ORBIT_START, false, anchor, viewer, EntranceKind.TUTORIAL).position)

    // C¹ continuity check: velocity vector just before ORBIT_START matches velocity just after ORBIT_START.
    for (kind in listOf(EntranceKind.TUTORIAL, EntranceKind.REPLAY)) {
      val tJoin = InfieEntrance.orbitStart(kind)
      val eps = 0.002f
      val pPrev = InfieEntrance.stand(tJoin - eps, false, anchor, viewer, kind).position
      val pJoin = InfieEntrance.stand(tJoin, false, anchor, viewer, kind).position
      val pNext = InfieEntrance.stand(tJoin + eps, false, anchor, viewer, kind).position
      val vxBefore = (pJoin.x - pPrev.x) / eps
      val vyBefore = (pJoin.y - pPrev.y) / eps
      val vzBefore = (pJoin.z - pPrev.z) / eps
      val vxAfter = (pNext.x - pJoin.x) / eps
      val vyAfter = (pNext.y - pJoin.y) / eps
      val vzAfter = (pNext.z - pJoin.z) / eps
      val dv = kotlin.math.sqrt(
        (vxAfter - vxBefore) * (vxAfter - vxBefore) +
          (vyAfter - vyBefore) * (vyAfter - vyBefore) +
          (vzAfter - vzBefore) * (vzAfter - vzBefore),
      )
      assertTrue("C¹ velocity discontinuity at $kind orbit join: dv=$dv m/s", dv < 0.08f)
    }

    // Shortened magical full 360-degree orbit around the viewer and on to her landing spot.
    assertTrue("orbit should be shortened below 6.5 s", SpatialHostConfig.ORBIT_S <= 6.5f)
    assertTrue("total entrance should be under 9 s", InfieEntrance.duration(false) < 9.0f)
    val o = orbitPath(anchor, viewer)
    assertEquals(false, o.wentRightFirst)
    assertTrue("she must pass behind the viewer", o.visitedBehind)
    assertEquals(InfieEntrance.ORBIT_SWEEP_RAD, o.unwrapped, 0.02f)
    assertTrue("a full turn is at least 360 degrees, was ${abs(o.unwrapped) * 180f / PI.toFloat()}", abs(o.unwrapped) >= 2f * PI.toFloat())
    assertTrue("the turn reverses: ${o.maxReverseStep}", o.maxReverseStep <= 1e-5f)
    assertTrue("never crossed straight ahead after the full turn", o.crossedAheadFromRight)
    assertEquals(SpatialHostConfig.INFIE_LAND_YAW_RAD, o.finalAngle, 0.5f * PI.toFloat() / 180f)
    assertTrue("still moving ${o.lastStepMeters} m at landing", o.lastStepMeters < 0.001f)
    // Peak linear speed stays comfortably bounded (<= 1.55 m/s at 0.92 m outer radius).
    assertTrue("peak speed ${o.peakSpeed} m/s", o.peakSpeed <= 1.55f)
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
        assertEquals(listOf("fade-approach", "swirl", "orbit", "landed"), run.phases)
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
        assertEquals(label, if (reduced) listOf("landed") else listOf("fade-approach", "swirl", "orbit", "landed"), run.phases)
        assertEquals(label, HostLayout.LESSON, run.layoutAfter)
        assertEquals(label, MeetInfieSteps.FIRST, run.state.stepId)
        assertFalse("$label: sign-in must keep replay=false", run.state.replay)
        assertEquals(label, InfieEntrance.duration(reduced), run.readyAt, 1f / 72f + 1e-4f)
        // What both pages get on the landing tick: ready, in the lesson, on its first step.
        val snapshot = JSONObject(BoundedChatState().snapshotJson(run.state.experienceJson(reduced), run.session.json()))
        assertEquals("ready", snapshot.getJSONObject("session").getString("stage"))
        assertEquals("meet-infie", snapshot.getJSONObject("experience").getString("mode"))
        assertEquals("intro", snapshot.getJSONObject("experience").getString("stepId"))
        // Continue through every step: the layout stays the lesson until completion.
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
    repeat(10) { session.tick(SpatialHostConfig.INFIE_FADE_S * 0.05f, reducedMotion = false, lessonSurfaceReady = true) }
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
      // Normal sign-in flow cannot skip early; finish the lesson to reach Home.
      assertFalse(state.replay)
      assertFalse(state.skip())
      assertFalse(state.startReplay())
      walkToEnd(state)
      assertTrue(state.complete())
      assertEquals(HostLayout.HOME, HostLayout.of(session.stage, state.mode == ExperienceMode.MEET_INFIE))

      // Explicit Replay from Home sets replay=true and runs the replay entrance.
      assertFalse(HostSession().startReplayEntrance())
      assertTrue(state.startReplay())
      assertTrue(state.replay)
      assertTrue(session.startReplayEntrance())
      assertFalse(session.startReplayEntrance())
      assertEquals(EntranceKind.REPLAY, session.entranceKind)
      assertEquals(HostLayout.ENTRANCE, HostLayout.of(session.stage, state.mode == ExperienceMode.MEET_INFIE))
      // She is already visible: no fade, and the flight starts exactly where she stands.
      assertEquals(1f, session.infieOpacity(reducedMotion = false), 0f)
      assertVec(landing, InfieEntrance.stand(0f, false, anchor, viewer, EntranceKind.REPLAY).position)
      assertVec(anchor.position, InfieEntrance.stand(SpatialHostConfig.REPLAY_GLIDE_S, false, anchor, viewer, EntranceKind.REPLAY).position)
      assertVec(landing, InfieEntrance.stand(InfieEntrance.landedAt(EntranceKind.REPLAY), false, anchor, viewer, EntranceKind.REPLAY).position)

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
      // Explicit replay DOES allow Exit tutorial (skip).
      assertTrue(state.skip())
      assertEquals(HostLayout.HOME, HostLayout.of(session.stage, state.mode == ExperienceMode.MEET_INFIE))
      assertFalse(state.replay)
    }
    // Reduced motion: a replay from Home keeps her visible and goes straight to the lesson.
    val calm = runSignIn(PersistedOnboarding(MeetInfieStatus.COMPLETED, 1), reduced = true, bridgeReadyAt = 0f)
    walkToEnd(calm.state)
    assertTrue(calm.state.complete())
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
  fun controllerAContinuesOncePerRisingPressOnlyDuringTheLesson() {
    val input = JSONObject(PanelProtocol.CONTINUE_INPUT)
    assertEquals(setOf("version", "type"), input.keyNames())
    assertEquals(1, input.getInt("version"))
    assertEquals("input.continue", input.getString("type"))
    val tapInput = JSONObject(PanelProtocol.CONTINUE_TAP_INPUT)
    assertEquals(setOf("version", "type", "source"), tapInput.keyNames())
    assertEquals("tap", tapInput.getString("source"))
    val reveal = JSONObject(PanelProtocol.revealStateJson(7))
    assertEquals(setOf("version", "type", "messageId"), reveal.keyNames())
    assertEquals("state.reveal", reveal.getString("type"))
    assertEquals(7, reveal.getInt("messageId"))
    assertNull(PanelProtocol.parseCommand(PanelProtocol.CONTINUE_INPUT))
    val gate = ContinueButtonGate()
    assertFalse(gate.accept(pressed = false, nowSeconds = 1f, lessonShowing = true))
    assertFalse(gate.accept(pressed = true, nowSeconds = 1f, lessonShowing = false))
    assertFalse(gate.acceptTap(nowSeconds = 1f, lessonShowing = false))
    // Release before pressing during the lesson.
    assertFalse(gate.accept(pressed = false, nowSeconds = 1.05f, lessonShowing = true))
    assertTrue(gate.accept(pressed = true, nowSeconds = 1.1f, lessonShowing = true))
    // A controls-bar tap inside the debounce window after physical A is rejected.
    assertFalse(gate.acceptTap(nowSeconds = 1.2f, lessonShowing = true))
    // Holding A continuously past the debounce window must NOT auto-repeat.
    assertFalse(gate.accept(pressed = true, nowSeconds = 2.0f, lessonShowing = true))
    // Direct tap while A is held still succeeds once past debounce, without resetting A's held state!
    assertTrue(gate.acceptTap(nowSeconds = 2.1f, lessonShowing = true))
    // Physical A right after a tap inside debounce is rejected even on a fresh press.
    assertFalse(gate.accept(pressed = false, nowSeconds = 2.15f, lessonShowing = true))
    assertFalse(gate.accept(pressed = true, nowSeconds = 2.2f, lessonShowing = true))
    // Releasing and pressing after debounce window succeeds.
    assertFalse(gate.accept(pressed = false, nowSeconds = 2.45f, lessonShowing = true))
    assertTrue(gate.accept(pressed = true, nowSeconds = 2.5f, lessonShowing = true))
    // syncPressed(true) suppresses firing if A was already held across a layout transition.
    gate.syncPressed(true)
    assertFalse(gate.accept(pressed = true, nowSeconds = 3.0f, lessonShowing = true))
  }

  @Test
  fun infieMaterialsPreserveGlbFidelityAndRestoreCleanlyAcrossFadeEnd() {
    assertEquals(4, InfieMaterials.ORIGINALS.size)
    // Strict name-only resolution on live meshes (no blind index guessing).
    val tail = InfieMaterials.specByName("GLB_Tail")
    val eyes = InfieMaterials.specByName("GLB_Eyes")
    val core = InfieMaterials.specByName("GLB_Core")
    val silver = InfieMaterials.specByName("GLB_Silver")
    assertNotNull(tail)
    assertNotNull(eyes)
    assertNotNull(core)
    assertNotNull(silver)
    assertTrue(tail!!.translucent)
    assertFalse(eyes!!.translucent)
    assertFalse(core!!.translucent)
    assertFalse(silver!!.translucent)
    assertNull(InfieMaterials.specByName(null))
    assertNull(InfieMaterials.specByName(""))
    assertNull(InfieMaterials.specByName("Unknown"))

    // Exact raw glTF emissive constants (no KHR_materials_emissive_strength multiplier, which SDK 0.15.0 ignores).
    assertEquals(listOf(0.7f, 0.95f, 1f, 1f), InfieMaterials.emissiveFactor(eyes, 1f).toList())
    assertEquals(listOf(0.7826f, 0.9565f, 1f, 1f), InfieMaterials.emissiveFactor(silver, 1f).toList())

    // Zero-touch steady state: reduced motion, replay, and post-restore emit NoOp (zero material writes).
    for (spec in InfieMaterials.ORIGINALS) {
      assertEquals(InfieMaterials.FadePlan.NoOp, InfieMaterials.planFade(spec, opacity = 1f, previouslyTouched = false))
    }

    // Mid-fade (0 -> 0.5): albedoFactor keeps exact RGB & scales alpha only (preserving Infie_MistOpacity.png),
    // emissive scales linearly, OPAQUE materials switch to translucent + minAlpha 0,
    // and GLB_Tail NEVER alters blend or minAlpha!
    for (spec in InfieMaterials.ORIGINALS) {
      val mid = InfieMaterials.planFade(spec, opacity = 0.5f, previouslyTouched = false) as InfieMaterials.FadePlan.Apply
      assertEquals(listOf(spec.r, spec.g, spec.b, 0.5f), mid.albedoFactor.toList())
      assertEquals(listOf(spec.er * 0.5f, spec.eg * 0.5f, spec.eb * 0.5f, 1f), mid.emissiveFactor.toList())
      if (spec.translucent) {
        assertNull("GLB_Tail must never mutate minAlpha", mid.minAlpha)
        assertNull("GLB_Tail must never mutate BlendMode", mid.opaqueAsTranslucent)
      } else {
        assertEquals(0f, mid.minAlpha!!, 0f)
        assertEquals(true, mid.opaqueAsTranslucent)
      }

      // Animation end (opacity = 1f after being touched): exact raw glTF uniforms + OPAQUE blend restored.
      val restored = InfieMaterials.planFade(spec, opacity = 1f, previouslyTouched = true) as InfieMaterials.FadePlan.Apply
      assertEquals(listOf(spec.r, spec.g, spec.b, 1f), restored.albedoFactor.toList())
      assertEquals(listOf(spec.er, spec.eg, spec.eb, 1f), restored.emissiveFactor.toList())
      if (spec.translucent) {
        assertNull(restored.minAlpha)
        assertNull(restored.opaqueAsTranslucent)
      } else {
        assertEquals(1f, restored.minAlpha!!, 0f)
        assertEquals(false, restored.opaqueAsTranslucent)
      }
    }

    // Safe scale-ramp fallback when shader fade attributes are unavailable always restores exact INFIE_SCALE.
    assertEquals(
      SpatialHostConfig.INFIE_SCALE * SpatialHostConfig.INFIE_FALLBACK_MIN_SCALE_FACTOR,
      InfieMaterials.fallbackScale(0f, fallbackFadeActive = true),
      1e-6f,
    )
    assertEquals(SpatialHostConfig.INFIE_SCALE, InfieMaterials.fallbackScale(1f, fallbackFadeActive = true), 0f)
    assertEquals(SpatialHostConfig.INFIE_SCALE, InfieMaterials.fallbackScale(0.3f, fallbackFadeActive = false), 0f)

    // Render order stays strictly inside Meta Spatial SDK 0.15.0's documented -3..+3 range and below ISDK cursor (0).
    assertTrue(SpatialHostConfig.PANEL_MESH_RENDER_ORDER in -3..-1)
  }

  @Test
  fun centeredFlatControlBarPoseTiltNonOverlapAndRecenterHoldAcrossHeadings() {
    // Visibility truth table: Sign-In and Entrance hide controls; Lesson and Home show them.
    assertFalse(HostLayout.SIGN_IN.showsControls)
    assertFalse(HostLayout.ENTRANCE.showsControls)
    assertTrue(HostLayout.LESSON.showsControls)
    assertTrue(HostLayout.HOME.showsControls)

    val headings = listOf(
      Vec3(0f, 0f, 1f),
      Vec3(1f, 0f, 0f),
      Vec3(-0.6f, 0f, -0.8f),
      Vec3(0.7071f, 0f, 0.7071f),
    )
    for (look in headings) {
      val viewer = Vec3(0.4f, 1.35f, -0.2f)
      val anchor = PanelPlacementCalculator.computeFrontPose(viewer, look)!!
      val controls = StageLayout.controls(anchor)
      val messages = StageLayout.messages(anchor)
      val infie = StageLayout.infieLanding(anchor)
      val ahead = HorizontalDir(-anchor.forwardToViewer.x, -anchor.forwardToViewer.z)

      // 1. Centered horizontally (yaw = 0) at comfortable hand-poke reach and lower FOV.
      val toCenterX = controls.surfaceCenter.x - viewer.x
      val toCenterY = controls.surfaceCenter.y - viewer.y
      val toCenterZ = controls.surfaceCenter.z - viewer.z
      val horizDist = YawFollower.horizontalLength(toCenterX, toCenterZ)
      assertEquals(SpatialHostConfig.CONTROLS_DISTANCE_M, horizDist, 1e-4f)
      assertEquals(-SpatialHostConfig.CONTROLS_BELOW_EYE_M, toCenterY, 1e-4f)
      val aheadDot = (toCenterX / horizDist) * ahead.x + (toCenterZ / horizDist) * ahead.z
      assertEquals("controls bar must be centered straight ahead", 1f, aheadDot, 1e-4f)
      val eyeToCenter = kotlin.math.sqrt(toCenterX * toCenterX + toCenterY * toCenterY + toCenterZ * toCenterZ)
      assertTrue("eye-to-bar reach $eyeToCenter should be in comfortable 0.50..0.65 m", eyeToCenter in 0.50f..0.65f)

      // 2. Flat bar pitched upward toward the viewer: the surface center is the entity origin,
      // the corners are coplanar, and the front faces the viewer so pokes and rays land on it.
      assertEquals(sin(SpatialHostConfig.CONTROLS_PITCH_RAD), controls.frontDir.y, 1e-4f)
      assertVec(controls.surfaceCenter, controls.surfacePoint(0.5f, 0.5f))
      val toViewerX = viewer.x - controls.surfaceCenter.x
      val toViewerY = viewer.y - controls.surfaceCenter.y
      val toViewerZ = viewer.z - controls.surfaceCenter.z
      val facing = controls.frontDir.x * toViewerX + controls.frontDir.y * toViewerY + controls.frontDir.z * toViewerZ
      assertTrue("bar front must face the viewer's eyes", facing > 0f)
      for (corner in listOf(0f to 0f, 1f to 0f, 0f to 1f, 1f to 1f)) {
        val p = controls.surfacePoint(corner.first, corner.second)
        val depth = (p.x - controls.surfaceCenter.x) * controls.frontDir.x +
          (p.y - controls.surfaceCenter.y) * controls.frontDir.y +
          (p.z - controls.surfaceCenter.z) * controls.frontDir.z
        assertEquals("corner $corner must lie on the flat panel plane", 0f, depth, 1e-4f)
      }
      val leftMid = controls.surfacePoint(0f, 0.5f)
      val rightMid = controls.surfacePoint(1f, 0.5f)
      val span = kotlin.math.sqrt(
        (rightMid.x - leftMid.x) * (rightMid.x - leftMid.x) + (rightMid.z - leftMid.z) * (rightMid.z - leftMid.z),
      )
      assertEquals(SpatialHostConfig.CONTROLS_WIDTH_M, span, 1e-4f)

      // 3. Exhaustive 3D & eye-line angular clearance across every point on the bar
      // vs Infie (-15 deg) and Messages (+18 deg, 0.46 m tall).
      val infieMinY = infie.position.y - 1.717f * SpatialHostConfig.INFIE_SCALE
      val infieMaxRadius = SpatialHostConfig.INFIE_HALF_WIDTH_UNITS * SpatialHostConfig.INFIE_SCALE
      val messagesBottomY = messages.position.y - SpatialHostConfig.MESSAGES_HEIGHT_M * 0.5f
      val messagesBottomElevRad = atan2(messagesBottomY - viewer.y, SpatialHostConfig.WORKSPACE_DISTANCE_M)

      for (iu in 0..10) {
        val u = iu / 10f
        for (iv in listOf(0f, 0.5f, 1f)) {
          val p = controls.surfacePoint(u, iv)
          // Clear of Infie vertically and in 3D distance.
          assertTrue(
            "controls point ($u,$iv) y=${p.y} must stay >= 8 cm below Infie bottom $infieMinY",
            p.y <= infieMinY - 0.08f,
          )
          val distToInfie = kotlin.math.sqrt(
            (p.x - infie.position.x) * (p.x - infie.position.x) +
              (p.y - infie.position.y) * (p.y - infie.position.y) +
              (p.z - infie.position.z) * (p.z - infie.position.z),
          )
          assertTrue(
            "controls point ($u,$iv) too close to Infie ($distToInfie m)",
            distToInfie > infieMaxRadius + 0.14f,
          )
          // Clear of Messages in radial depth AND eye-line elevation angle.
          val radial = YawFollower.horizontalLength(p.x - viewer.x, p.z - viewer.z)
          assertTrue(
            "controls point ($u,$iv) radial=$radial must stay >= 12 cm in front of Messages arc",
            radial <= SpatialHostConfig.WORKSPACE_DISTANCE_M - 0.12f,
          )
          val elevRad = atan2(p.y - viewer.y, radial)
          val gapDeg = (messagesBottomElevRad - elevRad) * 180f / PI.toFloat()
          assertTrue(
            "controls point ($u,$iv) angular gap below Messages ($gapDeg deg) must be >= 3 deg",
            gapDeg >= 3.0f,
          )
        }
      }
    }
  }

  @Test
  fun homeControlBarCommandsWorkAfterTheTutorialEnds() {
    // Finish the tutorial exactly as a user does, then drive the Home bar's two commands.
    val saved = mutableListOf<PersistedOnboarding>()
    val state = MeetInfieState(PersistedOnboarding()) { saved.add(it) }
    walkToEnd(state)
    assertTrue(state.complete())
    assertEquals(ExperienceMode.HOME, state.mode)
    assertTrue(HostLayout.of(SessionStage.READY, lessonMode = false).showsControls)
    assertEquals(HostLayout.HOME, HostLayout.of(SessionStage.READY, lessonMode = false))
    // The snapshot every page (re)initializes from says Home, so the bar renders Home buttons.
    assertEquals("home", state.experienceJson(reducedMotion = false).getString("mode"))
    assertTrue(state.acceptsChat())

    // Motion / Calm: the exact payload the controls page posts parses and is applied in Home.
    val reduce = PanelProtocol.parseCommand("""{"version":1,"type":"prefs.reducedMotion","value":"reduce"}""")
    assertTrue(reduce is PanelCommand.ReducedMotion)
    state.setMotion((reduce as PanelCommand.ReducedMotion).preference)
    assertTrue(state.reducedMotion(systemAnimationsOff = false))
    assertTrue(state.experienceJson(reducedMotion = true).getBoolean("reducedMotion"))
    val motion = PanelProtocol.parseCommand("""{"version":1,"type":"prefs.reducedMotion","value":"motion"}""")
    state.setMotion((motion as PanelCommand.ReducedMotion).preference)
    assertFalse(state.reducedMotion(systemAnimationsOff = true))

    // Replay Meet Infie: parses and starts an explicit replay from Home.
    assertEquals(
      PanelCommand.OnboardingReplay,
      PanelProtocol.parseCommand("""{"version":1,"type":"onboarding.replay"}"""),
    )
    assertTrue(state.startReplay())
    assertEquals(ExperienceMode.MEET_INFIE, state.mode)
    assertTrue(state.replay)
    // Exit tutorial (skip) returns to Home, where the bar works again.
    assertEquals(
      PanelCommand.OnboardingSkip,
      PanelProtocol.parseCommand("""{"version":1,"type":"onboarding.skip"}"""),
    )
    assertTrue(state.skip())
    assertEquals(ExperienceMode.HOME, state.mode)
    assertTrue(state.startReplay())
  }

  @Test
  fun targetingCopyIsTheExactRequestedHandTrackingLine() {
    assertEquals(
      "Point at the glowing button and select it. When using hand tracking, a tap will also work.",
      MeetInfieCopy.TARGETING_LINE,
    )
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
