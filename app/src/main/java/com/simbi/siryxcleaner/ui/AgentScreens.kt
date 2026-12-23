@file:OptIn(ExperimentalMaterial3Api::class)

package com.simbi.siryxcleaner.ui

import android.app.TimePickerDialog
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.Settings
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.simbi.siryxcleaner.BuildConfig
import com.simbi.siryxcleaner.MainViewModel
import com.simbi.siryxcleaner.Screen
import com.simbi.siryxcleaner.data.AgentSettings
import com.simbi.siryxcleaner.data.ChatMsg
import com.simbi.siryxcleaner.data.ChatRole
import com.simbi.siryxcleaner.data.FoundFile
import com.simbi.siryxcleaner.data.formatAgo
import com.simbi.siryxcleaner.data.formatBytes

/** Décode un data URI JPEG (Base64) en vignette affichable. */
@Composable
private fun rememberDataUriBitmap(dataUri: String): androidx.compose.ui.graphics.ImageBitmap? {
    return remember(dataUri) {
        runCatching {
            val b64 = dataUri.substringAfter(',', "")
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
}

/** SiryxCleaner — © Prince Simbi · Agent IA, réglages de l'agent et réglages généraux. */

private fun md(text: String): AnnotatedString = buildAnnotatedString {
    text.split("**").forEachIndexed { i, part ->
        if (i % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(part) } else append(part)
    }
}

private fun openFolder(ctx: Context, path: String, isDir: Boolean) {
    val base = "/storage/emulated/0/"
    val rel = path.removePrefix(base).let { if (isDir) it else it.substringBeforeLast('/', "") }
    try {
        val uri = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:$rel")
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, DocumentsContract.Document.MIME_TYPE_DIR)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (e: Exception) {
        Toast.makeText(ctx, "Ouvre ton gestionnaire de fichiers : $rel", Toast.LENGTH_LONG).show()
    }
}

@Composable
private fun Appear(content: @Composable () -> Unit) {
    val st = remember { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = st,
        enter = fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 4 }
    ) { content() }
}

@Composable
private fun TypingDots() {
    val t = rememberInfiniteTransition(label = "dots")
    Row(Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp)) {
        repeat(3) { i ->
            val alpha by t.animateFloat(
                0.25f, 1f,
                infiniteRepeatable(tween(600, delayMillis = i * 160), RepeatMode.Reverse),
                label = "d$i"
            )
            Box(Modifier.padding(3.dp).size(8.dp).clip(CircleShape).background(Cyan.copy(alpha = alpha)))
        }
    }
}

// ---------------------------------------------------------------- AGENT

@Composable
fun AgentScreen(vm: MainViewModel) {
    val ctx = LocalContext.current
    var input by remember { mutableStateOf("") }
    var deleteAsk by remember { mutableStateOf<ChatMsg?>(null) }
    val listState = rememberLazyListState()
    val msgs = vm.chat

    // ---- v3.2 : vocal (micro → Whisper → texte dans le champ) et image jointe (vision)
    // Le texte transcrit arrive dans vm.draft : on le synchronise dans le champ de saisie,
    // l'utilisateur peut le modifier PUIS appuyer sur Envoyer (rien ne part tout seul).
    LaunchedEffect(vm.draft) {
        if (vm.draft.isNotBlank()) {
            input = if (input.isBlank()) vm.draft else input.trimEnd() + " " + vm.draft
            vm.draft = ""
        }
    }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.toggleRecording()
        else Toast.makeText(ctx, "Autorise le micro pour dicter un vocal.", Toast.LENGTH_LONG).show()
    }
    val imageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.attachImage(uri)
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        if (bmp != null) {
            // Appareil photo : on encode directement la vignette capturée en data URI JPEG
            val bytes = java.io.ByteArrayOutputStream().also { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 82, it) }.toByteArray()
            val uri = "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
            vm.pendingImage = com.simbi.siryxcleaner.data.AttachedImage(uri, "photo")
            vm.message = "🖼️ Photo jointe : écris ton message puis appuie sur Envoyer."
        }
    }
    var showAttach by remember { mutableStateOf(false) }

    // Hauteur du clavier : on suit son ouverture/fermeture pour rester collé au dernier message.
    val imeBottom = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current)

    LaunchedEffect(msgs.size, vm.agentBusy, imeBottom) {
        if (msgs.isNotEmpty()) {
            runCatching { listState.animateScrollToItem(msgs.size) }
        }
    }

    deleteAsk?.let { m ->
        val paths = m.selected.toList()
        val bytes = m.files.filter { it.path in paths }.sumOf { it.size }
        AlertDialog(
            onDismissRequest = { deleteAsk = null },
            title = { Text("Supprimer définitivement ?") },
            text = { Text("${paths.size} élément(s) (${formatBytes(bytes)}) seront effacés sans corbeille.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteFound(paths)
                    m.selected.clear()
                    deleteAsk = null
                }) { Text("Supprimer", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleteAsk = null }) { Text("Annuler") } }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Agent IA", fontWeight = FontWeight.SemiBold)
                        Text(
                            vm.agentCfg.model,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { vm.screen = Screen.HOME }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour")
                    }
                },
                actions = {
                    IconButton(onClick = { vm.newChat() }) { Icon(Icons.Rounded.Refresh, contentDescription = "Nouvelle discussion") }
                    IconButton(onClick = { vm.agentSettingsBack = Screen.AGENT; vm.screen = Screen.AGENT_SETTINGS }) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Réglages de l'agent")
                    }
                    Text(
                        "${vm.promptsUsedToday}/${MainViewModel.DAILY_PROMPT_LIMIT}",
                        modifier = Modifier.padding(horizontal = 6.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                        color = if (vm.promptsUsedToday >= MainViewModel.DAILY_PROMPT_LIMIT)
                            MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background, tonalElevation = 3.dp) {
                Column(Modifier.fillMaxWidth().imePadding()) {
                    // Aperçu de l'image jointe (v3.2) : vignette + nom + bouton retirer
                    vm.pendingImage?.let { img ->
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val bmp = rememberDataUriBitmap(img.dataUri)
                            if (bmp != null) {
                                Image(bmp, contentDescription = img.label,
                                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)),
                                    contentScale = ContentScale.Crop)
                            } else {
                                Box(Modifier.size(56.dp).clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center) { Text("🖼️") }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(img.label, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    fontWeight = FontWeight.Medium)
                                Text("Sera analysée par le modèle vision à l'envoi.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { vm.clearPendingImage() }) { Text("Retirer") }
                        }
                    }
                    // État vocal / transcription (v3.2)
                    if (vm.recording || vm.transcribing) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (vm.transcribing) {
                                CircularProgressIndicator(Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Transcription du vocal (Whisper)…",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                Text("🔴 Enregistrement… parle maintenant, puis réappuie sur le micro.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    // ---- v3.3 : UNE SEULE FRAME bordée, pleine largeur horizontale.
                    // En haut à gauche (dans la frame) : boutons + (image) et micro, en vraies
                    // icônes Material. En dessous : champ sans bordure interne + Envoyer à droite.
                    Column(
                        Modifier.fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        AnimatedVisibility(visible = showAttach,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()) {
                            Row(Modifier.fillMaxWidth().padding(bottom = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { showAttach = false; imageLauncher.launch("image/*") },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                                    Icon(Icons.Rounded.Image, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Galerie", fontSize = 13.sp)
                                }
                                OutlinedButton(onClick = { showAttach = false; cameraLauncher.launch(null) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                                    Icon(Icons.Rounded.PhotoCamera, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Photo", fontSize = 13.sp)
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { showAttach = !showAttach }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Rounded.Add, contentDescription = "Joindre une image", Modifier.size(22.dp))
                            }
                            IconButton(onClick = {
                                if (vm.transcribing) return@IconButton
                                if (vm.recording) vm.toggleRecording()
                                else {
                                    val g = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                    if (g) vm.toggleRecording() else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }, modifier = Modifier.size(36.dp)) {
                                if (vm.transcribing) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                else Icon(if (vm.recording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                    contentDescription = if (vm.recording) "Arrêter et transcrire" else "Dicter un vocal",
                                    tint = if (vm.recording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(22.dp))
                            }
                            if (vm.recording) Text("Enregistrement… réappuie sur le micro pour transcrire",
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                            TextField(value = input, onValueChange = { input = it },
                                modifier = Modifier.weight(1f),
                                placeholder = { Text(if (vm.recording) "Parle…" else "Écris ton message…", fontSize = 14.sp) },
                                textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                maxLines = 4,
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    disabledContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent))
                            Box(Modifier.size(40.dp).clip(CircleShape).background(BrandBrush).clickable {
                                if (vm.agentBusy) vm.stopAgent()
                                else if (input.isNotBlank() || vm.pendingImage != null) { vm.askAgent(input); input = "" }
                            }, contentAlignment = Alignment.Center) {
                                Icon(if (vm.agentBusy) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = if (vm.agentBusy) "Arrêter" else "Envoyer",
                                    tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    ) { pad ->
        // On consomme les insets clavier/istème ici : Scaffold les a déjà comptés dans « pad »,
        // les réappliquer en plus créerait un double décalage (vide au-dessus du clavier).
        val contentMod = Modifier.consumeWindowInsets(pad)
        if (msgs.isEmpty()) {
            AgentIntro(contentMod.padding(pad), vm)
        } else {
            LazyColumn(
                contentMod.padding(pad).fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(count = msgs.size) { i ->
                    Appear { Bubble(msgs[i], ctx) { deleteAsk = it } }
                }
                if (vm.agentBusy) item { TypingDots() }
            }
        }
    }
}

@Composable
private fun AgentIntro(modifier: Modifier, vm: MainViewModel) {
    val ideas = listOf(
        "📊 Qu'est-ce qui prend le plus de place sur mon téléphone ?",
        "🧹 Fais-moi un grand ménage sûr",
        "🔎 Trouve mes factures en PDF",
        "👯 Trouve mes doublons dans Téléchargements",
        "📦 Quels sont mes plus gros fichiers ?",
        "📂 Crée un dossier Projets avec un fichier notes.txt"
    )
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Box(
                Modifier.size(84.dp).clip(RoundedCornerShape(28.dp)).background(BrandBrush),
                contentAlignment = Alignment.Center
            ) { Text("✨", style = MaterialTheme.typography.displaySmall) }
        }
        item {
            Text(
                "Agent IA SiryxCleaner",
                style = MaterialTheme.typography.headlineSmall.copy(brush = BrandBrush),
                fontWeight = FontWeight.ExtraBold
            )
        }
        item {
            Text(
                "Dis-lui ce que tu veux en français : il cherche, analyse, crée des dossiers et des fichiers, " +
                    "et nettoie. Toute suppression ou déplacement te demande ton accord.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        }
        if (vm.agentCfg.apiKey.isBlank()) {
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Première étape : ta clé API", fontWeight = FontWeight.Bold)
                        Text(
                            "Colle ta clé API : le reste se règle tout seul.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { vm.agentSettingsBack = Screen.AGENT; vm.screen = Screen.AGENT_SETTINGS },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) { Text("Ajouter ma clé API") }
                    }
                }
            }
        }
        items(ideas) { idea ->
            GlassCard(Modifier.fillMaxWidth(), onClick = { vm.askAgent(idea.drop(2).trim()) }) {
                Text(idea, Modifier.padding(16.dp), fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun Bubble(m: ChatMsg, ctx: Context, onAskDelete: (ChatMsg) -> Unit) {
    val clip = LocalClipboardManager.current
    when (m.role) {
        ChatRole.USER -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Box(
                Modifier.widthIn(max = 300.dp)
                    .clip(RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp))
                    .background(Brush.linearGradient(listOf(Violet, Color(0xFF5B8CFF))))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Column {
                    // Image jointe (v3.2) : vignette au-dessus du message
                    m.images.forEach { img ->
                        val bmp = rememberDataUriBitmap(img.dataUri)
                        if (bmp != null) {
                            Image(bmp, contentDescription = img.label,
                                modifier = Modifier.widthIn(max = 260.dp).height(180.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop)
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                    if (m.text.isNotBlank()) Text(m.text, color = Color.White)
                }
            }
        }
        ChatRole.AGENT -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(BrandBrush),
                contentAlignment = Alignment.Center
            ) { Text("✨", style = MaterialTheme.typography.labelLarge) }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.widthIn(max = 320.dp)
                    .clip(RoundedCornerShape(6.dp, 20.dp, 20.dp, 20.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) { SelectionContainer { Text(md(m.text)) } }
        }
        ChatRole.STEP -> Text(
            m.text,
            Modifier.padding(start = 38.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        ChatRole.ERROR -> GlassCard(Modifier.fillMaxWidth()) {
            Text(
                "⚠️ ${m.text}",
                Modifier.padding(14.dp),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }
        ChatRole.CONFIRM -> {
            val pa = m.pending
            if (pa != null) GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("⚠️ ${pa.title}", fontWeight = FontWeight.Bold, color = Amber)
                    pa.details.forEach {
                        Text(
                            it, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                    }
                    when (pa.decision) {
                        null -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = { pa.decide(false) }, modifier = Modifier.weight(1f)) { Text("Refuser") }
                            Button(
                                onClick = { pa.decide(true) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = Color.Black
                                )
                            ) { Text("Autoriser", fontWeight = FontWeight.Bold) }
                        }
                        true -> Text("✅ Autorisé", color = Mint, fontWeight = FontWeight.SemiBold)
                        false -> Text("❌ Refusé", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        ChatRole.RESULT -> GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(vertical = 12.dp)) {
                Text(
                    "📋 ${m.text} · coche pour sélectionner",
                    Modifier.padding(horizontal = 16.dp),
                    fontWeight = FontWeight.SemiBold
                )
                m.files.take(30).forEach { f -> FoundRow(m, f, ctx) { clip.setText(AnnotatedString(f.path)) } }
                if (m.files.size > 30) {
                    Text("… et ${m.files.size - 30} autres", Modifier.padding(horizontal = 16.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        m.selected.clear()
                        m.selected.addAll(m.files.take(30).map { it.path })
                    }) { Text("Tout cocher") }
                    TextButton(onClick = { m.selected.clear() }) { Text("Aucun") }
                    Spacer(Modifier.weight(1f))
                    if (m.selected.isNotEmpty()) {
                        Button(
                            onClick = { onAskDelete(m) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = Color.Black
                            )
                        ) { Text("Supprimer (${m.selected.size})") }
                    }
                }
            }
        }
    }
}

@Composable
private fun FoundRow(m: ChatMsg, f: FoundFile, ctx: Context, onCopy: () -> Unit) {
    val on = f.path in m.selected
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(
            Modifier.fillMaxWidth().clickable { if (on) m.selected.remove(f.path) else m.selected.add(f.path) },
            verticalAlignment = Alignment.CenterVertically
        ) {
            // v3.4 : case en lecture seule, la ligne gère le clic (une seule bascule)
            Checkbox(checked = on, onCheckedChange = null)
            Column(Modifier.weight(1f)) {
                Text(
                    (if (f.isDir) "📁 " else "") + f.path.substringAfterLast('/'),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium
                )
                Text(
                    f.path.removePrefix("/storage/emulated/0/"),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
                Text(
                    (if (f.isDir) "dossier" else formatBytes(f.size)) + " · " + formatAgo(f.modifiedMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Row(Modifier.padding(start = 40.dp)) {
            TextButton(onClick = onCopy, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Copier le chemin") }
            TextButton(onClick = { openFolder(ctx, f.path, f.isDir) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text("Voir le dossier")
            }
        }
    }
}

// ---------------------------------------------------------------- RÉGLAGES DE L'AGENT

@Composable
fun AgentSettingsScreen(vm: MainViewModel) {
    var key by remember { mutableStateOf("") }
    var advanced by remember { mutableStateOf(false) }
    var audioModel by remember { mutableStateOf(vm.agentCfg.audioModel) }
    var visionModel by remember { mutableStateOf(vm.agentCfg.visionModel) }
    val hasKey = vm.agentCfg.apiKey.isNotBlank()
    val usesBundledKey = BuildConfig.BUNDLED_GROQ_API_KEY.isNotBlank() &&
        vm.agentCfg.apiKey == BuildConfig.BUNDLED_GROQ_API_KEY

    DetailScaffold("Agent IA", { vm.screen = vm.agentSettingsBack }) { pad ->
        LazyColumn(
            Modifier.padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    when {
                        usesBundledKey -> "Agent IA préconfiguré ✅"
                        hasKey -> "Ta clé API est enregistrée ✅"
                        else -> "Colle ta clé API"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            item {
                Text(
                    if (usesBundledKey) "L'agent Groq est prêt, sans configuration. Tu peux saisir ta propre clé ci-dessous pour remplacer celle de cette version."
                    else "SiryxCleaner reconnaît ton fournisseur (Grok ou Groq), choisit le bon modèle et vérifie que la clé marche.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                OutlinedTextField(
                    value = key, onValueChange = { key = it },
                    label = { Text(if (hasKey) "Clé personnelle (facultatif)" else "Clé API") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                Button(
                    onClick = { vm.saveApiKey(key); key = "" },
                    enabled = key.isNotBlank() && !vm.agentChecking,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                ) { Text(if (vm.agentChecking) "Vérification…" else "Enregistrer", fontWeight = FontWeight.Bold) }
            }
            if (hasKey) {
                item {
                    Text(
                        "Connecté à ${if (vm.agentCfg.baseUrl.contains("x.ai")) "xAI Grok" else "Groq"} · modèle ${vm.agentCfg.model}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                item {
                    TextButton(onClick = { vm.clearApiKey() }) {
                        Text("Effacer la clé enregistrée", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            item {
                TextButton(onClick = { advanced = !advanced }) {
                    Text(if (advanced) "Masquer les options avancées" else "Options avancées (facultatif)")
                }
            }
            if (advanced) {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Lecture du contenu des fichiers texte", fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "Désactivé : l'agent ne voit que les noms, chemins et tailles. Activé : il peut lire le début d'un fichier texte quand tu le lui demandes.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(checked = vm.agentCfg.allowRead, onCheckedChange = { vm.setAllowRead(it) })
                            }
                            // ---- v3.2 : modèle de transcription des vocaux (Whisper)
                            Text("🎙️ Vocal → texte (transcription)", fontWeight = FontWeight.SemiBold)
                            Text(
                                "Quand tu dictes un vocal 🎙️, il est transcrit par ce modèle puis le texte arrive dans le champ de saisie (tu le modifies, puis tu envoies). " +
                                    "Groq : whisper-large-v3-turbo ou whisper-large-v3 (d'après ta console). Vide = défaut automatique.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = audioModel,
                                onValueChange = { audioModel = it },
                                label = { Text("Modèle audio (vide = auto)") },
                                placeholder = { Text("whisper-large-v3-turbo") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { vm.setAudioModel(audioModel.trim()) },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Enregistrer le modèle audio") }
                            // ---- v3.2 : modèle d'analyse d'images (vision)
                            Text("🖼️ Analyse d'images (vision)", fontWeight = FontWeight.SemiBold)
                            Text(
                                "Quand tu joins une image, elle est analysée par ce modèle. Vide = automatique : sur Groq, qwen/qwen3.8-27b (le modèle vision officiel Groq, texte + image) ; sur xAI, le modèle Grok principal. Le modèle texte (gpt-oss) ne voit pas les images.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = visionModel,
                                onValueChange = { visionModel = it },
                                label = { Text("Modèle vision (vide = automatique)") },
                                placeholder = { Text(if (vm.agentCfg.baseUrl.contains("groq")) "qwen/qwen3.8-27b" else vm.agentCfg.model) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { vm.setVisionModel(visionModel.trim()) },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Enregistrer le modèle vision") }
                        }
                    }
                }
            }
            item {
                Text(
                    if (usesBundledKey) "ℹ️ Les prompts sont envoyés à Groq. La clé préconfigurée est incluse dans l'APK et peut être extraite; le quota de 20 par jour est local à cette installation."
                    else "🔒 L'agent envoie à ton fournisseur tes messages et les noms, chemins et tailles de fichiers dont il a besoin. Ta clé personnelle reste sur ce téléphone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// ---------------------------------------------------------------- RÉGLAGES GÉNÉRAUX

@Composable
private fun StatusRow(label: String, ok: Boolean, action: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (ok) "✅" else "⭕")
        Spacer(Modifier.width(10.dp))
        Text(label, Modifier.weight(1f))
        if (!ok) TextButton(onClick = onClick) { Text(action) }
    }
}

@Composable
fun SettingsScreen(vm: MainViewModel, a: Actions) {
    val ctx = LocalContext.current
    val reminderTimePicker = remember(ctx, vm.reminderHour, vm.reminderMinute) {
        TimePickerDialog(
            ctx,
            { _, hour, minute -> vm.updateReminderTime(hour, minute) },
            vm.reminderHour,
            vm.reminderMinute,
            true
        )
    }
    DetailScaffold("Réglages", { vm.screen = Screen.HOME }) { pad ->
        LazyColumn(
            Modifier.padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(Modifier.fillMaxWidth(), onClick = {
                    vm.agentSettingsBack = Screen.SETTINGS
                    vm.screen = Screen.AGENT_SETTINGS
                }) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("✨", style = MaterialTheme.typography.headlineSmall)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Agent IA", fontWeight = FontWeight.SemiBold)
                            Text(
                                if (vm.agentCfg.apiKey.isBlank()) "Clé API à ajouter" else "Modèle : ${vm.agentCfg.model}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text("›", style = MaterialTheme.typography.headlineSmall)
                    }
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Seuil des « gros fichiers »", fontWeight = FontWeight.SemiBold)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(20, 50, 100, 200, 500).forEach { mb ->
                                FilterChip(selected = vm.largeMb == mb, onClick = { vm.updateLargeMb(mb) }, label = { Text("$mb Mo") })
                            }
                        }
                        Text("Applis « inutilisées » après", fontWeight = FontWeight.SemiBold)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(15, 30, 60, 90).forEach { d ->
                                FilterChip(selected = vm.unusedDays == d, onClick = { vm.updateUnusedDays(d) }, label = { Text("$d jours") })
                            }
                        }
                    }
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Rappel de nettoyage", fontWeight = FontWeight.SemiBold)
                            Text(
                                "Notification les jours cochés, à l'heure choisie, si le stockage dépasse 80 %.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = vm.reminder, onCheckedChange = { on ->
                            if (on && !vm.hasNotif) a.askNotif()
                            vm.updateReminder(on)
                        })
                    }
                    Column(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Jours de rappel", fontWeight = FontWeight.Medium)
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                2 to "Lun", 3 to "Mar", 4 to "Mer", 5 to "Jeu",
                                6 to "Ven", 7 to "Sam", 1 to "Dim"
                            ).forEach { (day, label) ->
                                FilterChip(
                                    selected = day in vm.reminderDays,
                                    onClick = { vm.toggleReminderDay(day) },
                                    label = { Text(label) }
                                )
                            }
                        }
                        OutlinedButton(onClick = { reminderTimePicker.show() }) {
                            Text("Heure : ${String.format("%02d:%02d", vm.reminderHour, vm.reminderMinute)}")
                        }
                        Text(
                            "Android peut décaler légèrement l'envoi pour économiser la batterie. Au moins un jour doit rester coché.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Autorisations", fontWeight = FontWeight.SemiBold)
                        StatusRow("Photos, vidéos, audios", vm.hasMedia, "Autoriser") { a.askMedia() }
                        StatusRow("Accès à tous les fichiers", vm.hasAllFiles, "Activer") { a.askAllFiles() }
                        StatusRow("Accès à l'utilisation", vm.hasUsage, "Ouvrir") {
                            ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${ctx.packageName}")))
                        }
                        StatusRow("Accessibilité (nettoyage 1 clic)", vm.hasA11y, "Ouvrir") {
                            ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                        StatusRow("Notifications", vm.hasNotif, "Autoriser") { a.askNotif() }
                    }
                }
            }
            item {
                OutlinedButton(onClick = { vm.cleanOwnCache() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Vider le cache de SiryxCleaner")
                }
            }
            item {
                OutlinedButton(onClick = { vm.screen = Screen.ABOUT }, modifier = Modifier.fillMaxWidth()) {
                    Text("À propos · Prince Simbi")
                }
            }
        }
    }
}
