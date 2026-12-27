package com.qalamnotes.app

import com.qalamnotes.app.data.model.DrawingStroke
import com.qalamnotes.app.data.model.PenTool
import com.qalamnotes.app.data.model.StrokePoint
import com.qalamnotes.app.engine.InkRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InkRendererTest {

    @Test
    fun snapsNearlyStraightLine() {
        val pts = (0..10).map { i ->
            StrokePoint(x = i * 20f, y = 100f + if (i % 2 == 0) 2f else -2f)
        }
        val stroke = DrawingStroke(id = "s1", tool = PenTool.BALLPOINT, points = pts)
        val snapped = InkRenderer.trySnapShape(stroke)
        assertTrue(snapped.isShapeSnapped)
        assertEquals(2, snapped.points.size)
    }

    @Test
    fun eraserDetectsHitOnSegment() {
        val stroke = DrawingStroke(
            id = "s2",
            width = 6f,
            points = listOf(StrokePoint(0f, 0f), StrokePoint(100f, 0f))
        )
        assertTrue(InkRenderer.strokeIntersectsPoint(stroke, 50f, 4f, 10f))
        assertFalse(InkRenderer.strokeIntersectsPoint(stroke, 50f, 60f, 10f))
    }

    @Test
    fun lassoSelectsStrokeInsidePolygon() {
        val poly = listOf(
            StrokePoint(0f, 0f),
            StrokePoint(100f, 0f),
            StrokePoint(100f, 100f),
            StrokePoint(0f, 100f)
        )
        val inside = DrawingStroke(
            id = "in",
            points = listOf(StrokePoint(40f, 40f), StrokePoint(60f, 60f))
        )
        val outside = DrawingStroke(
            id = "out",
            points = listOf(StrokePoint(200f, 200f), StrokePoint(240f, 240f))
        )
        assertTrue(InkRenderer.strokeInsideLasso(inside, poly))
        assertFalse(InkRenderer.strokeInsideLasso(outside, poly))
    }
}
