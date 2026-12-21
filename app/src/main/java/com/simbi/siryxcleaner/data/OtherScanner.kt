package com.simbi.siryxcleaner.data

import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Environment
import android.os.Process
import android.os.storage.StorageManager
import android.provider.MediaStore
import java.io.File

/**
 * SiryxCleaner — © Prince Simbi
 * Analyse de la catégorie « Autres » : explique d'où vient l'espace non attribué et
 * trouve les fichiers réellement inutiles dans le stockage partagé.
 */
object OtherScanner {
    private const val DAY = 86_400_000L
    private const val BIG = 50L * 1024 * 1024

    private val tempExt = setOf("tmp", "temp", "bak", "old", "chk", "crdownload", "part", "partial", "download", "cache")
    private val logExt = setOf("log", "logs", "trace", "dmp", "hprof")
    private val archiveExt = setOf("zip", "rar", "7z", "tar", "gz", "xz", "iso", "img", "bin")
    private val apkExt = setOf("apk", "apks", "xapk", "apkm")
    private val junkDirs = setOf(".thumbnails", ".thumbs", ".cache", ".temp", ".tmp", "cache", "tmp", "temp", ".trash", ".trashed")

    fun root(): File = Environment.getExternalStorageDirectory()

    fun hasAllFiles(): Boolean = Environment.isExternalStorageManager()

    // ---------- Répartition du stockage ----------

    fun breakdown(ctx: Context, used: Long, total: Long, cacheIncludedInFree: Boolean = false): StorageBreakdown {
        val pm = ctx.packageManager
        val ssm = ctx.getSystemService(StorageStatsManager::class.java)
        val me = Process.myUserHandle()
        var apps = 0L
        var data = 0L
        var cache = 0L
        var scanned = 0
        var skipped = 0
        val installed = pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
        for (ai in installed) {
            try {
                val st = ssm.queryStatsForPackage(StorageManager.UUID_DEFAULT, ai.packageName, me)
                apps += st.appBytes
                cache += st.cacheBytes
                data += (st.dataBytes - st.cacheBytes).coerceAtLeast(0L)
                scanned++
            } catch (e: Exception) {
                skipped++
            }
        }
        var img = 0L
        var vid = 0L
        var aud = 0L
        var doc = 0L
        var externalAvailable = false
        try {
            val external = ssm.queryExternalStatsForUser(StorageManager.UUID_DEFAULT, me)
            img = external.imageBytes
            vid = external.videoBytes
            aud = external.audioBytes
            // App-owned files are already represented in StorageStats for each package.
            // Remove them before classifying the remaining shared storage as documents/other.
            doc = (external.totalBytes - external.appBytes - img - vid - aud).coerceAtLeast(0L)
            externalAvailable = true
        } catch (_: Exception) {
            // Without usage access, retain the public MediaStore estimate but mark it partial below.
            try {
                val proj = arrayOf(MediaStore.Files.FileColumns.MEDIA_TYPE, MediaStore.Files.FileColumns.SIZE)
                ctx.contentResolver.query(MediaStore.Files.getContentUri("external"), proj, null, null, null)?.use { c ->
                    while (c.moveToNext()) {
                        val size = c.getLong(1).coerceAtLeast(0L)
                        when (c.getInt(0)) {
                            MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE -> img += size
                            MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO -> vid += size
                            MediaStore.Files.FileColumns.MEDIA_TYPE_AUDIO -> aud += size
                            else -> doc += size
                        }
                    }
                }
            } catch (_: Exception) {
                // No readable MediaStore snapshot; zero categories are explicitly marked partial.
            }
        }
        return StorageBreakdown(
            total = total,
            used = used,
            apps = apps,
            appData = data,
            cache = cache,
            images = img,
            videos = vid,
            audio = aud,
            documents = doc,
            cacheIncludedInFree = cacheIncludedInFree,
            packagesScanned = scanned,
            packagesSkipped = skipped,
            externalStatsAvailable = externalAvailable
        )
    }

    // ---------- Fichiers inutiles + dossiers les plus lourds ----------

    fun scanJunk(): OtherReport {
        val rootDir = root()
        val junk = ArrayList<JunkItem>()
        val folderSizes = HashMap<String, LongArray>() // chemin -> [taille, nb fichiers]
        val now = System.currentTimeMillis()

        fun addFolder(file: File, size: Long) {
            val rel = file.relativeTo(rootDir).invariantSeparatorsPath.split('/')
            val key = rel.take(2).joinToString("/")
            val arr = folderSizes.getOrPut(key) { LongArray(2) }
            arr[0] += size
            arr[1]++
        }

        fun dirSize(d: File): Long {
            var s = 0L
            d.walkTopDown().forEach { if (it.isFile) s += it.length() }
            return s
        }

        fun walk(dir: File, depth: Int): Boolean { // renvoie true si le dossier est vide
            val kids = try { dir.listFiles() } catch (e: Exception) { null } ?: return false
            if (kids.isEmpty()) {
                if (dir != rootDir) {
                    junk += JunkItem(dir.path, 0L, JunkType.EMPTY, dir.lastModified(), true)
                }
                return true
            }
            var allEmpty = true
            for (f in kids) {
                val name = f.name
                val lower = name.lowercase()
                if (f.isDirectory) {
                    // « Android » est protégé par le système : on n'y touche pas
                    if (dir == rootDir && name == "Android") { allEmpty = false; continue }
                    if (lower in junkDirs) {
                        val sz = dirSize(f)
                        if (sz > 0L) {
                            junk += JunkItem(f.path, sz, JunkType.THUMBS, f.lastModified(), true)
                            addFolder(f, sz)
                        } else {
                            junk += JunkItem(f.path, 0L, JunkType.EMPTY, f.lastModified(), true)
                        }
                        allEmpty = false
                        continue
                    }
                    if (depth < 12) {
                        val empty = walk(f, depth + 1)
                        if (!empty) allEmpty = false
                    } else allEmpty = false
                } else {
                    allEmpty = false
                    val size = f.length()
                    addFolder(f, size)
                    val ext = lower.substringAfterLast('.', "")
                    val old = now - f.lastModified()
                    val type = when {
                        name.startsWith(".thumbdata") -> JunkType.THUMBS
                        ext in tempExt || lower.endsWith("~") -> JunkType.TEMP
                        ext in logExt -> JunkType.LOGS
                        ext in apkExt -> JunkType.APK
                        ext in archiveExt && size >= BIG -> JunkType.ARCHIVES
                        f.parentFile?.name.equals("Download", true) && old > 60 * DAY -> JunkType.OLD_DL
                        else -> null
                    }
                    if (type != null && size > 0L) {
                        junk += JunkItem(f.path, size, type, f.lastModified(), false)
                    }
                }
            }
            return allEmpty
        }

        walk(rootDir, 0)
        val folders = folderSizes.entries
            .map { FolderUsage(it.key, it.value[0], it.value[1].toInt()) }
            .sortedByDescending { it.size }
            .take(25)
        return OtherReport(junk.sortedByDescending { it.size }, folders)
    }

    /** Supprime les éléments choisis. Refuse tout chemin hors du stockage partagé ou dans « Android ». */
    fun delete(items: List<JunkItem>): List<JunkItem> {
        val base = root().canonicalPath
        val ok = ArrayList<JunkItem>()
        for (it in items) {
            try {
                val f = File(it.path)
                val canon = f.canonicalPath
                if (!canon.startsWith("$base/")) continue
                if (canon.startsWith("$base/Android")) continue
                val done = if (f.isDirectory) f.deleteRecursively() else f.delete()
                if (done || !f.exists()) ok += it
            } catch (e: Exception) {
                // verrouillé : on passe
            }
        }
        return ok
    }
}
