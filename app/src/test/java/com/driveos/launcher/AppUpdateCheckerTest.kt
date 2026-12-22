package com.driveos.launcher

import com.driveos.launcher.data.updates.AppUpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCheckerTest {

    @Test
    fun isNewerVersion_comparesSemanticNumbersAccurately() {
        assertTrue(AppUpdateChecker.isNewerVersion("v1.1.0", "1.0.0"))
        assertTrue(AppUpdateChecker.isNewerVersion("1.0.10", "1.0.2"))
        assertTrue(AppUpdateChecker.isNewerVersion("2.0.0", "1.9.9"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.0.0", "1.0.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("v1.0.0", "1.0.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("0.9.9", "1.0.0"))
    }

    @Test
    fun parseReleaseJson_extractsApkAssetAndNotes() {
        val json = """
            {
              "tag_name": "v1.2.0",
              "body": "- Correção de rádio\n- Melhorias de performance",
              "html_url": "https://github.com/gustavooq/driveos-launcher/releases/tag/v1.2.0",
              "assets": [
                {
                  "name": "notes.txt",
                  "browser_download_url": "https://example.com/notes.txt"
                },
                {
                  "name": "app-release.apk",
                  "browser_download_url": "https://example.com/app-release.apk"
                }
              ]
            }
        """.trimIndent()

        val parsed = AppUpdateChecker.parseReleaseJson(json, currentVersionName = "1.0.0")
        assertTrue(parsed.isUpdateAvailable)
        assertEquals("v1.2.0", parsed.tagName)
        assertEquals("1.2.0", parsed.versionName)
        assertEquals("https://example.com/app-release.apk", parsed.apkDownloadUrl)
        assertTrue(parsed.releaseNotes.contains("Correção de rádio"))
    }
}
