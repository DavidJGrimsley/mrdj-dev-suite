package com.mrdj.i2companion

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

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
}

internal sealed class PanelCommand {
  data object Ready : PanelCommand()
  data class Submit(val text: String) : PanelCommand()
  data object Recenter : PanelCommand()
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
    if (type == "panel.ready" || type == "layout.recenter") {
      if (keys != setOf("version", "type")) return null
      return if (type == "panel.ready") PanelCommand.Ready else PanelCommand.Recenter
    }
    if (type != "chat.submit" || keys != setOf("version", "type", "text")) return null
    val text = json.opt("text")
    if (text !is String || text.length > SpatialHostConfig.CHAT_TEXT_MAX_CHARS || text.isBlank()) return null
    return PanelCommand.Submit(text)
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

  fun snapshotJson(): String {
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
