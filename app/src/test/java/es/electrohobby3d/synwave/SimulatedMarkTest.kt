// =============================================================================
// SYNWAVE - SimulatedMarkTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class SimulatedMarkTest {
    // Gradle runs the unit tests in the module folder.
    private val code = File("src/main/java").walk().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }

    private fun times(text: String) = code.split(text).size - 1

    @Test
    fun `the mark is drawn in one place only`() {
        assertEquals("the declaration and the one call", 2, times("SimulatedMark()"))
        assertEquals(1, times("R.string.simulated_data"))
        assertEquals(0, times("R.string.simulated_mark"))
    }

    @Test
    fun `each of the eight languages has the one text`() {
        val folders = listOf("values", "values-es", "values-de", "values-fr", "values-it", "values-ja", "values-zh", "values-pt-rPT")
        folders.forEach { folder ->
            val text = File("src/main/res/$folder").listFiles().orEmpty().filter { it.name.startsWith("strings") }.joinToString("\n") { it.readText() }
            assertEquals(folder, 1, text.split("name=\"simulated_data\"").size - 1)
            assertEquals(folder, 0, text.split("name=\"simulated_mark\"").size - 1)
        }
    }
}
