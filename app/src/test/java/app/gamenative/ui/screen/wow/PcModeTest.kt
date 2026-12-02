package app.gamenative.ui.screen.wow

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PcModeTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun config(text: String) = File(tempFolder.newFolder(), "Config.wtf").apply { writeText(text) }

    private fun modeLines(config: File) = config.readLines().filter {
        listOf("GamePadEnable", "InputDeviceInterfaceStyle", "uiScale", "useUiScale").any { k -> it.startsWith("SET $k ") }
    }.sorted()

    @Test
    fun handheld_keepsGamepadInterface() {
        val c = config("SET gxApi \"D3D11\"\nSET GamePadEnable \"1\"\nSET InputDeviceInterfaceStyle \"1\"\n")
        applyDisplayMode(c, pcMode = false)
        assertEquals(listOf("SET GamePadEnable \"1\"", "SET InputDeviceInterfaceStyle \"1\""), modeLines(c))
        assertEquals("SET gxApi \"D3D11\"", c.readLines().first())
    }

    @Test
    fun pc_turnsGamepadInterfaceOff_andHandheldComesBack() {
        val c = config("SET GamePadEnable \"1\"\nSET InputDeviceInterfaceStyle \"1\"\nSET uiScale \"0.9\"\n")
        applyDisplayMode(c, pcMode = true)
        assertEquals(listOf("SET GamePadEnable \"0\""), modeLines(c))

        // Changed in game on the PC, then played on the phone, then on the PC again.
        c.appendText("SET uiScale \"0.64\"\n")
        applyDisplayMode(c, pcMode = false)
        assertEquals(listOf("SET GamePadEnable \"1\"", "SET InputDeviceInterfaceStyle \"1\"", "SET uiScale \"0.9\""), modeLines(c))
        applyDisplayMode(c, pcMode = true)
        assertEquals(listOf("SET GamePadEnable \"0\"", "SET uiScale \"0.64\""), modeLines(c))
    }

    @Test
    fun pcImport_isAppliedOnce() {
        val c = config("SET GamePadEnable \"1\"\n")
        val importFile = File(c.parentFile, PC_IMPORT_FILE).apply { writeText("SET uiScale \"0.71\"\nSET useUiScale \"1\"\n") }
        applyDisplayMode(c, pcMode = true)
        assertEquals(listOf("SET GamePadEnable \"0\"", "SET uiScale \"0.71\"", "SET useUiScale \"1\""), modeLines(c))
        assertFalse(importFile.exists())
    }
}
