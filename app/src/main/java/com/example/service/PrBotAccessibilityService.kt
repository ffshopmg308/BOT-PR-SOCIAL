package com.example.service

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.os.Build
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.PrBotApplication
import com.example.domain.model.ButtonShape
import com.example.domain.model.OcrBlockSnapshot
import com.example.domain.model.ScreenObservation
import com.example.domain.model.UiNodeSnapshot
import com.example.domain.url.InstagramUrlAnalyzer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

class PrBotAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val processingFrame = AtomicBoolean(false)
    private var lastOcrCaptureAtMs: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        (application as? PrBotApplication)?.coordinator?.setAccessibilityConnected(true)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val app = application as? PrBotApplication ?: return
        val coordinator = app.coordinator
        val live = coordinator.liveState.value
        if (!live.isDetectionActive) return

        val eventPkg = event?.packageName?.toString().orEmpty()
        if (eventPkg == packageName) return

        val root = rootInActiveWindow ?: return
        val pkgName = root.packageName?.toString().orEmpty().ifBlank { eventPkg }
        if (pkgName == packageName) return

        if (!processingFrame.compareAndSet(false, true)) return

        serviceScope.launch {
            try {
                val nodes = mutableListOf<UiNodeSnapshot>()
                collectSafeNodes(root, nodes, depth = 0, maxNodes = 160)

                val detectedUrl = resolveDomainUrl(pkgName, nodes)
                val settings = app.preferencesRepository.settings.first()

                var ocrBlocks: List<OcrBlockSnapshot> = emptyList()
                var ocrDuration = 0L
                var screenshotHash = ""

                val now = System.currentTimeMillis()
                val shouldRunOcr = settings.ocrEnabled &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                    (nodes.count { it.combinedLabel.isNotBlank() } < 8 ||
                        now - lastOcrCaptureAtMs >= settings.performanceMode.scanIntervalMs * 2)

                if (shouldRunOcr && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val bitmap = captureScreenBitmapR()
                    if (bitmap != null) {
                        val ocrResult = coordinator.ocrAnalyzer.analyzeBitmap(
                            bitmap = bitmap,
                            scale = settings.performanceMode.ocrResolutionScale
                        )
                        bitmap.recycle()
                        ocrBlocks = ocrResult.blocks
                        ocrDuration = ocrResult.durationMs
                        screenshotHash = ocrResult.bitmapHash
                        lastOcrCaptureAtMs = now
                    }
                }

                val observation = ScreenObservation(
                    domainUrl = detectedUrl,
                    packageName = pkgName,
                    nodes = nodes,
                    ocrBlocks = ocrBlocks,
                    timestampMs = now,
                    screenshotHash = screenshotHash
                )
                coordinator.onScreenObservation(observation, ocrDuration)
            } finally {
                processingFrame.set(false)
            }
        }
    }

    override fun onInterrupt() {
        (application as? PrBotApplication)?.coordinator?.setAccessibilityConnected(false)
    }

    override fun onDestroy() {
        super.onDestroy()
        (application as? PrBotApplication)?.coordinator?.setAccessibilityConnected(false)
        serviceScope.cancel()
    }

    private fun collectSafeNodes(
        node: AccessibilityNodeInfo,
        out: MutableList<UiNodeSnapshot>,
        depth: Int,
        maxNodes: Int
    ) {
        if (out.size >= maxNodes || depth > 18) return
        val rect = android.graphics.Rect()
        node.getBoundsInScreen(rect)

        val isPwd = node.isPassword
        val safeText = if (isPwd) "" else node.text?.toString().orEmpty()
        val safeDesc = if (isPwd) "" else node.contentDescription?.toString().orEmpty()
        val viewId = node.viewIdResourceName.orEmpty()
        val cls = node.className?.toString().orEmpty()

        val shape = when {
            cls.contains("Button", ignoreCase = true) -> ButtonShape.ROUNDED_RECT
            cls.contains("ImageButton", ignoreCase = true) -> ButtonShape.PILL
            else -> ButtonShape.UNKNOWN
        }

        if (isPwd || safeText.isNotBlank() || safeDesc.isNotBlank() || node.isClickable) {
            out.add(
                UiNodeSnapshot(
                    text = safeText,
                    contentDescription = safeDesc,
                    className = cls,
                    viewId = viewId,
                    isClickable = node.isClickable,
                    isEnabled = node.isEnabled,
                    isVisible = node.isVisibleToUser,
                    isPassword = isPwd,
                    left = rect.left,
                    top = rect.top,
                    right = rect.right,
                    bottom = rect.bottom,
                    shape = shape
                )
            )
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectSafeNodes(child, out, depth + 1, maxNodes)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                @Suppress("DEPRECATION")
                child.recycle()
            }
        }
    }

    private fun resolveDomainUrl(packageName: String, nodes: List<UiNodeSnapshot>): String {
        val addressBarNode = nodes.firstOrNull { node ->
            val id = node.viewId.lowercase()
            (id.contains("url_bar") ||
                id.contains("location_bar") ||
                id.contains("address") ||
                id.contains("url_view")) && node.combinedLabel.isNotBlank()
        }
        if (addressBarNode != null) {
            return addressBarNode.combinedLabel.trim()
        }

        val urlLikeNode = nodes.firstOrNull { node ->
            val lbl = node.combinedLabel.lowercase()
            lbl.contains("pr.social") || lbl.contains("instagram.com")
        }
        if (urlLikeNode != null) return urlLikeNode.combinedLabel.trim()

        return if (packageName == "com.instagram.android") {
            "https://www.instagram.com/"
        } else {
            InstagramUrlAnalyzer.PR_SOCIAL_TASKS_URL
        }
    }

    private suspend fun captureScreenBitmapR(): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return suspendCancellableCoroutine { cont ->
            takeScreenshot(
                Display.DEFAULT_DISPLAY,
                mainExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(screenshot: ScreenshotResult) {
                        val hwBuffer = screenshot.hardwareBuffer
                        val colorSpace = screenshot.colorSpace
                        val wrapped = Bitmap.wrapHardwareBuffer(hwBuffer, colorSpace)
                        val softCopy = wrapped?.copy(Bitmap.Config.ARGB_8888, false)
                        wrapped?.recycle()
                        hwBuffer.close()
                        if (cont.isActive) cont.resume(softCopy)
                    }

                    override fun onFailure(errorCode: Int) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            )
        }
    }
}
