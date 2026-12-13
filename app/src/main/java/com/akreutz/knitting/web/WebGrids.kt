package com.akreutz.knitting.web

import com.akreutz.knitting.ui.projects.parseGridLines
import com.akreutz.knitting.ui.projects.yarnColorNames
import org.json.JSONArray
import org.json.JSONObject

/**
 * What the browser's grid editor asks the phone, because only the app knows it: the yarn colors it has a shade for, and
 * grid files read with the app's own importer, so their format cannot drift from the phone's.
 */
object WebGrids {
    /** `{"colors":[{"name","shade"}]}`: every known name in lower case, English and German, sorted, with its `#rrggbb` shade. */
    fun colors(): String {
        val colors = JSONArray()
        yarnColorNames().toSortedMap().forEach { (name, shade) ->
            colors.put(JSONObject().put("name", name).put("shade", WebProtocol.hex(shade)))
        }
        return JSONObject().put("colors", colors).toString()
    }

    /**
     * Reads a grid file's [text] as the app's "Import from file" does: 200 with `{"rows","cols","stitches","colors",
     * "colorNames":[],"guides":[]}` (files carry only the fixed colors and no guide lines), or 400 `{"error":"invalid"}`.
     */
    fun import(text: String): WebAnswer {
        val grid = parseGridLines(text.lines()) ?: return WebAnswer(400, """{"error":"invalid"}""")
        val json = JSONObject()
            .put("rows", grid.rows)
            .put("cols", grid.columns)
            .put("stitches", grid.stitches)
            .put("colors", grid.colors)
            .put("colorNames", JSONArray())
            .put("guides", JSONArray())
        return WebAnswer(200, json.toString())
    }
}
