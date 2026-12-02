package app.gamenative.ui.screen.wow

import android.content.Context
import android.os.Build
import android.view.Display
import android.view.WindowManager
import java.io.File

/**
 * PC mode: the game runs on the 16:9 virtual display that the wow2pc web page creates (through scrcpy) to stream
 * it to a PC monitor, played with the PC's keyboard and mouse. The handheld-only parts are turned off there:
 * WoW's gamepad interface, the on-screen controls and the performance overlay.
 */
object PcMode {
    fun isActive(context: Context): Boolean {
        val display = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                context.display
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(WindowManager::class.java).defaultDisplay
            }
        }.getOrNull() ?: return false
        // Only scrcpy's virtual display: a handheld's own second screen (e.g. the Thor's) is not a PC.
        return display.displayId != Display.DEFAULT_DISPLAY && display.name.orEmpty().contains("scrcpy", ignoreCase = true)
    }
}

// Config.wtf settings that differ between handheld and PC play. Each mode keeps its own values: on every launch the
// values of the mode that ran last are saved to its file and the new mode's are applied, so in-game changes stick
// per mode. A key without a value in a mode is left at the game's default.
private val MODE_KEYS = listOf("GamePadEnable", "InputDeviceInterfaceStyle", "uiScale", "useUiScale")
private val MODE_DEFAULTS = mapOf(
    false to mapOf("GamePadEnable" to "\"1\"", "InputDeviceInterfaceStyle" to "\"1\""),
    true to mapOf("GamePadEnable" to "\"0\""),
)
private const val MODE_MARKER = "wowforever-mode"
// Written by the wow2pc web page when it copies the UI settings over from the player's PC install.
internal const val PC_IMPORT_FILE = "wowforever-pc-import.cvars"

private fun modeFile(wtfDir: File, pcMode: Boolean) = File(wtfDir, if (pcMode) "wowforever-pc.cvars" else "wowforever-handheld.cvars")

private fun modeKey(line: String): String? {
    if (!line.startsWith("SET ", ignoreCase = true)) return null
    val key = line.substring(4).substringBefore(' ')
    return MODE_KEYS.firstOrNull { it.equals(key, ignoreCase = true) }
}

private fun readModeValues(file: File): Map<String, String>? = file.takeIf { it.isFile }?.readLines()
    ?.mapNotNull { line -> modeKey(line)?.let { it to line.substring(4).substringAfter(' ').trim() } }
    ?.filter { it.second.isNotEmpty() }
    ?.toMap()

internal fun applyDisplayMode(configWtf: File, pcMode: Boolean) {
    val wtfDir = configWtf.parentFile ?: return
    val marker = File(wtfDir, MODE_MARKER)
    val lastWasPc = marker.takeIf { it.isFile }?.readText()?.trim() == "pc"
    val lines = configWtf.readLines()

    val current = readModeValues(configWtf).orEmpty()
    modeFile(wtfDir, lastWasPc).writeText(current.entries.joinToString("") { "SET ${it.key} ${it.value}\n" })

    var target = readModeValues(modeFile(wtfDir, pcMode)) ?: MODE_DEFAULTS.getValue(pcMode)
    val importFile = File(wtfDir, PC_IMPORT_FILE)
    if (pcMode && importFile.isFile) {
        target = target + readModeValues(importFile).orEmpty()
        importFile.delete()
    }
    val kept = lines.filter { modeKey(it) == null }
    configWtf.writeText((kept + target.map { "SET ${it.key} ${it.value}" }).joinToString("\n") + "\n")
    marker.writeText(if (pcMode) "pc" else "handheld")
}
