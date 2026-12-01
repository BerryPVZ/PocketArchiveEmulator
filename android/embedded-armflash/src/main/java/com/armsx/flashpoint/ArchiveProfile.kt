package com.armsx.flashpoint

import android.app.Application
import android.content.Context
import com.armsx.flashpoint.core.Game
import com.armsx.flashpoint.win.SupportPacks
import kotlinx.serialization.json.*

/** Process-local archive scope. The regular ARMFlash process retains its original players. */
object ArchiveProfile {
    val original = listOf("Flash", "HTML5", "Java", "Shockwave", "PopCap Plugin")
    var extra: Boolean = false
        private set
    private var defaults: Map<String, List<String>> = emptyMap()
    private var packs: Map<String, List<String>> = emptyMap()
    fun supportPacks(platform: String) = packs.entries.firstOrNull { it.key.equals(platform, ignoreCase = true) }?.value.orEmpty()
    val platforms: List<String> get() = defaults.keys.filter { it !in original }
    fun initialize(ctx: Context) {
        val enabled = Application.getProcessName().endsWith(":armflash_extra")
        configure(if (enabled) ctx.assets.open("flashpoint/beyond-platforms.json").bufferedReader().use { it.readText() } else null, enabled)
    }
    internal fun configure(text: String?, enabled: Boolean) {
        extra = enabled
        defaults = emptyMap()
        packs = emptyMap()
        if (!enabled) return
        val rows = Json.parseToJsonElement(requireNotNull(text)).jsonObject.getValue("platforms").jsonArray
        packs = rows.associate { row ->
            val o = row.jsonObject
            o.getValue("name").jsonPrimitive.content to o.getValue("supportPacks").jsonArray.map { it.jsonPrimitive.content }
        }
        defaults = rows.associate { row ->
            val o = row.jsonObject
            o.getValue("name").jsonPrimitive.content to o.getValue("applications").jsonArray.map { it.jsonPrimitive.content }
        }
    }
    fun accepts(game: Game): Boolean = !extra ||
        (platforms.any { it.equals(game.primaryPlatform, ignoreCase = true) } && game.platforms.split(';').none { tag -> original.any { it.equals(tag.trim(), ignoreCase = true) } })
    fun settings(ctx: Context) {
        val p = ctx.getSharedPreferences("beyond", Context.MODE_PRIVATE)
        val choices = booleanArrayOf(p.getBoolean("hud", false), p.getBoolean("interpreter", false))
        android.app.AlertDialog.Builder(ctx).setTitle("Windows runtime")
            .setMultiChoiceItems(arrayOf("Show performance HUD", "CPU interpreter (slower; compatibility experiment)"), choices) { _, i, on -> choices[i] = on }
            .setPositiveButton("Save") { _, _ -> p.edit().putBoolean("hud", choices[0]).putBoolean("interpreter", choices[1]).apply() }
            .setNeutralButton("Runtime audit") { _, _ ->
                val text = ctx.assets.open("flashpoint/beyond-runtime-audit.txt").bufferedReader().use { it.readText() }
                val view = android.widget.TextView(ctx).apply { setPadding(24,16,24,16); this.text = text; setTextIsSelectable(true) }
                android.app.AlertDialog.Builder(ctx).setTitle("Platform runtime audit")
                    .setView(android.widget.ScrollView(ctx).apply { addView(view) }).setPositiveButton("Close", null).show()
            }.setNegativeButton("Cancel", null).show()
    }
    /** Prefer curated launch metadata; never replace a different explicit player with a guess. */
    fun windowsProgram(game: Game): String? {
        if (!extra) return game.applicationPath.takeIf(SupportPacks::isWindowsProgram)
        if (!accepts(game)) return null
        return if (game.applicationPath.isBlank()) defaults.entries.firstOrNull { it.key.equals(game.primaryPlatform, ignoreCase = true) }?.value?.firstOrNull(SupportPacks::isWindowsProgram)
        else game.applicationPath.takeIf(SupportPacks::isWindowsProgram)
    }
}

/** Same ARMFlash UI and embedded Windows engine, separate archive scope and image cache. */
class BeyondActivity : MainActivity()
