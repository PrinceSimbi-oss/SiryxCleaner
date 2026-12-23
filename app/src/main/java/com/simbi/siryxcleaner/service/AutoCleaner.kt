package com.simbi.siryxcleaner.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.simbi.siryxcleaner.MainActivity
import com.simbi.siryxcleaner.data.AppEntry

/**
 * Nettoyage « 1 clic » : pour chaque appli, ouvre sa page dans les réglages Android,
 * appuie sur « Stockage » puis sur « Vider le cache ». Ne clique JAMAIS sur « Vider les données ».
 */
object AutoCleaner {
    enum class Phase { IDLE, OPEN_STORAGE, CLEAR, SETTLE }

    var service: CleanAccessibilityService? = null

    var phase by mutableStateOf(Phase.IDLE)
        private set
    var total by mutableIntStateOf(0)
        private set
    var done by mutableIntStateOf(0)
        private set
    var currentLabel by mutableStateOf("")
        private set
    var freedBytes by mutableLongStateOf(0L)
        private set
    var runCount by mutableIntStateOf(0)
        private set

    private val handler = Handler(Looper.getMainLooper())
    private var queue = ArrayDeque<AppEntry>()
    private var current: AppEntry? = null
    private var tries = 0
    private var lastTry = 0L
    private val timeout = Runnable { advance(false) }

    // Libellés (français + anglais) des boutons visés
    private val clearLabels = listOf(
        "Vider le cache", "Effacer le cache", "Supprimer le cache", "Clear cache"
    )
    private val storageLabels = listOf(
        "Stockage et cache", "Storage & cache", "Storage and cache", "Stockage", "Storage"
    )

    fun start(apps: List<AppEntry>): Boolean {
        val s = service ?: return false
        if (phase != Phase.IDLE || apps.isEmpty()) return false
        queue = ArrayDeque(apps)
        total = apps.size
        done = 0
        freedBytes = 0L
        next(s)
        return true
    }

    fun abort() {
        handler.removeCallbacks(timeout)
        queue.clear()
        current = null
        currentLabel = ""
        phase = Phase.IDLE
    }

    private fun next(s: Context) {
        handler.removeCallbacks(timeout)
        val app = queue.removeFirstOrNull()
        if (app == null) {
            finish(s)
            return
        }
        current = app
        currentLabel = app.label
        tries = 0
        phase = Phase.OPEN_STORAGE
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.pkg}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        try {
            s.startActivity(intent)
            handler.postDelayed(timeout, 8000)
        } catch (e: Exception) {
            advance(false)
        }
    }

    private fun advance(success: Boolean) {
        val s = service
        if (s == null || phase == Phase.IDLE) {
            abort()
            return
        }
        if (success) freedBytes += current?.cache ?: 0L
        done++
        next(s)
    }

    private fun finish(s: Context) {
        handler.removeCallbacks(timeout)
        phase = Phase.IDLE
        runCount++
        val back = Intent(s, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        try {
            s.startActivity(back)
        } catch (e: Exception) {
            // l'utilisateur rouvrira SiryxCleaner lui-même
        }
    }

    // Libellés de confirmation (boîte de dialogue système éventuelle après « Vider le cache »)
    private val confirmLabels = listOf(
        "OK", "Oui", "Vider", "Effacer", "Supprimer", "Clear cache", "Delete", "OK, clear"
    )

    fun onEvent(s: CleanAccessibilityService) {
        val p = phase
        if (p == Phase.IDLE || p == Phase.SETTLE) return
        val root = s.rootInActiveWindow ?: return
        if (root.packageName?.toString() == s.packageName) return

        // v3.4 : si une boîte de confirmation système est ouverte (ex. « Vider le cache ? »),
        // on la valide pour que le nettoyage aboutisse vraiment, au lieu de rester bloqué.
        val dlg = findClickable(root, listOf("Vider le cache ?", "Effacer le cache ?", "Clear cache?"))
        if (dlg != null) {
            val ok = findClickable(root, confirmLabels)
            if (ok != null && ok.isEnabled) {
                ok.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                phase = Phase.SETTLE
                handler.removeCallbacks(timeout)
                handler.postDelayed({ advance(true) }, 900)
                return
            }
        }

        when (p) {
            Phase.OPEN_STORAGE -> {
                val direct = findClickable(root, clearLabels)
                if (direct != null) {
                    clickClear(direct)
                    return
                }
                val entry = findClickable(root, storageLabels)
                if (entry != null) {
                    entry.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    phase = Phase.CLEAR
                    tries = 0
                    handler.removeCallbacks(timeout)
                    handler.postDelayed(timeout, 8000)
                } else {
                    retryScroll(root)
                }
            }
            Phase.CLEAR -> {
                val btn = findClickable(root, clearLabels)
                if (btn != null) clickClear(btn) else retryScroll(root)
            }
            else -> {}
        }
    }

    private fun clickClear(btn: AccessibilityNodeInfo) {
        val enabled = btn.isEnabled
        if (enabled) btn.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        phase = Phase.SETTLE
        handler.removeCallbacks(timeout)
        handler.postDelayed({ advance(enabled) }, 800)
    }

    private fun retryScroll(root: AccessibilityNodeInfo) {
        val now = SystemClock.uptimeMillis()
        if (now - lastTry < 600) return
        lastTry = now
        tries++
        if (tries > 5) {
            advance(false)
            return
        }
        findScrollable(root)?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
    }

    private fun findClickable(root: AccessibilityNodeInfo, labels: List<String>): AccessibilityNodeInfo? {
        for (label in labels) {
            for (node in root.findAccessibilityNodeInfosByText(label)) {
                var c: AccessibilityNodeInfo? = node
                while (c != null && !c.isClickable) c = c.parent
                if (c != null) return c
            }
        }
        return null
    }

    private fun findScrollable(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findScrollable(child)
            if (found != null) return found
        }
        return null
    }
}
