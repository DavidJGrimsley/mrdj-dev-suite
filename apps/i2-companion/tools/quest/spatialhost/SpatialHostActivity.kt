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
import com.meta.spatial.runtime.AlphaMode
import com.meta.spatial.runtime.BlendMode
import com.meta.spatial.runtime.ButtonBits
import com.meta.spatial.runtime.PanelConfigOptions
import com.meta.spatial.runtime.ReferenceSpace
import com.meta.spatial.runtime.SceneMaterial
import com.meta.spatial.toolkit.Animated
import com.meta.spatial.toolkit.AppSystemActivity
import com.meta.spatial.toolkit.AvatarSystem
import com.meta.spatial.toolkit.Controller
import com.meta.spatial.toolkit.ControllerType
import com.meta.spatial.toolkit.DpPerMeterDisplayOptions
import com.meta.spatial.toolkit.Mesh
import com.meta.spatial.toolkit.MeshCollision
import com.meta.spatial.toolkit.Panel
import com.meta.spatial.toolkit.PanelInputOptions
import com.meta.spatial.toolkit.PanelRegistration
import com.meta.spatial.toolkit.PanelRenderMode
import com.meta.spatial.toolkit.PanelSettings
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
import java.util.EnumMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * One Meta Spatial SDK 0.15.0 activity for the spatialhost build type.
 * It is the only launched immersive activity in that variant. Home proof and
 * Viro stay on their own build types.
 *
 * Panels rotate around their centers to face the viewer. Only startup, explicit
 * recenter, and a system recenter that leaves them out of view place their centers.
 *
 * A Spatial SDK panel faces along its local -Z: SDK 0.15.0 GrabbableSystem aims
 * +Z away from the head for panels.
 *
 * The app opens on a sign-in panel, front and center. The demo account is checked
 * here and kept only for this activity's life. After sign-in, a large 3D Infie fades
 * in where the panel was, swirls in front of the viewer, circles them a full turn and
 * lands left of center. This runs on every sign-in, even when the lesson was finished
 * or skipped before (then it is a replay that awards nothing new). Then the lesson's
 * floating messages fade in on her right. They are a second mesh panel with no glass
 * frame whose page is transparent, blended as premultiplied alpha
 * ([SpatialHostConfig.MESSAGES_BLEND]) so only the messages themselves are drawn and
 * their page can fade them in. Home (the full panel) appears on her right only after
 * the lesson ends with Enter Home, or when the user chooses Skip/Exit tutorial.
 *
 * The right controller's A button continues the lesson: the messages panel drops A
 * from its click buttons, and the host forwards each A press to that page instead.
 *
 * Meet Infie is an onboarding experience on this host, not a depth. Infie is her
 * own entity, never hittable, while the panels' HTML carries her speech and the
 * lesson controls. Completion is stored here.
 */
class SpatialHostActivity : AppSystemActivity() {

  companion object {
    private const val TAG = "I2SpatialHost"
    private const val BRIDGE_NAME = "i2Host"
    private val PANEL_FRONT_AXIS = Vector3(0f, 0f, -1f)
    private val PANEL_BACKGROUND = Color.rgb(0x0A, 0x08, 0x14)
    /** The SDK alpha mode for [SpatialHostConfig.MESSAGES_BLEND]; the page fades only when it blends. */
    private val MESSAGES_ALPHA_MODE: AlphaMode = when (SpatialHostConfig.MESSAGES_BLEND) {
      "premultiplied" -> AlphaMode.PREMULTIPLIED
      else -> AlphaMode.MASKED
    }
    private const val UNAVAILABLE_TEXT = "This workspace cannot open on this headset."
    private const val UNAVAILABLE_HTML =
      "<!doctype html><html><head><meta charset=\"utf-8\"></head>" +
        "<body style=\"margin:0;background:#0a0814;color:#fff;font-family:sans-serif;\">" +
        "<p style=\"padding:24px;\">$UNAVAILABLE_TEXT</p>" +
        "</body></html>"
  }

  /** The two pages of the shared panel bundle. */
  private enum class Surface(val query: String, val background: Int) {
    /** Sign-in, and the full panel after the lesson. */
    MAIN("", PANEL_BACKGROUND),
    /** The lesson's floating messages, on a transparent page that knows how it is blended. */
    MESSAGES("surface=messages&blend=${SpatialHostConfig.MESSAGES_BLEND}", Color.TRANSPARENT),
  }

  private class SurfaceViews {
    var container: FrameLayout? = null
    var webView: WebView? = null
    var listenerAttached = false
    /** Read on the system thread to know whether the page can receive the lesson. */
    @Volatile var replyProxy: JavaScriptReplyProxy? = null
  }

  /**
   * The messages panel: no glass frame and a blended alpha mode, so transparent pixels
   * show nothing and the page's partial alpha (its fade-in) blends. Android WebView
   * output is premultiplied, hence PREMULTIPLIED. A is left out of its click buttons
   * because A continues the lesson.
   */
  private object FloatingMessagesPanelSettings : PanelSettings {
    override fun toPanelConfigOptions(): PanelConfigOptions {
      return UIPanelSettings(
        shape = QuadShapeOptions(
          width = SpatialHostConfig.MESSAGES_WIDTH_M,
          height = SpatialHostConfig.MESSAGES_HEIGHT_M,
        ),
        display = DpPerMeterDisplayOptions(
          dpPerMeter = SpatialHostConfig.PANEL_DP_PER_M,
          resolutionScale = SpatialHostConfig.PANEL_RESOLUTION_SCALE,
        ),
        rendering = UIPanelRenderOptions(renderMode = PanelRenderMode.Mesh()),
        style = PanelStyleOptions(com.meta.spatial.toolkit.R.style.SpatialSDKTransparentTheme),
        input = PanelInputOptions(
          clickButtons = PanelConfigOptions.DEFAULT_CLICK_BUTTONS and ButtonBits.ButtonA.inv(),
        ),
      ).toPanelConfigOptions().apply {
        includeGlass = false
        alphaMode = MESSAGES_ALPHA_MODE
      }
    }
  }

  @Volatile private var panelEntity: Entity? = null
  @Volatile private var messagesEntity: Entity? = null
  @Volatile private var infieEntity: Entity? = null
  @Volatile private var reducedMotion = false
  private var infieAnimationReduced: Boolean? = null
  @Volatile private var infieClockStart = 0L
  private lateinit var meetInfie: MeetInfieState
  private val session = HostSession()
  /** Mirrors meetInfie.mode for the system thread; written on the UI thread. */
  @Volatile private var lessonMode = true
  /** The spot in front of the viewer where sign-in sits; every other slot is around it. */
  @Volatile private var stageAnchor = PanelPlacement(
    position = Vec3(
      0f,
      SpatialHostConfig.DEFAULT_EYE_HEIGHT_M - SpatialHostConfig.PANEL_BELOW_EYE_M,
      SpatialHostConfig.WORKSPACE_DISTANCE_M,
    ),
    forwardToViewer = HorizontalDir(0f, -1f),
  )
  /** The layout last applied to the entities, on the system thread. */
  @Volatile private var appliedLayout: HostLayout? = null
  private var infieMaterialsUsable: Boolean? = null
  private var infieMaterialsTouched = false
  private var infieAppliedOpacity = -1f
  @Volatile private var sceneReady = false
  private val surfaces = EnumMap<Surface, SurfaceViews>(Surface::class.java).apply {
    Surface.entries.forEach { put(it, SurfaceViews()) }
  }
  @Volatile private var hasPlaced = false
  private var loggedUntrackedPose = false
  private val recenterRequested = AtomicBoolean(false)
  private val recoverRequested = AtomicBoolean(false)
  private val mainYaw = YawFollower()
  private val messagesYaw = YawFollower()
  private val continueGate = ContinueButtonGate()
  /** The A debounce counts from here, so its Float seconds stay precise however long the device has been up. */
  private val inputClockOrigin = SystemClock.uptimeMillis()
  private val faceUserSystem = FaceUserSystem()
  private val chatState = BoundedChatState()
  private var lastModelCheck = 0L
  private var lastModelState: String? = null
  private var lastPointerLog = 0L
  private var lastPhase: String? = null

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
    lessonMode = meetInfie.mode == ExperienceMode.MEET_INFIE
    refreshReducedMotion()
    systemManager.registerSystem(faceUserSystem)
    Log.i(
      TAG,
      "activity_created exclusiveRuntime=true experience=${meetInfie.mode.wire} " +
        "status=${meetInfie.persisted.status.wire} replay=${meetInfie.replay}",
    )
  }

  override fun onResume() {
    super.onResume()
    eachWebView {
      it.onResume()
      it.invalidate()
    }
    if (refreshReducedMotion()) publishSnapshot()
  }

  override fun onPause() {
    faceUserSystem.resetTimer()
    eachWebView { webView ->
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
        dynamicViewCreator = { _, context -> createPanelView(context, Surface.MAIN) },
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
            "panel_setup_complete surface=main mode=mesh hasLayer=${sceneObject.layer != null} " +
              "hasDisplay=${sceneObject.display != null}",
          )
        },
      ),
      ViewPanelRegistration(
        registrationId = R.id.spatial_host_messages,
        dynamicViewCreator = { _, context -> createPanelView(context, Surface.MESSAGES) },
        settingsCreator = { FloatingMessagesPanelSettings },
        panelSetupWithRootView = { rootView, sceneObject, _ ->
          rootView.setBackgroundColor(Color.TRANSPARENT)
          sceneObject.display?.presentation?.window?.setBackgroundDrawable(
            ColorDrawable(Color.TRANSPARENT),
          )
          Log.i(
            TAG,
            "panel_setup_complete surface=messages mode=mesh hasLayer=${sceneObject.layer != null} " +
              "hasDisplay=${sceneObject.display != null}",
          )
          // Configured, not proof: only a worn headset shows whether the fade blends.
          Log.i(
            TAG,
            "messages_panel_config alphaMode=${MESSAGES_ALPHA_MODE.name} includeGlass=false " +
              "blend=${SpatialHostConfig.MESSAGES_BLEND}",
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
    val anchor = stageAnchor
    panelEntity = Entity.create(
      Panel(R.id.spatial_host_panel),
      Transform(panelPose(anchor)),
      Visible(true),
    )
    // The messages panel loads now so it is ready when Infie lands; hidden until then.
    messagesEntity = Entity.create(
      Panel(R.id.spatial_host_messages),
      Transform(panelPose(StageLayout.messages(anchor))),
      Visible(false),
    )
    // Infie is a separate entity with no collider, so every ray reaches the panels.
    // She stays hidden until sign-in succeeds.
    val reduced = reducedMotion
    infieEntity = Entity.create(
      Mesh(
        mesh = Uri.parse(SpatialHostConfig.INFIE_MODEL_URI),
        hittable = MeshCollision.NoCollision,
      ),
      Scale(Vector3(SpatialHostConfig.INFIE_SCALE, SpatialHostConfig.INFIE_SCALE, SpatialHostConfig.INFIE_SCALE)),
      infieAnimation(reduced),
      Transform(infiePose(InfieStand(anchor.position, anchor.forwardToViewer.x, anchor.forwardToViewer.z))),
      Visible(false),
    )
    infieAnimationReduced = reduced
    infieClockStart = System.nanoTime()
    sceneReady = true
    Log.i(TAG, "scene_ready referenceSpace=LOCAL_FLOOR")
  }

  override fun onDestroy() {
    val dead = surfaces.map { (surface, views) ->
      views.replyProxy = null
      val webView = views.webView
      views.webView = null
      views.container = null
      if (webView != null) {
        detachBridgeListener(webView, surface)
        webView.stopLoading()
        (webView.parent as? ViewGroup)?.removeView(webView)
      }
      webView
    }
    super.onDestroy()
    dead.filterNotNull().forEach { webView -> webView.destroy() }
  }

  private fun eachWebView(action: (WebView) -> Unit) {
    surfaces.values.forEach { views -> views.webView?.let(action) }
  }

  private fun createPanelView(context: Context, surface: Surface): FrameLayout {
    val views = surfaces.getValue(surface)
    val container = FrameLayout(context).apply {
      layoutParams = ViewGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT,
      )
      setBackgroundColor(surface.background)
    }
    views.container = container
    val webView = PanelWebView(context).apply {
      layoutParams = FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT,
      )
      setBackgroundColor(surface.background)
      isFocusable = true
      isFocusableInTouchMode = true
    }
    container.addView(webView)
    views.webView = webView
    if (BuildConfig.DEBUG) {
      webView.setOnTouchListener { _, event ->
        if (event.actionMasked != MotionEvent.ACTION_MOVE) {
          Log.i(TAG, "panel_web_touch surface=${surface.name} action=${event.actionMasked}")
        }
        false
      }
      webView.setOnHoverListener { _, event ->
        if (event.actionMasked != MotionEvent.ACTION_HOVER_MOVE) {
          Log.i(TAG, "panel_web_hover surface=${surface.name} action=${event.actionMasked}")
        }
        false
      }
    }
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
      Log.e(TAG, "web_message_listener_unavailable")
      showUnavailable(webView, surface)
      return container
    }
    configureHostWebView(webView, context, surface)
    return container
  }

  @SuppressLint("SetJavaScriptEnabled")
  private fun configureHostWebView(webView: WebView, context: Context, surface: Surface) {
    val views = surfaces.getValue(surface)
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
            "panel_console surface=${surface.name} level=${consoleMessage.messageLevel()} " +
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
        views.replyProxy = null
        Log.i(TAG, "panel_page_started surface=${surface.name} url=${url ?: ""}")
        super.onPageStarted(view, url, favicon)
      }

      override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        view?.setBackgroundColor(surface.background)
        if (surface == Surface.MAIN) view?.requestFocus()
        view?.invalidate()
        views.container?.invalidate()
        if (BuildConfig.DEBUG && view != null) logPanelTextInput(view)
        Log.i(
          TAG,
          "panel_page_finished surface=${surface.name} url=${url ?: ""} " +
            "size=${view?.width ?: 0}x${view?.height ?: 0}",
        )
      }

      override fun onReceivedError(
        view: WebView,
        request: WebResourceRequest,
        error: android.webkit.WebResourceError,
      ) {
        if (request.isForMainFrame) {
          views.replyProxy = null
          Log.e(TAG, "panel_load_failed surface=${surface.name} code=${error.errorCode}")
          showUnavailable(view, surface)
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
          views.replyProxy = null
          Log.e(TAG, "panel_http_error surface=${surface.name} status=${errorResponse.statusCode}")
          showUnavailable(view, surface)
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
        views.replyProxy = null
        Log.e(TAG, "panel_renderer_gone surface=${surface.name} didCrash=${detail.didCrash()}")
        handleRenderProcessGone(view, surface)
        return true
      }
    }
    try {
      WebViewCompat.addWebMessageListener(
        webView,
        BRIDGE_NAME,
        setOf(SpatialHostConfig.ASSET_ORIGIN),
        WebViewCompat.WebMessageListener { _, message, sourceOrigin, isMainFrame, proxy ->
          onHostMessage(surface, message, sourceOrigin, isMainFrame, proxy)
        },
      )
      views.listenerAttached = true
    } catch (error: UnsupportedOperationException) {
      Log.e(TAG, "web_message_listener_rejected")
      showUnavailable(webView, surface)
      return
    }
    val base = if (BuildConfig.DEBUG) {
      SpatialHostConfig.PANEL_DEBUG_URL
    } else {
      SpatialHostConfig.PANEL_URL
    }
    val initialUrl = when {
      surface.query.isEmpty() -> base
      base.contains('?') -> "$base&${surface.query}"
      else -> "$base?${surface.query}"
    }
    webView.loadUrl(initialUrl)
  }

  private fun detachBridgeListener(webView: WebView, surface: Surface) {
    val views = surfaces.getValue(surface)
    if (!views.listenerAttached) return
    views.listenerAttached = false
    if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
      WebViewCompat.removeWebMessageListener(webView, BRIDGE_NAME)
    }
  }

  private fun createLockedDownClient(surface: Surface): WebViewClient {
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
        handleRenderProcessGone(view, surface)
        return true
      }
    }
  }

  private fun showUnavailable(webView: WebView, surface: Surface) {
    surfaces.getValue(surface).replyProxy = null
    detachBridgeListener(webView, surface)
    webView.stopLoading()
    webView.webViewClient = createLockedDownClient(surface)
    webView.settings.javaScriptEnabled = false
    webView.settings.allowFileAccess = false
    webView.settings.allowContentAccess = false
    webView.setBackgroundColor(PANEL_BACKGROUND)
    webView.loadDataWithBaseURL(null, UNAVAILABLE_HTML, "text/html", "utf-8", null)
  }

  private fun handleRenderProcessGone(deadView: WebView, surface: Surface) {
    val views = surfaces.getValue(surface)
    detachBridgeListener(deadView, surface)
    if (views.webView === deadView) {
      views.webView = null
    }
    (deadView.parent as? ViewGroup)?.removeView(deadView)
    deadView.destroy()
    val container = views.container ?: return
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
    surface: Surface,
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
    surfaces.getValue(surface).replyProxy = proxy
    if (!session.isReady() && command.needsSignedIn()) {
      Log.w(TAG, "rejected_before_sign_in")
      publishSnapshot()
      return
    }
    when (command) {
      PanelCommand.Ready -> {
        publishSnapshot()
        Log.i(TAG, "panel_bridge_ready surface=${surface.name}")
      }
      is PanelCommand.SignIn -> {
        // Never log what was typed.
        // Every sign-in runs the tutorial: its entrance, then the lesson. A stored finish
        // or skip only makes it a replay; it never sends the user to Home.
        if (session.signIn(command.email, command.password)) {
          hideSoftKeyboard()
          Log.i(
            TAG,
            "signed_in demo=true lesson=${meetInfie.mode.wire} status=${meetInfie.persisted.status.wire} " +
              "replay=${meetInfie.replay} entrance=${session.entranceKind.name}",
          )
        } else {
          Log.i(TAG, "sign_in_rejected stage=${session.stage.wire}")
        }
        publishSnapshot()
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
        // Replay is the whole tutorial again: its entrance flight, then the lesson.
        if (meetInfie.startReplay()) {
          session.startReplayEntrance()
          hideSoftKeyboard()
          Log.i(TAG, "meet_infie_replay entrance=${session.entranceKind.name} stage=${session.stage.wire}")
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

  /** Lesson, chat and replay commands wait until Infie has landed after sign-in. */
  private fun PanelCommand.needsSignedIn(): Boolean = when (this) {
    PanelCommand.Ready,
    PanelCommand.Recenter,
    is PanelCommand.SignIn,
    is PanelCommand.ReducedMotion,
    -> false
    else -> true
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
    eachWebView { webView ->
      val imm = webView.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
      imm?.hideSoftInputFromWindow(webView.windowToken, 0)
    }
  }

  /** Sends the same state to both pages. Runs on the UI thread. */
  private fun publishSnapshot() {
    lessonMode = meetInfie.mode == ExperienceMode.MEET_INFIE
    val payload = chatState.snapshotJson(meetInfie.experienceJson(reducedMotion), session.json())
    if (payload.length > SpatialHostConfig.SNAPSHOT_MAX_CHARS) {
      Log.e(TAG, "snapshot_too_large")
      return
    }
    surfaces.values.forEach { views -> views.replyProxy?.postMessage(payload) }
  }

  /** Forwards a controller A press to the messages page, which treats it as Continue. Runs on the UI thread. */
  private fun postContinueInput() {
    val proxy = surfaces.getValue(Surface.MESSAGES).replyProxy ?: return
    if (!session.isReady() || meetInfie.mode != ExperienceMode.MEET_INFIE) return
    proxy.postMessage(PanelProtocol.CONTINUE_INPUT)
    Log.i(TAG, "controller_continue step=${meetInfie.stepId}")
  }

  private fun viewerIsTracked(pose: Pose): Boolean {
    return pose.t.y > SpatialHostConfig.MIN_TRACKED_EYE_HEIGHT_M
  }

  private fun desiredLayout(): HostLayout = HostLayout.of(session.stage, lessonMode)

  /** The main panel's spot for a layout: sign-in on the anchor, Home on Infie's right. */
  private fun mainPlacement(anchor: PanelPlacement, layout: HostLayout?): PanelPlacement =
    if (layout == null || layout == HostLayout.SIGN_IN) anchor else StageLayout.homePanel(anchor)

  /** The panel the viewer can see in this layout, if any. */
  private fun visiblePanel(layout: HostLayout?): Pair<Entity, YawFollower>? = when (layout) {
    HostLayout.ENTRANCE -> null
    HostLayout.LESSON -> messagesEntity?.let { it to messagesYaw }
    else -> panelEntity?.let { it to mainYaw }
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
    val panel = panelEntity ?: return false
    val messages = messagesEntity ?: return false
    if (!panel.hasComponent<Transform>() || !messages.hasComponent<Transform>()) return false
    stageAnchor = placement
    val layout = appliedLayout
    val mainPose = panelPose(mainPlacement(placement, layout))
    panel.setComponent(Transform(mainPose))
    messages.setComponent(Transform(panelPose(StageLayout.messages(placement))))
    mainYaw.reset()
    messagesYaw.reset()
    hasPlaced = true
    val shown = if (layout == HostLayout.LESSON) messages.getComponent<Transform>().transform else mainPose
    val panelFront = shown.q * PANEL_FRONT_AXIS
    val forwardLength = YawFollower.horizontalLength(panelFront.x, panelFront.z)
    val toViewerX = viewer.t.x - shown.t.x
    val toViewerZ = viewer.t.z - shown.t.z
    val toViewerLength = YawFollower.horizontalLength(toViewerX, toViewerZ)
    val dot = if (forwardLength < 0.001f || toViewerLength < 0.001f) {
      0f
    } else {
      (panelFront.x / forwardLength) * (toViewerX / toViewerLength) +
        (panelFront.z / forwardLength) * (toViewerZ / toViewerLength)
    }
    Log.i(
      TAG,
      "placed_panel trigger=$trigger layout=${layout ?: HostLayout.SIGN_IN} " +
        "viewer=${viewer.t.x},${viewer.t.y},${viewer.t.z} " +
        "anchor=${placement.position.x},${placement.position.y},${placement.position.z} " +
        "shown=${shown.t.x},${shown.t.y},${shown.t.z} dot=$dot",
    )
    return true
  }

  private fun yawTowardViewer(pose: Pose, viewer: Pose, follower: YawFollower, dtSeconds: Float): Quaternion? {
    val front = pose.q * PANEL_FRONT_AXIS
    val nextDir = follower.stepDirection(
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

  /** A panel at [placement], facing back toward the viewer. */
  private fun panelPose(placement: PanelPlacement): Pose {
    val p = placement.position
    val front = placement.forwardToViewer
    return Pose(Vector3(p.x, p.y, p.z), panelRotationFacing(front.x, front.z))
  }

  /** Infie's pose for a stand, eyes (her local +Z) along its facing direction. */
  private fun infiePose(stand: InfieStand): Pose {
    val facing = InfiePlacementCalculator.facingDirection(stand.faceX, stand.faceZ)
    return Pose(
      Vector3(stand.position.x, stand.position.y, stand.position.z),
      infieRotationFacing(facing.x, facing.z),
    )
  }

  /** Yaw that points Infie's eyes (her local +Z) along the horizontal direction. */
  private fun infieRotationFacing(faceX: Float, faceZ: Float): Quaternion {
    return Quaternion.fromDirection(faceX, 0f, faceZ)
      .removePitchAndRoll()
      .normalize()
  }

  /**
   * Advances the entrance and applies layout changes to the entities. Runs on the
   * system thread. Sign-in: main panel on the anchor. Entrance: every panel hidden
   * while Infie flies. Lesson: the floating messages on her right. Home: the full panel.
   */
  private fun applyLayout(dtSeconds: Float) {
    val wasWaiting = session.waitingForLesson
    val lessonSurfaceReady = surfaces.getValue(Surface.MESSAGES).replyProxy != null
    if (session.tick(dtSeconds, reducedMotion, lessonSurfaceReady)) {
      Log.i(
        TAG,
        "entrance_landed kind=${session.entranceKind.name} reduced=$reducedMotion " +
          "lesson=$lessonMode messagesBridge=$lessonSurfaceReady",
      )
      if (!lessonSurfaceReady) {
        // The lesson layout shows anyway (never Home), so the page's own error is visible.
        Log.w(TAG, "entrance_lesson_surface_timeout")
      }
      infieClockStart = System.nanoTime()
      // If the viewer looked away during the flight, bring the layout back in front.
      recoverRequested.set(true)
      runOnUiThread { publishSnapshot() }
    }
    if (!wasWaiting && session.waitingForLesson) {
      Log.w(TAG, "entrance_waiting_for_messages_bridge")
    }
    if (BuildConfig.DEBUG && session.stage == SessionStage.ENTRANCE) {
      val phase = InfieEntrance.phase(session.entranceSeconds, reducedMotion, session.entranceKind)
      if (phase != lastPhase) {
        lastPhase = phase
        Log.i(TAG, "entrance_phase $phase")
      }
    }
    val layout = desiredLayout()
    if (layout == appliedLayout) return
    val panel = panelEntity ?: return
    val messages = messagesEntity ?: return
    val infie = infieEntity ?: return
    if (!panel.hasComponent<Transform>() || !messages.hasComponent<Transform>() ||
      !infie.hasComponent<Transform>()
    ) {
      return
    }
    val previous = appliedLayout
    if (layout == HostLayout.ENTRANCE && session.entranceKind != EntranceKind.REPLAY) {
      // Infie appears where the sign-in panel was; aim the layout at the viewer's current spot.
      // A replay keeps the layout, so she starts exactly where she stands beside Home.
      val viewer = scene.getViewerPose()
      if (viewerIsTracked(viewer)) {
        stageAnchor = StageLayout.reaim(stageAnchor, Vec3(viewer.t.x, viewer.t.y, viewer.t.z))
      }
    }
    appliedLayout = layout
    val anchor = stageAnchor
    panel.setComponent(Transform(panelPose(mainPlacement(anchor, layout))))
    messages.setComponent(Transform(panelPose(StageLayout.messages(anchor))))
    mainYaw.reset()
    messagesYaw.reset()
    when (layout) {
      HostLayout.SIGN_IN -> {
        infie.setComponent(Visible(false))
        messages.setComponent(Visible(false))
        panel.setComponent(Visible(true))
      }
      HostLayout.ENTRANCE -> {
        lastPhase = null
        panel.setComponent(Visible(false))
        messages.setComponent(Visible(false))
        // Start fully transparent before she becomes visible, so she never flashes in.
        applyInfieOpacity(session.infieOpacity(reducedMotion))
        infie.setComponent(Visible(true))
        Log.i(TAG, "entrance_infie_shown kind=${session.entranceKind.name} reduced=$reducedMotion")
      }
      HostLayout.LESSON -> {
        applyInfieOpacity(1f)
        infie.setComponent(Visible(true))
        panel.setComponent(Visible(false))
        messages.setComponent(Visible(true))
        invalidateSurface(Surface.MESSAGES)
      }
      HostLayout.HOME -> {
        applyInfieOpacity(1f)
        infie.setComponent(Visible(true))
        messages.setComponent(Visible(false))
        panel.setComponent(Visible(true))
        invalidateSurface(Surface.MAIN)
      }
    }
    Log.i(TAG, "layout_applied from=$previous to=$layout")
  }

  /** Asks a page that was just shown for a fresh frame. Views belong to the UI thread. */
  private fun invalidateSurface(surface: Surface) {
    runOnUiThread {
      val views = surfaces.getValue(surface)
      views.webView?.invalidate()
      views.container?.invalidate()
    }
  }

  /**
   * Fades Infie by her materials' albedo alpha. Only runs when the loaded model has
   * infie-mist.glb's four materials, and puts each back to its own color and blend
   * mode at full opacity. Anything else shows her at full opacity.
   */
  private fun applyInfieOpacity(opacity: Float) {
    if (opacity == infieAppliedOpacity) return
    if (opacity >= 1f && !infieMaterialsTouched) {
      infieAppliedOpacity = 1f
      return
    }
    val materials = infieMaterials() ?: return
    for (index in materials.indices) {
      val albedo = InfieMaterials.albedo(index, opacity)
      val material = materials[index]
      if (opacity < 1f) {
        material.setBlendMode(BlendMode.TRANSLUCENT)
      } else {
        material.setBlendMode(
          if (InfieMaterials.ORIGINALS[index].translucent) BlendMode.TRANSLUCENT else BlendMode.OPAQUE,
        )
      }
      material.setAlbedoColor(Color.valueOf(albedo[0], albedo[1], albedo[2], albedo[3]))
    }
    infieMaterialsTouched = opacity < 1f
    infieAppliedOpacity = opacity
  }

  /** Infie's per-object materials once loaded, or null when the fade cannot apply. */
  private fun infieMaterials(): List<SceneMaterial>? {
    if (infieMaterialsUsable == false) return null
    val infie = infieEntity ?: return null
    val future = systemManager.findSystem<SceneObjectSystem>().getSceneObject(infie) ?: return null
    if (!future.isDone || future.isCompletedExceptionally) return null
    val materials = future.getNow(null)?.materials ?: return null
    val usable = materials.size == InfieMaterials.ORIGINALS.size &&
      materials[InfieMaterials.TEXTURED_INDEX].texture != null
    if (infieMaterialsUsable == null) {
      infieMaterialsUsable = usable
      Log.i(TAG, "infie_fade_materials count=${materials.size} usable=$usable")
    }
    return if (usable) materials else null
  }

  private fun updateInfie(viewer: Pose, tracked: Boolean, now: Long) {
    val infie = infieEntity ?: return
    if (!infie.hasComponent<Transform>()) return
    val reduced = reducedMotion
    if (infieAnimationReduced != reduced) {
      infie.setComponent(infieAnimation(reduced))
      infieAnimationReduced = reduced
      Log.i(TAG, "infie_motion reduced=$reduced")
    }
    val layout = appliedLayout
    if (layout == null || layout == HostLayout.SIGN_IN) return
    applyInfieOpacity(session.infieOpacity(reduced))
    val live = if (tracked) Vec3(viewer.t.x, viewer.t.y, viewer.t.z) else null
    val anchor = stageAnchor
    val stand = if (layout == HostLayout.ENTRANCE) {
      InfieEntrance.stand(session.entranceSeconds, reduced, anchor, live, session.entranceKind)
    } else {
      val landing = StageLayout.infieLanding(anchor)
      val elapsed = (now - infieClockStart) / 1_000_000_000f
      InfiePlacementCalculator.stand(
        anchor = landing.position,
        front = landing.forwardToViewer,
        bobMeters = InfiePlacementCalculator.bob(elapsed, reduced),
        viewerPos = live,
      )
    }
    infie.setComponent(Transform(infiePose(stand)))
  }

  /** Forwards a fresh A press on an active controller while the lesson's messages show. */
  private fun pollContinueButton() {
    var pressed = false
    for (entity in Query.where { has(Controller.id) }.eval()) {
      val controller = entity.getComponent<Controller>()
      if (controller.isActive &&
        controller.type == ControllerType.CONTROLLER &&
        controller.isPressed(ButtonBits.ButtonA)
      ) {
        pressed = true
      }
    }
    val nowSeconds = (SystemClock.uptimeMillis() - inputClockOrigin) / 1000f
    if (continueGate.accept(pressed, nowSeconds, appliedLayout == HostLayout.LESSON)) {
      runOnUiThread { postContinueInput() }
    }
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
    val surfaceSize = { entity: Entity? ->
      entity?.let { panel ->
        if (!panel.hasComponent<IsdkPanelDimensions>()) {
          "missing"
        } else {
          val size = panel.getComponent<IsdkPanelDimensions>().dimensions
          "${size.x}x${size.y}"
        }
      }
    }
    val state =
      "panelSurface=${surfaceSize(panelEntity)} messagesSurface=${surfaceSize(messagesEntity)} " +
        "interactionSdk=${interaction?.active} cursorPresent=${cursor != null} " +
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
      // Zero on the first tick after a pause, so the entrance resumes where it stopped.
      val dt = if (lastNanos == 0L) 0f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
      lastNanos = now
      applyLayout(dt)
      movePanels(dt)
      val viewer = scene.getViewerPose()
      updateInfie(viewer, viewerIsTracked(viewer), now)
      pollContinueButton()
    }

    private fun movePanels(dt: Float) {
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
      // Nothing to keep in view while Infie flies; a pending recovery waits for her landing.
      val (shown, follower) = visiblePanel(appliedLayout) ?: return
      if (!shown.hasComponent<Transform>()) return
      val pose = shown.getComponent<Transform>().transform
      val viewer = scene.getViewerPose()
      if (viewerIsTracked(viewer) && recoverRequested.getAndSet(false)) {
        if (recoverPanelIfOutOfView(pose, viewer)) return
      }
      val next = if (viewerIsTracked(viewer)) yawTowardViewer(pose, viewer, follower, dt) else null
      if (next != null) shown.setComponent(Transform(Pose(pose.t, next)))
    }
  }
}
