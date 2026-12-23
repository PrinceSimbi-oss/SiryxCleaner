@file:OptIn(ExperimentalMaterial3Api::class)

package com.simbi.siryxcleaner.ui

import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.simbi.siryxcleaner.MainViewModel
import com.simbi.siryxcleaner.Screen
import com.simbi.siryxcleaner.data.WaFile
import com.simbi.siryxcleaner.data.formatAgo
import com.simbi.siryxcleaner.data.formatBytes

/** SiryxCleaner — © Prince Simbi · Écran « Médias des applis » (WhatsApp, Telegram, Instagram…) : filtres, tri, sélection fine, suppression. */
private enum class WaSort(val label: String) {
    SIZE("Plus lourds"), OLD("Plus anciens"), NEW("Plus récents")
}

private fun waEmoji(name: String): String = when {
    // Par appli (préfixe « App · Catégorie »)
    name.startsWith("WhatsApp") -> "💬"
    name.startsWith("Telegram") -> "✈️"
    name.startsWith("Instagram") -> "📸"
    name.startsWith("TikTok") -> "🎵"
    name.startsWith("Messenger") -> "💬"
    name.startsWith("Facebook") -> "👍"
    name.startsWith("Snapchat") -> "👻"
    name.startsWith("Viber") -> "📞"
    name.startsWith("Signal") -> "🔒"
    name.startsWith("Discord") -> "🎮"
    // Par catégorie
    "Images" in name || "Image" in name -> "🖼️"
    "Vidéos" in name || "Vidéo" in name -> "🎬"
    "vocaux" in name -> "🎙️"
    "Audio" in name -> "🎵"
    "Document" in name -> "📄"
    "GIF" in name -> "🎞️"
    "Sticker" in name -> "😀"
    "Statut" in name -> "⭕"
    else -> "📁"
}

@Composable
fun WaScreen(vm: MainViewModel, a: Actions) {
    var days by remember { mutableIntStateOf(30) } // 0 = tout
    var sort by remember { mutableStateOf(WaSort.SIZE) }
    var includeSent by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf(setOf<String>()) }
    var expanded by remember { mutableStateOf<String?>(null) }
    var shown by remember { mutableIntStateOf(60) }
    var confirm by remember { mutableStateOf<List<WaFile>?>(null) }

    val cats = vm.wa
    val tree = vm.waTree
    val cutoff = if (days == 0) Long.MAX_VALUE else System.currentTimeMillis() - days * 86_400_000L

    fun visible(files: List<WaFile>): List<WaFile> =
        files.filter { (includeSent || !it.sent) && it.modifiedMs < cutoff }

    val allVisible = cats.orEmpty().flatMap { visible(it.files) }
    val selFiles = allVisible.filter { it.docId in picked }

    LaunchedEffect(cats) {
        val keep = cats.orEmpty().flatMap { c -> c.files.map { it.docId } }.toSet()
        picked = picked.filter { it in keep }.toSet()
    }

    confirm?.let { files ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Supprimer définitivement ?") },
            text = {
                Text(
                    "${files.size} fichiers (${formatBytes(files.sumOf { it.size })}) seront effacés du téléphone, " +
                        "sans corbeille." +
                        (if (files.any { it.sent }) "\nAttention : cela inclut des fichiers que tu as envoyés (Sent)." else "") +
                        "\nSi un média n'est sauvegardé nulle part ailleurs, il sera perdu."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteWa(files)
                    picked = emptySet()
                    confirm = null
                }) { Text("Supprimer", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Annuler") } }
        )
    }

    DetailScaffold(
        "Médias des applis", { vm.screen = Screen.HOME },
        bottomBar = {
            // v3.4 : dès qu'une case est cochée, les options s'affichent ici.
            // Avant, le bouton de suppression était masqué derrière la sélection
            // (et la sélection ne pouvait pas se faire : double bascule ligne+case).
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
                        TextButton(onClick = { picked = picked + allVisible.map { it.docId } },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) { Text("Tout") }
                        TextButton(onClick = { picked = emptySet() },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) { Text("Aucun") }
                        TextButton(onClick = {
                            val ids = allVisible.map { it.docId }.toSet()
                            picked = (picked - ids) + (ids - picked)
                        }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) { Text("Inverser") }
                        Spacer(Modifier.weight(1f))
                        Text(
                            "${selFiles.size} sélectionné(s)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Button(
                        onClick = { confirm = selFiles },
                        enabled = selFiles.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = Color.Black
                        )
                    ) {
                        Text(
                            if (selFiles.isEmpty()) "Coche des fichiers pour les supprimer"
                            else "Supprimer ${selFiles.size} fichiers · ${formatBytes(selFiles.sumOf { it.size })}",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    ) { pad ->
        when {
            tree == null -> InfoPanel(
                pad, "Autoriser le dossier des applis",
                "Depuis Android 11, une appli ne peut lire les médias des autres applis (WhatsApp, Telegram, Instagram…) que si tu lui donnes le dossier. " +
                    "Dans l'écran qui s'ouvre : ouvre « Android », puis « media », puis appuie sur « Utiliser ce dossier ».",
                "Choisir le dossier"
            ) { a.pickWa() }
            cats == null -> Loading(pad)
            cats.isEmpty() -> InfoPanel(
                pad, "Aucun média d'appli trouvé",
                "Vérifie que tu as bien choisi le dossier « Android/media » (celui qui contient les dossiers des applis : com.whatsapp, org.telegram.messenger…).",
                "Choisir à nouveau"
            ) { a.pickWa() }
            else -> LazyColumn(
                Modifier.padding(pad),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // ---- Résumé
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "${formatBytes(cats.sumOf { c -> c.files.filter { includeSent || !it.sent }.sumOf { it.size } })} de médias (toutes applis)",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Filtre actuel : ${allVisible.size} fichiers · ${formatBytes(allVisible.sumOf { it.size })}" +
                                    " · sélection : ${selFiles.size}",
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
                // ---- Filtres
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Ancienneté", style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0 to "Tout", 7 to "+ 7 jours", 30 to "+ 30 jours", 90 to "+ 90 jours", 180 to "+ 6 mois")
                                .forEach { (d, l) ->
                                    FilterChip(selected = days == d, onClick = { days = d }, label = { Text(l) })
                                }
                        }
                        Text("Trier les fichiers par", style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WaSort.values().forEach { s ->
                                FilterChip(selected = sort == s, onClick = { sort = s }, label = { Text(s.label) })
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Inclure mes envois (dossier Sent)", fontWeight = FontWeight.Medium)
                                Text(
                                    "Désactivé par défaut pour ne pas effacer ce que tu as envoyé.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = includeSent, onCheckedChange = { includeSent = it })
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { picked = picked + allVisible.map { it.docId } }) { Text("Tout sélectionner") }
                            TextButton(onClick = { picked = emptySet() }) { Text("Aucun") }
                            TextButton(onClick = {
                                val ids = allVisible.map { it.docId }.toSet()
                                picked = (picked - ids) + (ids - picked)
                            }) { Text("Inverser") }
                            TextButton(onClick = { a.pickWa() }) { Text("Autre dossier") }
                        }
                    }
                }
                // ---- Catégories
                items(cats, key = { it.name }) { c ->
                    val vis = visible(c.files)
                    val isOpen = expanded == c.name
                    val sorted = when (sort) {
                        WaSort.SIZE -> vis.sortedByDescending { it.size }
                        WaSort.OLD -> vis.sortedBy { it.modifiedMs }
                        WaSort.NEW -> vis.sortedByDescending { it.modifiedMs }
                    }
                    GlassCard(Modifier.fillMaxWidth().animateItem()) {
                        Column(Modifier.animateContentSize()) {
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    expanded = if (isOpen) null else c.name
                                    shown = 60
                                }.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(waEmoji(c.name), style = MaterialTheme.typography.headlineSmall)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(c.name, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${vis.size} fichiers · ${formatBytes(vis.sumOf { it.size })} · total ${formatBytes(c.bytes)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                // v3.4 : onCheckedChange=null → la case ne fait que refléter
                                // l'état ; le clic est géré UNE seule fois par le parent.
                                Checkbox(
                                    checked = vis.isNotEmpty() && vis.all { it.docId in picked },
                                    onCheckedChange = null,
                                    enabled = vis.isNotEmpty()
                                )
                                Icon(
                                    if (isOpen) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = if (isOpen) "Réduire" else "Voir les fichiers"
                                )
                            }
                            AnimatedVisibility(visible = isOpen) {
                                Column(Modifier.padding(bottom = 8.dp)) {
                                    if (sorted.isEmpty()) {
                                        Text(
                                            "Aucun fichier avec ce filtre.",
                                            Modifier.padding(16.dp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    sorted.take(shown).forEach { f ->
                                        WaFileRow(tree, f, f.docId in picked) {
                                            picked = if (f.docId in picked) picked - f.docId else picked + f.docId
                                        }
                                    }
                                    if (sorted.size > shown) {
                                        OutlinedButton(
                                            onClick = { shown += 60 },
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                                        ) { Text("Afficher 60 de plus (${sorted.size - shown} restants)") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WaFileRow(tree: Uri, f: WaFile, checked: Boolean, onToggle: () -> Unit) {
    val uri = DocumentsContract.buildDocumentUriUsingTree(tree, f.docId)
    // v3.4 : un seul gestionnaire de clic (la ligne). Avant, la Checkbox avait son
    // propre onCheckedChange qui rappelait onToggle() : ligne + case basculaient
    // deux fois → la case ne se cochait jamais. La case est donc en lecture seule
    // (onCheckedChange=null) et reflète l'état ; la ligne cochée est surlignée.
    Row(
        Modifier.fillMaxWidth()
            .background(if (checked) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onToggle).padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Thumb(uri, Modifier.size(48.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                f.name.ifBlank { f.docId.substringAfterLast('/') },
                maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium
            )
            Text(
                "${formatBytes(f.size)} · ${formatAgo(f.modifiedMs)}" + (if (f.sent) " · envoyé" else ""),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Checkbox(checked = checked, onCheckedChange = null)
    }
}
