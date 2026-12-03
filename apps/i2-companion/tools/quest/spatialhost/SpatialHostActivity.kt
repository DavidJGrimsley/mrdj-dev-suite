package com.mrdj.i2companion

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.util.TypedValue
import android.view.MotionEvent
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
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
import com.meta.spatial.core.Query
import com.meta.spatial.core.SpatialFeature
import com.meta.spatial.core.SystemBase
import com.meta.spatial.core.SystemDependencies
import com.meta.spatial.core.SystemDependencyConfig
import com.meta.spatial.core.Vector3
import com.meta.spatial.isdk.IsdkDefaultCursorSystem
import com.meta.spatial.isdk.IsdkPanelDimensions
import com.meta.spatial.isdk.IsdkSystem
import com.meta.spatial.runtime.ReferenceSpace
import com.meta.spatial.toolkit.Animated
import com.meta.spatial.toolkit.AppSystemActivity
import com.meta.spatial.toolkit.AvatarSystem
import com.meta.spatial.toolkit.Controller
import com.meta.spatial.toolkit.DpPerMeterDisplayOptions
import com.meta.spatial.toolkit.Mesh
import com.meta.spatial.toolkit.MeshCollision
import com.meta.spatial.toolkit.Panel
import com.meta.spatial.toolkit.PanelInputOptions
import com.meta.spatial.toolkit.PanelRegistration
import com.meta.spatial.toolkit.PanelRenderMode
import com.meta.spatial.toolkit.PanelStyleOptions
import com.meta.spatial.toolkit.PlaybackState
import com.meta.spatial.toolkit.PlaybackType
import com.meta.spatial.toolkit.QuadShapeOptions
import com.meta.spatial.toolkit.Scale
import com.meta.spatial.toolkit.SceneObjectSystem
import com.meta.spatial.toolkit.TickDataModelSystem
import com.meta.spatial.toolkit.TickTransformSystem
import com.meta.spatial.toolkit.Transform
import com.meta.spatial.toolkit.UIPanelRenderOptions
import com.meta.spatial.toolkit.UIPanelSettings
import com.meta.spatial.toolkit.ViewPanelRegistration
import com.meta.spatial.toolkit.Visible
import com.meta.spatial.vr.LocomotionSystem
import com.meta.spatial.vr.VRFeature
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicBoolean

/**
 * One Meta Spatial SDK 0.15.0 activity for the spatialhost build type.
 * It is the only launched immersive activity in that variant. Home proof and
 * Viro stay on their own build types.
 *
 * The panel rotates around its center to face the viewer. Only startup,
 * explicit recenter, and a system recenter that leaves it out of view place
 * its center.
 *
 * A Spatial SDK panel faces along its local -Z: SDK 0.15.0 GrabbableSystem aims
 * +Z away from the head for panels. A mesh panel is a box that draws its texture
 * on every face, so a reversed panel still looks right.
 *
 * Meet Infie is an onboarding experience on this host, not a depth. A 3D Infie
 * floats above the panel as her own entity, never hittable, while the panel's
 * HTML carries her speech and the lesson controls. Completion is stored here.
 */
class SpatialHostActivity : AppSystemActivity() {

  companion object {
    private const val TAG = "I2SpatialHost"
    private const val BRIDGE_NAME = "i2Host"
    private val PANEL_FRONT_AXIS = Vector3(0f, 0f, -1f)
    private val PANEL_BACKGROUND = Color.rgb(0x0A, 0x08, 0x14)
    private const val UNAVAILABLE_TEXT = "This workspace cannot open on this headset."
    private const val UNAVAILABLE_HTML =
      "<!doctype html><html><head><meta charset=\"utf-8\"></head>" +
        "<body style=\"margin:0;background:#0a0814;color:#fff;font-family:sans-serif;\">" +
        "<p style=\"padding:24px;\">$UNAVAILABLE_TEXT</p>" +
        "</body></html>"
  }

  @Volatile private var panelEntity: Entity? = null
  @Volatile private var infieEntity: Entity? = null
  @Volatile private var reducedMotion = false
  private var infieAnimationReduced: Boolean? = null
  @Volatile private var infieClockStart = 0L
  private lateinit var meetInfie: MeetInfieState
  @Volatile private var sceneReady = false
  private var panelContainer: FrameLayout? = null
  private var hostWebView: WebView? = null
  private var webMessageListenerAttached = false
  private var replyProxy: JavaScriptReplyProxy? = null
  @Volatile private var hasPlaced = false
  private var loggedUntrackedPose = false
  private val recenterRequested = AtomicBoolean(false)
  private val recoverRequested = AtomicBoolean(false)
  private val yawFollower = YawFollower()
  private val faceUserSystem = FaceUserSystem()
  private val chatState = BoundedChatState()
  private var lastModelCheck = 0L
  private var lastModelState: String? = null
  private var lastPointerLog = 0L

  override fun registerSystemFeatures(): List<SpatialFeature> {
    return super.registerSystemFeatures() + listOf(
      VRFeature(this, handMicrogestureLocomotion = false),
    )
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val prefs = getSharedPreferences(SpatialHostConfig.PREFS_NAME, Context.MODE_PRIVATE)
    val stored = PersistedOnboarding.fromStored(
      schema = prefs.getInt(SpatialHostConfig.PREF_SCHEMA, 0),
      status = prefs.getString(SpatialHostConfig.PREF_MEET_INFIE_STATUS, null),
      level = prefs.getInt(SpatialHostConfig.PREF_MEET_INFIE_LEVEL, 0),
      motion = prefs.getString(SpatialHostConfig.PREF_REDUCED_MOTION, null),
    )
    meetInfie = MeetInfieState(stored) { next ->
      prefs.edit()
        .putInt(SpatialHostConfig.PREF_SCHEMA, SpatialHostConfig.PREFS_SCHEMA)
        .putString(SpatialHostConfig.PREF_MEET_INFIE_STATUS, next.status.wire)
        .putInt(SpatialHostConfig.PREF_MEET_INFIE_LEVEL, next.level)
        .putString(SpatialHostConfig.PREF_REDUCED_MOTION, next.motion.wire)
        .apply()
    }
    refreshReducedMotion()
    systemManager.registerSystem(faceUserSystem)
    Log.i(
      TAG,
      "activity_created exclusiveRuntime=true experience=${meetInfie.mode.wire} " +
        "status=${meetInfie.persisted.status.wire}",
    )
  }

  override fun onResume() {
    super.onResume()
    hostWebView?.apply {
      onResume()
      invalidate()
    }
    if (refreshReducedMotion()) publishSnapshot()
  }

  override fun onPause() {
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
    recoverRequested.set(true)
  }

  override fun onRecenter(isUserInitiated: Boolean) {
    super.onRecenter(isUserInitiated)
    if (isUserInitiated) recenterRequested.set(true) else recoverRequested.set(true)
    Log.i(TAG, "system_recenter userInitiated=$isUserInitiated")
  }

  override fun registerPanels(): List<PanelRegistration> {
    return listOf(
      ViewPanelRegistration(
        registrationId = R.id.spatial_host_panel,
        dynamicViewCreator = { _, context -> createPanelView(context) },
        settingsCreator = {
          UIPanelSettings(
            shape = QuadShapeOptions(
              width = SpatialHostConfig.PANEL_WIDTH_M,
              height = SpatialHostConfig.PANEL_HEIGHT_M,
            ),
            display = DpPerMeterDisplayOptions(
              dpPerMeter = SpatialHostConfig.PANEL_DP_PER_M,
              resolutionScale = SpatialHostConfig.PANEL_RESOLUTION_SCALE,
            ),
            // The compositor quad was invisible even while its WebView was drawing.
            // Render the WebView texture in the same eye buffer as the controller ray.
            rendering = UIPanelRenderOptions(renderMode = PanelRenderMode.Mesh()),
            style = PanelStyleOptions(com.meta.spatial.toolkit.R.style.SpatialSDKTransparentTheme),
            input = PanelInputOptions(),
          )
        },
        panelSetupWithRootView = { rootView, sceneObject, _ ->
          rootView.setBackgroundColor(PANEL_BACKGROUND)
          sceneObject.display?.presentation?.window?.setBackgroundDrawable(
            ColorDrawable(PANEL_BACKGROUND),
          )
          Log.i(
            TAG,
            "panel_setup_complete mode=mesh hasLayer=${sceneObject.layer != null} " +
              "hasDisplay=${sceneObject.display != null}",
          )
        },
      ),
    )
  }

  override fun onSceneReady() {
    super.onSceneReady()
    scene.setReferenceSpace(ReferenceSpace.LOCAL_FLOOR)
    scene.enableHolePunching(false)
    scene.setLightingEnvironment(
      ambientColor = Vector3(1.15f, 1.20f, 1.28f),
      sunColor = Vector3(1.65f, 1.65f, 1.65f),
      sunDirection = -Vector3(1.0f, 3.0f, -2.0f),
      environmentIntensity = 1.0f,
    )
    systemManager.findSystem<AvatarSystem>().apply {
      setShowControllers(true)
      setShowHands(true)
      Log.i(TAG, "device_visuals controllers=${getShowControllers()} hands=${getShowHands()}")
    }
    systemManager.tryFindSystem<IsdkSystem>()?.apply {
      active = true
      Log.i(TAG, "interaction_sdk_active=$active")
      if (BuildConfig.DEBUG) {
        registerObserver { event ->
          val now = SystemClock.uptimeMillis()
          if (now - lastPointerLog >= 1000L) {
            lastPointerLog = now
            Log.i(
              TAG,
              "pointer_event type=${event.type} pointerType=${event.pointerType} " +
                "source=${event.source.id} hit=${event.hitInfo.entity?.id} " +
                "distance=${event.hitInfo.distance}",
            )
          }
        }
      }
    } ?: Log.e(TAG, "interaction_sdk_missing")
    systemManager.tryFindSystem<IsdkDefaultCursorSystem>()?.apply {
      enableInput(true)
      Log.i(TAG, "interaction_sdk_cursor_enabled")
    } ?: Log.e(TAG, "interaction_sdk_cursor_missing")
    systemManager.tryFindSystem<LocomotionSystem>()?.enableLocomotion(false)
    // Show the panel before head tracking arrives so entry is never an empty
    // scene. The first tracked pose moves it in front of the viewer.
    val startPose = Pose(
      Vector3(
        0f,
        SpatialHostConfig.DEFAULT_EYE_HEIGHT_M - SpatialHostConfig.PANEL_BELOW_EYE_M,
        SpatialHostConfig.WORKSPACE_DISTANCE_M,
      ),
      panelRotationFacing(0f, -1f),
    )
    panelEntity = Entity.create(
      Panel(R.id.spatial_host_panel),
      Transform(startPose),
      Visible(true),
    )
    // Infie is a separate entity with no collider, so every ray reaches the panel.
    val reduced = reducedMotion
    infieEntity = Entity.create(
      Mesh(
        mesh = Uri.parse(SpatialHostConfig.INFIE_MODEL_URI),
        hittable = MeshCollision.NoCollision,
      ),
      Scale(Vector3(SpatialHostConfig.INFIE_SCALE, SpatialHostConfig.INFIE_SCALE, SpatialHostConfig.INFIE_SCALE)),
      infieAnimation(reduced),
      Transform(infiePose(startPose, null, 0f)),
      Visible(true),
    )
    infieAnimationReduced = reduced
    infieClockStart = System.nanoTime()
    sceneReady = true
    Log.i(TAG, "scene_ready referenceSpace=LOCAL_FLOOR")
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

  private fun createPanelView(context: Context): FrameLayout {
    val container = FrameLayout(context).apply {
      layoutParams = ViewGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT,
      )
      setBackgroundColor(PANEL_BACKGROUND)
    }
    panelContainer = container
    val webView = PanelWebView(context).apply {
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
    if (BuildConfig.DEBUG) {
      webView.setOnTouchListener { _, event ->
        if (event.actionMasked != MotionEvent.ACTION_MOVE) {
          Log.i(TAG, "panel_web_touch action=${event.actionMasked}")
        }
        false
      }
      webView.setOnHoverListener { _, event ->
        if (event.actionMasked != MotionEvent.ACTION_HOVER_MOVE) {
          Log.i(TAG, "panel_web_hover action=${event.actionMasked}")
        }
        false
      }
    }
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
        if (BuildConfig.DEBUG && view != null) logPanelTextInput(view)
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
      PanelCommand.Ready -> {
        publishSnapshot()
        Log.i(TAG, "panel_bridge_ready")
      }
      is PanelCommand.Submit -> {
        if (!meetInfie.acceptsChat()) {
          Log.w(TAG, "rejected_chat_outside_lesson_step")
        } else if (!chatState.appendMessage(command.text)) {
          Log.e(TAG, "snapshot_too_large")
        } else {
          meetInfie.noteChatSent()
        }
        publishSnapshot()
      }
      PanelCommand.Recenter -> {
        if (BuildConfig.DEBUG) Log.i(TAG, "panel_recenter_requested")
        recenterRequested.set(true)
        publishSnapshot()
      }
      PanelCommand.OnboardingNext, PanelCommand.OnboardingBack -> {
        val leavingChat = meetInfie.stepId == "chat"
        val moved = if (command == PanelCommand.OnboardingNext) meetInfie.next() else meetInfie.back()
        if (moved) {
          if (leavingChat) hideSoftKeyboard()
          Log.i(TAG, "meet_infie_step step=${meetInfie.stepId}")
        }
        publishSnapshot()
      }
      PanelCommand.OnboardingTarget -> {
        meetInfie.target()
        publishSnapshot()
      }
      PanelCommand.OnboardingComplete -> {
        if (meetInfie.complete()) {
          hideSoftKeyboard()
          Log.i(TAG, "meet_infie_completed level=${meetInfie.persisted.level}")
        }
        publishSnapshot()
      }
      PanelCommand.OnboardingSkip -> {
        if (meetInfie.skip()) {
          hideSoftKeyboard()
          Log.i(TAG, "meet_infie_left status=${meetInfie.persisted.status.wire}")
        }
        publishSnapshot()
      }
      PanelCommand.OnboardingReplay -> {
        if (meetInfie.startReplay()) {
          hideSoftKeyboard()
          Log.i(TAG, "meet_infie_replay")
        }
        publishSnapshot()
      }
      is PanelCommand.ReducedMotion -> {
        meetInfie.setMotion(command.preference)
        refreshReducedMotion()
        publishSnapshot()
      }
    }
  }

  /** Returns true when the effective reduced-motion flag changed. */
  private fun refreshReducedMotion(): Boolean {
    val animatorScale = try {
      Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    } catch (_: Throwable) {
      1f
    }
    val next = meetInfie.reducedMotion(systemAnimationsOff = animatorScale == 0f)
    val changed = next != reducedMotion
    reducedMotion = next
    return changed
  }

  private fun hideSoftKeyboard() {
    val webView = hostWebView ?: return
    val imm = webView.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
    imm?.hideSoftInputFromWindow(webView.windowToken, 0)
  }

  private fun publishSnapshot() {
    val proxy = replyProxy ?: return
    val payload = chatState.snapshotJson(meetInfie.experienceJson(reducedMotion))
    if (payload.length > SpatialHostConfig.SNAPSHOT_MAX_CHARS) {
      Log.e(TAG, "snapshot_too_large")
      return
    }
    proxy.postMessage(payload)
  }

  private fun viewerIsTracked(pose: Pose): Boolean {
    return pose.t.y > SpatialHostConfig.MIN_TRACKED_EYE_HEIGHT_M
  }

  @Synchronized
  private fun placeInFrontOfViewer(trigger: String): Boolean {
    if (!sceneReady) return false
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
    val face = panelRotationFacing(toViewerX, toViewerZ)
    val panel = panelEntity ?: return false
    if (!panel.hasComponent<Transform>()) return false
    panel.setComponent(Transform(Pose(targetPos, face)))
    yawFollower.reset()
    hasPlaced = true
    if (trigger == "recenter") {
      // The lesson's recenter step passes only once the panel has actually moved.
      runOnUiThread {
        if (meetInfie.noteRecentered()) publishSnapshot()
      }
    }
    val panelFront = face * PANEL_FRONT_AXIS
    val forwardLength = YawFollower.horizontalLength(panelFront.x, panelFront.z)
    val dot = if (forwardLength < 0.001f) {
      0f
    } else {
      (panelFront.x / forwardLength) * placement.forwardToViewer.x +
        (panelFront.z / forwardLength) * placement.forwardToViewer.z
    }
    Log.i(
      TAG,
      "placed_panel trigger=$trigger viewer=${viewer.t.x},${viewer.t.y},${viewer.t.z} " +
        "pos=${targetPos.x},${targetPos.y},${targetPos.z} " +
        "panelFront=${panelFront.x / forwardLength.coerceAtLeast(0.001f)},0," +
        "${panelFront.z / forwardLength.coerceAtLeast(0.001f)} dot=$dot",
    )
    return true
  }

  private fun yawTowardViewer(pose: Pose, viewer: Pose, dtSeconds: Float): Quaternion? {
    val front = pose.q * PANEL_FRONT_AXIS
    val nextDir = yawFollower.stepDirection(
      forwardX = front.x,
      forwardZ = front.z,
      toViewerX = viewer.t.x - pose.t.x,
      toViewerZ = viewer.t.z - pose.t.z,
      dtSeconds = dtSeconds,
    ) ?: return null
    return panelRotationFacing(nextDir.x, nextDir.z)
  }

  private fun infieAnimation(reduced: Boolean): Animated {
    return Animated(
      startTime = System.currentTimeMillis(),
      pausedTime = 0f,
      playbackState = if (reduced) PlaybackState.PAUSED else PlaybackState.PLAYING,
      playbackType = PlaybackType.LOOP,
      track = 0,
    )
  }

  /** Infie's pose from the panel's: perched above its upper-left, eyes toward the viewer. */
  private fun infiePose(panelPose: Pose, viewer: Pose?, bob: Float): Pose {
    val front = panelPose.q * PANEL_FRONT_AXIS
    val right = panelPose.q * Vector3(1f, 0f, 0f)
    val frontLength = YawFollower.horizontalLength(front.x, front.z).coerceAtLeast(0.001f)
    val rightLength = YawFollower.horizontalLength(right.x, right.z).coerceAtLeast(0.001f)
    val perch = InfiePlacementCalculator.perch(
      panelPos = Vec3(panelPose.t.x, panelPose.t.y, panelPose.t.z),
      panelFront = HorizontalDir(front.x / frontLength, front.z / frontLength),
      panelRight = HorizontalDir(right.x / rightLength, right.z / rightLength),
      bobMeters = bob,
      viewerPos = viewer?.let { Vec3(it.t.x, it.t.y, it.t.z) },
    )
    val facing = InfiePlacementCalculator.facingDirection(perch.faceX, perch.faceZ)
    return Pose(
      Vector3(perch.position.x, perch.position.y, perch.position.z),
      infieRotationFacing(facing.x, facing.z),
    )
  }

  /** Yaw that points Infie's eyes (her local +Z) along the horizontal direction. */
  private fun infieRotationFacing(faceX: Float, faceZ: Float): Quaternion {
    return Quaternion.fromDirection(faceX, 0f, faceZ)
      .removePitchAndRoll()
      .normalize()
  }

  private fun updateInfie(viewer: Pose?, tracked: Boolean) {
    val infie = infieEntity ?: return
    val panel = panelEntity ?: return
    if (!infie.hasComponent<Transform>() || !panel.hasComponent<Transform>()) return
    val reduced = reducedMotion
    if (infieAnimationReduced != reduced) {
      infie.setComponent(infieAnimation(reduced))
      infieAnimationReduced = reduced
      Log.i(TAG, "infie_motion reduced=$reduced")
    }
    val elapsed = (System.nanoTime() - infieClockStart) / 1_000_000_000f
    val bob = InfiePlacementCalculator.bob(elapsed, reduced)
    val panelPose = panel.getComponent<Transform>().transform
    infie.setComponent(Transform(infiePose(panelPose, if (tracked) viewer else null, bob)))
  }

  /** Yaw that points the panel's front (local -Z) along the horizontal direction. */
  private fun panelRotationFacing(frontX: Float, frontZ: Float): Quaternion {
    return Quaternion.fromDirection(-frontX, 0f, -frontZ)
      .removePitchAndRoll()
      .normalize()
  }

  private fun recoverPanelIfOutOfView(panelPose: Pose, viewer: Pose): Boolean {
    val look = viewer.q * Vector3(0f, 0f, 1f)
    val outOfView = PanelPlacementCalculator.isOutOfView(
      viewerPos = Vec3(viewer.t.x, viewer.t.y, viewer.t.z),
      viewerLookForward = Vec3(look.x, look.y, look.z),
      panelPos = Vec3(panelPose.t.x, panelPose.t.y, panelPose.t.z),
    )
    return outOfView && placeInFrontOfViewer("recover")
  }

  /** Logs which input events the page receives, never their text. */
  private fun logPanelTextInput(webView: WebView) {
    webView.evaluateJavascript(
      "['focusin','focusout','beforeinput','input','compositionstart','compositionend']" +
        ".forEach(function(name){document.addEventListener(name,function(event){" +
        "var value=event.target&&event.target.value;" +
        "console.info('panel_text_event '+name+' type='+(event.inputType||'')+" +
        "' length='+(value?value.length:0));},true);});",
      null,
    )
  }

  private fun reportDeviceModels() {
    val now = SystemClock.uptimeMillis()
    if (now - lastModelCheck < 1000L) return
    lastModelCheck = now
    val objects = systemManager.findSystem<SceneObjectSystem>()
    val models = Query.where { has(Mesh.id) }.eval().mapNotNull { entity ->
      val uri = entity.getComponent<Mesh>().mesh.toString()
      if (!uri.startsWith("gfx:///model_fb/controller/")) return@mapNotNull null
      val model = objects.getSceneObject(entity)
      val loaded = model != null && model.isDone && !model.isCompletedExceptionally
      val visible = entity.hasComponent<Visible>() && entity.getComponent<Visible>().isVisible
      "${uri.substringAfterLast('/')}/loaded=$loaded/visible=$visible"
    }.joinToString(",")
    val devices = Query.where { has(Controller.id) }.eval().joinToString(",") {
      val controller = it.getComponent<Controller>()
      "${controller.type}/active=${controller.isActive}"
    }
    val interaction = systemManager.tryFindSystem<IsdkSystem>()
    val cursor = systemManager.tryFindSystem<IsdkDefaultCursorSystem>()
    val surface = panelEntity?.let { panel ->
      if (!panel.hasComponent<IsdkPanelDimensions>()) {
        "missing"
      } else {
        val size = panel.getComponent<IsdkPanelDimensions>().dimensions
        "${size.x}x${size.y}"
      }
    }
    val state =
      "panelSurface=$surface interactionSdk=${interaction?.active} cursorPresent=${cursor != null} " +
        "devices=[$devices] models=[$models]"
    if (state != lastModelState) {
      lastModelState = state
      Log.i(TAG, "device_model_state $state")
    }
  }

  /**
   * Keeps a text field connected while the system keyboard is open.
   *
   * When the keyboard opens, Horizon OS moves window focus from the panel's
   * display to its own placeholder window. WebView answers a focus loss by
   * forgetting the field, then restarts input on the first key. The system
   * refuses that restart because the panel's display is not focused, so the
   * keyboard keeps a dead connection and every later key is lost. A focus loss
   * is therefore held back while a field is being edited.
   */
  private class PanelWebView(context: Context) : WebView(context) {
    private var editing = false
    private var paused = false
    private var focusLossHeld = false

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? {
      val connection = super.onCreateInputConnection(outAttrs)
      editing = connection != null
      if (!editing) post { releaseHeldFocusLoss() }
      return connection
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
      focusLossHeld = !hasWindowFocus && editing && !paused
      if (BuildConfig.DEBUG) {
        Log.i(TAG, "panel_window_focus gained=$hasWindowFocus held=$focusLossHeld")
      }
      if (!focusLossHeld) super.onWindowFocusChanged(hasWindowFocus)
    }

    override fun onPause() {
      paused = true
      // End the edit with the keyboard: a connection kept across a pause is dead,
      // and tapping an already focused field would not create a new one.
      evaluateJavascript("document.activeElement && document.activeElement.blur()", null)
      releaseHeldFocusLoss()
      super.onPause()
    }

    override fun onResume() {
      paused = false
      super.onResume()
    }

    private fun releaseHeldFocusLoss() {
      if (!focusLossHeld) return
      focusLossHeld = false
      super.onWindowFocusChanged(false)
    }
  }

  private inner class FaceUserSystem : SystemBase() {
    @Volatile private var lastNanos = 0L

    fun resetTimer() {
      lastNanos = 0L
      infieClockStart = System.nanoTime()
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
      val panel = panelEntity ?: return
      if (!panel.hasComponent<Transform>()) return
      if (BuildConfig.DEBUG) reportDeviceModels()
      val now = System.nanoTime()
      val dt = if (lastNanos == 0L) 0f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
      lastNanos = now
      movePanel(panel, dt)
      val viewer = scene.getViewerPose()
      updateInfie(viewer, viewerIsTracked(viewer))
    }

    private fun movePanel(panel: Entity, dt: Float) {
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
      val pose = panel.getComponent<Transform>().transform
      val viewer = scene.getViewerPose()
      if (viewerIsTracked(viewer) && recoverRequested.getAndSet(false)) {
        if (recoverPanelIfOutOfView(pose, viewer)) return
      }
      val next = if (viewerIsTracked(viewer)) yawTowardViewer(pose, viewer, dt) else null
      if (next != null) panel.setComponent(Transform(Pose(pose.t, next)))
    }
  }
}
