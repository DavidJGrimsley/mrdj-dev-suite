package com.mrdj.i2companion

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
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
  const val INFIE_MODEL_URI = "infie/infie-mist.glb"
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
  /** Unified floating surface slot for both Meet Infie and Home, right of Infie. */
  const val EXPERIENCE_YAW_RAD = 0.3141593f // 18 degrees right
  const val MESSAGES_YAW_RAD = EXPERIENCE_YAW_RAD
  const val HOME_PANEL_YAW_RAD = EXPERIENCE_YAW_RAD
  /** Unified floating surface: transparent, same size across tutorial and Home (controls sit on their own curved bar). */
  const val MESSAGES_WIDTH_M = 0.58f
  const val MESSAGES_HEIGHT_M = 0.46f
  /**
   * Independent centered, low-FOV, subtly curved, tap-friendly control bar.
   * 0.56 m arc on a 0.80 m radius gives a 40.1 deg concave sweep (~4.85 cm curve depth),
   * pitched 24 deg upward toward the viewer at comfortable direct hand-poke reach (0.50 m).
   * At 1000 dp/m, 1 CSS px equals 1.0 mm (560 x 94 CSS px; 840 x 141 backing px at 1.5x).
   */
  const val CONTROLS_WIDTH_M = 0.56f
  const val CONTROLS_HEIGHT_M = 0.094f
  const val CONTROLS_RADIUS_M = 0.80f
  const val CONTROLS_DP_PER_M = 1000f
  const val CONTROLS_RESOLUTION_SCALE = 1.5f
  const val CONTROLS_DISTANCE_M = 0.50f
  const val CONTROLS_BELOW_EYE_M = 0.30f
  const val CONTROLS_PITCH_RAD = 0.41887903f // 24 degrees tilted upward toward viewer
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
  /** Infie fades in smoothly from far away while beginning her swirling approach. */
  const val ENTRANCE_START_DISTANCE_M = 5.0f
  const val ENTRANCE_START_LIFT_M = 0.25f
  const val INFIE_FADE_S = 1.0f
  /** Duration of the far-away swirling approach into orbit entry (TUTORIAL). */
  const val APPROACH_S = 2.4f
  /** Replay glide from her landing spot to straight ahead, then front swirl into orbit. */
  const val REPLAY_GLIDE_S = 0.6f
  const val REPLAY_SWIRL_S = 1.4f
  const val SWIRL_LIFT_M = 0.07f
  /**
   * Shortened magical full 360-degree turn around the viewer and on to her landing spot
   * left of center (-375 degrees total), joined C¹ continuously from the swirling approach.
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

/** What is on screen. The activity applies it to the entities on the system thread. */
internal enum class HostLayout {
  /** The main panel shows sign-in; Infie is hidden. */
  SIGN_IN,
  /** Every panel is hidden while Infie arrives. */
  ENTRANCE,
  /** The lesson's floating messages beside Infie, with centered curved controls below. */
  LESSON,
  /** Seamless Home conversation beside Infie, with centered curved controls below. */
  HOME;

  val showsMessages: Boolean get() = this == LESSON || this == HOME
  val showsControls: Boolean get() = this == LESSON || this == HOME

  companion object {
    fun of(stage: SessionStage, lessonMode: Boolean): HostLayout = when (stage) {
      SessionStage.SIGN_IN -> SIGN_IN
      SessionStage.ENTRANCE -> ENTRANCE
      SessionStage.READY -> if (lessonMode) LESSON else HOME
    }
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

/**
 * Ordered Meet Infie lesson, mirrored by the panel's meetInfie.ts.
 * Back is only permitted before the live chat step ("teach" and "targeting").
 */
internal object MeetInfieSteps {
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
  const val TARGETING_LINE = "Point at the glowing button and select it. A controller ray, a pinch, or a tap all work."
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
  var stepId: String = MeetInfieSteps.FIRST
    private set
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

  /** Defaults to the largest session and experience objects so the cap holds for every state. */
  fun snapshotJson(
    experience: JSONObject = MeetInfieState.LARGEST_EXPERIENCE,
    session: JSONObject = HostSession.LARGEST_SESSION,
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
      .put("context", JSONObject().put("depth", "home"))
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

/**
 * Pose and geometry for a concave cylindrical panel (`CylinderShapeOptions`).
 *
 * Spatial SDK `makeCylinderSurface` and ISDK `CurvedPanelCompositeSurface` place the
 * cylinder axis at local `(0, 0, 0)` and the concave arc midpoint (`u = 0.5`) at local
 * `(0, 0, +R)` facing inward along local `-Z`. Therefore, to position the visible &
 * pokeable arc midpoint at [surfaceCenter] facing [frontDir], the entity's transform
 * origin must sit at `entityOrigin = surfaceCenter + frontDir * radiusMeters`.
 */
internal data class CurvedPanelPlacement(
  val surfaceCenter: Vec3,
  val entityOrigin: Vec3,
  /** Unit 3D vector from the arc midpoint toward the viewer (tilted upward by [pitchRad]). */
  val frontDir: Vec3,
  /** Horizontal facing direction from the arc midpoint toward the viewer. */
  val horizontalFront: HorizontalDir,
  val radiusMeters: Float,
  val widthMeters: Float,
  val heightMeters: Float,
  val pitchRad: Float,
) {
  val effectiveRadiusMeters: Float
    get() = maxOf(radiusMeters, widthMeters / (2f * PI_F))

  val arcAngleRad: Float
    get() = widthMeters / effectiveRadiusMeters

  val arcAngleDeg: Float
    get() = arcAngleRad * 180f / PI_F

  val chordWidthMeters: Float
    get() = 2f * effectiveRadiusMeters * sin(arcAngleRad * 0.5f)

  val sagittaMeters: Float
    get() = effectiveRadiusMeters * (1f - cos(arcAngleRad * 0.5f))

  /**
   * World-space point on the tilted concave surface for normalized `(u, v)` in `[0, 1]`
   * (`u = 0` viewer's left -> `u = 1` viewer's right; `v = 0` bottom -> `v = 1` top).
   */
  fun surfacePoint(u: Float, v: Float): Vec3 {
    val r = effectiveRadiusMeters
    val phi = (u.coerceIn(0f, 1f) - 0.5f) * arcAngleRad
    val yOff = (v.coerceIn(0f, 1f) - 0.5f) * heightMeters
    val right = StageLayout.viewerRight(horizontalFront)
    // Local +Y on the tilted panel tilts back away from the viewer as frontDir pitches upward.
    val localUpX = -horizontalFront.x * sin(pitchRad)
    val localUpY = cos(pitchRad)
    val localUpZ = -horizontalFront.z * sin(pitchRad)
    val radialShift = r * (1f - cos(phi))
    val lateralShift = r * sin(phi)
    return Vec3(
      x = surfaceCenter.x + frontDir.x * radialShift + right.x * lateralShift + localUpX * yOff,
      y = surfaceCenter.y + frontDir.y * radialShift + localUpY * yOff,
      z = surfaceCenter.z + frontDir.z * radialShift + right.z * lateralShift + localUpZ * yOff,
    )
  }

  private companion object {
    const val PI_F = 3.1415927f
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
 * Spatial SDK is right-handed with +Y up: for a viewer looking along f, their right
 * is f x up. [PanelPlacement.forwardToViewer] points from the anchor toward the viewer.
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

  /**
   * Centered (`yaw = 0`), lower-FOV, subtly curved control bar pitched upward toward the
   * nominal viewer at comfortable direct hand-poke reach.
   */
  fun controls(anchor: PanelPlacement): CurvedPanelPlacement {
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
    val radius = maxOf(
      SpatialHostConfig.CONTROLS_RADIUS_M,
      SpatialHostConfig.CONTROLS_WIDTH_M / (2f * 3.1415927f),
    )
    val entityOrigin = Vec3(
      x = surfaceCenter.x + frontDir.x * radius,
      y = surfaceCenter.y + frontDir.y * radius,
      z = surfaceCenter.z + frontDir.z * radius,
    )
    return CurvedPanelPlacement(
      surfaceCenter = surfaceCenter,
      entityOrigin = entityOrigin,
      frontDir = frontDir,
      horizontalFront = hFront,
      radiusMeters = SpatialHostConfig.CONTROLS_RADIUS_M,
      widthMeters = SpatialHostConfig.CONTROLS_WIDTH_M,
      heightMeters = SpatialHostConfig.CONTROLS_HEIGHT_M,
      pitchRad = pitch,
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
 * Infie's entrance after sign-in, as a pure C¹-continuous function of active time.
 *
 * For [EntranceKind.TUTORIAL]:
 * 1. Far-away fade-in + swirling approach (`0 .. APPROACH_S`): Infie starts far ahead
 *    ([SpatialHostConfig.ENTRANCE_START_DISTANCE_M]), fades in smoothly over
 *    [SpatialHostConfig.INFIE_FADE_S] while accelerating closer along a graceful spiral,
 *    and exits straight ahead with exact leftward tangential velocity matching the orbit.
 * 2. Shortened full 360-degree orbit (`APPROACH_S .. LANDED_AT`): cubic Hermite sweep of
 *    -375 degrees counterclockwise around the viewer, landing 15 degrees left of center,
 *    keeping at least [SpatialHostConfig.MIN_HEAD_CLEARANCE_M] from their head.
 * 3. Brief settle, then the session becomes ready and the first message appears.
 *
 * For [EntranceKind.REPLAY]: Infie is already visible at her landing spot; she glides
 * smoothly to straight ahead, executes a front swirl matching the exact orbit entry
 * tangent velocity, then runs the same shortened 360-degree orbit.
 *
 * Reduced motion skips the fade and flight: she stands at her landing spot immediately
 * for [SpatialHostConfig.REDUCED_ENTRANCE_S].
 */
internal object InfieEntrance {
  private const val PI_F = 3.1415927f

  /**
   * Counterclockwise seen from above (toward the viewer's left first): one full turn
   * plus the last 15 degrees to her landing spot left of center, -375 degrees in all.
   */
  val ORBIT_SWEEP_RAD = -2f * PI_F + SpatialHostConfig.INFIE_LAND_YAW_RAD

  /** Tangential speed magnitude (m/s) along -right at orbit entry (o = 0). */
  val ORBIT_ENTRY_SPEED_MPS: Float =
    SpatialHostConfig.WORKSPACE_DISTANCE_M * abs(ORBIT_SWEEP_RAD) *
      SpatialHostConfig.ORBIT_ENTRY_SLOPE / SpatialHostConfig.ORBIT_S

  fun orbitStart(kind: EntranceKind): Float = when (kind) {
    EntranceKind.TUTORIAL -> SpatialHostConfig.APPROACH_S
    EntranceKind.REPLAY -> SpatialHostConfig.REPLAY_GLIDE_S + SpatialHostConfig.REPLAY_SWIRL_S
  }

  fun landedAt(kind: EntranceKind): Float = orbitStart(kind) + SpatialHostConfig.ORBIT_S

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

    if (seconds < orbitStartSec) {
      val isTutorial = kind == EntranceKind.TUTORIAL
      val phaseStart = if (isTutorial) 0f else SpatialHostConfig.REPLAY_GLIDE_S
      val phaseDuration = if (isTutorial) SpatialHostConfig.APPROACH_S else SpatialHostConfig.REPLAY_SWIRL_S
      val s = ((seconds - phaseStart) / phaseDuration).coerceIn(0f, 1f)
      val e = ease(s)
      val distance = if (isTutorial) {
        SpatialHostConfig.WORKSPACE_DISTANCE_M +
          (SpatialHostConfig.ENTRANCE_START_DISTANCE_M - SpatialHostConfig.WORKSPACE_DISTANCE_M) * (1f - e)
      } else {
        SpatialHostConfig.WORKSPACE_DISTANCE_M
      }
      // f(s) = s * sin(pi*s) * cos(2*pi*s): f(0)=0, f'(0)=0, f(1)=0, f'(1)=-pi -> exact C¹ match into -right orbit.
      val swirlAmp = ORBIT_ENTRY_SPEED_MPS * phaseDuration / PI_F
      val sideways = swirlAmp * s * sin(PI_F * s) * cos(2f * PI_F * s)
      val startLift = if (isTutorial) SpatialHostConfig.ENTRANCE_START_LIFT_M * (1f - e) else 0f
      val swirlLift = SpatialHostConfig.SWIRL_LIFT_M * sin(PI_F * s) * sin(2f * PI_F * s)
      return Vec3(
        nominal.x + ahead.x * distance + right.x * sideways,
        a.y + startLift + swirlLift,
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
    return SpatialHostConfig.INFIE_BOB_AMPLITUDE_M * sin(phase * 2f * PI_F)
  }

  private const val PI_F = 3.1415927f
}

/**
 * infie-mist.glb's four named glTF materials and pure fade/restoration planner.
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
  private val BY_NAME = ORIGINALS.associateBy { it.name }

  /**
   * Resolves a live `SceneMesh` material strictly by glTF material name.
   * Never guesses by index on live meshes because native primitive ordering can differ from glTF material order.
   */
  fun specByName(materialName: String?): Original? =
    if (materialName.isNullOrEmpty()) null else BY_NAME[materialName]

  /** Uniform `albedoFactor` vec4 (`rgb` unchanged, alpha scaled by opacity; preserves `albedoSampler`). */
  fun albedoFactor(spec: Original, opacity: Float): FloatArray =
    floatArrayOf(spec.r, spec.g, spec.b, opacity.coerceIn(0f, 1f))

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
