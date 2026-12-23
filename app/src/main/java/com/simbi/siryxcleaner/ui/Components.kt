@file:OptIn(ExperimentalMaterial3Api::class)

package com.simbi.siryxcleaner.ui

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val Violet = Color(0xFF8B6CFF)
val Cyan = Color(0xFF22D3EE)
val Mint = Color(0xFF34D399)
val Amber = Color(0xFFFBBF24)
val Rose = Color(0xFFFB7185)
val BrandBrush = Brush.linearGradient(listOf(Violet, Cyan))

private val Scheme = darkColorScheme(
    primary = Violet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2A2366),
    onPrimaryContainer = Color(0xFFE4DEFF),
    secondary = Cyan,
    onSecondary = Color(0xFF00363F),
    tertiary = Mint,
    background = Color(0xFF070B1A),
    onBackground = Color(0xFFE8EAF6),
    surface = Color(0xFF0E1530),
    onSurface = Color(0xFFE8EAF6),
    surfaceVariant = Color(0xFF141C3A),
    onSurfaceVariant = Color(0xFF9AA3C7),
    error = Rose,
    outline = Color(0xFF2B3563)
)

@Composable
fun SiryxTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, content = content)
}

/** Anneau à dégradé violet → cyan. */
@Composable
fun Ring(fraction: Float, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 20.dp.toPx()
            val inset = stroke / 2
            val sz = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = track, startAngle = 135f, sweepAngle = 270f, useCenter = false,
                topLeft = Offset(inset, inset), size = sz,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(
                    0f to Cyan, 0.5f to Violet, 0.75f to Rose, 1f to Cyan,
                    center = Offset(size.width / 2, size.height / 2)
                ),
                startAngle = 135f, sweepAngle = 270f * fraction.coerceIn(0f, 1f),
                useCenter = false, topLeft = Offset(inset, inset), size = sz,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
        content()
    }
}

/** Carte moderne : fond sombre, fine bordure lumineuse. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
    if (onClick != null) {
        val source = remember { MutableInteractionSource() }
        val pressed by source.collectIsPressedAsState()
        val scale by animateFloatAsState(if (pressed) 0.97f else 1f, spring(dampingRatio = 0.6f), label = "press")
        Card(
            onClick = onClick,
            modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale },
            shape = shape, colors = colors, border = border, interactionSource = source
        ) { content() }
    } else {
        Card(modifier = modifier, shape = shape, colors = colors, border = border) { content() }
    }
}

/** Apparition en cascade (fondu + glissement) : donne vie aux listes. */
@Composable
fun Reveal(index: Int, content: @Composable () -> Unit) {
    var shown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!shown) delay(index * 55L)
        shown = true
    }
    AnimatedVisibility(
        visible = shown,
        enter = fadeIn(tween(380)) + slideInVertically(tween(380)) { it / 5 }
    ) { content() }
}

/** Barre empilée : montre d'un coup d'œil ce qui remplit le stockage. */
@Composable
fun StackedBar(parts: List<Pair<Float, Color>>, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp))) {
        drawRect(Color(0x1FFFFFFF))
        var x = 0f
        for ((f, c) in parts) {
            val remaining = (size.width - x).coerceAtLeast(0f)
            if (remaining <= 0f) break
            val w = (size.width * f.coerceIn(0f, 1f)).coerceAtMost(remaining)
            if (w > 0f) drawRect(c, topLeft = Offset(x, 0f), size = Size(w, size.height))
            x += w
        }
    }
}

/** Signature du créateur — affichée dans l'accueil et l'écran « À propos ». */
@Composable
fun SignatureFooter(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Column(
        modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "SiryxCleaner",
            style = MaterialTheme.typography.titleMedium.copy(brush = BrandBrush),
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(2.dp))
        Text(
            "Créé par Prince Simbi",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            "© 2027 Prince Simbi · Tous droits réservés",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline
        )
    }
}

@Composable
fun Thumb(uri: Uri, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val bmp by produceState<ImageBitmap?>(null, uri) {
        value = withContext(Dispatchers.IO) {
            try {
                val b: Bitmap = ctx.contentResolver.loadThumbnail(uri, android.util.Size(160, 160), null)
                b.asImageBitmap()
            } catch (e: Exception) {
                null
            }
        }
    }
    Box(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        bmp?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}

@Composable
fun AppIcon(pkg: String, size: Dp) {
    val ctx = LocalContext.current
    val bmp by produceState<ImageBitmap?>(null, pkg) {
        value = withContext(Dispatchers.IO) {
            try {
                ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap()
            } catch (e: Exception) {
                null
            }
        }
    }
    Box(Modifier.size(size).clip(RoundedCornerShape(10.dp))) {
        bmp?.let { Image(it, null, Modifier.fillMaxSize()) }
    }
}

@Composable
fun DetailScaffold(
    title: String,
    onBack: () -> Unit,
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(title, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = bottomBar,
        content = content
    )
}

@Composable
fun ToolCard(
    emoji: String,
    title: String,
    subtitle: String,
    accent: Color = Violet,
    badge: String? = null,
    onClick: () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(360)) +
            slideInVertically(initialOffsetY = { it / 8 }, animationSpec = tween(360))
    ) {
        GlassCard(Modifier.fillMaxWidth(), onClick = onClick) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.35f), accent.copy(alpha = 0.10f)))),
                    contentAlignment = Alignment.Center
                ) { Text(emoji, fontSize = 24.sp) }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (badge != null) {
                    Box(
                        Modifier.clip(RoundedCornerShape(50)).background(accent.copy(alpha = 0.2f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) { Text(badge, color = accent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.width(6.dp))
                }
                Text("›", fontSize = 26.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun InfoPanel(pad: PaddingValues, title: String, text: String, button: String, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(pad).padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(20.dp))
        Button(onClick = onClick, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(button) }
    }
}

@Composable
fun Loading(pad: PaddingValues, label: String = "Analyse en cours…") {
    Column(
        Modifier.fillMaxSize().padding(pad),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.height(12.dp))
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun EmptyState(pad: PaddingValues, text: String) {
    Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun BottomAction(label: String, onClick: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.background, tonalElevation = 3.dp) {
        Button(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).height(52.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = Color.Black
            )
        ) {
            Icon(Icons.Rounded.Delete, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(label, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun A11yHelpDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    fun ouvrir(intent: Intent) {
        // On ferme d'abord le dialogue, puis on ouvre l'écran : certains téléphones
        // bloquent l'ouverture d'un réglage depuis un dialogue encore ouvert.
        onDismiss()
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            try { ctx.startActivity(intent) } catch (e: Exception) {
                android.widget.Toast.makeText(ctx, "Ouvre Paramètres toi-même : Applications → SiryxCleaner.", android.widget.Toast.LENGTH_LONG).show()
            }
        }, 350)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Débloquer l'accessibilité (30 secondes)") },
        text = {
            Text(
                "Pourquoi Android refuse ?\n" +
                "Ton téléphone dit « paramètre restreint » parce que SiryxCleaner a été installé avec un fichier APK (hors Play Store). " +
                "C'est une protection Android contre les applis piégées : elle se lève UNE seule fois, à la main, et seulement par toi. " +
                "Ce n'est PAS dans « Autorisations » de l'appli (là, tout est accepté, c'est normal).\n\n" +
                "Étape 1 — Lève le blocage :\n" +
                "Appuie sur « 1. Infos de SiryxCleaner » ci-dessous. Sur la page Infos, appuie sur ⋮ (les trois points en haut à droite), puis sur « Autoriser les paramètres restreints » et confirme.\n\n" +
                "Étape 2 — Active le service :\n" +
                "Appuie sur « 2. Accessibilité », ouvre « Applications installées », choisis SiryxCleaner et active l'interrupteur. Le blocage a disparu pour de bon.\n\n" +
                "Ensuite, reviens ici : le bouton « Vider le cache des applications » nettoiera tout seul, appli par appli.\n" +
                "Sans accessibilité, tu peux aussi vider chaque appli à la main : appuie sur une appli dans la liste ci-dessous → Stockage → « Vider le cache »."
            )
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = {
                    ouvrir(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")))
                }) { Text("1. Infos de SiryxCleaner (⋮ → Autoriser les paramètres restreints)") }
                TextButton(onClick = {
                    ouvrir(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }) { Text("2. Accessibilité") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Fermer") } }
    )
}

