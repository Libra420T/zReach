package com.zreach.app.engine

import com.zreach.app.model.AccelerationCurve
import com.zreach.app.model.PadAction
import com.zreach.app.model.ZReachConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TouchpadGestureEngineTest {

  private fun createEngine(): TouchpadGestureEngine {
    return TouchpadGestureEngine(
      initialScreenWidthPx = 2000f,
      initialScreenHeightPx = 2200f,
      initialDensity = 3f,
    ).apply {
      updateDimensions(2000f, 2200f, 3f, 164f)
    }
  }

  @Test
  fun dragThumbInsidePad_movesCursorSmoothlyWithinBounds() {
    val engine = createEngine()
    val cfg = ZReachConfig(cursorSpeed = 2.0f, accelerationCurve = AccelerationCurve.NONE)
    val startX = engine.cursorX
    val startY = engine.cursorY

    engine.onDown(240f, 240f, 1400f, 1600f, 100L, cfg)
    // Exceed tapSlopDp (6dp * 3 = 18px)
    engine.onMove(270f, 240f, 1430f, 1600f, 116L, cfg)
    val events = engine.onMove(320f, 210f, 1480f, 1570f, 132L, cfg)

    assertTrue(events.any { it is EngineEvent.MoveCursor })
    assertTrue(engine.cursorX > startX)
    assertTrue(engine.cursorY < startY)
  }

  @Test
  fun instantSingleTap_firesClickImmediatelyOnRelease() {
    val engine = createEngine()
    val cfg = ZReachConfig(
      singleTapAction = PadAction.TAP_AT_CURSOR,
      doubleTapAction = PadAction.NONE,
      doubleTapAndHoldDrag = false,
    )
    engine.onDown(240f, 240f, 1400f, 1600f, 100L, cfg)
    val upEvents = engine.onUp(242f, 241f, 150L, cfg)

    val actionEvent = upEvents.filterIsInstance<EngineEvent.ExecuteAction>().single()
    assertEquals(PadAction.TAP_AT_CURSOR, actionEvent.action)
  }

  @Test
  fun deferredDoubleTap_suppressesSingleTapAndFiresDoubleTap() {
    val engine = createEngine()
    val cfg = ZReachConfig(
      singleTapAction = PadAction.TAP_AT_CURSOR,
      doubleTapAction = PadAction.DOUBLE_TAP_AT_CURSOR,
      instantSingleTap = false,
      doubleTapWindowMs = 240,
    )
    // First tap
    engine.onDown(240f, 240f, 1400f, 1600f, 100L, cfg)
    val firstUp = engine.onUp(240f, 240f, 140L, cfg)
    assertTrue(firstUp.none { it is EngineEvent.ExecuteAction })

    // Second tap within 240ms
    engine.onDown(240f, 240f, 1400f, 1600f, 240L, cfg)
    val secondUp = engine.onUp(240f, 240f, 290L, cfg)

    val actions = secondUp.filterIsInstance<EngineEvent.ExecuteAction>()
    assertEquals(1, actions.size)
    assertEquals(PadAction.DOUBLE_TAP_AT_CURSOR, actions.first().action)
  }

  @Test
  fun deferredSingleTap_firesAfterDoubleTapWindowExpires() {
    val engine = createEngine()
    val cfg = ZReachConfig(
      singleTapAction = PadAction.TAP_AT_CURSOR,
      doubleTapAction = PadAction.DOUBLE_TAP_AT_CURSOR,
      instantSingleTap = false,
      doubleTapWindowMs = 220,
    )
    engine.onDown(240f, 240f, 1400f, 1600f, 100L, cfg)
    engine.onUp(240f, 240f, 140L, cfg)

    val earlyTick = engine.onTick(250L, cfg)
    assertTrue(earlyTick.none { it is EngineEvent.ExecuteAction })

    val expiredTick = engine.onTick(370L, cfg)
    val actions = expiredTick.filterIsInstance<EngineEvent.ExecuteAction>()
    assertEquals(1, actions.size)
    assertEquals(PadAction.TAP_AT_CURSOR, actions.first().action)
  }

  @Test
  fun tapAndHold_triggersConfiguredActionAfterLongPressDelay() {
    val engine = createEngine()
    val cfg = ZReachConfig(
      tapAndHoldAction = PadAction.LONG_PRESS_AT_CURSOR,
      longPressDelayMs = 400,
    )
    engine.onDown(240f, 240f, 1400f, 1600f, 100L, cfg)
    val before = engine.onTick(450L, cfg)
    assertTrue(before.none { it is EngineEvent.ExecuteAction })

    val after = engine.onTick(520L, cfg)
    val action = after.filterIsInstance<EngineEvent.ExecuteAction>().single()
    assertEquals(PadAction.LONG_PRESS_AT_CURSOR, action.action)
  }

  @Test
  fun doubleTapAndHoldDrag_startsMovesAndEndsDragStroke() {
    val engine = createEngine()
    val cfg = ZReachConfig(
      doubleTapAndHoldDrag = true,
      doubleTapWindowMs = 240,
      instantSingleTap = false,
    )
    engine.onDown(240f, 240f, 1400f, 1600f, 100L, cfg)
    engine.onUp(240f, 240f, 140L, cfg)

    engine.onDown(240f, 240f, 1400f, 1600f, 220L, cfg)
    val moveEvents = engine.onMove(290f, 240f, 1450f, 1600f, 250L, cfg)
    assertTrue(moveEvents.any { it is EngineEvent.StartDrag })
    assertTrue(moveEvents.any { it is EngineEvent.MoveDrag })

    val endEvents = engine.onUp(290f, 240f, 320L, cfg)
    assertTrue(endEvents.any { it is EngineEvent.EndDrag })
  }

  @Test
  fun rimScroll_draggingAlongOuterEdgeStartsMovesAndEndsContinuousScroll() {
    val engine = createEngine()
    val cfg = ZReachConfig(rimScrollEnabled = true, scrollSpeed = 1.5f)
    // Pad diameter 164dp * 3 = 492px -> radius = 246px. Outer rim >= 0.84 * 246 = 207px from center (246, 246)
    val rimX = 246f + 225f
    val rimY = 246f
    engine.onDown(rimX, rimY, 1600f, 1600f, 100L, cfg)
    val move1 = engine.onMove(rimX, rimY + 25f, 1600f, 1625f, 120L, cfg)
    val move2 = engine.onMove(rimX, rimY + 75f, 1600f, 1675f, 140L, cfg)
    val up = engine.onUp(rimX, rimY + 75f, 160L, cfg)

    assertTrue(move1.any { it is EngineEvent.StartScroll })
    assertTrue(move2.any { it is EngineEvent.MoveScroll })
    assertTrue(up.any { it is EngineEvent.EndScroll })
  }

  @Test
  fun idleTimeout_transitionsToIdleAndWakesOnTouch() {
    val engine = createEngine()
    val cfg = ZReachConfig(idleTimeoutSeconds = 5)
    engine.onDown(240f, 240f, 1400f, 1600f, 1000L, cfg)
    engine.onUp(240f, 240f, 1040L, cfg)
    assertFalse(engine.isIdle)

    engine.onTick(6200L, cfg)
    assertTrue(engine.isIdle)

    engine.onDown(240f, 240f, 1400f, 1600f, 6500L, cfg)
    assertFalse(engine.isIdle)
  }

  @Test
  fun scrollMode_locksDominantVerticalAxisAndSnapsHorizontalWobble() {
    val engine = createEngine()
    val cfg = ZReachConfig(scrollSpeed = 1.5f, naturalScroll = false)
    engine.toggleScrollMode()
    assertTrue(engine.scrollModeActive)

    engine.onDown(240f, 240f, 1400f, 1600f, 100L, cfg)
    // Move past slop with mostly vertical motion and slight horizontal thumb wobble
    val startEvents = engine.onMove(246f, 268f, 1406f, 1628f, 116L, cfg)
      .filterIsInstance<EngineEvent.StartScroll>()
    val moveEvents = engine.onMove(252f, 320f, 1412f, 1680f, 132L, cfg)
      .filterIsInstance<EngineEvent.MoveScroll>()
    val endEvents = engine.onUp(252f, 320f, 150L, cfg)
      .filterIsInstance<EngineEvent.EndScroll>()

    assertEquals(1, startEvents.size)
    assertEquals(0f, startEvents.first().initialDx, 0.001f)
    assertTrue(startEvents.first().initialDy < 0f)

    assertTrue(moveEvents.isNotEmpty())
    assertEquals(0f, moveEvents.first().dx, 0.001f)
    assertTrue(moveEvents.first().dy < 0f)

    assertEquals(1, endEvents.size)
  }

  @Test
  fun toggleScrollModeOffMidScroll_emitsEndScrollCleanly() {
    val engine = createEngine()
    val cfg = ZReachConfig(scrollSpeed = 1.5f)
    engine.toggleScrollMode()
    engine.onDown(240f, 240f, 1400f, 1600f, 100L, cfg)
    engine.onMove(240f, 280f, 1400f, 1640f, 120L, cfg)

    val toggleOffEvents = engine.toggleScrollMode()
    assertFalse(engine.scrollModeActive)
    assertTrue(toggleOffEvents.any { it is EngineEvent.EndScroll })
  }

  @Test
  fun updateDimensions_preservesCursorProportionOnRotation() {
    val engine = createEngine()
    engine.setCursorPosition(1600f, 440f) // 80% X, 20% Y on 2000x2200

    engine.updateDimensions(
      screenWidthPx = 2200f,
      screenHeightPx = 2000f,
      density = 3f,
      padDiameterDp = 164f,
    )

    assertEquals(1760f, engine.cursorX, 0.5f)
    assertEquals(400f, engine.cursorY, 0.5f)
  }

  @Test
  fun tapExitsScrollMode_exitsScrollWithoutPerformingClickAction() {
    val engine = createEngine()
    val cfg = ZReachConfig(
      tapExitsScrollMode = true,
      singleTapAction = PadAction.TAP_AT_CURSOR,
      doubleTapAction = PadAction.NAV_BACK,
    )
    engine.toggleScrollMode()
    assertTrue(engine.scrollModeActive)

    engine.onDown(240f, 240f, 1400f, 1600f, 100L, cfg)
    val upEvents = engine.onUp(240f, 240f, 140L, cfg)

    assertFalse(engine.scrollModeActive)
    assertTrue(upEvents.none { it is EngineEvent.ExecuteAction })
  }

  @Test
  fun scrollModeQuickFlick_emitsFlingMomentumWhenEnabledAndZeroWhenDisabled() {
    val engine = createEngine()
    val cfgWithMomentum = ZReachConfig(
      scrollSpeed = 2.0f,
      naturalScroll = false,
      scrollMomentumEnabled = true,
    )
    engine.toggleScrollMode()

    engine.onDown(240f, 240f, 1400f, 1600f, 100L, cfgWithMomentum)
    engine.onMove(240f, 280f, 1400f, 1640f, 114L, cfgWithMomentum)
    engine.onMove(240f, 360f, 1400f, 1720f, 126L, cfgWithMomentum)
    val endWithMomentum = engine.onUp(240f, 360f, 134L, cfgWithMomentum)
      .filterIsInstance<EngineEvent.EndScroll>()
      .single()

    assertTrue(endWithMomentum.flingDy < -100f)
    assertEquals(0f, endWithMomentum.flingDx, 0.001f)

    val cfgNoMomentum = cfgWithMomentum.copy(scrollMomentumEnabled = false)
    engine.onDown(240f, 240f, 1400f, 1600f, 500L, cfgNoMomentum)
    engine.onMove(240f, 280f, 1400f, 1640f, 514L, cfgNoMomentum)
    engine.onMove(240f, 360f, 1400f, 1720f, 526L, cfgNoMomentum)
    val endWithoutMomentum = engine.onUp(240f, 360f, 534L, cfgNoMomentum)
      .filterIsInstance<EngineEvent.EndScroll>()
      .single()

    assertEquals(0f, endWithoutMomentum.flingDy, 0.001f)
  }

  @Test
  fun scrollModePausedRelease_suppressesFlingMomentum() {
    val engine = createEngine()
    val cfg = ZReachConfig(scrollSpeed = 2.0f, scrollMomentumEnabled = true)
    engine.toggleScrollMode()

    engine.onDown(240f, 240f, 1400f, 1600f, 100L, cfg)
    engine.onMove(240f, 290f, 1400f, 1650f, 116L, cfg)
    engine.onMove(240f, 360f, 1400f, 1720f, 132L, cfg)
    val endPaused = engine.onUp(240f, 360f, 260L, cfg)
      .filterIsInstance<EngineEvent.EndScroll>()
      .single()

    assertEquals(0f, endPaused.flingDy, 0.001f)
  }
}
