package com.mrdj.i2companion

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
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
import com.meta.spatial.core.Color4
import com.meta.spatial.core.Entity
import com.meta.spatial.core.Pose
import com.meta.spatial.core.Quaternion
import com.meta.spatial.core.Query
import com.meta.spatial.core.SpatialFeature
import com.meta.spatial.core.SpatialSDKExperimentalAPI
import com.meta.spatial.core.Vector2
import com.meta.spatial.core.Vector3
import com.meta.spatial.core.Vector4
import com.meta.spatial.isdk.IsdkCurvedPanel
import com.meta.spatial.isdk.IsdkDefaultCursorSystem
import com.meta.spatial.isdk.IsdkPanelDimensions
import com.meta.spatial.isdk.IsdkSystem
import com.meta.spatial.runtime.AddressMode
import com.meta.spatial.runtime.AlphaMode
import com.meta.spatial.runtime.BlendMode
import com.meta.spatial.runtime.ButtonBits
import com.meta.spatial.runtime.DepthWrite
import com.meta.spatial.runtime.Filter
import com.meta.spatial.runtime.HitInfo
import com.meta.spatial.runtime.InputListener
import com.meta.spatial.runtime.PanelConfigOptions
import com.meta.spatial.runtime.PanelInputListener
import com.meta.spatial.runtime.PointerEvent
import com.meta.spatial.runtime.PointerEventType
import com.meta.spatial.runtime.ReferenceSpace
import com.meta.spatial.runtime.SamplerConfig
import com.meta.spatial.runtime.SceneMaterial
import com.meta.spatial.runtime.SceneMesh
import com.meta.spatial.runtime.SceneObject
import com.meta.spatial.runtime.SceneTexture
import com.meta.spatial.runtime.SortOrder
import com.meta.spatial.toolkit.Animated
import com.meta.spatial.toolkit.AppSystemActivity
import com.meta.spatial.toolkit.AvatarSystem
import com.meta.spatial.toolkit.Controller
import com.meta.spatial.toolkit.ControllerType
import com.meta.spatial.toolkit.CylinderShapeOptions
import com.meta.spatial.toolkit.DpPerMeterDisplayOptions
import com.meta.spatial.toolkit.Material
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
import com.meta.spatial.toolkit.Transform
import com.meta.spatial.toolkit.UIPanelRenderOptions
import com.meta.spatial.toolkit.UIPanelSettings
import com.meta.spatial.toolkit.ViewPanelRegistration
import com.meta.spatial.toolkit.Visible
import com.meta.spatial.vr.LocomotionSystem
import com.meta.spatial.vr.VRFeature
import java.io.ByteArrayInputStream
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.EnumMap
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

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
 * here and kept only for this activity's life. After sign-in, a 3D Infie fades in
 * from far away, comes closer while swirling, flows continuously into a full 360-degree
 * orbit around the viewer and lands left of center. This runs on every sign-in as normal
 * flow (replay = false; stored completion only prevents awarding level 1 twice). Then two
 * independent floating surfaces appear:
 * - A flat transparent messages panel on Infie's right (`+18°`) holding her rolling
 *   3-message stack and chat composer (`AlphaMode.PREMULTIPLIED`, no glass frame).
 * - A centered (`0°`), low-FOV flat control bar tilted upward at direct hand-poke reach,
 *   using the same flat-quad panel input path as the messages and sign-in panels (the
 *   device-proven route for both the controller ray and direct hand poke), staying fixed
 *   to `stageAnchor` so targets never drift underneath a reaching finger.
 * Both surfaces share render order [SpatialHostConfig.PANEL_MESH_RENDER_ORDER] (`-1`,
 * within SDK 0.15.0's documented `-3..+3` range) so ISDK cursors and lasers (order `0`)
 * draw cleanly in front. Tutorial and Home share both surfaces seamlessly.
 *
 * The right controller's A button continues the lesson: both floating surfaces drop A
 * from their click buttons, and the host debounces physical A and direct controls-bar
 * Continue taps through one shared [ContinueButtonGate]. System Meta-button recenter
 * ([onRecenter]) repositions all panels and Infie together.
 *
 * Meet Infie is an onboarding experience on this host, not a depth. Infie is her
 * own entity, never hittable, while the floating surface carries her speech and controls.
 * Completion is stored here.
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
    /** Blurs only a focused text field; the field keeps its value (the draft is preserved). */
    private const val BLUR_FOCUSED_FIELD_JS =
      "(function(){var a=document.activeElement;" +
        "if(a&&(a.tagName==='INPUT'||a.tagName==='TEXTAREA'||a.isContentEditable)){a.blur();}})()"
    private const val UNAVAILABLE_TEXT = "This workspace cannot open on this headset."
    private const val UNAVAILABLE_HTML =
      "<!doctype html><html><head><meta charset=\"utf-8\"></head>" +
        "<body style=\"margin:0;background:#0a0814;color:#fff;font-family:sans-serif;\">" +
        "<p style=\"padding:24px;\">$UNAVAILABLE_TEXT</p>" +
        "</body></html>"
  }

  /** The five pages of the shared panel bundle. */
  private enum class Surface(val query: String, val background: Int) {
    /** Sign-in card, front and center. */
    MAIN("", PANEL_BACKGROUND),
    /** Floating conversation & composer surface (right of Infie in Meet Infie, left in Home). */
    MESSAGES("surface=messages&blend=${SpatialHostConfig.MESSAGES_BLEND}", Color.TRANSPARENT),
    /** Home Depth right-side Active Projects and New Project panel. */
    PROJECTS("surface=projects&blend=${SpatialHostConfig.MESSAGES_BLEND}", Color.TRANSPARENT),
    /** Independent centered, low-FOV, tap-friendly Control Panel. */
    CONTROLS("surface=controls&blend=${SpatialHostConfig.MESSAGES_BLEND}", Color.TRANSPARENT),
    /** Debug-only flat reference bar for side-by-side cylinder calibration. */
    CONTROLS_FLAT_REF(
      "surface=controls&blend=${SpatialHostConfig.MESSAGES_BLEND}&curveCal=flat-ref",
      Color.TRANSPARENT,
    ),
    /** Single approaching Project depth landing card. */
    PROJECT("surface=project&blend=${SpatialHostConfig.MESSAGES_BLEND}", Color.TRANSPARENT),
  }

  private class SurfaceViews {
    var container: FrameLayout? = null
    var webView: PanelWebView? = null
    var listenerAttached = false
    /** Read on the system thread to know whether the page can receive the lesson. */
    @Volatile var replyProxy: JavaScriptReplyProxy? = null
  }

  private data class ResolvedInfieMaterial(
    val material: SceneMaterial,
    val spec: InfieMaterials.Original,
    val albedoAttrIdx: Int,
    val emissiveAttrIdx: Int,
    val alphaAttrIdx: Int,
    var opacity: Float = 1f,
  )

  /** Pose queued by the sole Transform writer and synchronized later in this same tick. */
  private data class InfieMotionFrame(
    val pose: Pose,
    val scale: Float,
    val dt: Float,
    val placement: InfieMistMotion.Frame,
  )

  private data class MistRig(val sceneObject: SceneObject, val nodes: IntArray, val parent: Int)

  /**
   * Wraps the default quad mesh creator so translucent panel materials (and Sign-In's
   * additive glass rim) get [SpatialHostConfig.PANEL_MESH_RENDER_ORDER] at creation and
   * across any reshape, guaranteeing ISDK cursors and lasers (order 0) draw on top.
   */
  @OptIn(SpatialSDKExperimentalAPI::class)
  private fun withPanelRenderOrder(
    options: PanelConfigOptions,
    order: Int = SpatialHostConfig.PANEL_MESH_RENDER_ORDER,
  ): PanelConfigOptions {
    val baseCreator = options.generateSceneMeshCreator()
    options.sceneMeshCreator = { texture ->
      baseCreator(this, texture).also { mesh ->
        mesh.materials?.forEach { it.setRenderOrder(order) }
      }
    }
    return options
  }

  /**
   * Production control bar mesh: draws the panel texture on [ControlsBentSurface] (a gentle
   * concave bend) while the panel keeps its `QuadShapeOptions` shape, so ISDK's ray and poke
   * surface remains the device-proven flat plane. The material mirrors the SDK's own panel
   * material (texture, alpha mode, shader, unlit, stereo) with the shared render order. If the
   * custom mesh cannot be created the SDK's flat mesh is used instead.
   */
  @OptIn(SpatialSDKExperimentalAPI::class)
  private fun withBentControlsMesh(
    options: PanelConfigOptions,
    order: Int = SpatialHostConfig.PANEL_MESH_RENDER_ORDER,
  ): PanelConfigOptions {
    val baseCreator = options.generateSceneMeshCreator()
    val bent = ControlsBentSurface.build()
    val white = IntArray(bent.vertexCount) { -1 }
    options.sceneMeshCreator = { texture ->
      val config = this
      try {
        val material = SceneMaterial(texture, config.alphaMode, config.panelShader)
        material.setUnlit(config.unlit)
        material.setStereoMode(config.stereoMode)
        material.setRenderOrder(order)
        SceneMesh.meshWithMaterials(
          bent.positions,
          bent.normals,
          bent.uvs,
          white,
          bent.indices,
          intArrayOf(0, bent.indices.size),
          arrayOf(material),
          true,
        )
      } catch (error: Throwable) {
        Log.e(TAG, "controls_bent_mesh_failed fallback=flat", error)
        baseCreator(config, texture).also { mesh ->
          mesh.materials?.forEach { it.setRenderOrder(order) }
        }
      }
    }
    return options
  }

  @OptIn(SpatialSDKExperimentalAPI::class)
  private fun applyPanelRenderOrder(
    sceneObject: SceneObject,
    surfaceName: String,
    order: Int = SpatialHostConfig.PANEL_MESH_RENDER_ORDER,
  ) {
    var count = 0
    sceneObject.mesh?.materials?.forEach { material ->
      material.setRenderOrder(order)
      count += 1
    }
    val objectMaterials = sceneObject.materials
    if (count == 0 && objectMaterials != null) {
      objectMaterials.forEach { material ->
        material.setRenderOrder(order)
        count += 1
      }
    }
    Log.i(TAG, "panel_render_order surface=$surfaceName materials=$count order=$order")
  }

  /**
   * The unified floating experience panel (Meet Infie and Home): no glass frame and a
   * blended alpha mode, so transparent pixels show nothing and the page's partial alpha
   * blends smoothly. Render order is set below ISDK's cursor (0) so the controller ray
   * dot always draws cleanly over text bubbles and buttons. Physical controller A advances
   * the lesson via [PanelInputArbiter] while right-hand index-pinch `ButtonA` still clicks.
   */
  private inner class FloatingMessagesPanelSettings : PanelSettings {
    override fun toPanelConfigOptions(): PanelConfigOptions {
      val options = UIPanelSettings(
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
          clickButtons = PanelConfigOptions.DEFAULT_CLICK_BUTTONS,
        ),
      ).toPanelConfigOptions().apply {
        includeGlass = false
        alphaMode = MESSAGES_ALPHA_MODE
      }
      return withPanelRenderOrder(options)
    }
  }

  /**
   * Centered, low-FOV control bar. Its input shape is always the flat quad (the device-proven
   * panel input path for both controller ray and direct hand poke); in production its drawn
   * mesh is gently bent by [withBentControlsMesh]. In debug calibration builds only
   * (`BuildConfig.DEBUG` + `controlsCurve` intent extra), supports standard SDK
   * `CylinderShapeOptions(radius = 2.0f, width = 0.80f, height = 0.148f)` with no custom mesh
   * creator and no collision priority override.
   */
  private inner class FloatingControlsPanelSettings(
    private val curveMode: ControlsCurveCalibrationMode = ControlsCurveCalibrationMode.FLAT,
    private val bendVisual: Boolean = true,
  ) : PanelSettings {
    override fun toPanelConfigOptions(): PanelConfigOptions {
      val shape = if (BuildConfig.DEBUG && curveMode != ControlsCurveCalibrationMode.FLAT) {
        CylinderShapeOptions(
          radius = SpatialHostConfig.CONTROLS_DEBUG_CURVE_RADIUS_M,
          width = SpatialHostConfig.CONTROLS_WIDTH_M,
          height = SpatialHostConfig.CONTROLS_HEIGHT_M,
        )
      } else {
        QuadShapeOptions(
          width = SpatialHostConfig.CONTROLS_WIDTH_M,
          height = SpatialHostConfig.CONTROLS_HEIGHT_M,
        )
      }
      val options = UIPanelSettings(
        shape = shape,
        display = DpPerMeterDisplayOptions(
          dpPerMeter = SpatialHostConfig.CONTROLS_DP_PER_M,
          resolutionScale = SpatialHostConfig.CONTROLS_RESOLUTION_SCALE,
        ),
        rendering = UIPanelRenderOptions(renderMode = PanelRenderMode.Mesh()),
        style = PanelStyleOptions(com.meta.spatial.toolkit.R.style.SpatialSDKTransparentTheme),
        input = PanelInputOptions(
          clickButtons = PanelConfigOptions.DEFAULT_CLICK_BUTTONS,
        ),
      ).toPanelConfigOptions().apply {
        includeGlass = false
        alphaMode = MESSAGES_ALPHA_MODE
      }
      return if (shape is QuadShapeOptions && bendVisual) {
        withBentControlsMesh(options)
      } else {
        withPanelRenderOrder(options)
      }
    }
  }

  /** Home Depth right-side projects panel on the same proven flat-quad input path. */
  private inner class FloatingProjectsPanelSettings : PanelSettings {
    override fun toPanelConfigOptions(): PanelConfigOptions {
      val options = UIPanelSettings(
        shape = QuadShapeOptions(
          width = SpatialHostConfig.PROJECTS_WIDTH_M,
          height = SpatialHostConfig.PROJECTS_HEIGHT_M,
        ),
        display = DpPerMeterDisplayOptions(
          dpPerMeter = SpatialHostConfig.PROJECTS_DP_PER_M,
          resolutionScale = SpatialHostConfig.PANEL_RESOLUTION_SCALE,
        ),
        rendering = UIPanelRenderOptions(renderMode = PanelRenderMode.Mesh()),
        style = PanelStyleOptions(com.meta.spatial.toolkit.R.style.SpatialSDKTransparentTheme),
        input = PanelInputOptions(
          clickButtons = PanelConfigOptions.DEFAULT_CLICK_BUTTONS,
        ),
      ).toPanelConfigOptions().apply {
        includeGlass = false
        alphaMode = MESSAGES_ALPHA_MODE
      }
      return withPanelRenderOrder(options)
    }
  }

  /** Single approaching Project depth landing card on the same proven flat-quad input path. */
  private inner class FloatingProjectCardPanelSettings : PanelSettings {
    override fun toPanelConfigOptions(): PanelConfigOptions {
      val options = UIPanelSettings(
        shape = QuadShapeOptions(
          width = SpatialHostConfig.PROJECT_CARD_WIDTH_M,
          height = SpatialHostConfig.PROJECT_CARD_HEIGHT_M,
        ),
        display = DpPerMeterDisplayOptions(
          dpPerMeter = SpatialHostConfig.PANEL_DP_PER_M,
          resolutionScale = SpatialHostConfig.PANEL_RESOLUTION_SCALE,
        ),
        rendering = UIPanelRenderOptions(renderMode = PanelRenderMode.Mesh()),
        style = PanelStyleOptions(com.meta.spatial.toolkit.R.style.SpatialSDKTransparentTheme),
        input = PanelInputOptions(
          clickButtons = PanelConfigOptions.DEFAULT_CLICK_BUTTONS,
        ),
      ).toPanelConfigOptions().apply {
        includeGlass = false
        alphaMode = MESSAGES_ALPHA_MODE
      }
      return withPanelRenderOrder(options)
    }
  }

  /** Sign-in panel: opaque card with glass rim ordered below ISDK cursors. */
  private inner class SignInPanelSettings : PanelSettings {
    override fun toPanelConfigOptions(): PanelConfigOptions {
      val options = UIPanelSettings(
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
      ).toPanelConfigOptions()
      return withPanelRenderOrder(options)
    }
  }

  @Volatile private var panelEntity: Entity? = null
  @Volatile private var messagesEntity: Entity? = null
  @Volatile private var projectsEntity: Entity? = null
  @Volatile private var controlsEntity: Entity? = null
  @Volatile private var controlsFlatRefEntity: Entity? = null
  @Volatile private var projectEntity: Entity? = null
  @Volatile private var infieEntity: Entity? = null
  /** Soft orbiting backdrop glows, in [AmbientBackdrop.GLOWS] order. */
  private val ambientGlows = mutableListOf<Pair<AmbientBackdrop.OrbitGlow, Entity>>()
  private var ambientSeconds = 0f
  private var ambientCenter: Vec3? = null
  private var controlsObserverHandle: IsdkSystem.InteractableObserverHandle? = null
  private var controlsFlatRefObserverHandle: IsdkSystem.InteractableObserverHandle? = null
  private var projectsObserverHandle: IsdkSystem.InteractableObserverHandle? = null
  private var globalPointerObserver: ((PointerEvent) -> Unit)? = null
  private val panelObserverHandles = mutableListOf<IsdkSystem.InteractableObserverHandle>()
  private val inputArbiterLock = Any()
  private val inputArbiterLogic = PanelInputArbiterLogic()
  private val panelArbitersByHandle = ConcurrentHashMap<Long, PanelInputArbiter>()
  private val panelArbitersByEntityId = ConcurrentHashMap<Long, PanelInputArbiter>()
  private val panelVisibleCache = ConcurrentHashMap<Long, Boolean>()
  private val sourceEntitiesById = ConcurrentHashMap<Long, Entity>()
  private val pendingPointerDispatches = ConcurrentHashMap<Long, PendingPointerDispatch>()
  private val activeControllerIds = mutableSetOf<Long>()
  private var isdkUseCountFieldResolved = false
  private var isdkUseCountField: Field? = null
  private var isdkGetSelectCountResolved = false
  private var isdkGetSelectCountMethod: Method? = null
  private var isdkSetSelectCountResolved = false
  private var isdkSetSelectCountMethod: Method? = null
  @Volatile private var reducedMotion = false
  private var infieAnimationReduced: Boolean? = null
  private var infieIdleSeconds = 0f
  private var homeSettleSeconds = SpatialHostConfig.HOME_SETTLE_GLIDE_S
  private val placementEpoch = AtomicLong(0L)
  private val anchorMotionLock = Any()
  private var pendingInfieMotionFrame: InfieMotionFrame? = null
  private val mistResetSample = AtomicBoolean(true)
  private val mistMotion = InfieMistMotion()
  private var mistRig: MistRig? = null
  private var mistDisabled = false
  private var mistWasBent = false
  private var mistLastReduced: Boolean? = null
  private var mistLastLog = 0L
  private var mistMissingMatrices = 0
  private val mistComponents = SceneObject.TRANSFORM_ROTATION or SceneObject.TRANSFORM_SCALE
  private val mistIdentity = FloatArray(InfieMistMotion.NODE_NAMES.size * 7) {
    if (it % 7 in 1..3) 0f else 1f
  }
  private class FormRig(val obj: SceneObject, val groups: Map<InfieForm, IntArray>) {
    val scales = groups.mapValues { FloatArray(it.value.size * 3) }
  }
  private var formRig: FormRig? = null
  private var formsDisabled = false
  private var appliedLayer = InfieForm.MIST
  private var appliedProgress = 0f
  private lateinit var meetInfie: MeetInfieState
  private val session = HostSession()
  private val depthNav = DepthNavigator()
  /** Mirrors meetInfie.mode for the system thread; written on the UI thread. */
  @Volatile private var lessonMode = true
  /** Latest assistant message ID whose typewriter reveal completed on [Surface.MESSAGES]. */
  @Volatile private var revealedMessageId = 0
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
  private var resolvedMaterials: List<ResolvedInfieMaterial>? = null
  private var infieAppliedOpacity = -1f
  private var infieAppliedScale = SpatialHostConfig.INFIE_SCALE
  private var infieAwaitingFadeMaterials = false
  @Volatile private var sceneReady = false
  private val surfaces = EnumMap<Surface, SurfaceViews>(Surface::class.java).apply {
    Surface.entries.forEach { put(it, SurfaceViews()) }
  }
  @Volatile private var hasPlaced = false
  private var loggedUntrackedPose = false
  private val recenterRequested = AtomicBoolean(false)
  private val recoverRequested = AtomicBoolean(false)
  private val continueTapRequested = AtomicBoolean(false)
  private val mainYaw = YawFollower()
  private val messagesYaw = YawFollower()
  private val projectsYaw = YawFollower()
  private val projectYaw = YawFollower()
  private val continueGate = ContinueButtonGate()
  /** The A debounce counts from here, so its Float seconds stay precise however long the device has been up. */
  private val inputClockOrigin = SystemClock.uptimeMillis()
  private val faceUserSystem = FaceUserSystem(::updateFacing) { mistResetSample.set(true) }
  private val mistTrailSystem = MistTrailSystem(::updateMistTrail)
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
    registerSpatialHostSystems(systemManager, faceUserSystem, mistTrailSystem)
    if (BuildConfig.DEBUG) {
      Log.i(
        TAG,
        "controls_calibration mode=${controlsCurveMode().wire} flatRef=${controlsFlatRefEnabled()} " +
          "radius=${SpatialHostConfig.CONTROLS_DEBUG_CURVE_RADIUS_M} width=${SpatialHostConfig.CONTROLS_WIDTH_M}",
      )
    }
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

  override fun onPostResume() {
    super.onPostResume()
    Log.i(TAG, "activity_post_resume_complete systemsSorted=true")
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
        settingsCreator = { SignInPanelSettings() },
        panelSetupWithRootView = { rootView, sceneObject, _ ->
          rootView.setBackgroundColor(PANEL_BACKGROUND)
          sceneObject.display?.presentation?.window?.setBackgroundDrawable(
            ColorDrawable(PANEL_BACKGROUND),
          )
          applyPanelRenderOrder(sceneObject, "main")
          installPanelInputArbiter(sceneObject, "main", allowControllerButtonA = true)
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
        settingsCreator = { FloatingMessagesPanelSettings() },
        panelSetupWithRootView = { rootView, sceneObject, _ ->
          rootView.setBackgroundColor(Color.TRANSPARENT)
          sceneObject.display?.presentation?.window?.setBackgroundDrawable(
            ColorDrawable(Color.TRANSPARENT),
          )
          applyPanelRenderOrder(sceneObject, "messages")
          installPanelInputArbiter(sceneObject, "messages", allowControllerButtonA = false)
          Log.i(
            TAG,
            "panel_setup_complete surface=messages mode=mesh hasLayer=${sceneObject.layer != null} " +
              "hasDisplay=${sceneObject.display != null}",
          )
          // Configured, not proof: only a worn headset shows whether the fade blends.
          Log.i(
            TAG,
            "messages_panel_config alphaMode=${MESSAGES_ALPHA_MODE.name} includeGlass=false " +
              "blend=${SpatialHostConfig.MESSAGES_BLEND} renderOrder=${SpatialHostConfig.PANEL_MESH_RENDER_ORDER}",
          )
        },
      ),
      ViewPanelRegistration(
        registrationId = R.id.spatial_host_projects,
        dynamicViewCreator = { _, context -> createPanelView(context, Surface.PROJECTS) },
        settingsCreator = { FloatingProjectsPanelSettings() },
        panelSetupWithRootView = { rootView, sceneObject, _ ->
          rootView.setBackgroundColor(Color.TRANSPARENT)
          sceneObject.display?.presentation?.window?.setBackgroundDrawable(
            ColorDrawable(Color.TRANSPARENT),
          )
          applyPanelRenderOrder(sceneObject, "projects")
          installPanelInputArbiter(sceneObject, "projects", allowControllerButtonA = false)
          Log.i(
            TAG,
            "panel_setup_complete surface=projects mode=mesh shape=quad hasLayer=${sceneObject.layer != null} " +
              "hasDisplay=${sceneObject.display != null}",
          )
        },
      ),
      ViewPanelRegistration(
        registrationId = R.id.spatial_host_controls,
        dynamicViewCreator = { _, context -> createPanelView(context, Surface.CONTROLS) },
        settingsCreator = { FloatingControlsPanelSettings(controlsCurveMode(), controlsBendEnabled()) },
        panelSetupWithRootView = { rootView, sceneObject, _ ->
          rootView.setBackgroundColor(Color.TRANSPARENT)
          sceneObject.display?.presentation?.window?.setBackgroundDrawable(
            ColorDrawable(Color.TRANSPARENT),
          )
          applyPanelRenderOrder(sceneObject, "controls")
          installPanelInputArbiter(sceneObject, "controls", allowControllerButtonA = false)
          val curveMode = controlsCurveMode()
          val shapeName = when {
            curveMode != ControlsCurveCalibrationMode.FLAT -> "cylinder"
            controlsBendEnabled() -> "quad-input+bent-mesh"
            else -> "quad"
          }
          Log.i(
            TAG,
            "panel_setup_complete surface=controls mode=mesh shape=$shapeName curveCal=${curveMode.wire} " +
              "hasLayer=${sceneObject.layer != null} hasDisplay=${sceneObject.display != null}",
          )
          Log.i(
            TAG,
            "controls_panel_config alphaMode=${MESSAGES_ALPHA_MODE.name} includeGlass=false " +
              "width=${SpatialHostConfig.CONTROLS_WIDTH_M} " +
              "height=${SpatialHostConfig.CONTROLS_HEIGHT_M} pitchRad=${SpatialHostConfig.CONTROLS_PITCH_RAD} " +
              "dpPerMeter=${SpatialHostConfig.CONTROLS_DP_PER_M} renderOrder=${SpatialHostConfig.PANEL_MESH_RENDER_ORDER} " +
              "curveMode=${curveMode.wire} bend=${controlsBendEnabled()} " +
              "bendRadius=${SpatialHostConfig.CONTROLS_CURVE_RADIUS_M} maxDeviationM=" +
              ControlsBentSurface.maxDepthDeviation(
                SpatialHostConfig.CONTROLS_WIDTH_M,
                SpatialHostConfig.CONTROLS_CURVE_RADIUS_M,
              ),
          )
        },
      ),
      ViewPanelRegistration(
        registrationId = R.id.spatial_host_controls_flat_ref,
        dynamicViewCreator = { _, context -> createPanelView(context, Surface.CONTROLS_FLAT_REF) },
        settingsCreator = {
          FloatingControlsPanelSettings(ControlsCurveCalibrationMode.FLAT, bendVisual = false)
        },
        panelSetupWithRootView = { rootView, sceneObject, _ ->
          rootView.setBackgroundColor(Color.TRANSPARENT)
          sceneObject.display?.presentation?.window?.setBackgroundDrawable(
            ColorDrawable(Color.TRANSPARENT),
          )
          applyPanelRenderOrder(sceneObject, "controls_flat_ref")
          installPanelInputArbiter(sceneObject, "controls_flat_ref", allowControllerButtonA = false)
          Log.i(
            TAG,
            "panel_setup_complete surface=controls_flat_ref mode=mesh shape=quad " +
              "hasLayer=${sceneObject.layer != null} hasDisplay=${sceneObject.display != null}",
          )
        },
      ),
      ViewPanelRegistration(
        registrationId = R.id.spatial_host_project,
        dynamicViewCreator = { _, context -> createPanelView(context, Surface.PROJECT) },
        settingsCreator = { FloatingProjectCardPanelSettings() },
        panelSetupWithRootView = { rootView, sceneObject, _ ->
          rootView.setBackgroundColor(Color.TRANSPARENT)
          sceneObject.display?.presentation?.window?.setBackgroundDrawable(
            ColorDrawable(Color.TRANSPARENT),
          )
          applyPanelRenderOrder(sceneObject, "project")
          installPanelInputArbiter(sceneObject, "project", allowControllerButtonA = false)
          Log.i(
            TAG,
            "panel_setup_complete surface=project mode=mesh shape=quad hasLayer=${sceneObject.layer != null} " +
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
    createAmbientBackdrop()
    systemManager.findSystem<AvatarSystem>().apply {
      setShowControllers(true)
      setShowHands(true)
      Log.i(TAG, "device_visuals controllers=${getShowControllers()} hands=${getShowHands()}")
    }
    systemManager.tryFindSystem<IsdkSystem>()?.apply {
      active = true
      Log.i(TAG, "interaction_sdk_active=$active")
      val observer: (PointerEvent) -> Unit = { event ->
        if (event.hitInfo.entity == null &&
          (
            event.type == PointerEventType.Cancel.id ||
              event.type == PointerEventType.Unselect.id ||
              event.type == PointerEventType.Hover.id ||
              event.type == PointerEventType.Unhover.id
            )
        ) {
          reconcileIsdkSelectCount(event.source, clampOnlyIfBelow = event.type != PointerEventType.Cancel.id)
        }
        if (BuildConfig.DEBUG) {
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
      globalPointerObserver = observer
      registerObserver(observer)
    } ?: Log.e(TAG, "interaction_sdk_missing")
    systemManager.tryFindSystem<IsdkDefaultCursorSystem>()?.apply {
      enableInput(true)
      Log.i(TAG, "interaction_sdk_cursor_enabled")
    } ?: Log.e(TAG, "interaction_sdk_cursor_missing")
    systemManager.tryFindSystem<LocomotionSystem>()?.enableLocomotion(false)
    // Show the panel before head tracking arrives so entry is never an empty
    // scene. The first tracked pose moves it in front of the viewer.
    val anchor = stageAnchor
    val mainPanel = Entity.create(
      Panel(R.id.spatial_host_panel),
      Transform(panelPose(anchor)),
      Visible(true),
    )
    panelEntity = mainPanel
    // The messages panel loads now so it is ready when Infie lands; hidden until then.
    val messages = Entity.create(
      Panel(R.id.spatial_host_messages),
      Transform(panelPose(StageLayout.messages(anchor))),
      Visible(false),
    )
    messagesEntity = messages
    // Home Depth right-side Active Projects and New Project panel; hidden until Home.
    val projects = Entity.create(
      Panel(R.id.spatial_host_projects),
      Transform(panelPose(StageLayout.homeProjects(anchor))),
      Visible(false),
    )
    projectsEntity = projects
    // Independent centered, low-FOV, tap-friendly control bar; hidden until Infie lands.
    val controlsPlacement = StageLayout.controls(anchor)
    val controls = Entity.create(
      Panel(R.id.spatial_host_controls),
      Transform(controlsEntityPose(controlsPlacement)),
      Visible(false),
    )
    controlsEntity = controls
    val flatRef = if (controlsFlatRefEnabled()) {
      Entity.create(
        Panel(R.id.spatial_host_controls_flat_ref),
        Transform(tiltedPanelPose(StageLayout.controlsFlatReference(anchor))),
        Visible(false),
      )
    } else {
      null
    }
    controlsFlatRefEntity = flatRef
    // Single Project depth landing card; hidden until a project is opened.
    val project = Entity.create(
      Panel(R.id.spatial_host_project),
      Transform(panelPose(StageLayout.projectCard(anchor))),
      Visible(false),
    )
    projectEntity = project
    systemManager.tryFindSystem<IsdkSystem>()?.let { interaction ->
      panelObserverHandles.add(
        interaction.registerInteractableObserver(mainPanel) { event ->
          handlePanelPointerEvent(mainPanel, event)
        },
      )
      panelObserverHandles.add(
        interaction.registerInteractableObserver(messages) { event ->
          handlePanelPointerEvent(messages, event)
        },
      )
      panelObserverHandles.add(
        interaction.registerInteractableObserver(project) { event ->
          handlePanelPointerEvent(project, event)
        },
      )
      // No collision priority override: the bar must never capture rays or pokes aimed at
      // the messages panel. On Select (never Hover, protecting active dictation), dismiss an
      // open soft keyboard from Surface.MESSAGES while preserving the typed/dictated draft.
      controlsObserverHandle = interaction.registerInteractableObserver(controls) { event ->
        handlePanelPointerEvent(controls, event)
        if (BuildConfig.DEBUG && event.type != PointerEventType.Move.id) {
          // Routing evidence: compare these ISDK hits with the page's panel_click lines.
          val uv = event.hitInfo.textureCoordinate
          Log.i(
            TAG,
            "controls_pointer type=${event.type} pointerType=${event.pointerType} " +
              "u=${uv.x} v=${uv.y} distance=${event.hitInfo.distance}",
          )
        }
        if (event.type == PointerEventType.Select.id) {
          dismissMessagesImeOnCrossPanelSelect("controls")
        }
      }
      if (flatRef != null) {
        controlsFlatRefObserverHandle = interaction.registerInteractableObserver(flatRef) { event ->
          handlePanelPointerEvent(flatRef, event)
          if (BuildConfig.DEBUG && event.type != PointerEventType.Move.id) {
            val uv = event.hitInfo.textureCoordinate
            Log.i(
              TAG,
              "controlsFlatRef_pointer type=${event.type} pointerType=${event.pointerType} " +
                "u=${uv.x} v=${uv.y} distance=${event.hitInfo.distance}",
            )
          }
          if (event.type == PointerEventType.Select.id) {
            dismissMessagesImeOnCrossPanelSelect("controlsFlatRef")
          }
        }
      }
      projectsObserverHandle = interaction.registerInteractableObserver(projects) { event ->
        handlePanelPointerEvent(projects, event)
        if (event.type == PointerEventType.Select.id) {
          dismissMessagesImeOnCrossPanelSelect("projects")
        }
      }
    }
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
    infieIdleSeconds = 0f
    sceneReady = true
    Log.i(TAG, "scene_ready referenceSpace=LOCAL_FLOOR")
  }

  /**
   * Navy sky plus four soft orbiting glows (see [AmbientBackdrop]).
   *
   * Sky: the SDK's `mesh://skybox` (a 950 m sphere around the origin) with an unlit solid
   * `Material`, as in Meta's "Create an environment" doc; `baseColor` is given in display sRGB.
   *
   * Glows: each is a registered 4-vertex billboard mesh whose `SceneMaterial` uses the SDK's
   * textured-unlit shader with a small generated radial-gradient texture, additive blending,
   * depth writes off (so it never occludes anything), and translucent render order
   * [AmbientBackdrop.GLOW_RENDER_ORDER], below the panels (-1) and ISDK cursors (0). Opaque
   * content (Infie, hands, controllers) still depth-tests in front of it. Entities use
   * `MeshCollision.NoCollision` and the mesh is built without a BVH, so no ray or poke can hit
   * a glow. If a glow cannot be built, the sky still shows and the failure is logged.
   */
  @OptIn(SpatialSDKExperimentalAPI::class)
  private fun createAmbientBackdrop() {
    val sky = AmbientBackdrop.skyColor()
    Entity.create(
      Mesh(Uri.parse("mesh://skybox"), hittable = MeshCollision.NoCollision),
      Material(baseColor = Color4(sky[0], sky[1], sky[2], 1f), unlit = true),
    )
    val center = StageLayout.nominalViewer(stageAnchor)
    val sampler = SamplerConfig(
      Filter.LINEAR,
      Filter.LINEAR,
      Filter.LINEAR,
      AddressMode.CLAMP_TO_EDGE,
      AddressMode.CLAMP_TO_EDGE,
      0f,
    )
    AmbientBackdrop.GLOWS.forEach { glow ->
      val uri = "mesh://i2glow${glow.name}"
      try {
        registerMeshCreator(uri) { _: Entity ->
          try {
            val size = AmbientBackdrop.GLOW_TEXTURE_PX
            val pixels = IntArray(size * size) { i -> AmbientBackdrop.glowTexel(glow, i % size, i / size, size) }
            val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
            val texture = SceneTexture(bitmap, sampler)
            bitmap.recycle()
            val material = SceneMaterial(texture, AlphaMode.ADDITIVE, SceneMaterial.TEXTURED_UNLIT_SHADER)
            material.setUnlit(true)
            material.setBlendMode(BlendMode.ADDITIVE)
            material.setDepthWrite(DepthWrite.DISABLE)
            material.setSortOrder(SortOrder.TRANSLUCENT)
            material.setRenderOrder(AmbientBackdrop.GLOW_RENDER_ORDER)
            val quad = AmbientBackdrop.billboard(glow.diameterM)
            SceneMesh.meshWithMaterials(
              quad.positions,
              quad.normals,
              quad.uvs,
              IntArray(quad.vertexCount) { -1 },
              quad.indices,
              intArrayOf(0, quad.indices.size),
              arrayOf(material),
              false,
            )
          } catch (error: Throwable) {
            Log.e(TAG, "ambient_glow_mesh_failed name=${glow.name}", error)
            throw error
          }
        }
        val p = AmbientBackdrop.position(glow, center, ambientSeconds)
        val entity = Entity.create(
          Mesh(Uri.parse(uri), hittable = MeshCollision.NoCollision),
          Transform(glowPose(p, center)),
          Visible(true),
        )
        ambientGlows.add(glow to entity)
      } catch (error: Throwable) {
        Log.e(TAG, "ambient_glow_failed name=${glow.name}", error)
      }
    }
    Log.i(
      TAG,
      "ambient_backdrop sky=#${"%06x".format(AmbientBackdrop.SKY_SRGB)} space=srgb glows=${ambientGlows.size} " +
        "texture=${AmbientBackdrop.GLOW_TEXTURE_PX} blend=additive depthWrite=off order=${AmbientBackdrop.GLOW_RENDER_ORDER} " +
        "reduced=$reducedMotion",
    )
  }

  /** A glow billboard at [p] whose plane faces the orbit center (the nominal viewer). */
  private fun glowPose(p: Vec3, center: Vec3): Pose {
    val f = AmbientBackdrop.facing(p, center)
    return Pose(Vector3(p.x, p.y, p.z), Quaternion.fromDirection(f.x, f.y, f.z).normalize())
  }

  /** Moves the backdrop glows along their orbits around the current stage. System thread. */
  private fun updateAmbientBackdrop(dt: Float) {
    if (ambientGlows.isEmpty()) return
    val next = AmbientBackdrop.advance(ambientSeconds, dt, reducedMotion)
    val center = StageLayout.nominalViewer(stageAnchor)
    // Frozen (reduced motion) glows still follow a recentered stage, but are not rewritten.
    if (next == ambientSeconds && center == ambientCenter) return
    ambientSeconds = next
    ambientCenter = center
    ambientGlows.forEach { (glow, entity) ->
      entity.setComponent(Transform(glowPose(AmbientBackdrop.position(glow, center, ambientSeconds), center)))
    }
  }

  override fun onDestroy() {
    val interaction = systemManager.tryFindSystem<IsdkSystem>()
    panelObserverHandles.forEach { handle ->
      interaction?.unregisterInteractableObserver(handle)
    }
    panelObserverHandles.clear()
    controlsObserverHandle?.let { handle ->
      interaction?.unregisterInteractableObserver(handle)
    }
    controlsObserverHandle = null
    controlsFlatRefObserverHandle?.let { handle ->
      interaction?.unregisterInteractableObserver(handle)
    }
    controlsFlatRefObserverHandle = null
    projectsObserverHandle?.let { handle ->
      interaction?.unregisterInteractableObserver(handle)
    }
    projectsObserverHandle = null
    globalPointerObserver?.let { observer ->
      interaction?.unregisterObserver(observer)
    }
    globalPointerObserver = null
    panelArbitersByHandle.clear()
    panelArbitersByEntityId.clear()
    panelVisibleCache.clear()
    sourceEntitiesById.clear()
    pendingPointerDispatches.clear()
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

  private fun dismissMessagesImeOnCrossPanelSelect(source: String) {
    val messagesEditing = surfaces.getValue(Surface.MESSAGES).webView?.isEditingText() == true
    val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
    val immAccepting = imm?.isAcceptingText() == true
    if (messagesEditing || immAccepting) {
      if (BuildConfig.DEBUG) {
        Log.i(
          TAG,
          "${source}_select_dismissed_ime messagesEditing=$messagesEditing immAccepting=$immAccepting",
        )
      }
      runOnUiThread { hideSoftKeyboard() }
    }
  }

  private fun eachWebView(action: (PanelWebView) -> Unit) {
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
          if (surface == Surface.CONTROLS && event.actionMasked == MotionEvent.ACTION_DOWN) {
            Log.i(TAG, "panel_web_touch surface=${surface.name} action=${event.actionMasked} x=${event.x} y=${event.y}")
          } else {
            Log.i(TAG, "panel_web_touch surface=${surface.name} action=${event.actionMasked}")
          }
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
        if (BuildConfig.DEBUG && view != null) {
          logPanelTextInput(view)
          logPanelClicks(view)
        }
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
    val curveQuery = if (BuildConfig.DEBUG && surface == Surface.CONTROLS && controlsCurveMode() != ControlsCurveCalibrationMode.FLAT) {
      "&curveCal=${controlsCurveMode().wire}"
    } else {
      ""
    }
    val initialUrl = when {
      surface.query.isEmpty() -> base
      base.contains('?') -> "$base&${surface.query}$curveQuery"
      else -> "$base?${surface.query}$curveQuery"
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
        if ((surface == Surface.CONTROLS || surface == Surface.CONTROLS_FLAT_REF) && revealedMessageId > 0) {
          proxy.postMessage(PanelProtocol.revealStateJson(revealedMessageId))
        }
        Log.i(TAG, "panel_bridge_ready surface=${surface.name}")
      }
      is PanelCommand.SignIn -> {
        // Never log what was typed.
        // Every sign-in runs the normal tutorial flow (replay = false): entrance, then lesson.
        // Stored completion only prevents awarding level 1 a second time.
        if (session.signIn(command.email, command.password)) {
          revealedMessageId = 0
          depthNav.resetToHome()
          chatState.startTutorialStream()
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
        if (!meetInfie.acceptsChat() || depthNav.active || depthNav.depth != DepthMode.HOME) {
          Log.w(TAG, "rejected_chat_outside_lesson_step")
        } else if (!chatState.appendMessage(command.text, ChatRole.USER)) {
          Log.e(TAG, "snapshot_too_large")
        } else {
          meetInfie.noteChatSent()
        }
        // Release active IME/soft keyboard session on Send (strongest supported signal for
        // Quest system keyboard dictation; OS still owns its overlay microphone).
        hideSoftKeyboard()
        publishSnapshot()
      }
      PanelCommand.Recenter -> {
        if (BuildConfig.DEBUG) Log.i(TAG, "panel_recenter_requested")
        recenterRequested.set(true)
        publishSnapshot()
      }
      PanelCommand.OnboardingNext -> {
        if (meetInfie.next()) {
          chatState.appendStepLine(meetInfie.stepId, meetInfie.persisted.status)
          Log.i(TAG, "meet_infie_step step=${meetInfie.stepId}")
        }
        publishSnapshot()
      }
      PanelCommand.OnboardingContinue -> {
        // Routed to the system thread so taps on the controls bar and physical controller A
        // share a single thread-safe ContinueButtonGate debounce.
        if (meetInfie.mode == ExperienceMode.MEET_INFIE) {
          continueTapRequested.set(true)
        }
      }
      is PanelCommand.OnboardingRevealed -> {
        if (surface == Surface.MESSAGES && command.messageId != revealedMessageId) {
          revealedMessageId = command.messageId
          publishRevealState()
        }
      }
      PanelCommand.OnboardingBack -> {
        val leavingStep = meetInfie.stepId
        if (meetInfie.back()) {
          chatState.popTrailingTag("step:$leavingStep")
          hideSoftKeyboard()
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
          chatState.appendHomeArrival()
          Log.i(TAG, "meet_infie_completed level=${meetInfie.persisted.level}")
        }
        publishSnapshot()
      }
      PanelCommand.OnboardingSkip -> {
        if (meetInfie.skip()) {
          chatState.ensureHomePromptAfterEarlyExit()
          hideSoftKeyboard()
          Log.i(TAG, "meet_infie_left status=${meetInfie.persisted.status.wire}")
        }
        publishSnapshot()
      }
      PanelCommand.OnboardingReplay -> {
        // Explicit replay runs the tutorial again (replay = true) with Exit tutorial enabled.
        if (!depthNav.active && depthNav.depth == DepthMode.HOME) {
          if (meetInfie.startReplay()) {
            revealedMessageId = 0
            chatState.startTutorialStream()
            session.startReplayEntrance()
            mistResetSample.set(true)
            depthNav.resetToHome()
            hideSoftKeyboard()
            Log.i(TAG, "meet_infie_replay entrance=${session.entranceKind.name} stage=${session.stage.wire}")
          }
        }
        publishSnapshot()
      }
      is PanelCommand.ReducedMotion -> {
        meetInfie.setMotion(command.preference)
        refreshReducedMotion()
        depthNav.syncReducedMotion(reducedMotion)
        publishSnapshot()
      }
      is PanelCommand.OpenProject -> {
        if (meetInfie.mode == ExperienceMode.HOME && depthNav.openProject(command.projectId, reducedMotion)) {
          hideSoftKeyboard()
          mistResetSample.set(true)
          invalidateSurface(Surface.PROJECT)
          Log.i(TAG, "depth_open_project projectId=${command.projectId} calm=${depthNav.calm}")
        }
        publishSnapshot()
      }
      PanelCommand.ReturnHome -> {
        if (meetInfie.mode == ExperienceMode.HOME && depthNav.returnHome(reducedMotion)) {
          hideSoftKeyboard()
          mistResetSample.set(true)
          invalidateSurface(Surface.MESSAGES)
          invalidateSurface(Surface.PROJECTS)
          invalidateSurface(Surface.CONTROLS)
          Log.i(TAG, "depth_return_home calm=${depthNav.calm}")
        }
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

  /**
   * Ends text editing on every page, keeping the typed text in place.
   *
   * Spatial SDK 0.15.0 panel displays drop every panel touch and hover event
   * while the activity's `InputMethodManager.isAcceptingText()` is true. Hiding the keyboard
   * window alone leaves a focused field's InputConnection alive, so the page's focused field
   * is blurred too: WebView then finishes the connection and panel input flows again.
   */
  private fun hideSoftKeyboard() {
    eachWebView { webView ->
      webView.endEditing()
      webView.evaluateJavascript(BLUR_FOCUSED_FIELD_JS, null)
      webView.clearFocus()
      val imm = webView.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
      imm?.hideSoftInputFromWindow(webView.windowToken, 0)
    }
  }

  /** Sends the same state to all pages. Runs on the UI thread. */
  private fun publishSnapshot() {
    lessonMode = meetInfie.mode == ExperienceMode.MEET_INFIE
    val payload = chatState.snapshotJson(
      meetInfie.experienceJson(reducedMotion),
      session.json(),
      depthNav.contextJson(),
      depthNav.transitionJson(),
    )
    if (payload.length > SpatialHostConfig.SNAPSHOT_MAX_CHARS) {
      Log.e(TAG, "snapshot_too_large")
      return
    }
    surfaces.values.forEach { views -> views.replyProxy?.postMessage(payload) }
    if (revealedMessageId > 0) publishRevealState()
  }

  /** Relays the latest revealed assistant message ID to the controls surface. Runs on the UI thread. */
  private fun publishRevealState() {
    val id = revealedMessageId
    if (id <= 0) return
    val payload = PanelProtocol.revealStateJson(id)
    surfaces.getValue(Surface.CONTROLS).replyProxy?.postMessage(payload)
    surfaces.getValue(Surface.CONTROLS_FLAT_REF).replyProxy?.postMessage(payload)
  }

  /** Forwards a controller A press or controls-bar Continue tap to the messages page. Runs on the UI thread. */
  private fun postContinueInput(fromTap: Boolean = false) {
    val proxy = surfaces.getValue(Surface.MESSAGES).replyProxy ?: return
    if (!session.isReady() || meetInfie.mode != ExperienceMode.MEET_INFIE) return
    proxy.postMessage(if (fromTap) PanelProtocol.CONTINUE_TAP_INPUT else PanelProtocol.CONTINUE_INPUT)
    Log.i(TAG, "controller_continue source=${if (fromTap) "tap" else "button"} step=${meetInfie.stepId}")
  }

  private fun viewerIsTracked(pose: Pose): Boolean {
    return pose.t.y > SpatialHostConfig.MIN_TRACKED_EYE_HEIGHT_M
  }

  private fun desiredLayout(): HostLayout = HostLayout.of(session.stage, lessonMode, depthNav.depth)

  /** The main panel is used exclusively for Sign-In, front and center on the anchor. */
  private fun mainPlacement(anchor: PanelPlacement, layout: HostLayout?): PanelPlacement = anchor

  /** Visible reading panels that gently yaw toward the viewer when walking around the room. */
  private fun visiblePanels(layout: HostLayout?): List<Pair<Entity, YawFollower>> = when (layout) {
    HostLayout.ENTRANCE -> emptyList()
    HostLayout.LESSON -> listOfNotNull(messagesEntity?.let { it to messagesYaw })
    HostLayout.HOME -> listOfNotNull(
      messagesEntity?.let { it to messagesYaw },
      projectsEntity?.let { it to projectsYaw },
    )
    HostLayout.PROJECT -> listOfNotNull(projectEntity?.let { it to projectYaw })
    else -> listOfNotNull(panelEntity?.let { it to mainYaw })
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
    val projects = projectsEntity ?: return false
    val controls = controlsEntity ?: return false
    val project = projectEntity ?: return false
    if (!panel.hasComponent<Transform>() || !messages.hasComponent<Transform>() ||
      !projects.hasComponent<Transform>() || !controls.hasComponent<Transform>() ||
      !project.hasComponent<Transform>()
    ) {
      return false
    }
    setStageAnchor(placement)
    val layout = appliedLayout
    val mainPose = panelPose(mainPlacement(placement, layout))
    val messagesPlacement = if (layout == HostLayout.HOME) {
      StageLayout.homeMessages(placement)
    } else {
      StageLayout.messages(placement)
    }
    val controlsPlacement = StageLayout.controls(placement)
    panel.setComponent(Transform(mainPose))
    messages.setComponent(Transform(panelPose(messagesPlacement)))
    projects.setComponent(Transform(panelPose(StageLayout.homeProjects(placement))))
    controls.setComponent(Transform(controlsEntityPose(controlsPlacement)))
    controlsFlatRefEntity?.setComponent(
      Transform(tiltedPanelPose(StageLayout.controlsFlatReference(placement))),
    )
    project.setComponent(Transform(panelPose(StageLayout.projectCard(placement))))
    mainYaw.reset()
    messagesYaw.reset()
    projectsYaw.reset()
    projectYaw.reset()
    hasPlaced = true
    val shown = when (layout) {
      HostLayout.LESSON, HostLayout.HOME -> messages.getComponent<Transform>().transform
      HostLayout.PROJECT -> project.getComponent<Transform>().transform
      else -> mainPose
    }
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
        "controlsSurface=${controlsPlacement.surfaceCenter.x},${controlsPlacement.surfaceCenter.y},${controlsPlacement.surfaceCenter.z} " +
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

  private fun controlsCurveMode(): ControlsCurveCalibrationMode {
    if (!BuildConfig.DEBUG) return ControlsCurveCalibrationMode.FLAT
    return ControlsCurveCalibrationMode.fromWire(intent?.getStringExtra("controlsCurve"))
  }

  /**
   * The production bar draws the bent mesh. Debug builds can turn it off with the
   * `controlsBend=false` intent extra for a side-by-side headset comparison.
   */
  private fun controlsBendEnabled(): Boolean {
    if (!BuildConfig.DEBUG) return true
    return intent?.getBooleanExtra("controlsBend", true) != false
  }

  private fun controlsFlatRefEnabled(): Boolean {
    if (!BuildConfig.DEBUG) return false
    return controlsCurveMode() != ControlsCurveCalibrationMode.FLAT &&
      intent?.getBooleanExtra("controlsFlatRef", false) == true
  }

  private fun controlsEntityPose(placement: TiltedPanelPlacement): Pose {
    val origin = StageLayout.controlsCalibrationOrigin(placement, controlsCurveMode())
    val q = tiltedPanelPose(placement).q
    return Pose(Vector3(origin.x, origin.y, origin.z), q)
  }

  /**
   * A flat panel centered at `placement.surfaceCenter` whose front (local -Z) faces
   * `placement.frontDir`, preserving its upward pitch with roll = 0.
   */
  private fun tiltedPanelPose(placement: TiltedPanelPlacement): Pose {
    val c = placement.surfaceCenter
    val f = placement.frontDir
    val q = Quaternion.fromDirection(-f.x, -f.y, -f.z).normalize()
    return Pose(Vector3(c.x, c.y, c.z), q)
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
      infieIdleSeconds = 0f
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
    if (depthNav.tick(dtSeconds)) {
      mistResetSample.set(true)
      val anchor = stageAnchor
      messagesEntity?.setComponent(Transform(panelPose(StageLayout.homeMessages(anchor))))
      projectsEntity?.setComponent(Transform(panelPose(StageLayout.homeProjects(anchor))))
      controlsEntity?.setComponent(Transform(controlsEntityPose(StageLayout.controls(anchor))))
      controlsFlatRefEntity?.setComponent(
        Transform(tiltedPanelPose(StageLayout.controlsFlatReference(anchor))),
      )
      projectEntity?.setComponent(Transform(panelPose(StageLayout.projectCard(anchor))))
      messagesYaw.reset()
      projectsYaw.reset()
      projectYaw.reset()
      val settledLayout = desiredLayout()
      appliedLayout = null
      Log.i(TAG, "depth_transition_complete to=$settledLayout projectId=${depthNav.projectId ?: "none"}")
      runOnUiThread { publishSnapshot() }
    }
    val layout = desiredLayout()
    if (layout == appliedLayout) return
    val panel = panelEntity ?: return
    val messages = messagesEntity ?: return
    val projects = projectsEntity ?: return
    val controls = controlsEntity ?: return
    val project = projectEntity ?: return
    val infie = infieEntity ?: return
    if (!panel.hasComponent<Transform>() || !messages.hasComponent<Transform>() ||
      !projects.hasComponent<Transform>() || !controls.hasComponent<Transform>() ||
      !project.hasComponent<Transform>() || !infie.hasComponent<Transform>()
    ) {
      return
    }
    val previous = appliedLayout
    if (layout == HostLayout.ENTRANCE && session.entranceKind != EntranceKind.REPLAY) {
      // Infie appears where the sign-in panel was; aim the layout at the viewer's current spot.
      // A replay keeps the layout, so she starts exactly where she stands beside Home.
      val viewer = scene.getViewerPose()
      if (viewerIsTracked(viewer)) {
        setStageAnchor(StageLayout.reaim(stageAnchor, Vec3(viewer.t.x, viewer.t.y, viewer.t.z)))
      }
    }
    appliedLayout = layout
    continueTapRequested.set(false)
    continueGate.syncPressed(isContinueButtonPressed())
    val seamlessHome = previous == HostLayout.LESSON && layout == HostLayout.HOME
    val anchor = stageAnchor
    if (seamlessHome) {
      homeSettleSeconds = if (reducedMotion) SpatialHostConfig.HOME_SETTLE_GLIDE_S else 0f
      if (reducedMotion) {
        messages.setComponent(Transform(panelPose(StageLayout.homeMessages(anchor))))
      }
      projects.setComponent(Transform(panelPose(StageLayout.homeProjects(anchor))))
      controls.setComponent(Transform(controlsEntityPose(StageLayout.controls(anchor))))
      controlsFlatRefEntity?.setComponent(
        Transform(tiltedPanelPose(StageLayout.controlsFlatReference(anchor))),
      )
      messagesYaw.reset()
      projectsYaw.reset()
    } else if (!depthNav.active) {
      homeSettleSeconds = SpatialHostConfig.HOME_SETTLE_GLIDE_S
      panel.setComponent(Transform(panelPose(mainPlacement(anchor, layout))))
      val messagesPlacement = if (layout == HostLayout.HOME) {
        StageLayout.homeMessages(anchor)
      } else {
        StageLayout.messages(anchor)
      }
      messages.setComponent(Transform(panelPose(messagesPlacement)))
      projects.setComponent(Transform(panelPose(StageLayout.homeProjects(anchor))))
      controls.setComponent(Transform(controlsEntityPose(StageLayout.controls(anchor))))
      controlsFlatRefEntity?.setComponent(
        Transform(tiltedPanelPose(StageLayout.controlsFlatReference(anchor))),
      )
      project.setComponent(Transform(panelPose(StageLayout.projectCard(anchor))))
      mainYaw.reset()
      messagesYaw.reset()
      projectsYaw.reset()
      projectYaw.reset()
    }
    if (depthNav.active) {
      panel.setComponent(Visible(false))
      controls.setComponent(Visible(true))
      controlsFlatRefEntity?.setComponent(Visible(true))
      Log.i(TAG, "layout_transition_active from=$previous to=$layout calm=${depthNav.calm}")
      return
    }
    when (layout) {
      HostLayout.SIGN_IN -> {
        infieAwaitingFadeMaterials = false
        applyInfieOpacity(1f)
        setInfieScale(SpatialHostConfig.INFIE_SCALE)
        infie.setComponent(Visible(false))
        messages.setComponent(Visible(false))
        projects.setComponent(Visible(false))
        controls.setComponent(Visible(false))
        controlsFlatRefEntity?.setComponent(Visible(false))
        project.setComponent(Visible(false))
        panel.setComponent(Visible(true))
      }
      HostLayout.ENTRANCE -> {
        lastPhase = null
        panel.setComponent(Visible(false))
        messages.setComponent(Visible(false))
        projects.setComponent(Visible(false))
        controls.setComponent(Visible(false))
        controlsFlatRefEntity?.setComponent(Visible(false))
        project.setComponent(Visible(false))
        val startOpacity = session.infieOpacity(reducedMotion)
        val needsFade = !reducedMotion && session.entranceKind == EntranceKind.TUTORIAL && startOpacity < 1f
        val applied = applyInfieOpacity(startOpacity)
        val startGrowth = InfieEntrance.scaleFactor(session.entranceSeconds, reducedMotion, session.entranceKind)
        if (!needsFade) {
          infieAwaitingFadeMaterials = false
          setInfieScale(SpatialHostConfig.INFIE_SCALE * startGrowth)
          infie.setComponent(Visible(true))
        } else if (applied || infieMaterialsUsable == false) {
          infieAwaitingFadeMaterials = false
          if (!applied) {
            setInfieScale(InfieMaterials.fallbackScale(startOpacity, fallbackFadeActive = true) * startGrowth)
          } else {
            setInfieScale(SpatialHostConfig.INFIE_SCALE * startGrowth)
          }
          infie.setComponent(Visible(startOpacity > 0.001f))
        } else {
          // Wait for GLB materials to finish resolving before showing Infie so frame 0 never pops opaque.
          infieAwaitingFadeMaterials = true
          infie.setComponent(Visible(false))
        }
        Log.i(
          TAG,
          "entrance_infie_shown kind=${session.entranceKind.name} reduced=$reducedMotion " +
            "awaitingFade=$infieAwaitingFadeMaterials materialFade=$applied",
        )
      }
      HostLayout.LESSON -> {
        infieAwaitingFadeMaterials = false
        applyInfieOpacity(1f)
        setInfieScale(SpatialHostConfig.INFIE_SCALE)
        infie.setComponent(Visible(true))
        panel.setComponent(Visible(false))
        messages.setComponent(Visible(true))
        projects.setComponent(Visible(false))
        controls.setComponent(Visible(true))
        controlsFlatRefEntity?.setComponent(Visible(true))
        project.setComponent(Visible(false))
        invalidateSurface(Surface.MESSAGES)
        invalidateSurface(Surface.CONTROLS)
        if (controlsFlatRefEntity != null) invalidateSurface(Surface.CONTROLS_FLAT_REF)
      }
      HostLayout.HOME -> {
        infieAwaitingFadeMaterials = false
        applyInfieOpacity(1f)
        setInfieScale(SpatialHostConfig.INFIE_SCALE)
        infie.setComponent(Visible(true))
        panel.setComponent(Visible(false))
        messages.setComponent(Visible(true))
        projects.setComponent(Visible(true))
        controls.setComponent(Visible(true))
        controlsFlatRefEntity?.setComponent(Visible(true))
        project.setComponent(Visible(false))
        invalidateSurface(Surface.PROJECTS)
        if (!seamlessHome) {
          invalidateSurface(Surface.MESSAGES)
          invalidateSurface(Surface.CONTROLS)
          if (controlsFlatRefEntity != null) invalidateSurface(Surface.CONTROLS_FLAT_REF)
        }
      }
      HostLayout.PROJECT -> {
        infieAwaitingFadeMaterials = false
        applyInfieOpacity(1f)
        setInfieScale(SpatialHostConfig.INFIE_SCALE)
        infie.setComponent(Visible(false))
        panel.setComponent(Visible(false))
        messages.setComponent(Visible(false))
        projects.setComponent(Visible(false))
        controls.setComponent(Visible(true))
        controlsFlatRefEntity?.setComponent(Visible(true))
        project.setComponent(Visible(true))
        invalidateSurface(Surface.PROJECT)
      }
    }
    Log.i(TAG, "layout_applied from=$previous to=$layout seamless=$seamlessHome")
  }

  /** Asks a page that was just shown for a fresh frame. Views belong to the UI thread. */
  private fun invalidateSurface(surface: Surface) {
    runOnUiThread {
      val views = surfaces.getValue(surface)
      views.webView?.invalidate()
      views.container?.invalidate()
    }
  }

  private fun setInfieScale(scale: Float) {
    if (scale == infieAppliedScale) return
    val infie = infieEntity ?: return
    infie.setComponent(Scale(Vector3(scale, scale, scale)))
    infieAppliedScale = scale
  }

  /**
   * Fades Infie strictly through shader UBO constants (`albedoFactor`, `emissiveFactor`,
   * and `alphaParams` / `minAlphaAlphaCutoff` for OPAQUE materials) so `albedoSampler`
   * (`Infie_MistOpacity.png` on `GLB_Tail`) is NEVER replaced or destroyed.
   *
   * Zero-touch steady state: when materials were never mutated and opacity is 1 (reduced
   * motion, replay, or after restoration), zero material setters are called.
   * `GLB_Tail` is already glTF BLEND so its blend, depth-write, sort, and render order are
   * never altered. Runs strictly on the Spatial SDK system thread.
   */
  private fun applyInfieOpacity(opacity: Float): Boolean {
    val clamped = opacity.coerceIn(0f, 1f)
    infieAppliedOpacity = clamped
    val forms = meetInfie.forms
    if (clamped == 1f && resolvedMaterials == null && forms.layer == InfieForm.MIST) return true
    val materials = infieMaterials() ?: return false
    for (entry in materials) {
      val opacity = InfieMaterials.opacity(entry.spec, clamped, forms)
      if (entry.opacity == opacity) continue
      val plan = InfieMaterials.planFade(entry.spec, opacity, entry.opacity != 1f)
      if (plan !is InfieMaterials.FadePlan.Apply) continue
      val m = entry.material
      m.setAttribute(
        entry.albedoAttrIdx,
        Vector4(plan.albedoFactor[0], plan.albedoFactor[1], plan.albedoFactor[2], plan.albedoFactor[3]),
      )
      m.setAttribute(
        entry.emissiveAttrIdx,
        Vector4(plan.emissiveFactor[0], plan.emissiveFactor[1], plan.emissiveFactor[2], plan.emissiveFactor[3]),
      )
      val minAlpha = plan.minAlpha
      if (minAlpha != null && entry.alphaAttrIdx >= 0) {
        m.setAttribute(entry.alphaAttrIdx, Vector4(minAlpha, 0f, 0f, 0f))
      }
      val opaqueAsTranslucent = plan.opaqueAsTranslucent
      if (opaqueAsTranslucent != null) {
        m.setBlendMode(if (opaqueAsTranslucent) BlendMode.TRANSLUCENT else BlendMode.OPAQUE)
        m.setDepthWrite(DepthWrite.ENABLE)
      }
      entry.opacity = opacity
    }
    return true
  }

  /**
   * Resolves Infie's glTF materials strictly by `SceneMesh.getMaterialName(index)` and
   * probes the required shader UBO attribute indices once. If any material name or required
   * uniform is missing, returns null so Infie's native GLB materials remain 100% untouched.
   */
  private fun infieMaterials(): List<ResolvedInfieMaterial>? {
    resolvedMaterials?.let { return it }
    if (infieMaterialsUsable == false) return null
    val infie = infieEntity ?: return null
    val future = systemManager.findSystem<SceneObjectSystem>().getSceneObject(infie) ?: return null
    if (!future.isDone || future.isCompletedExceptionally) return null
    val sceneObject = future.getNow(null) ?: return null
    val mesh = sceneObject.mesh ?: return null
    val rawMaterials = mesh.materials?.asList() ?: return null
    if (rawMaterials.isEmpty()) return null
    val resolved = ArrayList<ResolvedInfieMaterial>(rawMaterials.size)
    val names = ArrayList<String>(rawMaterials.size)
    val probeSummary = ArrayList<String>(rawMaterials.size)
    var allProbesOk = true
    for (index in rawMaterials.indices) {
      val name = try {
        mesh.getMaterialName(index)
      } catch (_: Throwable) {
        null
      }
      names.add(name ?: "#$index")
      val spec = InfieMaterials.specByName(name)
      if (spec == null) {
        allProbesOk = false
        continue
      }
      val material = rawMaterials[index]
      val albedoIdx = material.getAttributeIndex("albedoFactor")
      val emissiveIdx = material.getAttributeIndex("emissiveFactor")
      val alphaName: String
      val alphaIdx = if (spec.translucent) {
        alphaName = "n/a"
        -1
      } else {
        val primary = material.getAttributeIndex("alphaParams")
        if (primary >= 0) {
          alphaName = "alphaParams"
          primary
        } else {
          val fallback = material.getAttributeIndex("minAlphaAlphaCutoff")
          alphaName = if (fallback >= 0) "minAlphaAlphaCutoff" else "missing"
          fallback
        }
      }
      val ok = albedoIdx >= 0 && emissiveIdx >= 0 && (spec.translucent || alphaIdx >= 0)
      if (!ok) allProbesOk = false
      probeSummary.add("${spec.name}[a=$albedoIdx,e=$emissiveIdx,$alphaName=$alphaIdx]")
      resolved.add(ResolvedInfieMaterial(material, spec, albedoIdx, emissiveIdx, alphaIdx))
    }
    val usable = allProbesOk && names.toSet().containsAll((InfieMaterials.ORIGINALS + InfieMaterials.DETAILS).map { it.name })
    if (infieMaterialsUsable == null) {
      infieMaterialsUsable = usable
      Log.i(
        TAG,
        "infie_fade_materials count=${rawMaterials.size} names=${names.joinToString(",")} " +
          "probes=${probeSummary.joinToString(";")} usable=$usable",
      )
    }
    return if (usable) resolved.also { resolvedMaterials = it } else null
  }

  private fun updateInfie(viewer: Pose, tracked: Boolean, dtSeconds: Float) {
    val infie = infieEntity ?: return
    if (!infie.hasComponent<Transform>()) return
    val reduced = reducedMotion
    if (infieAnimationReduced != reduced) {
      infie.setComponent(infieAnimation(reduced))
      infieAnimationReduced = reduced
      Log.i(TAG, "infie_motion reduced=$reduced")
    }
    val layout = appliedLayout
    if (layout == null || layout == HostLayout.SIGN_IN) {
      pendingInfieMotionFrame = null
      return
    }
    if (depthNav.active) {
      val live = if (tracked) Vec3(viewer.t.x, viewer.t.y, viewer.t.z) else null
      val (anchor, epoch) = synchronized(anchorMotionLock) { stageAnchor to placementEpoch.get() }
      val frame = depthNav.frame(anchor, live) ?: return
      val applied = applyInfieOpacity(frame.infieOpacity)
      if (!applied && infieMaterialsUsable == false) {
        setInfieScale(InfieMaterials.fallbackScale(frame.infieOpacity, fallbackFadeActive = true))
      } else {
        setInfieScale(SpatialHostConfig.INFIE_SCALE)
      }
      infie.setComponent(Visible(frame.homeVisible && frame.infieOpacity > 0.001f))
      val pose = infiePose(frame.infieStand)
      infie.setComponent(Transform(pose))
      pendingInfieMotionFrame = if (frame.homeVisible) {
        InfieMotionFrame(
          Pose(pose.t.copy(), pose.q.copy()), infieAppliedScale, dtSeconds,
          InfieMistMotion.Frame(epoch, anchor.forwardToViewer, tracked),
        )
      } else {
        null
      }
      return
    }
    if (layout == HostLayout.PROJECT) {
      pendingInfieMotionFrame = null
      return
    }
    val targetOpacity = session.infieOpacity(reduced)
    val applied = applyInfieOpacity(targetOpacity)
    val inTutorialFade = layout == HostLayout.ENTRANCE && !reduced && session.entranceKind == EntranceKind.TUTORIAL
    // She starts small and far away and grows to exactly full size; materials are never touched for this.
    val growth = if (layout == HostLayout.ENTRANCE) {
      InfieEntrance.scaleFactor(session.entranceSeconds, reduced, session.entranceKind)
    } else {
      1f
    }
    if (inTutorialFade && !applied && infieMaterialsUsable == false) {
      // Uniform fade attributes unavailable on this runtime: fall back to scale ramp with untouched GLB materials.
      setInfieScale(InfieMaterials.fallbackScale(targetOpacity, fallbackFadeActive = true) * growth)
    } else {
      setInfieScale(SpatialHostConfig.INFIE_SCALE * growth)
    }
    if (inTutorialFade) {
      if (infieAwaitingFadeMaterials && (applied || infieMaterialsUsable == false || targetOpacity >= 1f)) {
        infieAwaitingFadeMaterials = false
      }
      if (!infieAwaitingFadeMaterials) {
        infie.setComponent(Visible(targetOpacity > 0.001f))
      }
    } else if (infieAwaitingFadeMaterials) {
      infieAwaitingFadeMaterials = false
      infie.setComponent(Visible(true))
    }
    val live = if (tracked) Vec3(viewer.t.x, viewer.t.y, viewer.t.z) else null
    val (anchor, epoch) = synchronized(anchorMotionLock) { stageAnchor to placementEpoch.get() }
    val stand = if (layout == HostLayout.ENTRANCE) {
      infieIdleSeconds = 0f
      InfieEntrance.stand(session.entranceSeconds, reduced, anchor, live, session.entranceKind)
    } else if (layout == HostLayout.HOME) {
      val slot = if (homeSettleSeconds < SpatialHostConfig.HOME_SETTLE_GLIDE_S && !reduced) {
        StageLayout.lerpInfieToHome(anchor, homeSettleSeconds / SpatialHostConfig.HOME_SETTLE_GLIDE_S)
      } else {
        StageLayout.homeInfie(anchor)
      }
      val elapsed = infieIdleSeconds
      infieIdleSeconds = if (reduced) 0f else infieIdleSeconds + dtSeconds
      InfiePlacementCalculator.stand(
        anchor = slot.position,
        front = slot.forwardToViewer,
        bobMeters = InfiePlacementCalculator.bob(elapsed, reduced),
        viewerPos = live,
      )
    } else {
      val landing = StageLayout.infieLanding(anchor)
      val elapsed = infieIdleSeconds
      infieIdleSeconds = if (reduced) 0f else infieIdleSeconds + dtSeconds
      InfiePlacementCalculator.stand(
        anchor = landing.position,
        front = landing.forwardToViewer,
        bobMeters = InfiePlacementCalculator.bob(elapsed, reduced),
        viewerPos = live,
      )
    }
    val pose = infiePose(stand)
    infie.setComponent(Transform(pose))
    pendingInfieMotionFrame = InfieMotionFrame(
      Pose(pose.t.copy(), pose.q.copy()), infieAppliedScale, dtSeconds,
      InfieMistMotion.Frame(epoch, anchor.forwardToViewer, tracked),
    )
  }

  /** Recenter can arrive on the activity thread; sample its pose and epoch as one frame. */
  private fun setStageAnchor(placement: PanelPlacement) {
    synchronized(anchorMotionLock) {
      stageAnchor = placement
      placementEpoch.incrementAndGet()
    }
  }

  /** Resolve after the async GLB load. The reveal children have no animated TRS channels. */
  private fun updateFormDetails(frame: InfieMotionFrame) {
    if (formsDisabled) return
    val forms = meetInfie.forms
    if (forms.requested == InfieForm.MIST && forms.layer == InfieForm.MIST && appliedLayer == InfieForm.MIST) return
    try {
      val rig = formRig ?: run {
        val entity = infieEntity ?: return
        val future = systemManager.findSystem<SceneObjectSystem>().getSceneObject(entity) ?: return
        if (!future.isDone) return
        val obj = future.getNow(null) ?: return
        val groups = InfieForm.entries.associateWith { form ->
          IntArray(form.count) { obj.getNodeIndex(form.node(it)) }
        }
        val ids = groups.values.flatMap { it.asList() }
        check(ids.all { it >= 0 } && ids.distinct().size == ids.size)
        FormRig(obj, groups).also { formRig = it }
      }
      forms.advance(frame.dt, reducedMotion)
      if (forms.layer == appliedLayer && forms.progress == appliedProgress) return
      val materialFade = applyInfieOpacity(infieAppliedOpacity)
      fun write(form: InfieForm) {
        if (form == InfieForm.MIST) return
        val nodes = rig.groups.getValue(form)
        val values = rig.scales.getValue(form)
        for (i in nodes.indices) {
          val scale = forms.scale(form, i, materialFade)
          values.fill(scale, i * 3, i * 3 + 3)
        }
        rig.obj.setLocalNodeTransformsBatch(nodes, values, SceneObject.TRANSFORM_SCALE)
      }
      if (appliedLayer != forms.layer) write(appliedLayer)
      write(forms.layer)
      if (BuildConfig.DEBUG && appliedLayer != forms.layer) {
        Log.i(TAG, "infie_form layer=${forms.layer} target=${forms.requested}")
      }
      appliedLayer = forms.layer
      appliedProgress = forms.progress
    } catch (failure: Exception) {
      formsDisabled = true
      forms.requestForm(InfieForm.MIST)
      forms.advance(0f, true)
      formRig?.let { rig ->
        for ((form, ids) in rig.groups) if (ids.isNotEmpty()) runCatching {
          val hidden = rig.scales.getValue(form)
          hidden.fill(InfieForms.HIDDEN)
          rig.obj.setLocalNodeTransformsBatch(ids, hidden, SceneObject.TRANSFORM_SCALE)
        }
      }
      runCatching { applyInfieOpacity(infieAppliedOpacity) }
      Log.w(TAG, "infie_forms_unavailable reason=${failure.javaClass.simpleName}")
    }
  }

  /** Resolve actual supplied mesh nodes, never replace the GLB or its materials. System thread only. */
  private fun resolveMistRig(): MistRig? {
    mistRig?.let { return it }
    val infie = infieEntity ?: return null
    val future = systemManager.findSystem<SceneObjectSystem>().getSceneObject(infie) ?: return null
    if (!future.isDone) return null
    if (future.isCompletedExceptionally) {
      mistDisabled = true
      Log.w(TAG, "infie_mist_unavailable reason=mesh_load")
      return null
    }
    val obj = future.getNow(null) ?: return null
    val nodes = InfieMistMotion.NODE_NAMES.map { obj.getNodeIndex(it) }.toIntArray()
    val parent = obj.getNodeIndex(InfieMistMotion.PARENT_NAME)
    if (parent < 0 || nodes.any { it < 0 } || nodes.toSet().size != nodes.size) {
      mistDisabled = true
      Log.w(TAG, "infie_mist_unavailable reason=missing_nodes")
      return null
    }
    return MistRig(obj, nodes, parent).also {
      mistRig = it
      Log.i(TAG, "infie_mist_ready nodes=${nodes.joinToString(",")} parent=$parent stretch=true")
    }
  }

  private fun restoreMist(rig: MistRig, force: Boolean = false) {
    if (!mistWasBent && !force) return
    rig.sceneObject.setLocalNodeTransformsBatch(rig.nodes, mistIdentity, mistComponents)
    mistWasBent = false
  }

  /**
   * Runs after the current placement, SDK animation and TickTransform synchronization.
   * The queued pose and scale now match the rendered entity in this same tick.
   * Parent matrices are live animated mesh-local transforms; child overrides never enter that
   * parent frame. Form reveals and the trail share this late pass and preserve authored morphs.
   */
  private fun updateMistTrail() {
    val frame = pendingInfieMotionFrame ?: return
    updateFormDetails(frame)
    if (mistDisabled) return
    val rig = try {
      resolveMistRig()
    } catch (failure: Exception) {
      mistDisabled = true
      Log.w(TAG, "infie_mist_unavailable reason=resolve_${failure.javaClass.simpleName}")
      null
    } ?: return
    try {
      val reduced = reducedMotion
      val changedMotion = mistLastReduced != reduced
      mistLastReduced = reduced
      if (changedMotion) mistResetSample.set(true)
      val matrix = rig.sceneObject.getNodeGlobalMatrix(rig.parent)
      if (matrix == null) {
        // Identity on the mesh must also mean identity in the solver. Otherwise a transient
        // matrix gap resurrects the retained pre-gap bend when the parent is available again.
        mistMotion.reset()
        restoreMist(rig)
        mistResetSample.set(true)
        if (++mistMissingMatrices >= 30) {
          mistDisabled = true
          Log.w(TAG, "infie_mist_unavailable reason=live_parent_matrix")
        }
        return
      }
      mistMissingMatrices = 0
      val (parentPose, _) = matrix.decompose()
      val attachment = frame.pose.t + frame.pose.q * (parentPose.t * frame.scale)
      val worldParentRotation = (frame.pose.q * parentPose.q).normalize()
      val parent = MistRotation(worldParentRotation.w, worldParentRotation.x, worldParentRotation.y, worldParentRotation.z)
      mistMotion.step(
        Vec3(attachment.x, attachment.y, attachment.z), frame.dt, frame.placement,
        reduced, resetSample = mistResetSample.getAndSet(false),
      )
      val rotations = mistMotion.rotations(parent.inverse())
      if (!mistMotion.isAtRest || mistWasBent || changedMotion) {
        // Packed qw,qx,qy,qz,sx,sy,sz. Parent animation and wisp morphs remain live.
        rig.sceneObject.setLocalNodeTransformsBatch(rig.nodes, mistMotion.transforms(rotations), mistComponents)
        mistWasBent = !mistMotion.isAtRest
      }
      if (BuildConfig.DEBUG && SystemClock.uptimeMillis() - mistLastLog >= 1000L) {
        mistLastLog = SystemClock.uptimeMillis()
        val child = runCatching { rig.sceneObject.getNodeGlobalMatrix(rig.nodes[0])?.decompose()?.first?.q }.getOrNull()
        val local = child?.let { (parentPose.q.inverse() * it).normalize() }
        val dot = local?.let { kotlin.math.abs(it.w * rotations[0] + it.x * rotations[1] + it.y * rotations[2] + it.z * rotations[3]).coerceIn(0f, 1f) }
        val errorDeg = dot?.let { 2f * kotlin.math.acos(it) * 180f / Math.PI.toFloat() }
        val tiltDeg = 2f * kotlin.math.acos(rotations[0].coerceIn(-1f, 1f)) * 180f / Math.PI.toFloat()
        Log.i(TAG, "infie_mist_motion speed=${mistMotion.speedMps} tiltDeg=$tiltDeg rest=${mistMotion.isAtRest} readBackErrorDeg=$errorDeg")
      }
    } catch (failure: Exception) {
      // A failed live API is an honest disabled effect, never a frozen last tilt or fake simulation.
      try { restoreMist(rig, force = true) } catch (_: Exception) { /* Preserve the original failure below. */ }
      mistDisabled = true
      Log.w(TAG, "infie_mist_unavailable reason=${failure.javaClass.simpleName}")
    }
  }

  private fun isContinueButtonPressed(): Boolean {
    for (entity in Query.where { has(Controller.id) }.eval()) {
      val controller = entity.getComponent<Controller>()
      if (controller.isActive &&
        controller.type == ControllerType.CONTROLLER &&
        controller.isPressed(ButtonBits.ButtonA)
      ) {
        return true
      }
    }
    return false
  }

  /** Forwards a fresh rising A press or controls-bar Continue tap while the lesson is showing. */
  private fun pollContinueButton() {
    val pressed = isContinueButtonPressed()
    val nowSeconds = (SystemClock.uptimeMillis() - inputClockOrigin) / 1000f
    val lessonShowing = appliedLayout == HostLayout.LESSON && lessonMode
    if (continueGate.accept(pressed, nowSeconds, lessonShowing)) {
      continueTapRequested.set(false)
      runOnUiThread { postContinueInput(fromTap = false) }
      return
    }
    if (continueTapRequested.getAndSet(false) && continueGate.acceptTap(nowSeconds, lessonShowing)) {
      runOnUiThread { postContinueInput(fromTap = true) }
    }
  }

  /** Yaw that points the panel's front (local -Z) along the horizontal direction. */
  private fun panelRotationFacing(frontX: Float, frontZ: Float): Quaternion {
    return Quaternion.fromDirection(-frontX, 0f, -frontZ)
      .removePitchAndRoll()
      .normalize()
  }

  private fun recoverPanelIfOutOfView(referencePoint: Vec3, viewer: Pose): Boolean {
    val look = viewer.q * Vector3(0f, 0f, 1f)
    val outOfView = PanelPlacementCalculator.isOutOfView(
      viewerPos = Vec3(viewer.t.x, viewer.t.y, viewer.t.z),
      viewerLookForward = Vec3(look.x, look.y, look.z),
      panelPos = referencePoint,
    )
    return outOfView && placeInFrontOfViewer("recover")
  }

  /**
   * Logs which control each delivered press lands on (its accessible label, never typed
   * text), so device logs show whether a panel's ISDK hit reached the page as a click.
   */
  private fun logPanelClicks(webView: WebView) {
    webView.evaluateJavascript(
      "['pointerdown','click'].forEach(function(name){document.addEventListener(name,function(event){" +
        "var t=event.target&&event.target.closest?event.target.closest('button,input,textarea'):null;" +
        "var label=t?(t.getAttribute('aria-label')||(t.tagName==='BUTTON'?t.textContent:t.tagName)):'none';" +
        "console.info('panel_click '+name+' target='+String(label).trim().slice(0,40)+" +
        "' disabled='+(t?!!t.disabled:false));},true);});",
      null,
    )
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
    val controlsCurvedFov = controlsEntity?.let { panel ->
      if (panel.hasComponent<IsdkCurvedPanel>()) {
        panel.getComponent<IsdkCurvedPanel>().fieldOfView.toString()
      } else {
        "none"
      }
    }
    val state =
      "panelSurface=${surfaceSize(panelEntity)} messagesSurface=${surfaceSize(messagesEntity)} " +
        "projectsSurface=${surfaceSize(projectsEntity)} controlsSurface=${surfaceSize(controlsEntity)} " +
        "controlsCurvedFov=$controlsCurvedFov controlsFlatRefSurface=${surfaceSize(controlsFlatRefEntity)} " +
        "projectSurface=${surfaceSize(projectEntity)} " +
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
    @Volatile private var editing = false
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

    /** True while an Android IME input connection is actively bound to this WebView. */
    fun isEditingText(): Boolean = editing

    /** Explicitly ends active IME editing so system keyboard dismissal releases focus cleanly. */
    fun endEditing() {
      editing = false
      releaseHeldFocusLoss()
    }

    private fun releaseHeldFocusLoss() {
      if (!focusLossHeld) return
      focusLossHeld = false
      super.onWindowFocusChanged(false)
    }
  }

  private fun updateFacing(dt: Float) {
    val panel = panelEntity ?: return
    if (!panel.hasComponent<Transform>()) return
    if (BuildConfig.DEBUG) reportDeviceModels()
    applyLayout(dt)
    movePanels(dt)
    flushPendingPointerDispatches()
    syncPanelInputVisibility()
    pollControllerInputHealth()
    val viewer = scene.getViewerPose()
    updateInfie(viewer, viewerIsTracked(viewer), dt)
    updateAmbientBackdrop(dt)
    pollContinueButton()
  }

  private fun movePanels(dt: Float) {
    if (recenterRequested.get()) {
      if (placeInFrontOfViewer("recenter")) {
        recenterRequested.set(false)
        if (!depthNav.active) return
      } else {
        return
      }
    }
    if (!hasPlaced) {
      placeInFrontOfViewer("initial")
      return
    }
    val viewer = scene.getViewerPose()
    val tracked = viewerIsTracked(viewer)
    if (tracked && recoverRequested.getAndSet(false) && appliedLayout != HostLayout.ENTRANCE) {
      // Measure recovery from the centered stageAnchor (0 deg) so glancing left or right
      // never falsely triggers out-of-view recovery.
      if (recoverPanelIfOutOfView(stageAnchor.position, viewer)) return
    }
    if (depthNav.active) {
      val live = if (tracked) Vec3(viewer.t.x, viewer.t.y, viewer.t.z) else null
      val frame = depthNav.frame(stageAnchor, live) ?: return
      messagesEntity?.let {
        it.setComponent(Transform(panelPose(frame.messagesPlacement)))
        it.setComponent(Visible(frame.homeVisible))
      }
      projectsEntity?.let {
        it.setComponent(Transform(panelPose(frame.projectsPlacement)))
        it.setComponent(Visible(frame.homeVisible))
      }
      controlsEntity?.let {
        it.setComponent(Transform(controlsEntityPose(frame.controlsPlacement)))
        it.setComponent(Visible(true))
      }
      controlsFlatRefEntity?.let {
        it.setComponent(Transform(tiltedPanelPose(StageLayout.controlsFlatReference(stageAnchor))))
        it.setComponent(Visible(true))
      }
      projectEntity?.let {
        it.setComponent(Transform(panelPose(frame.projectPlacement)))
        it.setComponent(Visible(frame.projectVisible))
      }
      return
    }
    if (appliedLayout == HostLayout.HOME && homeSettleSeconds < SpatialHostConfig.HOME_SETTLE_GLIDE_S) {
      homeSettleSeconds = if (reducedMotion) {
        SpatialHostConfig.HOME_SETTLE_GLIDE_S
      } else {
        (homeSettleSeconds + dt.coerceIn(0f, 0.1f)).coerceAtMost(SpatialHostConfig.HOME_SETTLE_GLIDE_S)
      }
      val t = homeSettleSeconds / SpatialHostConfig.HOME_SETTLE_GLIDE_S
      val slot = StageLayout.lerpSlot(
        stageAnchor,
        SpatialHostConfig.MESSAGES_YAW_RAD,
        SpatialHostConfig.HOME_MESSAGES_YAW_RAD,
        t,
      )
      messagesEntity?.setComponent(Transform(panelPose(slot)))
      messagesYaw.reset()
      return
    }
    // Nothing to keep in view while Infie flies; a pending recovery waits for her landing.
    val panels = visiblePanels(appliedLayout)
    if (panels.isEmpty()) return
    for ((shown, follower) in panels) {
      if (!shown.hasComponent<Transform>()) continue
      val pose = shown.getComponent<Transform>().transform
      val next = if (tracked) yawTowardViewer(pose, viewer, follower, dt) else null
      if (next != null) shown.setComponent(Transform(Pose(pose.t, next)))
    }
  }

  private fun sourceKindOf(controller: Controller?): InputSourceKind {
    return when (controller?.type) {
      ControllerType.CONTROLLER -> InputSourceKind.CONTROLLER
      ControllerType.HAND -> InputSourceKind.HAND
      else -> InputSourceKind.OTHER
    }
  }

  private fun installPanelInputArbiter(
    sceneObject: SceneObject,
    surfaceName: String,
    allowControllerButtonA: Boolean,
  ) {
    val entity = sceneObject.entity
    val visible = entity?.hasComponent<Visible>() == true && entity.getComponent<Visible>().isVisible
    val handle = sceneObject.handle
    // PanelSceneObject constructor adds one default PanelInputListener at listener ID 0.
    sceneObject.removeInputListener(0L)
    val arbiter = PanelInputArbiter(sceneObject, surfaceName)
    synchronized(inputArbiterLock) {
      inputArbiterLogic.registerPanel(handle, visible, allowControllerButtonA)
    }
    panelArbitersByHandle[handle] = arbiter
    if (entity != null) {
      panelVisibleCache[entity.id] = visible
      panelArbitersByEntityId[entity.id] = arbiter
    }
    sceneObject.addInputListener(arbiter)
    if (BuildConfig.DEBUG) {
      Log.i(
        TAG,
        "panel_input_arbiter_installed surface=$surfaceName entity=${entity?.id} handle=$handle " +
          "allowControllerA=$allowControllerButtonA visible=$visible",
      )
    }
  }

  private data class PendingPointerDispatch(
    val panelHandle: Long,
    val hitInfo: HitInfo,
    val source: Entity,
    val eventType: Int,
  )

  private fun pointerTriggerBit(pointerType: Int): Int {
    return when {
      (pointerType and 1) != 0 -> ButtonBits.ButtonTriggerL
      (pointerType and 2) != 0 -> ButtonBits.ButtonTriggerR
      else -> 0
    }
  }

  private fun reconcileIsdkSelectCount(source: Entity, clampOnlyIfBelow: Boolean = false) {
    val isdk = systemManager.tryFindSystem<IsdkSystem>() ?: return
    val expected = synchronized(inputArbiterLock) {
      inputArbiterLogic.activeSelectCount(source.id)
    }
    runCatching {
      if (!isdkUseCountFieldResolved) {
        isdkUseCountFieldResolved = true
        isdkUseCountField = IsdkSystem::class.java.getDeclaredField("controllerUseCountMap").apply {
          isAccessible = true
        }
      }
      @Suppress("UNCHECKED_CAST")
      val map = isdkUseCountField?.get(isdk) as? Map<*, *> ?: return
      val info = map[source] ?: return
      if (!isdkGetSelectCountResolved) {
        isdkGetSelectCountResolved = true
        isdkGetSelectCountMethod = info.javaClass.getMethod("getSelectCount").apply {
          isAccessible = true
        }
      }
      if (!isdkSetSelectCountResolved) {
        isdkSetSelectCountResolved = true
        isdkSetSelectCountMethod = info.javaClass.getMethod("setSelectCount", Int::class.javaPrimitiveType).apply {
          isAccessible = true
        }
      }
      val current = (isdkGetSelectCountMethod?.invoke(info) as? Int) ?: return
      val shouldReset = if (clampOnlyIfBelow) current < expected else current != expected
      if (shouldReset) {
        isdkSetSelectCountMethod?.invoke(info, expected)
      }
    }
  }

  private fun flushPendingPointerDispatches() {
    if (pendingPointerDispatches.isEmpty()) return
    val keys = pendingPointerDispatches.keys.toList()
    for (sourceId in keys) {
      flushPendingPointerDispatch(sourceId)
    }
  }

  private fun flushPendingPointerDispatch(sourceId: Long) {
    val pending = pendingPointerDispatches.remove(sourceId) ?: return
    val arbiter = panelArbitersByHandle[pending.panelHandle] ?: return
    arbiter.dispatchHoverRedirect(pending.hitInfo, pending.source, SystemClock.uptimeMillis())
  }

  private fun handlePanelPointerEvent(panelEntity: Entity, event: PointerEvent) {
    val source = event.source
    sourceEntitiesById[source.id] = source
    val existingPending = pendingPointerDispatches[source.id]
    if (existingPending != null && existingPending.eventType != PointerEventType.Move.id) {
      flushPendingPointerDispatch(source.id)
    } else if (existingPending != null) {
      pendingPointerDispatches.remove(source.id)
    }
    val arbiter = panelArbitersByEntityId[panelEntity.id] ?: return
    val triggerBit = pointerTriggerBit(event.pointerType)
    val effect = synchronized(inputArbiterLock) {
      inputArbiterLogic.onPointerEvent(arbiter.panelHandle, source.id, event.type, triggerBit)
    }
    if (effect.cancelSourceId != null) {
      arbiter.resetSources(listOf(effect.cancelSourceId), SystemClock.uptimeMillis())
    }
    if (event.type == PointerEventType.Cancel.id) {
      if (effect.clearSceneFocusIfNoOtherSelect) {
        scene.onNoIntersectionInput(source, 0, 0)
      }
      reconcileIsdkSelectCount(source, clampOnlyIfBelow = false)
      return
    }
    if (event.type == PointerEventType.Unselect.id) {
      reconcileIsdkSelectCount(source, clampOnlyIfBelow = true)
    } else if (event.type == PointerEventType.Hover.id) {
      val controller = if (source.hasComponent<Controller>()) source.getComponent<Controller>() else null
      val clickPressed = controller != null && (controller.buttonState and PanelConfigOptions.DEFAULT_CLICK_BUTTONS) != 0
      if (!clickPressed) {
        reconcileIsdkSelectCount(source, clampOnlyIfBelow = false)
      }
    }
    if (event.type != PointerEventType.Unhover.id) {
      pendingPointerDispatches[source.id] = PendingPointerDispatch(
        panelHandle = arbiter.panelHandle,
        hitInfo = event.hitInfo,
        source = source,
        eventType = event.type,
      )
    }
  }

  private fun syncPanelInputVisibility() {
    syncPanelEntityVisibility(panelEntity)
    syncPanelEntityVisibility(messagesEntity)
    syncPanelEntityVisibility(projectsEntity)
    syncPanelEntityVisibility(controlsEntity)
    syncPanelEntityVisibility(controlsFlatRefEntity)
    syncPanelEntityVisibility(projectEntity)
  }

  private fun syncPanelEntityVisibility(entity: Entity?) {
    if (entity == null) return
    val arbiter = panelArbitersByEntityId[entity.id] ?: return
    val visible = entity.hasComponent<Visible>() && entity.getComponent<Visible>().isVisible
    val previous = panelVisibleCache.put(entity.id, visible)
    if (previous == visible) return
    val effect = synchronized(inputArbiterLock) {
      inputArbiterLogic.onPanelVisibilityChanged(arbiter.panelHandle, visible)
    }
    for (srcId in effect.releasedSourceIds) {
      val pending = pendingPointerDispatches[srcId]
      if (pending?.panelHandle == arbiter.panelHandle) {
        pendingPointerDispatches.remove(srcId)
      }
    }
    if (effect.releasedSourceIds.isNotEmpty()) {
      arbiter.resetSources(effect.releasedSourceIds, SystemClock.uptimeMillis())
    }
    for (srcId in effect.sourcesToClearSceneFocus) {
      sourceEntitiesById[srcId]?.let { src ->
        scene.onNoIntersectionInput(src, 0, 0)
        reconcileIsdkSelectCount(src, clampOnlyIfBelow = false)
      }
    }
  }

  private fun pollControllerInputHealth() {
    val currentActiveIds = mutableSetOf<Long>()
    val now = SystemClock.uptimeMillis()
    val staleIds = mutableListOf<Long>()
    val idleActiveSources = mutableListOf<Entity>()
    synchronized(inputArbiterLock) {
      for (entity in Query.where { has(Controller.id) }.eval()) {
        val controller = entity.getComponent<Controller>()
        sourceEntitiesById[entity.id] = entity
        if (controller.isActive) {
          currentActiveIds.add(entity.id)
          val clickPressed = (controller.buttonState and PanelConfigOptions.DEFAULT_CLICK_BUTTONS) != 0
          inputArbiterLogic.updateHardwareState(entity.id, clickPressed)
          if (!clickPressed && !inputArbiterLogic.hasAnyGenuineSelect(entity.id)) {
            idleActiveSources.add(entity)
          }
        } else if (entity.id in activeControllerIds) {
          staleIds.add(entity.id)
        }
      }
      for (prevId in activeControllerIds) {
        if (prevId !in currentActiveIds && prevId !in staleIds) {
          staleIds.add(prevId)
        }
      }
      activeControllerIds.clear()
      activeControllerIds.addAll(currentActiveIds)
    }
    for (idleSource in idleActiveSources) {
      reconcileIsdkSelectCount(idleSource, clampOnlyIfBelow = false)
    }
    if (staleIds.isEmpty()) return
    for (staleId in staleIds) {
      pendingPointerDispatches.remove(staleId)
      val affectedHandles = synchronized(inputArbiterLock) {
        inputArbiterLogic.onSourceInactive(staleId)
      }
      for (handle in affectedHandles) {
        panelArbitersByHandle[handle]?.resetSources(listOf(staleId), now)
      }
      sourceEntitiesById[staleId]?.let { src ->
        scene.onNoIntersectionInput(src, 0, 0)
        reconcileIsdkSelectCount(src, clampOnlyIfBelow = false)
      }
    }
  }

  private inner class PanelInputArbiter(
    private val panelSceneObject: SceneObject,
    private val surfaceName: String,
  ) : InputListener {
    val panelHandle: Long
      get() = panelSceneObject.handle

    private var delegate: PanelInputListener = newDelegate()
    private val activeDownTimes = ConcurrentHashMap<Long, Long>()

    private fun newDelegate(): PanelInputListener {
      return PanelInputListener(spatialContext, PanelConfigOptions.DEFAULT_CLICK_BUTTONS, scene)
    }

    fun resetSources(sourceIds: List<Long>, downTime: Long) {
      for (srcId in sourceIds) {
        val effectiveDownTime = activeDownTimes.remove(srcId) ?: downTime
        sourceEntitiesById[srcId]?.let { src -> delegate.stopInput(panelSceneObject, src, effectiveDownTime) }
      }
      delegate = newDelegate()
    }

    private fun resolveDownTime(
      sourceId: Long,
      action: PanelDispatchAction,
      sceneDownTime: Long,
      nowMs: Long,
    ): Long {
      val clickPressed = (action.buttonState and PanelConfigOptions.DEFAULT_CLICK_BUTTONS) != 0
      val clickChanged = (action.changedButtons and PanelConfigOptions.DEFAULT_CLICK_BUTTONS) != 0
      return when {
        action.synthesizedPokeTransition && clickPressed -> {
          nowMs.also { activeDownTimes[sourceId] = it }
        }
        action.synthesizedPokeTransition && !clickPressed -> {
          activeDownTimes.remove(sourceId) ?: sceneDownTime
        }
        clickChanged && clickPressed -> {
          sceneDownTime.also { activeDownTimes[sourceId] = it }
        }
        clickPressed -> {
          activeDownTimes[sourceId] ?: sceneDownTime
        }
        clickChanged -> {
          activeDownTimes.remove(sourceId) ?: sceneDownTime
        }
        else -> {
          activeDownTimes.remove(sourceId)
          sceneDownTime
        }
      }
    }

    private fun executeDispatch(
      receiver: SceneObject,
      hitInfo: HitInfo,
      sourceOfInput: Entity,
      changedButtons: Int,
      buttonState: Int,
      downTime: Long,
      allowForward: Boolean,
    ): Boolean {
      val nowMs = SystemClock.uptimeMillis()
      val sourceId = sourceOfInput.id
      sourceEntitiesById[sourceId] = sourceOfInput
      val controller = if (sourceOfInput.hasComponent<Controller>()) sourceOfInput.getComponent<Controller>() else null
      val hardwareButtonState = if (controller != null && controller.isActive) controller.buttonState else 0
      val action = synchronized(inputArbiterLock) {
        inputArbiterLogic.evaluateDispatch(
          receiverPanelHandle = receiver.handle,
          hitPanelHandle = if (allowForward) hitInfo.sceneObjectHandle else receiver.handle,
          sourceId = sourceId,
          sourceKind = sourceKindOf(controller),
          changedButtons = changedButtons,
          buttonState = buttonState,
          hardwareButtonState = hardwareButtonState,
          clickButtonsMask = PanelConfigOptions.DEFAULT_CLICK_BUTTONS,
          buttonABit = ButtonBits.ButtonA,
          handTriggerMask = ButtonBits.ButtonTriggerL or ButtonBits.ButtonTriggerR,
          nowMs = nowMs,
        )
      }
      if (action.stopCurrentSourceBeforeDispatch) {
        val stopDownTime = activeDownTimes.remove(sourceId) ?: downTime
        delegate.stopInput(receiver, sourceOfInput, stopDownTime)
      }
      action.releasePreviousSourceId?.let { prevId ->
        val prevDownTime = activeDownTimes.remove(prevId) ?: downTime
        sourceEntitiesById[prevId]?.let { prev -> delegate.stopInput(receiver, prev, prevDownTime) }
      }
      if (action.resetDelegateBeforeDispatch) {
        delegate = newDelegate()
      }
      if (!action.allow) {
        if (allowForward) {
          action.forwardHoverToPanelHandle?.let { targetHandle ->
            panelArbitersByHandle[targetHandle]?.dispatchHoverRedirect(hitInfo, sourceOfInput, downTime)
          }
        }
        return false
      }
      val effectiveDownTime = resolveDownTime(sourceId, action, downTime, nowMs)
      return delegate.onInput(
        receiver,
        hitInfo,
        sourceOfInput,
        action.changedButtons,
        action.buttonState,
        effectiveDownTime,
      )
    }

    fun dispatchHoverRedirect(hitInfo: HitInfo, sourceOfInput: Entity, downTime: Long): Boolean {
      return executeDispatch(
        receiver = panelSceneObject,
        hitInfo = hitInfo,
        sourceOfInput = sourceOfInput,
        changedButtons = 0,
        buttonState = 0,
        downTime = downTime,
        allowForward = false,
      )
    }

    override fun onInput(
      receiver: SceneObject,
      hitInfo: HitInfo,
      sourceOfInput: Entity,
      changedButtons: Int,
      buttonState: Int,
      downTime: Long,
    ): Boolean {
      pendingPointerDispatches.remove(sourceOfInput.id)
      return executeDispatch(
        receiver = receiver,
        hitInfo = hitInfo,
        sourceOfInput = sourceOfInput,
        changedButtons = changedButtons,
        buttonState = buttonState,
        downTime = downTime,
        allowForward = true,
      )
    }

    override fun stopInput(receiver: SceneObject, sourceOfInput: Entity, downTime: Long) {
      val effectiveDownTime = activeDownTimes.remove(sourceOfInput.id) ?: downTime
      delegate.stopInput(receiver, sourceOfInput, effectiveDownTime)
      val resetIdle = synchronized(inputArbiterLock) {
        inputArbiterLogic.onStopInput(receiver.handle, sourceOfInput.id)
        inputArbiterLogic.isPanelIdle(receiver.handle)
      }
      if (resetIdle) {
        delegate = newDelegate()
      }
    }

    override fun onPointerEvent(
      receiver: SceneObject,
      hitInfo: HitInfo,
      eventType: Int,
      sourceOfInput: Entity,
      scrollInfo: Vector2,
      semanticType: Int,
    ) {
      delegate.onPointerEvent(receiver, hitInfo, eventType, sourceOfInput, scrollInfo, semanticType)
    }
  }
}
