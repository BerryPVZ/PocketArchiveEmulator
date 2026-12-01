package com.armsx.flashpoint

import org.junit.Assert.*
import org.junit.Before
import org.junit.After
import org.junit.Test
import java.io.File
import com.armsx.flashpoint.core.Game
import com.armsx.flashpoint.game.Launch
import com.armsx.flashpoint.game.Runner
import kotlinx.serialization.json.*

class BeyondLaunchTest {
    @Before fun setup() = ArchiveProfile.configure(File("src/main/assets/flashpoint/beyond-platforms.json").readText(), true)
    @After fun reset() = ArchiveProfile.configure(null, false)
    @Test fun scopeExcludesEveryOriginalPlatformAndSecondaryTags() {
        assertEquals(150, ArchiveProfile.platforms.size)
        for (p in ArchiveProfile.original) {
            assertFalse(ArchiveProfile.accepts(Game("test", primaryPlatform = p)))
            assertFalse(ArchiveProfile.accepts(Game("test", primaryPlatform = "Unity", platforms = "Unity; $p")))
        }
    }
    @Test fun everyAdditionalPlatformRoutesOnlyToWindows() {
        for (p in ArchiveProfile.platforms) {
            val g = Game("test", primaryPlatform = p, legacyApplicationPath = "FPSoftware\\Player\\player.exe", legacyLaunchCommand = "https://example.invalid/game.swf")
            assertEquals(p, Runner.WINDOWS, Launch.plan(g).runner)
        }
    }
    @Test fun everyPublishedDefaultHasAWindowsLaunchPath() {
        val rows = Json.parseToJsonElement(File("src/main/assets/flashpoint/beyond-platforms.json").readText()).jsonObject.getValue("platforms").jsonArray
        for (row in rows) {
            val o = row.jsonObject
            val platform = o.getValue("name").jsonPrimitive.content
            if (platform in ArchiveProfile.original) continue
            for (app in o.getValue("applications").jsonArray) {
                val g = Game("test", primaryPlatform = platform, legacyApplicationPath = app.jsonPrimitive.content)
                assertEquals("$platform: $app", Runner.WINDOWS, Launch.plan(g).runner)
            }
        }
    }
    @Test fun silverlightAndBatchPlayersAreWindowsWithoutNativeFallback() {
        val g = Game("test", primaryPlatform = "Silverlight", legacyApplicationPath = "FPSoftware\\startNetscape.bat", legacyLaunchCommand = "https://example.invalid/a.xap")
        assertEquals(Runner.WINDOWS, Launch.plan(g).runner)
        assertEquals("FPSoftware\\startNetscape.bat", ArchiveProfile.windowsProgram(g))
        assertEquals(Runner.OTHER, Launch.plan(g.copy(legacyApplicationPath = ":browser-mode:")).runner)
    }
    @Test fun missingMetadataUsesOnlyPublishedDefault() {
        assertEquals("FPSoftware\\fpnavigator-portable\\FPNavigator.exe", ArchiveProfile.windowsProgram(Game("test", primaryPlatform = "Silverlight")))
        assertNull(ArchiveProfile.windowsProgram(Game("test", primaryPlatform = "VRML")))
        assertNull(ArchiveProfile.windowsProgram(Game("test", primaryPlatform = "Flash")))
    }
    @Test fun mappedDependencyGraphIsClosed() {
        val rows = Json.parseToJsonElement(File("src/main/assets/flashpoint/beyond-platforms.json").readText()).jsonObject.getValue("platforms").jsonArray
        val packs = Json.parseToJsonElement(File("src/main/assets/flashpoint/supportpacks.json").readText()).jsonObject.getValue("packs").jsonObject
        for ((id, p) in packs) for (d in p.jsonObject.getValue("depends").jsonArray) assertTrue("$id -> $d", d.jsonPrimitive.content in packs)
        for (row in rows) for (id in row.jsonObject.getValue("supportPacks").jsonArray) assertTrue(id.jsonPrimitive.content in packs)
    }
    @Test fun normalArmflashScopeAndRuffleArePreserved() {
        ArchiveProfile.configure(null, false)
        assertEquals(ArchiveProfile.original, com.armsx.flashpoint.core.OFFERED_PLATFORMS)
        assertEquals(Runner.FLASH, Launch.plan(Game("test", primaryPlatform = "Flash", legacyLaunchCommand = "https://example.invalid/a.swf")).runner)
    }
}
