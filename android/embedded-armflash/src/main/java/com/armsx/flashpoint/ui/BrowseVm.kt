package com.armsx.flashpoint.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.armsx.flashpoint.FpApp
import com.armsx.flashpoint.core.Extreme
import com.armsx.flashpoint.core.FpCore
import com.armsx.flashpoint.core.Game
import com.armsx.flashpoint.core.OFFERED_PLATFORMS
import com.armsx.flashpoint.core.offeredPlatforms
import com.armsx.flashpoint.core.SearchIndex
import com.armsx.flashpoint.core.SearchOpts
import com.armsx.flashpoint.game.Launch
import com.armsx.flashpoint.game.LaunchPlan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Sidebar entries. Real Flashpoint playlists come later; these are the built-in ones. */
enum class Shelf(val label: String) { ALL("All"), INSTALLED("Installed"), FAVORITES("Favorites"), HISTORY("Play History"), MY_GAMES("My Games") }

data class Download(val done: Long, val total: Long)

/** [winApp]/[winArgs]: the Windows program and arguments when the game runs under Wine. */
data class Ready(val game: Game, val plan: LaunchPlan, val zips: List<String>, val winApp: String? = null, val winArgs: String = "")

/** Flashpoint's usual Flash Player (most Flash games name it as their program). */
/** The most a Home row shows when opened in full. */
const val HOME_ALL = 500

/** Game data this big or bigger is asked about before downloading. */
const val BIG_DOWNLOAD = 300L shl 20

/** "8.8 GB", "640 MB", "12 KB". */
fun sizeText(bytes: Long): String = when {
    bytes >= 1L shl 30 -> "%.1f GB".format(bytes / 1073741824.0)
    bytes >= 1L shl 20 -> "%d MB".format(bytes shr 20)
    else -> "%d KB".format(maxOf(1, bytes shr 10))
}

const val DEFAULT_FLASH_PLAYER = "FPSoftware\\Flash\\flashplayer_32_sa.exe"

class BrowseVm(app: Application) : AndroidViewModel(app) {
    val library = (app as FpApp).library
    val prefs2 = AppPrefs(app)
    /** Config's scroll position, kept while the library is open, so Config opens where it was left. */
    val configScroll = androidx.compose.foundation.ScrollState(0)

    /** Which browse tab: "arcade" (Games) or "theatre" (Animations, Flash ones). */
    var lib by mutableStateOf("arcade")
        private set
    var playlists by mutableStateOf<List<com.armsx.flashpoint.data.Playlist>>(emptyList())
        private set
    var playlist by mutableStateOf<com.armsx.flashpoint.data.Playlist?>(null)
        private set
    var randomPicks by mutableStateOf<List<Game>>(emptyList())
        private set
    var gotd by mutableStateOf<Gotd?>(null)
        private set
    private val prefs = app.getSharedPreferences("browse", Context.MODE_PRIVATE)

    private val statusState = mutableStateOf("")
    /** The launcher's status line; problems also go to the log, to find them afterwards. */
    var status: String
        get() = statusState.value
        set(v) { if (v.isNotEmpty()) android.util.Log.i("ARMFlash", "status: $v"); statusState.value = v }
    var dbReady by mutableStateOf(false)
    /**
     * The database is opening: start-up shows a loading screen then, not the first-run one.
     * Declared before init, which already opens it.
     */
    var opening by mutableStateOf(false)
        private set
    var dbGames by mutableStateOf(0)
    var importing by mutableStateOf<Long?>(null)
    var sync by mutableStateOf<com.armsx.flashpoint.core.SyncStatus?>(null)
        private set
    /** Where the next sync picks up: the newest change the last one brought (server time). */
    val lastSync: String get() = prefs.getString("lastSync", "")!!
    /** The day game info was last checked for updates (shown in Config and on Home). */
    var lastChecked by mutableStateOf(prefs.getString("lastChecked", null) ?: lastSync.take(10))
        private set
    /** Time left in a database download, as shown under its progress bar ("" while unknown). */
    var syncEta by mutableStateOf("")
        private set

    var query by mutableStateOf("")
        private set
    var shelf by mutableStateOf(Shelf.ALL)
        private set
    var platform by mutableStateOf<String?>(null)
        private set
    var order by mutableStateOf(prefs.getString("order", "TITLE")!!)
        private set
    var descending by mutableStateOf(prefs.getBoolean("desc", false))
        private set

    /** The platform filter's choices: the platforms with entries in the current tab. */
    var platforms by mutableStateOf<List<String>>(emptyList())
        private set
    /** Home's "Filter by platform" (it opens the Games tab): the platforms with games. */
    var gamePlatforms by mutableStateOf<List<String>>(emptyList())
        private set
    /** Per tab ("arcade", "theatre"), under the current Extreme setting. */
    private var platformsFor = mapOf<String, List<String>>()
    var index by mutableStateOf<SearchIndex?>(null)
    private val pages = mutableStateMapOf<Int, List<Game>>()
    private val loading = HashSet<Int>()
    private var generation = 0
    private var searchJob: Job? = null

    /** A game a frontend or shortcut asked to play (its Flashpoint ID). */
    var pendingGame by mutableStateOf<String?>(null)
    var selected by mutableStateOf<Game?>(null)
        private set
    var details by mutableStateOf<Game?>(null)
        private set
    val downloads = mutableStateMapOf<String, Download>()
    var favorites by mutableStateOf(prefs.getStringSet("favorites", emptySet())!!.toSet())
        private set

    init {
        if (library.hasDatabase()) openDatabase()
        resumeSync()
    }

    fun openDatabase(): kotlinx.coroutines.Job {
        opening = true
        return viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { FpCore.open(library.database.path) }
                loadPlatforms()
                loadFeatured()
                dbReady = true
                refresh(immediate = true)
                rerollPicks()
                loadHomeRows()
                loadGotd()
                loadPlaylists()
                // Home's count: the games ARMFlash offers, not every entry in the database. Last,
                // so the screen does not wait for it.
                dbGames = withContext(Dispatchers.IO) {
                    runCatching { FpCore.total(SearchOpts(library = "arcade", platforms = OFFERED_PLATFORMS)) }.getOrDefault(0)
                }
            } catch (e: Exception) {
                status = "Could not open the database: ${e.message}"
            } finally {
                opening = false
            }
        }
    }

    fun importDatabase(uri: Uri) = viewModelScope.launch {
        importing = 0
        try {
            withContext(Dispatchers.IO) { library.importDatabase(uri) { importing = it } }
            importing = null
            openDatabase()
        } catch (e: Exception) {
            importing = null
            status = "Import failed: ${e.message}"
        }
    }

    /**
     * Download (or update) the game database from Flashpoint's metadata server, the same way
     * the desktop launcher syncs. A first run builds the whole database on the phone.
     */
    fun syncDatabase(fresh: Boolean = false) = viewModelScope.launch {
        if (sync?.running == true) return@launch
        var update = false
        try {
            withContext(Dispatchers.IO) {
                update = !fresh && library.hasDatabase()
                if (!update) {
                    library.database.parentFile!!.mkdirs()
                    listOf("", "-wal", "-shm").forEach { java.io.File(library.database.path + it).delete() }
                    prefs.edit().remove("lastSync").apply()
                }
                prefs.edit().putBoolean("syncIsUpdate", update).apply()
                FpCore.open(library.database.path)
                // Where the server picks up: the last sync's newest change, or, when none was kept
                // (an imported database, a sync the launcher was left during), the newest change
                // already in the database, so an update never fetches all 220,000 games again.
                val after = lastSync.ifBlank { if (update) newestInDatabase().orEmpty() else "" }
                FpCore.startSync(library.metadataBase, after)
            }
        } catch (e: Exception) {
            status = "${if (update) "Game info update" else "Database download"} failed: ${e.message}"
            return@launch
        }
        watchSync(update)
    }

    /** The newest game change the database holds (its games' dateModified, as the server writes them). */
    private fun newestInDatabase(): String? = runCatching {
        android.database.sqlite.SQLiteDatabase.openDatabase(library.database.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("SELECT max(dateModified) FROM game", null).use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }
    }.getOrNull()?.takeIf { it.isNotBlank() }

    /**
     * A sync this launcher did not see through: still running (it carries on in the background
     * when the launcher is left), or finished meanwhile. Follow it, or keep its result.
     */
    private fun resumeSync() = viewModelScope.launch {
        val st = withContext(Dispatchers.IO) { runCatching { FpCore.sync() }.getOrNull() } ?: return@launch
        val update = prefs.getBoolean("syncIsUpdate", true)
        if (st.running) watchSync(update)
        else if (st.phase == "Done" && st.failure == null && st.lastUpdate != null && st.lastUpdate != lastSync) { sync = st; finishSync(st, update) }
    }

    /** Follow the running sync to its end, with the time left, then keep its result. */
    private suspend fun watchSync(update: Boolean) {
        try {
            // The game list is nearly all of the work, so time left comes from its rate,
            // measured from when that phase began (earlier phases would skew it).
            var gamesStart = 0L
            var gamesDone0 = 0L
            syncEta = ""
            while (true) {
                val st = withContext(Dispatchers.IO) { FpCore.sync() }
                sync = st
                if (!st.running) break
                val now = android.os.SystemClock.elapsedRealtime()
                syncEta = when (st.phase) {
                    "Starting", "Counting updates", "Tags", "Platforms" -> "Working out the time left"
                    "Games" -> {
                        if (gamesStart == 0L) { gamesStart = now; gamesDone0 = st.done }
                        val did = st.done - gamesDone0
                        val secs = (now - gamesStart) / 1000.0
                        if (did <= 0 || secs < 3 || st.total <= 0) "Working out the time left"
                        else timeLeft(((st.total - st.done) * secs / did).toLong() + 20)
                    }
                    else -> "Almost done"
                }
                delay(500)
            }
            sync?.let { finishSync(it, update) }
        } catch (e: Exception) {
            status = "${if (update) "Game info update" else "Database download"} failed: ${e.message}"
        } finally {
            sync = sync?.copy(running = false)
        }
    }

    /** Keep a finished sync's result: where the next one starts, the day checked, and say how it went. */
    private fun finishSync(st: com.armsx.flashpoint.core.SyncStatus, update: Boolean) {
        if (st.failure != null) {
            status = if (st.failure == "cancelled") "Update cancelled." else "${if (update) "Game info update" else "Database download"} failed: ${st.failure}"
            return
        }
        st.lastUpdate?.let { prefs.edit().putString("lastSync", it).apply() }
        val today = java.time.LocalDate.now().toString()
        prefs.edit().putString("lastChecked", today).apply()
        lastChecked = today
        openDatabase()
        if (update) status = when (val n = st.done) {
            0L -> "Game info is up to date."
            1L -> "Game info updated: 1 game."
            else -> "Game info updated: $n games."
        }
    }

    private fun timeLeft(secs: Long): String = when {
        secs < 60 -> "Less than a minute left"
        secs < 90 -> "About 1 minute left"
        secs < 3600 -> "About ${(secs + 30) / 60} minutes left"
        else -> "About ${secs / 3600} h ${(secs % 3600) / 60} min left"
    }

    /** Where the Flashpoint folder (database, games, Legacy files) can go, for first-run setup. */
    var locations by mutableStateOf<List<com.armsx.flashpoint.data.Library.Location>>(emptyList())
        private set
    var location by mutableStateOf(library.root)
        private set

    fun loadLocations() = viewModelScope.launch {
        locations = withContext(Dispatchers.IO) { library.locations() }
    }


    fun pickLocation(dir: java.io.File) {
        if (library.hasDatabase()) return
        library.useLocation(dir)
        location = library.root
        // The new folder gets Flashpoint's credits, logos and themes too.
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            com.armsx.flashpoint.data.Defaults.install(ctx, library.root)
            FpThemes.loadDesktop(library.root)
            withContext(Dispatchers.Main) { Fp.load(ctx); LogoSets.load(ctx) }
        }
    }

    fun cancelSync() = viewModelScope.launch(Dispatchers.IO) { runCatching { FpCore.cancelSync() } }

    fun updateQuery(q: String) { query = q; refresh() }
    fun pickShelf(s: Shelf) { shelf = s; playlist = null; refresh(immediate = true) }
    fun pickPlatform(p: String?) { platform = p; refresh(immediate = true) }
    fun pickOrder(o: String) { order = o; prefs.edit().putString("order", o).apply(); refresh(immediate = true) }
    fun toggleDirection() { descending = !descending; prefs.edit().putBoolean("desc", descending).apply(); refresh(immediate = true) }

    fun loadPlaylists() = viewModelScope.launch { reloadPlaylists() }

    /** Read the playlists again; the open one follows, so a game just added shows in it at once. */
    private suspend fun reloadPlaylists() {
        playlists = withContext(Dispatchers.IO) {
            library.playlists.seed(getApplication())
            library.playlists.all()
        }
        val open = playlist ?: return
        val fresh = playlists.firstOrNull { it.id == open.id }
        if (fresh == null) pickPlaylist(null)
        else if (fresh.gameIds != open.gameIds || fresh.title != open.title) { playlist = fresh; refresh(immediate = true) }
    }

    /** Save [p] to [uri] as a playlist file. */
    fun exportPlaylist(p: com.armsx.flashpoint.data.Playlist, uri: android.net.Uri) = viewModelScope.launch {
        val ok = withContext(Dispatchers.IO) { library.playlists.export(getApplication(), p, uri) }
        status = if (ok) "Exported ${p.title}" else "Could not export ${p.title}"
    }

    fun importPlaylists(uris: List<android.net.Uri>) = viewModelScope.launch {
        val n = withContext(Dispatchers.IO) { library.playlists.import(getApplication(), uris) }
        status = "Imported $n playlist${if (n == 1) "" else "s"}"
        loadPlaylists()
    }

    /** A new playlist of the player's own in this library, with [first] in it when given. */
    fun createPlaylist(title: String, first: Game? = null) = viewModelScope.launch {
        val name = title.trim().ifBlank { "New Playlist" }
        val made = withContext(Dispatchers.IO) {
            library.playlists.create(name, lib).let { pl -> if (first != null) library.playlists.add(pl, first.id) else pl }
        }
        reloadPlaylists()
        status = if (first != null) "Added ${first.title} to $name" else "Created $name"
        if (first == null) pickPlaylist(made)
    }

    /** Put [game] in [p], or take it out when it is already there. */
    fun togglePlaylist(p: com.armsx.flashpoint.data.Playlist, game: Game) = viewModelScope.launch {
        val inIt = game.id in p.gameIds
        withContext(Dispatchers.IO) { if (inIt) library.playlists.remove(p, game.id) else library.playlists.add(p, game.id) }
        reloadPlaylists()
        status = if (inIt) "Removed from ${p.title}" else "Added to ${p.title}"
    }

    fun deletePlaylist(p: com.armsx.flashpoint.data.Playlist) = viewModelScope.launch {
        withContext(Dispatchers.IO) { library.playlists.delete(p) }
        if (playlist?.id == p.id) pickPlaylist(null)
        reloadPlaylists()
        status = "Deleted ${p.title}"
    }

    fun pickPlaylist(p: com.armsx.flashpoint.data.Playlist?) {
        // The newest copy: the one passed in may be from before a game was added.
        playlist = p?.let { want -> playlists.firstOrNull { it.id == want.id } ?: want }
        if (p != null) shelf = Shelf.ALL
        clearSelection()
        refresh(immediate = true)
    }

    fun refreshAll() {
        refresh(immediate = true)
        rerollPicks()
        loadPlatforms()
        loadFeatured()
        // Home's rows and Game of the Day follow Show Extreme Games too, and an Extreme game left
        // open closes when they are hidden again.
        recentTick++
        loadGotd()
        (details ?: selected)?.let { if (hidden(it)) clearSelection() }
    }

    fun showLibrary(l: String) {
        if (lib == l) return
        lib = l
        // My Games are games: the Animations tab has no such shelf.
        if (l == "theatre" && shelf == Shelf.MY_GAMES) shelf = Shelf.ALL
        clearSelection()
        applyPlatforms()
        refresh(immediate = true)
    }

    /**
     * Each tab's platforms, counted with the search the grid runs (its tab and the Extreme
     * filter): a platform shows up only where it has entries. Flashpoint's platform list has
     * many that are only animations (Flick, Sizzler) or only games (MapGuide, ChemDraw), which
     * otherwise led to an empty grid in the other tab.
     */
    private fun loadPlatforms() = viewModelScope.launch {
        val bl = tagBlacklist()
        platformsFor = withContext(Dispatchers.IO) {
            listOf("arcade", "theatre").associateWith { l ->
                // Counted while the rest of startup also searches: retry a few times before giving
                // up, and then list the offered platforms as they are.
                var found: List<String>? = null
                for (attempt in 1..3) {
                    found = runCatching { FpCore.platformsWithGames(SearchOpts(library = l, tagBlacklist = bl, platforms = offeredPlatforms(l))) }
                        .onFailure { android.util.Log.w("BrowseVm", "platforms for $l (try $attempt): ${it.message}") }
                        .getOrNull()
                    if (found != null) break
                    kotlinx.coroutines.delay(2000L * attempt)
                }
                (found ?: offeredPlatforms(l))
                    .filter { it.isNotBlank() }.sorted()
            }
        }
        applyPlatforms()
    }

    private fun applyPlatforms() {
        platforms = platformsFor[lib].orEmpty()
        gamePlatforms = platformsFor["arcade"].orEmpty()
        // A platform picked in the other tab that has nothing here: show the whole tab.
        if (platform != null && platforms.isNotEmpty() && platform !in platforms) {
            platform = null
            refresh(immediate = true)
        }
    }

    /** The Extreme tags, hidden while Show Extreme Games is off (the default). */
    private fun tagBlacklist(): List<String>? = if (prefs2.extremeGames.value) null else Extreme.tags

    private fun hidden(g: Game) = !prefs2.extremeGames.value && Extreme.isExtreme(g)

    fun rerollPicks() = viewModelScope.launch {
        val libs = prefs2.randomLibraries.value.ifEmpty { setOf("arcade") }
        randomPicks = withContext(Dispatchers.IO) {
            runCatching {
                libs.flatMap { FpCore.random(SearchOpts(library = it, tagBlacklist = tagBlacklist(), platforms = offeredPlatforms(it)), 6 / libs.size + 1) }.shuffled().take(6)
            }.getOrDefault(emptyList())
        }
    }

    /** Home's Recently Played and Installed rows: the newest few of each. */
    var recent by mutableStateOf<List<Game>>(emptyList())
        private set
    var installedGames by mutableStateOf<List<Game>>(emptyList())
        private set

    fun loadHomeRows() = viewModelScope.launch {
        val bl = tagBlacklist()
        recent = withContext(Dispatchers.IO) {
            runCatching { FpCore.page("", SearchOpts(played = true, order = "LASTPLAYED", descending = true, tagBlacklist = bl, platforms = OFFERED_PLATFORMS), 12) }.getOrDefault(emptyList())
        }
        installedGames = withContext(Dispatchers.IO) {
            runCatching { FpCore.page("", SearchOpts(installed = true, order = "LASTPLAYED", descending = true, tagBlacklist = bl, platforms = OFFERED_PLATFORMS), 12) }.getOrDefault(emptyList())
        }
    }

    /** Home's rows in full ("View All" opens them on Home itself). */
    var recentAll by mutableStateOf<List<Game>>(emptyList())
        private set
    var installedAll by mutableStateOf<List<Game>>(emptyList())
        private set

    fun loadHomeAll() = viewModelScope.launch {
        val bl = tagBlacklist()
        recentAll = withContext(Dispatchers.IO) {
            runCatching { FpCore.page("", SearchOpts(played = true, order = "LASTPLAYED", descending = true, tagBlacklist = bl, platforms = OFFERED_PLATFORMS), HOME_ALL) }.getOrDefault(emptyList())
        }
        installedAll = withContext(Dispatchers.IO) {
            runCatching { FpCore.page("", SearchOpts(installed = true, order = "LASTPLAYED", descending = true, tagBlacklist = bl, platforms = OFFERED_PLATFORMS), HOME_ALL) }.getOrDefault(emptyList())
        }
    }

    fun loadGotd() = viewModelScope.launch {
        // The newest Game of the Day that is a game on an offered platform (Flashpoint sometimes
        // picks an animation).
        gotd = withContext(Dispatchers.IO) {
            Gotd.today()?.let { (_, past) ->
                past.asReversed().take(30).firstNotNullOfOrNull { entry ->
                    runCatching { FpCore.game(entry.id) }.getOrNull()?.takeIf { it.library == "arcade" && it.primaryPlatform in OFFERED_PLATFORMS && !hidden(it) }?.let { entry.copy(game = it) }
                }
            }
        }
    }

    private fun opts(): SearchOpts {
        val pl = playlist
        if (pl != null) {
            return SearchOpts(ids = pl.gameIds.ifEmpty { listOf("-") }, order = "CUSTOM", tagBlacklist = tagBlacklist(), platforms = platform?.let { listOf(it) } ?: OFFERED_PLATFORMS)
        }
        return baseOpts()
    }

    private fun baseOpts() = SearchOpts(
        // Every shelf stays inside its tab: Installed on Animations lists installed animations only.
        library = lib,
        tagBlacklist = tagBlacklist(),
        installed = if (shelf == Shelf.INSTALLED) true else null,
        order = if (shelf == Shelf.HISTORY) "LASTPLAYED" else order,
        descending = if (shelf == Shelf.HISTORY) true else descending,
        played = shelf == Shelf.HISTORY,
        platforms = platform?.let { listOf(it) } ?: offeredPlatforms(lib),
        // An empty id list would mean "no filter"; an impossible id means "nothing".
        ids = if (shelf == Shelf.FAVORITES) favorites.toList().ifEmpty { listOf("-") } else null,
    )

    private fun refresh(immediate: Boolean = false) {
        if (!dbReady) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (!immediate) delay(220)
            val gen = ++generation
            if (shelf == Shelf.MY_GAMES && playlist == null) {
                val mine = withContext(Dispatchers.IO) { myGames() }
                if (gen != generation) return@launch
                pages.clear()
                loading.clear()
                mine.chunked(PAGE).forEachIndexed { i, page -> pages[i] = page }
                index = SearchIndex(mine.size.toLong(), PAGE, emptyList())
                return@launch
            }
            val q = query
            val o = opts()
            // A newer keystroke cancels this search: that is not a failure, so it must not be caught.
            val idx = try {
                withContext(Dispatchers.IO) { FpCore.index(q, o, PAGE) }
            } catch (c: kotlinx.coroutines.CancellationException) {
                throw c
            } catch (e: Exception) {
                status = "Search failed: ${e.message}"; return@launch
            }
            if (gen != generation) return@launch
            pages.clear()
            loading.clear()
            index = idx
            loadPage(0)
        }
    }

    /** The game at grid position [i], loading its page if needed. */
    fun gameAt(i: Int): Game? {
        val p = i / PAGE
        val page = pages[p]
        if (page == null) loadPage(p)
        return page?.getOrNull(i % PAGE)
    }

    private fun loadPage(p: Int) {
        val idx = index ?: return
        if (p in loading) return
        if (p > 0 && p - 1 >= idx.marks.size) return
        loading += p
        val gen = generation
        val o = opts().copy(after = if (p == 0) null else idx.marks[p - 1])
        val q = query
        viewModelScope.launch {
            val games = runCatching { withContext(Dispatchers.IO) { FpCore.page(q, o, PAGE) } }.getOrNull()
            if (gen != generation) return@launch
            if (games != null) pages[p] = games else loading -= p
        }
    }

    fun select(g: Game) {
        selected = g
        details = null
        if (com.armsx.flashpoint.data.LocalGames.isLocal(g.id)) {
            details = library.local.game(g.id) ?: g
            return
        }
        viewModelScope.launch {
            val d = withContext(Dispatchers.IO) { runCatching { FpCore.game(g.id) }.getOrNull() }
            if (selected?.id == g.id) details = d
        }
    }

    fun clearSelection() { selected = null; details = null }

    fun toggleFavorite(id: String) {
        favorites = if (id in favorites) favorites - id else favorites + id
        prefs.edit().putStringSet("favorites", favorites).apply()
        if (shelf == Shelf.FAVORITES) refresh(immediate = true)
    }

    fun isInstalled(g: Game) = library.isInstalled(g)

    /**
     * Write a .armflash file for each game in [which] ("installed", "favorites" or "played") into
     * the folder [tree], for frontends to list and launch.
     */
    fun exportForFrontends(tree: android.net.Uri, which: String) = viewModelScope.launch {
        status = "Exporting…"
        val ctx = getApplication<Application>()
        val n = withContext(Dispatchers.IO) {
            runCatching {
                val games = when (which) {
                    "favorites" -> favorites.mapNotNull { runCatching { FpCore.game(it) }.getOrNull() }
                    "played" -> FpCore.page("", SearchOpts(played = true, order = "LASTPLAYED", descending = true, tagBlacklist = tagBlacklist(), platforms = OFFERED_PLATFORMS), 5000)
                    else -> FpCore.page("", SearchOpts(installed = true, tagBlacklist = tagBlacklist(), platforms = OFFERED_PLATFORMS), 20000)
                }.filterNot(::hidden)
                val dir = androidx.documentfile.provider.DocumentFile.fromTreeUri(ctx, tree) ?: return@runCatching 0
                val existing = dir.listFiles().mapNotNull { it.name }.toSet()
                var written = 0
                games.forEach { g ->
                    val name = com.armsx.flashpoint.Frontend.fileName(g.title, g.primaryPlatform)
                    if (name in existing) return@forEach
                    val f = dir.createFile("application/octet-stream", name) ?: return@forEach
                    ctx.contentResolver.openOutputStream(f.uri)?.use {
                        it.write(com.armsx.flashpoint.Frontend.fileText(g.id, g.title, g.primaryPlatform).toByteArray())
                    }
                    written++
                }
                written
            }.getOrDefault(-1)
        }
        status = if (n < 0) "Export failed." else "Exported $n game${if (n == 1) "" else "s"} for frontends."
    }

    /** Remove an installed game or animation's data pack; it can be downloaded again any time. */
    fun uninstall(game: Game) = viewModelScope.launch {
        val ok = withContext(Dispatchers.IO) { library.uninstall(game) }
        status = if (ok) "Uninstalled ${game.title}" else "Could not remove ${game.title}"
        if (selected?.id == game.id) select(game)
        recentTick++
        if (shelf == Shelf.INSTALLED) refresh(immediate = true)
    }

    /** Download the active data pack if needed, then hand back everything the game needs. */
    /** A Flash game desktop Flashpoint runs in a page in its browser (Flashpoint Navigator, Basilisk). */
    fun isFlashPage(game: Game, plan: com.armsx.flashpoint.game.LaunchPlan) =
        plan.runner == com.armsx.flashpoint.game.Runner.WEB && game.primaryPlatform.equals("Flash", ignoreCase = true) &&
            com.armsx.flashpoint.win.SupportPacks.isWindowsProgram(game.applicationPath)

    /** The Games tab's popular titles ([FEATURED_GAMES]), as the database has them. */
    var featured by mutableStateOf<List<Game>>(emptyList())
        private set

    /** Popular titles lead the list: Games tab, All Games, no search, filter or custom sort. */
    val showFeatured: Boolean
        get() = lib == "arcade" && shelf == Shelf.ALL && playlist == null && platform == null &&
            query.isBlank() && order == "TITLE" && !descending && featured.isNotEmpty()

    private fun loadFeatured() = viewModelScope.launch {
        val bl = tagBlacklist()
        featured = withContext(Dispatchers.IO) {
            runCatching {
                // Fetched by id, then ordered and filtered here: the database's CUSTOM order joins a
                // table that only a full index pass fills, which one page never runs (so at startup
                // the list came back empty).
                val byId = FpCore.page("", SearchOpts(ids = FEATURED_GAMES, platforms = OFFERED_PLATFORMS), FEATURED_GAMES.size).associateBy { it.id }
                FEATURED_GAMES.mapNotNull { byId[it] }
                    .filter { g -> bl == null || !Extreme.isExtreme(g) }
            }.getOrDefault(emptyList())
        }
    }

    /** A game whose data is big enough to ask about before it downloads (see [prepare]). */
    data class BigDownload(val title: String, val bytes: Long, val free: Long, val go: () -> Unit)
    var bigDownload by mutableStateOf<BigDownload?>(null)
    private val bigOk = HashSet<String>()

    /**
     * A Windows game found the Windows players or their 3D file missing (see [prepare]): asks to
     * download them first, then starts the game if the prompt is still up when they are in.
     */
    data class WinAsk(val game: Game, val parts: List<com.armsx.flashpoint.win.WinSetup.Part>, val onReady: (Ready) -> Unit)
    var winAsk by mutableStateOf<WinAsk?>(null)
    /** "Play without 3D" was picked: not asked about the 3D file again until ARMFlash restarts. */
    private var skip3d = false

    fun winAskDownload() {
        val ask = winAsk ?: return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            com.armsx.flashpoint.win.WinSetup.start(ctx).join()
            // Closed meanwhile: the download finished in the background, the game waits for a tap.
            if (winAsk !== ask) return@launch
            if (com.armsx.flashpoint.win.WinSetup.missing(ctx).isEmpty()) { winAsk = null; prepare(ask.game, ask.onReady) }
        }
    }

    fun winAskWithout3d() {
        val ask = winAsk ?: return
        winAsk = null; skip3d = true
        prepare(ask.game, ask.onReady)
    }

    fun prepare(game: Game, onReady: (Ready) -> Unit): kotlinx.coroutines.Job = viewModelScope.launch {
        if (!com.armsx.flashpoint.ArchiveProfile.accepts(game)) {
            status = "This platform belongs in ARMFlash, not Flashpoint Beyond."
            return@launch
        }
        val plan = Launch.plan(game)
        if (!plan.runner.ready) {
            status = "${plan.runner.label} games are not playable on Android yet."
            return@launch
        }
        // Windows players (and Flash Player for a Flash game set to it): the runtime and its 3D
        // file first, asked about before anything of the game downloads.
        val ctx = getApplication<Application>()
        val flashPage = isFlashPage(game, plan)
        val flashPlayer = (plan.runner == com.armsx.flashpoint.game.Runner.FLASH || flashPage) &&
            com.armsx.flashpoint.game.FlashPrefs.player(ctx, game.id, flashPage) == "flashplayer"
        val winApp = when {
            plan.runner == com.armsx.flashpoint.game.Runner.WINDOWS -> com.armsx.flashpoint.ArchiveProfile.windowsProgram(game)
            // Its own browser with the Flash plugin, as on the desktop.
            flashPlayer && flashPage -> game.applicationPath
            flashPlayer -> game.applicationPath.takeIf { "flashplayer" in it.lowercase() } ?: DEFAULT_FLASH_PLAYER
            else -> null
        }
        if (winApp != null) {
            val setup = com.armsx.flashpoint.win.WinSetup
            val need = withContext(Dispatchers.IO) { setup.missing(ctx) }
                .filterNot { it == com.armsx.flashpoint.win.WinSetup.Part.GRAPHICS && skip3d }
            if (need.isNotEmpty()) {
                winAsk = WinAsk(game, need, onReady)
                return@launch
            }
        }
        val gd = game.activeData
        val zips = mutableListOf<String>()
        if (gd != null) {
            var zip: File = library.zipFor(gd)
            if (!zip.isFile) {
                // Some games carry gigabytes (Happy Wheels with its archived levels is 8.8 GB):
                // say how big before starting. A download that was started and cut off resumes.
                if (gd.size >= BIG_DOWNLOAD && game.id !in bigOk && !library.hasPartial(gd)) {
                    val free = withContext(Dispatchers.IO) { library.games.apply { mkdirs() }.usableSpace }
                    bigDownload = BigDownload(game.title, gd.size, free) { bigOk += game.id; bigDownload = null; prepare(game, onReady) }
                    return@launch
                }
                downloads[game.id] = Download(0, gd.size)
                try {
                    zip = withContext(Dispatchers.IO) {
                        library.download(gd) { d, t -> downloads[game.id] = Download(d, t) }
                    }
                } catch (e: Exception) {
                    status = "Download failed: ${e.message}"
                    return@launch
                } finally {
                    downloads.remove(game.id)
                }
                if (selected?.id == game.id) select(game)
            }
            zips += zip.path
        }
        // Games whose online parts live in another game's pack (Happy Wheels HTML5's levels are
        // served by the Flash release's level server): mounted too when that pack is downloaded.
        COMPANION_PACKS[game.id]?.let { other ->
            withContext(Dispatchers.IO) { FpCore.game(other)?.activeData?.let { library.zipFor(it) } }
                ?.takeIf { it.isFile }?.let { zips += it.path }
        }
        // The game's support pack, downloaded the first time.
        if (winApp != null) {
            val packs = com.armsx.flashpoint.win.SupportPacks
            val drive = withContext(Dispatchers.IO) { packs.drive(ctx, library.root) }
            val missing = withContext(Dispatchers.IO) { packs.needed(ctx, winApp, game.primaryPlatform).filterNot { packs.installed(drive, it) } }
            for (id in missing) {
                downloads[game.id] = Download(0, 0)
                try {
                    withContext(Dispatchers.IO) { packs.install(drive, id) { d, t -> downloads[game.id] = Download(d, t) } }
                } catch (e: Exception) {
                    status = "Could not get ${id.removePrefix("supportpack-")}: ${e.message}"
                    return@launch
                } finally {
                    downloads.remove(game.id)
                }
            }
            if (com.armsx.flashpoint.ArchiveProfile.extra) {
                val exists = withContext(Dispatchers.IO) {
                    var file: java.io.File? = drive
                    for (part in winApp.replace('\\', '/').split('/').filter { it.isNotEmpty() }) {
                        file = file?.listFiles()?.firstOrNull { it.name.equals(part, ignoreCase = true) }
                    }
                    file?.isFile == true
                }
                if (!exists) {
                    status = "The required Windows player is missing after support-pack setup: $winApp. Check the runtime audit; this curation may require an additional player."
                    return@launch
                }
            }
        }
        // PHP for the game server's PHP pages: unpacked here, off the main thread, the first time.
        withContext(Dispatchers.IO) { com.armsx.flashpoint.core.Php.ensure(ctx) }
        val args = if (flashPlayer && "flashplayer" !in game.applicationPath.lowercase()) plan.url else game.launchCommand
        onReady(Ready(game, plan, zips, winApp, args))
    }

    /**
     * Download [game] without starting it (Details' Download button), for getting many games in a
     * row: the same downloads as Play, then a message instead of the game.
     */
    fun download(game: Game) = prepare(game) { ready -> status = "${ready.game.title} is downloaded" }

    /** A game started: count the play and its date now, so it is in Play History even if it never returns cleanly. */
    fun recordPlay(game: Game) = viewModelScope.launch(Dispatchers.IO) {
        if (com.armsx.flashpoint.data.LocalGames.isLocal(game.id)) {
            library.local.started(game.id)
            withContext(Dispatchers.Main) { showLocal(game.id) }
            return@launch
        }
        if (!tracks(game)) return@launch
        runCatching { FpCore.playtime(game.id, 0) }
    }

    /** Add the playtime of every game run that is over (PlaytimeLedger), however it ended. */
    fun collectPlaytime() = viewModelScope.launch(Dispatchers.IO) {
        val ctx = getApplication<Application>()
        val am = ctx.getSystemService(android.app.ActivityManager::class.java)
        val gameRunning = runCatching { am.runningAppProcesses?.any { it.processName == ctx.packageName + ":armflash_game" } == true }.getOrDefault(false)
        com.armsx.flashpoint.game.PlaytimeLedger.collect(ctx, gameRunning).forEach { (id, secs) -> addPlaytime(id, secs) }
    }

    fun addPlaytime(id: String, seconds: Long) = viewModelScope.launch(Dispatchers.IO) {
        if (com.armsx.flashpoint.data.LocalGames.isLocal(id)) {
            library.local.played(id, seconds)
            withContext(Dispatchers.Main) { showLocal(id) }
        } else if (prefs2.enablePlaytimeTracking.value) runCatching { FpCore.playSeconds(id, seconds) }
        recentTick++
    }

    /** An imported game's play count or time changed: its details and the shelf show it. */
    private fun showLocal(id: String) {
        library.local.game(id)?.let { if (selected?.id == id) { selected = it; details = it } }
        if (shelf == Shelf.MY_GAMES) refresh(immediate = true)
    }

    /** My Games for the grid: the search box, platform filter and sort order apply as for any shelf. */
    private fun myGames(): List<Game> {
        if (com.armsx.flashpoint.ArchiveProfile.extra) return emptyList()
        val q = query.trim().lowercase()
        val list = library.local.all().map { library.local.game(it) }
            .filter { q.isEmpty() || q in it.title.lowercase() }
            .filter { platform == null || it.primaryPlatform == platform }
        val sorted = when (order) {
            "LASTPLAYED" -> list.sortedBy { it.lastPlayed ?: "" }
            "PLAYTIME" -> list.sortedBy { it.playtime }
            "DATEADDED" -> list.sortedBy { library.local.entry(it.id)?.added ?: 0 }
            else -> list.sortedBy { it.title.lowercase() }
        }
        return if (descending) sorted.reversed() else sorted
    }

    /**
     * Add the player's own .swf ([uri], named [name]) to My Games and show it there. Returns the
     * game, or null with [status] saying why not.
     */
    suspend fun importSwf(uri: Uri, name: String?): Game? {
        val e = try {
            withContext(Dispatchers.IO) { library.local.import(getApplication(), uri, name) }
        } catch (e: com.armsx.flashpoint.data.LocalGames.NotASwf) {
            status = e.message ?: "That is not a Flash game (.swf) file."; return null
        } catch (e: Exception) {
            status = "Could not add that file: ${e.message}"; return null
        }
        playlist = null
        shelf = Shelf.MY_GAMES
        refresh(immediate = true)
        val g = library.local.game(e)
        select(g)
        status = "Added ${g.title} to My Games"
        return g
    }

    /** The files a player picked in Import .swf. */
    fun importSwfs(uris: List<Uri>) = viewModelScope.launch {
        val ctx = getApplication<Application>()
        for (u in uris) importSwf(u, displayName(ctx, u))
    }

    fun removeLocal(id: String) = viewModelScope.launch {
        withContext(Dispatchers.IO) { library.local.remove(id) }
        if (selected?.id == id) clearSelection()
        refresh(immediate = true)
    }

    fun renameLocal(id: String, title: String) = viewModelScope.launch {
        withContext(Dispatchers.IO) { library.local.rename(id, title) }
        library.local.game(id)?.let { if (selected?.id == id) { selected = it; details = it } }
        refresh(immediate = true)
    }

    private fun tracks(game: Game) = prefs2.enablePlaytimeTracking.value &&
        (prefs2.enablePlaytimeTrackingExtreme.value || !Extreme.isExtreme(game))

    /** Bumped when a game returns, so the Home rows reload. */
    var recentTick by mutableStateOf(0)
        private set

    companion object {

        /** Game id -> the game whose pack serves its online parts. */
        private val COMPANION_PACKS = mapOf(
            "b448cbec-8a0e-4abf-96cf-4a12b41b6818" to "2686de77-6b3c-4718-b57b-9ba01a8bf255", // Happy Wheels HTML5 -> Flash
        )
        const val PAGE = 120
        val ORDERS = listOf(
            "TITLE" to "Title", "DEVELOPER" to "Developer", "PUBLISHER" to "Publisher", "SERIES" to "Series",
            "PLATFORM" to "Platform", "DATEADDED" to "Date Added", "DATEMODIFIED" to "Date Modified",
            "RELEASEDATE" to "Release Date", "LASTPLAYED" to "Last Played", "PLAYTIME" to "Playtime",
        )
    }
}

/** A content or file URI's file name ("My Game.swf"), or null. */
fun displayName(ctx: Context, uri: Uri): String? = runCatching {
    if (uri.scheme == "file") return@runCatching uri.lastPathSegment
    ctx.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    }
}.getOrNull()
