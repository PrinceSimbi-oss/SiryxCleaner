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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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

    BackHandler(enabled = vm.screen != Screen.HOME) {
        vm.screen = if (vm.screen == Screen.AGENT_SETTINGS) vm.agentSettingsBack else Screen.HOME
    }

    LaunchedEffect(vm.message) {
        vm.message?.let {
            Toast.makeText(ctx, it, Toast.LENGTH_LONG).show()
            vm.message = null
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        AnimatedContent(
            targetState = vm.screen,
            transitionSpec = {
                if (targetState == Screen.HOME) {
                    (fadeIn(tween(260)) + slideInHorizontally(tween(300)) { -it / 8 }) togetherWith
                        (fadeOut(tween(180)) + slideOutHorizontally(tween(300)) { it / 8 })
                } else {
                    (fadeIn(tween(300)) + slideInHorizontally(tween(320)) { it / 8 }) togetherWith
                        (fadeOut(tween(180)) + slideOutHorizontally(tween(320)) { -it / 8 })
                }
            },
            label = "nav"
        ) { screen ->
            when (screen) {
                Screen.HOME -> HomeScreen(vm, actions)
                Screen.RECLAIM -> ReclaimScreen(vm)
                Screen.OTHER -> OtherScreen(vm, actions)
                Screen.ABOUT -> AboutScreen(vm)
                Screen.AGENT -> AgentScreen(vm)
                Screen.AGENT_SETTINGS -> AgentSettingsScreen(vm)
                Screen.SETTINGS -> SettingsScreen(vm, actions)
                Screen.CACHE -> CacheScreen(vm)
                Screen.LARGE -> MediaListScreen(
                    "Gros fichiers", "Photos, vidéos et audios de plus de ${vm.largeMb} Mo.",
                    vm.large, vm, actions
                )
                Screen.SHOTS -> MediaListScreen(
                    "Captures d'écran", "Toutes tes captures d'écran.",
                    vm.shots, vm, actions
                )
                Screen.DUPS -> DupScreen(vm, actions)
                Screen.WA -> WaScreen(vm, actions)
                Screen.UNUSED -> UnusedScreen(vm)
            }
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
            Reveal(0) {
                ToolCard(
                    "✨", "Agent IA",
                    if (vm.agentCfg.apiKey.isBlank()) "Discute avec ton téléphone · ajoute ta clé API"
                    else "Demande-lui de chercher, ranger, nettoyer, créer des fichiers",
                    accent = Violet, badge = "IA"
                ) { vm.open(Screen.AGENT) }
            }
        }
        item {
            val b = vm.breakdown
            ToolCardX(
                "🔍", "Analyse « Autres »",
                when {
                    b == null -> "Découvre ce qui remplit vraiment ton stockage"
                    else -> "${formatBytes(b.unexplained)} inexpliqués · appuie pour nettoyer"
                },
                accent = Cyan, badge = "NOUVEAU"
            ) { vm.open(Screen.OTHER) }
        }
        item {
            ToolCardX(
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
            ToolCardX(
                "💬", "Médias des applis",
                when {
                    vm.waTree == null -> "WhatsApp, Telegram, Instagram… · choisir le dossier"
                    vm.wa == null -> "Appuie pour analyser"
                    else -> "${formatBytes(vm.wa.orEmpty().sumOf { it.bytes })} de médias · toutes applis"
                },
                accent = Mint
            ) { vm.open(Screen.WA) }
        }
        item {
            ToolCardX(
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
            ToolCardX(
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
            ToolCardX(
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
            ToolCardX(
                "📱", "Applications inutilisées",
                when {
                    !vm.hasUsage -> "Autorisation requise"
                    apps == null -> "Appuie pour analyser"
                    else -> "${vm.unused.size} applis non ouvertes depuis ${vm.unusedDays} jours"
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
                            "Notification les jours et à l'heure choisis si le stockage dépasse 80 %.",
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
private fun ToolCardX(
    emoji: String,
    title: String,
    subtitle: String,
    accent: Color = Violet,
    badge: String? = null,
    onClick: () -> Unit
) {
    val order = listOf(
        "Analyse « Autres »", "Cache des applications", "WhatsApp", "Doublons",
        "Captures d'écran", "Gros fichiers", "Applications inutilisées"
    )
    Reveal(order.indexOf(title) + 1) { ToolCard(emoji, title, subtitle, accent, badge, onClick) }
}

@Composable
private fun Hero(vm: MainViewModel) {
    val f by animateFloatAsState(vm.storage.usedFraction, tween(900), label = "ring")
    val pct by animateIntAsState((vm.storage.usedFraction * 100).roundToInt(), tween(900), label = "pct")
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
            TextButton(onClick = { vm.screen = Screen.SETTINGS }) { Text("⚙️ Réglages") }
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
                        "$pct %",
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
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = { vm.open(Screen.RECLAIM) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) { Text("Récupérer de l'espace") }
        }
    }
}

@Composable
private fun ReclaimScreen(vm: MainViewModel) {
    val cutoff = System.currentTimeMillis() - 30L * 86_400_000L
    val cacheBytes = vm.apps.orEmpty().sumOf { it.cache }
    val duplicateBytes = vm.dups.orEmpty().sumOf { it.wasted }
    val oldMediaBytes = vm.wa.orEmpty().sumOf { c ->
        c.files.filter { !it.sent && it.modifiedMs < cutoff }.sumOf { it.size }
    }

    DetailScaffold("Récupérer de l'espace", { vm.screen = Screen.HOME }) { pad ->
        LazyColumn(
            Modifier.padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Choisis ce que tu veux libérer", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "L'estimation n'est pas une suppression. Sélectionne et confirme les fichiers personnels avant de les supprimer. Android peut déjà avoir libéré une partie des caches.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text("Estimation affichée : ${formatBytes(vm.reclaimable)}", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            item {
                ReclaimActionCard(
                    "🧹", "Caches des applications", cacheBytes,
                    "Vérifier les caches puis lancer le nettoyage 1 clic ou le faire appli par appli."
                ) { vm.open(Screen.CACHE) }
            }
            item {
                ReclaimActionCard(
                    "👯", "Copies de fichiers identiques", duplicateBytes,
                    "Choisir les copies à supprimer. Les éléments restent sous ton contrôle."
                ) { vm.open(Screen.DUPS) }
            }
            item {
                ReclaimActionCard(
                    "💬", "Anciens médias d'applications", oldMediaBytes,
                    "Examiner les médias anciens (plus de 30 jours), puis sélectionner ceux à supprimer."
                ) { vm.open(Screen.WA) }
            }
        }
    }
}

@Composable
private fun ReclaimActionCard(emoji: String, title: String, bytes: Long, description: String, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("$emoji  $title", fontWeight = FontWeight.SemiBold)
            Text("Estimation : ${formatBytes(bytes)}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Ouvrir les éléments →", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold)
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

/**
 * Correctif v3.1 (point 5) : demande à Android de libérer les caches.
 * L'ancien code lançait ACTION_CLEAR_APP_CACHE sans rien d'autre : sur la plupart des
 * téléphones cet intent n'a pas d'écran système à ouvrir, donc « rien ne se passait ».
 * Ici on ouvre le vrai écran système « Nettoyage du cache » (ACTION_CLEAR_APP_CACHE via
 * StorageManager.ACTION_CLEAR_APP_CACHE) et, si le téléphone n'en a pas, on bascule sur
 * les infos de SiryxCleaner puis on explique le repli par appli. Le bouton fait donc
 * TOUJOURS quelque chose de visible.
 */
private fun requestAndroidCacheCleanup(context: Context, onUnavailable: () -> Unit) {
    // 1) Écran système de nettoyage global des caches (quand le constructeur le fournit)
    val sys = Intent(StorageManager.ACTION_CLEAR_APP_CACHE).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        if (sys.resolveActivity(context.packageManager) != null) {
            context.startActivity(sys)
            return
        }
    } catch (_: Exception) { /* on tente le repli ci-dessous */ }

    // 2) Repli : infos de SiryxCleaner (prouve que le bouton réagit) + message clair
    try {
        val infos = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        context.startActivity(infos)
    } catch (_: Exception) { /* rien d'autre à ouvrir */ }
    onUnavailable()
}

// Ancienne version conservée en référence (ne plus utiliser) :
private fun requestAndroidCacheCleanupLegacy(context: Context, onUnavailable: () -> Unit) {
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
                        // v3.5 : ce bouton doit TOUJOURS avoir un effet visible.
                        // - Accessibilité active mais pas de mesure par appli : on nettoie quand même
                        //   le cache de SiryxCleaner lui-même (visible immédiatement) et on guide
                        //   vers l'autorisation de mesure pour débloquer le nettoyage par appli.
                        // - Accessibilité inactive : on tente l'écran système global ; s'il n'existe
                        //   pas (cas de la plupart des téléphones), on ouvre le dialogue guidé
                        //   d'activation au lieu d'un écran vide qui ne faisait « rien ».
                        when {
                            vm.hasA11y -> {
                                vm.cleanOwnCache()
                                vm.message = "Cache de SiryxCleaner vidé. Autorise la mesure par application ci-dessous pour vider aussi le cache des autres applis (nettoyage 1 clic)."
                            }
                            else -> {
                                // v3.6 : SURTOUT pas d'écran système global (inexistant sur la
                                // plupart des téléphones : c'était le « rien ne se passe »).
                                // On vide le cache de SiryxCleaner (effet immédiat visible)
                                // et on ouvre TOUT DE SUITE le guide d'activation.
                                vm.cleanOwnCache()
                                vm.message = "Android n'a pas d'écran « vider tous les caches ». SiryxCleaner a vidé son propre cache. Pour les autres applis, suis le guide ci-dessous (une seule fois)."
                                showA11y = true
                            }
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
                                // v3.4 : ce bouton doit VRAIMENT nettoyer.
                                // - Accessibilité active → parcours appli par appli (AutoCleaner) qui
                                //   appuie sur « Vider le cache » dans les réglages de chaque appli.
                                // - Sinon → écran système global s'il existe, sinon parcours guidé
                                //   (activation accessibilité) au lieu d'un écran vide.
                                Button(
                                    onClick = {
                                        when {
                                            vm.hasA11y && AutoCleaner.service != null && candidates.isNotEmpty() -> {
                                                if (!AutoCleaner.start(candidates)) {
                                                    vm.message = "Nettoyage déjà en cours."
                                                }
                                            }
                                            vm.hasA11y -> {
                                                vm.message = "Service pas prêt : désactive puis réactive SiryxCleaner dans Accessibilité, puis réessaie."
                                            }
                                            else -> {
                                                // v3.6 : guide immédiat, aucun écran système fantôme.
                                                vm.cleanOwnCache()
                                                vm.message = "Pour vider le cache de toutes les applis, active le nettoyage 1 clic : suis le guide (une seule fois, ~30 secondes)."
                                                showA11y = true
                                            }
                                        }
                                    },
                                    enabled = AutoCleaner.phase == AutoCleaner.Phase.IDLE,
                                    modifier = Modifier.fillMaxWidth().height(52.dp)
                                ) { Text(if (vm.hasA11y) "Vider le cache des applications" else "Activer le nettoyage du cache (1 clic)") }
                                Text(
                                    if (vm.hasA11y)
                                        "Le nettoyage ouvre les réglages de chaque appli et appuie sur « Vider le cache » (jamais « Vider les données »). Tu peux arrêter à tout moment."
                                    else
                                        "Important : Android n'a aucun écran « vider tous les caches » pour une appli normale — c'est pour ça que l'ancien bouton ne faisait rien. Pour nettoyer vraiment, active le nettoyage 1 clic (accessibilité) ci-dessous : SiryxCleaner le fera appli par appli.",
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
                                            when {
                                                !vm.hasA11y -> showA11y = true
                                                candidates.isEmpty() -> vm.message = "Aucune appli avec un cache d'au moins 2 Mo pour le moment."
                                                AutoCleaner.service == null -> vm.message = "Service pas prêt : désactive puis réactive SiryxCleaner dans Accessibilité."
                                                !AutoCleaner.start(candidates) -> vm.message = "Le nettoyage est déjà en cours."
                                            }
                                        },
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
                            sub = "Appuie : réglages de l'appli → Stockage → « Vider le cache »",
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
    // v3.4 : un seul gestionnaire de clic (la ligne) ; case en lecture seule.
    // Avant, ligne + case basculaient deux fois → impossible de cocher.
    Row(
        Modifier.fillMaxWidth()
            .background(if (checked) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onToggle).padding(horizontal = 16.dp, vertical = 8.dp),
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
        Checkbox(checked = checked, onCheckedChange = null)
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
    var sort by remember { mutableIntStateOf(0) }
    val base = data.orEmpty()
    val list = when (sort) {
        0 -> base.sortedByDescending { it.size }
        1 -> base.sortedBy { it.modifiedSec }
        2 -> base.sortedByDescending { it.modifiedSec }
        else -> base.sortedBy { it.name.lowercase() }
    }
    LaunchedEffect(data) {
        val keep = list.map { it.uri }.toSet()
        sel = sel.filter { it in keep }.toSet()
    }
    val selBytes = list.filter { it.uri in sel }.sumOf { it.size }

    DetailScaffold(
        title, { vm.screen = Screen.HOME },
        bottomBar = {
            // v3.4 : options toujours visibles (avant : le bouton n'apparaissait que
            // si la sélection fonctionnait, ce qui ne se voyait jamais avec le bug de cases)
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
                        TextButton(onClick = { sel = list.map { it.uri }.toSet() },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) { Text("Tout") }
                        TextButton(onClick = { sel = emptySet() },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) { Text("Aucun") }
                        TextButton(onClick = {
                            val all = list.map { it.uri }.toSet()
                            sel = (all - sel) + (sel - all)
                        }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) { Text("Inverser") }
                        Spacer(Modifier.weight(1f))
                        Text("${sel.size} sélectionné(s)", style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary)
                    }
                    Button(
                        onClick = { a.deleteMedia(sel) },
                        enabled = sel.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = Color.Black
                        )
                    ) { Text(if (sel.isEmpty()) "Coche des éléments pour les supprimer"
                        else "Supprimer ${sel.size} élément(s) · ${formatBytes(selBytes)}", fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    ) { pad ->
        when {
            !vm.hasMedia -> InfoPanel(
                pad, "Autorisation requise",
                "SiryxCleaner doit pouvoir lister tes photos, vidéos et audios. L'analyse reste sur ton téléphone.",
                "Autoriser"
            ) { a.askMedia() }
            data == null -> Loading(pad)
            list.isEmpty() -> EmptyState(pad, "Rien à nettoyer ici 🎉")
            else -> LazyColumn(Modifier.padding(pad)) {
                item {
                    Column(Modifier.padding(16.dp)) {
                        Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Plus lourds", "Plus anciens", "Plus récents", "Nom A→Z").forEachIndexed { i, l ->
                                FilterChip(selected = sort == i, onClick = { sort = i }, label = { Text(l) })
                            }
                        }
                        Text(
                            "${list.size} éléments · ${formatBytes(list.sumOf { it.size })} · ${sel.size} sélectionné(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Row {
                            TextButton(onClick = { sel = list.map { it.uri }.toSet() }) { Text("Tout sélectionner") }
                            TextButton(onClick = { sel = emptySet() }) { Text("Aucun") }
                            TextButton(onClick = {
                                val all = list.map { it.uri }.toSet()
                                sel = (all - sel) + (sel - all)
                            }) { Text("Inverser") }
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
                        "Applis non ouvertes depuis plus de ${vm.unusedDays} jours, de la plus lourde à la plus légère. " +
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
