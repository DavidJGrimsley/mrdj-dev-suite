package com.mrdj.i2companion

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import java.util.Locale

internal object SpatialHostConfig {
  const val ASSET_HOST = "appassets.androidplatform.net"
  const val ASSET_ORIGIN = "https://$ASSET_HOST"
  const val PANEL_PATH_PREFIX = "/assets/spatial-panel/"
  const val PANEL_URL = "$ASSET_ORIGIN${PANEL_PATH_PREFIX}index.html"
  const val PANEL_DEBUG_URL = "$PANEL_URL?debugMode=1"
  const val WORKSPACE_DISTANCE_M = 0.75f
  const val DEFAULT_EYE_HEIGHT_M = 1.35f
  const val PANEL_BELOW_EYE_M = 0.04f
  const val MIN_TRACKED_EYE_HEIGHT_M = 0.25f
  const val OUT_OF_VIEW_DISTANCE_M = 1.5f
  const val OUT_OF_VIEW_COS = 0.5f
  const val MIN_FACING_DISTANCE_M = 0.05f
  const val PANEL_WIDTH_M = 0.70f
  const val PANEL_HEIGHT_M = 0.52f
  const val PANEL_DP_PER_M = 760f
  const val PANEL_RESOLUTION_SCALE = 1.25f
  const val YAW_START_THRESHOLD_RAD = 0.17453292f
  const val YAW_SETTLE_THRESHOLD_RAD = 0.01745329f
  const val YAW_MAX_RADIANS_PER_SECOND = 2.0943952f
  const val PANEL_MESSAGE_MAX_CHARS = 4096
  const val CHAT_TEXT_MAX_CHARS = 500
  const val SNAPSHOT_MAX_CHARS = 65536
  const val CHAT_MESSAGE_MAX_COUNT = 50

  // Meet Infie: infie-mist.glb bind-pose bounds X [-2.196, 2.232], Y [-1.717, 2.203],
  // Z [-0.804, 0.769]. Eyes sit on her +Z side.
  const val INFIE_MODEL_URI = "infie/infie-forms.glb"
  /** Large and front and center: about 22 x 20 cm at the 0.75 m workspace distance. */
  const val INFIE_SCALE = 0.05f
  /** Her widest half-extent in model units, for keeping the panel clear of her. */
  const val INFIE_HALF_WIDTH_UNITS = 2.232f
  const val INFIE_BOB_AMPLITUDE_M = 0.006f
  const val INFIE_BOB_PERIOD_S = 6f

  /**
   * After the entrance everything sits on the same 0.75 m arc around the viewer, so
   * text stays at the tuned reading distance. Angles are from straight ahead,
   * positive toward the viewer's right.
   */
  const val INFIE_LAND_YAW_RAD = -0.2617994f // 15 degrees left of center
  /** Unified floating surface slot for Meet Infie, right of Infie. */
  const val EXPERIENCE_YAW_RAD = 0.3141593f // 18 degrees right
  const val MESSAGES_YAW_RAD = EXPERIENCE_YAW_RAD
  const val HOME_PANEL_YAW_RAD = EXPERIENCE_YAW_RAD
  /**
   * Home Depth spatial slots: preserving the shared viewerRight convention, +26 deg places
   * chat at world -X (viewer-left when facing +Z) and -27 deg places projects at world +X
   * (viewer-right when facing +Z), with 3D Infie high near center.
   */
  const val HOME_MESSAGES_YAW_RAD = 0.4537856f // +26 degrees (viewer-left)
  const val HOME_PROJECTS_YAW_RAD = -0.4712389f // -27 degrees (viewer-right)
  const val HOME_INFIE_YAW_RAD = 0f // centered horizontally
  /** Raises Infie above the 0.46 m side panels (bottom clears panel tops at +0.23 m). */
  const val HOME_INFIE_LIFT_M = 0.32f
  /** Unified floating conversation surface. */
  const val MESSAGES_WIDTH_M = 0.58f
  const val MESSAGES_HEIGHT_M = 0.46f
  /** Home right-side Active Projects + New Project panel (576 x 414 CSS px at 900 dp/m). */
  const val PROJECTS_WIDTH_M = 0.64f
  const val PROJECTS_HEIGHT_M = 0.46f
  const val PROJECTS_DP_PER_M = 900f
  /** Single approaching Project depth landing card (486 x 319 CSS px at 760 dp/m). */
  const val PROJECT_CARD_WIDTH_M = 0.64f
  const val PROJECT_CARD_HEIGHT_M = 0.42f
  /**
   * Independent centered, low-FOV, tap-friendly control bar, pitched 24 deg upward toward the
   * viewer at comfortable direct hand-poke reach (0.50 m). Its input surface is the same flat
   * `QuadShapeOptions` panel path as the messages and sign-in panels (device-proven for both the
   * controller ray and direct hand poke); only its drawn mesh is gently bent (see
   * [ControlsBentSurface]). At 1280 dp/m, 0.80 x 0.148 m provides 1024 x 189 CSS px for the
   * desktop Header actions, inline upper tray, and >= 42 mm tall hand-poke targets. Widening from
   * 0.72 m moved the far corners toward the Messages arc, so [CONTROLS_DISTANCE_M] came in 2 cm
   * (0.50 -> 0.48 m) to keep every bar point >= 10 cm in front of it, and [CONTROLS_BELOW_EYE_M]
   * dropped 5 mm (0.34 -> 0.345 m) to keep the far corners >= 3 deg below it in the eye line.
   */
  const val CONTROLS_WIDTH_M = 0.80f
  const val CONTROLS_HEIGHT_M = 0.148f
  const val CONTROLS_DP_PER_M = 1280f
  const val CONTROLS_RESOLUTION_SCALE = 1.5f
  const val CONTROLS_DISTANCE_M = 0.48f
  const val CONTROLS_BELOW_EYE_M = 0.345f
  const val CONTROLS_PITCH_RAD = 0.41887903f // 24 degrees tilted upward toward viewer
  /**
   * Radius of the production bar's bent visual mesh. Over the 0.80 m chord the arc rises
   * 20 mm at its ends; the flat input plane sits at mid-depth, so the drawn surface is never
   * more than [ControlsBentSurface.maxDepthDeviation] (10 mm) in front of or behind it.
   */
  const val CONTROLS_CURVE_RADIUS_M = 4.0f
  /** Vertical strips in the bent mesh; 48 keeps the chord error below 0.03 mm. */
  const val CONTROLS_CURVE_COLUMNS = 48
  /** Debug-only standard SDK cylinder calibration parameters (flat input remains default). */
  const val CONTROLS_DEBUG_CURVE_RADIUS_M = 2.0f
  const val CONTROLS_FLAT_REF_OFFSET_M = 0.18f
  /** Smooth glide when transitioning from Meet Infie slots into Home Depth layout. */
  const val HOME_SETTLE_GLIDE_S = 0.60f
  /** Home <-> Project depth transition timings and spatial motion bounds. */
  const val DEPTH_TRANSITION_MOTION_S = 0.90f
  const val DEPTH_TRANSITION_EXIT_END_S = 0.45f
  const val DEPTH_TRANSITION_ENTER_START_S = 0.15f
  const val DEPTH_TRANSITION_CALM_S = 0.36f
  const val DEPTH_PASS_BEHIND_M = 1.65f
  const val DEPTH_PASS_SPREAD_M = 0.48f
  const val DEPTH_PASS_LIFT_M = 0.26f
  const val DEPTH_CARD_START_M = 2.80f
  /**
   * Render order offset within Meta Spatial SDK 0.15.0's documented -3..+3 range so
   * translucent mesh panels and glass rims always draw before ISDK cursors and lasers (0).
   */
  const val PANEL_MESH_RENDER_ORDER = -1
  /** Minimum scale factor when falling back to scale-in entrance (when shader fade uniforms are unavailable). */
  const val INFIE_FALLBACK_MIN_SCALE_FACTOR = 0.25f
  /**
   * How the messages panel blends, as told to its page (`blend=` in the URL). The
   * activity maps it to the SDK alpha mode: "premultiplied" to AlphaMode.PREMULTIPLIED,
   * which carries the page's partial alpha, so the messages can fade in after Infie
   * lands. Under "masked" (AlphaMode.MASKED, a binary alpha test) a fade would only
   * pop, so the page shows them at once instead.
   */
  const val MESSAGES_BLEND = "premultiplied"

  // Entrance after sign-in, in seconds of active (unpaused) time.
  /** Infie fades in over this long at the far start of her spiral (a tiny distant glint). */
  const val INFIE_FADE_S = 1.5f

  // Tutorial entrance: one continuous corkscrew spiral (see [InfieEntrance]). The path's
  // shape and its speed are designed separately; flight + settle stays below 15 active seconds.
  const val TUTORIAL_ENTRANCE_MAX_S = 15f
  /** Where she appears: this far straight ahead of the viewer (as a tiny distant glint). */
  const val SPIRAL_START_DISTANCE_M = 11.5f
  /** Distance falls as `(1 - s)^K` along the path, so most of the way in is covered early. */
  const val SPIRAL_DISTANCE_EXPONENT = 3.0f
  /** Path fraction at which she starts turning around the viewer (about 3 m away). */
  const val SPIRAL_TURN_START = 0.42f
  /** Corkscrew loop size far away (sideways); it fades out by [SPIRAL_CORKSCREW_END]. */
  const val SPIRAL_CORKSCREW_RADIUS_M = 2.0f
  /** Vertical size of a corkscrew loop relative to its sideways size. */
  const val SPIRAL_CORKSCREW_VERTICAL = 0.56f
  /** Corkscrew loops made on the way in; their spin slows to a stop as they fade. */
  const val SPIRAL_CORKSCREW_LOOPS = 1.5f
  const val SPIRAL_CORKSCREW_END = 0.6f
  /** Extra height far away (her loops ride above eye level), settling by [SPIRAL_LIFT_END]. */
  const val SPIRAL_START_LIFT_M = 0.5f
  const val SPIRAL_LIFT_END = 0.6f
  /**
   * Speed along the path: [SPIRAL_FAR_SPEED_MPS] beyond [SPIRAL_FAR_DISTANCE_M], easing to
   * [SPIRAL_NEAR_SPEED_MPS] within [SPIRAL_NEAR_DISTANCE_M]; she is already moving at
   * [SPIRAL_START_SPEED_FRACTION] of it when she appears, and glides to rest on landing.
   */
  const val SPIRAL_FAR_SPEED_MPS = 2.15f
  const val SPIRAL_NEAR_SPEED_MPS = 1.05f
  const val SPIRAL_FAR_DISTANCE_M = 5.0f
  const val SPIRAL_NEAR_DISTANCE_M = 1.8f
  const val SPIRAL_START_SPEED_FRACTION = 0.55f
  const val SPIRAL_START_EASE = 0.04f
  const val SPIRAL_LANDING_EASE = 0.035f
  /** Infie starts this small and grows to full size by [ENTRANCE_GROW_END] of the flight. */
  const val ENTRANCE_START_SCALE_FACTOR = 0.3f
  const val ENTRANCE_GROW_END = 0.5f

  /** Replay glide from her landing spot to straight ahead, then front swirl into orbit. */
  const val REPLAY_GLIDE_S = 0.6f
  const val REPLAY_SWIRL_S = 1.4f
  const val SWIRL_LIFT_M = 0.07f
  /**
   * Replay only: a full 360-degree turn around the viewer and on to her landing spot left
   * of center (-375 degrees total), joined C¹ continuously from the replay's front swirl.
   */
  const val ORBIT_S = 5.8f
  const val ORBIT_ENTRY_SLOPE = 0.5f
  const val ORBIT_RADIUS_M = 0.92f
  const val ORBIT_LIFT_M = 0.05f
  /** Never closer than this to the viewer's head, horizontally. */
  const val MIN_HEAD_CLEARANCE_M = 0.5f
  /** How far the orbit's center may follow a viewer who steps away. */
  const val ORBIT_CENTER_FOLLOW_MAX_M = 0.6f
  /** A brief settle after landing before the first message appears. */
  const val LAND_SETTLE_S = 0.2f
  /** Reduced motion: no fade or flight; this beat before the first message is kept. */
  const val REDUCED_ENTRANCE_S = 1.0f
  /**
   * After a tutorial entrance lands, how long Infie waits for the lesson's messages page
   * to connect. Past this the lesson layout shows anyway, so a page that failed to load
   * shows its error instead of an empty scene.
   */
  const val LESSON_SURFACE_WAIT_MAX_S = 5f
  /** Ignores a second A press closer than this to the last one. */
  const val CONTINUE_DEBOUNCE_S = 0.3f

  const val PREFS_NAME = "i2_spatial_host"
  const val PREFS_SCHEMA = 1
  const val PREF_SCHEMA = "schema"
  const val PREF_MEET_INFIE_STATUS = "meet_infie_status"
  const val PREF_MEET_INFIE_LEVEL = "meet_infie_level"
  const val PREF_REDUCED_MOTION = "reduced_motion"
}

internal sealed class PanelCommand {
  data object Ready : PanelCommand()
  /** The demo account is checked here; the panel never decides sign-in itself. */
  data class SignIn(val email: String, val password: String) : PanelCommand() {
    override fun toString(): String = "SignIn(redacted)"
  }
  data class Submit(val text: String) : PanelCommand()
  data object Recenter : PanelCommand()
  data object OnboardingNext : PanelCommand()
  data object OnboardingContinue : PanelCommand()
  data class OnboardingRevealed(val messageId: Int) : PanelCommand()
  data object OnboardingBack : PanelCommand()
  data object OnboardingTarget : PanelCommand()
  data object OnboardingComplete : PanelCommand()
  data object OnboardingSkip : PanelCommand()
  data object OnboardingReplay : PanelCommand()
  data class ReducedMotion(val preference: MotionPreference) : PanelCommand()
  data class OpenProject(val projectId: String) : PanelCommand()
  data object ReturnHome : PanelCommand()
}

/** Stable allowlisted project IDs mirrored by apps/i2-ide-prototype/src/spatial/contracts.ts. */
internal object HomeProjects {
  val IDS = setOf("pet", "nothotdog")
  val ORDERED_IDS = listOf("pet", "nothotdog")

  fun isValid(id: String?): Boolean = id != null && id in IDS
}

internal object SpatialOriginPolicy {
  fun isTrustedOrigin(
    scheme: String?,
    host: String?,
    port: Int,
    userInfo: String?,
    path: String?,
  ): Boolean {
    if (scheme != "https" || host != SpatialHostConfig.ASSET_HOST) return false
    if (port != -1 && port != 443) return false
    if (!userInfo.isNullOrEmpty()) return false
    return path.isNullOrEmpty() || path == "/"
  }

  fun isPanelAssetUrl(
    scheme: String?,
    host: String?,
    port: Int,
    userInfo: String?,
    path: String?,
  ): Boolean {
    if (scheme != "https" || host != SpatialHostConfig.ASSET_HOST) return false
    if (port != -1 && port != 443) return false
    if (!userInfo.isNullOrEmpty()) return false
    if (path.isNullOrEmpty() || !path.startsWith(SpatialHostConfig.PANEL_PATH_PREFIX)) return false
    return !hasPathTraversal(path)
  }

  fun isPanelDocumentUrl(
    scheme: String?,
    host: String?,
    port: Int,
    userInfo: String?,
    path: String?,
  ): Boolean {
    if (!isPanelAssetUrl(scheme, host, port, userInfo, path)) return false
    return path == "${SpatialHostConfig.PANEL_PATH_PREFIX}index.html"
  }

  fun relativePanelAssetPath(relativePath: String): String? {
    if (relativePath.isEmpty() || relativePath.startsWith("/")) return null
    if (hasPathTraversal(relativePath)) return null
    return "spatial-panel/$relativePath"
  }

  private fun hasPathTraversal(path: String): Boolean {
    val normalized = path.replace('\\', '/')
    return normalized.split('/').any { it == ".." }
  }
}

internal object PanelProtocol {
  /** Host to panel: the controller's A button, for the messages surface to act on like Continue. */
  val CONTINUE_INPUT: String = JSONObject().put("version", 1).put("type", "input.continue").toString()
  /** Host to panel: a direct tap/poke on the separate controls surface's Continue button. */
  val CONTINUE_TAP_INPUT: String = JSONObject()
    .put("version", 1)
    .put("type", "input.continue")
    .put("source", "tap")
    .toString()

  /** Host to controls surface: latest assistant message ID whose typewriter reveal has completed. */
  fun revealStateJson(messageId: Int): String = JSONObject()
    .put("version", 1)
    .put("type", "state.reveal")
    .put("messageId", messageId)
    .toString()

  private val BARE_COMMANDS = mapOf(
    "panel.ready" to PanelCommand.Ready,
    "layout.recenter" to PanelCommand.Recenter,
    "onboarding.next" to PanelCommand.OnboardingNext,
    "onboarding.continue" to PanelCommand.OnboardingContinue,
    "onboarding.back" to PanelCommand.OnboardingBack,
    "onboarding.target" to PanelCommand.OnboardingTarget,
    "onboarding.complete" to PanelCommand.OnboardingComplete,
    "onboarding.skip" to PanelCommand.OnboardingSkip,
    "onboarding.replay" to PanelCommand.OnboardingReplay,
    "depth.home" to PanelCommand.ReturnHome,
  )

  fun parseCommand(raw: String): PanelCommand? {
    if (raw.isEmpty() || raw.length > SpatialHostConfig.PANEL_MESSAGE_MAX_CHARS) return null
    val json = try {
      JSONObject(raw)
    } catch (_: Throwable) {
      return null
    }
    val version = json.opt("version")
    if (version != 1 && version != 1L) return null
    val keys = HashSet<String>()
    val iterator = json.keys()
    while (iterator.hasNext()) keys.add(iterator.next())
    val type = json.opt("type")
    val bare = BARE_COMMANDS[type]
    if (bare != null) {
      return if (keys == setOf("version", "type")) bare else null
    }
    when (type) {
      "prefs.reducedMotion" -> {
        if (keys != setOf("version", "type", "value")) return null
        val value = json.opt("value")
        val preference = when (value) {
          "reduce" -> MotionPreference.REDUCE
          "motion" -> MotionPreference.MOTION
          else -> return null
        }
        return PanelCommand.ReducedMotion(preference)
      }
      "auth.signIn" -> {
        if (keys != setOf("version", "type", "email", "password")) return null
        val email = json.opt("email")
        val password = json.opt("password")
        if (email !is String || email.length > DemoAccount.EMAIL_MAX_CHARS) return null
        if (password !is String || password.length > DemoAccount.PASSWORD_MAX_CHARS) return null
        return PanelCommand.SignIn(email, password)
      }
      "onboarding.revealed" -> {
        if (keys != setOf("version", "type", "messageId")) return null
        val id = json.opt("messageId")
        val parsed = when (id) {
          is Int -> id
          is Long -> if (id in 1L..Int.MAX_VALUE.toLong()) id.toInt() else return null
          else -> return null
        }
        if (parsed <= 0) return null
        return PanelCommand.OnboardingRevealed(parsed)
      }
      "depth.openProject" -> {
        if (keys != setOf("version", "type", "projectId")) return null
        val projectId = json.opt("projectId")
        if (projectId !is String || !HomeProjects.isValid(projectId)) return null
        return PanelCommand.OpenProject(projectId)
      }
      "chat.submit" -> {
        if (keys != setOf("version", "type", "text")) return null
        val text = json.opt("text")
        if (text !is String || text.length > SpatialHostConfig.CHAT_TEXT_MAX_CHARS || text.isBlank()) return null
        return PanelCommand.Submit(text)
      }
    }
    return null
  }
}

/**
 * The desktop prototype's local demo account (`dev@i2.app` / `password`, see
 * App.tsx AuthScreen and the companion's seeded-workspace.ts). It is not a real
 * credential and nothing here talks to an account server: sign-in is checked on
 * the headset and lasts until the activity is destroyed.
 */
internal object DemoAccount {
  const val EMAIL = "dev@i2.app"
  const val PASSWORD = "password"
  const val EMAIL_MAX_CHARS = 254
  const val PASSWORD_MAX_CHARS = 128

  fun matches(email: String, password: String): Boolean =
    email.trim().lowercase(Locale.ROOT) == EMAIL && password == PASSWORD
}

internal enum class SessionStage(val wire: String) {
  /** The panel shows sign-in, front and center. Infie is hidden. */
  SIGN_IN("sign-in"),
  /** Infie arrives and every panel is hidden: the tutorial's flight before the lesson (see [EntranceKind]). */
  ENTRANCE("entrance"),
  /** Infie has landed; the lesson's messages (or, at the end, the full panel) show. */
  READY("ready"),
}

internal enum class DepthMode(val wire: String) {
  HOME("home"),
  PROJECT("project"),
}

/** What is on screen. The activity applies it to the entities on the system thread. */
internal enum class HostLayout {
  /** The main panel shows sign-in; Infie is hidden. */
  SIGN_IN,
  /** Every panel is hidden while Infie arrives. */
  ENTRANCE,
  /** The lesson's floating messages beside Infie, with the centered control bar below. */
  LESSON,
  /** Home Depth: chat left, projects right, 3D Infie high near center, controls below. */
  HOME,
  /** Single Project depth landing card reading "Project depth for <project>". */
  PROJECT;

  val showsMessages: Boolean get() = this == LESSON || this == HOME
  val showsProjects: Boolean get() = this == HOME
  val showsControls: Boolean get() = this == LESSON || this == HOME || this == PROJECT
  val showsProjectCard: Boolean get() = this == PROJECT

  companion object {
    fun of(
      stage: SessionStage,
      lessonMode: Boolean,
      depth: DepthMode = DepthMode.HOME,
    ): HostLayout = when (stage) {
      SessionStage.SIGN_IN -> SIGN_IN
      SessionStage.ENTRANCE -> ENTRANCE
      SessionStage.READY -> when {
        lessonMode -> LESSON
        depth == DepthMode.PROJECT -> PROJECT
        else -> HOME
      }
    }
  }
}

/** Per-frame computed visibility, poses, and Infie opacity for an active Home <-> Project transition. */
internal data class DepthTransitionFrame(
  val homeVisible: Boolean,
  val projectVisible: Boolean,
  val messagesPlacement: PanelPlacement,
  val projectsPlacement: PanelPlacement,
  val controlsPlacement: TiltedPanelPlacement,
  val projectPlacement: PanelPlacement,
  val infieStand: InfieStand,
  val infieOpacity: Float,
)

/**
 * Host-authoritative Home <-> Project depth navigation and transition timeline.
 *
 * - Carries the exact allowlisted project ID ("pet" or "nothotdog").
 * - Rejects duplicate inputs while a transition is active or when already on the target project.
 * - Advances on active (unpaused) dt so pause/resume freezes smoothly without jumps.
 * - Computes every moving pose purely from [StageLayout] + [anchor], so recentering mid-transition
 *   keeps all departing and approaching elements aligned to the viewer's new heading while headset
 *   tracking remains the sole owner of the camera.
 */
internal class DepthNavigator {
  var depth: DepthMode = DepthMode.HOME
    @Synchronized get
    private set
  var projectId: String? = null
    @Synchronized get
    private set
  var active: Boolean = false
    @Synchronized get
    private set
  var from: DepthMode = DepthMode.HOME
    @Synchronized get
    private set
  var to: DepthMode = DepthMode.HOME
    @Synchronized get
    private set
  var calm: Boolean = false
    @Synchronized get
    private set
  var elapsedSeconds: Float = 0f
    @Synchronized get
    private set

  @Synchronized
  fun openProject(id: String, reducedMotion: Boolean): Boolean {
    if (!HomeProjects.isValid(id)) return false
    if (active || depth != DepthMode.HOME) return false
    from = depth
    to = DepthMode.PROJECT
    depth = DepthMode.PROJECT
    projectId = id
    active = true
    calm = reducedMotion
    elapsedSeconds = 0f
    return true
  }

  @Synchronized
  fun returnHome(reducedMotion: Boolean): Boolean {
    if (active || depth == DepthMode.HOME) return false
    from = depth
    to = DepthMode.HOME
    depth = DepthMode.HOME
    active = true
    calm = reducedMotion
    elapsedSeconds = 0f
    return true
  }

  @Synchronized
  fun resetToHome() {
    depth = DepthMode.HOME
    projectId = null
    active = false
    from = DepthMode.HOME
    to = DepthMode.HOME
    calm = false
    elapsedSeconds = 0f
  }

  /** Switching into Calm mid-transition stops 3D fly-past and completes as a simple fade. */
  @Synchronized
  fun syncReducedMotion(reducedMotion: Boolean): Boolean {
    if (!active || !reducedMotion || calm) return false
    val progress = (elapsedSeconds / durationFor(calm = false)).coerceIn(0f, 1f)
    calm = true
    elapsedSeconds = progress * durationFor(calm = true)
    return true
  }

  @Synchronized
  fun tick(dtSeconds: Float): Boolean {
    if (!active) return false
    elapsedSeconds += dtSeconds.coerceIn(0f, 0.1f)
    if (elapsedSeconds < durationFor(calm)) return false
    active = false
    from = depth
    to = depth
    elapsedSeconds = 0f
    return true
  }

  @Synchronized
  fun contextJson(): JSONObject = contextJson(depth, projectId)

  @Synchronized
  fun transitionJson(): JSONObject = transitionJson(active, from, to, calm)

  @Synchronized
  fun frame(anchor: PanelPlacement, liveViewer: Vec3?): DepthTransitionFrame? {
    if (!active) return null
    val total = durationFor(calm)
    val ahead = HorizontalDir(-anchor.forwardToViewer.x, -anchor.forwardToViewer.z)
    val right = StageLayout.viewerRight(anchor.forwardToViewer)
    val nominal = StageLayout.nominalViewer(anchor)
    val homeMsg = StageLayout.homeMessages(anchor)
    val homePrj = StageLayout.homeProjects(anchor)
    val homeCtrl = StageLayout.controls(anchor)
    val homeInfie = StageLayout.homeInfie(anchor)
    val targetCard = StageLayout.projectCard(anchor)

    if (calm) {
      val half = total * 0.5f
      val leavingHome = from == DepthMode.HOME && to == DepthMode.PROJECT
      val homeVisible = if (leavingHome) elapsedSeconds < half else elapsedSeconds >= half
      val projectVisible = if (leavingHome) elapsedSeconds >= half else elapsedSeconds < half
      val infieOpacity = if (leavingHome) {
        (1f - (elapsedSeconds / half).coerceIn(0f, 1f))
      } else {
        ((elapsedSeconds - half) / half).coerceIn(0f, 1f)
      }
      val stand = InfiePlacementCalculator.stand(homeInfie.position, homeInfie.forwardToViewer, 0f, liveViewer)
      return DepthTransitionFrame(
        homeVisible = homeVisible,
        projectVisible = projectVisible,
        messagesPlacement = homeMsg,
        projectsPlacement = homePrj,
        controlsPlacement = homeCtrl,
        projectPlacement = targetCard,
        infieStand = stand,
        infieOpacity = infieOpacity,
      )
    }

    val exitEnd = SpatialHostConfig.DEPTH_TRANSITION_EXIT_END_S
    val enterStart = SpatialHostConfig.DEPTH_TRANSITION_ENTER_START_S
    val leavingHome = from == DepthMode.HOME && to == DepthMode.PROJECT
    val exitU = InfieEntrance.smoother((elapsedSeconds / exitEnd).coerceIn(0f, 1f))
    val enterU = InfieEntrance.smoother(((elapsedSeconds - enterStart) / (total - enterStart)).coerceIn(0f, 1f))

    if (leavingHome) {
      // Home elements pass backward and slightly upward behind the viewer with outward spread
      // along each slot's side (+right for chat, -right for projects) so nothing crosses the face
      // or crowds the stationary control bar.
      val back = SpatialHostConfig.DEPTH_PASS_BEHIND_M * exitU
      val arc = 1f - (1f - exitU) * (1f - exitU) * (1f - exitU)
      val spread = SpatialHostConfig.DEPTH_PASS_SPREAD_M * arc
      val lift = SpatialHostConfig.DEPTH_PASS_LIFT_M * arc
      val msgPos = Vec3(
        homeMsg.position.x - ahead.x * back + right.x * spread,
        homeMsg.position.y + lift,
        homeMsg.position.z - ahead.z * back + right.z * spread,
      )
      val prjPos = Vec3(
        homePrj.position.x - ahead.x * back - right.x * spread,
        homePrj.position.y + lift,
        homePrj.position.z - ahead.z * back - right.z * spread,
      )
      val infiePos = Vec3(
        homeInfie.position.x - ahead.x * back,
        homeInfie.position.y + 0.18f * exitU,
        homeInfie.position.z - ahead.z * back,
      )
      val cardDistance = SpatialHostConfig.DEPTH_CARD_START_M +
        (SpatialHostConfig.WORKSPACE_DISTANCE_M - SpatialHostConfig.DEPTH_CARD_START_M) * enterU
      val cardPos = Vec3(
        nominal.x + ahead.x * cardDistance,
        targetCard.position.y,
        nominal.z + ahead.z * cardDistance,
      )
      return DepthTransitionFrame(
        homeVisible = elapsedSeconds < exitEnd,
        projectVisible = elapsedSeconds >= enterStart,
        messagesPlacement = homeMsg.copy(position = msgPos),
        projectsPlacement = homePrj.copy(position = prjPos),
        controlsPlacement = homeCtrl,
        projectPlacement = targetCard.copy(position = cardPos),
        infieStand = InfiePlacementCalculator.stand(infiePos, homeInfie.forwardToViewer, 0f, liveViewer),
        infieOpacity = (1f - exitU).coerceIn(0f, 1f),
      )
    }

    // Returning Project -> Home: project card recedes ahead while Home glides back into place
    // around the stationary control bar.
    val recedeDist = SpatialHostConfig.WORKSPACE_DISTANCE_M +
      (SpatialHostConfig.DEPTH_CARD_START_M - SpatialHostConfig.WORKSPACE_DISTANCE_M) * exitU
    val cardPos = Vec3(
      nominal.x + ahead.x * recedeDist,
      targetCard.position.y,
      nominal.z + ahead.z * recedeDist,
    )
    val returnU = (1f - enterU) * 0.65f
    val returnArc = 1f - (1f - returnU) * (1f - returnU) * (1f - returnU)
    val returnBack = SpatialHostConfig.DEPTH_PASS_BEHIND_M * returnU
    val returnSpread = SpatialHostConfig.DEPTH_PASS_SPREAD_M * returnArc
    val returnLift = SpatialHostConfig.DEPTH_PASS_LIFT_M * returnArc
    val msgPos = Vec3(
      homeMsg.position.x - ahead.x * returnBack + right.x * returnSpread,
      homeMsg.position.y + returnLift,
      homeMsg.position.z - ahead.z * returnBack + right.z * returnSpread,
    )
    val prjPos = Vec3(
      homePrj.position.x - ahead.x * returnBack - right.x * returnSpread,
      homePrj.position.y + returnLift,
      homePrj.position.z - ahead.z * returnBack - right.z * returnSpread,
    )
    val infiePos = Vec3(
      homeInfie.position.x - ahead.x * returnBack,
      homeInfie.position.y + 0.12f * (1f - enterU),
      homeInfie.position.z - ahead.z * returnBack,
    )
    return DepthTransitionFrame(
      homeVisible = elapsedSeconds >= enterStart,
      projectVisible = elapsedSeconds < exitEnd,
      messagesPlacement = homeMsg.copy(position = msgPos),
      projectsPlacement = homePrj.copy(position = prjPos),
      controlsPlacement = homeCtrl,
      projectPlacement = targetCard.copy(position = cardPos),
      infieStand = InfiePlacementCalculator.stand(infiePos, homeInfie.forwardToViewer, 0f, liveViewer),
      infieOpacity = enterU.coerceIn(0f, 1f),
    )
  }

  companion object {
    fun durationFor(calm: Boolean): Float =
      if (calm) SpatialHostConfig.DEPTH_TRANSITION_CALM_S else SpatialHostConfig.DEPTH_TRANSITION_MOTION_S

    fun contextJson(depth: DepthMode, projectId: String?): JSONObject = when (depth) {
      DepthMode.PROJECT -> JSONObject()
        .put("depth", DepthMode.PROJECT.wire)
        .put("projectId", projectId ?: HomeProjects.ORDERED_IDS.first())
      DepthMode.HOME -> JSONObject().put("depth", DepthMode.HOME.wire)
    }

    fun transitionJson(active: Boolean, from: DepthMode, to: DepthMode, calm: Boolean): JSONObject = JSONObject()
      .put("active", active)
      .put("from", from.wire)
      .put("to", to.wire)
      .put("calm", calm)

    val LARGEST_CONTEXT: JSONObject = contextJson(
      DepthMode.PROJECT,
      HomeProjects.ORDERED_IDS.maxBy { it.length },
    )

    val LARGEST_TRANSITION: JSONObject = transitionJson(
      active = false,
      from = DepthMode.PROJECT,
      to = DepthMode.PROJECT,
      calm = false,
    )
  }
}

/**
 * Which entrance plays. Both are the start of Meet Infie, and the lesson always follows.
 * There is no entrance that leads to Home: every sign-in runs the tutorial, whatever
 * was stored (a stored finish or skip only makes it a replay that awards nothing new).
 */
internal enum class EntranceKind {
  /** Every sign-in: fade in front and center, swirl, orbit, land, then the lesson. */
  TUTORIAL,
  /** Replay from Home: Infie is already visible; she glides to the center, swirls, orbits, lands, then the lesson. */
  REPLAY,
}

/**
 * Sign-in and the entrance that follows it. The entrance runs on [tick] time, which
 * only advances while the activity is running, so pausing the app pauses Infie.
 * Every sign-in runs the tutorial entrance and then the lesson.
 */
internal class HostSession {
  var stage: SessionStage = SessionStage.SIGN_IN
    @Synchronized get
    private set
  var rejected: Boolean = false
    @Synchronized get
    private set
  /** Active seconds since the entrance began. */
  var entranceSeconds: Float = 0f
    @Synchronized get
    private set
  var entranceKind: EntranceKind = EntranceKind.TUTORIAL
    @Synchronized get
    private set
  /** True while a tutorial entrance has landed but the lesson's messages page cannot show yet. */
  var waitingForLesson: Boolean = false
    @Synchronized get
    private set

  /** A successful sign-in always starts the tutorial's entrance, which hands over to the lesson. */
  @Synchronized
  fun signIn(email: String, password: String): Boolean {
    if (stage != SessionStage.SIGN_IN) return false
    if (!DemoAccount.matches(email, password)) {
      rejected = true
      return false
    }
    rejected = false
    beginEntrance(EntranceKind.TUTORIAL)
    return true
  }

  /** Replay from Home: the tutorial's entrance runs again before the lesson. */
  @Synchronized
  fun startReplayEntrance(): Boolean {
    if (stage != SessionStage.READY) return false
    beginEntrance(EntranceKind.REPLAY)
    return true
  }

  private fun beginEntrance(kind: EntranceKind) {
    stage = SessionStage.ENTRANCE
    entranceKind = kind
    entranceSeconds = 0f
    waitingForLesson = false
  }

  /**
   * Advances the entrance; returns true on the tick that makes the session ready.
   * The entrance only finishes once [lessonSurfaceReady] says the lesson's messages can
   * show, so the landing always hands straight over to the first message. If that page
   * never connects it stops waiting after [SpatialHostConfig.LESSON_SURFACE_WAIT_MAX_S]
   * and still shows the lesson layout (never Home), so a load error stays visible.
   */
  @Synchronized
  fun tick(dtSeconds: Float, reducedMotion: Boolean, lessonSurfaceReady: Boolean): Boolean {
    if (stage != SessionStage.ENTRANCE) return false
    entranceSeconds += dtSeconds.coerceIn(0f, 0.1f)
    val landed = InfieEntrance.duration(reducedMotion, entranceKind)
    if (entranceSeconds < landed) return false
    if (!lessonSurfaceReady && entranceSeconds < landed + SpatialHostConfig.LESSON_SURFACE_WAIT_MAX_S) {
      waitingForLesson = true
      return false
    }
    waitingForLesson = false
    stage = SessionStage.READY
    return true
  }

  @Synchronized
  fun isReady(): Boolean = stage == SessionStage.READY

  /** Infie's opacity: hidden before sign-in, then a smoothstep fade unless motion is reduced. A replay starts visible. */
  @Synchronized
  fun infieOpacity(reducedMotion: Boolean): Float = when (stage) {
    SessionStage.SIGN_IN -> 0f
    SessionStage.READY -> 1f
    SessionStage.ENTRANCE ->
      if (reducedMotion || entranceKind == EntranceKind.REPLAY) {
        1f
      } else {
        val u = (entranceSeconds / SpatialHostConfig.INFIE_FADE_S).coerceIn(0f, 1f)
        u * u * (3f - 2f * u)
      }
  }

  @Synchronized
  fun json(): JSONObject = sessionJson(stage, rejected)

  companion object {
    fun sessionJson(stage: SessionStage, rejected: Boolean): JSONObject = JSONObject()
      .put("stage", stage.wire)
      .put("rejected", rejected)

    /** The longest session object, so chat trimming leaves room for any state. */
    val LARGEST_SESSION: JSONObject = sessionJson(
      SessionStage.entries.maxBy { it.wire.length },
      rejected = false,
    )
  }
}

/** What must happen in a step before Next is accepted. */
internal enum class StepGate { NONE, TARGET }

internal enum class InfieForm(val count: Int) {
  MIST(0), GLYPH(89), SURGE(1), COMPILE(64);

  fun node(index: Int) = "Reveal_${name.lowercase()}_$index"
}

/**
 * A request changes the destination. The scene thread snapshots the visible mix,
 * including partially revealed marks, only when that destination changes.
 */
internal class InfieForms {
  @Volatile var requested = InfieForm.MIST
    private set
  var destination = InfieForm.MIST
    private set
  var calm = false
    private set
  private var progress = 1f
  private val from = FloatArray(InfieForm.entries.size).apply { this[InfieForm.MIST.ordinal] = 1f }
  private val marks = Array(from.size) { FloatArray(32) { HIDDEN } }

  fun requestForm(form: InfieForm) { requested = form }

  fun needsUpdate(reduced: Boolean) = reduced != calm ||
    (!reduced && (requested != destination || progress < 1f))

  fun advance(dt: Float, reduced: Boolean) {
    if (reduced) {
      calm = true
      return
    }
    val target = requested
    if (calm || target != destination) {
      // Each row depends only on its own previous values. Capture it before
      // changing the destination so even a third request starts without a jump.
      for (form in InfieForm.entries) {
        if (form == InfieForm.GLYPH || form == InfieForm.COMPILE) {
          val row = marks[form.ordinal]
          for (i in row.indices) row[i] = scale(form, i)
        }
        from[form.ordinal] = weight(form)
      }
      calm = false
      destination = target
      progress = 0f
    }
    if (dt.isFinite() && dt > 0f) progress = minOf(1f, progress + dt / 0.46f)
  }

  fun weight(form: InfieForm): Float {
    if (calm) return 0f
    val t = ease(progress)
    return from[form.ordinal] * (1f - t) + if (form == destination) t else 0f
  }

  fun scale(form: InfieForm, index: Int, materialFade: Boolean = true): Float {
    if (calm || form == InfieForm.MIST) return HIDDEN
    if (form == InfieForm.SURGE) {
      val intensity = weight(form)
      if (intensity == 0f) return HIDDEN
      return if (materialFade) 0.96f + 0.04f * intensity else maxOf(HIDDEN, intensity)
    }
    // Replace marks along the same wavefront, preserving each local pivot.
    val slot = index % 32
    val offset = slot / 31f * 0.38f
    val t = ease(((progress - offset) / 0.62f).coerceIn(0f, 1f))
    val end = if (form == destination) 1f else HIDDEN
    return marks[form.ordinal][slot] * (1f - t) + end * t
  }

  companion object {
    const val HIDDEN = 0.00001f
    private fun ease(t: Float) = t * t * (3f - 2f * t)
  }
}

/**
 * Ordered Meet Infie lesson, mirrored by the panel's meetInfie.ts.
 * Back is only permitted before the live chat step ("teach" and "targeting").
 */
internal object MeetInfieSteps {
  // Quest-specific opening beats, then desktop B12 and B21 for the shared lines.
  val FORMS = mapOf(
    "intro" to InfieForm.MIST,
    "teach" to InfieForm.GLYPH,
    "targeting" to InfieForm.SURGE,
    "chat" to InfieForm.COMPILE,
    "enter-home" to InfieForm.MIST,
  )
  val GATES = linkedMapOf(
    "intro" to StepGate.NONE,
    "teach" to StepGate.NONE,
    "targeting" to StepGate.TARGET,
    "chat" to StepGate.NONE,
    "enter-home" to StepGate.NONE,
  )
  val IDS = GATES.keys.toList()
  val FIRST = IDS.first()
  val LAST = IDS.last()
  val BACK_ALLOWED_IDS = setOf("teach", "targeting")
  val CHAT_STEP_IDS = setOf("chat", "enter-home")
}

/** Authoritative Infie speech lines mirrored by meetInfie.ts. */
internal object MeetInfieCopy {
  const val INTRO_LINE = "Hey it's nice to see you again, Null."
  const val TEACH_LINE = "I'm going to teach you how to use this VR experience and build projects in a whole new way."
  const val TARGETING_LINE = "Point at the glowing button and select it. When using hand tracking, a tap will also work."
  const val CHAT_LINE = "Here you can talk with me about whatever you want, or use our conversation in a project."
  const val FIRST_LEVEL_LINE =
    "There's your first level. I hope you enjoyed this tutorial, and if you didn't, I don't really care. I got paid either way. Toodles for now."
  const val REPEAT_CLOSING_LINE =
    "I hope you enjoyed this tutorial, and if you didn't, I don't really care. I got paid either way. Toodles for now."
  const val HOME_ARRIVED_LINE = "And now we're Home"
  const val HOME_PROMPT_LINE = "Ask me anything, or open a project to get started."

  fun stepLine(stepId: String, status: MeetInfieStatus): String = when (stepId) {
    "intro" -> INTRO_LINE
    "teach" -> TEACH_LINE
    "targeting" -> TARGETING_LINE
    "chat" -> CHAT_LINE
    "enter-home" -> if (status == MeetInfieStatus.COMPLETED) REPEAT_CLOSING_LINE else FIRST_LEVEL_LINE
    else -> INTRO_LINE
  }
}

internal enum class MeetInfieStatus(val wire: String) {
  NONE("none"),
  COMPLETED("completed"),
  SKIPPED("skipped");

  companion object {
    fun fromWire(value: String?): MeetInfieStatus? = entries.firstOrNull { it.wire == value }
  }
}

internal enum class MotionPreference(val wire: String) {
  SYSTEM("system"),
  REDUCE("reduce"),
  MOTION("motion");

  companion object {
    fun fromWire(value: String?): MotionPreference? = entries.firstOrNull { it.wire == value }
  }
}

internal enum class ExperienceMode(val wire: String) {
  MEET_INFIE("meet-infie"),
  HOME("home"),
}

/** What survives a relaunch. The lesson step does not. */
internal data class PersistedOnboarding(
  val status: MeetInfieStatus = MeetInfieStatus.NONE,
  val level: Int = 0,
  val motion: MotionPreference = MotionPreference.SYSTEM,
) {
  companion object {
    /** Unknown schema or values fall back to a fresh, never-seen state. */
    fun fromStored(schema: Int, status: String?, level: Int, motion: String?): PersistedOnboarding {
      if (schema != SpatialHostConfig.PREFS_SCHEMA) return PersistedOnboarding()
      val parsedStatus = MeetInfieStatus.fromWire(status) ?: return PersistedOnboarding()
      val parsedLevel = when {
        parsedStatus == MeetInfieStatus.COMPLETED -> 1
        level == 0 || level == 1 -> level
        else -> 0
      }
      return PersistedOnboarding(
        status = parsedStatus,
        level = parsedLevel,
        motion = MotionPreference.fromWire(motion) ?: MotionPreference.SYSTEM,
      )
    }
  }
}

/**
 * Authoritative Meet Infie state. Mirrors desktop finishTutorial: only the first
 * completion awards level 1; leaving an explicit replay never changes the level.
 *
 * Every sign-in runs the normal tutorial flow (replay = false), even when completion
 * or a prior skip was stored. Explicit replay (replay = true) is entered only from
 * [startReplay], which is the only state that exposes and accepts [skip] (Exit tutorial).
 */
internal class MeetInfieState(
  initial: PersistedOnboarding,
  private val save: (PersistedOnboarding) -> Unit,
) {
  var persisted: PersistedOnboarding = initial
    private set
  var mode: ExperienceMode = ExperienceMode.MEET_INFIE
    private set
  val forms = InfieForms()
  var stepId: String = MeetInfieSteps.FIRST
    private set(value) {
      field = value
      forms.requestForm(MeetInfieSteps.FORMS.getValue(value))
    }
  /** Distinct explicit-replay flag: false on every sign-in, true only after [startReplay]. */
  var replay: Boolean = false
    private set
  var targeted: Boolean = false
    private set
  var chatted: Boolean = false
    private set

  private fun gatePassed(stepId: String): Boolean = when (MeetInfieSteps.GATES[stepId]) {
    StepGate.TARGET -> targeted
    else -> true
  }

  fun next(): Boolean {
    if (mode != ExperienceMode.MEET_INFIE || !gatePassed(stepId)) return false
    val index = MeetInfieSteps.IDS.indexOf(stepId)
    if (index < 0 || index >= MeetInfieSteps.IDS.lastIndex) return false
    stepId = MeetInfieSteps.IDS[index + 1]
    return true
  }

  fun canGoBack(): Boolean = mode == ExperienceMode.MEET_INFIE && stepId in MeetInfieSteps.BACK_ALLOWED_IDS

  fun back(): Boolean {
    if (!canGoBack()) return false
    val index = MeetInfieSteps.IDS.indexOf(stepId)
    if (index <= 0) return false
    stepId = MeetInfieSteps.IDS[index - 1]
    return true
  }

  /** The panel's lesson target was selected with a ray, pinch, or touch. */
  fun target(): Boolean {
    if (mode != ExperienceMode.MEET_INFIE || stepId != "targeting") return false
    targeted = true
    return true
  }

  /** Chat opens on the chat step and remains open seamlessly through enter-home and Home. */
  fun acceptsChat(): Boolean = mode == ExperienceMode.HOME || stepId in MeetInfieSteps.CHAT_STEP_IDS

  fun noteChatSent() {
    if (mode == ExperienceMode.MEET_INFIE && stepId in MeetInfieSteps.CHAT_STEP_IDS) chatted = true
  }

  fun complete(): Boolean {
    if (mode != ExperienceMode.MEET_INFIE || stepId != MeetInfieSteps.LAST) return false
    if (persisted.status != MeetInfieStatus.COMPLETED) {
      persisted = persisted.copy(status = MeetInfieStatus.COMPLETED, level = 1)
      save(persisted)
    }
    goHome()
    return true
  }

  /** Exits an explicitly replayed tutorial without altering persisted completion or level. */
  fun skip(): Boolean {
    if (mode != ExperienceMode.MEET_INFIE || !replay) return false
    goHome()
    return true
  }

  fun startReplay(): Boolean {
    if (mode != ExperienceMode.HOME) return false
    mode = ExperienceMode.MEET_INFIE
    replay = true
    stepId = MeetInfieSteps.FIRST
    clearGates()
    return true
  }

  fun setMotion(preference: MotionPreference) {
    if (persisted.motion == preference) return
    persisted = persisted.copy(motion = preference)
    save(persisted)
  }

  fun reducedMotion(systemAnimationsOff: Boolean): Boolean = when (persisted.motion) {
    MotionPreference.REDUCE -> true
    MotionPreference.MOTION -> false
    MotionPreference.SYSTEM -> systemAnimationsOff
  }

  fun experienceJson(reducedMotion: Boolean): JSONObject = experienceJson(
    mode = mode,
    stepId = stepId,
    status = persisted.status,
    level = persisted.level,
    replay = replay,
    reducedMotion = reducedMotion,
    targeted = targeted,
    chatted = chatted,
  )

  private fun goHome() {
    mode = ExperienceMode.HOME
    replay = false
    stepId = MeetInfieSteps.FIRST
    clearGates()
  }

  private fun clearGates() {
    targeted = false
    chatted = false
  }

  companion object {
    fun experienceJson(
      mode: ExperienceMode,
      stepId: String,
      status: MeetInfieStatus,
      level: Int,
      replay: Boolean,
      reducedMotion: Boolean,
      targeted: Boolean,
      chatted: Boolean,
    ): JSONObject = JSONObject()
      .put("mode", mode.wire)
      .put("stepId", stepId)
      .put("status", status.wire)
      .put("level", level)
      .put("replay", replay)
      .put("reducedMotion", reducedMotion)
      .put(
        "gates",
        JSONObject()
          .put("target", targeted)
          .put("chat", chatted),
      )

    /** The longest experience object, so chat trimming leaves room for any state. */
    val LARGEST_EXPERIENCE: JSONObject = experienceJson(
      mode = ExperienceMode.MEET_INFIE,
      stepId = MeetInfieSteps.IDS.maxBy { it.length },
      status = MeetInfieStatus.COMPLETED,
      level = 1,
      replay = false,
      reducedMotion = false,
      targeted = false,
      chatted = false,
    )
  }
}

internal enum class ChatRole(val wire: String) {
  USER("user"),
  ASSISTANT("assistant"),
}

internal class BoundedChatState(
  private val maxCount: Int = SpatialHostConfig.CHAT_MESSAGE_MAX_COUNT,
  private val maxSnapshotChars: Int = SpatialHostConfig.SNAPSHOT_MAX_CHARS,
) {
  data class ChatLine(
    val id: Int,
    val role: ChatRole,
    val text: String,
    val tag: String? = null,
  )

  private val messages = ArrayList<ChatLine>()
  private var nextMessageId = 1

  fun size(): Int = messages.size

  fun lastMessage(): ChatLine? = messages.lastOrNull()

  fun clear() {
    messages.clear()
  }

  fun popTrailingTag(tag: String): Boolean {
    val tail = messages.lastOrNull() ?: return false
    if (tail.tag != tag) return false
    messages.removeAt(messages.lastIndex)
    return true
  }

  fun appendMessage(
    text: String,
    role: ChatRole = ChatRole.USER,
    tag: String? = null,
  ): Boolean {
    if (text.isBlank() || text.length > SpatialHostConfig.CHAT_TEXT_MAX_CHARS) return false
    val candidate = ChatLine(nextMessageId, role, text, tag)
    val removed = ArrayList<ChatLine>()
    while (messages.size >= maxCount && messages.isNotEmpty()) {
      removed.add(messages.removeAt(0))
    }
    messages.add(candidate)
    while (messages.size > 1 && snapshotJson().length > maxSnapshotChars) {
      removed.add(messages.removeAt(0))
    }
    if (snapshotJson().length > maxSnapshotChars) {
      messages.removeAt(messages.lastIndex)
      for (i in removed.indices.reversed()) {
        messages.add(0, removed[i])
      }
      return false
    }
    nextMessageId += 1
    return true
  }

  /** Seeds a fresh tutorial conversation with Infie's opening greeting. */
  fun startTutorialStream() {
    clear()
    appendMessage(MeetInfieCopy.INTRO_LINE, ChatRole.ASSISTANT, tag = "step:intro")
  }

  /** Appends the assistant message for a lesson step when advancing forward. */
  fun appendStepLine(stepId: String, status: MeetInfieStatus): Boolean {
    val tag = "step:$stepId"
    if (messages.lastOrNull()?.tag == tag) return true
    return appendMessage(MeetInfieCopy.stepLine(stepId, status), ChatRole.ASSISTANT, tag = tag)
  }

  /** Appends the seamless Home transition messages after completing the tutorial. */
  fun appendHomeArrival() {
    appendMessage(MeetInfieCopy.HOME_ARRIVED_LINE, ChatRole.ASSISTANT, tag = "home:arrived")
    appendMessage(MeetInfieCopy.HOME_PROMPT_LINE, ChatRole.ASSISTANT, tag = "home:prompt")
  }

  /** Quietly ensures the Home prompt is available when leaving an explicit replay early. */
  fun ensureHomePromptAfterEarlyExit() {
    if (messages.lastOrNull()?.text != MeetInfieCopy.HOME_PROMPT_LINE) {
      appendMessage(MeetInfieCopy.HOME_PROMPT_LINE, ChatRole.ASSISTANT, tag = "home:prompt")
    }
  }

  /** Defaults to the largest session, experience, context, and transition objects so the cap holds for every state. */
  fun snapshotJson(
    experience: JSONObject = MeetInfieState.LARGEST_EXPERIENCE,
    session: JSONObject = HostSession.LARGEST_SESSION,
    context: JSONObject = DepthNavigator.LARGEST_CONTEXT,
    transition: JSONObject = DepthNavigator.LARGEST_TRANSITION,
  ): String {
    val encoded = JSONArray()
    for (message in messages) {
      encoded.put(
        JSONObject()
          .put("id", message.id)
          .put("role", message.role.wire)
          .put("text", message.text),
      )
    }
    return JSONObject()
      .put("version", 1)
      .put("type", "state.snapshot")
      .put("context", context)
      .put("transition", transition)
      .put("session", session)
      .put("experience", experience)
      .put("messages", encoded)
      .toString()
  }
}

internal data class HorizontalDir(val x: Float, val z: Float)

internal data class Vec3(val x: Float, val y: Float, val z: Float)

internal data class PanelPlacement(
  val position: Vec3,
  val forwardToViewer: HorizontalDir,
)

/** Vertex data for a custom panel mesh, ready for `SceneMesh.meshWithMaterials`. */
internal class BentPanelMesh(
  val positions: FloatArray,
  val normals: FloatArray,
  val uvs: FloatArray,
  val indices: IntArray,
) {
  val vertexCount: Int get() = positions.size / 3
}

/**
 * The production control bar's drawn surface: a flat panel bent around a vertical axis on the
 * viewer's side so its ends lean toward the viewer.
 *
 * Input stays on the flat `QuadShapeOptions` surface (the path proven on the headset for the
 * controller ray and direct hand poke). Previous curved bars changed the ISDK collision surface
 * (`CylinderShapeOptions` + `IsdkCurvedPanel`) and never established that the drawn and touchable
 * cylinders coincided. Here the collision surface does not change at all; only the mesh does:
 * - Each column keeps the flat panel's local X, so the pixel at texture `u` is drawn directly in
 *   front of or behind the flat point that ISDK maps to the same `u` (no sideways error).
 * - The flat input plane sits at the arc's mid-depth, so the drawn surface is at most
 *   [maxDepthDeviation] from it: behind it at the center, in front of it at both ends.
 *
 * Frame (Spatial SDK is left-handed: +X right, +Y up, +Z away from the viewer): the panel front
 * faces local -Z. Texture `u` grows toward +X (the viewer's right) and `v = 0` is the page top,
 * matching ISDK hit UVs (`u = 0.80` -> page x 80%; `v = 0.20` -> page y 20%).
 */
internal object ControlsBentSurface {
  /** How far the arc's ends rise toward the viewer relative to its center. */
  fun sagitta(widthMeters: Float, radiusMeters: Float): Float {
    val half = widthMeters / 2f
    require(radiusMeters > half) { "radius must exceed half the width" }
    return radiusMeters - sqrt(radiusMeters * radiusMeters - half * half)
  }

  /** The largest distance between the drawn surface and the flat input plane. */
  fun maxDepthDeviation(widthMeters: Float, radiusMeters: Float): Float = sagitta(widthMeters, radiusMeters) / 2f

  /** Local Z of the drawn surface at local [x] (negative = toward the viewer). */
  fun localZ(x: Float, widthMeters: Float, radiusMeters: Float): Float {
    val rise = radiusMeters - sqrt(radiusMeters * radiusMeters - x * x)
    return maxDepthDeviation(widthMeters, radiusMeters) - rise
  }

  fun build(
    widthMeters: Float = SpatialHostConfig.CONTROLS_WIDTH_M,
    heightMeters: Float = SpatialHostConfig.CONTROLS_HEIGHT_M,
    radiusMeters: Float = SpatialHostConfig.CONTROLS_CURVE_RADIUS_M,
    columns: Int = SpatialHostConfig.CONTROLS_CURVE_COLUMNS,
  ): BentPanelMesh {
    require(columns >= 1)
    val half = maxDepthDeviation(widthMeters, radiusMeters)
    // The bend's axis lies on the viewer's side: x = 0, z = half - radius.
    val axisZ = half - radiusMeters
    val vertices = (columns + 1) * 2
    val positions = FloatArray(vertices * 3)
    val normals = FloatArray(vertices * 3)
    val uvs = FloatArray(vertices * 2)
    for (i in 0..columns) {
      val u = i.toFloat() / columns
      val x = (u - 0.5f) * widthMeters
      val z = localZ(x, widthMeters, radiusMeters)
      val nx = -x / radiusMeters
      val nz = (axisZ - z) / radiusMeters
      for (row in 0..1) {
        val k = i * 2 + row
        val y = if (row == 0) heightMeters / 2f else -heightMeters / 2f
        positions[k * 3] = x
        positions[k * 3 + 1] = y
        positions[k * 3 + 2] = z
        normals[k * 3] = nx
        normals[k * 3 + 1] = 0f
        normals[k * 3 + 2] = nz
        uvs[k * 2] = u
        uvs[k * 2 + 1] = row.toFloat()
      }
    }
    // Both windings, like the SDK's default thin panel box, so the bar never depends on an
    // unverified front-face convention.
    val indices = IntArray(columns * 12)
    var n = 0
    for (i in 0 until columns) {
      val top = i * 2
      val bottom = top + 1
      val nextTop = top + 2
      val nextBottom = top + 3
      for (tri in intArrayOf(top, bottom, nextTop, nextTop, bottom, nextBottom)) indices[n++] = tri
      for (tri in intArrayOf(top, nextTop, bottom, nextTop, nextBottom, bottom)) indices[n++] = tri
    }
    return BentPanelMesh(positions, normals, uvs, indices)
  }
}

/**
 * The immersive backdrop: a dark navy sky with four broad, soft, low-contrast brand-colored
 * glows (the desktop app's radial-gradient background) slowly orbiting the viewer, each on its
 * own tilted plane, direction and speed.
 *
 * Color space: Spatial SDK 0.15.0 uses `Material.baseColor` and unlit texture texels as
 * display (sRGB) values. A Quest 3S capture of the previous build showed the sky at exactly
 * `linear(#0a0814) x 255` = (1,1,1) and the teal light at (1,27,25), so values here are passed
 * as sRGB / 255 with no linear conversion.
 *
 * Each glow is an additive, unlit, depth-write-off billboard whose texture falls smoothly to
 * pure black at its rim, so it can never show an edge, point or streak, and its draw order
 * cannot pop. Comfort: glows stay 8-11.5 m away, never cross the viewer, take 2.5-4.5 minutes
 * per orbit (<= 2.4 deg/s), never flash, and freeze under reduced motion. Performance: one
 * opaque sky plus four 4-vertex quads sharing small static textures; nothing is hittable.
 */
internal object AmbientBackdrop {
  /** Dark navy sky, a bluer take on the IDE's dark gradient base, still dark enough to rest the eyes. */
  const val SKY_SRGB = 0x0D1630
  /** Glow texture edge length; bilinear filtering smooths it over the 40-degree billboard. */
  const val GLOW_TEXTURE_PX = 128
  /** Translucent queue order below the panels (-1) and ISDK cursors (0), so glows draw first. */
  const val GLOW_RENDER_ORDER = -10

  data class OrbitGlow(
    val name: String,
    val colorSrgb: Int,
    val orbitRadiusM: Float,
    /** Seconds per orbit; the sign sets the direction. */
    val periodS: Float,
    /** Orbit plane tilt about X, then turned about Y by [nodeRad]. */
    val tiltRad: Float,
    val nodeRad: Float,
    val phaseRad: Float,
    /** Billboard width and height. */
    val diameterM: Float,
    /** Fraction of the brand color added at the glow's center (kept low-contrast). */
    val peak: Float,
  )

  val GLOWS: List<OrbitGlow> = listOf(
    OrbitGlow("teal", 0x2DD4BF, 9.0f, 150f, 0.35f, 0.0f, 0.0f, 7.0f, 0.16f),
    OrbitGlow("mint", 0xABEFA3, 10.5f, -190f, -0.60f, 1.2f, 2.1f, 8.0f, 0.12f),
    OrbitGlow("sky", 0x7DD3FC, 8.0f, 230f, 0.95f, 2.4f, 4.0f, 6.0f, 0.15f),
    OrbitGlow("purple", 0xA78BFA, 11.5f, -270f, -0.25f, 3.7f, 5.2f, 9.0f, 0.18f),
  )

  private fun channels(srgb: Int): FloatArray = floatArrayOf(
    ((srgb shr 16) and 0xFF) / 255f,
    ((srgb shr 8) and 0xFF) / 255f,
    (srgb and 0xFF) / 255f,
  )

  /** Sky `baseColor` in the display (sRGB 0..1) values the SDK expects. */
  fun skyColor(): FloatArray = channels(SKY_SRGB)

  /**
   * Radial falloff for normalized radius `r` (0 center, 1 rim): `(1 - r^2)^3`. Gaussian-like,
   * monotonic, exactly 0 with zero slope at the rim, so the billboard edge is invisible.
   */
  fun falloff(r: Float): Float {
    if (r >= 1f) return 0f
    val k = 1f - r * r
    return k * k * k
  }

  /**
   * One opaque ARGB texel of a glow texture (additive: black adds nothing). A fixed +/- half
   * code-value ordered dither keeps the shallow gradient from banding; the rim stays pure black.
   */
  fun glowTexel(glow: OrbitGlow, x: Int, y: Int, size: Int = GLOW_TEXTURE_PX): Int {
    val half = size / 2f
    val dx = (x + 0.5f - half) / half
    val dy = (y + 0.5f - half) / half
    val f = falloff(kotlin.math.sqrt(dx * dx + dy * dy)) * glow.peak
    if (f <= 0f) return 0xFF000000.toInt()
    val bayer = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)
    val dither = (bayer[(y and 3) * 4 + (x and 3)] + 0.5f) / 16f - 0.5f
    val c = channels(glow.colorSrgb)
    val rgb = IntArray(3) { (c[it] * f * 255f + dither).roundToInt().coerceIn(0, 255) }
    return (0xFF shl 24) or (rgb[0] shl 16) or (rgb[1] shl 8) or rgb[2]
  }

  /** Visual size of a glow as seen from the orbit center. */
  fun angularDiameterDeg(glow: OrbitGlow): Float =
    (2.0 * atan2(glow.diameterM / 2.0, glow.orbitRadiusM.toDouble()) * 180.0 / Math.PI).toFloat()

  /** Unit normal of the glow's orbit plane. */
  fun orbitAxis(glow: OrbitGlow): Vec3 = Vec3(
    sin(glow.tiltRad) * sin(glow.nodeRad),
    cos(glow.tiltRad),
    sin(glow.tiltRad) * cos(glow.nodeRad),
  )

  /** Degrees per second the glow travels around the viewer. */
  fun degreesPerSecond(glow: OrbitGlow): Float = 360f / abs(glow.periodS)

  fun position(glow: OrbitGlow, center: Vec3, timeSeconds: Float): Vec3 {
    val theta = glow.phaseRad + (2.0 * Math.PI * timeSeconds / glow.periodS).toFloat()
    val cx = cos(theta) * glow.orbitRadiusM
    val cz = sin(theta) * glow.orbitRadiusM
    // Tilt about X, then turn about Y.
    val ty = -cz * sin(glow.tiltRad)
    val tz = cz * cos(glow.tiltRad)
    return Vec3(
      center.x + cx * cos(glow.nodeRad) + tz * sin(glow.nodeRad),
      center.y + ty,
      center.z - cx * sin(glow.nodeRad) + tz * cos(glow.nodeRad),
    )
  }

  /** Unit direction from a glow toward the orbit center; the billboard's plane faces it. */
  fun facing(position: Vec3, center: Vec3): Vec3 {
    val x = center.x - position.x
    val y = center.y - position.y
    val z = center.z - position.z
    val len = kotlin.math.sqrt(x * x + y * y + z * z)
    return Vec3(x / len, y / len, z / len)
  }

  /**
   * A flat square billboard in its local XY plane (faces local +/-Z), UV (0,0) at the top-left,
   * wound both ways so it shows from either side like the SDK's own panel box.
   */
  fun billboard(diameterM: Float): BentPanelMesh {
    val h = diameterM / 2f
    val positions = floatArrayOf(-h, h, 0f, h, h, 0f, -h, -h, 0f, h, -h, 0f)
    val normals = floatArrayOf(0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f)
    val uvs = floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f)
    val indices = intArrayOf(0, 1, 2, 1, 3, 2, 0, 2, 1, 1, 2, 3)
    return BentPanelMesh(positions, normals, uvs, indices)
  }

  /** Advances orbit time; reduced motion holds every glow still (no jump when it resumes). */
  fun advance(timeSeconds: Float, dtSeconds: Float, reducedMotion: Boolean): Float =
    if (reducedMotion) timeSeconds else timeSeconds + dtSeconds.coerceIn(0f, 0.1f)
}

internal enum class ControlsCurveCalibrationMode(val wire: String) {
  FLAT("flat"),
  CYLINDER_AXIS("cylinder-axis"),
  CYLINDER_MIDPOINT("cylinder-midpoint");

  companion object {
    fun fromWire(value: String?): ControlsCurveCalibrationMode =
      entries.firstOrNull { it.wire == value } ?: FLAT
  }
}

/**
 * Pose and geometry for the flat, upward-tilted control bar panel (`QuadShapeOptions`).
 *
 * A flat Spatial SDK panel is centered on its entity origin with its visible front facing
 * local `-Z`, so the entity sits exactly at [surfaceCenter] and faces [frontDir].
 */
internal data class TiltedPanelPlacement(
  val surfaceCenter: Vec3,
  /** Unit 3D vector from the panel center toward the viewer (tilted upward by [pitchRad]). */
  val frontDir: Vec3,
  /** Horizontal facing direction from the panel center toward the viewer. */
  val horizontalFront: HorizontalDir,
  val widthMeters: Float,
  val heightMeters: Float,
  val pitchRad: Float,
) {
  /**
   * World-space point on the tilted flat surface for normalized `(u, v)` in `[0, 1]`
   * (`u = 0` viewer's left -> `u = 1` viewer's right; `v = 0` bottom -> `v = 1` top).
   */
  fun surfacePoint(u: Float, v: Float): Vec3 {
    val xOff = (u.coerceIn(0f, 1f) - 0.5f) * widthMeters
    val yOff = (v.coerceIn(0f, 1f) - 0.5f) * heightMeters
    val right = StageLayout.viewerRight(horizontalFront)
    // Local +Y on the tilted panel leans back away from the viewer as frontDir pitches upward.
    val localUpX = -horizontalFront.x * sin(pitchRad)
    val localUpY = cos(pitchRad)
    val localUpZ = -horizontalFront.z * sin(pitchRad)
    return Vec3(
      x = surfaceCenter.x + right.x * xOff + localUpX * yOff,
      y = surfaceCenter.y + localUpY * yOff,
      z = surfaceCenter.z + right.z * xOff + localUpZ * yOff,
    )
  }
}

internal object PanelPlacementCalculator {
  fun computeFrontPose(
    viewerPos: Vec3,
    viewerLookForward: Vec3,
    distanceMeters: Float = SpatialHostConfig.WORKSPACE_DISTANCE_M,
    belowEyeMeters: Float = SpatialHostConfig.PANEL_BELOW_EYE_M,
    minEyeHeightMeters: Float = SpatialHostConfig.MIN_TRACKED_EYE_HEIGHT_M,
  ): PanelPlacement? {
    if (viewerPos.y <= minEyeHeightMeters) return null
    val lookLength = YawFollower.horizontalLength(viewerLookForward.x, viewerLookForward.z)
    if (lookLength < 0.001f) return null
    val dirX = viewerLookForward.x / lookLength
    val dirZ = viewerLookForward.z / lookLength
    val targetPos = Vec3(
      x = viewerPos.x + dirX * distanceMeters,
      y = viewerPos.y - belowEyeMeters,
      z = viewerPos.z + dirZ * distanceMeters,
    )
    val toViewerX = viewerPos.x - targetPos.x
    val toViewerZ = viewerPos.z - targetPos.z
    val toLength = YawFollower.horizontalLength(toViewerX, toViewerZ)
    if (toLength < 0.001f) return null
    return PanelPlacement(
      position = targetPos,
      forwardToViewer = HorizontalDir(toViewerX / toLength, toViewerZ / toLength),
    )
  }

  /** True when the panel is too far away or more than 60 degrees off the viewer's heading. */
  fun isOutOfView(viewerPos: Vec3, viewerLookForward: Vec3, panelPos: Vec3): Boolean {
    val dx = panelPos.x - viewerPos.x
    val dz = panelPos.z - viewerPos.z
    val distance = YawFollower.horizontalLength(dx, dz)
    if (distance > SpatialHostConfig.OUT_OF_VIEW_DISTANCE_M) return true
    val lookLength = YawFollower.horizontalLength(viewerLookForward.x, viewerLookForward.z)
    if (distance < 0.001f || lookLength < 0.001f) return false
    val cosine = (dx * viewerLookForward.x + dz * viewerLookForward.z) / (distance * lookLength)
    return cosine < SpatialHostConfig.OUT_OF_VIEW_COS
  }
}

/** Where Infie stands and which way her eyes look. */
internal data class InfieStand(val position: Vec3, val faceX: Float, val faceZ: Float)

/**
 * The layout around the viewer. The anchor is the spot straight in front of the
 * viewer where the sign-in panel sits. Every other slot lies on the same arc around
 * the nominal viewer in front of the anchor: Infie lands left of center, the floating
 * messages sit on her right, and the full panel at the end a little further right.
 *
 * [PanelPlacement.forwardToViewer] points from the anchor toward the viewer. Note: Meta's
 * Spatial SDK docs ("3D objects > Coordinate system and units") state the SDK is left-handed
 * (+X right, +Y up, +Z away from the viewer), so [viewerRight] actually returns the viewer's
 * left; the Home yaw constants above already compensate, as confirmed on the headset.
 */
internal object StageLayout {
  fun viewerRight(front: HorizontalDir): HorizontalDir = HorizontalDir(front.z, -front.x)

  /** Where the layout expects the viewer: [distanceMeters] in front of the anchor, at eye height. */
  fun nominalViewer(
    anchor: PanelPlacement,
    distanceMeters: Float = SpatialHostConfig.WORKSPACE_DISTANCE_M,
  ): Vec3 {
    val p = anchor.position
    val front = anchor.forwardToViewer
    return Vec3(
      p.x + front.x * distanceMeters,
      p.y + SpatialHostConfig.PANEL_BELOW_EYE_M,
      p.z + front.z * distanceMeters,
    )
  }

  /** Horizontal direction from the nominal viewer at [yawRad] off straight ahead (positive = right). */
  fun direction(anchor: PanelPlacement, yawRad: Float): HorizontalDir {
    val ahead = HorizontalDir(-anchor.forwardToViewer.x, -anchor.forwardToViewer.z)
    val right = viewerRight(anchor.forwardToViewer)
    return HorizontalDir(
      ahead.x * cos(yawRad) + right.x * sin(yawRad),
      ahead.z * cos(yawRad) + right.z * sin(yawRad),
    )
  }

  /** A slot on the arc at the anchor's height, facing the nominal viewer. */
  fun slot(
    anchor: PanelPlacement,
    yawRad: Float,
    distanceMeters: Float = SpatialHostConfig.WORKSPACE_DISTANCE_M,
  ): PanelPlacement {
    val viewer = nominalViewer(anchor, distanceMeters)
    val dir = direction(anchor, yawRad)
    return PanelPlacement(
      position = Vec3(
        viewer.x + dir.x * distanceMeters,
        anchor.position.y,
        viewer.z + dir.z * distanceMeters,
      ),
      forwardToViewer = HorizontalDir(-dir.x, -dir.z),
    )
  }

  fun infieLanding(anchor: PanelPlacement): PanelPlacement = slot(anchor, SpatialHostConfig.INFIE_LAND_YAW_RAD)

  fun messages(anchor: PanelPlacement): PanelPlacement = slot(anchor, SpatialHostConfig.MESSAGES_YAW_RAD)

  fun homePanel(anchor: PanelPlacement): PanelPlacement = slot(anchor, SpatialHostConfig.HOME_PANEL_YAW_RAD)

  /** Home Depth left slot: conversation and composer. */
  fun homeMessages(anchor: PanelPlacement): PanelPlacement = slot(anchor, SpatialHostConfig.HOME_MESSAGES_YAW_RAD)

  /** Home Depth right slot: Active Projects and New Project row. */
  fun homeProjects(anchor: PanelPlacement): PanelPlacement = slot(anchor, SpatialHostConfig.HOME_PROJECTS_YAW_RAD)

  /** Home Depth high-center slot for native 3D Infie, clearing both side panels. */
  fun homeInfie(anchor: PanelPlacement): PanelPlacement {
    val centered = slot(anchor, SpatialHostConfig.HOME_INFIE_YAW_RAD)
    return centered.copy(
      position = Vec3(
        centered.position.x,
        anchor.position.y + SpatialHostConfig.HOME_INFIE_LIFT_M,
        centered.position.z,
      ),
    )
  }

  /** Single Project depth landing card, centered directly in front of the viewer. */
  fun projectCard(anchor: PanelPlacement): PanelPlacement = anchor

  /** Smoothly interpolates two panel placements along the viewer arc (used for Lesson -> Home). */
  fun lerpSlot(anchor: PanelPlacement, fromYawRad: Float, toYawRad: Float, t: Float): PanelPlacement {
    val u = InfieEntrance.smoother(t.coerceIn(0f, 1f))
    return slot(anchor, fromYawRad + (toYawRad - fromYawRad) * u)
  }

  /** Smoothly interpolates Infie from Meet Infie landing (-15 deg) to Home high center (0 deg, +lift). */
  fun lerpInfieToHome(anchor: PanelPlacement, t: Float): PanelPlacement {
    val u = InfieEntrance.smoother(t.coerceIn(0f, 1f))
    val yaw = SpatialHostConfig.INFIE_LAND_YAW_RAD + (SpatialHostConfig.HOME_INFIE_YAW_RAD - SpatialHostConfig.INFIE_LAND_YAW_RAD) * u
    val base = slot(anchor, yaw)
    return base.copy(
      position = Vec3(
        base.position.x,
        anchor.position.y + SpatialHostConfig.HOME_INFIE_LIFT_M * u,
        base.position.z,
      ),
    )
  }

  /**
   * Centered (`yaw = 0`), lower-FOV flat control bar pitched upward toward the nominal
   * viewer at comfortable direct hand-poke reach.
   */
  fun controls(anchor: PanelPlacement): TiltedPanelPlacement {
    val viewer = nominalViewer(anchor)
    val ahead = HorizontalDir(-anchor.forwardToViewer.x, -anchor.forwardToViewer.z)
    val hFront = anchor.forwardToViewer
    val pitch = SpatialHostConfig.CONTROLS_PITCH_RAD
    val cosP = cos(pitch)
    val sinP = sin(pitch)
    val frontDir = Vec3(hFront.x * cosP, sinP, hFront.z * cosP)
    val surfaceCenter = Vec3(
      x = viewer.x + ahead.x * SpatialHostConfig.CONTROLS_DISTANCE_M,
      y = viewer.y - SpatialHostConfig.CONTROLS_BELOW_EYE_M,
      z = viewer.z + ahead.z * SpatialHostConfig.CONTROLS_DISTANCE_M,
    )
    return TiltedPanelPlacement(
      surfaceCenter = surfaceCenter,
      frontDir = frontDir,
      horizontalFront = hFront,
      widthMeters = SpatialHostConfig.CONTROLS_WIDTH_M,
      heightMeters = SpatialHostConfig.CONTROLS_HEIGHT_M,
      pitchRad = pitch,
    )
  }

  /**
   * Computes the entity transform origin for the controls panel under a calibration mode:
   * - [ControlsCurveCalibrationMode.FLAT] and [ControlsCurveCalibrationMode.CYLINDER_MIDPOINT]
   *   place the entity at [TiltedPanelPlacement.surfaceCenter].
   * - [ControlsCurveCalibrationMode.CYLINDER_AXIS] places the entity at the cylinder axis
   *   (`surfaceCenter + frontDir * radiusMeters`) so local `(0, 0, +R)` lands on `surfaceCenter`.
   */
  fun controlsCalibrationOrigin(
    placement: TiltedPanelPlacement,
    mode: ControlsCurveCalibrationMode,
    radiusMeters: Float = SpatialHostConfig.CONTROLS_DEBUG_CURVE_RADIUS_M,
  ): Vec3 = when (mode) {
    ControlsCurveCalibrationMode.FLAT,
    ControlsCurveCalibrationMode.CYLINDER_MIDPOINT -> placement.surfaceCenter
    ControlsCurveCalibrationMode.CYLINDER_AXIS -> Vec3(
      x = placement.surfaceCenter.x + placement.frontDir.x * radiusMeters,
      y = placement.surfaceCenter.y + placement.frontDir.y * radiusMeters,
      z = placement.surfaceCenter.z + placement.frontDir.z * radiusMeters,
    )
  }

  /**
   * Optional debug flat-reference bar placed slightly below the primary controls bar along its
   * local down axis so curved and flat inputs can be compared side-by-side without overlapping.
   */
  fun controlsFlatReference(anchor: PanelPlacement): TiltedPanelPlacement {
    val primary = controls(anchor)
    val offset = SpatialHostConfig.CONTROLS_FLAT_REF_OFFSET_M
    val localUpX = -primary.horizontalFront.x * sin(primary.pitchRad)
    val localUpY = cos(primary.pitchRad)
    val localUpZ = -primary.horizontalFront.z * sin(primary.pitchRad)
    return primary.copy(
      surfaceCenter = Vec3(
        x = primary.surfaceCenter.x - localUpX * offset,
        y = primary.surfaceCenter.y - localUpY * offset,
        z = primary.surfaceCenter.z - localUpZ * offset,
      ),
    )
  }

  /** Keeps the anchor's position and turns its front toward [viewer], when far enough away. */
  fun reaim(anchor: PanelPlacement, viewer: Vec3): PanelPlacement {
    val toX = viewer.x - anchor.position.x
    val toZ = viewer.z - anchor.position.z
    val length = YawFollower.horizontalLength(toX, toZ)
    if (length < SpatialHostConfig.MIN_FACING_DISTANCE_M) return anchor
    return anchor.copy(forwardToViewer = HorizontalDir(toX / length, toZ / length))
  }
}

/**
 * Infie's entrance after sign-in, as a pure function of active (unpaused) time.
 *
 * For [EntranceKind.TUTORIAL], one continuous corkscrew spiral with no stitched phases. The
 * path's shape is a function of a progress `s` in `[0, 1]`, and its timing comes from moving
 * along that shape at a designed speed, so the speed itself is smooth by construction:
 * - She appears as a tiny distant glint ([SpatialHostConfig.ENTRANCE_START_SCALE_FACTOR] of
 *   her size, [SpatialHostConfig.SPIRAL_START_DISTANCE_M] straight ahead), already moving,
 *   fades in over [SpatialHostConfig.INFIE_FADE_S], and grows to full size by
 *   [SpatialHostConfig.ENTRANCE_GROW_END] of the flight.
 * - She corkscrews toward the viewer in big loops across their line of sight that fade as she
 *   nears. Her distance only ever shrinks (never below [SpatialHostConfig.WORKSPACE_DISTANCE_M]
 *   from the nominal head), and from about 3 m she turns leftward around the viewer, one full
 *   turn passing behind them, without ever turning back, gliding to rest on her landing spot
 *   15 degrees left of center. The corkscrew unwinds into that turn; there is no seam, pause,
 *   or change of direction to catch.
 * - A brief settle follows, then the session becomes ready and the first message appears.
 *
 * For [EntranceKind.REPLAY]: Infie is already visible at her landing spot; she glides
 * smoothly to straight ahead, executes a front swirl matching the exact orbit entry
 * tangent velocity, then runs a full 360-degree orbit.
 *
 * Reduced motion skips the fade, growth, and flight: she stands at her landing spot
 * immediately for [SpatialHostConfig.REDUCED_ENTRANCE_S].
 */
internal object InfieEntrance {
  private const val PI_F = 3.1415927f
  private const val SPIRAL_TABLE_STEPS = 20000

  /**
   * Replay orbit, counterclockwise seen from above (toward the viewer's left first): one
   * full turn plus the last 15 degrees to her landing spot left of center, -375 degrees.
   */
  val ORBIT_SWEEP_RAD = -2f * PI_F + SpatialHostConfig.INFIE_LAND_YAW_RAD

  /** The tutorial spiral's turn around the viewer: one full turn ending at her landing yaw. */
  val SPIRAL_SWEEP_RAD = -2f * PI_F + SpatialHostConfig.INFIE_LAND_YAW_RAD

  /** Tangential speed magnitude (m/s) along -right at the replay orbit's entry (o = 0). */
  val ORBIT_ENTRY_SPEED_MPS: Float =
    SpatialHostConfig.WORKSPACE_DISTANCE_M * abs(ORBIT_SWEEP_RAD) *
      SpatialHostConfig.ORBIT_ENTRY_SLOPE / SpatialHostConfig.ORBIT_S

  /** Smootherstep: 0 to 1 with zero first and second derivatives at both ends. */
  fun smoother(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * t * (t * (6f * t - 15f) + 10f)
  }

  private fun smootherD(x: Double): Double {
    val t = x.coerceIn(0.0, 1.0)
    return t * t * t * (t * (6.0 * t - 15.0) + 10.0)
  }

  /**
   * The spiral's shape at progress [s]: (right, up, ahead) meters from the nominal viewer in
   * the anchor's frame, with "up" relative to the anchor's height.
   */
  fun spiralShape(s: Float): Vec3 {
    val p = s.toDouble().coerceIn(0.0, 1.0)
    val turnX = ((p - SpatialHostConfig.SPIRAL_TURN_START) / (1.0 - SpatialHostConfig.SPIRAL_TURN_START)).coerceIn(0.0, 1.0)
    // Starts turning smoothly; still turning (tangentially) as she settles onto her spot.
    val yaw = SPIRAL_SWEEP_RAD * turnX * turnX * turnX * (2.5 - 1.5 * turnX)
    val distance = SpatialHostConfig.WORKSPACE_DISTANCE_M +
      (SpatialHostConfig.SPIRAL_START_DISTANCE_M - SpatialHostConfig.WORKSPACE_DISTANCE_M) *
      Math.pow(1.0 - p, SpatialHostConfig.SPIRAL_DISTANCE_EXPONENT.toDouble())
    val corkX = (p / SpatialHostConfig.SPIRAL_CORKSCREW_END).coerceIn(0.0, 1.0)
    val loop = SpatialHostConfig.SPIRAL_CORKSCREW_RADIUS_M * (1.0 - smootherD(corkX))
    // The spin slows to a stop as the loops fade, so they never tighten into a curl.
    val spin = 2.0 * Math.PI * SpatialHostConfig.SPIRAL_CORKSCREW_LOOPS * corkX * (2.0 - corkX)
    val lift = SpatialHostConfig.SPIRAL_START_LIFT_M * (1.0 - smootherD(p / SpatialHostConfig.SPIRAL_LIFT_END))
    val across = loop * Math.cos(spin)
    val up = lift + SpatialHostConfig.SPIRAL_CORKSCREW_VERTICAL * loop * Math.sin(spin)
    val right = distance * Math.sin(yaw) + across * Math.cos(yaw)
    val ahead = distance * Math.cos(yaw) - across * Math.sin(yaw)
    return Vec3(right.toFloat(), up.toFloat(), ahead.toFloat())
  }

  /** Designed speed (m/s) at progress [s]: brisk far away, gentle near the head, at rest on landing. */
  private fun spiralSpeed(s: Double, distance: Double): Double {
    val near = Math.log(SpatialHostConfig.SPIRAL_NEAR_DISTANCE_M.toDouble())
    val far = Math.log(SpatialHostConfig.SPIRAL_FAR_DISTANCE_M.toDouble())
    val x = (Math.log(distance) - near) / (far - near)
    var v = SpatialHostConfig.SPIRAL_NEAR_SPEED_MPS +
      (SpatialHostConfig.SPIRAL_FAR_SPEED_MPS - SpatialHostConfig.SPIRAL_NEAR_SPEED_MPS) * smootherD(x)
    val startFraction = SpatialHostConfig.SPIRAL_START_SPEED_FRACTION
    v *= startFraction + (1.0 - startFraction) * smootherD(s / SpatialHostConfig.SPIRAL_START_EASE)
    // Comes to rest exactly at landing in finite time (v ~ sqrt(1 - s) at the very end).
    v *= if (s < 1.0) Math.sqrt(1.0 - Math.exp(-(1.0 - s) / SpatialHostConfig.SPIRAL_LANDING_EASE)) else 0.0
    return v
  }

  /** Active seconds at which she reaches progress `i / SPIRAL_TABLE_STEPS`, built once. */
  private val spiralTimes: DoubleArray = DoubleArray(SPIRAL_TABLE_STEPS + 1).also { times ->
    var prev = spiralShape(0f)
    for (i in 1..SPIRAL_TABLE_STEPS) {
      val s = i.toDouble() / SPIRAL_TABLE_STEPS
      val p = spiralShape(s.toFloat())
      val dx = (p.x - prev.x).toDouble()
      val dy = (p.y - prev.y).toDouble()
      val dz = (p.z - prev.z).toDouble()
      val length = Math.sqrt(dx * dx + dy * dy + dz * dz)
      val mid = (i - 0.5) / SPIRAL_TABLE_STEPS
      val midShape = spiralShape(mid.toFloat())
      val midDistance = Math.hypot(midShape.x.toDouble(), midShape.z.toDouble())
      times[i] = times[i - 1] + length / maxOf(spiralSpeed(mid, midDistance), 1e-6)
      prev = p
    }
  }

  /** Whole tutorial flight, from the far glint to landing (about 14.26 s, plus 0.2 s settle). */
  val SPIRAL_FLIGHT_S: Float = spiralTimes[SPIRAL_TABLE_STEPS].toFloat()

  /** Path progress reached after [seconds] of the tutorial flight. */
  fun spiralProgress(seconds: Float): Float {
    val t = seconds.toDouble()
    if (t <= 0.0) return 0f
    if (t >= spiralTimes[SPIRAL_TABLE_STEPS]) return 1f
    var lo = 0
    var hi = SPIRAL_TABLE_STEPS
    while (hi - lo > 1) {
      val mid = (lo + hi) ushr 1
      if (spiralTimes[mid] <= t) lo = mid else hi = mid
    }
    val f = (t - spiralTimes[lo]) / (spiralTimes[hi] - spiralTimes[lo])
    return ((lo + f) / SPIRAL_TABLE_STEPS).toFloat()
  }

  private fun spiralTimeAt(progress: Float): Float {
    val x = progress.coerceIn(0f, 1f) * SPIRAL_TABLE_STEPS
    val lo = x.toInt().coerceAtMost(SPIRAL_TABLE_STEPS - 1)
    val f = x - lo
    return (spiralTimes[lo] + (spiralTimes[lo + 1] - spiralTimes[lo]) * f).toFloat()
  }

  /**
   * When she is circling the viewer: for the tutorial, the moment her spiral starts turning
   * around them (nothing about her motion changes there); for a replay, the orbit's start.
   */
  fun orbitStart(kind: EntranceKind): Float = when (kind) {
    EntranceKind.TUTORIAL -> spiralTimeAt(SpatialHostConfig.SPIRAL_TURN_START)
    EntranceKind.REPLAY -> SpatialHostConfig.REPLAY_GLIDE_S + SpatialHostConfig.REPLAY_SWIRL_S
  }

  fun landedAt(kind: EntranceKind): Float = when (kind) {
    EntranceKind.TUTORIAL -> SPIRAL_FLIGHT_S
    EntranceKind.REPLAY -> orbitStart(kind) + SpatialHostConfig.ORBIT_S
  }

  /**
   * Infie's size relative to [SpatialHostConfig.INFIE_SCALE]: she starts small in the
   * tutorial and grows smoothly to exactly full size. Always 1 for reduced motion, a replay,
   * and after the growth.
   */
  fun scaleFactor(seconds: Float, reducedMotion: Boolean, kind: EntranceKind): Float {
    if (reducedMotion || kind != EntranceKind.TUTORIAL) return 1f
    val grow = seconds / (SPIRAL_FLIGHT_S * SpatialHostConfig.ENTRANCE_GROW_END)
    if (grow >= 1f) return 1f
    val start = SpatialHostConfig.ENTRANCE_START_SCALE_FACTOR
    return start + (1f - start) * smoother(grow)
  }

  /** Convenience aliases for the primary sign-in entrance timeline. */
  val ORBIT_START = orbitStart(EntranceKind.TUTORIAL)
  val LANDED_AT = landedAt(EntranceKind.TUTORIAL)

  fun duration(reducedMotion: Boolean, kind: EntranceKind = EntranceKind.TUTORIAL): Float =
    if (reducedMotion) SpatialHostConfig.REDUCED_ENTRANCE_S else landedAt(kind) + SpatialHostConfig.LAND_SETTLE_S

  /** True when the entrance flies the approach/swirl and the orbit. */
  fun flies(reducedMotion: Boolean): Boolean = !reducedMotion

  fun phase(seconds: Float, reducedMotion: Boolean, kind: EntranceKind): String = when {
    reducedMotion -> "landed"
    seconds >= landedAt(kind) -> "landed"
    kind == EntranceKind.REPLAY && seconds < SpatialHostConfig.REPLAY_GLIDE_S -> "glide"
    seconds < orbitStart(kind) -> if (kind == EntranceKind.TUTORIAL && seconds < SpatialHostConfig.INFIE_FADE_S) "fade-approach" else "swirl"
    else -> "orbit"
  }

  /** Smooth start and stop: zero speed at both ends. */
  fun ease(u: Float): Float {
    val t = u.coerceIn(0f, 1f)
    return 0.5f - 0.5f * cos(PI_F * t)
  }

  /** Cubic Hermite progress g(0)=0, g'(0)=k, g(1)=1, g'(1)=0 for C¹ orbit entry and gentle landing. */
  fun orbitProgress(o: Float): Float {
    val t = o.coerceIn(0f, 1f)
    val k = SpatialHostConfig.ORBIT_ENTRY_SLOPE
    return k * t + (3f - 2f * k) * t * t + (k - 2f) * t * t * t
  }

  /**
   * Where Infie is and which way she looks, [seconds] after sign-in.
   * [liveViewer] is the tracked head position, or null when tracking is lost.
   */
  fun stand(
    seconds: Float,
    reducedMotion: Boolean,
    anchor: PanelPlacement,
    liveViewer: Vec3?,
    kind: EntranceKind,
  ): InfieStand {
    val nominal = StageLayout.nominalViewer(anchor)
    val position = if (!flies(reducedMotion)) {
      StageLayout.infieLanding(anchor).position
    } else {
      keepClearOfHead(path(seconds, anchor, nominal, liveViewer, kind), liveViewer)
    }
    val lookAt = liveViewer ?: nominal
    val toX = lookAt.x - position.x
    val toZ = lookAt.z - position.z
    val length = YawFollower.horizontalLength(toX, toZ)
    return if (length >= SpatialHostConfig.MIN_FACING_DISTANCE_M) {
      InfieStand(position, toX / length, toZ / length)
    } else {
      InfieStand(position, anchor.forwardToViewer.x, anchor.forwardToViewer.z)
    }
  }

  private fun path(
    seconds: Float,
    anchor: PanelPlacement,
    nominal: Vec3,
    liveViewer: Vec3?,
    kind: EntranceKind,
  ): Vec3 {
    val a = anchor.position
    val ahead = HorizontalDir(-anchor.forwardToViewer.x, -anchor.forwardToViewer.z)
    val right = StageLayout.viewerRight(anchor.forwardToViewer)
    val orbitStartSec = orbitStart(kind)
    val landedAtSec = landedAt(kind)

    if (kind == EntranceKind.REPLAY && seconds < SpatialHostConfig.REPLAY_GLIDE_S) {
      val from = StageLayout.infieLanding(anchor).position
      val g = ease(seconds / SpatialHostConfig.REPLAY_GLIDE_S)
      return Vec3(from.x + (a.x - from.x) * g, from.y + (a.y - from.y) * g, from.z + (a.z - from.z) * g)
    }

    if (kind == EntranceKind.TUTORIAL) return spiral(seconds, anchor, nominal, liveViewer)

    if (seconds < orbitStartSec) {
      val phaseStart = SpatialHostConfig.REPLAY_GLIDE_S
      val phaseDuration = SpatialHostConfig.REPLAY_SWIRL_S
      val s = ((seconds - phaseStart) / phaseDuration).coerceIn(0f, 1f)
      val distance = SpatialHostConfig.WORKSPACE_DISTANCE_M
      // f(s) = s * sin(pi*s) * cos(2*pi*s): f(0)=0, f'(0)=0, f(1)=0, f'(1)=-pi -> exact C¹ match into -right orbit.
      val swirlAmp = ORBIT_ENTRY_SPEED_MPS * phaseDuration / PI_F
      val sideways = swirlAmp * s * sin(PI_F * s) * cos(2f * PI_F * s)
      val swirlLift = SpatialHostConfig.SWIRL_LIFT_M * sin(PI_F * s) * sin(2f * PI_F * s)
      return Vec3(
        nominal.x + ahead.x * distance + right.x * sideways,
        a.y + swirlLift,
        nominal.z + ahead.z * distance + right.z * sideways,
      )
    }

    if (seconds >= landedAtSec) return StageLayout.infieLanding(anchor).position

    val o = ((seconds - orbitStartSec) / SpatialHostConfig.ORBIT_S).coerceIn(0f, 1f)
    val prog = orbitProgress(o)
    val sinPi = sin(PI_F * o)
    // sin²(pi*o) has zero derivative at o=0 and o=1, preserving exact C¹ velocity continuity.
    val bulge = sinPi * sinPi
    val distance = SpatialHostConfig.WORKSPACE_DISTANCE_M +
      (SpatialHostConfig.ORBIT_RADIUS_M - SpatialHostConfig.WORKSPACE_DISTANCE_M) * bulge
    val dir = StageLayout.direction(anchor, ORBIT_SWEEP_RAD * prog)
    val center = orbitCenter(nominal, liveViewer, bulge)
    return Vec3(
      center.x + dir.x * distance,
      a.y + SpatialHostConfig.ORBIT_LIFT_M * bulge,
      center.z + dir.z * distance,
    )
  }

  /**
   * The tutorial's single corkscrew spiral at [seconds] (see the class comment), laid out in
   * the anchor's frame around the nominal viewer. While she turns around the viewer, the
   * center eases toward a viewer who stepped aside and back to nominal for the landing.
   */
  private fun spiral(seconds: Float, anchor: PanelPlacement, nominal: Vec3, liveViewer: Vec3?): Vec3 {
    val s = spiralProgress(seconds)
    val shape = spiralShape(s)
    val ahead = HorizontalDir(-anchor.forwardToViewer.x, -anchor.forwardToViewer.z)
    val right = StageLayout.viewerRight(anchor.forwardToViewer)
    val turnX = ((s - SpatialHostConfig.SPIRAL_TURN_START) / (1f - SpatialHostConfig.SPIRAL_TURN_START)).coerceIn(0f, 1f)
    val follow = 64f * turnX * turnX * turnX * (1f - turnX) * (1f - turnX) * (1f - turnX)
    val base = orbitCenter(nominal, liveViewer, follow)
    return Vec3(
      base.x + ahead.x * shape.z + right.x * shape.x,
      anchor.position.y + shape.y,
      base.z + ahead.z * shape.z + right.z * shape.x,
    )
  }

  /** The nominal viewer, eased toward the tracked one mid-orbit, within a limit. */
  private fun orbitCenter(nominal: Vec3, liveViewer: Vec3?, weight: Float): Vec3 {
    if (liveViewer == null) return nominal
    var dx = liveViewer.x - nominal.x
    var dz = liveViewer.z - nominal.z
    val length = YawFollower.horizontalLength(dx, dz)
    val max = SpatialHostConfig.ORBIT_CENTER_FOLLOW_MAX_M
    if (length > max) {
      dx *= max / length
      dz *= max / length
    }
    return Vec3(nominal.x + dx * weight, nominal.y, nominal.z + dz * weight)
  }

  /** Pushes a point out horizontally so it never comes within the head clearance. */
  fun keepClearOfHead(point: Vec3, liveViewer: Vec3?): Vec3 {
    if (liveViewer == null) return point
    val dx = point.x - liveViewer.x
    val dz = point.z - liveViewer.z
    val length = YawFollower.horizontalLength(dx, dz)
    val min = SpatialHostConfig.MIN_HEAD_CLEARANCE_M
    if (length >= min) return point
    if (length < 0.001f) return point
    return Vec3(liveViewer.x + dx / length * min, point.y, liveViewer.z + dz / length * min)
  }
}

/**
 * Decides when a controller A press continues the lesson: only while the lesson's
 * messages are showing, once per rising press edge (never auto-repeating while held),
 * and not twice within the debounce window.
 */
internal class ContinueButtonGate(
  private val debounceSeconds: Float = SpatialHostConfig.CONTINUE_DEBOUNCE_S,
) {
  private var lastAccepted = Float.NEGATIVE_INFINITY
  private var wasPressed = false

  /** Seeds held state on layout/mode changes so holding A across a transition never fires immediately. */
  fun syncPressed(pressed: Boolean) {
    wasPressed = pressed
  }

  fun accept(pressed: Boolean, nowSeconds: Float, lessonShowing: Boolean): Boolean {
    val rising = pressed && !wasPressed
    wasPressed = pressed
    if (!rising || !lessonShowing) return false
    if (nowSeconds - lastAccepted < debounceSeconds) return false
    lastAccepted = nowSeconds
    return true
  }

  /**
   * Debounces a direct tap/poke on the separate controls surface's Continue button against
   * physical controller A without mutating controller A's rising-edge [wasPressed] state.
   */
  fun acceptTap(nowSeconds: Float, lessonShowing: Boolean): Boolean {
    if (!lessonShowing) return false
    if (nowSeconds - lastAccepted < debounceSeconds) return false
    lastAccepted = nowSeconds
    return true
  }
}

/**
 * Infie is her own entity, never a child of the panel and never hittable. She stays
 * on the anchor while the panel turns, so she never drifts across its surface.
 * Her eyes are on her +Z side, so she is aimed with the direction toward the viewer.
 */
internal object InfiePlacementCalculator {
  /** @param front horizontal unit vector from the anchor toward the viewer. */
  fun stand(anchor: Vec3, front: HorizontalDir, bobMeters: Float, viewerPos: Vec3?): InfieStand {
    val position = Vec3(anchor.x, anchor.y + bobMeters, anchor.z)
    var faceX = front.x
    var faceZ = front.z
    if (viewerPos != null) {
      val toX = viewerPos.x - position.x
      val toZ = viewerPos.z - position.z
      val length = YawFollower.horizontalLength(toX, toZ)
      // Only look at the viewer while they stay on the front side of the layout.
      if (length >= SpatialHostConfig.MIN_FACING_DISTANCE_M &&
        (toX * front.x + toZ * front.z) / length > 0f
      ) {
        faceX = toX / length
        faceZ = toZ / length
      }
    }
    return InfieStand(position, faceX, faceZ)
  }

  /** Arguments for Quaternion.fromDirection that put Infie's +Z (her eyes) toward [faceX, faceZ]. */
  fun facingDirection(faceX: Float, faceZ: Float): HorizontalDir = HorizontalDir(faceX, faceZ)

  fun bob(elapsedSeconds: Float, reducedMotion: Boolean): Float {
    if (reducedMotion || elapsedSeconds <= 0f) return 0f
    val phase = (elapsedSeconds % SpatialHostConfig.INFIE_BOB_PERIOD_S) / SpatialHostConfig.INFIE_BOB_PERIOD_S
    // Join the stationary landing with zero position AND velocity, then retain the authored bob.
    val arrival = InfieEntrance.smoother(elapsedSeconds / 0.6f)
    return SpatialHostConfig.INFIE_BOB_AMPLITUDE_M * sin(phase * 2f * PI_F) * arrival
  }

  private const val PI_F = 3.1415927f
}

/**
 * Quest composite glTF materials and pure fade/restoration planner.
 *
 * NEVER call `SceneMaterial.setAlbedoColor` on Infie's GLB materials: in Meta Spatial
 * SDK 0.15.0 `GraphicsHSR::SceneMaterialSetAlbedoColor` replaces `albedoSampler` with a 1x1
 * solid sRGB texture, permanently wiping `Infie_MistOpacity.png` on `GLB_Tail` and
 * squaring/gamma-darkening the diffuse albedo of all four materials.
 *
 * Instead, fade drives shader UBO constants (`albedoFactor`, `emissiveFactor`, and for
 * OPAQUE materials `alphaParams` / `minAlphaAlphaCutoff`) via `SceneMaterial.setAttribute`,
 * preserving `albedoSampler` untouched. `GLB_Tail` is already glTF `BLEND` so its blend,
 * depth-write, sort order, and render order are never modified.
 *
 * Note: Meta Spatial SDK 0.15.0's glTF loader does NOT parse `KHR_materials_emissive_strength`,
 * so exact native emissive constants match raw glTF `emissiveFactor` directly.
 */
internal object InfieMaterials {
  data class Original(
    val name: String,
    val r: Float,
    val g: Float,
    val b: Float,
    val er: Float,
    val eg: Float,
    val eb: Float,
    val translucent: Boolean,
    val alpha: Float = 1f,
  )

  /** Pure, JVM-testable material operation plan for one material at a given opacity. */
  sealed class FadePlan {
    /** Leave native loader state completely untouched (zero writes). */
    data object NoOp : FadePlan()

    data class Apply(
      val albedoFactor: FloatArray,
      val emissiveFactor: FloatArray,
      /** Non-null only for OPAQUE materials (`0f` during fade, `1f` on restore); never set on `GLB_Tail`. */
      val minAlpha: Float?,
      /** Non-null only for OPAQUE materials (`true` = `BlendMode.TRANSLUCENT`, `false` = `BlendMode.OPAQUE`). */
      val opaqueAsTranslucent: Boolean?,
    ) : FadePlan()
  }

  val ORIGINALS = listOf(
    Original("GLB_Eyes", 0.7f, 0.95f, 1f, 0.7f, 0.95f, 1f, translucent = false),
    Original("GLB_Core", 0.026f, 0.658f, 0.521f, 0.01352f, 0.34216f, 0.27092f, translucent = false),
    Original("GLB_Silver", 0.72f, 0.88f, 0.92f, 0.7826f, 0.9565f, 1f, translucent = false),
    Original("GLB_Tail", 0.026f, 0.658f, 0.521f, 0.0156f, 0.3948f, 0.3126f, translucent = true),
  )
  val DETAILS = listOf(
    Original("FX_Mist", 0.16f, 0.83f, 0.76f, 0.12f, 0.69f, 0.66f, true),
    Original("FX_Mist_Pearl", 0.34f, 0.95f, 1f, 0.30f, 0.86f, 1f, true),
    Original("FX_Mist_Smoke", 0.16f, 0.83f, 0.76f, 0.12f, 0.69f, 0.66f, true),
    Original("FX_Glyph", 0.34f, 0.94f, 0.82f, 0.28f, 0.88f, 0.76f, true),
    Original("FX_Glyph_Smoke", 0.34f, 0.94f, 0.82f, 0.28f, 0.88f, 0.76f, true),
    Original("FX_Surge", 0.47f, 0.93f, 1f, 0.46f, 0.94f, 1f, true),
    Original("FX_Surge_Smoke", 0.47f, 0.93f, 1f, 0.46f, 0.94f, 1f, true),
    Original("FX_Compile", 0.13f, 0.92f, 0.85f, 0.12f, 0.84f, 0.80f, true),
    Original("FX_Compile_Smoke", 0.27f, 0.96f, 1f, 0.22f, 0.91f, 1f, true),
    Original("GLB_Rim", 0.026f, 0.658f, 0.521f, 0.0156f, 0.3948f, 0.3126f, true),
    Original("RT_Glyph", 0.30f, 0.95f, 0.82f, 0.31579f, 1f, 0.86316f, false),
    Original("RT_Compile_Cube", 0.01f, 0.50f, 0.42f, 0.009f, 0.45f, 0.378f, false),
    Original("RT_Surge_Arc_Core", 0.68f, 0.99f, 0.96f, 0.68687f, 1f, 0.96970f, true, 0.76f),
    Original("RT_Surge_Filament", 0.18f, 0.90f, 0.84f, 0.198f, 0.99f, 0.924f, true, 0.36f),
    Original("RT_Surge_Vein", 0.92f, 1f, 1f, 0.92f, 1f, 1f, true, 0.92f),
    Original("RT_Surge_Vein_Cyan", 0.14f, 0.94f, 0.88f, 0.14894f, 1f, 0.93617f, true, 0.78f),
    Original("RT_Surge_Spark", 0.38f, 0.96f, 0.92f, 0.39583f, 1f, 0.95833f, true, 0.68f),
  )
  private val BY_NAME = (ORIGINALS + DETAILS).associateBy { it.name }

  fun opacity(spec: Original, host: Float, forms: InfieForms): Float = host * when {
    forms.calm && (spec.name == "GLB_Rim" || spec.name == "GLB_Tail") -> 0f
    spec.name.startsWith("FX_Mist") -> forms.weight(InfieForm.MIST)
    spec.name == "FX_Glyph" || spec.name == "FX_Glyph_Smoke" -> forms.weight(InfieForm.GLYPH)
    spec.name == "FX_Surge" || spec.name == "FX_Surge_Smoke" -> forms.weight(InfieForm.SURGE)
    spec.name == "FX_Compile" || spec.name == "FX_Compile_Smoke" -> forms.weight(InfieForm.COMPILE)
    spec.name.startsWith("RT_Surge_") -> forms.weight(InfieForm.SURGE)
    // Compile's authored translucent underlay. Wait until the voxels have formed.
    spec.name == "GLB_Core" || spec.name == "GLB_Silver" ->
      1f - 0.70f * forms.weight(InfieForm.COMPILE).let { it * it * it }
    else -> 1f
  }

  /**
   * Resolves a live `SceneMesh` material strictly by glTF material name.
   * Never guesses by index on live meshes because native primitive ordering can differ from glTF material order.
   */
  fun specByName(materialName: String?): Original? =
    if (materialName.isNullOrEmpty()) null else BY_NAME[materialName]

  /** Uniform `albedoFactor` vec4 (`rgb` unchanged, alpha scaled by opacity; preserves `albedoSampler`). */
  fun albedoFactor(spec: Original, opacity: Float): FloatArray =
    floatArrayOf(spec.r, spec.g, spec.b, spec.alpha * opacity.coerceIn(0f, 1f))

  /** Uniform `emissiveFactor` vec4 scaled by opacity (raw glTF linear emissive at opacity 1). */
  fun emissiveFactor(spec: Original, opacity: Float): FloatArray {
    val o = opacity.coerceIn(0f, 1f)
    return floatArrayOf(spec.er * o, spec.eg * o, spec.eb * o, 1f)
  }

  /**
   * Plans uniform and blend writes for [spec] at [opacity].
   * - If never touched and already at full opacity (`>= 1f`), returns [FadePlan.NoOp] (zero writes).
   * - While fading (`< 1f`), drives `albedoFactor` and `emissiveFactor`; switches OPAQUE materials
   *   to translucent + `minAlpha = 0f`, leaving `GLB_Tail`'s native blend/depth/order untouched.
   * - Once at `>= 1f` after a fade, restores every material's exact raw glTF uniforms and restores
   *   OPAQUE materials back to `BlendMode.OPAQUE` + `minAlpha = 1f`.
   */
  fun planFade(spec: Original, opacity: Float, previouslyTouched: Boolean): FadePlan {
    val clamped = opacity.coerceIn(0f, 1f)
    if (clamped >= 1f && !previouslyTouched) return FadePlan.NoOp
    val fading = clamped < 1f
    return FadePlan.Apply(
      albedoFactor = albedoFactor(spec, clamped),
      emissiveFactor = emissiveFactor(spec, clamped),
      minAlpha = if (spec.translucent) null else if (fading) 0f else 1f,
      opaqueAsTranslucent = if (spec.translucent) null else fading,
    )
  }

  /**
   * Safe fallback scale when uniform fade attributes are unavailable on the runtime mesh:
   * ramps smoothly from `INFIE_SCALE * 0.25` to `INFIE_SCALE` during entrance and always
   * restores exact `INFIE_SCALE` once `opacity >= 1f` or outside entrance.
   */
  fun fallbackScale(opacity: Float, fallbackFadeActive: Boolean): Float {
    if (!fallbackFadeActive) return SpatialHostConfig.INFIE_SCALE
    val clamped = opacity.coerceIn(0f, 1f)
    if (clamped >= 1f) return SpatialHostConfig.INFIE_SCALE
    val minF = SpatialHostConfig.INFIE_FALLBACK_MIN_SCALE_FACTOR
    return SpatialHostConfig.INFIE_SCALE * (minF + (1f - minF) * clamped)
  }
}

/** Unit quaternion in the SDK's w,x,y,z order; pure math keeps the mist tests off JNI. */
internal data class MistRotation(val w: Float, val x: Float, val y: Float, val z: Float) {
  fun inverse() = MistRotation(w, -x, -y, -z)

  operator fun times(b: MistRotation) = MistRotation(
    w * b.w - x * b.x - y * b.y - z * b.z,
    w * b.x + x * b.w + y * b.z - z * b.y,
    w * b.y - x * b.z + y * b.w + z * b.x,
    w * b.z + x * b.y - y * b.x + z * b.w,
  )

  fun rotate(v: Vec3): Vec3 {
    val tx = 2f * (y * v.z - z * v.y)
    val ty = 2f * (z * v.x - x * v.z)
    val tz = 2f * (x * v.y - y * v.x)
    return Vec3(v.x + w * tx + y * tz - z * ty, v.y + w * ty + z * tx - x * tz, v.z + w * tz + x * ty - y * tx)
  }

  companion object {
    val IDENTITY = MistRotation(1f, 0f, 0f, 0f)
  }
}

/**
 * Secondary motion for a shared skinned trail under the animated tail pivot.
 * The original wisp morphs and animated Tail_Control parent remain authored.
 *
 * The input is the rendered attachment's world position, with the active dt that placed
 * it. Staggered, exact critically damped responses lag opposite its measured velocity.
 * World-space state survives Infie's facing changes; only a deliberate layout reframe
 * rotates it. Teleports/reacquisition rebase the sample, never create a capped impulse.
 */
internal class InfieMistMotion {
  data class Frame(val placementEpoch: Long, val forward: HorizontalDir, val tracked: Boolean)

  private var previousPosition: Vec3? = null
  private var previousFrame: Frame? = null
  private val lag = Array(5) { ZERO }
  private val rate = Array(lag.size) { ZERO }
  private val offsets = FloatArray(NODE_NAMES.size * 3)
  private var phase = 0f
  private var calm = false
  var speedMps = 0f
    private set
  val isAtRest: Boolean get() = lag.all { it == ZERO } && rate.all { it == ZERO }

  /** Match a restored authored mesh after losing its live parent matrix. */
  fun reset() {
    previousPosition = null
    previousFrame = null
    phase = 0f
    speedMps = 0f
    for (i in lag.indices) { lag[i] = ZERO; rate[i] = ZERO }
  }

  fun step(position: Vec3, dtSeconds: Float, frame: Frame, reducedMotion: Boolean, resetSample: Boolean = false) {
    calm = reducedMotion
    val old = previousFrame
    val reframe = old != null && old.placementEpoch != frame.placementEpoch
    if (reframe) {
      val angle = atan2(frame.forward.x, frame.forward.z) - atan2(old!!.forward.x, old.forward.z)
      val c = cos(angle)
      val s = sin(angle)
      fun turn(v: Vec3) = Vec3(c * v.x + s * v.z, v.y, -s * v.x + c * v.z)
      for (i in lag.indices) { lag[i] = turn(lag[i]); rate[i] = turn(rate[i]) }
    }
    if (resetSample || reframe || old?.tracked != frame.tracked) previousPosition = null
    previousFrame = frame
    speedMps = 0f
    if (!position.x.isFinite() || !position.y.isFinite() || !position.z.isFinite()) {
      previousPosition = null
      return
    }
    if (reducedMotion) {
      for (i in lag.indices) { lag[i] = ZERO; rate[i] = ZERO }
      previousPosition = position
      return
    }
    val before = previousPosition
    previousPosition = position
    if (!dtSeconds.isFinite() || dtSeconds <= 0f || before == null) return
    val dt = dtSeconds.coerceAtMost(0.1f)
    val velocity = Vec3((position.x - before.x) / dt, (position.y - before.y) / dt, (position.z - before.z) / dt)
    val speed = length(velocity)
    // More than the designed flight plus animation can produce: discard a tracking/layout jump.
    if (!speed.isFinite() || speed > DISCONTINUITY_SPEED_MPS) return
    phase = (phase + dt * 1.0471976f) % 12.566371f
    speedMps = speed
    val target = if (speed < IDLE_DEADBAND_MPS) ZERO else Vec3(-velocity.x, -velocity.y, -velocity.z)
    for (i in lag.indices) {
      val omega = 9f - 1.15f * i
      val decay = kotlin.math.exp(-omega * dt)
      fun axis(value: Float, derivative: Float, goal: Float): Pair<Float, Float> {
        val change = value - goal
        val transient = (derivative + omega * change) * dt
        return Pair(goal + (change + transient) * decay, (derivative - omega * transient) * decay)
      }
      val (x, dx) = axis(lag[i].x, rate[i].x, target.x)
      val (y, dy) = axis(lag[i].y, rate[i].y, target.y)
      val (z, dz) = axis(lag[i].z, rate[i].z, target.z)
      lag[i] = Vec3(x, y, z)
      rate[i] = Vec3(dx, dy, dz)
      if (target == ZERO && length(lag[i]) < 0.001f && length(rate[i]) < 0.003f) {
        lag[i] = ZERO
        rate[i] = ZERO
      }
    }
  }

  /**
   * The five damped directions describe tangents down one plume. Integrate the
   * tangents along its length, pinning the neck and letting the tip follow last.
   * Each skin joint translates from its rest position in Tail_Control space.
   * All form decorations use the same weights, including between joints.
   */
  fun translations(worldToParent: MistRotation): FloatArray {
    if (calm) return offsets.apply { fill(0f) }
    val directions = Array(lag.size) { i ->
      rotationForLag(worldToParent.rotate(lag[i])).rotate(Vec3(0f, -1f, 0f))
    }
    val spacing = LENGTH / SEGMENTS
    var x = 0f
    var y = 0f
    var z = 0f
    for (i in 1..SEGMENTS) {
      val t = i.toFloat() / SEGMENTS
      val sample = (i - 0.5f) * lag.lastIndex / SEGMENTS
      val j = sample.toInt()
      val mix = sample - j
      val a = directions[j]
      val b = directions[j + 1]
      val speed = length(lag[j]) * (1f - mix) + length(lag[j + 1]) * mix
      val bend = minOf(1f, t * 1.65f)
      val stretch = minOf(0.42f, speed * 0.22f) * bend
      x += spacing * (a.x + (b.x - a.x) * mix) * bend * (1f + stretch)
      z += spacing * (a.z + (b.z - a.z) * mix) * bend * (1f + stretch)
      y += spacing * ((1f + a.y + (b.y - a.y) * mix) * bend - stretch)
      // Two slow travelling waves, in quadrature across the depth of the smoke.
      val wave = 9.4f * t - phase
      val envelope = t * t * (3f - 2f * t)
      offsets[i * 3] = x + envelope * (0.39f * sin(wave) + 0.095f * sin(15f * t - 1.5f * phase))
      offsets[i * 3 + 1] = y + 0.055f * envelope * cos(wave)
      offsets[i * 3 + 2] = z + 0.18f * envelope * cos(wave)
    }
    return offsets
  }

  // Each character has a single transform so the smoke can bend underneath
  // without shearing its counter or stem. Three streams wrap at zero size.
  private val digits = FloatArray(BIT_NAMES.size * 6)
  fun binaryTransforms(): FloatArray {
    val cycles = phase / 12.566371f
    for (i in BIT_NAMES.indices) {
      val column = i % 3 - 1
      val t = ((i / 3) * 0.2f + (column + 1) * 0.073f + cycles * (4 + column)) % 1f
      val depth = 0.26f + t * 2.19f
      val sample = depth * SEGMENTS / LENGTH
      val j = sample.toInt()
      val f = sample - j
      val k = i * 6
      for (axis in 0..2) {
        val a = j * 3 + axis
        digits[k + axis] = offsets[a] * (1f - f) + offsets[a + 3] * f
      }
      digits[k] += column * (0.41f - 0.24f * t) + 0.055f * sin(8f * t + column)
      digits[k + 1] -= depth
      digits[k + 2] += 0.34f + 0.08f * cos(7f * t + column)
      val envelope = minOf(1f, t * 7f, (1f - t) * 4f)
      val size = envelope * envelope * (3f - 2f * envelope) * (1.1f - 0.3f * t)
      digits.fill(maxOf(InfieForms.HIDDEN, size), k + 3, k + 6)
    }
    return digits
  }

  companion object {
    val BIT_NAMES = List(15) { "Bit_$it" }
    const val SEGMENTS = 16
    const val LENGTH = 2.8f
    const val PARENT_NAME = "Tail_Control"
    val NODE_NAMES = List(SEGMENTS + 1) { "Smoke_$it" }
    // Measured full Idle pivot <=0.0121m/s, plus host bob <=0.0063m/s at the original scale.
    const val IDLE_DEADBAND_MPS = 0.04f
    const val DISCONTINUITY_SPEED_MPS = 3.5f
    const val MAX_TILT_RAD = 0.6981317f // 40 degrees; no swing through the core.
    private val ZERO = Vec3(0f, 0f, 0f)
    fun length(v: Vec3): Float = sqrt(v.x * v.x + v.y * v.y + v.z * v.z)

    /**
     * Parent-local -Y is the authored hanging axis, not world gravity. Perpendicular lag
     * supplies a stable direction; signed axial lag changes inclination. Pure axial motion
     * stays hanging (stretch follows speed without turning up through the core).
     */
    fun rotationForLag(localLag: Vec3): MistRotation {
      val horizontal = sqrt(localLag.x * localLag.x + localLag.z * localLag.z)
      if (horizontal < 1e-6f) return MistRotation.IDENTITY
      val down = maxOf(0.5f, 1f - 0.35f * localLag.y)
      val angle = atan2(0.5f * horizontal, down).coerceAtMost(MAX_TILT_RAD)
      val halfSin = sin(angle / 2f) / horizontal
      return MistRotation(cos(angle / 2f), -localLag.z * halfSin, 0f, localLag.x * halfSin)
    }
  }
}

internal class YawFollower(
  private val startThresholdRad: Float = SpatialHostConfig.YAW_START_THRESHOLD_RAD,
  private val settleThresholdRad: Float = SpatialHostConfig.YAW_SETTLE_THRESHOLD_RAD,
  private val maxRadiansPerSecond: Float = SpatialHostConfig.YAW_MAX_RADIANS_PER_SECOND,
) {
  var isFollowing: Boolean = false
    private set

  fun reset() {
    isFollowing = false
  }

  fun stepDirection(
    forwardX: Float,
    forwardZ: Float,
    toViewerX: Float,
    toViewerZ: Float,
    dtSeconds: Float,
  ): HorizontalDir? {
    if (dtSeconds <= 0f) return null
    val forwardLength = horizontalLength(forwardX, forwardZ)
    if (forwardLength < 0.001f) return null
    val currentX = forwardX / forwardLength
    val currentZ = forwardZ / forwardLength
    val toLength = horizontalLength(toViewerX, toViewerZ)
    if (toLength < SpatialHostConfig.MIN_FACING_DISTANCE_M) return null
    val targetX = toViewerX / toLength
    val targetZ = toViewerZ / toLength
    val dot = (currentX * targetX + currentZ * targetZ).coerceIn(-1f, 1f)
    val cross = currentX * targetZ - currentZ * targetX
    val signed = atan2(cross, dot)
    if (!isFollowing) {
      if (abs(signed) <= startThresholdRad) return null
      isFollowing = true
    } else if (abs(signed) <= settleThresholdRad) {
      isFollowing = false
      return null
    }
    val maxStep = maxRadiansPerSecond * dtSeconds
    val step = signed.coerceIn(-maxStep, maxStep)
    val steppedX = currentX * cos(step) - currentZ * sin(step)
    val steppedZ = currentX * sin(step) + currentZ * cos(step)
    val nextLen = horizontalLength(steppedX, steppedZ)
    if (nextLen < 0.001f) return null
    val normX = steppedX / nextLen
    val normZ = steppedZ / nextLen
    val remaining = abs(signed - step)
    if (remaining <= settleThresholdRad) {
      isFollowing = false
    }
    return HorizontalDir(normX, normZ)
  }

  companion object {
    fun horizontalLength(x: Float, z: Float): Float = sqrt(x * x + z * z)
  }
}

internal enum class InputSourceKind {
  CONTROLLER,
  HAND,
  OTHER,
}

internal data class PanelDispatchAction(
  val allow: Boolean,
  val changedButtons: Int,
  val buttonState: Int,
  val releasePreviousSourceId: Long? = null,
  val resetDelegateBeforeDispatch: Boolean = false,
  val stopCurrentSourceBeforeDispatch: Boolean = false,
  val forwardHoverToPanelHandle: Long? = null,
  val phantomTriggerCleared: Boolean = false,
  val suppressedControllerButtonA: Boolean = false,
  val synthesizedPokeTransition: Boolean = false,
)

internal data class PointerLifecycleEffect(
  val cancelSourceId: Long? = null,
  val clearSceneFocusIfNoOtherSelect: Boolean = false,
)

internal data class PanelVisibilityEffect(
  val releasedSourceIds: List<Long>,
  val sourcesToClearSceneFocus: List<Long>,
)

/**
 * Pure input-arbitration state machine shielding Meta Spatial SDK 0.15.0 `PanelInputListener`
 * and `IsdkSystem` from:
 * 1) Right-hand index pinch (`ButtonA` from `HandsHSR`) being dropped while physical controller `A`
 *    still advances Meet Infie without clicking panel UI;
 * 2) `IsdkSystem.controllerUseCountMap.selectCount` sticking after `PointerEventType.Cancel` or
 *    panel hides, causing phantom `ButtonTriggerR/L` (`changedButtons == 0`) injection and stuck
 *    `Scene.lastFocusedSceneObject_` redirects across panels; and
 * 3) Stale single-owner `lockedInputEntity_` / `hoveringEntity_` locks on one panel (e.g.
 *    `PROJECTS`) permanently blocking the other hand or physical controllers.
 */
internal class PanelInputArbiterLogic {
  private data class PanelSlot(
    var visible: Boolean = false,
    var allowControllerButtonA: Boolean = false,
    var lockedSourceId: Long? = null,
    var hoveredSourceId: Long? = null,
    var hoveredSourceKind: InputSourceKind = InputSourceKind.OTHER,
    var lastEventMs: Long = 0L,
  )

  private val panels = mutableMapOf<Long, PanelSlot>()
  private val activeSelects = mutableMapOf<Long, MutableSet<Long>>()
  private val selectStartedWithHardware = mutableMapOf<Pair<Long, Long>, Boolean>()
  private val activeHovers = mutableMapOf<Long, MutableSet<Long>>()
  private val sourceHardwarePressed = mutableMapOf<Long, Boolean>()
  private val sourceTriggerBits = mutableMapOf<Long, Int>()

  fun registerPanel(
    panelHandle: Long,
    visible: Boolean,
    allowControllerButtonA: Boolean,
  ) {
    val slot = panels.getOrPut(panelHandle) { PanelSlot() }
    slot.visible = visible
    slot.allowControllerButtonA = allowControllerButtonA
  }

  fun updateHardwareState(sourceId: Long, clickHardwarePressed: Boolean) {
    sourceHardwarePressed[sourceId] = clickHardwarePressed
    if (!clickHardwarePressed) {
      val toClear = selectStartedWithHardware.entries
        .filter { (key, startedWithHw) -> key.second == sourceId && startedWithHw }
        .map { it.key }
      for (key in toClear) {
        selectStartedWithHardware.remove(key)
        activeSelects[sourceId]?.remove(key.first)
      }
    }
  }

  fun onPointerEvent(
    panelHandle: Long,
    sourceId: Long,
    eventType: Int,
    handTriggerBit: Int = 0,
  ): PointerLifecycleEffect {
    if (handTriggerBit != 0) {
      sourceTriggerBits[sourceId] = handTriggerBit
    }
    return when (eventType) {
      POINTER_HOVER -> {
        activeHovers.getOrPut(sourceId) { mutableSetOf() }.add(panelHandle)
        PointerLifecycleEffect()
      }
      POINTER_UNHOVER -> {
        activeHovers[sourceId]?.remove(panelHandle)
        PointerLifecycleEffect()
      }
      POINTER_SELECT -> {
        activeSelects.getOrPut(sourceId) { mutableSetOf() }.add(panelHandle)
        selectStartedWithHardware[panelHandle to sourceId] = sourceHardwarePressed[sourceId] == true
        PointerLifecycleEffect()
      }
      POINTER_UNSELECT -> {
        activeSelects[sourceId]?.remove(panelHandle)
        selectStartedWithHardware.remove(panelHandle to sourceId)
        PointerLifecycleEffect()
      }
      POINTER_CANCEL -> {
        activeSelects[sourceId]?.remove(panelHandle)
        selectStartedWithHardware.remove(panelHandle to sourceId)
        activeHovers[sourceId]?.remove(panelHandle)
        val slot = panels[panelHandle]
        val wasOwner = slot != null &&
          (slot.lockedSourceId == sourceId || slot.hoveredSourceId == sourceId)
        if (slot != null) {
          if (slot.lockedSourceId == sourceId) slot.lockedSourceId = null
          if (slot.hoveredSourceId == sourceId) slot.hoveredSourceId = null
        }
        PointerLifecycleEffect(
          cancelSourceId = if (wasOwner) sourceId else null,
          clearSceneFocusIfNoOtherSelect = activeSelects[sourceId].isNullOrEmpty(),
        )
      }
      else -> PointerLifecycleEffect()
    }
  }

  fun onPanelVisibilityChanged(panelHandle: Long, visible: Boolean): PanelVisibilityEffect {
    val slot = panels.getOrPut(panelHandle) { PanelSlot() }
    val wasVisible = slot.visible
    slot.visible = visible
    if (visible || !wasVisible) {
      return PanelVisibilityEffect(emptyList(), emptyList())
    }
    val released = linkedSetOf<Long>()
    slot.lockedSourceId?.let { released.add(it) }
    slot.hoveredSourceId?.let { released.add(it) }
    slot.lockedSourceId = null
    slot.hoveredSourceId = null
    for ((sourceId, panelSet) in activeSelects) {
      if (panelSet.remove(panelHandle)) {
        selectStartedWithHardware.remove(panelHandle to sourceId)
        released.add(sourceId)
      }
    }
    for ((_, panelSet) in activeHovers) {
      panelSet.remove(panelHandle)
    }
    val clearScene = released.filter { src -> activeSelects[src].isNullOrEmpty() }
    return PanelVisibilityEffect(released.toList(), clearScene)
  }

  fun onSourceInactive(sourceId: Long): List<Long> {
    activeSelects.remove(sourceId)
    activeHovers.remove(sourceId)
    sourceHardwarePressed.remove(sourceId)
    sourceTriggerBits.remove(sourceId)
    selectStartedWithHardware.keys.removeAll { it.second == sourceId }
    val affected = mutableListOf<Long>()
    for ((handle, slot) in panels) {
      if (slot.lockedSourceId == sourceId || slot.hoveredSourceId == sourceId) {
        if (slot.lockedSourceId == sourceId) slot.lockedSourceId = null
        if (slot.hoveredSourceId == sourceId) slot.hoveredSourceId = null
        affected.add(handle)
      }
    }
    return affected
  }

  fun evaluateDispatch(
    receiverPanelHandle: Long,
    hitPanelHandle: Long,
    sourceId: Long,
    sourceKind: InputSourceKind,
    changedButtons: Int,
    buttonState: Int,
    hardwareButtonState: Int,
    clickButtonsMask: Int,
    buttonABit: Int,
    handTriggerMask: Int,
    nowMs: Long,
  ): PanelDispatchAction {
    val receiverSlot = panels.getOrPut(receiverPanelHandle) { PanelSlot(visible = true) }
    val hwClickPressed = (hardwareButtonState and clickButtonsMask) != 0
    updateHardwareState(sourceId, hwClickPressed)

    var effectiveChanged = changedButtons
    var effectiveState = buttonState
    var suppressedControllerButtonA = false

    // Keep physical controller A reserved for Meet Infie "Continue" while letting Hand index-pinch A click panels.
    if (sourceKind == InputSourceKind.CONTROLLER && !receiverSlot.allowControllerButtonA) {
      if (((effectiveChanged or effectiveState) and buttonABit) != 0) {
        suppressedControllerButtonA = true
      }
      val mask = buttonABit.inv()
      effectiveChanged = effectiveChanged and mask
      effectiveState = effectiveState and mask
    }

    val panelHasGenuineSelect = activeSelects[sourceId]?.contains(receiverPanelHandle) == true
    val resolvedHandTriggerBit = (effectiveState and handTriggerMask)
      .takeIf { it != 0 && (it and (it - 1)) == 0 }
      ?: sourceTriggerBits[sourceId]
      ?: 0
    val hasPhantomTrigger = sourceKind == InputSourceKind.HAND &&
      effectiveChanged == 0 &&
      (effectiveState and handTriggerMask) != 0 &&
      !hwClickPressed &&
      !panelHasGenuineSelect

    // Scene.onInput sends down==0 && state!=0 hits on another panel back to lastFocusedSceneObject_.
    if (hitPanelHandle != 0L && receiverPanelHandle != hitPanelHandle) {
      val receiverHoldsDrag = receiverSlot.visible &&
        receiverSlot.lockedSourceId == sourceId &&
        (hwClickPressed || panelHasGenuineSelect)
      if (!receiverHoldsDrag) {
        val hadOwner = receiverSlot.lockedSourceId == sourceId || receiverSlot.hoveredSourceId == sourceId
        if (receiverSlot.lockedSourceId == sourceId) receiverSlot.lockedSourceId = null
        if (receiverSlot.hoveredSourceId == sourceId) receiverSlot.hoveredSourceId = null
        val hitVisible = panels[hitPanelHandle]?.visible == true
        return PanelDispatchAction(
          allow = false,
          changedButtons = 0,
          buttonState = 0,
          stopCurrentSourceBeforeDispatch = hadOwner,
          resetDelegateBeforeDispatch = hadOwner,
          forwardHoverToPanelHandle = if (hitVisible) hitPanelHandle else null,
          phantomTriggerCleared = hasPhantomTrigger,
          suppressedControllerButtonA = suppressedControllerButtonA,
        )
      }
    }

    if (!receiverSlot.visible) {
      val hadOwner = receiverSlot.lockedSourceId == sourceId || receiverSlot.hoveredSourceId == sourceId
      if (receiverSlot.lockedSourceId == sourceId) receiverSlot.lockedSourceId = null
      if (receiverSlot.hoveredSourceId == sourceId) receiverSlot.hoveredSourceId = null
      return PanelDispatchAction(
        allow = false,
        changedButtons = 0,
        buttonState = 0,
        stopCurrentSourceBeforeDispatch = hadOwner,
        resetDelegateBeforeDispatch = hadOwner,
        phantomTriggerCleared = hasPhantomTrigger,
        suppressedControllerButtonA = suppressedControllerButtonA,
      )
    }

    // Recover direct hand poke Select/Unselect edges when IsdkSystem leaks selectCount >= 1
    // (emitting changedButtons == 0) or Scene.onInput drops/redirects them.
    var synthesizedPokeTransition = false
    val isSynthesizedPress = sourceKind == InputSourceKind.HAND &&
      !hwClickPressed &&
      panelHasGenuineSelect &&
      receiverSlot.lockedSourceId != sourceId &&
      (effectiveChanged and clickButtonsMask) == 0 &&
      resolvedHandTriggerBit != 0
    val isSynthesizedRelease = sourceKind == InputSourceKind.HAND &&
      !hwClickPressed &&
      !panelHasGenuineSelect &&
      receiverSlot.lockedSourceId == sourceId &&
      (effectiveChanged and clickButtonsMask) == 0 &&
      resolvedHandTriggerBit != 0

    if (isSynthesizedPress) {
      effectiveChanged = effectiveChanged or resolvedHandTriggerBit
      effectiveState = effectiveState or resolvedHandTriggerBit
      synthesizedPokeTransition = true
    } else if (isSynthesizedRelease) {
      effectiveChanged = effectiveChanged or resolvedHandTriggerBit
      effectiveState = effectiveState and handTriggerMask.inv()
      synthesizedPokeTransition = true
    } else if (
      sourceKind == InputSourceKind.HAND &&
      !hwClickPressed &&
      panelHasGenuineSelect &&
      receiverSlot.lockedSourceId == sourceId &&
      (effectiveState and clickButtonsMask) == 0 &&
      resolvedHandTriggerBit != 0
    ) {
      effectiveState = effectiveState or resolvedHandTriggerBit
    } else if (hasPhantomTrigger) {
      effectiveState = effectiveState and handTriggerMask.inv()
    }

    val isPressedAfterSanitize = (effectiveState and clickButtonsMask) != 0
    val isFreshPress = (effectiveChanged and effectiveState and clickButtonsMask) != 0
    val elapsedSinceLastMs = (nowMs - receiverSlot.lastEventMs).coerceAtLeast(0L)

    var stopCurrent = false
    if (hasPhantomTrigger && !isSynthesizedRelease && receiverSlot.lockedSourceId == sourceId) {
      receiverSlot.lockedSourceId = null
      stopCurrent = true
    }

    var releasePrevId: Long? = null
    var resetDelegate = false

    val prevLocked = receiverSlot.lockedSourceId
    if (prevLocked != null && prevLocked != sourceId) {
      val prevStillActive = activeSelects[prevLocked]?.contains(receiverPanelHandle) == true ||
        sourceHardwarePressed[prevLocked] == true
      if (isFreshPress || !prevStillActive || elapsedSinceLastMs >= STALE_LOCK_RELEASE_MS) {
        releasePrevId = prevLocked
        resetDelegate = true
        receiverSlot.lockedSourceId = null
        if (receiverSlot.hoveredSourceId == prevLocked) {
          receiverSlot.hoveredSourceId = null
        }
      } else {
        return PanelDispatchAction(
          allow = false,
          changedButtons = effectiveChanged,
          buttonState = effectiveState,
          phantomTriggerCleared = hasPhantomTrigger,
          suppressedControllerButtonA = suppressedControllerButtonA,
        )
      }
    } else if (prevLocked == null) {
      val prevHovered = receiverSlot.hoveredSourceId
      if (prevHovered != null && prevHovered != sourceId) {
        val prevStillHovering = activeHovers[prevHovered]?.contains(receiverPanelHandle) == true
        val kindSwitched = sourceKind != receiverSlot.hoveredSourceKind &&
          elapsedSinceLastMs >= SOURCE_KIND_SWITCH_MS
        if (isFreshPress || !prevStillHovering || kindSwitched || elapsedSinceLastMs >= STALE_HOVER_RELEASE_MS) {
          releasePrevId = prevHovered
          resetDelegate = true
          receiverSlot.hoveredSourceId = null
        } else {
          return PanelDispatchAction(
            allow = false,
            changedButtons = effectiveChanged,
            buttonState = effectiveState,
            phantomTriggerCleared = hasPhantomTrigger,
            suppressedControllerButtonA = suppressedControllerButtonA,
          )
        }
      }
    }

    receiverSlot.hoveredSourceId = sourceId
    receiverSlot.hoveredSourceKind = sourceKind
    receiverSlot.lockedSourceId = if (isPressedAfterSanitize) sourceId else null
    receiverSlot.lastEventMs = nowMs

    return PanelDispatchAction(
      allow = true,
      changedButtons = effectiveChanged,
      buttonState = effectiveState,
      releasePreviousSourceId = releasePrevId,
      resetDelegateBeforeDispatch = resetDelegate,
      stopCurrentSourceBeforeDispatch = stopCurrent,
      phantomTriggerCleared = hasPhantomTrigger,
      suppressedControllerButtonA = suppressedControllerButtonA,
      synthesizedPokeTransition = synthesizedPokeTransition,
    )
  }

  fun onStopInput(panelHandle: Long, sourceId: Long) {
    val slot = panels[panelHandle] ?: return
    if (slot.lockedSourceId == sourceId) slot.lockedSourceId = null
    if (slot.hoveredSourceId == sourceId) slot.hoveredSourceId = null
    activeSelects[sourceId]?.remove(panelHandle)
    selectStartedWithHardware.remove(panelHandle to sourceId)
  }

  fun hasAnyGenuineSelect(sourceId: Long): Boolean = !activeSelects[sourceId].isNullOrEmpty()

  fun activeSelectCount(sourceId: Long): Int = activeSelects[sourceId]?.size ?: 0

  fun isPanelIdle(panelHandle: Long): Boolean {
    val slot = panels[panelHandle] ?: return true
    return slot.lockedSourceId == null && slot.hoveredSourceId == null
  }

  companion object {
    const val POINTER_HOVER = 0
    const val POINTER_UNHOVER = 1
    const val POINTER_SELECT = 2
    const val POINTER_UNSELECT = 3
    const val POINTER_CANCEL = 5
    const val STALE_HOVER_RELEASE_MS = 250L
    const val STALE_LOCK_RELEASE_MS = 1200L
    const val SOURCE_KIND_SWITCH_MS = 50L
  }
}
