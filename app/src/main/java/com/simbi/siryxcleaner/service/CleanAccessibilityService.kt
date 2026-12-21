package com.simbi.siryxcleaner.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

class CleanAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        AutoCleaner.service = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        AutoCleaner.onEvent(this)
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        if (AutoCleaner.service === this) AutoCleaner.service = null
        AutoCleaner.abort()
        return super.onUnbind(intent)
    }
}
