package app.gamenative.ui.screen.wow

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class BundledAddonsTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun install(version: String): File = tempFolder.newFolder().also {
        File(it, WowClientDownloader.BUILD_INFO).writeText(
            "Branch!STRING:0|Active!DEC:1|Version!STRING:0|Product!STRING:0\nus|1|$version|${WowClientDownloader.TARGET_PRODUCT}\n",
        )
    }

    @Test
    fun interfaceVersion_fromClientVersion() {
        assertEquals("11508", BundledAddons.interfaceVersion(install("1.15.8.62345")))
        assertEquals("50501", BundledAddons.interfaceVersion(install("5.5.1.61000")))
    }

    @Test
    fun interfaceVersion_unknownWithoutBuildInfo() {
        assertNull(BundledAddons.interfaceVersion(tempFolder.newFolder()))
    }
}
