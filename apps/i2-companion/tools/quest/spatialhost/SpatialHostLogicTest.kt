package com.mrdj.i2companion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

class SpatialHostLogicTest {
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
  fun boundedChatStateNeverExceedsSnapshotCap() {
    val state = BoundedChatState()
    val escapedPayload = "\u0001".repeat(SpatialHostConfig.CHAT_TEXT_MAX_CHARS - 1) + "a"
    for (i in 1..40) {
      assertTrue("message $i should succeed", state.appendMessage(escapedPayload))
      val json = state.snapshotJson()
      assertTrue(
        "snapshot length ${json.length} exceeded cap",
        json.length <= SpatialHostConfig.SNAPSHOT_MAX_CHARS,
      )
    }
    assertTrue(state.size() in 1..SpatialHostConfig.CHAT_MESSAGE_MAX_COUNT)

    val tinyCapState = BoundedChatState(maxCount = 50, maxSnapshotChars = 120)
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
}
