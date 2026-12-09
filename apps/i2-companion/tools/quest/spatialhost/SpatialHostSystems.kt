package com.mrdj.i2companion

import com.meta.spatial.core.SystemBase
import com.meta.spatial.core.SystemDependencies
import com.meta.spatial.core.SystemDependencyConfig
import com.meta.spatial.core.SystemManager
import com.meta.spatial.toolkit.TickAnimationSystem
import com.meta.spatial.toolkit.TickDataModelSystem
import com.meta.spatial.toolkit.TickTransformSystem

/** Register after super.onCreate(), before VrActivity sorts the graph in onPostResume(). */
internal fun registerSpatialHostSystems(
  manager: SystemManager,
  placement: FaceUserSystem,
  mist: MistTrailSystem,
) {
  manager.registerSystem(placement)
  manager.registerLateSystem(mist)
}

internal class FaceUserSystem(
  private val onFrame: (Float) -> Unit,
  private val onReset: () -> Unit,
) : SystemBase() {
  @Volatile private var lastNanos = 0L

  fun resetTimer() {
    lastNanos = 0L
    onReset()
  }

  // SDK 0.15: mustRunAfter contains SUCCESSORS, not prerequisites. Preserve panel ordering.
  override fun getDependencies() = SystemDependencies(
    mustRunAfter = mutableSetOf(
      SystemDependencyConfig(TickDataModelSystem::class, false),
      SystemDependencyConfig(TickTransformSystem::class, false),
    ),
  )

  override fun execute() {
    val now = System.nanoTime()
    val dt = if (lastNanos == 0L) 0f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
    lastNanos = now
    onFrame(dt)
  }
}

internal class MistTrailSystem(private val onFrame: () -> Unit) : SystemBase() {
  // SDK 0.15: mustRunBefore contains PREDECESSORS. Its late clock -> animation ->
  // transform chain must finish before reading animated parent matrices and writing wisps.
  // SceneUpdateTickTimeSystem starts that chain; it is not a final render/submit fence.
  override fun getDependencies() = SystemDependencies(
    mustRunBefore = mutableSetOf(
      SystemDependencyConfig(FaceUserSystem::class, false),
      SystemDependencyConfig(TickAnimationSystem::class, false),
      SystemDependencyConfig(TickTransformSystem::class, false),
    ),
  )

  override fun execute() = onFrame()
}
