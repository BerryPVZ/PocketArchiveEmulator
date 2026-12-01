package com.armsx.flashpoint.game

import com.armsx.flashpoint.core.Game

/** How a game runs on Android. Desktop launch info is mapped onto a native runner. */
enum class Runner(val label: String, val ready: Boolean) {
    /** A .swf, played by Ruffle. */
    FLASH("Flash (Ruffle)", true),
    /** A web page: HTML5, or a page embedding Flash (Ruffle replaces the plugin in-page). */
    WEB("Browser", true),
    SHOCKWAVE("Shockwave", false),
    JAVA("Java", false),
    UNITY("Unity Web Player", false),
    SILVERLIGHT("Silverlight", false),
    OTHER("Unsupported", false),
    /** The game's own Windows player from its Flashpoint support pack, under Wine. */
    WINDOWS("Windows player", true),
}

data class LaunchPlan(val runner: Runner, val url: String)

object Launch {
    /**
     * The site a game URL belongs to, for the live-web fallback: its last two labels
     * ("img.lum.dolimg.com" -> "dolimg.com"), three for country domains like "bbc.co.uk".
     */
    fun siteOf(url: String): String? {
        val host = runCatching { java.net.URI(url).host }.getOrNull()?.lowercase()?.trimEnd('.') ?: return null
        val labels = host.split('.')
        if (labels.size <= 2) return host
        val sld = labels[labels.size - 2]
        val n = if (sld.length <= 3 && labels.last().length == 2) 3 else 2
        return labels.takeLast(n).joinToString(".")
    }

    private val urlRe = Regex("""https?://[^\s"']+""", RegexOption.IGNORE_CASE)

    fun plan(game: Game): LaunchPlan {
        val app = game.applicationPath.replace('\\', '/').lowercase()
        val cmd = game.launchCommand
        // The desktop passes the whole command as one argument, so a URL may contain spaces
        // ("games/Hidden Room Escape.swf"); a quoted one ends at its closing quote.
        val t = cmd.trim()
        val raw = when {
            t.startsWith("\"") -> t.drop(1).substringBefore('"')
            t.startsWith("http://", ignoreCase = true) || t.startsWith("https://", ignoreCase = true) -> t
            else -> urlRe.find(cmd)?.value ?: t
        }
        val url = raw.trim().replace(" ", "%20")
        val path = url.substringBefore('?').lowercase()
        val platform = game.primaryPlatform.lowercase()

        if (com.armsx.flashpoint.ArchiveProfile.extra) {
            return LaunchPlan(if (com.armsx.flashpoint.ArchiveProfile.windowsProgram(game) != null) Runner.WINDOWS else Runner.OTHER, url)
        }
        val runner = when {
            path.endsWith(".swf") -> Runner.FLASH
            platform == "flash" && ("flashplayer" in app || "ruffle" in app) -> Runner.FLASH
            platform == "shockwave" || path.endsWith(".dcr") || path.endsWith(".dir") -> Runner.SHOCKWAVE
            platform == "java" -> Runner.JAVA
            platform == "unity" || path.endsWith(".unity3d") -> Runner.UNITY
            platform == "silverlight" || path.endsWith(".xap") -> Runner.SILVERLIGHT
            app == ":browser-mode:" || platform == "html5" -> Runner.WEB
            // Browser-hosted plugin content (Basilisk / FPNavigator): a page, Flash inside it
            // is picked up by Ruffle.
            ("basilisk" in app || "fpnavigator" in app || "firefox" in app) && platform == "flash" -> Runner.WEB
            else -> Runner.OTHER
        }
        // Everything ARMFlash has no native player for runs the desktop's own Windows player, except
        // Silverlight: its .NET runtime reads its own data wrong now and then under Box64 (a timing
        // race), so its games stay unsupported rather than half-working.
        val windows = !runner.ready && runner != Runner.SILVERLIGHT &&
            com.armsx.flashpoint.win.SupportPacks.isWindowsProgram(game.applicationPath)
        return LaunchPlan(if (windows) Runner.WINDOWS else runner, url)
    }
}
