package com.mrdj.i2companion

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.util.TypedValue
import android.view.KeyEvent
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.webkit.ConsoleMessage
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.TextView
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
import com.meta.spatial.runtime.PanelConfigOptions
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
import com.meta.spatial.toolkit.Visible
import com.meta.spatial.vr.VRFeature
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicBoolean

/**
 * One Meta Spatial SDK 0.15.0 activity for the spatialhost build type.
 * It is the only launched immersive activity in that variant. Home proof and
 * Viro stay on their own build types.
 *
 * Yaw aims panel +Z along the horizontal panel-to-viewer vector using
 * Quaternion.fromDirection, which Spatial SDK 0.15.0 documents as a
 * left-handed look that maps +Z onto that vector. Which side of the WebView
 * layer is visible is not headset-proven here.
 *
 * IME focus tradeoff (Branch 1, pending headset proof):
 * Meta Spatial SDK 0.15.0 panel display dispatchEvent returns early whenever
 * imm.isAcceptingText() is true. Private reflection on the SDK's imm field is
 * intentionally omitted until tested on Quest. While <input> holds an active
 * InputConnection, controller pointer clicks on the panel (Send, Recenter,
 * scroll) may be dropped until <input> blurs (the panel blurs <input> on Enter
 * submit / Escape).
 */
class SpatialHostActivity : AppSystemActivity() {

  companion object {
    private const val TAG = "I2SpatialHost"
    private const val BRIDGE_NAME = "i2Host"
    private val PANEL_BACKGROUND = Color.rgb(0x0A, 0x08, 0x14)
    private const val UNAVAILABLE_TEXT = "This workspace cannot open on this headset."
    private const val UNAVAILABLE_HTML =
      "<!doctype html><html><head><meta charset=\"utf-8\"></head>" +
        "<body style=\"margin:0;background:#0a0814;color:#fff;font-family:sans-serif;\">" +
        "<p style=\"padding:24px;\">$UNAVAILABLE_TEXT</p>" +
        "</body></html>"
  }

  private var panelEntity: Entity? = null
  @Volatile private var panelSceneObject: PanelSceneObject? = null
  @Volatile private var panelLayerConfigured = false
  private var panelContainer: FrameLayout? = null
  private var hostWebView: WebView? = null
  private var webMessageListenerAttached = false
  private var replyProxy: JavaScriptReplyProxy? = null
  private var hasPlaced = false
  private var loggedUntrackedPose = false
  private var pausedWhileRunning = false
  private val recenterRequested = AtomicBoolean(false)
  private val yawFollower = YawFollower()
  private val faceUserSystem = FaceUserSystem()
  private val chatState = BoundedChatState()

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
    if (pausedWhileRunning) {
      pausedWhileRunning = false
      recenterRequested.set(true)
      Log.i(TAG, "resume_recenter_queued")
    }
    hostWebView?.apply {
      onResume()
      invalidate()
    }
  }

  override fun onPause() {
    pausedWhileRunning = true
    faceUserSystem.resetTimer()
    hostWebView?.let { webView ->
      val imm = webView.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
      imm?.hideSoftInputFromWindow(webView.windowToken, 0)
      webView.onPause()
    }
    super.onPause()
  }

  override fun onVRReady() {
    super.onVRReady()
    Log.i(TAG, "vr_ready")
    if (!hasPlaced) {
      placeInFrontOfViewer("onVRReady")
    }
  }

  override fun onRecenter(isUserInitiated: Boolean) {
    super.onRecenter(isUserInitiated)
    recenterRequested.set(true)
    Log.i(TAG, "system_recenter userInitiated=$isUserInitiated")
  }

  override fun registerPanels(): List<PanelRegistration> {
    return listOf(
      // The typed view registration builds its config before config {} can run.
      // PanelRegistration applies config {} before PanelShape.init().
      PanelRegistration(R.id.spatial_host_panel) { entity ->
        view { context -> createPanelView(context) }
        config { configurePanelForCompositor(this) }
        panel { onPanelSceneObjectReady(this, entity) }
      },
    )
  }

  /**
   * Spatial SDK 0.15.0 defaults enableTransparent to true and LayerConfig.zIndex to 0.
   * UIPanelRenderOptions.applyTo does not change either. PanelShapeConfig.init() then
   * downgrades OPAQUE to MASKED and selects the alpha hole-punch shader, and
   * PanelShape.createLayer skips setZIndex when zIndex is 0. The quad stays a
   * compositor underlay. Disabling scene hole punching removes the reveal path.
   * These assignments run before PanelSceneObject constructs PanelShape.
   */
  private fun configurePanelForCompositor(options: PanelConfigOptions) {
    QuadShapeOptions(
      width = SpatialHostConfig.PANEL_WIDTH_M,
      height = SpatialHostConfig.PANEL_HEIGHT_M,
    ).applyTo(options)
    DpPerMeterDisplayOptions(
      dpPerMeter = SpatialHostConfig.PANEL_DP_PER_M,
      resolutionScale = SpatialHostConfig.PANEL_RESOLUTION_SCALE,
    ).applyTo(options)
    UIPanelRenderOptions(
      renderMode = PanelRenderMode.Layer(
        layerBlendType = PanelShapeLayerBlendType.OPAQUE,
        enableLayerFeatheredEdge = false,
      ),
    ).applyTo(options)
    PanelStyleOptions(com.meta.spatial.toolkit.R.style.SpatialSDKTransparentTheme).applyTo(options)
    PanelInputOptions().applyTo(options)
    options.enableTransparent = false
    options.layerBlendType = PanelShapeLayerBlendType.OPAQUE
    options.enableLayerFeatheredEdge = false
    val layerConfig = options.layerConfig
      ?: error("Spatial SDK 0.15.0 Layer render mode did not create a LayerConfig")
    layerConfig.zIndex = SpatialHostConfig.PANEL_LAYER_Z_INDEX
  }

  private fun onPanelSceneObjectReady(sceneObject: PanelSceneObject, entity: Entity) {
    panelSceneObject = sceneObject
    val rootView = sceneObject.rootView
    rootView?.setBackgroundColor(PANEL_BACKGROUND)
    sceneObject.display?.presentation?.window?.setBackgroundDrawable(
      ColorDrawable(PANEL_BACKGROUND),
    )
    val zIndexApplied = applyPanelLayerZIndex(sceneObject)
    val shape = sceneObject.panelShapeConfig
    val entityVisible = if (entity.hasComponent<Visible>()) {
      entity.getComponent<Visible>().isVisible
    } else {
      null
    }
    Log.i(
      TAG,
      "panel_setup_complete entityId=${entity.id} hasLayer=${sceneObject.layer != null} " +
        "hasDisplay=${sceneObject.display != null} zIndexApplied=$zIndexApplied " +
        "holePunching=true transparent=${shape?.enableTransparent} alpha=${shape?.alphaMode} " +
        "blend=${shape?.layerBlendType} configZ=${shape?.layerConfig?.zIndex} visible=$entityVisible",
    )
  }

  override fun onSceneReady() {
    super.onSceneReady()
    scene.setReferenceSpace(ReferenceSpace.LOCAL_FLOOR)
    // The panel quad is an underlay until its LayerConfig zIndex is non-zero.
    // A full-quad hole punch is what reveals that underlay through the black eye clear.
    scene.enableHolePunching(true)
    scene.setLightingEnvironment(
      ambientColor = Vector3(1.15f, 1.20f, 1.28f),
      sunColor = Vector3(1.65f, 1.65f, 1.65f),
      sunDirection = -Vector3(1.0f, 3.0f, -2.0f),
      environmentIntensity = 1.0f,
    )
    val initialPose = Pose(
      Vector3(
        0f,
        SpatialHostConfig.DEFAULT_EYE_HEIGHT_M - SpatialHostConfig.PANEL_BELOW_EYE_M,
        SpatialHostConfig.WORKSPACE_DISTANCE_M,
      ),
      Quaternion(0f, 180f, 0f),
    )
    panelEntity = Entity.create(
      Panel(R.id.spatial_host_panel),
      Transform(initialPose),
      Visible(true),
    )
    Log.i(
      TAG,
      "scene_ready referenceSpace=LOCAL_FLOOR holePunching=true " +
        "initialPos=${initialPose.t.x},${initialPose.t.y},${initialPose.t.z}",
    )
  }

  override fun onDestroy() {
    replyProxy = null
    val webView = hostWebView
    hostWebView = null
    panelContainer = null
    if (webView != null) {
      detachBridgeListener(webView)
      webView.stopLoading()
      (webView.parent as? ViewGroup)?.removeView(webView)
    }
    super.onDestroy()
    if (webView != null) {
      webView.destroy()
    }
  }

  override fun dispatchKeyEvent(event: KeyEvent): Boolean {
    val webView = hostWebView
    if (webView != null && webView.dispatchKeyEvent(event)) return true
    return super.dispatchKeyEvent(event)
  }

  private fun createPanelView(context: Context): FrameLayout {
    val container = FrameLayout(context).apply {
      layoutParams = ViewGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT,
      )
      setBackgroundColor(PANEL_BACKGROUND)
    }
    panelContainer = container
    val webView = WebView(context).apply {
      layoutParams = FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT,
      )
      setBackgroundColor(PANEL_BACKGROUND)
      isFocusable = true
      isFocusableInTouchMode = true
    }
    container.addView(webView)
    hostWebView = webView
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
      Log.e(TAG, "web_message_listener_unavailable")
      showUnavailable(webView)
      return container
    }
    configureHostWebView(webView, context)
    return container
  }

  @SuppressLint("SetJavaScriptEnabled")
  private fun configureHostWebView(webView: WebView, context: Context) {
    val assetsHandler = WebViewAssetLoader.AssetsPathHandler(context)
    val assetLoader = WebViewAssetLoader.Builder()
      .setDomain(SpatialHostConfig.ASSET_HOST)
      .addPathHandler(SpatialHostConfig.PANEL_PATH_PREFIX) { relativePath ->
        val scopedPath = SpatialOriginPolicy.relativePanelAssetPath(relativePath) ?: return@addPathHandler null
        assetsHandler.handle(scopedPath)
      }
      .build()
    webView.settings.apply {
      javaScriptEnabled = true
      domStorageEnabled = true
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
    webView.webChromeClient = object : WebChromeClient() {
      override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
        if (consoleMessage != null) {
          Log.i(
            TAG,
            "panel_console level=${consoleMessage.messageLevel()} " +
              "line=${consoleMessage.lineNumber()} msg=${consoleMessage.message()}",
          )
        }
        return super.onConsoleMessage(consoleMessage)
      }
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
        return !isPanelDocumentUrl(request.url)
      }

      override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
        replyProxy = null
        Log.i(TAG, "panel_page_started url=${url ?: ""}")
        super.onPageStarted(view, url, favicon)
      }

      override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        view?.setBackgroundColor(PANEL_BACKGROUND)
        view?.requestFocus()
        view?.invalidate()
        panelContainer?.invalidate()
        Log.i(
          TAG,
          "panel_page_finished url=${url ?: ""} size=${view?.width ?: 0}x${view?.height ?: 0}",
        )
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
        } else {
          Log.w(
            TAG,
            "panel_subresource_error path=${request.url.path ?: ""} code=${error.errorCode}",
          )
        }
      }

      override fun onReceivedHttpError(
        view: WebView,
        request: WebResourceRequest,
        errorResponse: WebResourceResponse,
      ) {
        if (request.isForMainFrame) {
          replyProxy = null
          Log.e(TAG, "panel_http_error status=${errorResponse.statusCode}")
          showUnavailable(view)
        } else {
          Log.w(
            TAG,
            "panel_subresource_http_error path=${request.url.path ?: ""} status=${errorResponse.statusCode}",
          )
        }
      }

      override fun onRenderProcessGone(
        view: WebView,
        detail: RenderProcessGoneDetail,
      ): Boolean {
        replyProxy = null
        Log.e(TAG, "panel_renderer_gone didCrash=${detail.didCrash()}")
        handleRenderProcessGone(view)
        return true
      }
    }
    try {
      WebViewCompat.addWebMessageListener(
        webView,
        BRIDGE_NAME,
        setOf(SpatialHostConfig.ASSET_ORIGIN),
        WebViewCompat.WebMessageListener { _, message, sourceOrigin, isMainFrame, proxy ->
          onHostMessage(message, sourceOrigin, isMainFrame, proxy)
        },
      )
      webMessageListenerAttached = true
    } catch (error: UnsupportedOperationException) {
      Log.e(TAG, "web_message_listener_rejected")
      showUnavailable(webView)
      return
    }
    val initialUrl = if (BuildConfig.DEBUG) {
      SpatialHostConfig.PANEL_DEBUG_URL
    } else {
      SpatialHostConfig.PANEL_URL
    }
    webView.loadUrl(initialUrl)
  }

  private fun detachBridgeListener(webView: WebView) {
    if (!webMessageListenerAttached) return
    webMessageListenerAttached = false
    if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
      WebViewCompat.removeWebMessageListener(webView, BRIDGE_NAME)
    }
  }

  private fun createLockedDownClient(): WebViewClient {
    return object : WebViewClient() {
      override fun shouldOverrideUrlLoading(
        view: WebView,
        request: WebResourceRequest,
      ): Boolean = true

      override fun shouldInterceptRequest(
        view: WebView,
        request: WebResourceRequest,
      ): WebResourceResponse = emptyNotFoundResponse()

      override fun onRenderProcessGone(
        view: WebView,
        detail: RenderProcessGoneDetail,
      ): Boolean {
        handleRenderProcessGone(view)
        return true
      }
    }
  }

  private fun showUnavailable(webView: WebView) {
    replyProxy = null
    detachBridgeListener(webView)
    webView.stopLoading()
    webView.webViewClient = createLockedDownClient()
    webView.settings.javaScriptEnabled = false
    webView.settings.allowFileAccess = false
    webView.settings.allowContentAccess = false
    webView.loadDataWithBaseURL(null, UNAVAILABLE_HTML, "text/html", "utf-8", null)
  }

  private fun handleRenderProcessGone(deadView: WebView) {
    detachBridgeListener(deadView)
    if (hostWebView === deadView) {
      hostWebView = null
    }
    (deadView.parent as? ViewGroup)?.removeView(deadView)
    deadView.destroy()
    val container = panelContainer ?: return
    container.removeAllViews()
    val fallback = TextView(container.context).apply {
      layoutParams = FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT,
      )
      setBackgroundColor(PANEL_BACKGROUND)
      setTextColor(Color.WHITE)
      setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
      val pad = (24 * resources.displayMetrics.density).toInt()
      setPadding(pad, pad, pad, pad)
      text = UNAVAILABLE_TEXT
    }
    container.addView(fallback)
  }

  private fun emptyNotFoundResponse(): WebResourceResponse {
    return WebResourceResponse(
      "text/plain",
      "utf-8",
      404,
      "Not found",
      emptyMap(),
      ByteArrayInputStream(ByteArray(0)),
    )
  }

  private fun interceptLocal(assetLoader: WebViewAssetLoader, url: Uri): WebResourceResponse {
    val empty = emptyNotFoundResponse()
    if (!isAssetUrl(url)) return empty
    return assetLoader.shouldInterceptRequest(url) ?: empty
  }

  private fun isTrustedOrigin(origin: Uri): Boolean {
    return SpatialOriginPolicy.isTrustedOrigin(
      scheme = origin.scheme,
      host = origin.host,
      port = origin.port,
      userInfo = origin.userInfo,
      path = origin.path,
    )
  }

  private fun isAssetUrl(url: Uri): Boolean {
    return SpatialOriginPolicy.isPanelAssetUrl(
      scheme = url.scheme,
      host = url.host,
      port = url.port,
      userInfo = url.userInfo,
      path = url.path,
    )
  }

  private fun isPanelDocumentUrl(url: Uri): Boolean {
    return SpatialOriginPolicy.isPanelDocumentUrl(
      scheme = url.scheme,
      host = url.host,
      port = url.port,
      userInfo = url.userInfo,
      path = url.path,
    )
  }

  private fun onHostMessage(
    message: WebMessageCompat,
    sourceOrigin: Uri,
    isMainFrame: Boolean,
    proxy: JavaScriptReplyProxy,
  ) {
    if (!isMainFrame || !isTrustedOrigin(sourceOrigin)) {
      Log.w(TAG, "rejected_origin")
      return
    }
    if (message.type != WebMessageCompat.TYPE_STRING) {
      Log.w(TAG, "rejected_message_type")
      return
    }
    val raw = message.data ?: return
    val command = PanelProtocol.parseCommand(raw)
    if (command == null) {
      Log.w(TAG, "rejected_payload")
      return
    }
    replyProxy = proxy
    when (command) {
      PanelCommand.Ready -> publishSnapshot()
      is PanelCommand.Submit -> {
        if (!chatState.appendMessage(command.text)) {
          Log.e(TAG, "snapshot_too_large")
        }
        publishSnapshot()
      }
      PanelCommand.Recenter -> {
        recenterRequested.set(true)
        publishSnapshot()
      }
    }
  }

  private fun publishSnapshot() {
    val proxy = replyProxy ?: return
    val payload = chatState.snapshotJson()
    if (payload.length > SpatialHostConfig.SNAPSHOT_MAX_CHARS) {
      Log.e(TAG, "snapshot_too_large")
      return
    }
    proxy.postMessage(payload)
  }

  private fun viewerIsTracked(pose: Pose): Boolean {
    return pose.t.y > SpatialHostConfig.MIN_TRACKED_EYE_HEIGHT_M
  }

  private fun placeInFrontOfViewer(trigger: String): Boolean {
    val panel = panelEntity ?: return false
    if (!panel.hasComponent<Transform>()) return false
    val viewer = scene.getViewerPose()
    val look = viewer.q * Vector3(0f, 0f, 1f)
    val placement = PanelPlacementCalculator.computeFrontPose(
      viewerPos = Vec3(viewer.t.x, viewer.t.y, viewer.t.z),
      viewerLookForward = Vec3(look.x, look.y, look.z),
    )
    if (placement == null) {
      if (!loggedUntrackedPose && !viewerIsTracked(viewer)) {
        loggedUntrackedPose = true
        Log.i(
          TAG,
          "viewer_pose_untracked trigger=$trigger viewer=${viewer.t.x},${viewer.t.y},${viewer.t.z}",
        )
      }
      return false
    }
    loggedUntrackedPose = false
    val targetPos = Vector3(placement.position.x, placement.position.y, placement.position.z)
    val toViewerX = placement.forwardToViewer.x
    val toViewerZ = placement.forwardToViewer.z
    val toLength = 1f
    val face = Quaternion.fromDirection(toViewerX / toLength, 0f, toViewerZ / toLength)
      .removePitchAndRoll()
      .normalize()
    panel.setComponent(Transform(Pose(targetPos, face)))
    yawFollower.reset()
    hasPlaced = true
    val panelForward = face * Vector3(0f, 0f, 1f)
    val forwardLength = YawFollower.horizontalLength(panelForward.x, panelForward.z)
    val dot = if (forwardLength < 0.001f) {
      0f
    } else {
      (panelForward.x / forwardLength) * placement.forwardToViewer.x +
        (panelForward.z / forwardLength) * placement.forwardToViewer.z
    }
    Log.i(
      TAG,
      "placed_panel trigger=$trigger viewer=${viewer.t.x},${viewer.t.y},${viewer.t.z} " +
        "pos=${targetPos.x},${targetPos.y},${targetPos.z} " +
        "panelForward=${panelForward.x / forwardLength.coerceAtLeast(0.001f)},0," +
        "${panelForward.z / forwardLength.coerceAtLeast(0.001f)} dot=$dot",
    )
    return true
  }

  private fun yawTowardViewer(pose: Pose, viewer: Pose, dtSeconds: Float): Quaternion? {
    val forward = pose.q * Vector3(0f, 0f, 1f)
    val nextDir = yawFollower.stepDirection(
      forwardX = forward.x,
      forwardZ = forward.z,
      toViewerX = viewer.t.x - pose.t.x,
      toViewerZ = viewer.t.z - pose.t.z,
      dtSeconds = dtSeconds,
    ) ?: return null
    return Quaternion.fromDirection(nextDir.x, 0f, nextDir.z)
      .removePitchAndRoll()
      .normalize()
  }

  private fun applyPanelLayerZIndex(sceneObject: PanelSceneObject): Boolean {
    val layer = sceneObject.layer ?: return false
    layer.setZIndex(SpatialHostConfig.PANEL_LAYER_Z_INDEX)
    if (!panelLayerConfigured) {
      panelLayerConfigured = true
      Log.i(TAG, "panel_layer_configured zIndex=${SpatialHostConfig.PANEL_LAYER_Z_INDEX}")
    }
    return true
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
