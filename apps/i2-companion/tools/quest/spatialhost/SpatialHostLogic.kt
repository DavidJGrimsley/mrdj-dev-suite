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
   * After sign-in the panel sits beside Infie on the viewer's right, on the same
   * 0.75 m arc around the viewer, so its text stays at the tuned reading distance.
   */
  const val PANEL_BESIDE_YAW_RAD = 0.6632251f // 38 degrees
  /** Infie fades in first; the panel follows about a second after sign-in. */
  const val INFIE_FADE_S = 0.8f
  const val PANEL_REVEAL_DELAY_S = 1.0f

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
  private val BARE_COMMANDS = mapOf(
    "panel.ready" to PanelCommand.Ready,
    "layout.recenter" to PanelCommand.Recenter,
    "onboarding.next" to PanelCommand.OnboardingNext,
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
  /** Infie fades in where the panel was; the panel is hidden while it moves beside her. */
  ENTRANCE("entrance"),
  /** The panel is visible beside Infie and the lesson or Home continues. */
  READY("ready"),
}

/** Sign-in and the entrance that follows it. Times are System.nanoTime() values. */
internal class HostSession {
  var stage: SessionStage = SessionStage.SIGN_IN
    @Synchronized get
    private set
  var rejected: Boolean = false
    @Synchronized get
    private set
  private var entranceStartNanos = 0L

  @Synchronized
  fun signIn(email: String, password: String, nowNanos: Long): Boolean {
    if (stage != SessionStage.SIGN_IN) return false
    if (!DemoAccount.matches(email, password)) {
      rejected = true
      return false
    }
    rejected = false
    stage = SessionStage.ENTRANCE
    entranceStartNanos = nowNanos
    return true
  }

  /** Moves from the entrance to ready once the panel's delay has passed. */
  @Synchronized
  fun advance(nowNanos: Long): Boolean {
    if (stage != SessionStage.ENTRANCE) return false
    if (secondsSinceEntrance(nowNanos) < SpatialHostConfig.PANEL_REVEAL_DELAY_S) return false
    stage = SessionStage.READY
    return true
  }

  @Synchronized
  fun isReady(): Boolean = stage == SessionStage.READY

  /** Infie's opacity: hidden before sign-in, then a fade unless motion is reduced. */
  @Synchronized
  fun infieOpacity(nowNanos: Long, reducedMotion: Boolean): Float = when (stage) {
    SessionStage.SIGN_IN -> 0f
    SessionStage.READY -> 1f
    SessionStage.ENTRANCE ->
      if (reducedMotion) 1f else (secondsSinceEntrance(nowNanos) / SpatialHostConfig.INFIE_FADE_S).coerceIn(0f, 1f)
  }

  @Synchronized
  fun json(): JSONObject = sessionJson(stage, rejected)

  private fun secondsSinceEntrance(nowNanos: Long): Float =
    ((nowNanos - entranceStartNanos).coerceAtLeast(0L)) / 1_000_000_000f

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
internal enum class StepGate { NONE, RECENTER, TARGET }

/**
 * Ordered Meet Infie lesson, mirrored by the panel's meetInfie.ts. Later window
 * lessons append here (or turn "windows" interactive) without renumbering.
 */
internal object MeetInfieSteps {
  val GATES = linkedMapOf(
    "intro" to StepGate.NONE,
    "facing" to StepGate.RECENTER,
    "targeting" to StepGate.TARGET,
    "chat" to StepGate.NONE,
    "windows" to StepGate.NONE,
    "enter-home" to StepGate.NONE,
  )
  val IDS = GATES.keys.toList()
  val FIRST = IDS.first()
  val LAST = IDS.last()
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
 * completion awards level 1; skipping or leaving a replay never changes the level.
 */
internal class MeetInfieState(
  initial: PersistedOnboarding,
  private val save: (PersistedOnboarding) -> Unit,
) {
  var persisted: PersistedOnboarding = initial
    private set
  var mode: ExperienceMode =
    if (initial.status == MeetInfieStatus.NONE) ExperienceMode.MEET_INFIE else ExperienceMode.HOME
    private set
  var stepId: String = MeetInfieSteps.FIRST
    private set
  var replay: Boolean = false
    private set
  var recentered: Boolean = false
    private set
  var targeted: Boolean = false
    private set
  var chatted: Boolean = false
    private set

  private fun gatePassed(stepId: String): Boolean = when (MeetInfieSteps.GATES[stepId]) {
    StepGate.RECENTER -> recentered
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

  fun back(): Boolean {
    if (mode != ExperienceMode.MEET_INFIE) return false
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

  /** Called after an explicit recenter has actually moved the panel. */
  fun noteRecentered(): Boolean {
    if (mode != ExperienceMode.MEET_INFIE || stepId != "facing") return false
    recentered = true
    return true
  }

  /** Chat is open in Home and on the lesson's chat step only. */
  fun acceptsChat(): Boolean = mode == ExperienceMode.HOME || stepId == "chat"

  fun noteChatSent() {
    if (mode == ExperienceMode.MEET_INFIE && stepId == "chat") chatted = true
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

  fun skip(): Boolean {
    if (mode != ExperienceMode.MEET_INFIE) return false
    if (persisted.status == MeetInfieStatus.NONE) {
      persisted = persisted.copy(status = MeetInfieStatus.SKIPPED)
      save(persisted)
    }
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
    recentered = recentered,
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
    recentered = false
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
      recentered: Boolean,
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
          .put("recenter", recentered)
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
      recentered = false,
      targeted = false,
      chatted = false,
    )
  }
}

internal class BoundedChatState(
  private val maxCount: Int = SpatialHostConfig.CHAT_MESSAGE_MAX_COUNT,
  private val maxSnapshotChars: Int = SpatialHostConfig.SNAPSHOT_MAX_CHARS,
) {
  data class ChatLine(val id: Int, val text: String)

  private val messages = ArrayList<ChatLine>()
  private var nextMessageId = 1

  fun size(): Int = messages.size

  fun appendMessage(text: String): Boolean {
    if (text.isBlank() || text.length > SpatialHostConfig.CHAT_TEXT_MAX_CHARS) return false
    val candidate = ChatLine(nextMessageId, text)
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
          .put("role", "user")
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
 * The layout after sign-in. Infie stands at the anchor, the spot in front of the
 * viewer where the sign-in panel was. The panel sits beside her on the viewer's
 * right, on the same arc around the viewer.
 *
 * Spatial SDK is right-handed with +Y up: for a viewer looking along f, their right
 * is f x up. [front] points from the anchor toward the viewer (f = -front).
 */
internal object StageLayout {
  fun viewerRight(front: HorizontalDir): HorizontalDir = HorizontalDir(front.z, -front.x)

  /** Panel center beside Infie, [distanceMeters] from the nominal viewer in front of the anchor. */
  fun panelBeside(
    anchor: Vec3,
    front: HorizontalDir,
    distanceMeters: Float = SpatialHostConfig.WORKSPACE_DISTANCE_M,
    yawRad: Float = SpatialHostConfig.PANEL_BESIDE_YAW_RAD,
  ): Vec3 {
    val right = viewerRight(front)
    val lateral = distanceMeters * sin(yawRad)
    val toward = distanceMeters * (1f - cos(yawRad))
    return Vec3(
      x = anchor.x + right.x * lateral + front.x * toward,
      y = anchor.y,
      z = anchor.z + right.z * lateral + front.z * toward,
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

  /** Direction from the beside slot back toward the nominal viewer. */
  fun panelBesideFront(
    front: HorizontalDir,
    yawRad: Float = SpatialHostConfig.PANEL_BESIDE_YAW_RAD,
  ): HorizontalDir {
    val right = viewerRight(front)
    val x = front.x * cos(yawRad) - right.x * sin(yawRad)
    val z = front.z * cos(yawRad) - right.z * sin(yawRad)
    val length = YawFollower.horizontalLength(x, z).coerceAtLeast(0.001f)
    return HorizontalDir(x / length, z / length)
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
 * infie-mist.glb's four materials in glTF order, used to fade her in and then put
 * each one back exactly. The fade runs only when the loaded object reports the same
 * four materials; otherwise she simply appears.
 */
internal object InfieMaterials {
  data class Original(val r: Float, val g: Float, val b: Float, val translucent: Boolean)

  val ORIGINALS = listOf(
    Original(0.7f, 0.95f, 1f, translucent = false), // GLB_Eyes
    Original(0.026f, 0.658f, 0.521f, translucent = false), // GLB_Core
    Original(0.72f, 0.88f, 0.92f, translucent = false), // GLB_Silver
    Original(0.026f, 0.658f, 0.521f, translucent = true), // GLB_Tail (alphaMode BLEND, textured)
  )
  const val TEXTURED_INDEX = 3

  /** Opacity is applied as the albedo alpha; 1 restores the original color. */
  fun albedo(index: Int, opacity: Float): FloatArray {
    val original = ORIGINALS[index]
    return floatArrayOf(original.r, original.g, original.b, opacity.coerceIn(0f, 1f))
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
