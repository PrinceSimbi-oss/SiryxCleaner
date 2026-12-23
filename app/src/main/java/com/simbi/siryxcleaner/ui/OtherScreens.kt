@file:OptIn(ExperimentalMaterial3Api::class)

package com.simbi.siryxcleaner.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.simbi.siryxcleaner.BuildConfig
import com.simbi.siryxcleaner.MainViewModel
import com.simbi.siryxcleaner.Screen
import com.simbi.siryxcleaner.data.JunkItem
import com.simbi.siryxcleaner.data.JunkType
import com.simbi.siryxcleaner.data.ResidualDir
import com.simbi.siryxcleaner.data.formatBytes

/**
 * SiryxCleaner — © Prince Simbi
 * Écran « Autres » : montre ce qui occupe vraiment l'espace et permet de le supprimer.
 */
private data class Slice(val name: String, val bytes: Long, val color: Color)

@Composable
fun OtherScreen(vm: MainViewModel, a: Actions) {
    var selJunk by remember { mutableStateOf<Set<String>?>(null) }
    var selResidual by remember { mutableStateOf(setOf<String>()) }
    var confirm by remember { mutableStateOf<Pair<List<JunkItem>, List<ResidualDir>>?>(null) }

    val b = vm.breakdown
    val report = vm.other
    val residual = vm.residual.orEmpty()

    // Par défaut on coche uniquement ce qui est sans risque
    val picked: Set<String> = selJunk ?: report?.junk
        ?.filter { it.type.safeByDefault }?.map { it.path }?.toSet().orEmpty()

    val chosenJunk = report?.junk.orEmpty().filter { it.path in picked }
    val chosenRes = residual.filter { it.docId in selResidual }
    val totalChosen = chosenJunk.sumOf { it.size } + chosenRes.sumOf { it.size }

    confirm?.let { (junk, res) ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Supprimer définitivement ?") },
            text = {
                Text(
                    "${junk.size + res.size} éléments (${formatBytes(junk.sumOf { it.size } + res.sumOf { it.size })}) " +
                        "seront effacés sans corbeille. Vérifie surtout les installateurs APK, les archives " +
                        "et les vieux téléchargements : ce sont tes fichiers personnels."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (junk.isNotEmpty()) vm.deleteJunk(junk)
                    if (res.isNotEmpty()) vm.deleteResidual(res)
                    selJunk = null
                    selResidual = emptySet()
                    confirm = null
                }) { Text("Supprimer", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Annuler") } }
        )
    }

    DetailScaffold(
        "Analyse « Autres »", { vm.screen = Screen.HOME },
        bottomBar = {
            // v3.4 : options toujours visibles, même avant toute sélection
            Surface(color = MaterialTheme.colorScheme.background, tonalElevation = 3.dp) {
                Column(
                    Modifier.fillMaxWidth().navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = {
                            selJunk = report?.junk?.map { it.path }?.toSet()
                            selResidual = residual.map { it.docId }.toSet()
                        }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) { Text("Tout") }
                        TextButton(onClick = { selJunk = emptySet(); selResidual = emptySet() },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) { Text("Aucun") }
                        TextButton(onClick = {
                            val allJ = report?.junk?.map { it.path }?.toSet().orEmpty()
                            selJunk = (allJ - picked) + (picked intersect allJ)
                            val allR = residual.map { it.docId }.toSet()
                            selResidual = (allR - selResidual) + (selResidual intersect allR)
                        }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) { Text("Inverser") }
                        Spacer(Modifier.weight(1f))
                        Text("${chosenJunk.size + chosenRes.size} sélectionné(s)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary)
                    }
                    Button(
                        onClick = { confirm = chosenJunk to chosenRes },
                        enabled = totalChosen > 0L,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = Color.Black
                        )
                    ) { Text(if (totalChosen == 0L) "Coche des éléments pour les supprimer"
                        else "Supprimer ${formatBytes(totalChosen)}", fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    ) { pad ->
        if (b == null) {
            Loading(pad, "Calcul de la répartition du stockage…")
            return@DetailScaffold
        }
        LazyColumn(
            Modifier.padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ---- Répartition
            item {
                val slices = listOf(
                    Slice("Applications", b.apps, Violet),
                    Slice("Données d'applis", b.appData, Color(0xFF6366F1)),
                    Slice("Cache", b.cache, Mint),
                    Slice("Photos", b.images, Amber),
                    Slice("Vidéos", b.videos, Rose),
                    Slice("Audio", b.audio, Color(0xFFF472B6)),
                    Slice("Documents & fichiers", b.documents, Color(0xFF60A5FA)),
                    Slice("Autres / Système", b.unexplained, Cyan)
                ).filter { it.bytes > 0L }
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Répartition estimée de l'espace utilisé", fontWeight = FontWeight.Bold)
                        val chartSlices = slices.filterNot { b.cacheIncludedInFree && it.name == "Cache" }
                        StackedBar(chartSlices.map { (it.bytes.toFloat() / maxOf(1L, b.used)) to it.color })
                        slices.forEach { sl ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).clip(CircleShape).background(sl.color))
                                Spacer(Modifier.width(10.dp))
                                Text(sl.name, Modifier.weight(1f))
                                Text(formatBytes(sl.bytes), fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (b.cacheIncludedInFree) {
                            Text(
                                "Le cache est mesuré séparément; Android le considère déjà comme récupérable dans sa mesure de libre.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            // ---- Explication honnête
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (b.overlap > 0L) "Recouvrement estimé : ${formatBytes(b.overlap)}"
                            else "Non attribué : ${formatBytes(b.unexplained)}",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (b.overlap > 0L) {
                                "Les catégories relevées dépassent la mesure globale. Des compteurs du système peuvent se recouper ou " +
                                    "être mis à jour à des moments différents : ne les additionne pas et ne considère pas cet écart " +
                                    "comme un volume supprimable."
                            } else {
                                "Cette valeur est un résidu d'estimation, pas une liste de fichiers supprimables. Elle peut inclure " +
                                    "Android, ses mises à jour, des données privées, les autres profils et les métadonnées du stockage."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            if (b.externalStatsAvailable && b.packagesSkipped == 0) {
                                "Mesure basée sur les statistiques Android du volume et des applications (${b.packagesScanned} applis)."
                            } else {
                                "Inventaire partiel : ${b.packagesScanned} applis mesurées, ${b.packagesSkipped} ignorées; les statistiques système complètes du stockage partagé ne sont pas disponibles."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }
            // ---- Accès fichiers requis
            if (!vm.hasAllFiles) {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Débloquer le nettoyage en profondeur", fontWeight = FontWeight.Bold)
                            Text(
                                "Pour retrouver les fichiers cachés et temporaires, Android demande l'accès à tous les fichiers. " +
                                    "L'analyse reste sur ton téléphone.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { a.askAllFiles() },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().height(50.dp)
                            ) { Text("Autoriser l'accès aux fichiers") }
                        }
                    }
                }
            } else if (report == null || vm.otherLoading) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Recherche des fichiers inutiles…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                }
            } else {
                // ---- Fichiers inutiles par catégorie
                val junkByType = report.junk.groupBy { it.type }
                JunkType.values().forEach { t ->
                    val list = junkByType[t].orEmpty()
                    if (list.isEmpty()) return@forEach
                    item(key = "t_${t.name}") {
                        val allChecked = list.all { it.path in picked }
                        GlassCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Row(
                                    Modifier.fillMaxWidth().clickable {
                                        selJunk = if (allChecked) picked - list.map { it.path }.toSet()
                                        else picked + list.map { it.path }
                                    },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(t.emoji, style = MaterialTheme.typography.titleLarge)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(t.label, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${list.size} éléments · ${formatBytes(list.sumOf { it.size })}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    // v3.4 : case en lecture seule (le parent gère le clic, une seule bascule)
                                    Checkbox(checked = allChecked, onCheckedChange = null)
                                }
                                Text(
                                    t.hint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                list.take(4).forEach { j ->
                                    Text(
                                        "• ${j.path.removePrefix("/storage/emulated/0/")}" +
                                            (if (j.size > 0) "  (${formatBytes(j.size)})" else ""),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.outline,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (list.size > 4) {
                                    Text(
                                        "… et ${list.size - 4} autres",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.outline
                                    )
                                }
                            }
                        }
                    }
                }
                if (report.junk.isEmpty()) {
                    item { Text("Aucun fichier inutile trouvé dans le stockage partagé 🎉", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                // ---- Dossiers les plus lourds
                if (report.folders.isNotEmpty()) {
                    item {
                        GlassCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Dossiers les plus lourds", fontWeight = FontWeight.Bold)
                                Text(
                                    "Pour savoir exactement où part ton espace (hors dossier Android, protégé par le système).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val max = report.folders.first().size.toFloat().coerceAtLeast(1f)
                                report.folders.take(12).forEach { f ->
                                    Column {
                                        Row {
                                            Text(f.path, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.bodyMedium)
                                            Text(formatBytes(f.size), fontWeight = FontWeight.SemiBold)
                                        }
                                        LinearProgressIndicator(
                                            progress = { f.size / max },
                                            modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            // ---- Résidus d'applis désinstallées
            if (residual.isNotEmpty()) {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("🧟 Restes d'applis désinstallées", fontWeight = FontWeight.Bold)
                            Text(
                                "Dossiers laissés dans Android/media par des applis qui ne sont plus installées.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            residual.forEach { r ->
                                Row(
                                    Modifier.fillMaxWidth().clickable {
                                        selResidual = if (r.docId in selResidual) selResidual - r.docId else selResidual + r.docId
                                    },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(r.pkg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(formatBytes(r.size), style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    // v3.4 : case en lecture seule (la ligne gère le clic, une seule bascule)
                                    Checkbox(checked = r.docId in selResidual, onCheckedChange = null)
                                }
                            }
                        }
                    }
                }
            } else if (vm.waTree == null) {
                item {
                    OutlinedButton(onClick = { a.pickWa() }, modifier = Modifier.fillMaxWidth()) {
                        Text("Chercher aussi les restes d'applis (choisir Android/media)")
                    }
                }
            }
            // ---- Suite : le cache des applis
            item {
                GlassCard(Modifier.fillMaxWidth(), onClick = { vm.open(Screen.CACHE) }) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Cache des applications : ${formatBytes(b.cache)}", fontWeight = FontWeight.SemiBold)
                            Text("Vide-le en 1 clic pour récupérer encore plus d'espace.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("›", style = MaterialTheme.typography.headlineSmall)
                    }
                }
            }
            item {
                OutlinedButton(onClick = { vm.rescanOther() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Relancer l'analyse")
                }
            }
        }
    }
}

// ---------------------------------------------------------------- À PROPOS

@Composable
fun AboutScreen(vm: MainViewModel) {
    DetailScaffold("À propos", { vm.screen = Screen.HOME }) { pad ->
        LazyColumn(
            Modifier.padding(pad),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Box(
                    Modifier.size(96.dp).clip(RoundedCornerShape(30.dp)).background(BrandBrush),
                    contentAlignment = Alignment.Center
                ) { Text("S", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.ExtraBold, color = Color.White) }
            }
            item {
                Text(
                    "SiryxCleaner",
                    style = MaterialTheme.typography.headlineLarge.copy(brush = BrandBrush),
                    fontWeight = FontWeight.ExtraBold
                )
            }
            item { Text("Version ${BuildConfig.VERSION_NAME}", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Créateur", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Prince Simbi", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Conçue et développée par Prince Simbi.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        // Portfolio du créateur (correctif v3.1, point 4)
                        val ctx = LocalContext.current
                        Spacer(Modifier.height(14.dp))
                        Text(
                            "🌐 Portfolio de Prince Simbi",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "https://princesimbi.vercel.app",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.primary,
                                textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline
                            ),
                            modifier = Modifier.clickable {
                                try {
                                    ctx.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://princesimbi.vercel.app"))
                                    )
                                } catch (_: Exception) { /* aucun navigateur disponible */ }
                            }
                        )
                        Text(
                            "Appuie pour ouvrir le portfolio dans ton navigateur.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item {
                Text(
                    "Le nettoyage reste 100 % sur ton téléphone. Seul l'agent IA, si tu l'utilises, envoie tes messages et les noms de fichiers nécessaires à l'API que tu as choisie.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item { SignatureFooter() }
        }
    }
}
