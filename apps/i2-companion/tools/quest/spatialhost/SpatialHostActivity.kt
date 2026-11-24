package com.mrdj.i2companion

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebMessageCompat
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.meta.spatial.core.Entity
import com.meta.spatial.core.Pose
import com.meta.spatial.core.Quaternion
import com.meta.spatial.core.SpatialFeature
import com.meta.spatial.core.SystemBase
import com.meta.spatial.core.SystemDependencies
import com.meta.spatial.core.SystemDependencyConfig
import com.meta.spatial.core.Vector3
import com.meta.spatial.runtime.PanelSceneObject
import com.meta.spatial.runtime.PanelShapeLayerBlendType
import com.meta.spatial.runtime.ReferenceSpace
import com.meta.spatial.toolkit.AppSystemActivity
import com.meta.spatial.toolkit.DpPerMeterDisplayOptions
import com.meta.spatial.toolkit.Panel
import com.meta.spatial.toolkit.PanelInputOptions
import com.meta.spatial.toolkit.PanelRegistration
import com.meta.spatial.toolkit.PanelRenderMode
import com.meta.spatial.toolkit.PanelStyleOptions
import com.meta.spatial.toolkit.QuadShapeOptions
import com.meta.spatial.toolkit.TickDataModelSystem
import com.meta.spatial.toolkit.TickTransformSystem
import com.meta.spatial.toolkit.Transform
import com.meta.spatial.toolkit.UIPanelRenderOptions
import com.meta.spatial.toolkit.UIPanelSettings
import com.meta.spatial.toolkit.ViewPanelRegistration
import com.meta.spatial.vr.VRFeature
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * One Meta Spatial SDK 0.15.0 activity for the spatialhost build type.
 * It is the only launched immersive activity in that variant. Home proof and
 * Viro stay on their own build types.
 *
 * Yaw aims panel +Z along the horizontal panel-to-viewer vector using
 * Quaternion.fromDirection, which Spatial SDK 0.15.0 documents as a
 * left-handed look that maps +Z onto that vector. Which side of the WebView
 * layer is visible is not headset-proven here.
 */
class SpatialHostActivity : AppSystemActivity() {

  companion object {
    private const val TAG = "I2SpatialHost"
    private const val ASSET_HOST = "appassets.androidplatform.net"
    private const val ASSET_ORIGIN = "https://appassets.androidplatform.net"
    private const val PANEL_URL = "$ASSET_ORIGIN/assets/spatial-panel/index.html"
    private const val WORKSPACE_DISTANCE_M = 1.40f
    private const val DEFAULT_EYE_HEIGHT_M = 1.35f
    private const val PANEL_BELOW_EYE_M = 0.04f
    private const val MIN_TRACKED_EYE_HEIGHT_M = 0.25f
    private const val MIN_FACING_DISTANCE_M = 0.05f
    private const val PANEL_WIDTH_M = 0.70f
    private const val PANEL_HEIGHT_M = 0.52f
    private const val PANEL_DP_PER_M = 760f
    private const val PANEL_RESOLUTION_SCALE = 1.25f
    private const val PANEL_LAYER_Z_INDEX = 1
    private const val YAW_DEAD_ZONE_RAD = 0.17453292f
    private const val YAW_MAX_RADIANS_PER_SECOND = 2.0943952f
    private const val PANEL_MESSAGE_MAX_CHARS = 4096
    private const val CHAT_TEXT_MAX_CHARS = 500
    private const val SNAPSHOT_MAX_CHARS = 65536
    private const val CHAT_MESSAGE_MAX_COUNT = 50
    private val PANEL_BACKGROUND = Color.BLACK
    private const val UNAVAILABLE_HTML =
      "<!doctype html><html><head><meta charset=\"utf-8\"></head>" +
        "<body style=\"margin:0;background:#000;color:#fff;font-family:sans-serif;\">" +
        "<p style=\"padding:24px;\">This workspace cannot open on this headset.</p>" +
        "</body></html>"
  }

  private var panelEntity: Entity? = null
  @Volatile private var panelSceneObject: PanelSceneObject? = null
  @Volatile private var panelLayerConfigured = false
  private var hostWebView: WebView? = null
  private var replyProxy: JavaScriptReplyProxy? = null
  private var hasPlaced = false
  private var loggedTrackingStart = false
  private val recenterRequested = AtomicBoolean(false)
  private val faceUserSystem = FaceUserSystem()
  private val messages = ArrayList<ChatLine>()
  private var nextMessageId = 1

  private data class ChatLine(val id: Int, val text: String)

  private sealed class PanelCommand {
    data object Ready : PanelCommand()
    data class Submit(val text: String) : PanelCommand()
    data object Recenter : PanelCommand()
  }

  override fun registerSystemFeatures(): List<SpatialFeature> {
    return super.registerSystemFeatures() + listOf(VRFeature(this))
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    systemManager.registerSystem(faceUserSystem)
    Log.i(TAG, "activity_created exclusiveRuntime=true")
  }

  override fun onResume() {
    super.onResume()
    hostWebView?.onResume()
  }

  override fun onPause() {
    faceUserSystem.resetTimer()
    hostWebView?.onPause()
    super.onPause()
  }

  override fun registerPanels(): List<PanelRegistration> {
    return listOf(
      ViewPanelRegistration(
        registrationId = R.id.spatial_host_panel,
        dynamicViewCreator = { _, context -> createPanelView(context) },
        settingsCreator = { _ ->
          UIPanelSettings(
            shape = QuadShapeOptions(width = PANEL_WIDTH_M, height = PANEL_HEIGHT_M),
            display = DpPerMeterDisplayOptions(
              dpPerMeter = PANEL_DP_PER_M,
              resolutionScale = PANEL_RESOLUTION_SCALE,
            ),
            rendering = UIPanelRenderOptions(
              renderMode = PanelRenderMode.Layer(
                layerBlendType = PanelShapeLayerBlendType.OPAQUE,
                enableLayerFeatheredEdge = false,
              ),
            ),
            style = PanelStyleOptions(com.meta.spatial.toolkit.R.style.SpatialSDKTransparentTheme),
            input = PanelInputOptions(),
          )
        },
        panelSetupWithRootView = { rootView, sceneObject, _ ->
          panelSceneObject = sceneObject
          rootView.setBackgroundColor(PANEL_BACKGROUND)
          applyPanelLayerZIndex(sceneObject)
        },
      ),
    )
  }

  override fun onSceneReady() {
    super.onSceneReady()
    scene.setReferenceSpace(ReferenceSpace.LOCAL_FLOOR)
    scene.enableHolePunching(true)
    scene.setLightingEnvironment(
      ambientColor = Vector3(1.15f, 1.20f, 1.28f),
      sunColor = Vector3(1.65f, 1.65f, 1.65f),
      sunDirection = -Vector3(1.0f, 3.0f, -2.0f),
      environmentIntensity = 1.0f,
    )
    val initialPose = Pose(
      Vector3(0f, DEFAULT_EYE_HEIGHT_M - PANEL_BELOW_EYE_M, WORKSPACE_DISTANCE_M),
      Quaternion(0f, 180f, 0f),
    )
    panelEntity = Entity.create(
      Panel(R.id.spatial_host_panel),
      Transform(initialPose),
    )
    Log.i(TAG, "scene_ready referenceSpace=LOCAL_FLOOR")
  }

  override fun onDestroy() {
    replyProxy = null
    val webView = hostWebView
    hostWebView = null
    if (webView != null) {
      if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
        WebViewCompat.removeWebMessageListener(webView, "i2Host")
      }
      webView.destroy()
    }
    super.onDestroy()
  }

  override fun dispatchKeyEvent(event: KeyEvent): Boolean {
    val webView = hostWebView
    if (webView != null && webView.dispatchKeyEvent(event)) return true
    return super.dispatchKeyEvent(event)
  }

  private fun createPanelView(context: Context): WebView {
    val webView = WebView(context).apply {
      layoutParams = ViewGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT,
      )
      setBackgroundColor(PANEL_BACKGROUND)
      isFocusable = true
      isFocusableInTouchMode = true
    }
    hostWebView = webView
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
      Log.e(TAG, "web_message_listener_unavailable")
      showUnavailable(webView)
      return webView
    }
    configureHostWebView(webView, context)
    return webView
  }

  @SuppressLint("SetJavaScriptEnabled")
  private fun configureHostWebView(webView: WebView, context: Context) {
    val assetLoader = WebViewAssetLoader.Builder()
      .setDomain(ASSET_HOST)
      .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
      .build()
    webView.settings.apply {
      javaScriptEnabled = true
      domStorageEnabled = false
      allowFileAccess = false
      allowContentAccess = false
      @Suppress("DEPRECATION")
      allowFileAccessFromFileURLs = false
      @Suppress("DEPRECATION")
      allowUniversalAccessFromFileURLs = false
      mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
      mediaPlaybackRequiresUserGesture = true
      cacheMode = WebSettings.LOAD_NO_CACHE
      setGeolocationEnabled(false)
      setSupportMultipleWindows(false)
    }
    webView.webViewClient = object : WebViewClient() {
      override fun shouldInterceptRequest(
        view: WebView,
        request: WebResourceRequest,
      ): WebResourceResponse? {
        return interceptLocal(assetLoader, request.url)
      }

      override fun shouldOverrideUrlLoading(
        view: WebView,
        request: WebResourceRequest,
      ): Boolean {
        return !isAssetUrl(request.url)
      }

      override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
        replyProxy = null
        super.onPageStarted(view, url, favicon)
      }

      override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        view?.requestFocus()
      }

      override fun onReceivedError(
        view: WebView,
        request: WebResourceRequest,
        error: android.webkit.WebResourceError,
      ) {
        if (request.isForMainFrame) {
          replyProxy = null
          Log.e(TAG, "panel_load_failed code=${error.errorCode}")
          showUnavailable(view)
        }
      }
    }
    try {
      WebViewCompat.addWebMessageListener(
        webView,
        "i2Host",
        setOf(ASSET_ORIGIN),
        WebViewCompat.WebMessageListener { _, message, sourceOrigin, isMainFrame, proxy ->
          onHostMessage(message, sourceOrigin, isMainFrame, proxy)
        },
      )
    } catch (error: UnsupportedOperationException) {
      Log.e(TAG, "web_message_listener_rejected")
      showUnavailable(webView)
      return
    }
    webView.loadUrl(PANEL_URL)
  }

  private fun showUnavailable(webView: WebView) {
    webView.webViewClient = WebViewClient()
    webView.settings.javaScriptEnabled = false
    webView.settings.allowFileAccess = false
    webView.settings.allowContentAccess = false
    webView.loadDataWithBaseURL(null, UNAVAILABLE_HTML, "text/html", "utf-8", null)
  }

  private fun interceptLocal(assetLoader: WebViewAssetLoader, url: Uri): WebResourceResponse {
    val empty = WebResourceResponse(
      "text/plain",
      "utf-8",
      404,
      "Not found",
      emptyMap(),
      ByteArrayInputStream(ByteArray(0)),
    )
    if (!isAssetUrl(url)) return empty
    return assetLoader.shouldInterceptRequest(url) ?: empty
  }

  private fun isAssetUrl(url: Uri): Boolean {
    return url.scheme == "https" && url.host == ASSET_HOST && (url.port == -1 || url.port == 443)
  }

  private fun onHostMessage(
    message: WebMessageCompat,
    sourceOrigin: Uri,
    isMainFrame: Boolean,
    proxy: JavaScriptReplyProxy,
  ) {
    if (!isMainFrame || !isAssetUrl(sourceOrigin)) {
      Log.w(TAG, "rejected_origin")
      return
    }
    if (message.type != WebMessageCompat.TYPE_STRING) {
      Log.w(TAG, "rejected_message_type")
      return
    }
    val raw = message.data ?: return
    val command = parsePanelCommand(raw)
    if (command == null) {
      Log.w(TAG, "rejected_payload")
      return
    }
    replyProxy = proxy
    when (command) {
      PanelCommand.Ready -> publishSnapshot()
      is PanelCommand.Submit -> {
        appendMessage(command.text)
        publishSnapshot()
      }
      PanelCommand.Recenter -> {
        recenterRequested.set(true)
        publishSnapshot()
      }
    }
  }

  private fun parsePanelCommand(raw: String): PanelCommand? {
    if (raw.isEmpty() || raw.length > PANEL_MESSAGE_MAX_CHARS) return null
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
    if (text !is String || text.length > CHAT_TEXT_MAX_CHARS || text.isBlank()) return null
    return PanelCommand.Submit(text)
  }

  private fun appendMessage(text: String) {
    if (messages.size >= CHAT_MESSAGE_MAX_COUNT) messages.removeAt(0)
    messages.add(ChatLine(nextMessageId, text))
    nextMessageId += 1
  }

  private fun publishSnapshot() {
    val proxy = replyProxy ?: return
    val payload = snapshotJson()
    if (payload.length > SNAPSHOT_MAX_CHARS) {
      Log.e(TAG, "snapshot_too_large")
      return
    }
    proxy.postMessage(payload)
  }

  private fun snapshotJson(): String {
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

  private fun viewerIsTracked(pose: Pose): Boolean {
    return pose.t.y > MIN_TRACKED_EYE_HEIGHT_M
  }

  private fun placeInFrontOfViewer(trigger: String): Boolean {
    val panel = panelEntity ?: return false
    if (!panel.hasComponent<Transform>()) return false
    val viewer = scene.getViewerPose()
    if (!viewerIsTracked(viewer)) return false
    val look = viewer.q * Vector3(0f, 0f, 1f)
    val lookLength = horizontalLength(look.x, look.z)
    if (lookLength < 0.001f) return false
    val dirX = look.x / lookLength
    val dirZ = look.z / lookLength
    val targetPos = Vector3(
      viewer.t.x + dirX * WORKSPACE_DISTANCE_M,
      viewer.t.y - PANEL_BELOW_EYE_M,
      viewer.t.z + dirZ * WORKSPACE_DISTANCE_M,
    )
    val toViewerX = viewer.t.x - targetPos.x
    val toViewerZ = viewer.t.z - targetPos.z
    val toLength = horizontalLength(toViewerX, toViewerZ)
    if (toLength < 0.001f) return false
    val face = Quaternion.fromDirection(toViewerX / toLength, 0f, toViewerZ / toLength)
      .removePitchAndRoll()
      .normalize()
    panel.setComponent(Transform(Pose(targetPos, face)))
    hasPlaced = true
    if (!loggedTrackingStart) {
      loggedTrackingStart = true
      val panelForward = face * Vector3(0f, 0f, 1f)
      val forwardLength = horizontalLength(panelForward.x, panelForward.z)
      val dot = if (forwardLength < 0.001f) {
        0f
      } else {
        (panelForward.x / forwardLength) * (toViewerX / toLength) +
          (panelForward.z / forwardLength) * (toViewerZ / toLength)
      }
      Log.i(
        TAG,
        "tracking_started trigger=$trigger viewerForward=$dirX,0,$dirZ " +
          "panelForward=${panelForward.x / forwardLength.coerceAtLeast(0.001f)},0," +
          "${panelForward.z / forwardLength.coerceAtLeast(0.001f)} dot=$dot",
      )
    }
    return true
  }

  private fun yawTowardViewer(pose: Pose, viewer: Pose, dtSeconds: Float): Quaternion? {
    val forward = pose.q * Vector3(0f, 0f, 1f)
    val forwardLength = horizontalLength(forward.x, forward.z)
    if (forwardLength < 0.001f) return null
    val currentX = forward.x / forwardLength
    val currentZ = forward.z / forwardLength
    val toViewerX = viewer.t.x - pose.t.x
    val toViewerZ = viewer.t.z - pose.t.z
    val toLength = horizontalLength(toViewerX, toViewerZ)
    if (toLength < MIN_FACING_DISTANCE_M) return null
    val targetX = toViewerX / toLength
    val targetZ = toViewerZ / toLength
    val dot = (currentX * targetX + currentZ * targetZ).coerceIn(-1f, 1f)
    val cross = currentX * targetZ - currentZ * targetX
    val signed = atan2(cross, dot)
    if (abs(signed) <= YAW_DEAD_ZONE_RAD) return null
    val maxStep = YAW_MAX_RADIANS_PER_SECOND * dtSeconds
    val step = signed.coerceIn(-maxStep, maxStep)
    val steppedX = currentX * cos(step) - currentZ * sin(step)
    val steppedZ = currentX * sin(step) + currentZ * cos(step)
    return Quaternion.fromDirection(steppedX, 0f, steppedZ)
      .removePitchAndRoll()
      .normalize()
  }

  private fun horizontalLength(x: Float, z: Float): Float {
    return sqrt(x * x + z * z)
  }

  private fun applyPanelLayerZIndex(sceneObject: PanelSceneObject) {
    val layer = sceneObject.layer ?: return
    layer.setZIndex(PANEL_LAYER_Z_INDEX)
    if (!panelLayerConfigured) {
      panelLayerConfigured = true
      Log.i(TAG, "panel_layer_configured zIndex=$PANEL_LAYER_Z_INDEX")
    }
  }

  private inner class FaceUserSystem : SystemBase() {
    @Volatile private var lastNanos = 0L

    fun resetTimer() {
      lastNanos = 0L
    }

    override fun getDependencies(): SystemDependencies {
      return SystemDependencies(
        mustRunBefore = mutableSetOf(),
        mustRunAfter = mutableSetOf(
          SystemDependencyConfig(TickDataModelSystem::class, false),
          SystemDependencyConfig(TickTransformSystem::class, false),
        ),
      )
    }

    override fun execute() {
      val sceneObj = panelSceneObject
      if (!panelLayerConfigured && sceneObj != null) {
        applyPanelLayerZIndex(sceneObj)
      }
      val panel = panelEntity ?: return
      if (!panel.hasComponent<Transform>()) return
      val now = System.nanoTime()
      val dt = if (lastNanos == 0L) 0f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
      lastNanos = now
      if (recenterRequested.get()) {
        if (placeInFrontOfViewer("recenter")) {
          recenterRequested.set(false)
        }
        return
      }
      if (!hasPlaced) {
        placeInFrontOfViewer("initial")
        return
      }
      val viewer = scene.getViewerPose()
      if (!viewerIsTracked(viewer)) return
      val pose = panel.getComponent<Transform>().transform
      val next = yawTowardViewer(pose, viewer, dt) ?: return
      panel.setComponent(Transform(Pose(pose.t, next)))
    }
  }
}
