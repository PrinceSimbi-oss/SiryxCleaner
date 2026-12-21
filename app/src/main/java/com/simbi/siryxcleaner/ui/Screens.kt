@file:OptIn(ExperimentalMaterial3Api::class)

package com.simbi.siryxcleaner.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.Settings
import android.os.storage.StorageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.simbi.siryxcleaner.MainViewModel
import com.simbi.siryxcleaner.Screen
import com.simbi.siryxcleaner.data.AppEntry
import com.simbi.siryxcleaner.data.MediaItem
import com.simbi.siryxcleaner.data.WaFile
import com.simbi.siryxcleaner.data.formatAgo
import com.simbi.siryxcleaner.data.formatBytes
import com.simbi.siryxcleaner.service.AutoCleaner
import kotlin.math.roundToInt

class Actions(
    val askAllFiles: () -> Unit,
    val askMedia: () -> Unit,
    val askNotif: () -> Unit,
    val pickWa: () -> Unit,
    val deleteMedia: (Set<Uri>) -> Unit
)

@Composable
fun SiryxApp(vm: MainViewModel) {
    val ctx = LocalContext.current

    val mediaLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { vm.refreshState() }
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { vm.refreshState() }
    val treeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> if (uri != null) vm.saveWaTree(uri) }

    var pending by remember { mutableStateOf<Set<Uri>>(emptySet()) }
    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) vm.onMediaDeleted(pending)
        pending = emptySet()
    }

    val actions = Actions(
        askAllFiles = {
            val i = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${ctx.packageName}")
            )
            try { ctx.startActivity(i) } catch (e: Exception) {
                ctx.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        },
        askMedia = {
            mediaLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_MEDIA_IMAGES,
                    Manifest.permission.READ_MEDIA_VIDEO,
                    Manifest.permission.READ_MEDIA_AUDIO
                )
            )
        },
        askNotif = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
        pickWa = {
            val initial = DocumentsContract.buildDocumentUri(
                "com.android.externalstorage.documents", "primary:Android/media"
            )
            treeLauncher.launch(initial)
        },
        deleteMedia = { uris ->
            if (uris.isNotEmpty()) {
                pending = uris
                val pi = MediaStore.createDeleteRequest(ctx.contentResolver, uris.toList())
                deleteLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
            }
        }
    )

    BackHandler(enabled = vm.screen != Screen.HOME) { vm.screen = Screen.HOME }

    LaunchedEffect(vm.message) {
        vm.message?.let {
            Toast.makeText(ctx, it, Toast.LENGTH_LONG).show()
            vm.message = null
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (vm.screen) {
            Screen.HOME -> HomeScreen(vm, actions)
            Screen.OTHER -> OtherScreen(vm, actions)
            Screen.ABOUT -> AboutScreen(vm)
            Screen.CACHE -> CacheScreen(vm)
            Screen.LARGE -> MediaListScreen(
                "Gros fichiers", "Photos, vidéos et audios de plus de 50 Mo, du plus lourd au plus léger.",
                vm.large, vm, actions
            )
            Screen.SHOTS -> MediaListScreen(
                "Captures d'écran", "Toutes tes captures d'écran, de la plus ancienne à la plus récente.",
                vm.shots, vm, actions
            )
            Screen.DUPS -> DupScreen(vm, actions)
            Screen.WA -> WaScreen(vm, actions)
            Screen.UNUSED -> UnusedScreen(vm)
        }
    }
}

// ---------------------------------------------------------------- ACCUEIL

@Composable
private fun HomeScreen(vm: MainViewModel, a: Actions) {
    val ctx = LocalContext.current
    val apps = vm.apps
    val cacheTotal = apps?.sumOf { it.cache } ?: 0L

    LazyColumn(
        Modifier.fillMaxSize().systemBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Hero(vm) }
        item { StatsRow(vm) }

        if (!(vm.hasMedia && vm.hasUsage && vm.hasNotif && vm.hasAllFiles)) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Autorisations", fontWeight = FontWeight.SemiBold)
                        if (!vm.hasMedia) PermRow("Photos, vidéos, audios", "Autoriser") { a.askMedia() }
                        if (!vm.hasUsage) PermRow("Accès à l'utilisation (cache des applis)", "Ouvrir") {
                            ctx.startActivity(
                                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
                            )
                        }
                        if (!vm.hasAllFiles) PermRow("Accès à tous les fichiers (analyse « Autres »)", "Activer") { a.askAllFiles() }
                        if (!vm.hasNotif) PermRow("Notifications (rappels)", "Autoriser") { a.askNotif() }
                    }
                }
            }
        }

        item {
            val b = vm.breakdown
            ToolCard(
                "🔍", "Analyse « Autres »",
                when {
                    b == null -> "Découvre ce qui remplit vraiment ton stockage"
                    else -> "${formatBytes(b.unexplained)} inexpliqués · appuie pour nettoyer"
                },
                accent = Cyan, badge = "NOUVEAU"
            ) { vm.open(Screen.OTHER) }
        }
        item {
            ToolCard(
                "🧹", "Cache des applications",
                when {
                    !vm.hasUsage -> "Autorisation requise pour mesurer"
                    apps == null -> "Appuie pour analyser"
                    else -> "${formatBytes(cacheTotal)} dans ${apps.count { it.cache > 0 }} applis"
                },
                accent = Mint
            ) { vm.open(Screen.CACHE) }
        }
        item {
            ToolCard(
                "💬", "WhatsApp",
                when {
                    vm.waTree == null -> "Choisir le dossier WhatsApp"
                    vm.wa == null -> "Appuie pour analyser"
                    else -> "${formatBytes(vm.wa.orEmpty().sumOf { it.bytes })} de médias"
                },
                accent = Mint
            ) { vm.open(Screen.WA) }
        }
        item {
            ToolCard(
                "👯", "Doublons",
                when {
                    !vm.hasMedia -> "Autorisation requise"
                    vm.dups == null -> "Appuie pour analyser"
                    else -> "${vm.dups.orEmpty().size} groupes · ${formatBytes(vm.dups.orEmpty().sumOf { it.wasted })} gaspillés"
                },
                accent = Violet
            ) { vm.open(Screen.DUPS) }
        }
        item {
            ToolCard(
                "📸", "Captures d'écran",
                when {
                    !vm.hasMedia -> "Autorisation requise"
                    vm.shots == null -> "Appuie pour analyser"
                    else -> "${vm.shots.orEmpty().size} captures · ${formatBytes(vm.shots.orEmpty().sumOf { it.size })}"
                },
                accent = Amber
            ) { vm.open(Screen.SHOTS) }
        }
        item {
            ToolCard(
                "📦", "Gros fichiers",
                when {
                    !vm.hasMedia -> "Autorisation requise"
                    vm.large == null -> "Appuie pour analyser"
                    else -> "${vm.large.orEmpty().size} fichiers · ${formatBytes(vm.large.orEmpty().sumOf { it.size })}"
                },
                accent = Rose
            ) { vm.open(Screen.LARGE) }
        }
        item {
            ToolCard(
                "📱", "Applications inutilisées",
                when {
                    !vm.hasUsage -> "Autorisation requise"
                    apps == null -> "Appuie pour analyser"
                    else -> "${vm.unused.size} applis non ouvertes depuis 30 jours"
                },
                accent = Cyan
            ) { vm.open(Screen.UNUSED) }
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Rappel de nettoyage", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Une notification (tous les 3 jours) si le stockage dépasse 80 %.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = vm.reminder, onCheckedChange = { on ->
                        if (on && !vm.hasNotif) a.askNotif()
                        vm.updateReminder(on)
                    })
                }
            }
        }
        item {
            OutlinedButton(onClick = { vm.cleanOwnCache() }, modifier = Modifier.fillMaxWidth()) {
                Text("Vider le cache de SiryxCleaner")
            }
        }
        item { SignatureFooter(onClick = { vm.screen = Screen.ABOUT }) }
    }
}

@Composable
private fun Hero(vm: MainViewModel) {
    val f by animateFloatAsState(vm.storage.usedFraction, tween(900), label = "ring")
    val haloTransition = rememberInfiniteTransition(label = "storage-halo")
    val haloAlpha by haloTransition.animateFloat(
        initialValue = 0.12f,
        targetValue = 0.30f,
        animationSpec = infiniteRepeatable(tween(2200), repeatMode = RepeatMode.Reverse),
        label = "storage-halo-alpha"
    )
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "SiryxCleaner",
                    style = MaterialTheme.typography.headlineMedium.copy(brush = BrandBrush),
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    "par Prince Simbi",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = { vm.screen = Screen.ABOUT }) { Text("À propos") }
        }
        Spacer(Modifier.height(16.dp))
        Box(Modifier.size(250.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(250.dp)
                    .background(
                        Brush.radialGradient(
                            listOf(Cyan.copy(alpha = haloAlpha), Violet.copy(alpha = haloAlpha * 0.35f), Color.Transparent)
                        ),
                        CircleShape
                    )
            )
            Ring(f, Modifier.size(230.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "${(vm.storage.usedFraction * 100).roundToInt()} %",
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "${formatBytes(vm.storage.used)} / ${formatBytes(vm.storage.total)}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Text(
            "${formatBytes(vm.storage.free)} libres · ${vm.storage.source}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        if (vm.busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
        }
        Button(
            onClick = { vm.scanAll() },
            enabled = !vm.busy,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth().height(58.dp)
        ) {
            Text(if (vm.busy) vm.status else "Analyser mon téléphone", fontWeight = FontWeight.Bold)
        }
        val rec = vm.reclaimable
        if (rec > 0) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Estimation des éléments potentiellement récupérables : ${formatBytes(rec)}",
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun StatsRow(vm: MainViewModel) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StatCard(
            "Mémoire vive", "${formatBytes(vm.ram.used)} / ${formatBytes(vm.ram.total)}",
            Modifier.weight(1f)
        )
        StatCard(
            "Batterie",
            "${vm.battery.percent} %" + (if (vm.battery.charging) " ⚡" else "") +
                " · ${String.format("%.1f", vm.battery.tempC)} °C",
            Modifier.weight(1f)
        )
    }
}

@Composable
private fun StatCard(title: String, value: String, modifier: Modifier) {
    GlassCard(modifier) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun PermRow(label: String, button: String, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = onClick) { Text(button) }
    }
}

// ---------------------------------------------------------------- CACHE

private fun requestAndroidCacheCleanup(context: Context, onUnavailable: () -> Unit) {
    val intent = Intent(StorageManager.ACTION_CLEAR_APP_CACHE)
    try {
        if (intent.resolveActivity(context.packageManager) == null) onUnavailable()
        else context.startActivity(intent)
    } catch (_: Exception) {
        onUnavailable()
    }
}

@Composable
private fun CacheScreen(vm: MainViewModel) {
    val ctx = LocalContext.current
    var showA11y by remember { mutableStateOf(false) }
    if (showA11y) A11yHelpDialog { showA11y = false }

    DetailScaffold("Cache des applications", { vm.screen = Screen.HOME }) { pad ->
        val apps = vm.apps
        when {
            !vm.hasUsage -> Column(
                Modifier.fillMaxSize().padding(pad).padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Mesure détaillée indisponible", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Text(
                    "Sans accès à l'utilisation, SiryxCleaner ne peut pas lire les statistiques par application. Tu peux quand même demander à Android de proposer le nettoyage global des caches.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        requestAndroidCacheCleanup(ctx) {
                            vm.message = "Le nettoyage système n'est pas disponible sur cet appareil. Ouvre les réglages de chaque application pour vider son cache."
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) { Text("Demander à Android de libérer les caches") }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        ctx.startActivity(
                            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Autoriser la mesure par application") }
            }
            apps == null -> Loading(pad)
            else -> {
                val list = apps.filter { it.cache > 0 }.sortedByDescending { it.cache }
                val candidates = list.filter { it.cache >= 2L * 1024 * 1024 }.take(30)
                LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    formatBytes(list.sumOf { it.cache }),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text("de cache dans ${list.size} applications", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "Cette mesure est une estimation du cache déclaré par les applications; Android peut en avoir déjà libéré une partie.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = {
                                        requestAndroidCacheCleanup(ctx) {
                                            vm.message = "Le nettoyage global n'est pas disponible. Ouvre les réglages d'une application ci-dessous."
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().height(52.dp)
                                ) { Text("Demander à Android de libérer les caches") }
                                Text(
                                    "Android décide ce qui peut être supprimé et peut demander ta confirmation. Aucun effacement ciblé d'une autre appli n'est possible sans intervention système.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.outline
                                )
                                if (AutoCleaner.phase == AutoCleaner.Phase.IDLE) {
                                    Text(
                                        "Mode facultatif avec Accessibilité : automatisation des réglages application par application " +
                                            "(${candidates.size} applis candidates, estimation ${formatBytes(candidates.sumOf { it.cache })}). " +
                                            "Selon la marque et la version Android, certains écrans peuvent ne pas être reconnus.",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    if (AutoCleaner.runCount > 0) {
                                        Text(
                                            "Dernier passage · estimation préalable des caches ciblés : ${formatBytes(AutoCleaner.freedBytes)} (non mesurée après suppression)",
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            if (!vm.hasA11y) {
                                                showA11y = true
                                            } else if (!AutoCleaner.start(candidates)) {
                                                vm.message = "Service pas prêt : désactive puis réactive SiryxCleaner dans Accessibilité."
                                            }
                                        },
                                        enabled = candidates.isNotEmpty(),
                                        modifier = Modifier.fillMaxWidth().height(52.dp)
                                    ) { Text(if (vm.hasA11y) "Nettoyer en 1 clic" else "Activer le nettoyage 1 clic") }
                                } else {
                                    Text("En cours… ${AutoCleaner.done}/${AutoCleaner.total} · ${AutoCleaner.currentLabel}")
                                    LinearProgressIndicator(
                                        progress = { AutoCleaner.done.toFloat() / maxOf(1, AutoCleaner.total) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedButton(onClick = { AutoCleaner.abort() }) { Text("Arrêter") }
                                }
                            }
                        }
                    }
                    items(list, key = { it.pkg }) { app ->
                        AppRow(
                            app = app,
                            sub = "Appuie pour ouvrir ses réglages",
                            right = { Text(formatBytes(app.cache), fontWeight = FontWeight.SemiBold) }
                        ) {
                            ctx.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.pkg}"))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppRow(app: AppEntry, sub: String, right: @Composable () -> Unit, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(app.pkg, 42.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        right()
    }
}

// ---------------------------------------------------------------- FICHIERS

@Composable
private fun MediaRow(item: MediaItem, checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Thumb(item.uri, Modifier.size(56.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            Text(
                "${formatBytes(item.size)} · ${formatAgo(item.modifiedSec * 1000)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Checkbox(checked = checked, onCheckedChange = { onToggle() })
    }
}

@Composable
private fun MediaListScreen(
    title: String,
    hint: String,
    data: List<MediaItem>?,
    vm: MainViewModel,
    a: Actions
) {
    var sel by remember { mutableStateOf(setOf<Uri>()) }
    val list = data.orEmpty()
    LaunchedEffect(data) {
        val keep = list.map { it.uri }.toSet()
        sel = sel.filter { it in keep }.toSet()
    }
    val selBytes = list.filter { it.uri in sel }.sumOf { it.size }

    DetailScaffold(
        title, { vm.screen = Screen.HOME },
        bottomBar = {
            if (sel.isNotEmpty()) {
                BottomAction("Supprimer ${sel.size} élément(s) · ${formatBytes(selBytes)}") { a.deleteMedia(sel) }
            }
        }
    ) { pad ->
        when {
            !vm.hasMedia -> InfoPanel(
                pad, "Autorisation requise",
                "SiryxCleaner doit pouvoir lister tes photos, vidéos et audios. Rien ne quitte ton téléphone.",
                "Autoriser"
            ) { a.askMedia() }
            data == null -> Loading(pad)
            list.isEmpty() -> EmptyState(pad, "Rien à nettoyer ici 🎉")
            else -> LazyColumn(Modifier.padding(pad)) {
                item {
                    Column(Modifier.padding(16.dp)) {
                        Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row {
                            TextButton(onClick = { sel = list.map { it.uri }.toSet() }) { Text("Tout sélectionner") }
                            TextButton(onClick = { sel = emptySet() }) { Text("Aucun") }
                        }
                    }
                }
                items(list, key = { it.uri.toString() }) { m ->
                    MediaRow(m, m.uri in sel) { sel = if (m.uri in sel) sel - m.uri else sel + m.uri }
                }
            }
        }
    }
}

@Composable
private fun DupScreen(vm: MainViewModel, a: Actions) {
    var sel by remember { mutableStateOf(setOf<Uri>()) }
    val groups = vm.dups
    val all = groups.orEmpty().flatMap { it.items }
    LaunchedEffect(groups) {
        val keep = all.map { it.uri }.toSet()
        sel = sel.filter { it in keep }.toSet()
    }
    val bytes = all.filter { it.uri in sel }.sumOf { it.size }

    DetailScaffold(
        "Doublons", { vm.screen = Screen.HOME },
        bottomBar = {
            if (sel.isNotEmpty()) {
                BottomAction("Supprimer ${sel.size} copie(s) · ${formatBytes(bytes)}") { a.deleteMedia(sel) }
            }
        }
    ) { pad ->
        when {
            !vm.hasMedia -> InfoPanel(
                pad, "Autorisation requise",
                "SiryxCleaner doit pouvoir lister tes photos et vidéos pour trouver les copies identiques.",
                "Autoriser"
            ) { a.askMedia() }
            groups == null -> Loading(pad, "Recherche des doublons… ça peut prendre quelques minutes")
            groups.isEmpty() -> EmptyState(pad, "Aucun doublon trouvé 🎉")
            else -> LazyColumn(Modifier.padding(pad)) {
                item {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Photos et vidéos strictement identiques. La sélection intelligente garde " +
                                "l'exemplaire le plus ancien de chaque groupe.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = {
                            sel = groups.flatMap { g -> g.items.drop(1).map { it.uri } }.toSet()
                        }) { Text("Sélection intelligente") }
                    }
                }
                groups.forEachIndexed { gi, g ->
                    item(key = "h$gi") {
                        Text(
                            "Groupe ${gi + 1} · ${g.items.size} copies · ${formatBytes(g.wasted)} gaspillés",
                            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    items(g.items, key = { it.uri.toString() }) { m ->
                        MediaRow(m, m.uri in sel) { sel = if (m.uri in sel) sel - m.uri else sel + m.uri }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- APPS INUTILISÉES

@Composable
private fun UnusedScreen(vm: MainViewModel) {
    val ctx = LocalContext.current
    DetailScaffold("Applications inutilisées", { vm.screen = Screen.HOME }) { pad ->
        val unused = vm.unused
        when {
            !vm.hasUsage -> InfoPanel(
                pad, "Accès à l'utilisation requis",
                "Cette autorisation permet de savoir quand chaque appli a été ouverte pour la dernière fois.",
                "Ouvrir les réglages"
            ) {
                ctx.startActivity(
                    Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
                )
            }
            vm.apps == null -> Loading(pad)
            unused.isEmpty() -> EmptyState(pad, "Toutes tes applis sont utilisées 🎉")
            else -> LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(16.dp)) {
                item {
                    Text(
                        "Applis non ouvertes depuis plus de 30 jours, de la plus lourde à la plus légère. " +
                            "Une appli installée récemment peut y figurer : vérifie avant de désinstaller.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                items(unused, key = { it.pkg }) { app ->
                    AppRow(
                        app = app,
                        sub = "${formatBytes(app.total)} · ${formatAgo(app.lastUsedMs)}",
                        right = {
                            TextButton(onClick = {
                                ctx.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.pkg}")))
                            }) { Text("Désinstaller", color = MaterialTheme.colorScheme.error) }
                        }
                    ) {}
                }
            }
        }
    }
}

// ---------------------------------------------------------------- WHATSAPP

@Composable
private fun WaScreen(vm: MainViewModel, a: Actions) {
    var days by remember { mutableIntStateOf(30) }
    var picked by remember { mutableStateOf(setOf<String>()) }
    var confirm by remember { mutableStateOf<List<WaFile>?>(null) }
    val cutoff = System.currentTimeMillis() - days * 86_400_000L
    val cats = vm.wa

    confirm?.let { files ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Supprimer définitivement ?") },
            text = {
                Text(
                    "${files.size} fichiers (${formatBytes(files.sumOf { it.size })}) seront effacés du téléphone, " +
                        "sans corbeille. Ceux que tu as envoyés (dossier Sent) sont conservés. " +
                        "Si une photo n'est sauvegardée nulle part ailleurs, elle sera perdue."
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
        "WhatsApp", { vm.screen = Screen.HOME },
        bottomBar = {
            val files = cats.orEmpty()
                .filter { it.name in picked }
                .flatMap { c -> c.files.filter { it.modifiedMs < cutoff } }
            if (files.isNotEmpty()) {
                BottomAction("Supprimer ${files.size} fichiers · ${formatBytes(files.sumOf { it.size })}") {
                    confirm = files
                }
            }
        }
    ) { pad ->
        when {
            vm.waTree == null -> InfoPanel(
                pad, "Autoriser le dossier WhatsApp",
                "Depuis Android 11, une appli ne peut lire les médias de WhatsApp que si tu lui donnes le dossier. " +
                    "Dans l'écran qui s'ouvre : ouvre « Android », puis « media », puis appuie sur « Utiliser ce dossier ».",
                "Choisir le dossier"
            ) { a.pickWa() }
            cats == null -> Loading(pad)
            cats.isEmpty() -> InfoPanel(
                pad, "Aucun média WhatsApp trouvé",
                "Vérifie que tu as bien choisi le dossier « Android/media ».",
                "Choisir à nouveau"
            ) { a.pickWa() }
            else -> LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Coche les catégories à nettoyer. Seuls les fichiers reçus plus anciens que la durée choisie sont supprimés.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(7, 30, 90).forEach { d ->
                                FilterChip(
                                    selected = days == d,
                                    onClick = { days = d },
                                    label = { Text("+ de $d jours") }
                                )
                            }
                        }
                    }
                }
                items(cats, key = { it.name }) { c ->
                    val old = c.files.filter { it.modifiedMs < cutoff }
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.clickable {
                                picked = if (c.name in picked) picked - c.name else picked + c.name
                            }.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(c.name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${formatBytes(old.sumOf { it.size })} à supprimer (${old.size} fichiers) · total ${formatBytes(c.bytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Checkbox(
                                checked = c.name in picked,
                                onCheckedChange = {
                                    picked = if (c.name in picked) picked - c.name else picked + c.name
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
