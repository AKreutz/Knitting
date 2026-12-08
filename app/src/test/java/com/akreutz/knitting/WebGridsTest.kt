package com.akreutz.knitting

import com.akreutz.knitting.ui.projects.parseGridLines
import com.akreutz.knitting.web.WebGrids
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WebGridsTest {
    @Test
    fun colorsListsEnglishAndGermanNames() {
        val colors = JSONObject(WebGrids.colors()).getJSONArray("colors")
        val shades = (0 until colors.length()).associate {
            colors.getJSONObject(it).getString("name") to colors.getJSONObject(it).getString("shade")
        }
        assertEquals("#b5493b", shades["rot"])
        assertEquals(shades["red"], shades["rot"])
        assertTrue("navy" in shades)
        assertTrue("marine" in shades)
        val names = (0 until colors.length()).map { colors.getJSONObject(it).getString("name") }
        assertEquals(names.sorted(), names)
    }

    @Test
    fun importReadsTheAppsFormat() {
        val text = "2D\r\n01\ncolors\n10\n03\n"
        val answer = WebGrids.import(text)
        assertEquals(200, answer.status)
        val grid = JSONObject(answer.json)
        val expected = parseGridLines(text.lines())!!
        assertEquals(2, grid.getInt("rows"))
        assertEquals(2, grid.getInt("cols"))
        assertEquals(expected.stitches, grid.getString("stitches"))
        assertEquals(expected.colors, grid.getString("colors"))
        assertEquals(0, grid.getJSONArray("colorNames").length())
    }

    @Test
    fun importRejectsBadFiles() {
        assertEquals(400 to """{"error":"invalid"}""", WebGrids.import("0F\n00").let { it.status to it.json })
        assertEquals(400, WebGrids.import(List(51) { "0" }.joinToString("\n")).status)
        assertEquals(400, WebGrids.import("").status)
    }
}
