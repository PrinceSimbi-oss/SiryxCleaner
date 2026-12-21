package com.simbi.siryxcleaner

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.simbi.siryxcleaner.data.AppEntry
import com.simbi.siryxcleaner.data.BatteryInfo
import com.simbi.siryxcleaner.data.DupGroup
import com.simbi.siryxcleaner.data.JunkItem
import com.simbi.siryxcleaner.data.OtherReport
import com.simbi.siryxcleaner.data.OtherScanner
import com.simbi.siryxcleaner.data.ResidualDir
import com.simbi.siryxcleaner.data.StorageBreakdown
import com.simbi.siryxcleaner.data.MediaItem
import com.simbi.siryxcleaner.data.PhoneScanner
import com.simbi.siryxcleaner.data.RamInfo
import com.simbi.siryxcleaner.data.StorageInfo
import com.simbi.siryxcleaner.data.WaCategory
import com.simbi.siryxcleaner.data.WaFile
import com.simbi.siryxcleaner.data.formatBytes
import com.simbi.siryxcleaner.work.ReminderWorker
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Screen { HOME, OTHER, CACHE, LARGE, SHOTS, DUPS, WA, UNUSED, ABOUT }

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx: Context get() = getApplication<Application>()
    private val prefs = app.getSharedPreferences("siryxcleaner", Context.MODE_PRIVATE)

    var screen by mutableStateOf(Screen.HOME)

    var storage by mutableStateOf(StorageInfo(0, 0))
    var ram by mutableStateOf(RamInfo(0, 0))
    var battery by mutableStateOf(BatteryInfo(0, 0f, false))

    var hasMedia by mutableStateOf(false)
    var hasUsage by mutableStateOf(false)
    var hasA11y by mutableStateOf(false)
    var hasNotif by mutableStateOf(false)
    var hasAllFiles by mutableStateOf(false)

    var busy by mutableStateOf(false)
    var status by mutableStateOf("")
    var loading by mutableIntStateOf(0)
    var message by mutableStateOf<String?>(null)

    var apps by mutableStateOf<List<AppEntry>?>(null)
    var large by mutableStateOf<List<MediaItem>?>(null)
    var shots by mutableStateOf<List<MediaItem>?>(null)
    var dups by mutableStateOf<List<DupGroup>?>(null)
    var wa by mutableStateOf<List<WaCategory>?>(null)
    var breakdown by mutableStateOf<StorageBreakdown?>(null)
    var other by mutableStateOf<OtherReport?>(null)
    var residual by mutableStateOf<List<ResidualDir>?>(null)
    var otherLoading by mutableStateOf(false)

    var waTree by mutableStateOf(prefs.getString("wa_tree", null)?.let { Uri.parse(it) })
    var reminder by mutableStateOf(prefs.getBoolean("reminder", false))

    val unused: List<AppEntry>
        get() {
            val limit = System.currentTimeMillis() - 30L * 86_400_000L
            return apps.orEmpty()
                .filter { !it.system && it.lastUsedMs < limit }
                .sortedByDescending { it.total }
        }

    val reclaimable: Long
        get() {
            val cache = apps?.sumOf { it.cache } ?: 0L
            val dup = dups?.sumOf { it.wasted } ?: 0L
            val limit = System.currentTimeMillis() - 30L * 86_400_000L
            val whatsapp = wa?.sumOf { c -> c.files.filter { it.modifiedMs < limit }.sumOf { it.size } } ?: 0L
            return cache + dup + whatsapp
        }

    init {
        refreshState()
    }

    fun refreshState() {
        refreshStorageAsync()
        ram = PhoneScanner.ram(ctx)
        battery = PhoneScanner.battery(ctx)
        hasMedia = PhoneScanner.hasMediaAccess(ctx)
        hasUsage = PhoneScanner.hasUsageAccess(ctx)
        hasA11y = PhoneScanner.isAccessibilityOn(ctx)
        hasNotif = NotificationManagerCompat.from(ctx).areNotificationsEnabled()
        hasAllFiles = OtherScanner.hasAllFiles()
    }

    private suspend fun refreshStorageNow(): StorageInfo {
        val latest = withContext(Dispatchers.IO) { PhoneScanner.storage(ctx) }
        storage = latest
        return latest
    }

    private fun refreshStorageAsync() {
        viewModelScope.launch { refreshStorageNow() }
    }

    fun onResumed() {
        refreshState()
        if (hasUsage && (screen == Screen.CACHE || screen == Screen.UNUSED)) {
            viewModelScope.launch { doApps() }
        }
    }

    private suspend fun track(block: suspend () -> Unit) {
        loading++
        try {
            block()
        } finally {
            loading--
        }
    }

    private suspend fun doApps() {
        if (!hasUsage) return
        track {
            apps = withContext(Dispatchers.IO) {
                runCatching { PhoneScanner.scanApps(ctx) }.getOrDefault(emptyList())
            }
        }
    }

    private suspend fun doLarge() {
        if (!hasMedia) return
        track {
            large = withContext(Dispatchers.IO) {
                runCatching { PhoneScanner.scanLargeFiles(ctx) }.getOrDefault(emptyList())
            }
        }
    }

    private suspend fun doShots() {
        if (!hasMedia) return
        track {
            shots = withContext(Dispatchers.IO) {
                runCatching { PhoneScanner.scanScreenshots(ctx) }.getOrDefault(emptyList())
            }
        }
    }

    private suspend fun doDups() {
        if (!hasMedia) return
        track {
            dups = withContext(Dispatchers.IO) {
                runCatching { PhoneScanner.scanDuplicates(ctx) }.getOrDefault(emptyList())
            }
        }
    }

    private suspend fun doWa() {
        val tree = waTree ?: return
        track {
            wa = withContext(Dispatchers.IO) {
                runCatching { PhoneScanner.scanWhatsApp(ctx, tree) }.getOrDefault(emptyList())
            }
        }
    }

    fun rescanOther() {
        if (otherLoading) return
        viewModelScope.launch { doOther() }
    }

    private suspend fun doOther() {
        otherLoading = true
        try {
            val st = refreshStorageNow()
            breakdown = withContext(Dispatchers.IO) {
                runCatching {
                    OtherScanner.breakdown(ctx, st.used, st.total, st.cacheIncludedInFree)
                }.getOrNull()
            }
            if (hasAllFiles) {
                other = withContext(Dispatchers.IO) {
                    runCatching { OtherScanner.scanJunk() }.getOrNull()
                }
            }
            val tree = waTree
            if (tree != null) {
                residual = withContext(Dispatchers.IO) {
                    runCatching { PhoneScanner.scanResidual(ctx, tree) }.getOrDefault(emptyList())
                }
            }
        } finally {
            otherLoading = false
        }
    }

    fun deleteJunk(items: List<JunkItem>) {
        viewModelScope.launch {
            busy = true
            status = "Suppression…"
            val done = withContext(Dispatchers.IO) { OtherScanner.delete(items) }
            val gone = done.map { it.path }.toSet()
            other = other?.let { r -> OtherReport(r.junk.filter { it.path !in gone }, r.folders) }
            message = "${done.size} éléments supprimés · ${formatBytes(done.sumOf { it.size })} libérés"
            status = ""
            busy = false
            refreshStorageNow()
            doOther()
        }
    }

    fun deleteResidual(dirs: List<ResidualDir>) {
        val tree = waTree ?: return
        viewModelScope.launch {
            busy = true
            status = "Suppression…"
            val done = withContext(Dispatchers.IO) { PhoneScanner.deleteResidual(ctx, tree, dirs) }
            val ids = done.map { it.docId }.toSet()
            residual = residual?.filter { it.docId !in ids }
            message = "${done.size} dossiers résiduels supprimés · ${formatBytes(done.sumOf { it.size })} libérés"
            status = ""
            busy = false
            refreshStorageNow()
        }
    }

    private suspend fun ensureScanned(s: Screen) {
        when (s) {
            Screen.CACHE, Screen.UNUSED -> if (apps == null) doApps()
            Screen.LARGE -> if (large == null) doLarge()
            Screen.SHOTS -> if (shots == null) doShots()
            Screen.DUPS -> if (dups == null) doDups()
            Screen.WA -> if (wa == null) doWa()
            Screen.OTHER -> if (breakdown == null && !otherLoading) doOther()
            Screen.HOME, Screen.ABOUT -> {}
        }
    }

    fun open(s: Screen) {
        screen = s
        viewModelScope.launch { ensureScanned(s) }
    }

    fun scanAll() {
        if (busy) return
        viewModelScope.launch {
            busy = true
            refreshState()
            if (!hasMedia && !hasUsage && waTree == null) {
                message = "Active d'abord les autorisations ci-dessous."
            }
            status = "Applications…"
            doApps()
            status = "Gros fichiers…"
            doLarge()
            status = "Captures d'écran…"
            doShots()
            status = "Doublons (peut être long)…"
            doDups()
            status = "WhatsApp…"
            doWa()
            status = "Catégorie Autres…"
            doOther()
            status = ""
            busy = false
            refreshStorageNow()
        }
    }

    fun onMediaDeleted(uris: Set<Uri>) {
        large = large?.filterNot { it.uri in uris }
        shots = shots?.filterNot { it.uri in uris }
        dups = dups
            ?.map { g -> DupGroup(g.size, g.items.filterNot { it.uri in uris }) }
            ?.filter { it.items.size > 1 }
        refreshStorageAsync()
        message = "${uris.size} élément(s) supprimé(s)."
    }

    fun saveWaTree(uri: Uri) {
        val id = DocumentsContract.getTreeDocumentId(uri)
        if (!id.endsWith("Android/media")) {
            message = "Mauvais dossier. Ouvre « Android », puis « media », puis « Utiliser ce dossier »."
            return
        }
        ctx.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        )
        prefs.edit().putString("wa_tree", uri.toString()).apply()
        waTree = uri
        viewModelScope.launch { doWa() }
    }

    fun deleteWa(files: List<WaFile>) {
        val tree = waTree ?: return
        viewModelScope.launch {
            busy = true
            status = "Suppression…"
            val deleted = withContext(Dispatchers.IO) { PhoneScanner.deleteWaFiles(ctx, tree, files) }
            val ids = deleted.map { it.docId }.toSet()
            wa = wa
                ?.map { c -> WaCategory(c.name, c.files.filter { it.docId !in ids }) }
                ?.filter { it.files.isNotEmpty() }
            message = "${deleted.size} fichiers supprimés · ${formatBytes(deleted.sumOf { it.size })} libérés"
            status = ""
            busy = false
            refreshStorageNow()
        }
    }

    fun cleanOwnCache() {
        viewModelScope.launch {
            val freed = withContext(Dispatchers.IO) {
                val dirs = listOfNotNull(ctx.cacheDir, ctx.externalCacheDir)
                val size = dirs.sumOf { d -> d.walkTopDown().filter { it.isFile }.sumOf { f: File -> f.length() } }
                dirs.forEach { it.deleteRecursively() }
                size
            }
            message = "SiryxCleaner : ${formatBytes(freed)} libérés"
            refreshStorageNow()
        }
    }

    fun updateReminder(on: Boolean) {
        reminder = on
        prefs.edit().putBoolean("reminder", on).apply()
        val wm = WorkManager.getInstance(ctx)
        if (on) {
            wm.enqueueUniquePeriodicWork(
                "siryxcleaner_reminder",
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<ReminderWorker>(3, TimeUnit.DAYS).build()
            )
        } else {
            wm.cancelUniqueWork("siryxcleaner_reminder")
        }
    }
}
