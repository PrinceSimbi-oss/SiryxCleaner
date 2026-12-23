package com.simbi.siryxcleaner.data

import android.net.Uri
import java.util.Locale

data class StorageInfo(
    val total: Long,
    val free: Long,
    val source: String = "StatFs",
    val cacheIncludedInFree: Boolean = false
) {
    val used: Long get() = (total - free).coerceIn(0L, total.coerceAtLeast(0L))
    val usedFraction: Float get() = if (total <= 0L) 0f else (used.toFloat() / total).coerceIn(0f, 1f)
}

data class RamInfo(val total: Long, val free: Long) {
    val used: Long get() = total - free
    val usedFraction: Float get() = if (total <= 0L) 0f else used.toFloat() / total
}

data class BatteryInfo(val percent: Int, val tempC: Float, val charging: Boolean)

data class MediaItem(
    val id: Long,
    val uri: Uri,
    val name: String,
    val size: Long,
    val mime: String,
    val modifiedSec: Long,
    val folder: String
)

data class DupGroup(val size: Long, val items: List<MediaItem>) {
    val wasted: Long get() = size * (items.size - 1)
}

data class AppEntry(
    val pkg: String,
    val label: String,
    val cache: Long,
    val total: Long,
    val lastUsedMs: Long,
    val system: Boolean
)

data class WaFile(
    val docId: String,
    val size: Long,
    val modifiedMs: Long,
    val name: String = "",
    val sent: Boolean = false
)

data class WaCategory(val name: String, val files: List<WaFile>) {
    val bytes: Long get() = files.sumOf { it.size }
}

fun formatBytes(b: Long): String {
    if (b < 1000) return "$b o"
    val units = arrayOf("Ko", "Mo", "Go", "To")
    var v = b.toDouble()
    var i = -1
    while (v >= 1000 && i < units.lastIndex) {
        v /= 1000
        i++
    }
    val pattern = if (v >= 100) "%.0f %s" else "%.1f %s"
    return String.format(Locale.getDefault(), pattern, v, units[i])
}

fun formatAgo(ms: Long): String {
    if (ms <= 0L) return "jamais ou +90 jours"
    val d = (System.currentTimeMillis() - ms) / 86_400_000L
    return when {
        d <= 0L -> "aujourd'hui"
        d == 1L -> "hier"
        else -> "il y a $d jours"
    }
}

// ---------- Analyse de la catégorie « Autres » ----------

/** Répartition du stockage, comme dans les réglages Android, mais avec le détail de « Autres ». */
data class StorageBreakdown(
    val total: Long,
    val used: Long,
    val apps: Long,
    val appData: Long,
    val cache: Long,
    val images: Long,
    val videos: Long,
    val audio: Long,
    val documents: Long,
    val cacheIncludedInFree: Boolean = false,
    val packagesScanned: Int = 0,
    val packagesSkipped: Int = 0,
    val externalStatsAvailable: Boolean = false
) {
    /** If Android's displayed free space already discounts caches, don't count them as occupied. */
    val known: Long get() = apps + appData + (if (cacheIncludedInFree) 0L else cache) + images + videos + audio + documents
    val variance: Long get() = used - known
    /** A positive remainder is unattributed, not necessarily junk or system files. */
    val unexplained: Long get() = variance.coerceAtLeast(0L)
    /** A negative remainder usually means overlapping or differently scoped categories. */
    val overlap: Long get() = (-variance).coerceAtLeast(0L)
}

enum class JunkType(
    val label: String,
    val emoji: String,
    val hint: String,
    val safeByDefault: Boolean
) {
    TEMP("Fichiers temporaires", "🗑️", "Fichiers .tmp, .bak, .old, téléchargements interrompus…", true),
    THUMBS("Miniatures & caches cachés", "🖼️", "Dossiers .thumbnails, .cache, .temp que les applis recréent seules.", true),
    LOGS("Journaux & rapports de plantage", "📝", "Fichiers .log, .trace, .dmp : inutiles pour toi.", true),
    EMPTY("Dossiers vides", "📂", "Dossiers qui ne contiennent plus rien.", true),
    APK("Installateurs APK", "📦", "Fichiers d'installation déjà installés ou oubliés.", false),
    ARCHIVES("Archives & gros fichiers", "🗜️", "ZIP, RAR, 7z, ISO… de plus de 50 Mo. Vérifie avant de supprimer.", false),
    OLD_DL("Vieux téléchargements", "⬇️", "Fichiers du dossier Téléchargements de plus de 60 jours.", false)
}

data class JunkItem(
    val path: String,
    val size: Long,
    val type: JunkType,
    val modifiedMs: Long,
    val isDir: Boolean
)

data class FolderUsage(val path: String, val size: Long, val files: Int)

data class ResidualDir(val docId: String, val pkg: String, val size: Long)

data class OtherReport(
    val junk: List<JunkItem>,
    val folders: List<FolderUsage>
) {
    fun bytesOf(t: JunkType): Long = junk.filter { it.type == t }.sumOf { it.size }
}
