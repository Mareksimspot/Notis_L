package com.notis.choir.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.hypot

/**
 * One pen or highlighter mark. Points are x,y pairs normalized to the page (0..1),
 * and [width] is a fraction of the page width, so marks stay in place at any zoom or screen size.
 */
class Stroke(val color: Int, val width: Float, val points: FloatArray) {
    val pointCount get() = points.size / 2
    fun x(i: Int) = points[2 * i]
    fun y(i: Int) = points[2 * i + 1]
}

object AnnotationStore {

    fun load(file: File): Map<Int, List<Stroke>> {
        if (!file.exists()) return emptyMap()
        val pages = JSONObject(file.readText()).getJSONObject("pages")
        return pages.keys().asSequence().associate { key ->
            val arr = pages.getJSONArray(key)
            key.toInt() to (0 until arr.length()).map { i ->
                val s = arr.getJSONObject(i)
                val p = s.getJSONArray("p")
                Stroke(
                    color = s.getInt("c"),
                    width = s.getDouble("w").toFloat(),
                    points = FloatArray(p.length()) { p.getDouble(it).toFloat() },
                )
            }
        }
    }

    fun save(file: File, pages: Map<Int, List<Stroke>>) {
        val json = JSONObject()
        val pagesJson = JSONObject()
        pages.filterValues { it.isNotEmpty() }.forEach { (page, strokes) ->
            pagesJson.put(page.toString(), JSONArray().apply {
                strokes.forEach { s ->
                    put(JSONObject().apply {
                        put("c", s.color)
                        put("w", s.width.toDouble())
                        put("p", JSONArray().apply { s.points.forEach { put(round4(it)) } })
                    })
                }
            })
        }
        json.put("version", 1)
        json.put("pages", pagesJson)
        file.parentFile?.mkdirs()
        val temp = File(file.parentFile, file.name + ".part")
        temp.writeText(json.toString())
        temp.renameTo(file)
    }

    private fun round4(v: Float): Double = Math.round(v * 10000.0) / 10000.0
}

/**
 * True when an eraser circle of [radiusPx] at ([px], [py]) touches [stroke] drawn on a
 * page of [pageW] x [pageH] pixels. Works in pixels so the eraser is round on any page shape.
 */
fun eraserHits(stroke: Stroke, px: Float, py: Float, radiusPx: Float, pageW: Float, pageH: Float): Boolean {
    val reach = radiusPx + stroke.width * pageW / 2
    if (stroke.pointCount == 1) return hypot(stroke.x(0) * pageW - px, stroke.y(0) * pageH - py) <= reach
    for (i in 1 until stroke.pointCount) {
        val ax = stroke.x(i - 1) * pageW
        val ay = stroke.y(i - 1) * pageH
        val bx = stroke.x(i) * pageW
        val by = stroke.y(i) * pageH
        if (distanceToSegment(px, py, ax, ay, bx, by) <= reach) return true
    }
    return false
}

private fun distanceToSegment(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
    val dx = bx - ax
    val dy = by - ay
    val len2 = dx * dx + dy * dy
    val t = if (len2 == 0f) 0f else (((px - ax) * dx + (py - ay) * dy) / len2).coerceIn(0f, 1f)
    return hypot(px - (ax + t * dx), py - (ay + t * dy))
}
