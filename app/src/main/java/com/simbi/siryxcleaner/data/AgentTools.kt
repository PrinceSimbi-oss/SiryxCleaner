package com.simbi.siryxcleaner.data

import android.content.Context
import android.os.Environment
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * SiryxCleaner — © Prince Simbi
 * Les « mains » de l'agent IA : chaque outil s'exécute ici, sur le téléphone.
 * Tous les chemins sont vérifiés : jamais en dehors du stockage partagé, jamais dans « Android ».
 */
object AgentTools {
    private const val DAY = 86_400_000L
    private const val MAX_OUT = 7000
    private val protectedTop = setOf(
        "DCIM", "Pictures", "Download", "Documents", "Movies", "Music", "Android", "Alarms",
        "Ringtones", "Notifications", "Podcasts", "Audiobooks"
    )

    val destructive = setOf("delete_paths", "move_path", "rename_path", "clean_junk")

    class Result(val text: String, val files: List<FoundFile> = emptyList(), val freed: Long = 0L)

    private val root: File get() = Environment.getExternalStorageDirectory()
    private val rootPath: String get() = root.canonicalPath
    private val androidDir: String get() = File(rootPath, "Android").path

    fun resolve(raw: String?): File? {
        var p = raw?.trim().orEmpty()
        p = p.removePrefix("/storage/emulated/0").removePrefix("/sdcard").removePrefix("/storage/self/primary")
        p = p.trim('/')
        return try {
            val c = (if (p.isEmpty()) File(rootPath) else File(rootPath, p)).canonicalFile
            val inside = c.path == rootPath || c.path.startsWith("$rootPath/")
            val inAndroid = c.path == androidDir || c.path.startsWith("$androidDir/")
            if (!inside || inAndroid) null else c
        } catch (e: Exception) {
            null
        }
    }

    private fun files(dir: File): Sequence<File> =
        dir.walkTopDown().onEnter { it.path != androidDir }.filter { it.isFile }

    private fun fmtDate(ms: Long): String =
        if (ms <= 0L) "?" else SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(ms))

    private fun found(f: File) = FoundFile(f.path, if (f.isFile) f.length() else 0L, f.lastModified(), f.isDirectory)

    private fun dirSize(d: File): Long = if (d.isFile) d.length() else files(d).sumOf { it.length() }

    private fun cap(s: String) = if (s.length > MAX_OUT) s.take(MAX_OUT) + "\n… (tronqué)" else s

    // ---------------------------------------------------------------- Schéma des outils

    private fun fn(
        name: String,
        desc: String,
        props: List<Triple<String, String, String>> = emptyList(),
        required: List<String> = emptyList()
    ): JSONObject {
        val p = JSONObject()
        for ((n, t, d) in props) {
            val o = JSONObject().put("description", d)
            if (t == "array") {
                o.put("type", "array").put("items", JSONObject().put("type", "string"))
            } else {
                o.put("type", t)
            }
            p.put(n, o)
        }
        val params = JSONObject().put("type", "object").put("properties", p).put("required", JSONArray(required))
        return JSONObject().put("type", "function").put(
            "function", JSONObject().put("name", name).put("description", desc).put("parameters", params)
        )
    }

    fun schema(allowRead: Boolean): JSONArray {
        val folder = Triple("folder", "string", "Dossier où chercher, ex. Download ou DCIM/Camera. Vide = tout le stockage.")
        val limit = Triple("limit", "integer", "Nombre maximum de résultats.")
        val a = JSONArray()
        a.put(fn("storage_summary", "Répartition du stockage : applis, cache, photos, vidéos, documents et la part « Autres »."))
        a.put(fn("scan_junk", "Cherche les fichiers inutiles (temporaires, miniatures, journaux, dossiers vides, APK, archives, vieux téléchargements). Ne supprime rien."))
        a.put(fn("list_dir", "Liste le contenu d'un dossier.", listOf(Triple("path", "string", "Chemin du dossier, ex. Download"), limit)))
        a.put(
            fn(
                "search_files", "Cherche des fichiers ou dossiers par nom (tous les mots doivent apparaître dans le nom).",
                listOf(
                    Triple("query", "string", "Mots du nom, ex. facture"),
                    folder,
                    Triple("extension", "string", "Extension sans point, ex. pdf"),
                    Triple("min_size_mb", "number", "Taille minimale en Mo."),
                    Triple("older_than_days", "integer", "Seulement les fichiers plus vieux que N jours."),
                    limit
                )
            )
        )
        a.put(fn("find_large_files", "Trouve les plus gros fichiers.", listOf(folder, Triple("min_size_mb", "number", "Taille minimale en Mo (défaut 100)."), limit)))
        a.put(fn("folder_sizes", "Taille de chaque sous-dossier d'un dossier, du plus lourd au plus léger.", listOf(Triple("path", "string", "Dossier, vide = racine du stockage"))))
        a.put(fn("find_duplicates", "Trouve les fichiers identiques (même contenu).", listOf(folder, Triple("min_size_kb", "integer", "Taille minimale en Ko (défaut 100)."))))
        if (allowRead) {
            a.put(
                fn(
                    "read_text_file", "Lit le début d'un fichier texte (le contenu est envoyé à l'API).",
                    listOf(Triple("path", "string", "Chemin du fichier"), Triple("max_chars", "integer", "Caractères max (défaut 4000).")),
                    listOf("path")
                )
            )
        }
        a.put(fn("create_folder", "Crée un dossier (et ses parents).", listOf(Triple("path", "string", "Chemin du dossier à créer")), listOf("path")))
        a.put(
            fn(
                "write_file", "Crée un fichier texte ou de code avec le contenu donné.",
                listOf(
                    Triple("path", "string", "Chemin du fichier, ex. Documents/projet/main.py"),
                    Triple("content", "string", "Contenu complet du fichier"),
                    Triple("overwrite", "boolean", "true pour remplacer un fichier existant (demande l'accord de l'utilisateur).")
                ),
                listOf("path", "content")
            )
        )
        a.put(fn("delete_paths", "Supprime définitivement des fichiers ou dossiers. L'utilisateur doit confirmer.", listOf(Triple("paths", "array", "Liste de chemins à supprimer")), listOf("paths")))
        a.put(fn("move_path", "Déplace un fichier ou dossier. L'utilisateur doit confirmer.", listOf(Triple("from", "string", "Chemin source"), Triple("to", "string", "Dossier ou chemin de destination")), listOf("from", "to")))
        a.put(fn("rename_path", "Renomme un fichier ou dossier. L'utilisateur doit confirmer.", listOf(Triple("path", "string", "Chemin actuel"), Triple("new_name", "string", "Nouveau nom, sans /")), listOf("path", "new_name")))
        a.put(
            fn(
                "clean_junk", "Supprime tous les fichiers inutiles des types donnés. L'utilisateur doit confirmer.",
                listOf(Triple("types", "array", "Parmi : TEMP, THUMBS, LOGS, EMPTY, APK, ARCHIVES, OLD_DL. Par défaut : TEMP, THUMBS, LOGS, EMPTY.")),
            )
        )
        return a
    }

    fun label(name: String, a: JSONObject): String = when (name) {
        "storage_summary" -> "📊 Analyse du stockage…"
        "scan_junk" -> "🧹 Recherche des fichiers inutiles…"
        "list_dir" -> "📂 Ouverture de ${a.optString("path", "/")}…"
        "search_files" -> "🔎 Recherche de « ${a.optString("query")} »…"
        "find_large_files" -> "📦 Recherche des plus gros fichiers…"
        "folder_sizes" -> "📏 Mesure des dossiers…"
        "find_duplicates" -> "👯 Recherche de doublons…"
        "read_text_file" -> "📖 Lecture de ${a.optString("path")}…"
        "create_folder" -> "📁 Création du dossier ${a.optString("path")}…"
        "write_file" -> "✍️ Écriture de ${a.optString("path")}…"
        "delete_paths" -> "🗑️ Suppression demandée…"
        "move_path" -> "📦 Déplacement demandé…"
        "rename_path" -> "✏️ Renommage demandé…"
        "clean_junk" -> "🧹 Nettoyage demandé…"
        else -> "⚙️ $name…"
    }

    /** Faut-il l'accord de l'utilisateur avant d'exécuter ? */
    fun needsConfirm(name: String, a: JSONObject): Boolean {
        if (name in destructive) return true
        if (name == "write_file" && a.optBoolean("overwrite", false)) {
            return resolve(a.optString("path"))?.exists() == true
        }
        return false
    }

    /** Texte lisible pour la carte de confirmation. */
    fun describe(name: String, a: JSONObject): Pair<String, List<String>> = when (name) {
        "delete_paths" -> {
            val arr = a.optJSONArray("paths") ?: JSONArray()
            val list = (0 until arr.length()).map { arr.optString(it) }
            "Supprimer ${list.size} élément(s) définitivement" to list.take(12) +
                (if (list.size > 12) listOf("… et ${list.size - 12} autres") else emptyList())
        }
        "move_path" -> "Déplacer un élément" to listOf("De : ${a.optString("from")}", "Vers : ${a.optString("to")}")
        "rename_path" -> "Renommer un élément" to listOf("${a.optString("path")}", "→ ${a.optString("new_name")}")
        "clean_junk" -> "Nettoyer les fichiers inutiles" to
            listOf("Types : " + typesOf(a).joinToString { it.label })
        "write_file" -> "Remplacer un fichier existant" to listOf(a.optString("path"))
        else -> name to emptyList()
    }

    private fun typesOf(a: JSONObject): List<JunkType> {
        val arr = a.optJSONArray("types")
        val picked = if (arr == null) emptyList() else (0 until arr.length()).mapNotNull { i ->
            JunkType.values().firstOrNull { it.name.equals(arr.optString(i), ignoreCase = true) }
        }
        return if (picked.isEmpty()) JunkType.values().filter { it.safeByDefault } else picked
    }

    // ---------------------------------------------------------------- Exécution

    fun execute(ctx: Context, name: String, a: JSONObject, allowRead: Boolean): Result {
        return try {
            if (name != "storage_summary" && !OtherScanner.hasAllFiles()) {
                return Result("Impossible : l'accès à tous les fichiers n'est pas accordé. Demande à l'utilisateur de l'activer dans l'accueil de SiryxCleaner.")
            }
            when (name) {
                "storage_summary" -> storageSummary(ctx)
                "scan_junk" -> scanJunk()
                "list_dir" -> listDir(a)
                "search_files" -> search(a)
                "find_large_files" -> largeFiles(a)
                "folder_sizes" -> folderSizes(a)
                "find_duplicates" -> duplicates(a)
                "read_text_file" -> if (allowRead) readText(a) else Result("Lecture de contenu désactivée dans les réglages de l'agent.")
                "create_folder" -> createFolder(a)
                "write_file" -> writeFile(a)
                "delete_paths" -> deletePaths(a)
                "move_path" -> movePath(a)
                "rename_path" -> renamePath(a)
                "clean_junk" -> cleanJunk(a)
                else -> Result("Outil inconnu : $name")
            }
        } catch (e: Exception) {
            Result("Erreur : ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun storageSummary(ctx: Context): Result {
        val st = PhoneScanner.storage(ctx)
        val b = OtherScanner.breakdown(ctx, st.used, st.total, st.cacheIncludedInFree)
        val t = buildString {
            appendLine("Stockage : ${formatBytes(st.used)} utilisés sur ${formatBytes(st.total)} (libre : ${formatBytes(st.free)}).")
            appendLine("Applications : ${formatBytes(b.apps)}")
            appendLine("Données d'applis : ${formatBytes(b.appData)}")
            appendLine("Cache : ${formatBytes(b.cache)}")
            appendLine("Photos : ${formatBytes(b.images)} · Vidéos : ${formatBytes(b.videos)} · Audio : ${formatBytes(b.audio)}")
            appendLine("Documents et autres fichiers : ${formatBytes(b.documents)}")
            appendLine("Non attribué (Autres/Système) : ${formatBytes(b.unexplained)}")
        }
        return Result(t)
    }

    private fun scanJunk(): Result {
        val r = OtherScanner.scanJunk()
        val t = buildString {
            if (r.junk.isEmpty()) appendLine("Aucun fichier inutile trouvé.")
            JunkType.values().forEach { ty ->
                val l = r.junk.filter { it.type == ty }
                if (l.isNotEmpty()) appendLine("${ty.name} (${ty.label}) : ${l.size} éléments, ${formatBytes(l.sumOf { it.size })}")
            }
            if (r.folders.isNotEmpty()) {
                appendLine("Dossiers les plus lourds :")
                r.folders.take(8).forEach { appendLine("- ${it.path} : ${formatBytes(it.size)}") }
            }
        }
        val top = r.junk.filter { it.size > 0 }.take(15)
            .map { FoundFile(it.path, it.size, it.modifiedMs, it.isDir) }
        return Result(cap(t), top)
    }

    private fun listDir(a: JSONObject): Result {
        val d = resolve(a.optString("path")) ?: return Result("Chemin refusé ou introuvable.")
        if (!d.isDirectory) return Result("Ce n'est pas un dossier.")
        val limit = a.optInt("limit", 60).coerceIn(1, 150)
        val kids = (d.listFiles() ?: emptyArray()).sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
        val t = buildString {
            appendLine("${d.path} : ${kids.size} éléments")
            kids.take(limit).forEach {
                if (it.isDirectory) appendLine("📁 ${it.name}/") else appendLine("📄 ${it.name} (${formatBytes(it.length())}, ${fmtDate(it.lastModified())})")
            }
            if (kids.size > limit) appendLine("… et ${kids.size - limit} autres")
        }
        return Result(cap(t))
    }

    private fun search(a: JSONObject): Result {
        val dir = resolve(a.optString("folder")) ?: return Result("Dossier refusé ou introuvable.")
        val words = a.optString("query").lowercase().split(' ', '_', '-').filter { it.isNotBlank() }
        val ext = a.optString("extension").lowercase().trim().trimStart('.')
        val minB = (a.optDouble("min_size_mb", 0.0) * 1_000_000).toLong()
        val older = a.optInt("older_than_days", 0)
        val limit = a.optInt("limit", 30).coerceIn(1, 100)
        val cutoff = System.currentTimeMillis() - older * DAY
        val out = ArrayList<File>()
        var seen = 0
        var total = 0
        val seq = dir.walkTopDown().onEnter { it.path != androidDir }
        for (f in seq) {
            if (f == dir) continue
            if (++seen > 400_000) break
            val n = f.name.lowercase()
            if (words.isNotEmpty() && !words.all { n.contains(it) }) continue
            if (ext.isNotEmpty() && (f.isDirectory || f.extension.lowercase() != ext)) continue
            if (f.isFile && f.length() < minB) continue
            if (f.isDirectory && minB > 0) continue
            if (older > 0 && f.lastModified() > cutoff) continue
            total++
            if (out.size < limit) out += f
        }
        if (total == 0) return Result("Aucun résultat.")
        val t = buildString {
            appendLine("$total résultat(s), affichage de ${out.size} :")
            out.forEachIndexed { i, f ->
                appendLine("${i + 1}. ${f.path} (${if (f.isDirectory) "dossier" else formatBytes(f.length())}, ${fmtDate(f.lastModified())})")
            }
        }
        return Result(cap(t), out.map { found(it) })
    }

    private fun largeFiles(a: JSONObject): Result {
        val dir = resolve(a.optString("folder")) ?: return Result("Dossier refusé ou introuvable.")
        val minB = (a.optDouble("min_size_mb", 100.0) * 1_000_000).toLong()
        val limit = a.optInt("limit", 15).coerceIn(1, 50)
        val list = files(dir).filter { it.length() >= minB }.toList().sortedByDescending { it.length() }.take(limit)
        if (list.isEmpty()) return Result("Aucun fichier de cette taille.")
        val t = list.mapIndexed { i, f -> "${i + 1}. ${f.path} (${formatBytes(f.length())}, ${fmtDate(f.lastModified())})" }
            .joinToString("\n")
        return Result(cap(t), list.map { found(it) })
    }

    private fun folderSizes(a: JSONObject): Result {
        val d = resolve(a.optString("path")) ?: return Result("Chemin refusé ou introuvable.")
        val kids = d.listFiles() ?: return Result("Dossier illisible.")
        val sized = kids.filter { it.path != androidDir }.map { it to dirSize(it) }.sortedByDescending { it.second }.take(30)
        val t = sized.joinToString("\n") { (f, s) -> "${if (f.isDirectory) "📁" else "📄"} ${f.name} : ${formatBytes(s)}" }
        return Result(cap("Dans ${d.path} :\n$t"))
    }

    private fun quickHash(f: File): String {
        val md = MessageDigest.getInstance("SHA-1")
        RandomAccessFile(f, "r").use { r ->
            val buf = ByteArray(131_072)
            var n = r.read(buf)
            if (n > 0) md.update(buf, 0, n)
            if (f.length() > 262_144) {
                r.seek(f.length() - buf.size)
                n = r.read(buf)
                if (n > 0) md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) } + f.length()
    }

    private fun duplicates(a: JSONObject): Result {
        val dir = resolve(a.optString("folder")) ?: return Result("Dossier refusé ou introuvable.")
        val minB = a.optInt("min_size_kb", 100).coerceAtLeast(1) * 1000L
        val bySize = HashMap<Long, MutableList<File>>()
        var n = 0
        for (f in files(dir)) {
            if (++n > 300_000) break
            val s = f.length()
            if (s >= minB) bySize.getOrPut(s) { ArrayList() } += f
        }
        val groups = ArrayList<List<File>>()
        for (l in bySize.values) {
            if (l.size < 2) continue
            val byHash = l.groupBy { try { quickHash(it) } catch (e: Exception) { it.path } }
            byHash.values.filter { it.size > 1 }.forEach { groups += it.sortedBy { f -> f.lastModified() } }
        }
        if (groups.isEmpty()) return Result("Aucun doublon trouvé.")
        groups.sortByDescending { it[0].length() * (it.size - 1) }
        val wasted = groups.sumOf { it[0].length() * (it.size - 1) }
        val t = buildString {
            appendLine("${groups.size} groupes de doublons, ${formatBytes(wasted)} gaspillés (la copie la plus ancienne est listée en premier).")
            groups.take(12).forEachIndexed { i, g ->
                appendLine("Groupe ${i + 1} (${formatBytes(g[0].length())} × ${g.size}) :")
                g.take(4).forEach { appendLine("  - ${it.path}") }
            }
        }
        val extras = groups.take(20).flatMap { it.drop(1) }.take(40).map { found(it) }
        return Result(cap(t), extras)
    }

    private fun readText(a: JSONObject): Result {
        val f = resolve(a.optString("path")) ?: return Result("Chemin refusé ou introuvable.")
        if (!f.isFile) return Result("Ce n'est pas un fichier.")
        if (f.length() > 2_000_000) return Result("Fichier trop gros (${formatBytes(f.length())}).")
        val max = a.optInt("max_chars", 4000).coerceIn(200, 12_000)
        val bytes = f.inputStream().use { it.readBytes() }
        if (bytes.any { it.toInt() == 0 }) return Result("Fichier binaire : lecture impossible.")
        return Result(String(bytes, Charsets.UTF_8).take(max))
    }

    private fun createFolder(a: JSONObject): Result {
        val d = resolve(a.optString("path")) ?: return Result("Chemin refusé.")
        if (d.exists()) return Result(if (d.isDirectory) "Le dossier existe déjà : ${d.path}" else "Un fichier porte déjà ce nom.")
        return if (d.mkdirs()) Result("Dossier créé : ${d.path}", listOf(found(d))) else Result("Création impossible.")
    }

    private fun writeFile(a: JSONObject): Result {
        val f = resolve(a.optString("path")) ?: return Result("Chemin refusé.")
        if (f.isDirectory) return Result("Ce chemin est un dossier.")
        if (f.exists() && !a.optBoolean("overwrite", false)) return Result("Le fichier existe déjà. Redemande avec overwrite=true si l'utilisateur veut le remplacer.")
        val content = a.optString("content")
        if (content.length > 300_000) return Result("Contenu trop long.")
        f.parentFile?.mkdirs()
        f.writeText(content, Charsets.UTF_8)
        return Result("Fichier écrit : ${f.path} (${formatBytes(f.length())})", listOf(found(f)))
    }

    private fun isProtected(f: File): Boolean {
        if (f.path == rootPath) return true
        return f.parentFile?.path == rootPath && f.name in protectedTop
    }

    private fun deletePaths(a: JSONObject): Result {
        val arr = a.optJSONArray("paths") ?: return Result("Aucun chemin donné.")
        var ok = 0
        var freed = 0L
        val errs = ArrayList<String>()
        for (i in 0 until arr.length()) {
            val raw = arr.optString(i)
            val f = resolve(raw)
            when {
                f == null -> errs += "$raw : refusé"
                !f.exists() -> errs += "$raw : introuvable"
                isProtected(f) -> errs += "$raw : dossier système protégé"
                else -> {
                    val s = dirSize(f)
                    if (if (f.isDirectory) f.deleteRecursively() else f.delete()) { ok++; freed += s } else errs += "$raw : échec"
                }
            }
        }
        return Result("$ok supprimé(s), ${formatBytes(freed)} libérés." + (if (errs.isNotEmpty()) "\nProblèmes : " + errs.joinToString("; ") else ""), freed = freed)
    }

    private fun movePath(a: JSONObject): Result {
        val src = resolve(a.optString("from")) ?: return Result("Source refusée.")
        var dst = resolve(a.optString("to")) ?: return Result("Destination refusée.")
        if (!src.exists()) return Result("Source introuvable.")
        if (isProtected(src)) return Result("Dossier protégé.")
        if (dst.isDirectory) dst = File(dst, src.name)
        if (dst.exists()) return Result("La destination existe déjà : ${dst.path}")
        dst.parentFile?.mkdirs()
        if (!src.renameTo(dst)) {
            if (src.isDirectory) src.copyRecursively(dst) else src.copyTo(dst)
            if (src.isDirectory) src.deleteRecursively() else src.delete()
        }
        return Result("Déplacé vers ${dst.path}", listOf(found(dst)))
    }

    private fun renamePath(a: JSONObject): Result {
        val src = resolve(a.optString("path")) ?: return Result("Chemin refusé.")
        val nn = a.optString("new_name").trim()
        if (nn.isEmpty() || nn.contains('/') || nn.contains('\\')) return Result("Nouveau nom invalide.")
        if (isProtected(src)) return Result("Dossier protégé.")
        val dst = File(src.parentFile, nn)
        if (dst.exists()) return Result("Ce nom existe déjà.")
        return if (src.renameTo(dst)) Result("Renommé : ${dst.path}", listOf(found(dst))) else Result("Échec du renommage.")
    }

    private fun cleanJunk(a: JSONObject): Result {
        val types = typesOf(a).toSet()
        val items = OtherScanner.scanJunk().junk.filter { it.type in types }
        val done = OtherScanner.delete(items)
        val freed = done.sumOf { it.size }
        return Result("${done.size} éléments supprimés, ${formatBytes(freed)} libérés.", freed = freed)
    }

    /** Suppression directe depuis la carte de résultats (déjà confirmée par l'utilisateur). */
    fun deleteFound(paths: List<String>): Result {
        val arr = JSONArray()
        paths.forEach { arr.put(it) }
        return deletePaths(JSONObject().put("paths", arr))
    }
}
