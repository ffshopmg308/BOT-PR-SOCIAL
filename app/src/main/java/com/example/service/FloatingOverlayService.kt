package com.example.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.PrBotApplication
import com.example.R
import com.example.domain.model.BotState
import com.example.engine.BotLiveUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs

class FloatingOverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var windowManager: WindowManager? = null
    private var rootContainer: LinearLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var expandedCard: LinearLayout? = null
    private var bubbleView: TextView? = null

    private var statusBadge: TextView? = null
    private var connectionIndicator: TextView? = null
    private var quotaValue: TextView? = null
    private var balanceValue: TextView? = null
    private var stateText: TextView? = null
    private var lastActionText: TextView? = null
    private var toggleRunButton: TextView? = null
    private var openIgButton: TextView? = null

    private var isCollapsed: Boolean = false
    private var lastScreenWidth: Int = 1080
    private var lastScreenHeight: Int = 2200

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        startForegroundCompat()

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        val app = application as PrBotApplication
        app.coordinator.setOverlayRunning(true)

        val metrics = resources.displayMetrics
        lastScreenWidth = metrics.widthPixels
        lastScreenHeight = metrics.heightPixels

        buildOverlayView()

        serviceScope.launch {
            val prefs = app.preferencesRepository.settings.first()
            isCollapsed = prefs.overlayCollapsed
            val clamped = OverlayPositionCalculator.clamp(
                x = prefs.overlayX,
                y = prefs.overlayY,
                panelWidth = dp(268),
                panelHeight = dp(180),
                screenWidth = lastScreenWidth,
                screenHeight = lastScreenHeight
            )
            layoutParams?.apply {
                x = clamped.x
                y = clamped.y
            }
            applyCollapsedVisual()
            attachOverlayIfNeeded()

            app.coordinator.liveState.collect { live ->
                renderLiveState(live)
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val metrics = resources.displayMetrics
        val newW = metrics.widthPixels
        val newH = metrics.heightPixels
        val params = layoutParams ?: return
        val rescaled = OverlayPositionCalculator.rescaleForRotation(
            oldX = params.x,
            oldY = params.y,
            oldScreenWidth = lastScreenWidth,
            oldScreenHeight = lastScreenHeight,
            newScreenWidth = newW,
            newScreenHeight = newH,
            panelWidth = if (isCollapsed) dp(58) else dp(268),
            panelHeight = if (isCollapsed) dp(58) else dp(180)
        )
        lastScreenWidth = newW
        lastScreenHeight = newH
        params.x = rescaled.x
        params.y = rescaled.y
        rootContainer?.let { view ->
            runCatching { windowManager?.updateViewLayout(view, params) }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        rootContainer?.let { view ->
            runCatching { windowManager?.removeView(view) }
        }
        (application as? PrBotApplication)?.coordinator?.setOverlayRunning(false)
        serviceScope.cancel()
    }

    private fun startForegroundCompat() {
        val notification = buildNotification("PR BOT prêt pour la détection sur navigateur")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.overlay_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.overlay_channel_desc)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(subtitle: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("PR BOT · Supervision")
            .setContentText(subtitle)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .build()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildOverlayView() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 140
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        // Collapsed floating bubble
        val bubble = TextView(this).apply {
            text = "PR"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#E60F1115"))
                setStroke(dp(2), Color.parseColor("#3B82F6"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(56), dp(56))
            setOnClickListener {
                isCollapsed = false
                applyCollapsedVisual()
                persistPosition()
            }
        }
        attachDragHandler(bubble) {
            isCollapsed = false
            applyCollapsedVisual()
            persistPosition()
        }

        // Expanded card matching PR BOT reference overlay
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#EA0F1115"))
                setStroke(dp(2), Color.parseColor("#3B82F6"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(268), LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        // Header drag bar
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(6))
        }
        val titleView = TextView(this).apply {
            text = "⋮ PR BOT"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val badge = TextView(this).apply {
            text = "PRÊT"
            setTextColor(Color.parseColor("#22C55E"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(8), dp(2), dp(8), dp(2))
            background = GradientDrawable().apply {
                cornerRadius = dp(99).toFloat()
                setColor(Color.parseColor("#14532D"))
            }
        }
        val collapseBtn = TextView(this).apply {
            text = " ⊟"
            contentDescription = "Réduire en bulle"
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setPadding(dp(8), dp(2), dp(6), dp(2))
            setOnClickListener {
                isCollapsed = true
                applyCollapsedVisual()
                persistPosition()
            }
        }
        val closeOverlayBtn = TextView(this).apply {
            text = " ✕"
            contentDescription = "Masquer le panneau flottant"
            setTextColor(Color.parseColor("#EF4444"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(dp(6), dp(2), dp(2), dp(2))
            setOnClickListener {
                stopSelf()
            }
        }
        header.addView(titleView)
        header.addView(badge)
        header.addView(collapseBtn)
        header.addView(closeOverlayBtn)
        attachDragHandler(header)

        // Connection & recognition indicator
        val connIndicator = TextView(this).apply {
            text = "Accessibilité : — · Reco : —"
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            typeface = Typeface.MONOSPACE
            setPadding(0, 0, 0, dp(4))
        }

        // Metrics row
        val metricsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(2), 0, dp(6))
        }
        val quotaView = TextView(this).apply {
            text = "TÂCHES 0/50"
            setTextColor(Color.parseColor("#F8FAFC"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.MONOSPACE
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val balView = TextView(this).apply {
            text = "SOLDE —"
            setTextColor(Color.parseColor("#F97316"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.MONOSPACE
            gravity = Gravity.END
        }
        metricsRow.addView(quotaView)
        metricsRow.addView(balView)

        val stateLabel = TextView(this).apply {
            text = "En attente sur navigateur"
            setTextColor(Color.parseColor("#CBD5E1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            maxLines = 2
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#1E222B"))
            }
        }

        val lastActionLabel = TextView(this).apply {
            text = "Dernière : aucune tâche confirmée"
            setTextColor(Color.parseColor("#22C55E"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            maxLines = 1
            setPadding(0, dp(4), 0, 0)
        }

        // Control buttons row
        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, 0)
        }
        val coordinator = (application as PrBotApplication).coordinator

        val startPauseBtn = makePillButton("▶ DÉMARRER", "#EA580C") {
            val live = coordinator.liveState.value
            if (!live.isDetectionActive) {
                if (live.botState == BotState.PAUSED) coordinator.resumeBot(this)
                else coordinator.startOnBrowser(this)
            } else {
                coordinator.pauseBot()
            }
        }
        val stopBtn = makePillButton("■ STOP", "#DC2626") {
            coordinator.emergencyStop(this)
        }
        val browserBtn = makePillButton("pr.social", "#2563EB") {
            coordinator.returnToPrSocialBrowser(this)
        }
        btnRow.addView(startPauseBtn, LinearLayout.LayoutParams(0, dp(36), 1.3f).apply { marginEnd = dp(4) })
        btnRow.addView(stopBtn, LinearLayout.LayoutParams(0, dp(36), 0.9f).apply { marginEnd = dp(4) })
        btnRow.addView(browserBtn, LinearLayout.LayoutParams(0, dp(36), 1.0f))

        // Secondary row: IG link + App return
        val secRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(6), 0, 0)
        }
        val igBtn = makePillButton("↗ Ouvrir profil IG", "#3B82F6") {
            coordinator.openExtractedInstagramUrl(this)
        }.apply {
            visibility = View.GONE
        }
        val appBtn = makePillButton("Ouvrir PR BOT", "#334155") {
            val launchIntent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            startActivity(launchIntent)
        }
        secRow.addView(igBtn, LinearLayout.LayoutParams(0, dp(32), 1f).apply { marginEnd = dp(4) })
        secRow.addView(appBtn, LinearLayout.LayoutParams(0, dp(32), 1f))

        card.addView(header)
        card.addView(connIndicator)
        card.addView(metricsRow)
        card.addView(stateLabel)
        card.addView(lastActionLabel)
        card.addView(btnRow)
        card.addView(secRow)

        container.addView(bubble)
        container.addView(card)

        rootContainer = container
        bubbleView = bubble
        expandedCard = card
        statusBadge = badge
        connectionIndicator = connIndicator
        quotaValue = quotaView
        balanceValue = balView
        stateText = stateLabel
        lastActionText = lastActionLabel
        toggleRunButton = startPauseBtn
        openIgButton = igBtn
    }

    private fun makePillButton(label: String, colorHex: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor(colorHex))
            }
            setOnClickListener { onClick() }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDragHandler(target: View, onTap: (() -> Unit)? = null) {
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        var startX = 0
        var startY = 0
        var touchStartX = 0f
        var touchStartY = 0f
        var dragging = false

        target.setOnTouchListener { _, event ->
            val params = layoutParams ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchStartX).toInt()
                    val dy = (event.rawY - touchStartY).toInt()
                    if (!dragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        dragging = true
                    }
                    if (dragging) {
                        val clamped = OverlayPositionCalculator.clamp(
                            x = startX + dx,
                            y = startY + dy,
                            panelWidth = if (isCollapsed) dp(58) else dp(268),
                            panelHeight = if (isCollapsed) dp(58) else dp(180),
                            screenWidth = lastScreenWidth,
                            screenHeight = lastScreenHeight
                        )
                        params.x = clamped.x
                        params.y = clamped.y
                        rootContainer?.let { view ->
                            runCatching { windowManager?.updateViewLayout(view, params) }
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (dragging) {
                        persistPosition()
                    } else {
                        onTap?.invoke()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun applyCollapsedVisual() {
        bubbleView?.visibility = if (isCollapsed) View.VISIBLE else View.GONE
        expandedCard?.visibility = if (isCollapsed) View.GONE else View.VISIBLE
    }

    private fun persistPosition() {
        val params = layoutParams ?: return
        val app = application as PrBotApplication
        serviceScope.launch {
            app.preferencesRepository.saveOverlayPosition(params.x, params.y, isCollapsed)
        }
    }

    private fun attachOverlayIfNeeded() {
        val view = rootContainer ?: return
        val params = layoutParams ?: return
        if (!view.isAttachedToWindow) {
            runCatching { windowManager?.addView(view, params) }
        }
    }

    private fun renderLiveState(live: BotLiveUiState) {
        statusBadge?.text = when {
            live.isDetectionActive -> "ACTIF"
            live.botState == BotState.PAUSED -> "PAUSE"
            live.botState == BotState.STOPPED -> "ARRÊT"
            else -> "PRÊT"
        }
        val a11yLabel = if (live.accessibilityConnected) "A11Y OK" else "A11Y OFF"
        connectionIndicator?.text = "$a11yLabel · Reco : ${live.activeSource.name}"
        quotaValue?.text = "TÂCHES ${live.quota.completedCount}/${live.quota.maxTasks}"
        balanceValue?.text = "SOLDE ${live.currentBalance ?: "—"}"
        val handlePart = live.currentTaskHandle?.let { " · @$it" } ?: ""
        stateText?.text = "${live.botState.labelFr}$handlePart"
        lastActionText?.text = live.lastConfirmedAction
        toggleRunButton?.text = if (live.isDetectionActive) "⏸ PAUSE" else if (live.botState == BotState.PAUSED) "▶ REPRENDRE" else "▶ DÉMARRER"
        openIgButton?.visibility = if (!live.currentInstagramUrl.isNullOrBlank()) View.VISIBLE else View.GONE

        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIF_ID, buildNotification("${live.botState.labelFr} · ${live.quota.completedCount}/${live.quota.maxTasks}"))
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    companion object {
        private const val CHANNEL_ID = "prbot_overlay_channel"
        private const val NOTIF_ID = 4101
    }
}
