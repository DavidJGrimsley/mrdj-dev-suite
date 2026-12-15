package com.mrdj.i2companion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.json.JSONObject
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

class SpatialHostLogicTest {
  @org.junit.Before
  @org.junit.After
  fun clearSdkIntrospection() {
    // Separate managers share the SDK's process-wide diagnostic registry on the JVM.
    com.meta.spatial.introspection.IntrospectionRegistry.clearForTesting()
  }

  private fun sdkSystems(manager: com.meta.spatial.core.SystemManager, reverse: Boolean) {
    val spatial = com.meta.spatial.core.SpatialInterface()
    val systems = listOf(
      com.meta.spatial.toolkit.TickDataModelSystem(spatial),
      com.meta.spatial.toolkit.SceneUpdateTickTimeSystem(spatial),
      com.meta.spatial.toolkit.TickAnimationSystem(spatial),
      com.meta.spatial.toolkit.TickTransformSystem(spatial),
    )
    // Same SDK priority registration as ToolkitFeature. Never execute JNI on the JVM.
    for (system in if (reverse) systems.reversed() else systems) {
      if (system is com.meta.spatial.toolkit.TickDataModelSystem) manager.registerSystem(system)
      else manager.registerLateSystem(system)
    }
    manager.setLateSystems(listOf(
      com.meta.spatial.toolkit.DeleteEntitiesSystem(),
      com.meta.spatial.toolkit.ResetDataModelSystem(spatial),
    ))
  }

  private fun sortedSystems(manager: com.meta.spatial.core.SystemManager): List<com.meta.spatial.core.SystemBase> {
    manager.sortSystems() // The exact SDK call that threw in VrActivity.onPostResume.
    // SDK 0.15 exposes sorting but no ordered-list getter. Read it only in this test.
    fun read(name: String): List<com.meta.spatial.core.SystemBase> {
      val field = manager.javaClass.getDeclaredField(name).apply { isAccessible = true }
      @Suppress("UNCHECKED_CAST")
      return field.get(manager) as List<com.meta.spatial.core.SystemBase>
    }
    // SystemManager.execute runs the sorted graph, then its separate fixed cleanup list.
    return read("systems") + read("spatialLateSystems")
  }

  @Test
  fun productionRegistrationSortsAfterSdkAnimationAndTransformRegardlessOfRegistrationOrder() {
    for (hostFirst in listOf(false, true)) for (reverse in listOf(false, true)) {
      clearSdkIntrospection()
      val manager = com.meta.spatial.core.SystemManager()
      var queuedFrame = 0
      val observedFrames = mutableListOf<Int>()
      val placement = FaceUserSystem({ queuedFrame++ }, {})
      val mist = MistTrailSystem { observedFrames.add(queuedFrame) }
      if (!hostFirst) sdkSystems(manager, reverse)
      registerSpatialHostSystems(manager, placement, mist)
      if (hostFirst) sdkSystems(manager, reverse)
      val ordered = sortedSystems(manager)
      fun index(type: kotlin.reflect.KClass<out com.meta.spatial.core.SystemBase>) =
        ordered.indexOfFirst { it::class == type }.also { assertTrue("missing $type", it >= 0) }
      val face = index(FaceUserSystem::class)
      val data = index(com.meta.spatial.toolkit.TickDataModelSystem::class)
      val clock = index(com.meta.spatial.toolkit.SceneUpdateTickTimeSystem::class)
      val animation = index(com.meta.spatial.toolkit.TickAnimationSystem::class)
      val transform = index(com.meta.spatial.toolkit.TickTransformSystem::class)
      val trail = index(MistTrailSystem::class)
      assertTrue(face < data && data < clock && clock < animation && animation < transform && transform < trail)
      // The SDK's fixed end-of-tick cleanup remains after our ordinary late system.
      assertTrue(trail < index(com.meta.spatial.toolkit.DeleteEntitiesSystem::class))
      assertTrue(trail < index(com.meta.spatial.toolkit.ResetDataModelSystem::class))
      repeat(2) {
        // Execute only production callbacks; SDK systems call Android/native rendering APIs.
        ordered.filter { it === placement || it === mist }.forEach { it.execute() }
      }
      assertEquals(listOf(1, 2), observedFrames)
      sortedSystems(manager) // Resume again: sorting is stable, registration is not repeated.
    }
  }

  private class CrashingMistTrailSystem : com.meta.spatial.core.SystemBase() {
    override fun getDependencies() = com.meta.spatial.core.SystemDependencies(
      mustRunBefore = mutableSetOf(com.meta.spatial.core.SystemDependencyConfig(com.meta.spatial.toolkit.SceneUpdateTickTimeSystem::class, false)),
      mustRunAfter = mutableSetOf(
        com.meta.spatial.core.SystemDependencyConfig(FaceUserSystem::class, false),
        com.meta.spatial.core.SystemDependencyConfig(com.meta.spatial.toolkit.TickAnimationSystem::class, false),
      ),
    )
    override fun execute() = Unit
  }

  @Test
  fun oldNormalPriorityAndReversedDependenciesReproduceTheDeviceResumeException() {
    val manager = com.meta.spatial.core.SystemManager()
    sdkSystems(manager, false)
    manager.registerSystem(FaceUserSystem({}, {}))
    manager.registerSystem(CrashingMistTrailSystem())
    val failure = assertThrows(RuntimeException::class.java) { manager.sortSystems() }
    assertTrue(failure.message.orEmpty().contains("SceneUpdateTickTimeSystem is in LATE"))
    assertTrue(failure.message.orEmpty().contains("CrashingMistTrailSystem is in NORMAL"))
  }

  @Test
  fun correctedMistDependenciesStillRejectAccidentalNormalPriorityRegistration() {
    val manager = com.meta.spatial.core.SystemManager()
    sdkSystems(manager, false)
    manager.registerSystem(FaceUserSystem({}, {}))
    manager.registerSystem(MistTrailSystem {})
    assertThrows(RuntimeException::class.java) { manager.sortSystems() }
  }

  @Test
  fun placementResumeStartsWithZeroDeltaAndInvalidatesMistHistory() {
    val deltas = mutableListOf<Float>()
    var resets = 0
    val placement = FaceUserSystem({ deltas.add(it) }, { resets++ })
    placement.execute()
    placement.execute()
    placement.resetTimer()
    placement.execute()
    assertEquals(0f, deltas.first(), 0f)
    assertEquals(0f, deltas.last(), 0f)
    assertEquals(1, resets)
  }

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
    val nav = DepthNavigator()
    val raw = chat.snapshotJson(
      state.experienceJson(reducedMotion = true),
      HostSession().json(),
      nav.contextJson(),
      nav.transitionJson(),
    )
    assertTrue(raw.length <= SpatialHostConfig.SNAPSHOT_MAX_CHARS)
    val json = JSONObject(raw)
    assertEquals(setOf("version", "type", "context", "transition", "session", "experience", "messages"), json.keyNames())
    assertEquals("""{"stage":"sign-in","rejected":false}""", json.getJSONObject("session").toString())
    assertEquals("""{"depth":"home"}""", json.getJSONObject("context").toString())
    val transition = json.getJSONObject("transition")
    assertEquals(setOf("active", "from", "to", "calm"), transition.keyNames())
    assertFalse(transition.getBoolean("active"))
    assertEquals("home", transition.getString("from"))
    assertEquals("home", transition.getString("to"))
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

  /** Infie's tutorial position at [t] seconds for a still viewer at [viewer]. */
  private fun spiralAt(anchor: PanelPlacement, viewer: Vec3?, t: Float): Vec3 =
    InfieEntrance.stand(t, false, anchor, viewer, EntranceKind.TUTORIAL).position

  private fun dist3(a: Vec3, b: Vec3): Float =
    kotlin.math.sqrt((a.x - b.x) * (a.x - b.x) + (a.y - b.y) * (a.y - b.y) + (a.z - b.z) * (a.z - b.z))

  private fun spiralAnchor(): PanelPlacement =
    PanelPlacement(Vec3(0f, 1.31f, SpatialHostConfig.WORKSPACE_DISTANCE_M), HorizontalDir(0f, -1f))

  @Test
  fun tutorialEntranceKeepsTheDramaticCorkscrewWithinFifteenSeconds() {
    val anchor = spiralAnchor()
    val viewer = StageLayout.nominalViewer(anchor)
    // Retain the wide continuous swirl and full orbit, with the actual settle inside the cap.
    val flight = InfieEntrance.landedAt(EntranceKind.TUTORIAL)
    assertTrue("flight $flight s", flight in 13.5f..14.8f)
    assertEquals(InfieEntrance.SPIRAL_FLIGHT_S, flight, 0f)
    assertTrue(InfieEntrance.duration(reducedMotion = false) <= SpatialHostConfig.TUTORIAL_ENTRANCE_MAX_S)
    // Also leave room for the unchanged 0.5s lesson reveal and one normal 72Hz tick.
    assertTrue(InfieEntrance.duration(false) + 0.5f + 1f / 72f <= SpatialHostConfig.TUTORIAL_ENTRANCE_MAX_S)
    println("entrance_timing flight=$flight settle=${SpatialHostConfig.LAND_SETTLE_S} total=${InfieEntrance.duration(false)}")

    // Starts much further away (was 5 m), ahead and above eye level, as a small distant glint.
    val start = spiralAt(anchor, viewer, 0f)
    val startDist = YawFollower.horizontalLength(start.x - viewer.x, start.z - viewer.z)
    assertTrue("start distance $startDist", startDist >= 11f)
    val startYawDeg = abs(atan2(start.x - viewer.x, start.z - viewer.z)) * 180f / PI.toFloat()
    assertTrue("starts near straight ahead: $startYawDeg deg", startYawDeg <= 10f)
    assertTrue("starts above the anchor height", start.y - anchor.position.y > 0.3f)
    assertEquals("fade-approach", InfieEntrance.phase(0f, reducedMotion = false, EntranceKind.TUTORIAL))

    // She starts at 30% of her size and grows smoothly and monotonically to exactly full size.
    assertEquals(SpatialHostConfig.ENTRANCE_START_SCALE_FACTOR, InfieEntrance.scaleFactor(0f, false, EntranceKind.TUTORIAL), 1e-6f)
    assertTrue(SpatialHostConfig.ENTRANCE_START_SCALE_FACTOR <= 0.3f)
    var lastScale = 0f
    for (i in 0..1600) {
      val t = flight * i / 1600f
      val s = InfieEntrance.scaleFactor(t, false, EntranceKind.TUTORIAL)
      assertTrue("scale shrank at $t", s >= lastScale - 1e-6f)
      lastScale = s
    }
    assertEquals(1f, InfieEntrance.scaleFactor(flight * SpatialHostConfig.ENTRANCE_GROW_END, false, EntranceKind.TUTORIAL), 0f)
    assertEquals(1f, InfieEntrance.scaleFactor(flight, false, EntranceKind.TUTORIAL), 0f)
    assertEquals(1f, InfieEntrance.scaleFactor(0f, true, EntranceKind.TUTORIAL), 0f)
    assertEquals(1f, InfieEntrance.scaleFactor(0f, false, EntranceKind.REPLAY), 0f)

    // A big standing loop far ahead (a corkscrew the viewer can see): wide side to side and up and down.
    var maxSide = 0f
    var minUp = Float.MAX_VALUE
    var maxUp = -Float.MAX_VALUE
    for (i in 0..800) {
      val t = InfieEntrance.orbitStart(EntranceKind.TUTORIAL) * 0.6f * i / 800f
      val p = spiralAt(anchor, viewer, t)
      maxSide = maxOf(maxSide, abs(p.x - viewer.x))
      minUp = minOf(minUp, p.y - anchor.position.y)
      maxUp = maxOf(maxUp, p.y - anchor.position.y)
    }
    assertTrue("far loop side swing $maxSide m", maxSide >= 1.8f)
    assertTrue("far loop height swing ${maxUp - minUp} m", maxUp - minUp >= 1.2f)
    // While far away she swings well off the line of sight (a visible swirl, not a straight glide).
    var maxOffAxisDeg = 0f
    for (i in 0..400) {
      val p = spiralAt(anchor, viewer, InfieEntrance.orbitStart(EntranceKind.TUTORIAL) * i / 400f)
      val ahead = p.z - viewer.z
      if (ahead > 3f) {
        val off = kotlin.math.sqrt((p.x - viewer.x) * (p.x - viewer.x) + (p.y - viewer.y) * (p.y - viewer.y))
        maxOffAxisDeg = maxOf(maxOffAxisDeg, (atan2(off, ahead) * 180f / PI.toFloat()))
      }
    }
    assertTrue("off-axis swirl while far: $maxOffAxisDeg deg", maxOffAxisDeg >= 10f)
  }

  @Test
  fun tutorialSpiralHasNoSeamPauseOrDirectionChangeIntoTheFullTurnAroundTheViewer() {
    val anchor = spiralAnchor()
    val viewer = StageLayout.nominalViewer(anchor)
    val flight = InfieEntrance.landedAt(EntranceKind.TUTORIAL)
    // Sample at 90 Hz like the headset.
    val dt = 1f / 90f
    val n = (flight / dt).toInt()
    var prev = spiralAt(anchor, viewer, 0f)
    var prevV: Vec3? = null
    var minSpeed = Float.MAX_VALUE
    var maxAccel = 0f
    var maxAccelNear = 0f
    var maxTurnDegPerFrame = 0f
    for (i in 1..n) {
      val t = i * dt
      val p = spiralAt(anchor, viewer, t)
      val v = Vec3((p.x - prev.x) / dt, (p.y - prev.y) / dt, (p.z - prev.z) / dt)
      val speed = dist3(p, prev) / dt
      if (t < 0.95f * flight) minSpeed = minOf(minSpeed, speed)
      val pv = prevV
      if (pv != null) {
        maxAccel = maxOf(maxAccel, dist3(v, pv) / dt)
        if (YawFollower.horizontalLength(p.x - viewer.x, p.z - viewer.z) < 2f) {
          maxAccelNear = maxOf(maxAccelNear, dist3(v, pv) / dt)
        }
        val pvLen = dist3(pv, Vec3(0f, 0f, 0f))
        if (speed > 0.05f && pvLen > 0.05f) {
          val cosA = ((v.x * pv.x + v.y * pv.y + v.z * pv.z) / (speed * pvLen)).coerceIn(-1f, 1f)
          maxTurnDegPerFrame = maxOf(maxTurnDegPerFrame, kotlin.math.acos(cosA) * 180f / PI.toFloat())
        }
      }
      prevV = v
      prev = p
    }
    // Never pauses before landing, never jerks, never snaps its heading.
    assertTrue("slowed to $minSpeed m/s before landing", minSpeed >= 0.6f)
    assertTrue("acceleration spike $maxAccel m/s^2", maxAccel <= 6f)
    assertTrue("acceleration near the head $maxAccelNear m/s^2", maxAccelNear <= 2f)
    assertTrue("heading snapped $maxTurnDegPerFrame deg in one frame", maxTurnDegPerFrame <= 2f)

    // At the moment the spiral's center reaches the viewer (where the old seam was), position,
    // velocity, heading and acceleration all carry straight through.
    val join = InfieEntrance.orbitStart(EntranceKind.TUTORIAL)
    val h = 1f / 90f
    val pm2 = spiralAt(anchor, viewer, join - 2 * h)
    val pm1 = spiralAt(anchor, viewer, join - h)
    val p0 = spiralAt(anchor, viewer, join)
    val pp1 = spiralAt(anchor, viewer, join + h)
    val pp2 = spiralAt(anchor, viewer, join + 2 * h)
    val vBefore = Vec3((p0.x - pm1.x) / h, (p0.y - pm1.y) / h, (p0.z - pm1.z) / h)
    val vAfter = Vec3((pp1.x - p0.x) / h, (pp1.y - p0.y) / h, (pp1.z - p0.z) / h)
    assertTrue("velocity jump at the join ${dist3(vBefore, vAfter)} m/s", dist3(vBefore, vAfter) < 0.03f)
    val aBefore = Vec3(
      (p0.x - 2 * pm1.x + pm2.x) / (h * h), (p0.y - 2 * pm1.y + pm2.y) / (h * h), (p0.z - 2 * pm1.z + pm2.z) / (h * h),
    )
    val aAfter = Vec3(
      (pp2.x - 2 * pp1.x + p0.x) / (h * h), (pp2.y - 2 * pp1.y + p0.y) / (h * h), (pp2.z - 2 * pp1.z + p0.z) / (h * h),
    )
    assertTrue("acceleration jump at the join ${dist3(aBefore, aAfter)} m/s^2", dist3(aBefore, aAfter) < 0.5f)
    val speedAtJoin = dist3(vBefore, Vec3(0f, 0f, 0f))
    assertTrue("she is still flying briskly at the join: $speedAtJoin m/s", speedAtJoin > 0.8f)
    assertEquals("swirl", InfieEntrance.phase(join - 0.01f, reducedMotion = false, EntranceKind.TUTORIAL))
    assertEquals("orbit", InfieEntrance.phase(join, reducedMotion = false, EntranceKind.TUTORIAL))

    // The replay's own glide/swirl into its orbit keeps its C¹ join.
    val rJoin = InfieEntrance.orbitStart(EntranceKind.REPLAY)
    val eps = 0.002f
    val rPrev = InfieEntrance.stand(rJoin - eps, false, anchor, viewer, EntranceKind.REPLAY).position
    val rJ = InfieEntrance.stand(rJoin, false, anchor, viewer, EntranceKind.REPLAY).position
    val rNext = InfieEntrance.stand(rJoin + eps, false, anchor, viewer, EntranceKind.REPLAY).position
    val dv = dist3(
      Vec3((rJ.x - rPrev.x) / eps, (rJ.y - rPrev.y) / eps, (rJ.z - rPrev.z) / eps),
      Vec3((rNext.x - rJ.x) / eps, (rNext.y - rJ.y) / eps, (rNext.z - rJ.z) / eps),
    )
    assertTrue("C¹ velocity discontinuity at the replay orbit join: dv=$dv m/s", dv < 0.08f)
  }

  @Test
  fun tutorialSpiralWrapsAFullTurnAroundTheViewerAndLandsLeftAtRest() {
    val anchor = spiralAnchor()
    val viewer = StageLayout.nominalViewer(anchor)
    val landing = StageLayout.infieLanding(anchor).position
    val flight = InfieEntrance.landedAt(EntranceKind.TUTORIAL)
    // Yaw around the viewer: 0 straight ahead (+Z here), positive toward the viewer's right (-X).
    fun yaw(p: Vec3) = atan2(-(p.x - viewer.x), p.z - viewer.z)
    val steps = 3200
    val yaws = FloatArray(steps + 1)
    val dists = FloatArray(steps + 1)
    var unwrapped = 0f
    var prevRaw = 0f
    for (i in 0..steps) {
      val p = spiralAt(anchor, viewer, flight * i / steps)
      val a = yaw(p)
      if (i > 0) {
        var d = a - prevRaw
        if (d > PI.toFloat()) d -= 2f * PI.toFloat()
        if (d < -PI.toFloat()) d += 2f * PI.toFloat()
        unwrapped += d
      }
      prevRaw = a
      yaws[i] = unwrapped
      dists[i] = YawFollower.horizontalLength(p.x - viewer.x, p.z - viewer.z)
    }
    // The final run in which she only ever turns leftward around the viewer.
    var runStart = steps
    while (runStart > 0 && yaws[runStart - 1] >= yaws[runStart] - 1e-6f) runStart--
    val turned = yaws[runStart] - yaws[steps]
    assertTrue("full turn around the viewer: ${turned * 180f / PI.toFloat()} deg", turned >= 2f * PI.toFloat() + 0.15f)
    var visitedBehind = false
    var visitedLeft = false
    var visitedRight = false
    var turnedClose = 0f
    for (i in runStart..steps) {
      if (i > runStart && dists[i] <= 2.5f) turnedClose += yaws[i - 1] - yaws[i]
      if (dists[i] > 2.5f) continue
      val wrapped = ((yaws[i] % (2f * PI.toFloat())) + 3f * PI.toFloat()) % (2f * PI.toFloat()) - PI.toFloat()
      if (abs(wrapped) > 2.6f) visitedBehind = true
      if (wrapped < -1.2f && wrapped > -1.9f) visitedLeft = true
      if (wrapped > 1.2f && wrapped < 1.9f) visitedRight = true
    }
    assertTrue("full turn within 2.5 m: ${turnedClose * 180f / PI.toFloat()} deg", turnedClose >= 2f * PI.toFloat())
    assertTrue("she must pass behind the viewer, close by", visitedBehind)
    assertTrue(visitedLeft && visitedRight)
    // The turn begins while she is still sweeping in: part of the same spiral, not a new phase.
    assertTrue("turn begins ${dists[runStart]} m away", dists[runStart] > 2f)
    // Once within 3 m she never turns back (no swoop or hairpin before the turn).
    for (i in 1..steps) {
      if (dists[i] < 3f) assertTrue("turned back near the viewer at sample $i", yaws[i] - yaws[i - 1] <= 1e-3f)
    }
    // Lands exactly at her spot, 15 degrees left of center, at rest.
    assertVec(landing, spiralAt(anchor, viewer, flight))
    assertEquals(SpatialHostConfig.INFIE_LAND_YAW_RAD, yaw(spiralAt(anchor, viewer, flight)), 1e-3f)
    val last = dist3(spiralAt(anchor, viewer, flight), spiralAt(anchor, viewer, flight - 1f / 90f)) * 90f
    assertTrue("still moving $last m/s at landing", last < 0.05f)
    assertEquals("landed", InfieEntrance.phase(flight, reducedMotion = false, EntranceKind.TUTORIAL))
    assertVec(landing, spiralAt(anchor, viewer, flight + 3f))
  }

  @Test
  fun tutorialSpiralKeepsHeadClearanceComfortableSpeedsAndHeightsAndFollowsRecenter() {
    val anchor = spiralAnchor()
    val viewer = StageLayout.nominalViewer(anchor)
    val flight = InfieEntrance.landedAt(EntranceKind.TUTORIAL)
    val dt = 1f / 90f
    val n = (flight / dt).toInt()
    var prev = spiralAt(anchor, viewer, 0f)
    var minClear = Float.MAX_VALUE
    var peak = 0f
    var peakNear = 0f
    var peakSeenDegPerS = 0f
    for (i in 1..n) {
      val p = spiralAt(anchor, viewer, i * dt)
      val d = YawFollower.horizontalLength(p.x - viewer.x, p.z - viewer.z)
      minClear = minOf(minClear, d)
      val speed = dist3(p, prev) / dt
      peak = maxOf(peak, speed)
      if (d < 1.6f) {
        peakNear = maxOf(peakNear, speed)
        assertTrue("swoops ${p.y - anchor.position.y} m vertically near the head", abs(p.y - anchor.position.y) <= 0.25f)
      }
      val up = p.y - anchor.position.y
      assertTrue("too low: $up", up >= -0.6f)
      assertTrue("too high: $up", up <= 1.7f)
      val a = Vec3(prev.x - viewer.x, prev.y - viewer.y, prev.z - viewer.z)
      val b = Vec3(p.x - viewer.x, p.y - viewer.y, p.z - viewer.z)
      val la = dist3(a, Vec3(0f, 0f, 0f))
      val lb = dist3(b, Vec3(0f, 0f, 0f))
      val cosA = ((a.x * b.x + a.y * b.y + a.z * b.z) / (la * lb)).coerceIn(-1f, 1f)
      peakSeenDegPerS = maxOf(peakSeenDegPerS, kotlin.math.acos(cosA) * 180f / PI.toFloat() / dt)
      prev = p
    }
    assertTrue("came within $minClear m of the nominal head", minClear >= 0.7f)
    assertTrue("near-head speed $peakNear m/s", peakNear <= 1.55f)
    assertTrue("peak speed $peak m/s", peak <= 3.6f)
    assertTrue("sweeps across the view at $peakSeenDegPerS deg/s", peakSeenDegPerS <= 80f)

    // A viewer who leans or steps toward her path still keeps the head clearance.
    for (leaning in listOf(Vec3(viewer.x - 0.2f, viewer.y, viewer.z + 0.1f), Vec3(viewer.x + 0.3f, viewer.y, viewer.z - 0.3f))) {
      for (i in 0..1600) {
        val p = spiralAt(anchor, leaning, flight * i / 1600f)
        assertTrue(YawFollower.horizontalLength(p.x - leaning.x, p.z - leaning.z) >= SpatialHostConfig.MIN_HEAD_CLEARANCE_M - 1e-4f)
      }
    }
    // Lost tracking: she keeps flying the nominal path.
    for (t in listOf(2f, 9f, 12f)) assertVec(spiralAt(anchor, viewer, t), spiralAt(anchor, null, t))

    // Recenter: the whole spiral is laid out in the (re-aimed) anchor's frame.
    val turned = PanelPlacement(Vec3(2f, 1.31f, -1f), HorizontalDir(1f, 0f))
    val turnedViewer = StageLayout.nominalViewer(turned)
    for (t in listOf(0f, 3f, 7f, 9f, 13f, 16f)) {
      fun local(a: PanelPlacement, v: Vec3, p: Vec3): Vec3 {
        val ahead = HorizontalDir(-a.forwardToViewer.x, -a.forwardToViewer.z)
        val right = StageLayout.viewerRight(a.forwardToViewer)
        val dx = p.x - v.x
        val dz = p.z - v.z
        return Vec3(dx * right.x + dz * right.z, p.y - a.position.y, dx * ahead.x + dz * ahead.z)
      }
      val p1 = local(anchor, viewer, spiralAt(anchor, viewer, t))
      val p2 = local(turned, turnedViewer, spiralAt(turned, turnedViewer, t))
      assertEquals(p1.x, p2.x, 1e-3f)
      assertEquals(p1.y, p2.y, 1e-3f)
      assertEquals(p1.z, p2.z, 1e-3f)
    }

    // Reduced motion: at the landing spot from the first frame, full size, no fade.
    val landing = StageLayout.infieLanding(anchor).position
    for (t in listOf(0f, 0.5f, 5f)) {
      assertVec(landing, InfieEntrance.stand(t, true, anchor, viewer, EntranceKind.TUTORIAL).position)
      assertEquals("landed", InfieEntrance.phase(t, reducedMotion = true, EntranceKind.TUTORIAL))
      assertEquals(1f, InfieEntrance.scaleFactor(t, true, EntranceKind.TUTORIAL), 0f)
    }
    assertEquals(SpatialHostConfig.REDUCED_ENTRANCE_S, InfieEntrance.duration(reducedMotion = true), 0f)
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

  @Test
  fun actualHostClockReachesTheLessonUnderFifteenSecondsIncludingSettle() {
    for (deltas in listOf(listOf(1f / 72f), listOf(1f / 90f), listOf(0f, 0.012f, 0.016f, 0.5f, 0.009f, 0.018f))) {
      val session = HostSession()
      assertTrue(session.signIn("dev@i2.app", "password"))
      var active = 0f
      var wall = 0f
      var ticks = 0
      while (!session.isReady()) {
        val dt = deltas[ticks++ % deltas.size]
        wall += dt
        active += dt.coerceIn(0f, 0.1f)
        session.tick(dt, false, lessonSurfaceReady = true)
        assertTrue(ticks < 5000)
      }
      assertEquals(active, session.entranceSeconds, 0.001f)
      assertTrue("actual active ready time ${session.entranceSeconds}", session.entranceSeconds <= 15f)
      assertTrue(session.entranceSeconds >= InfieEntrance.landedAt(EntranceKind.TUTORIAL) + SpatialHostConfig.LAND_SETTLE_S)
      assertEquals(HostLayout.LESSON, HostLayout.of(session.stage, true))
      if (deltas.contains(0.5f)) assertTrue("hitches are wall time, not extra animation time", wall > active)
    }
  }

  @Test
  fun everyEntranceJoinAndIdleArrivalHasContinuousPositionAndVelocity() {
    val anchor = spiralAnchor()
    val viewer = StageLayout.nominalViewer(anchor)
    val h = 0.002f
    for (kind in EntranceKind.entries) {
      val duration = InfieEntrance.duration(false, kind)
      fun at(t: Float): Vec3 {
        if (t <= duration) return InfieEntrance.stand(t, false, anchor, viewer, kind).position
        val landing = StageLayout.infieLanding(anchor)
        return InfiePlacementCalculator.stand(landing.position, landing.forwardToViewer, InfiePlacementCalculator.bob(t - duration, false), viewer).position
      }
      val joins = if (kind == EntranceKind.TUTORIAL) {
        listOf(SpatialHostConfig.INFIE_FADE_S, InfieEntrance.orbitStart(kind), InfieEntrance.landedAt(kind), duration)
      } else {
        listOf(SpatialHostConfig.REPLAY_GLIDE_S, InfieEntrance.orbitStart(kind), InfieEntrance.landedAt(kind), duration)
      }
      for (join in joins) {
        val a = at(join - h); val b = at(join); val c = at(join + h)
        assertTrue("$kind position seam at $join", dist3(a, c) < 0.015f)
        val before = Vec3((b.x - a.x) / h, (b.y - a.y) / h, (b.z - a.z) / h)
        val after = Vec3((c.x - b.x) / h, (c.y - b.y) / h, (c.z - b.z) / h)
        assertTrue("$kind velocity seam at $join: ${dist3(before, after)}", dist3(before, after) < 0.08f)
      }
    }
    assertTrue("idle starts at rest", abs(InfiePlacementCalculator.bob(h, false) / h) < 1e-5f)
    assertEquals(SpatialHostConfig.INFIE_BOB_AMPLITUDE_M, InfiePlacementCalculator.bob(1.5f, false), 1e-6f)
  }

  private fun yawRotation(angle: Float) = MistRotation(cos(angle / 2), 0f, sin(angle / 2), 0f)
  @Test
  fun formsFollowAcceptedBeatsBackReplayAndEarlyExit() {
    val lesson = MeetInfieState(PersistedOnboarding()) {}
    fun expect(form: InfieForm) = assertEquals(form, lesson.forms.requested)
    expect(InfieForm.MIST)
    assertTrue(lesson.next())
    expect(InfieForm.GLYPH)
    assertTrue(lesson.next())
    expect(InfieForm.SURGE)
    assertFalse(lesson.next())
    expect(InfieForm.SURGE)
    assertTrue(lesson.back())
    expect(InfieForm.GLYPH)
    assertTrue(lesson.next())
    lesson.target()
    assertTrue(lesson.next())
    expect(InfieForm.COMPILE)
    assertTrue(lesson.next())
    expect(InfieForm.MIST)
    assertTrue(lesson.complete())
    lesson.forms.requestForm(InfieForm.SURGE)
    assertTrue(lesson.startReplay())
    expect(InfieForm.MIST)
    assertTrue(lesson.next())
    assertTrue(lesson.skip())
    expect(InfieForm.MIST)
  }

  @Test
  fun everyDirectPairBlendsWithoutAThirdForm() {
    for (source in InfieForm.entries) for (target in InfieForm.entries) {
      if (source == target) continue
      val forms = InfieForms()
      forms.requestForm(source)
      forms.advance(0.46f, false)
      forms.requestForm(target)
      for (i in 1..10) {
        forms.advance(0.046f, false)
        val outgoing = forms.weight(source)
        val incoming = forms.weight(target)
        assertEquals(1f, outgoing + incoming, 1e-6f)
        if (i < 10) assertTrue(outgoing > 0f && incoming > 0f)
        for (other in InfieForm.entries) if (other != source && other != target) {
          assertEquals(0f, forms.weight(other), 0f)
        }
      }
      assertEquals(1f, forms.weight(target), 1e-6f)
    }
  }

  @Test
  fun binaryRainDescendsAndLoopsWithoutShearing() {
    val motion = InfieMistMotion()
    val frame = InfieMistMotion.Frame(1L, HorizontalDir(0f, 1f), true)
    val origin = Vec3(0f, 0f, 0f)
    motion.step(origin, 0f, frame, false)
    motion.translations(MistRotation.IDENTITY)
    val start = motion.binaryTransforms().copyOf()
    repeat(120) {
      motion.step(origin, 1f / 60f, frame, false)
      motion.translations(MistRotation.IDENTITY)
      val values = motion.binaryTransforms()
      for (i in values.indices step 6) {
        assertEquals(values[i + 3], values[i + 4], 0f)
        assertEquals(values[i + 3], values[i + 5], 0f)
        assertTrue(values[i + 3] in InfieForms.HIDDEN..1.1f)
        if (it == 3 && i == 18) assertTrue(values[i + 1] < start[i + 1])
      }
    }
  }

  @Test
  fun independentRequestsReverseFromLivePoseAndComposeWithHostOpacity() {
    val forms = InfieForms()
    forms.requestForm(InfieForm.GLYPH)
    forms.advance(0.23f, false)
    assertTrue(forms.scale(InfieForm.GLYPH, 0) > forms.scale(InfieForm.GLYPH, 31))
    forms.requestForm(InfieForm.GLYPH)
    forms.advance(0.23f, false)
    assertEquals(1f, forms.weight(InfieForm.GLYPH), 0f)
    forms.requestForm(InfieForm.SURGE)
    forms.advance(0.23f, false)
    val marks = List(32) { forms.scale(InfieForm.GLYPH, it) }
    forms.requestForm(InfieForm.COMPILE)
    forms.advance(0f, false)
    assertEquals(marks, List(32) { forms.scale(InfieForm.GLYPH, it) })
    forms.advance(0.23f, false)
    assertEquals(0.25f, forms.weight(InfieForm.GLYPH), 1e-5f)
    assertEquals(0.25f, forms.weight(InfieForm.SURGE), 1e-5f)
    assertEquals(0.5f, forms.weight(InfieForm.COMPILE), 1e-5f)
    assertEquals(0f, forms.weight(InfieForm.MIST), 0f)
    forms.advance(0.23f, false)
    assertEquals(1f, forms.weight(InfieForm.COMPILE), 1e-5f)
    val core = InfieMaterials.specByName("GLB_Core")!!
    val eyes = InfieMaterials.specByName("GLB_Eyes")!!
    assertEquals(0.15f, InfieMaterials.opacity(core, 0.5f, forms), 1e-5f)
    assertEquals(0.5f, InfieMaterials.opacity(eyes, 0.5f, forms), 0f)
    forms.requestForm(InfieForm.SURGE)
    forms.advance(0.23f, false)
    assertEquals(0.5f, forms.scale(InfieForm.SURGE, 0, materialFade = false), 1e-5f)
    forms.advance(0f, true)
    assertEquals(InfieForm.SURGE, forms.requested)
    assertTrue(InfieForm.entries.all { forms.weight(it) == 0f })
    for (spec in InfieMaterials.ORIGINALS + InfieMaterials.DETAILS) {
      if (spec.name == "GLB_Tail" || spec.name == "GLB_Rim" || spec.name.startsWith("FX_")) {
        assertEquals(0f, InfieMaterials.opacity(spec, 1f, forms), 0f)
      }
    }
    forms.advance(0.46f, false)
    assertEquals(1f, forms.weight(InfieForm.SURGE), 0f)
    assertEquals(1f, InfieMaterials.opacity(core, 1f, forms), 0f)
    for (name in listOf("FX_Surge", "FX_Surge_Smoke")) {
      assertEquals(0.5f, InfieMaterials.opacity(InfieMaterials.specByName(name)!!, 0.5f, forms), 0f)
    }
    val spark = InfieMaterials.specByName("RT_Surge_Spark")!!
    assertEquals(0.34f, InfieMaterials.albedoFactor(spark, 0.5f)[3], 1e-5f)
  }

  @Test
  fun plumeStretchesOnAxialMotionAndCalmRestoresEveryJoint() {
    val motion = InfieMistMotion()
    fun packed() = motion.translations(MistRotation.IDENTITY).copyOf()
    for (i in 0..90) motion.step(Vec3(0f, i / 45f, 0f), 1f / 90f, mistFrame(), false)
    val moving = packed()
    assertEquals(51, moving.size)
    assertEquals(0f, moving[1], 0f)
    assertTrue(moving[49] in -1.1f..-0.6f)
    motion.step(Vec3(0f, 2f, 0f), 1f / 90f, mistFrame(), false)
    assertTrue(packed()[49] < -0.6f)
    repeat(270) { motion.step(Vec3(0f, 2f, 0f), 1f / 90f, mistFrame(), false) }
    assertTrue(motion.isAtRest)
    motion.step(Vec3(0f, 2f, 0f), 0.1f, mistFrame(), true)
    assertTrue(packed().all { it == 0f })
  }

  @Test
  fun idleCurlTravelsDownThePlumeWithAPinnedNeckAtBothRefreshRates() {
    fun sample(hz: Int): FloatArray {
      val motion = InfieMistMotion()
      repeat(hz + 1) { motion.step(Vec3(0f, 0f, 0f), 1f / hz, mistFrame(), false) }
      return motion.translations(MistRotation.IDENTITY)
    }
    val a = sample(72)
    val b = sample(90)
    for (i in a.indices) assertEquals(a[i], b[i], 1e-4f)
    assertTrue(a.take(3).all { it == 0f })
    assertTrue(a[12] > 0.04f && a[24] < -0.04f && a[45] > 0.25f)
  }

  private fun mistFrame(epoch: Long = 0, yaw: Float = 0f, tracked: Boolean = true) =
    InfieMistMotion.Frame(epoch, HorizontalDir(sin(yaw), cos(yaw)), tracked)
  private fun mistAngle(q: MistRotation) = 2f * kotlin.math.acos(q.w.coerceIn(-1f, 1f))

  @Test
  fun installedSdkQuaternionAndMatrixDecompositionMatchTheMistFrameConvention() {
    for (dir in listOf(Vec3(1f, 0f, 0f), Vec3(-1f, 0f, 0f), Vec3(0f, 0f, 1f), Vec3(0f, 0f, -1f))) {
      val entity = com.meta.spatial.core.Quaternion.fromDirection(dir.x, dir.y, dir.z).normalize()
      val forward = entity * com.meta.spatial.core.Vector3(0f, 0f, 1f)
      assertVec(dir, Vec3(forward.x, forward.y, forward.z))
      val authored = com.meta.spatial.core.Quaternion(0.9993167f, -0.01505303f, -0.02293807f, 0.02476855f).normalize()
      val decomposed = authored.toRotationMatrix44().decompose().first.q
      val sdkInverse = (entity * decomposed).normalize().inverse()
      val pureInverse = MistRotation(sdkInverse.w, sdkInverse.x, sdkInverse.y, sdkInverse.z)
      for (v in listOf(Vec3(1f, -0.3f, 2f), Vec3(-2f, 1f, -1f), Vec3(0f, -1f, 0f))) {
        val expected = sdkInverse * com.meta.spatial.core.Vector3(v.x, v.y, v.z)
        assertVec(Vec3(expected.x, expected.y, expected.z), pureInverse.rotate(v))
      }
    }
  }

  @Test
  fun mistUsesRealSpeedAndWorldDirectionThroughRotatedAnimatedParentFrames() {
    val dt = 1f / 90f
    val authoredRoot = MistRotation(0.9998327f, 0.00471573f, -0.00256473f, -0.01748726f)
    val authoredTail = MistRotation(0.9993167f, -0.01505303f, -0.02293807f, 0.02476855f)
    for (yaw in listOf(0f, 0.5f * PI.toFloat(), PI.toFloat(), 1.5f * PI.toFloat())) {
      for (heading in 0..7) {
        val a = heading * PI.toFloat() / 4f
        val velocity = Vec3(sin(a) * 1.05f, 0.2f, cos(a) * 1.05f)
        val motion = InfieMistMotion()
        for (i in 0..180) motion.step(Vec3(velocity.x * i * dt, velocity.y * i * dt, velocity.z * i * dt), dt, mistFrame(), false)
        val parent = yawRotation(yaw) * authoredRoot * authoredTail
        val packed = motion.translations(parent.inverse())
        assertEquals(51, packed.size)
        val deflection = parent.rotate(Vec3(packed[48], packed[49], packed[50]))
        assertTrue("must visibly trail at yaw=$yaw heading=$heading",
          -(deflection.x * velocity.x + deflection.y * velocity.y + deflection.z * velocity.z) > 0.45f)
      }
    }
    fun atSpeed(speed: Float): Float {
      val motion = InfieMistMotion()
      for (i in 0..180) motion.step(Vec3(speed * i * dt, 0f, 0f), dt, mistFrame(), false)
      return motion.translations(MistRotation.IDENTITY)[48]
    }
    assertTrue(atSpeed(1.05f) - atSpeed(2.1f) > 0.35f)
    // Independent convention check: a +90deg yaw maps local +Z to world +X.
    assertVec(Vec3(1f, 0f, 0f), yawRotation(PI.toFloat() / 2).rotate(Vec3(0f, 0f, 1f)))
  }

  @Test
  fun mistRespondsToSignedVerticalSpeedWithoutAFlipOrInventedAxialDirection() {
    val up = InfieMistMotion.rotationForLag(Vec3(-1f, -1f, 0f))
    val level = InfieMistMotion.rotationForLag(Vec3(-1f, 0f, 0f))
    val down = InfieMistMotion.rotationForLag(Vec3(-1f, 1f, 0f))
    assertTrue(mistAngle(up) < mistAngle(level) && mistAngle(level) < mistAngle(down))
    for (y in listOf(-10f, -1f, 0f, 1f, 10f)) {
      assertEquals(MistRotation.IDENTITY, InfieMistMotion.rotationForLag(Vec3(0f, y, 0f)))
      val q = InfieMistMotion.rotationForLag(Vec3(1e-7f, y, -1e-7f))
      assertTrue(listOf(q.w, q.x, q.y, q.z).all { it.isFinite() })
      assertTrue(mistAngle(q) < 0.001f)
    }
  }

  @Test
  fun movementReachesTheNeckBeforeTheTipAndReversesWithoutSnapping() {
    val motion = InfieMistMotion()
    val idle = InfieMistMotion()
    val dt = 1f / 90f
    var x = 0f
    fun advance(v: Float, ticks: Int): FloatArray {
      repeat(ticks) {
        x += v * dt
        motion.step(Vec3(x, 0f, 0f), dt, mistFrame(), false)
        idle.step(Vec3(0f, 0f, 0f), dt, mistFrame(), false)
      }
      val path = motion.translations(MistRotation.IDENTITY)
      val wave = idle.translations(MistRotation.IDENTITY)
      return FloatArray(path.size) { path[it] - wave[it] }
    }
    val old = advance(2.1f, 120)
    val first = advance(-2.1f, 1)
    assertTrue(old[48] < -1f && abs(first[48] - old[48]) < 0.03f)
    val turning = advance(-2.1f, 20)
    assertTrue("near and far segments should bend in different directions",
      turning[9] > 0f && turning[48] < turning[36])
    assertTrue(advance(-2.1f, 90)[48] > 1f)
    advance(0f, 1)
    assertFalse(motion.isAtRest)
    assertTrue(advance(0f, 270).all { it == 0f })
    assertTrue(motion.isAtRest)
  }

  @Test
  fun mistPauseRecenterRecoveryTrackingReplayAndReducedMotionDoNotCreateImpulses() {
    val motion = InfieMistMotion()
    val dt = 1f / 90f
    var p = Vec3(0f, 0f, 0f)
    repeat(90) { p = Vec3(p.x + dt, 0f, 0f); motion.step(p, dt, mistFrame(), false) }
    val before = motion.translations(MistRotation.IDENTITY).copyOf()
    repeat(100) { motion.step(p, 0f, mistFrame(), false) }
    assertTrue(before.contentEquals(motion.translations(MistRotation.IDENTITY).copyOf()))
    // The layout rotates/translates; preserve local shape and discard teleport velocity.
    p = Vec3(20f, 2f, 20f)
    val yaw = PI.toFloat() / 2
    motion.step(p, dt, mistFrame(1, yaw), false)
    val turned = motion.translations(yawRotation(yaw).inverse())
    for (i in turned.indices) assertEquals(before[i], turned[i], 1e-5f)
    assertEquals(0f, motion.speedMps, 0f)
    // Includes forced landing recovery (new epoch), tracking loss/reacquisition, resume/replay.
    for ((epoch, tracked, reset) in listOf(Triple(2L, true, false), Triple(2L, false, false), Triple(2L, true, false), Triple(2L, true, true))) {
      val retained = motion.translations(MistRotation.IDENTITY).copyOf()
      p = Vec3(p.x + 5f, p.y, p.z)
      motion.step(p, dt, mistFrame(epoch, yaw, tracked), false, resetSample = reset)
      assertTrue(retained.contentEquals(motion.translations(MistRotation.IDENTITY).copyOf()))
      assertEquals(0f, motion.speedMps, 0f)
    }
    // A discontinuity without an epoch is discarded, never clamped into a maximum-strength wake.
    val retained = motion.translations(MistRotation.IDENTITY).copyOf()
    p = Vec3(p.x + 10f, p.y, p.z)
    motion.step(p, dt, mistFrame(2, yaw), false)
    assertTrue(retained.contentEquals(motion.translations(MistRotation.IDENTITY).copyOf()))
    motion.step(p, dt, mistFrame(2, yaw), true)
    assertTrue(motion.isAtRest)
    motion.step(p, dt, mistFrame(2, yaw), false, resetSample = true)
    assertTrue(motion.isAtRest)
  }

  @Test
  fun transientMissingParentClearsTheRestoredBendAndReacquiresWithoutStaleLag() {
    val motion = InfieMistMotion()
    val dt = 1f / 90f
    repeat(90) { motion.step(Vec3(it * dt * 2f, 0f, 0f), dt, mistFrame(), false) }
    assertFalse(motion.isAtRest)
    assertTrue(motion.speedMps > 1f)
    motion.reset() // Same operation as the Activity's missing-parent/restore-identity path.
    assertTrue(motion.isAtRest)
    assertEquals(0f, motion.speedMps, 0f)
    motion.step(Vec3(10f, 3f, 2f), dt, mistFrame(1), false)
    assertTrue(motion.translations(MistRotation.IDENTITY).contentEquals(InfieMistMotion().translations(MistRotation.IDENTITY)))
    assertEquals(0f, motion.speedMps, 0f)
    motion.step(Vec3(10f - dt, 3f, 2f), dt, mistFrame(1), false)
    assertFalse(motion.isAtRest)
    val tip = motion.translations(MistRotation.IDENTITY)[48]
    assertTrue("new leftward travel must trail right", tip > InfieMistMotion().translations(MistRotation.IDENTITY)[48])
  }

  @Test
  fun actualEntranceDrivesTimeVaryingPlumeAndSettlesAfterLanding() {
    val anchor = spiralAnchor()
    val viewer = StageLayout.nominalViewer(anchor)
    val dt = 1f / 90f
    for (kind in EntranceKind.entries) {
      val motion = InfieMistMotion()
      val duration = InfieEntrance.duration(false, kind)
      var maxOffset = 0f
      var visibleSamples = 0
      var variation = 0f
      var previous = 0f
      for (i in 0..((duration + 3f) / dt).toInt()) {
        val t = i * dt
        val stand = InfieEntrance.stand(t, false, anchor, viewer, kind)
        val entity = yawRotation(atan2(stand.faceX, stand.faceZ))
        val scale = SpatialHostConfig.INFIE_SCALE * InfieEntrance.scaleFactor(t, false, kind)
        val pivot = entity.rotate(Vec3(0f, 0.75f * scale, -0.025f * scale))
        motion.step(Vec3(stand.position.x + pivot.x, stand.position.y + pivot.y, stand.position.z + pivot.z), dt, mistFrame(), false)
        val path = motion.translations(entity.inverse())
        assertTrue(path.all { it.isFinite() })
        val displacement = abs(path[48]) + abs(path[50])
        maxOffset = maxOf(maxOffset, displacement)
        if (displacement > 0.35f) visibleSamples++
        variation += abs(path[48] - previous)
        previous = path[48]
      }
      assertTrue("$kind must visibly move the plume", maxOffset > 0.75f && visibleSamples > 100)
      assertTrue("$kind real trajectory must vary the response", variation > 1f)
      assertTrue("$kind settles to original Idle", motion.isAtRest)
    }
    // Full six-second Idle pivot + bob stay below the inspected deadband, with no persistent wake.
    val idle = InfieMistMotion()
    for (i in 0..1080) {
      val t = i * dt
      idle.step(Vec3(0.005f * sin(t), 0.015f * sin(t) + InfiePlacementCalculator.bob(t, false), 0.005f * cos(t)), dt, mistFrame(), false)
    }
    assertTrue(idle.isAtRest)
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
    // Visibility truth table: Sign-In and Entrance hide controls; Lesson, Home, and Project keep controls visible.
    assertFalse(HostLayout.SIGN_IN.showsControls)
    assertFalse(HostLayout.ENTRANCE.showsControls)
    assertTrue(HostLayout.LESSON.showsControls)
    assertTrue(HostLayout.HOME.showsControls)
    assertTrue(HostLayout.PROJECT.showsControls)
    assertEquals(0.80f, SpatialHostConfig.CONTROLS_WIDTH_M, 1e-5f)
    assertEquals(2.0f, SpatialHostConfig.CONTROLS_DEBUG_CURVE_RADIUS_M, 1e-5f)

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
            "controls point ($u,$iv) radial=$radial must stay >= 10 cm in front of Messages arc",
            radial <= SpatialHostConfig.WORKSPACE_DISTANCE_M - 0.10f,
          )
          val elevRad = atan2(p.y - viewer.y, radial)
          val gapDeg = (messagesBottomElevRad - elevRad) * 180f / PI.toFloat()
          assertTrue(
            "controls point ($u,$iv) angular gap below Messages ($gapDeg deg) must be >= 3 deg",
            gapDeg >= 3.0f,
          )
        }
      }

      // 4. Calibration placement hypotheses and optional flat reference geometry.
      assertVec(
        controls.surfaceCenter,
        StageLayout.controlsCalibrationOrigin(controls, ControlsCurveCalibrationMode.FLAT),
      )
      assertVec(
        controls.surfaceCenter,
        StageLayout.controlsCalibrationOrigin(controls, ControlsCurveCalibrationMode.CYLINDER_MIDPOINT),
      )
      val axisOrigin = StageLayout.controlsCalibrationOrigin(controls, ControlsCurveCalibrationMode.CYLINDER_AXIS)
      val axisOffset = dist3(axisOrigin, controls.surfaceCenter)
      assertEquals(SpatialHostConfig.CONTROLS_DEBUG_CURVE_RADIUS_M, axisOffset, 1e-4f)
      val flatRef = StageLayout.controlsFlatReference(anchor)
      assertEquals(
        SpatialHostConfig.CONTROLS_FLAT_REF_OFFSET_M,
        dist3(flatRef.surfaceCenter, controls.surfaceCenter),
        1e-4f,
      )
      assertTrue(flatRef.surfacePoint(0.5f, 1f).y < controls.surfacePoint(0.5f, 0f).y)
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

  @Test
  fun depthProtocolAndHomeDepthLayoutSeparateChatLeftProjectsRightAndInfieHighCenter() {
    assertEquals(
      PanelCommand.OpenProject("pet"),
      PanelProtocol.parseCommand("""{"version":1,"type":"depth.openProject","projectId":"pet"}"""),
    )
    assertEquals(
      PanelCommand.OpenProject("nothotdog"),
      PanelProtocol.parseCommand("""{"version":1,"type":"depth.openProject","projectId":"nothotdog"}"""),
    )
    assertEquals(
      PanelCommand.ReturnHome,
      PanelProtocol.parseCommand("""{"version":1,"type":"depth.home"}"""),
    )
    for (bad in listOf(
      """{"version":1,"type":"depth.openProject","projectId":"other"}""",
      """{"version":1,"type":"depth.openProject"}""",
      """{"version":1,"type":"depth.openProject","projectId":"pet","extra":1}""",
      """{"version":1,"type":"depth.home","projectId":"pet"}""",
    )) {
      assertNull("must reject $bad", PanelProtocol.parseCommand(bad))
    }

    // Actual +Z-forward viewer coordinates (Meta Spatial SDK left-handed frame: +Z ahead, +X right, -X left).
    val anchor = PanelPlacement(Vec3(0f, 1.31f, SpatialHostConfig.WORKSPACE_DISTANCE_M), HorizontalDir(0f, -1f))
    val viewer = StageLayout.nominalViewer(anchor)
    val homeMsg = StageLayout.homeMessages(anchor)
    val homePrj = StageLayout.homeProjects(anchor)
    val homeInfie = StageLayout.homeInfie(anchor)
    val controls = StageLayout.controls(anchor)

    // Chat sits viewer-left (-X), Projects sit viewer-right (+X), Infie sits centered and strictly above both side panels.
    assertTrue("chat must sit on viewer-left (-X), was ${homeMsg.position.x}", homeMsg.position.x < -0.25f)
    assertTrue("projects must sit on viewer-right (+X), was ${homePrj.position.x}", homePrj.position.x > 0.25f)
    assertEquals("Infie must be centered horizontally", 0f, homeInfie.position.x, 1e-4f)

    // Verified across rotated viewer headings in the SDK's left-handed frame (actual viewer-right = up x ahead = (ahead.z, -ahead.x)).
    for (ahead in listOf(
      HorizontalDir(0f, 1f),
      HorizontalDir(1f, 0f),
      HorizontalDir(0f, -1f),
      HorizontalDir(-1f, 0f),
    )) {
      val front = HorizontalDir(-ahead.x, -ahead.z)
      val rotatedAnchor = PanelPlacement(
        Vec3(ahead.x * SpatialHostConfig.WORKSPACE_DISTANCE_M, 1.31f, ahead.z * SpatialHostConfig.WORKSPACE_DISTANCE_M),
        front,
      )
      val sdkRight = HorizontalDir(ahead.z, -ahead.x)
      val msgPos = StageLayout.homeMessages(rotatedAnchor).position
      val prjPos = StageLayout.homeProjects(rotatedAnchor).position
      val msgDot = msgPos.x * sdkRight.x + msgPos.z * sdkRight.z
      val prjDot = prjPos.x * sdkRight.x + prjPos.z * sdkRight.z
      assertTrue("chat must stay viewer-left for ahead=$ahead (dot=$msgDot)", msgDot < -0.25f)
      assertTrue("projects must stay viewer-right for ahead=$ahead (dot=$prjDot)", prjDot > 0.25f)
    }

    // Lesson-to-Home chat glide stays on the same side (+18 deg -> +26 deg, shorter 8 deg outward glide).
    val lessonMsg = StageLayout.messages(anchor)
    val midGlide = StageLayout.lerpSlot(
      anchor,
      SpatialHostConfig.MESSAGES_YAW_RAD,
      SpatialHostConfig.HOME_MESSAGES_YAW_RAD,
      0.5f,
    )
    assertTrue(lessonMsg.position.x < -0.15f && midGlide.position.x < lessonMsg.position.x && homeMsg.position.x < midGlide.position.x)

    // Angular gap between left chat inner edge and right projects inner edge is positive.
    val msgHalfYaw = atan2(SpatialHostConfig.MESSAGES_WIDTH_M / 2f, SpatialHostConfig.WORKSPACE_DISTANCE_M)
    val prjHalfYaw = atan2(SpatialHostConfig.PROJECTS_WIDTH_M / 2f, SpatialHostConfig.WORKSPACE_DISTANCE_M)
    val centerGapDeg = ((SpatialHostConfig.HOME_MESSAGES_YAW_RAD - msgHalfYaw) -
      (SpatialHostConfig.HOME_PROJECTS_YAW_RAD + prjHalfYaw)) * 180f / PI.toFloat()
    assertTrue("center gap between chat and projects ($centerGapDeg deg) must be >= 4 deg", centerGapDeg >= 4f)

    // Infie's lowest point stays above the tops of both 0.46 m side panels.
    val infieBottomY = homeInfie.position.y - 1.717f * SpatialHostConfig.INFIE_SCALE
    val panelTopY = anchor.position.y + SpatialHostConfig.PROJECTS_HEIGHT_M * 0.5f
    assertTrue("Infie bottom $infieBottomY must clear side panel tops $panelTopY", infieBottomY > panelTopY)

    // Control Panel stays below Home panels with comfortable eye-line angular clearance.
    val panelBottomY = anchor.position.y - SpatialHostConfig.PROJECTS_HEIGHT_M * 0.5f
    val panelBottomElev = atan2(panelBottomY - viewer.y, SpatialHostConfig.WORKSPACE_DISTANCE_M)
    val ctrlTop = controls.surfacePoint(0.5f, 1f)
    val ctrlTopRadial = YawFollower.horizontalLength(ctrlTop.x - viewer.x, ctrlTop.z - viewer.z)
    val ctrlTopElev = atan2(ctrlTop.y - viewer.y, ctrlTopRadial)
    assertTrue("controls must stay >= 3 deg below Home panels", (panelBottomElev - ctrlTopElev) * 180f / PI.toFloat() >= 3f)
  }

  private fun minPanelToControlsClearanceM(
    panel: PanelPlacement,
    widthM: Float,
    heightM: Float,
    controls: TiltedPanelPlacement,
  ): Float {
    val panelRight = StageLayout.viewerRight(panel.forwardToViewer)
    var minDist = Float.MAX_VALUE
    for (iu in 0..8) {
      val pxOff = (iu / 8f - 0.5f) * widthM
      for (iv in 0..4) {
        val pyOff = (iv / 4f - 0.5f) * heightM
        val pPt = Vec3(
          panel.position.x + panelRight.x * pxOff,
          panel.position.y + pyOff,
          panel.position.z + panelRight.z * pxOff,
        )
        for (cu in 0..10) {
          for (cv in listOf(0f, 0.5f, 1f)) {
            val cPt = controls.surfacePoint(cu / 10f, cv)
            minDist = minOf(minDist, dist3(pPt, cPt))
          }
        }
      }
    }
    return minDist
  }

  @Test
  fun depthNavigatorHandlesMotionPassBehindCalmFadeDuplicatesPauseAndRecenter() {
    // Actual +Z-forward viewer coordinates (viewer at origin looking +Z; -X is viewer-left, +X is viewer-right).
    val anchor = PanelPlacement(Vec3(0f, 1.31f, SpatialHostConfig.WORKSPACE_DISTANCE_M), HorizontalDir(0f, -1f))
    val viewer = StageLayout.nominalViewer(anchor)
    val ahead = HorizontalDir(-anchor.forwardToViewer.x, -anchor.forwardToViewer.z)
    val expectedControls = StageLayout.controls(anchor)
    val restMsg = StageLayout.homeMessages(anchor)
    val restPrj = StageLayout.homeProjects(anchor)

    // 1. Motion mode: Home elements pass behind viewer while Project card approaches from distance,
    // and the 0.80 m control bar remains completely stationary and clear throughout.
    val nav = DepthNavigator()
    assertEquals(HostLayout.HOME, HostLayout.of(SessionStage.READY, lessonMode = false, depth = nav.depth))
    assertFalse(nav.openProject("invalid", reducedMotion = false))
    assertTrue(nav.openProject("pet", reducedMotion = false))
    assertEquals(DepthMode.PROJECT, nav.depth)
    assertEquals("pet", nav.projectId)
    assertTrue(nav.active)
    assertFalse(nav.calm)
    // Duplicate inputs during active transition are rejected.
    assertFalse(nav.openProject("nothotdog", reducedMotion = false))
    assertFalse(nav.returnHome(reducedMotion = false))

    val startFrame = nav.frame(anchor, viewer)!!
    assertTrue(startFrame.homeVisible)
    assertFalse(startFrame.projectVisible)
    assertEquals(1f, startFrame.infieOpacity, 1e-4f)
    assertEquals(expectedControls, startFrame.controlsPlacement)

    // Advance 0.30 s: Home panels spread outward (-X for chat, +X for projects) and move backward past viewer.
    assertFalse(nav.tick(0.1f))
    assertFalse(nav.tick(0.1f))
    assertFalse(nav.tick(0.1f))
    val midFrame = nav.frame(anchor, viewer)!!
    assertTrue(midFrame.homeVisible)
    assertTrue(midFrame.projectVisible)
    assertTrue(midFrame.infieOpacity in 0.05f..0.95f)
    assertEquals(expectedControls, midFrame.controlsPlacement)
    assertTrue(
      "Home chat must spread outward to viewer-left (-X): ${midFrame.messagesPlacement.position.x} vs ${restMsg.position.x}",
      midFrame.messagesPlacement.position.x < restMsg.position.x - 0.05f,
    )
    assertTrue(
      "Home projects must spread outward to viewer-right (+X): ${midFrame.projectsPlacement.position.x} vs ${restPrj.position.x}",
      midFrame.projectsPlacement.position.x > restPrj.position.x + 0.05f,
    )
    val homeMsgAhead = (restMsg.position.x - viewer.x) * ahead.x + (restMsg.position.z - viewer.z) * ahead.z
    val midMsgAhead = (midFrame.messagesPlacement.position.x - viewer.x) * ahead.x +
      (midFrame.messagesPlacement.position.z - viewer.z) * ahead.z
    assertTrue("Home chat must move backward past viewer", midMsgAhead < homeMsgAhead - 0.5f)
    val midCardDist = (midFrame.projectPlacement.position.x - viewer.x) * ahead.x +
      (midFrame.projectPlacement.position.z - viewer.z) * ahead.z
    assertTrue("Project card must approach from beyond workspace distance ($midCardDist)", midCardDist > SpatialHostConfig.WORKSPACE_DISTANCE_M + 0.5f)

    // Sample Motion Home -> Project at 90 Hz: controls stay stationary and passing Home panels keep >= 5 cm clearance.
    val leaveSampler = DepthNavigator()
    assertTrue(leaveSampler.openProject("pet", reducedMotion = false))
    var minLeaveClearance = Float.MAX_VALUE
    var maxLeaveTick = 0
    while (leaveSampler.active) {
      val f = leaveSampler.frame(anchor, viewer)!!
      assertEquals(expectedControls, f.controlsPlacement)
      if (f.homeVisible) {
        minLeaveClearance = minOf(
          minLeaveClearance,
          minPanelToControlsClearanceM(f.messagesPlacement, SpatialHostConfig.MESSAGES_WIDTH_M, SpatialHostConfig.MESSAGES_HEIGHT_M, f.controlsPlacement),
          minPanelToControlsClearanceM(f.projectsPlacement, SpatialHostConfig.PROJECTS_WIDTH_M, SpatialHostConfig.PROJECTS_HEIGHT_M, f.controlsPlacement),
        )
      }
      leaveSampler.tick(1f / 90f)
      assertTrue(++maxLeaveTick < 300)
    }
    assertTrue("Home -> Project passing panels clearance $minLeaveClearance m must be >= 0.05 m", minLeaveClearance >= 0.05f)

    // Pause (dt = 0) freezes transition time; recentering mid-transition aligns frame to new heading.
    val elapsedBeforePause = nav.elapsedSeconds
    assertFalse(nav.tick(0f))
    assertEquals(elapsedBeforePause, nav.elapsedSeconds, 0f)
    val turnedAnchor = PanelPlacement(Vec3(2f, 1.31f, -1f), HorizontalDir(-1f, 0f))
    val turnedViewer = StageLayout.nominalViewer(turnedAnchor)
    val turnedFrame = nav.frame(turnedAnchor, turnedViewer)!!
    val turnedAhead = HorizontalDir(-turnedAnchor.forwardToViewer.x, -turnedAnchor.forwardToViewer.z)
    val turnedCardAhead = (turnedFrame.projectPlacement.position.x - turnedViewer.x) * turnedAhead.x +
      (turnedFrame.projectPlacement.position.z - turnedViewer.z) * turnedAhead.z
    assertEquals(midCardDist, turnedCardAhead, 1e-3f)
    assertEquals(StageLayout.controls(turnedAnchor), turnedFrame.controlsPlacement)

    // Finish motion transition: settles cleanly at Project depth with projectId preserved.
    var settled = false
    repeat(20) { if (nav.tick(0.05f)) settled = true }
    assertTrue(settled)
    assertFalse(nav.active)
    assertEquals("pet", nav.projectId)
    assertEquals(HostLayout.PROJECT, HostLayout.of(SessionStage.READY, lessonMode = false, depth = nav.depth))
    assertTrue(HostLayout.PROJECT.showsControls)
    // Project-to-Project is strictly protected while in Project depth.
    assertFalse(nav.openProject("pet", reducedMotion = false))
    assertFalse(nav.openProject("nothotdog", reducedMotion = false))
    assertEquals("pet", nav.projectId)
    assertFalse(nav.active)

    // Sample Motion Project -> Home return at 90 Hz: outward spread mirrors side signs, controls stay stationary, clearance >= 5 cm.
    assertTrue(nav.returnHome(reducedMotion = false))
    var minReturnClearance = Float.MAX_VALUE
    var checkedMidReturn = false
    var maxReturnTick = 0
    while (nav.active) {
      val f = nav.frame(anchor, viewer)!!
      assertEquals(expectedControls, f.controlsPlacement)
      if (f.homeVisible) {
        if (!checkedMidReturn && nav.elapsedSeconds >= 0.25f) {
          checkedMidReturn = true
          assertTrue(
            "Returning chat must stay outward viewer-left (-X): ${f.messagesPlacement.position.x} vs ${restMsg.position.x}",
            f.messagesPlacement.position.x < restMsg.position.x - 0.05f,
          )
          assertTrue(
            "Returning projects must stay outward viewer-right (+X): ${f.projectsPlacement.position.x} vs ${restPrj.position.x}",
            f.projectsPlacement.position.x > restPrj.position.x + 0.05f,
          )
        }
        minReturnClearance = minOf(
          minReturnClearance,
          minPanelToControlsClearanceM(f.messagesPlacement, SpatialHostConfig.MESSAGES_WIDTH_M, SpatialHostConfig.MESSAGES_HEIGHT_M, f.controlsPlacement),
          minPanelToControlsClearanceM(f.projectsPlacement, SpatialHostConfig.PROJECTS_WIDTH_M, SpatialHostConfig.PROJECTS_HEIGHT_M, f.controlsPlacement),
        )
      }
      nav.tick(1f / 90f)
      assertTrue(++maxReturnTick < 300)
    }
    assertTrue(checkedMidReturn)
    assertTrue("Project -> Home returning panels clearance $minReturnClearance m must be >= 0.05 m", minReturnClearance >= 0.05f)
    assertFalse(nav.active)
    assertEquals(DepthMode.HOME, nav.depth)

    // 2. Calm mode: simple fade with ZERO 3D translation and stationary controls.
    assertTrue(nav.openProject("nothotdog", reducedMotion = true))
    assertTrue(nav.calm)
    assertEquals("nothotdog", nav.projectId)
    val calmEarly = nav.frame(anchor, viewer)!!
    assertVec(StageLayout.homeMessages(anchor).position, calmEarly.messagesPlacement.position)
    assertVec(StageLayout.homeProjects(anchor).position, calmEarly.projectsPlacement.position)
    assertVec(StageLayout.projectCard(anchor).position, calmEarly.projectPlacement.position)
    assertEquals(expectedControls, calmEarly.controlsPlacement)
    assertTrue(calmEarly.homeVisible)
    assertFalse(calmEarly.projectVisible)
    nav.tick(0.1f)
    nav.tick(0.1f)
    val calmLate = nav.frame(anchor, viewer)!!
    assertFalse(calmLate.homeVisible)
    assertTrue(calmLate.projectVisible)
    assertEquals(expectedControls, calmLate.controlsPlacement)
    assertVec(StageLayout.projectCard(anchor).position, calmLate.projectPlacement.position)
    assertTrue(nav.tick(0.1f) || nav.tick(0.1f))
    assertFalse(nav.active)
    assertEquals("nothotdog", nav.projectId)
    assertFalse(nav.openProject("pet", reducedMotion = true))

    assertTrue(nav.returnHome(reducedMotion = true))
    assertTrue(nav.calm)
    while (nav.active) {
      assertEquals(expectedControls, nav.frame(anchor, viewer)!!.controlsPlacement)
      nav.tick(0.05f)
    }
    assertFalse(nav.active)
    assertEquals(DepthMode.HOME, nav.depth)
  }

  @Test
  fun rightHandPinchButtonAClicksFloatingPanelsWhileControllerARemainsLessonContinueOnly() {
    val arbiter = PanelInputArbiterLogic()
    val mainHandle = 100L
    val controlsHandle = 200L
    val projectsHandle = 300L
    val buttonA = 1
    val triggerR = 32
    val clickMask = buttonA or 4 or 16 or triggerR
    val handMask = 16 or triggerR

    arbiter.registerPanel(mainHandle, visible = true, allowControllerButtonA = true)
    arbiter.registerPanel(controlsHandle, visible = true, allowControllerButtonA = false)
    arbiter.registerPanel(projectsHandle, visible = true, allowControllerButtonA = false)

    // Physical controller A press on floating CONTROLS must NOT click UI (reserved for Meet Infie Continue).
    val ctrlPressControls = arbiter.evaluateDispatch(
      receiverPanelHandle = controlsHandle,
      hitPanelHandle = controlsHandle,
      sourceId = 10L,
      sourceKind = InputSourceKind.CONTROLLER,
      changedButtons = buttonA,
      buttonState = buttonA,
      hardwareButtonState = buttonA,
      clickButtonsMask = clickMask,
      buttonABit = buttonA,
      handTriggerMask = handMask,
      nowMs = 100L,
    )
    assertTrue(ctrlPressControls.allow)
    assertTrue(ctrlPressControls.suppressedControllerButtonA)
    assertEquals(0, ctrlPressControls.changedButtons)
    assertEquals(0, ctrlPressControls.buttonState)

    // Physical controller A on MAIN sign-in card remains allowed.
    val ctrlPressMain = arbiter.evaluateDispatch(
      receiverPanelHandle = mainHandle,
      hitPanelHandle = mainHandle,
      sourceId = 10L,
      sourceKind = InputSourceKind.CONTROLLER,
      changedButtons = buttonA,
      buttonState = buttonA,
      hardwareButtonState = buttonA,
      clickButtonsMask = clickMask,
      buttonABit = buttonA,
      handTriggerMask = handMask,
      nowMs = 110L,
    )
    assertTrue(ctrlPressMain.allow)
    assertFalse(ctrlPressMain.suppressedControllerButtonA)
    assertEquals(buttonA, ctrlPressMain.changedButtons)
    assertEquals(buttonA, ctrlPressMain.buttonState)

    // Physical controller TriggerR still clicks floating panels normally.
    val ctrlTriggerProjects = arbiter.evaluateDispatch(
      receiverPanelHandle = projectsHandle,
      hitPanelHandle = projectsHandle,
      sourceId = 10L,
      sourceKind = InputSourceKind.CONTROLLER,
      changedButtons = triggerR,
      buttonState = triggerR,
      hardwareButtonState = triggerR,
      clickButtonsMask = clickMask,
      buttonABit = buttonA,
      handTriggerMask = handMask,
      nowMs = 120L,
    )
    assertTrue(ctrlTriggerProjects.allow)
    assertEquals(triggerR, ctrlTriggerProjects.buttonState)

    // Right-hand index pinch (HandsHSR maps aim pinch -> ButtonA) clicks CONTROLS and PROJECTS.
    val handPinchControls = arbiter.evaluateDispatch(
      receiverPanelHandle = controlsHandle,
      hitPanelHandle = controlsHandle,
      sourceId = 509L,
      sourceKind = InputSourceKind.HAND,
      changedButtons = buttonA,
      buttonState = buttonA,
      hardwareButtonState = buttonA,
      clickButtonsMask = clickMask,
      buttonABit = buttonA,
      handTriggerMask = handMask,
      nowMs = 200L,
    )
    assertTrue(handPinchControls.allow)
    assertFalse(handPinchControls.suppressedControllerButtonA)
    assertEquals(buttonA, handPinchControls.changedButtons)
    assertEquals(buttonA, handPinchControls.buttonState)
  }

  @Test
  fun stuckIsdkSelectCountPhantomTriggerRedirectsHoverCleanlyAndPreservesDirectPoke() {
    val arbiter = PanelInputArbiterLogic()
    val projectsHandle = 300L
    val controlsHandle = 200L
    val buttonA = 1
    val triggerR = 32
    val clickMask = buttonA or 4 or 16 or triggerR
    val handMask = 16 or triggerR

    arbiter.registerPanel(projectsHandle, visible = true, allowControllerButtonA = false)
    arbiter.registerPanel(controlsHandle, visible = true, allowControllerButtonA = false)

    // 1. Right hand pinches PROJECTS with ButtonA, then releases (Cancel / Unselect).
    arbiter.onPointerEvent(projectsHandle, 509L, PanelInputArbiterLogic.POINTER_HOVER)
    arbiter.onPointerEvent(projectsHandle, 509L, PanelInputArbiterLogic.POINTER_SELECT)
    arbiter.evaluateDispatch(
      receiverPanelHandle = projectsHandle,
      hitPanelHandle = projectsHandle,
      sourceId = 509L,
      sourceKind = InputSourceKind.HAND,
      changedButtons = buttonA,
      buttonState = buttonA,
      hardwareButtonState = buttonA,
      clickButtonsMask = clickMask,
      buttonABit = buttonA,
      handTriggerMask = handMask,
      nowMs = 100L,
    )
    arbiter.onPointerEvent(projectsHandle, 509L, PanelInputArbiterLogic.POINTER_CANCEL)

    // 2. ISDK selectCount leaked: Scene.onInput routes CONTROLS hit to PROJECTS with phantom ButtonTriggerR.
    val redirect = arbiter.evaluateDispatch(
      receiverPanelHandle = projectsHandle,
      hitPanelHandle = controlsHandle,
      sourceId = 509L,
      sourceKind = InputSourceKind.HAND,
      changedButtons = 0,
      buttonState = triggerR,
      hardwareButtonState = 0,
      clickButtonsMask = clickMask,
      buttonABit = buttonA,
      handTriggerMask = handMask,
      nowMs = 114L,
    )
    assertFalse(redirect.allow)
    assertTrue(redirect.phantomTriggerCleared)
    assertEquals(controlsHandle, redirect.forwardHoverToPanelHandle)

    // 3. Direct near-field hand poke on CONTROLS (Select with hardwareButtonState == 0)
    //    recovers ACTION_DOWN even if IsdkSystem emitted changedButtons == 0!
    arbiter.onPointerEvent(controlsHandle, 509L, PanelInputArbiterLogic.POINTER_HOVER, triggerR)
    arbiter.onPointerEvent(controlsHandle, 509L, PanelInputArbiterLogic.POINTER_SELECT, triggerR)
    val pokeHeld = arbiter.evaluateDispatch(
      receiverPanelHandle = controlsHandle,
      hitPanelHandle = controlsHandle,
      sourceId = 509L,
      sourceKind = InputSourceKind.HAND,
      changedButtons = 0,
      buttonState = triggerR,
      hardwareButtonState = 0,
      clickButtonsMask = clickMask,
      buttonABit = buttonA,
      handTriggerMask = handMask,
      nowMs = 150L,
    )
    assertTrue(pokeHeld.allow)
    assertFalse(pokeHeld.phantomTriggerCleared)
    assertTrue(pokeHeld.synthesizedPokeTransition)
    assertEquals(triggerR, pokeHeld.changedButtons)
    assertEquals(triggerR, pokeHeld.buttonState)

    // 4. On Unselect, even with IsdkSystem selectCount >= 1 (changedButtons == 0, buttonState == triggerR),
    //    synthesizes a clean ACTION_UP (changedButtons == triggerR, buttonState == 0) instead of stopInput.
    arbiter.onPointerEvent(controlsHandle, 509L, PanelInputArbiterLogic.POINTER_UNSELECT, triggerR)
    val synthesizedRelease = arbiter.evaluateDispatch(
      receiverPanelHandle = controlsHandle,
      hitPanelHandle = controlsHandle,
      sourceId = 509L,
      sourceKind = InputSourceKind.HAND,
      changedButtons = 0,
      buttonState = triggerR,
      hardwareButtonState = 0,
      clickButtonsMask = clickMask,
      buttonABit = buttonA,
      handTriggerMask = handMask,
      nowMs = 162L,
    )
    assertTrue(synthesizedRelease.allow)
    assertTrue(synthesizedRelease.synthesizedPokeTransition)
    assertFalse(synthesizedRelease.stopCurrentSourceBeforeDispatch)
    assertEquals(triggerR, synthesizedRelease.changedButtons)
    assertEquals(0, synthesizedRelease.buttonState)

    // 5. Subsequent post-release hover with phantom triggerR is stripped cleanly to hover (0, 0).
    val postReleasePhantom = arbiter.evaluateDispatch(
      receiverPanelHandle = controlsHandle,
      hitPanelHandle = controlsHandle,
      sourceId = 509L,
      sourceKind = InputSourceKind.HAND,
      changedButtons = 0,
      buttonState = triggerR,
      hardwareButtonState = 0,
      clickButtonsMask = clickMask,
      buttonABit = buttonA,
      handTriggerMask = handMask,
      nowMs = 174L,
    )
    assertTrue(postReleasePhantom.allow)
    assertTrue(postReleasePhantom.phantomTriggerCleared)
    assertFalse(postReleasePhantom.stopCurrentSourceBeforeDispatch)
    assertEquals(0, postReleasePhantom.changedButtons)
    assertEquals(0, postReleasePhantom.buttonState)
  }

  @Test
  fun directPokeRecoversAfterCancelAndInactivityAcrossBothHandsAndPanels() {
    val arbiter = PanelInputArbiterLogic()
    val controlsHandle = 200L
    val projectsHandle = 300L
    val projectHandle = 400L
    val buttonA = 1
    val buttonX = 4
    val triggerL = 16
    val triggerR = 32
    val clickMask = buttonA or buttonX or triggerL or triggerR
    val handMask = triggerL or triggerR

    arbiter.registerPanel(controlsHandle, visible = true, allowControllerButtonA = false)
    arbiter.registerPanel(projectsHandle, visible = true, allowControllerButtonA = false)
    arbiter.registerPanel(projectHandle, visible = false, allowControllerButtonA = false)

    // Reproduce 22:18:52.938–22:18:55.108: both hands poke CONTROLS, both Cancel, both go inactive.
    arbiter.onPointerEvent(controlsHandle, 509L, PanelInputArbiterLogic.POINTER_SELECT, triggerR)
    arbiter.evaluateDispatch(controlsHandle, controlsHandle, 509L, InputSourceKind.HAND, triggerR, triggerR, 0, clickMask, buttonA, handMask, 100L)
    arbiter.onPointerEvent(controlsHandle, 508L, PanelInputArbiterLogic.POINTER_SELECT, triggerL)
    arbiter.evaluateDispatch(controlsHandle, controlsHandle, 508L, InputSourceKind.HAND, triggerL, triggerL, 0, clickMask, buttonA, handMask, 150L)
    val cancelR = arbiter.onPointerEvent(controlsHandle, 509L, PanelInputArbiterLogic.POINTER_CANCEL, triggerR)
    val cancelL = arbiter.onPointerEvent(controlsHandle, 508L, PanelInputArbiterLogic.POINTER_CANCEL, triggerL)
    assertTrue(cancelR.clearSceneFocusIfNoOtherSelect)
    assertEquals(508L, cancelL.cancelSourceId)
    assertEquals(0, arbiter.activeSelectCount(508L))
    assertEquals(0, arbiter.activeSelectCount(509L))
    arbiter.onSourceInactive(508L)
    arbiter.onSourceInactive(509L)

    // Reproduce 22:19:17–22:19:21: IsdkSystem selectCount leaked >= 1 for 508/509, and lastFocused is PROJECTS.
    // Left hand (508) direct poke Select (pointerType=5) hits CONTROLS while Scene routes to PROJECTS with (0, triggerL).
    arbiter.onPointerEvent(controlsHandle, 508L, PanelInputArbiterLogic.POINTER_HOVER, triggerL)
    arbiter.onPointerEvent(controlsHandle, 508L, PanelInputArbiterLogic.POINTER_SELECT, triggerL)
    val misroutedPoke = arbiter.evaluateDispatch(
      receiverPanelHandle = projectsHandle,
      hitPanelHandle = controlsHandle,
      sourceId = 508L,
      sourceKind = InputSourceKind.HAND,
      changedButtons = 0,
      buttonState = triggerL,
      hardwareButtonState = 0,
      clickButtonsMask = clickMask,
      buttonABit = buttonA,
      handTriggerMask = handMask,
      nowMs = 500L,
    )
    assertFalse(misroutedPoke.allow)
    assertEquals(controlsHandle, misroutedPoke.forwardHoverToPanelHandle)

    // Forwarded (or fallback-flushed) dispatch to CONTROLS recovers fresh ACTION_DOWN with triggerL.
    val controlsDownL = arbiter.evaluateDispatch(
      receiverPanelHandle = controlsHandle,
      hitPanelHandle = controlsHandle,
      sourceId = 508L,
      sourceKind = InputSourceKind.HAND,
      changedButtons = 0,
      buttonState = 0,
      hardwareButtonState = 0,
      clickButtonsMask = clickMask,
      buttonABit = buttonA,
      handTriggerMask = handMask,
      nowMs = 501L,
    )
    assertTrue(controlsDownL.allow)
    assertTrue(controlsDownL.synthesizedPokeTransition)
    assertEquals(triggerL, controlsDownL.changedButtons)
    assertEquals(triggerL, controlsDownL.buttonState)

    // Mid-poke Move preserves held triggerL, and Unselect recovers clean ACTION_UP (changedButtons=triggerL, buttonState=0).
    val controlsMoveL = arbiter.evaluateDispatch(
      receiverPanelHandle = controlsHandle,
      hitPanelHandle = controlsHandle,
      sourceId = 508L,
      sourceKind = InputSourceKind.HAND,
      changedButtons = 0,
      buttonState = 0,
      hardwareButtonState = 0,
      clickButtonsMask = clickMask,
      buttonABit = buttonA,
      handTriggerMask = handMask,
      nowMs = 515L,
    )
    assertTrue(controlsMoveL.allow)
    assertFalse(controlsMoveL.synthesizedPokeTransition)
    assertEquals(0, controlsMoveL.changedButtons)
    assertEquals(triggerL, controlsMoveL.buttonState)

    arbiter.onPointerEvent(controlsHandle, 508L, PanelInputArbiterLogic.POINTER_UNSELECT, triggerL)
    val controlsUpL = arbiter.evaluateDispatch(
      receiverPanelHandle = controlsHandle,
      hitPanelHandle = controlsHandle,
      sourceId = 508L,
      sourceKind = InputSourceKind.HAND,
      changedButtons = 0,
      buttonState = triggerL,
      hardwareButtonState = 0,
      clickButtonsMask = clickMask,
      buttonABit = buttonA,
      handTriggerMask = handMask,
      nowMs = 560L,
    )
    assertTrue(controlsUpL.allow)
    assertTrue(controlsUpL.synthesizedPokeTransition)
    assertEquals(triggerL, controlsUpL.changedButtons)
    assertEquals(0, controlsUpL.buttonState)

    // Right hand (509) direct poke Select (pointerType=6) succeeds immediately even while 508 still hovers CONTROLS!
    arbiter.onPointerEvent(controlsHandle, 509L, PanelInputArbiterLogic.POINTER_HOVER, triggerR)
    arbiter.onPointerEvent(controlsHandle, 509L, PanelInputArbiterLogic.POINTER_SELECT, triggerR)
    val controlsDownR = arbiter.evaluateDispatch(
      receiverPanelHandle = controlsHandle,
      hitPanelHandle = controlsHandle,
      sourceId = 509L,
      sourceKind = InputSourceKind.HAND,
      changedButtons = 0,
      buttonState = triggerR,
      hardwareButtonState = 0,
      clickButtonsMask = clickMask,
      buttonABit = buttonA,
      handTriggerMask = handMask,
      nowMs = 580L,
    )
    assertTrue(controlsDownR.allow)
    assertTrue(controlsDownR.synthesizedPokeTransition)
    assertEquals(508L, controlsDownR.releasePreviousSourceId)
    assertTrue(controlsDownR.resetDelegateBeforeDispatch)
    assertEquals(triggerR, controlsDownR.changedButtons)
    assertEquals(triggerR, controlsDownR.buttonState)

    arbiter.onPointerEvent(controlsHandle, 509L, PanelInputArbiterLogic.POINTER_UNSELECT, triggerR)
    val controlsUpR = arbiter.evaluateDispatch(
      receiverPanelHandle = controlsHandle,
      hitPanelHandle = controlsHandle,
      sourceId = 509L,
      sourceKind = InputSourceKind.HAND,
      changedButtons = 0,
      buttonState = triggerR,
      hardwareButtonState = 0,
      clickButtonsMask = clickMask,
      buttonABit = buttonA,
      handTriggerMask = handMask,
      nowMs = 630L,
    )
    assertTrue(controlsUpR.allow)
    assertEquals(triggerR, controlsUpR.changedButtons)
    assertEquals(0, controlsUpR.buttonState)

    // Pinches (22:19:22–29) remain intact for both hands without synthetic trigger overrides.
    val pinchR = arbiter.evaluateDispatch(
      receiverPanelHandle = projectsHandle,
      hitPanelHandle = projectsHandle,
      sourceId = 509L,
      sourceKind = InputSourceKind.HAND,
      changedButtons = buttonA,
      buttonState = buttonA,
      hardwareButtonState = buttonA,
      clickButtonsMask = clickMask,
      buttonABit = buttonA,
      handTriggerMask = handMask,
      nowMs = 700L,
    )
    assertTrue(pinchR.allow)
    assertFalse(pinchR.synthesizedPokeTransition)
    assertEquals(buttonA, pinchR.changedButtons)
    assertEquals(buttonA, pinchR.buttonState)

    val pinchL = arbiter.evaluateDispatch(
      receiverPanelHandle = controlsHandle,
      hitPanelHandle = controlsHandle,
      sourceId = 508L,
      sourceKind = InputSourceKind.HAND,
      changedButtons = buttonX,
      buttonState = buttonX,
      hardwareButtonState = buttonX,
      clickButtonsMask = clickMask,
      buttonABit = buttonA,
      handTriggerMask = handMask,
      nowMs = 720L,
    )
    assertTrue(pinchL.allow)
    assertFalse(pinchL.synthesizedPokeTransition)
    assertEquals(buttonX, pinchL.changedButtons)
    assertEquals(buttonX, pinchL.buttonState)
  }

  @Test
  fun crossPanelDragWithActiveSelectPreservesCaptureWhileUnselectedPanelForwardsPoke() {
    val arbiter = PanelInputArbiterLogic()
    val projectsHandle = 300L
    val controlsHandle = 200L
    val buttonA = 1
    val triggerR = 32
    val clickMask = buttonA or 4 or 16 or triggerR
    val handMask = 16 or triggerR

    arbiter.registerPanel(projectsHandle, visible = true, allowControllerButtonA = false)
    arbiter.registerPanel(controlsHandle, visible = true, allowControllerButtonA = false)

    // 509 starts an active poke on PROJECTS and drags onto CONTROLS: PROJECTS retains drag capture.
    arbiter.onPointerEvent(projectsHandle, 509L, PanelInputArbiterLogic.POINTER_SELECT, triggerR)
    val startProjects = arbiter.evaluateDispatch(
      receiverPanelHandle = projectsHandle,
      hitPanelHandle = projectsHandle,
      sourceId = 509L,
      sourceKind = InputSourceKind.HAND,
      changedButtons = triggerR,
      buttonState = triggerR,
      hardwareButtonState = 0,
      clickButtonsMask = clickMask,
      buttonABit = buttonA,
      handTriggerMask = handMask,
      nowMs = 100L,
    )
    assertTrue(startProjects.allow)

    val dragAcrossControls = arbiter.evaluateDispatch(
      receiverPanelHandle = projectsHandle,
      hitPanelHandle = controlsHandle,
      sourceId = 509L,
      sourceKind = InputSourceKind.HAND,
      changedButtons = 0,
      buttonState = triggerR,
      hardwareButtonState = 0,
      clickButtonsMask = clickMask,
      buttonABit = buttonA,
      handTriggerMask = handMask,
      nowMs = 115L,
    )
    assertTrue(dragAcrossControls.allow)
    assertNull(dragAcrossControls.forwardHoverToPanelHandle)

    // Once PROJECTS unselects, a poke hitting CONTROLS redirects to CONTROLS cleanly.
    arbiter.onPointerEvent(projectsHandle, 509L, PanelInputArbiterLogic.POINTER_UNSELECT, triggerR)
    val releaseProjects = arbiter.evaluateDispatch(
      receiverPanelHandle = projectsHandle,
      hitPanelHandle = projectsHandle,
      sourceId = 509L,
      sourceKind = InputSourceKind.HAND,
      changedButtons = triggerR,
      buttonState = 0,
      hardwareButtonState = 0,
      clickButtonsMask = clickMask,
      buttonABit = buttonA,
      handTriggerMask = handMask,
      nowMs = 140L,
    )
    assertTrue(releaseProjects.allow)

    arbiter.onPointerEvent(controlsHandle, 509L, PanelInputArbiterLogic.POINTER_SELECT, triggerR)
    val redirectControls = arbiter.evaluateDispatch(
      receiverPanelHandle = projectsHandle,
      hitPanelHandle = controlsHandle,
      sourceId = 509L,
      sourceKind = InputSourceKind.HAND,
      changedButtons = 0,
      buttonState = triggerR,
      hardwareButtonState = 0,
      clickButtonsMask = clickMask,
      buttonABit = buttonA,
      handTriggerMask = handMask,
      nowMs = 200L,
    )
    assertFalse(redirectControls.allow)
    assertEquals(controlsHandle, redirectControls.forwardHoverToPanelHandle)
  }

  @Test
  fun projectsPanelReleasesLocksOnNavigationHideAndHandOrControllerHandoff() {
    val arbiter = PanelInputArbiterLogic()
    val projectsHandle = 300L
    val buttonA = 1
    val triggerR = 32
    val clickMask = buttonA or 4 or 16 or triggerR
    val handMask = 16 or triggerR

    arbiter.registerPanel(projectsHandle, visible = true, allowControllerButtonA = false)

    // Right hand (509) hovers and presses PROJECTS.
    arbiter.onPointerEvent(projectsHandle, 509L, PanelInputArbiterLogic.POINTER_HOVER)
    arbiter.onPointerEvent(projectsHandle, 509L, PanelInputArbiterLogic.POINTER_SELECT)
    val rPress = arbiter.evaluateDispatch(
      receiverPanelHandle = projectsHandle,
      hitPanelHandle = projectsHandle,
      sourceId = 509L,
      sourceKind = InputSourceKind.HAND,
      changedButtons = buttonA,
      buttonState = buttonA,
      hardwareButtonState = buttonA,
      clickButtonsMask = clickMask,
      buttonABit = buttonA,
      handTriggerMask = handMask,
      nowMs = 100L,
    )
    assertTrue(rPress.allow)

    // While 509 actively holds/hovers, another hover within the jitter window does not steal focus.
    val lHoverDuringLock = arbiter.evaluateDispatch(
      receiverPanelHandle = projectsHandle,
      hitPanelHandle = projectsHandle,
      sourceId = 508L,
      sourceKind = InputSourceKind.HAND,
      changedButtons = 0,
      buttonState = 0,
      hardwareButtonState = 0,
      clickButtonsMask = clickMask,
      buttonABit = buttonA,
      handTriggerMask = handMask,
      nowMs = 110L,
    )
    assertFalse(lHoverDuringLock.allow)

    // Navigating Home -> Project hides PROJECTS cleanly, releasing all locks and scene focus.
    val hideEffect = arbiter.onPanelVisibilityChanged(projectsHandle, visible = false)
    assertEquals(listOf(509L), hideEffect.releasedSourceIds)
    assertEquals(listOf(509L), hideEffect.sourcesToClearSceneFocus)

    // Returning to Home shows PROJECTS again; controller (or left hand) clicks immediately without stuck lock.
    val showEffect = arbiter.onPanelVisibilityChanged(projectsHandle, visible = true)
    assertTrue(showEffect.releasedSourceIds.isEmpty())

    arbiter.onPointerEvent(projectsHandle, 11L, PanelInputArbiterLogic.POINTER_HOVER)
    val ctrlHover = arbiter.evaluateDispatch(
      receiverPanelHandle = projectsHandle,
      hitPanelHandle = projectsHandle,
      sourceId = 11L,
      sourceKind = InputSourceKind.CONTROLLER,
      changedButtons = 0,
      buttonState = 0,
      hardwareButtonState = 0,
      clickButtonsMask = clickMask,
      buttonABit = buttonA,
      handTriggerMask = handMask,
      nowMs = 300L,
    )
    assertTrue(ctrlHover.allow)

    // Even if 509 hung without Unhover, a fresh press from left hand 508 or controller immediately claims PROJECTS.
    arbiter.onPointerEvent(projectsHandle, 509L, PanelInputArbiterLogic.POINTER_HOVER)
    arbiter.evaluateDispatch(
      receiverPanelHandle = projectsHandle,
      hitPanelHandle = projectsHandle,
      sourceId = 509L,
      sourceKind = InputSourceKind.HAND,
      changedButtons = 0,
      buttonState = 0,
      hardwareButtonState = 0,
      clickButtonsMask = clickMask,
      buttonABit = buttonA,
      handTriggerMask = handMask,
      nowMs = 350L,
    )
    val ctrlClick = arbiter.evaluateDispatch(
      receiverPanelHandle = projectsHandle,
      hitPanelHandle = projectsHandle,
      sourceId = 11L,
      sourceKind = InputSourceKind.CONTROLLER,
      changedButtons = triggerR,
      buttonState = triggerR,
      hardwareButtonState = triggerR,
      clickButtonsMask = clickMask,
      buttonABit = buttonA,
      handTriggerMask = handMask,
      nowMs = 360L,
    )
    assertTrue(ctrlClick.allow)
    assertEquals(509L, ctrlClick.releasePreviousSourceId)
    assertTrue(ctrlClick.resetDelegateBeforeDispatch)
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
  @Test
  fun bentControlBarDrawsOverTheFlatInputPlaneWithBoundedDepthAndNoSidewaysError() {
    val width = SpatialHostConfig.CONTROLS_WIDTH_M
    val height = SpatialHostConfig.CONTROLS_HEIGHT_M
    val radius = SpatialHostConfig.CONTROLS_CURVE_RADIUS_M
    val columns = SpatialHostConfig.CONTROLS_CURVE_COLUMNS
    val mesh = ControlsBentSurface.build()

    // The bend is visible but gentle: ends rise 20 mm, and nothing strays more than 10 mm
    // in front of or behind the flat input plane (z = 0 in panel space).
    assertEquals(0.020f, ControlsBentSurface.sagitta(width, radius), 5e-4f)
    val maxDev = ControlsBentSurface.maxDepthDeviation(width, radius)
    assertTrue("max depth deviation $maxDev must stay <= 10 mm", maxDev <= 0.0101f)
    assertEquals((columns + 1) * 2, mesh.vertexCount)
    assertEquals(columns * 12, mesh.indices.size)
    assertTrue(mesh.indices.all { it in 0 until mesh.vertexCount })

    var sawBehind = false
    var sawInFront = false
    for (k in 0 until mesh.vertexCount) {
      val x = mesh.positions[k * 3]
      val y = mesh.positions[k * 3 + 1]
      val z = mesh.positions[k * 3 + 2]
      val u = mesh.uvs[k * 2]
      val v = mesh.uvs[k * 2 + 1]
      // No sideways error: the pixel ISDK maps to u is drawn at the flat plane's x for u.
      // u grows toward +X (the viewer's right in Spatial SDK's left-handed frame); v = 0 is the top.
      assertEquals("vertex $k x must equal flat-plane x for u", (u - 0.5f) * width, x, 1e-5f)
      assertEquals(if (v == 0f) height / 2f else -height / 2f, y, 1e-6f)
      assertTrue("vertex $k depth $z exceeds bound", abs(z) <= maxDev + 1e-6f)
      if (z > 0f) sawBehind = true
      if (z < 0f) sawInFront = true
      // Normals are unit length and face the viewer (-Z), tilting outward at the ends.
      val nx = mesh.normals[k * 3]
      val nz = mesh.normals[k * 3 + 2]
      assertEquals(1f, kotlin.math.sqrt(nx * nx + nz * nz), 1e-4f)
      assertTrue("normal must face the viewer", nz < 0f)
      assertTrue("normal leans toward the bar's center", nx * x <= 1e-6f)
    }
    assertTrue("center must sit behind the input plane", sawBehind)
    assertTrue("ends must lean in front of the input plane (concave toward viewer)", sawInFront)
    assertEquals(maxDev, ControlsBentSurface.localZ(0f, width, radius), 1e-6f)
    assertEquals(-maxDev, ControlsBentSurface.localZ(width / 2f, width, radius), 1e-6f)
    assertEquals(-maxDev, ControlsBentSurface.localZ(-width / 2f, width, radius), 1e-6f)

    // Every vertex lies on one circle of the configured radius (a true arc, not facets that drift).
    val axisZ = maxDev - radius
    for (k in 0 until mesh.vertexCount) {
      val dx = mesh.positions[k * 3]
      val dz = mesh.positions[k * 3 + 2] - axisZ
      assertEquals(radius, kotlin.math.sqrt(dx * dx + dz * dz), 1e-4f)
    }
    // Double-sided like the SDK's thin panel box: each quad appears in both windings.
    val first = mesh.indices.copyOfRange(0, 3).toList()
    val mirrored = mesh.indices.copyOfRange(6, 9).toList()
    assertEquals(first.toSet(), mirrored.toSet())
    assertTrue(first != mirrored)
    assertThrows(IllegalArgumentException::class.java) { ControlsBentSurface.sagitta(1f, 0.4f) }
  }

  @Test
  fun ambientBackdropIsNavyWithFourBroadSoftSlowGlowsOnDistinctAxesAndHoldsForReducedMotion() {
    // Sky: visibly navy (blue clearly dominant), still dark, given as display sRGB / 255. The
    // previous linear-converted ink rendered as (1,1,1) on a Quest 3S, i.e. black.
    val sky = AmbientBackdrop.skyColor()
    assertEquals(0x0D / 255f, sky[0], 1e-6f)
    assertEquals(0x16 / 255f, sky[1], 1e-6f)
    assertEquals(0x30 / 255f, sky[2], 1e-6f)
    assertTrue("sky must be navy: blue leads red and green", sky[2] > sky[1] * 1.8f && sky[2] > sky[0] * 3f)
    assertTrue("sky must stay dark", sky.all { it < 0.22f })
    assertTrue("sky must not crush to black on device", sky[2] * 255f >= 40f)

    val glows = AmbientBackdrop.GLOWS
    assertEquals(4, glows.size)
    assertEquals(4, glows.map { it.colorSrgb }.toSet().size)
    assertEquals(4, glows.map { "mesh://i2glow${it.name}" }.toSet().size)
    val center = Vec3(0.3f, 1.35f, -0.4f)
    val axes = glows.map { AmbientBackdrop.orbitAxis(it) }
    for (i in axes.indices) {
      for (j in i + 1 until axes.size) {
        val dot = axes[i].x * axes[j].x + axes[i].y * axes[j].y + axes[i].z * axes[j].z
        assertTrue("orbit axes $i and $j must differ (dot=$dot)", abs(dot) < 0.995f)
      }
    }

    // Falloff: 1 at the center, monotonic, exactly 0 with zero slope at the rim (no edge).
    assertEquals(1f, AmbientBackdrop.falloff(0f), 0f)
    assertEquals(0f, AmbientBackdrop.falloff(1f), 0f)
    assertEquals(0f, AmbientBackdrop.falloff(1.5f), 0f)
    var last = 1f
    for (i in 1..100) {
      val f = AmbientBackdrop.falloff(i / 100f)
      assertTrue("falloff must not increase at r=${i / 100f}", f <= last)
      last = f
    }
    assertTrue("rim slope must vanish", AmbientBackdrop.falloff(0.99f) - AmbientBackdrop.falloff(1f) < 1e-4f)
    assertTrue("half-strength core must be broad", AmbientBackdrop.falloff(0.4f) > 0.5f)

    // Billboard: a centered square, double-wound, no hit geometry is created for it.
    val quad = AmbientBackdrop.billboard(7f)
    assertEquals(4, quad.vertexCount)
    assertEquals(12, quad.indices.size)
    assertEquals(3.5f, quad.positions.filterIndexed { i, _ -> i % 3 == 0 }.max(), 0f)
    assertEquals(0f, quad.positions.filterIndexed { i, _ -> i % 3 == 2 }.map { abs(it) }.max(), 0f)

    val size = AmbientBackdrop.GLOW_TEXTURE_PX
    for (glow in glows) {
      // Broad: 30-50 degrees across; faint: center adds at most 20% of the brand color.
      val deg = AmbientBackdrop.angularDiameterDeg(glow)
      assertTrue("${glow.name} glow is $deg deg across", deg in 30f..50f)
      assertTrue("${glow.name} peak ${glow.peak} must stay low-contrast", glow.peak in 0.08f..0.20f)
      // Texture: opaque additive texels, black rim and corners (no visible quad edge or
      // point), brightest at the center, bounded by the peak, smooth to the eye.
      val texels = Array(size) { y -> IntArray(size) { x -> AmbientBackdrop.glowTexel(glow, x, y, size) } }
      val green = { t: Int -> (t shr 8) and 0xFF }
      val maxChannel = { t: Int -> maxOf((t shr 16) and 0xFF, (t shr 8) and 0xFF, t and 0xFF) }
      for (row in texels) for (t in row) assertEquals("opaque texel", 0xFF, (t ushr 24) and 0xFF)
      for (i in 0 until size) {
        for (t in intArrayOf(texels[0][i], texels[size - 1][i], texels[i][0], texels[i][size - 1])) {
          assertEquals("${glow.name} rim texel must be black", 0, t and 0xFFFFFF)
        }
      }
      val peakCode = maxOf(
        (glow.colorSrgb shr 16) and 0xFF,
        (glow.colorSrgb shr 8) and 0xFF,
        glow.colorSrgb and 0xFF,
      ) * glow.peak
      val all = texels.flatMap { it.toList() }
      assertTrue("${glow.name} texel exceeds its peak", all.all { maxChannel(it) <= peakCode + 1f })
      val centerTexel = texels[size / 2][size / 2]
      assertTrue("${glow.name} center is brightest", maxChannel(centerTexel) >= all.maxOf { maxChannel(it) } - 1)
      // No hard steps: neighbouring texels along a row differ by at most 2 code values.
      for (row in texels) for (x in 1 until size) {
        assertTrue("${glow.name} gradient step too sharp", abs(green(row[x]) - green(row[x - 1])) <= 2)
      }

      // Slow and distant: <= 2.5 deg/s, 8+ m away at all times, on its own plane, and the
      // billboard faces the viewer while never rising near the zenith (stable orientation).
      assertTrue(AmbientBackdrop.degreesPerSecond(glow) <= 2.5f)
      assertTrue(glow.orbitRadiusM >= 8f)
      assertTrue("${glow.name} glow must never reach the viewer", glow.orbitRadiusM - glow.diameterM / 2f > 4f)
      val axis = AmbientBackdrop.orbitAxis(glow)
      var t = 0f
      while (t <= abs(glow.periodS)) {
        val p = AmbientBackdrop.position(glow, center, t)
        val dx = p.x - center.x
        val dy = p.y - center.y
        val dz = p.z - center.z
        assertEquals(glow.orbitRadiusM, kotlin.math.sqrt(dx * dx + dy * dy + dz * dz), 1e-3f)
        assertEquals("${glow.name} must stay in its orbit plane", 0f, dx * axis.x + dy * axis.y + dz * axis.z, 2e-3f)
        val facing = AmbientBackdrop.facing(p, center)
        assertEquals(1f, kotlin.math.sqrt(facing.x * facing.x + facing.y * facing.y + facing.z * facing.z), 1e-4f)
        assertEquals(-dx / glow.orbitRadiusM, facing.x, 1e-3f)
        assertTrue("${glow.name} must stay well below the zenith", abs(facing.y) < 0.85f)
        // At 90 Hz the glow moves well under 2 cm per frame.
        val step = AmbientBackdrop.position(glow, center, t + 1f / 90f)
        val moved = kotlin.math.sqrt(
          (step.x - p.x) * (step.x - p.x) + (step.y - p.y) * (step.y - p.y) + (step.z - p.z) * (step.z - p.z),
        )
        assertTrue("${glow.name} per-frame step $moved too fast", moved < 0.02f)
        t += 5f
      }
      // Periodic: returns to its start after one orbit.
      assertVec(AmbientBackdrop.position(glow, center, 0f), AmbientBackdrop.position(glow, center, abs(glow.periodS)))
    }
    // Different speeds and both directions.
    assertEquals(4, glows.map { abs(it.periodS) }.toSet().size)
    assertTrue(glows.any { it.periodS > 0f } && glows.any { it.periodS < 0f })

    // Reduced motion (Calm) holds the glows still; normal motion advances (with a clamped dt).
    assertEquals(12f, AmbientBackdrop.advance(12f, 0.016f, reducedMotion = true), 0f)
    assertEquals(12.016f, AmbientBackdrop.advance(12f, 0.016f, reducedMotion = false), 1e-5f)
    assertEquals(12.1f, AmbientBackdrop.advance(12f, 3f, reducedMotion = false), 1e-5f)
    assertEquals(12f, AmbientBackdrop.advance(12f, -1f, reducedMotion = false), 0f)
  }
}
