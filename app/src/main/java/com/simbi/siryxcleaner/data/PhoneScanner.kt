package com.simbi.siryxcleaner.data

import android.Manifest
import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.os.Process
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.simbi.siryxcleaner.service.CleanAccessibilityService
import java.nio.ByteBuffer
import java.security.MessageDigest

object PhoneScanner {
    private const val DAY = 86_400_000L
    private const val FULL_HASH_LIMIT = 24L * 1024 * 1024
    private const val CHUNK = 256 * 1024
    private const val LARGE_FILE_BYTES = 50L * 1024 * 1024

    // ---------- Infos système ----------

    /** Must be called from a worker thread: StorageStatsManager may take several seconds. */
    fun storage(ctx: Context): StorageInfo {
        try {
            val stats = ctx.getSystemService(StorageStatsManager::class.java)
            val total = stats.getTotalBytes(StorageManager.UUID_DEFAULT)
            val free = stats.getFreeBytes(StorageManager.UUID_DEFAULT)
            if (total > 0L && free >= 0L) {
                return StorageInfo(
                    total = total,
                    free = free.coerceAtMost(total),
                    source = "Android · StorageStatsManager",
                    cacheIncludedInFree = true
                )
            }
        } catch (_: Exception) {
            // OEM/volume implementation unavailable: fall back to the app-visible /data filesystem.
        }
        val st = StatFs(Environment.getDataDirectory().path)
        return StorageInfo(
            total = st.totalBytes,
            free = st.availableBytes.coerceAtMost(st.totalBytes),
            source = "StatFs · /data (secours)",
            cacheIncludedInFree = false
        )
    }

    fun ram(ctx: Context): RamInfo {
        val am = ctx.getSystemService(ActivityManager::class.java)
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return RamInfo(mi.totalMem, mi.availMem)
    }

    fun battery(ctx: Context): BatteryInfo {
        val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val temp = (i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        val status = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val pct = if (level < 0 || scale <= 0) 0 else level * 100 / scale
        return BatteryInfo(pct, temp, charging)
    }

    // ---------- Autorisations ----------

    fun hasMediaAccess(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_MEDIA_IMAGES) ==
            PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_MEDIA_VIDEO) ==
            PackageManager.PERMISSION_GRANTED

    fun hasUsageAccess(ctx: Context): Boolean {
        val ops = ctx.getSystemService(AppOpsManager::class.java)
        val mode = ops.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun isAccessibilityOn(ctx: Context): Boolean {
        val cn = ComponentName(ctx, CleanAccessibilityService::class.java)
        val enabled = Settings.Secure.getString(
            ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.split(':').any {
            it.equals(cn.flattenToString(), true) || it.equals(cn.flattenToShortString(), true)
        }
    }

    // ---------- Applications ----------

    fun scanApps(ctx: Context): List<AppEntry> {
        val pm = ctx.packageManager
        val ssm = ctx.getSystemService(StorageStatsManager::class.java)
        val usm = ctx.getSystemService(UsageStatsManager::class.java)
        val now = System.currentTimeMillis()
        val usage = usm.queryAndAggregateUsageStats(now - 90 * DAY, now)
        val me = Process.myUserHandle()
        val installed = pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
        val out = ArrayList<AppEntry>()
        for (ai in installed) {
            if (ai.packageName == ctx.packageName) continue
            if (pm.getLaunchIntentForPackage(ai.packageName) == null) continue
            try {
                val st = ssm.queryStatsForPackage(StorageManager.UUID_DEFAULT, ai.packageName, me)
                val isSystem = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                    (ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
                out += AppEntry(
                    pkg = ai.packageName,
                    label = ai.loadLabel(pm).toString(),
                    cache = st.cacheBytes,
                    total = st.appBytes + st.dataBytes,
                    lastUsedMs = usage[ai.packageName]?.lastTimeUsed ?: 0L,
                    system = isSystem
                )
            } catch (e: Exception) {
                // appli inaccessible : on l'ignore
            }
        }
        return out
    }

    // ---------- Médias (MediaStore) ----------

    private fun queryMedia(
        ctx: Context,
        selection: String,
        args: Array<String>?
    ): List<MediaItem> {
        val files = MediaStore.Files.getContentUri("external")
        val c0 = MediaStore.Files.FileColumns._ID
        val proj = arrayOf(
            c0,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.MEDIA_TYPE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.RELATIVE_PATH
        )
        val out = ArrayList<MediaItem>()
        ctx.contentResolver.query(files, proj, selection, args, null)?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                val type = c.getInt(4)
                val base = when (type) {
                    MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                    MediaStore.Files.FileColumns.MEDIA_TYPE_AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                    else -> files
                }
                out += MediaItem(
                    id = id,
                    uri = ContentUris.withAppendedId(base, id),
                    name = c.getString(1) ?: "?",
                    size = c.getLong(2),
                    mime = c.getString(3) ?: "",
                    modifiedSec = c.getLong(5),
                    folder = c.getString(6) ?: ""
                )
            }
        }
        return out
    }

    fun scanLargeFiles(ctx: Context, minBytes: Long = LARGE_FILE_BYTES): List<MediaItem> {
        val sel = "${MediaStore.Files.FileColumns.SIZE} >= $minBytes AND " +
            "${MediaStore.Files.FileColumns.MEDIA_TYPE} IN (1,2,3)"
        return queryMedia(ctx, sel, null).sortedByDescending { it.size }.take(300)
    }

    fun scanScreenshots(ctx: Context): List<MediaItem> {
        val sel = "${MediaStore.Files.FileColumns.MEDIA_TYPE} = 1 AND " +
            "(${MediaStore.Files.FileColumns.RELATIVE_PATH} LIKE ? OR " +
            "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?)"
        return queryMedia(ctx, sel, arrayOf("%Screenshot%", "Screenshot%"))
            .sortedBy { it.modifiedSec }
    }

    fun scanDuplicates(ctx: Context): List<DupGroup> {
        val sel = "${MediaStore.Files.FileColumns.MEDIA_TYPE} IN (1,3) AND " +
            "${MediaStore.Files.FileColumns.SIZE} > 10240"
        val all = queryMedia(ctx, sel, null)
        val bySize = all.groupBy { it.size }.filter { it.value.size > 1 }
        val groups = ArrayList<DupGroup>()
        for ((size, items) in bySize) {
            val byHash = HashMap<String, MutableList<MediaItem>>()
            for (item in items) {
                val h = fingerprint(ctx.contentResolver, item.uri, size) ?: continue
                byHash.getOrPut(h) { mutableListOf() }.add(item)
            }
            for (list in byHash.values) {
                if (list.size > 1) groups += DupGroup(size, list.sortedBy { it.modifiedSec })
            }
        }
        return groups.sortedByDescending { it.wasted }
    }

    /** Empreinte SHA-256 : fichier entier jusqu'à 24 Mo, sinon début + milieu + fin. */
    private fun fingerprint(cr: ContentResolver, uri: Uri, size: Long): String? = try {
        val pfd = cr.openFileDescriptor(uri, "r")
        if (pfd == null) {
            null
        } else {
            ParcelFileDescriptor.AutoCloseInputStream(pfd).use { fis ->
                val md = MessageDigest.getInstance("SHA-256")
                if (size <= FULL_HASH_LIMIT) {
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = fis.read(buf)
                        if (n < 0) break
                        md.update(buf, 0, n)
                    }
                } else {
                    val ch = fis.channel
                    val bb = ByteBuffer.allocate(CHUNK)
                    val positions = longArrayOf(0L, size / 2 - CHUNK / 2, size - CHUNK)
                    for (pos in positions) {
                        bb.clear()
                        ch.read(bb, maxOf(0L, pos))
                        md.update(bb.array(), 0, bb.position())
                    }
                }
                md.digest().joinToString("") { "%02x".format(it) }
            }
        }
    } catch (e: Exception) {
        null
    }

    // ---------- WhatsApp (accès SAF au dossier Android/media) ----------

    private class Child(
        val id: String,
        val name: String,
        val isDir: Boolean,
        val size: Long,
        val modified: Long
    )

    private fun children(ctx: Context, tree: Uri, parentId: String): List<Child> {
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId)
        val cols = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )
        val out = ArrayList<Child>()
        ctx.contentResolver.query(uri, cols, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                out += Child(
                    id = c.getString(0),
                    name = c.getString(1) ?: "",
                    isDir = c.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR,
                    size = c.getLong(3),
                    modified = c.getLong(4)
                )
            }
        }
        return out
    }

    private fun niceCategory(raw: String, business: Boolean): String {
        val base = raw.removePrefix("WhatsApp ").removePrefix(".").ifBlank { raw }
        val fr = when (base) {
            "Images" -> "Images"
            "Video" -> "Vidéos"
            "Audio" -> "Audio"
            "Voice Notes" -> "Messages vocaux"
            "Documents" -> "Documents"
            "Animated Gifs" -> "GIF animés"
            "Stickers" -> "Stickers"
            "Statuses" -> "Statuts"
            else -> base
        }
        return if (business) "$fr (Business)" else fr
    }

    /**
     * Applications dont on nettoie les médias (correctif v3.1, point 8) :
     * on ne s'arrête plus à WhatsApp — Telegram, Instagram, TikTok, Messenger,
     * Snapchat, Viber, Signal… et leurs variantes « Business » sont traités aussi.
     * Chaque entrée : (package, nom affiché, suffixe business).
     */
    private val mediaApps = listOf(
        Triple("com.whatsapp", "WhatsApp", ""),
        Triple("com.whatsapp.w4b", "WhatsApp", " Business"),
        Triple("org.telegram.messenger", "Telegram", ""),
        Triple("org.telegram.messenger.web", "Telegram", " Web"),
        Triple("com.instagram.android", "Instagram", ""),
        Triple("com.zhiliaoapp.musically", "TikTok", ""),
        Triple("com.ss.android.ugc.trill", "TikTok", " Lite"),
        Triple("com.facebook.orca", "Messenger", ""),
        Triple("com.facebook.katana", "Facebook", ""),
        Triple("com.snapchat.android", "Snapchat", ""),
        Triple("com.viber.voip", "Viber", ""),
        Triple("org.thoughtcrime.securesms", "Signal", ""),
        Triple("com.google.android.apps.messaging", "Messages Google", ""),
        Triple("com.skype.raider", "Skype", ""),
        Triple("com.discord", "Discord", ""),
        Triple("jp.naver.line.android", "LINE", ""),
        Triple("com.kakao.talk", "KakaoTalk", "")
    )

    /** Nom convivial d'un dossier média d'appli (WhatsApp « WhatsApp Images » → « Images »…). */
    private fun niceMediaName(raw: String, appLabel: String): String {
        val base = raw.substringAfterLast('/').trim()
        val stripped = base
            .removePrefix(appLabel).removePrefix("$appLabel ").removePrefix("WhatsApp ")
            .removePrefix("Telegram ").removePrefix("Instagram ").removePrefix("TikTok ")
            .trim()
        val fr = when (stripped.lowercase()) {
            "", "media" -> "Médias"
            "images", "image" -> "Images"
            "video", "videos" -> "Vidéos"
            "audio", "audios" -> "Audio"
            "voice notes", "voicenotes", "voice" -> "Messages vocaux"
            "documents", "document" -> "Documents"
            "animated gifs", "gifs", "gif" -> "GIF animés"
            "stickers", "sticker" -> "Stickers"
            "statuses", "status", "stories" -> "Statuts"
            else -> stripped.ifBlank { base }
        }
        return fr
    }

    /**
     * Scan multi-applications (correctif v3.1, points 7 + 8).
     * Pour CHAQUE appli de [mediaApps] présente dans Android/media :
     *  - WhatsApp/Telegram : dossier « WhatsApp/Media » (ou « Telegram ») et ses catégories ;
     *  - autres applis : le dossier de l'appli et ses sous-dossiers médias directs.
     * Les fichiers « Sent » (tes propres envois) sont marqués et masqués par défaut.
     * Limite par appli pour ne pas scanner tout le téléphone pendant des minutes.
     */
    fun scanMediaApps(ctx: Context, tree: Uri): List<WaCategory> {
        val rootId = DocumentsContract.getTreeDocumentId(tree)
        val top = children(ctx, tree, rootId)
        val result = ArrayList<WaCategory>()
        val maxFilesPerApp = 20_000
        for ((pkg, label, suffix) in mediaApps) {
            val pkgDir = top.firstOrNull { it.isDir && it.name == pkg } ?: continue
            val subDirs = children(ctx, tree, pkgDir.id).filter { it.isDir }
            // Dossiers « racines » à explorer pour cette appli
            val roots = ArrayList<Pair<Child, String>>() // (dossier, nom de catégorie de base)
            for (d in subDirs) {
                val n = d.name
                if (n.startsWith("WhatsApp") || n.startsWith("Telegram") || n.equals("media", true) ||
                    n.equals("Media", true) || n.contains("WhatsApp") || n.contains("Telegram")) {
                    // Cherche le sous-dossier « Media » (WhatsApp) sinon le dossier lui-même
                    val mediaSub = children(ctx, tree, d.id)
                        .firstOrNull { it.isDir && (it.name == "Media" || it.name == "media") }
                    if (mediaSub != null) {
                        for (cat in children(ctx, tree, mediaSub.id).filter { it.isDir }) {
                            if (cat.name.startsWith(".") && cat.name != ".Statuses") continue
                            roots += cat to niceMediaName(cat.name, label)
                        }
                    } else {
                        roots += d to niceMediaName(n, label)
                    }
                }
            }
            if (roots.isEmpty()) {
                // Repli : dossiers directs de l'appli (ex. Instagram, TikTok…)
                for (d in subDirs) {
                    if (d.name.startsWith(".")) continue
                    roots += d to niceMediaName(d.name, label)
                }
            }
            var filesSeen = 0
            for ((catDir, catName) in roots) {
                if (filesSeen > maxFilesPerApp) break
                val files = ArrayList<WaFile>()
                val stack = ArrayDeque<Pair<String, Boolean>>()
                stack.add(catDir.id to false)
                while (stack.isNotEmpty() && filesSeen <= maxFilesPerApp) {
                    val (dir, inSent) = stack.removeLast()
                    for (ch in children(ctx, tree, dir)) {
                        if (ch.isDir) {
                            stack.add(ch.id to (inSent || ch.name.equals("Sent", true) || ch.name.equals("sent", true)))
                        } else if (ch.size > 0) {
                            files += WaFile(ch.id, ch.size, ch.modified, ch.name, inSent)
                            filesSeen++
                        }
                    }
                }
                if (files.isNotEmpty()) {
                    result += WaCategory("$label$suffix · $catName", files)
                }
            }
        }
        return result.sortedByDescending { it.bytes }
    }

    /** Ancien scan WhatsApp seul (conservé pour compatibilité). */
    fun scanWhatsApp(ctx: Context, tree: Uri): List<WaCategory> {
        val rootId = DocumentsContract.getTreeDocumentId(tree)
        val top = children(ctx, tree, rootId)
        val result = ArrayList<WaCategory>()
        for ((pkg, business) in listOf("com.whatsapp" to false, "com.whatsapp.w4b" to true)) {
            val pkgDir = top.firstOrNull { it.isDir && it.name == pkg } ?: continue
            val waDir = children(ctx, tree, pkgDir.id)
                .firstOrNull { it.isDir && it.name.startsWith("WhatsApp") } ?: continue
            val mediaDir = children(ctx, tree, waDir.id)
                .firstOrNull { it.isDir && it.name == "Media" } ?: continue
            for (cat in children(ctx, tree, mediaDir.id)) {
                if (!cat.isDir) continue
                if (cat.name.startsWith(".") && cat.name != ".Statuses") continue
                val files = ArrayList<WaFile>()
                val stack = ArrayDeque<Pair<String, Boolean>>()
                stack.add(cat.id to false)
                while (stack.isNotEmpty()) {
                    val (dir, inSent) = stack.removeLast()
                    for (ch in children(ctx, tree, dir)) {
                        if (ch.isDir) {
                            // "Sent" = tes propres envois : marqués, masqués par défaut dans l'écran
                            stack.add(ch.id to (inSent || ch.name == "Sent"))
                        } else if (ch.size > 0) {
                            files += WaFile(ch.id, ch.size, ch.modified, ch.name, inSent)
                        }
                    }
                }
                if (files.isNotEmpty()) result += WaCategory(niceCategory(cat.name, business), files)
            }
        }
        return result.sortedByDescending { it.bytes }
    }

    fun deleteWaFiles(ctx: Context, tree: Uri, files: List<WaFile>): List<WaFile> {
        val ok = ArrayList<WaFile>()
        for (f in files) {
            try {
                val u = DocumentsContract.buildDocumentUriUsingTree(tree, f.docId)
                if (DocumentsContract.deleteDocument(ctx.contentResolver, u)) ok += f
            } catch (e: Exception) {
                // fichier déjà supprimé ou verrouillé
            }
        }
        return ok
    }

    // ---------- Résidus d'applis désinstallées (Android/media) ----------

    private fun treeSize(ctx: Context, tree: Uri, id: String): Long {
        var total = 0L
        val stack = ArrayDeque<String>()
        stack.add(id)
        while (stack.isNotEmpty()) {
            val d = stack.removeLast()
            for (ch in children(ctx, tree, d)) {
                if (ch.isDir) stack.add(ch.id) else total += ch.size
            }
        }
        return total
    }

    /** Dossiers laissés dans Android/media par des applis qui ne sont plus installées. */
    fun scanResidual(ctx: Context, tree: Uri): List<ResidualDir> {
        val pm = ctx.packageManager
        val installed = pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
            .map { it.packageName }.toSet()
        val rootId = DocumentsContract.getTreeDocumentId(tree)
        val out = ArrayList<ResidualDir>()
        for (d in children(ctx, tree, rootId)) {
            if (!d.isDir || d.name in installed || !d.name.contains('.')) continue
            val sz = treeSize(ctx, tree, d.id)
            if (sz > 0L) out += ResidualDir(d.id, d.name, sz)
        }
        return out.sortedByDescending { it.size }
    }

    fun deleteResidual(ctx: Context, tree: Uri, dirs: List<ResidualDir>): List<ResidualDir> {
        val ok = ArrayList<ResidualDir>()
        for (r in dirs) {
            try {
                val u = DocumentsContract.buildDocumentUriUsingTree(tree, r.docId)
                if (DocumentsContract.deleteDocument(ctx.contentResolver, u)) ok += r
            } catch (e: Exception) {
                // déjà supprimé
            }
        }
        return ok
    }
}
