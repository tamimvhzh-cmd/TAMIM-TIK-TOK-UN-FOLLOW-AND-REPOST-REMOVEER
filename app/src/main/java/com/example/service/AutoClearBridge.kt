package com.example.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.TextUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class AutoClearMode(val labelBn: String) {
    FOLLOW("ফলো"),
    REPOST("রিপোস্ট"),
    PRIVATE_VIDEO("প্রাইভেট"),
    INBOX_DELETE("ইনবক্স")
}

data class AutoClearUiState(
    val serviceEnabled: Boolean = false,
    val overlayVisible: Boolean = false,
    val activeMode: AutoClearMode = AutoClearMode.FOLLOW,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val sessionRemoved: Int = 0,
    val dailyUsed: Int = 0,
    val dailyLimit: Int = 5000,
    val statusTextBn: String = "প্রস্তুত"
)

object AutoClearBridge {
    const val TIKTOK_GLOBAL_PKG = "com.zhiliaoapp.musically"
    const val TIKTOK_ASIA_PKG = "com.ss.android.ugc.trill"

    val TIKTOK_PACKAGES = setOf(TIKTOK_GLOBAL_PKG, TIKTOK_ASIA_PKG)

    private val _state = MutableStateFlow(AutoClearUiState())
    val state: StateFlow<AutoClearUiState> = _state.asStateFlow()

    @Volatile
    private var serviceInstance: TikTokAutoClearService? = null

    @Volatile
    private var pendingOverlayMode: AutoClearMode? = null

    fun attachService(service: TikTokAutoClearService) {
        serviceInstance = service
        _state.update { it.copy(serviceEnabled = true, statusTextBn = "অ্যাসিস্ট্যান্ট চালু") }
    }

    fun consumePendingOverlayMode(): AutoClearMode? {
        val mode = pendingOverlayMode
        pendingOverlayMode = null
        return mode
    }

    fun detachService() {
        serviceInstance = null
        _state.update {
            it.copy(
                serviceEnabled = false,
                overlayVisible = false,
                isRunning = false,
                isPaused = false,
                statusTextBn = "অ্যাসিস্ট্যান্ট বন্ধ"
            )
        }
    }

    fun updateState(transform: (AutoClearUiState) -> AutoClearUiState) {
        _state.update(transform)
    }

    fun refreshServiceEnabled(context: Context): Boolean {
        val enabled = isAccessibilityServiceEnabled(context)
        _state.update { it.copy(serviceEnabled = enabled) }
        return enabled
    }

    fun launchWithOverlay(context: Context, mode: AutoClearMode): Boolean {
        val enabled = refreshServiceEnabled(context)
        if (!enabled) return false
        _state.update {
            it.copy(
                activeMode = mode,
                overlayVisible = true,
                isRunning = false,
                isPaused = false,
                sessionRemoved = 0,
                statusTextBn = when (mode) {
                    AutoClearMode.FOLLOW -> "TikTok Following খুলে Start চাপুন"
                    AutoClearMode.REPOST -> "Repost ভিডিও খুলে Start চাপুন"
                    AutoClearMode.PRIVATE_VIDEO -> "প্রোফাইল ভিডিও বা Public posts খুলে Start চাপুন"
                    AutoClearMode.INBOX_DELETE -> "TikTok Inbox খুলে Start চাপুন"
                }
            )
        }
        val service = serviceInstance
        if (service != null) {
            pendingOverlayMode = null
            service.showOverlay(mode)
        } else {
            pendingOverlayMode = mode
        }
        return launchTikTokApp(context)
    }

    fun stopAndHideOverlay() {
        serviceInstance?.stopAutomation()
        serviceInstance?.hideOverlay()
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        if (serviceInstance != null) return true
        return try {
            val expectedComponent = ComponentName(context, TikTokAutoClearService::class.java)
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            while (splitter.hasNext()) {
                val component = splitter.next()
                val cn = ComponentName.unflattenFromString(component)
                if (cn != null && cn == expectedComponent) {
                    return true
                }
            }
            false
        } catch (_: Exception) {
            false
        }
    }

    fun openAccessibilitySettings(context: Context) {
        try {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                val fallback = Intent(Settings.ACTION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
            } catch (_: Exception) {
                // ignore
            }
        }
    }

    fun openAppInfoSettings(context: Context) {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                val fallback = Intent(Settings.ACTION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
            } catch (_: Exception) {
                // ignore
            }
        }
    }

    fun launchTikTokApp(context: Context): Boolean {
        val pm = context.packageManager
        for (pkg in listOf(TIKTOK_GLOBAL_PKG, TIKTOK_ASIA_PKG)) {
            val launch = pm.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                return try {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launch)
                    true
                } catch (_: Exception) {
                    false
                }
            }
        }
        return false
    }
}
