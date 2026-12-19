package com.akreutz.knitting

import com.akreutz.knitting.data.ProjectColor
import com.akreutz.knitting.ui.projects.allShown
import com.akreutz.knitting.ui.projects.names
import com.akreutz.knitting.ui.projects.yarnColorOrNull
import com.akreutz.knitting.ui.projects.yarns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YarnColorsTest {
    private val colors = listOf("Navy", "Sunrise", "Dark  Green").mapIndexed { i, name -> ProjectColor(id = i + 1L, name = name) }

    @Test
    fun aStepsColorsAreInTheProjectsOrder() {
        val yarns = colors.yarns("3,1")
        assertEquals(listOf("Navy", "Dark  Green"), yarns.map { it.name })
        assertEquals(listOf(yarnColorOrNull("navy"), yarnColorOrNull("dark green")), yarns.map { it.shade })
        assertTrue(yarns.allShown())
        assertEquals("Navy / Dark  Green", yarns.names())
    }

    @Test
    fun aColorWithoutAShadeIsWrittenOut() {
        assertEquals(listOf(true, false), colors.yarns("1,2").map { it.shade != null })
        assertFalse(colors.yarns("1,2").allShown())
        assertNull(colors.yarns(null).names())
        assertTrue(colors.yarns("9").isEmpty())
    }
}
