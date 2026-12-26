package com.miaoxin.island.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.Density
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.miaoxin.island.MainActivity
import com.miaoxin.island.R
import com.miaoxin.island.data.AppPrefs
import com.miaoxin.island.data.Fmt
import com.miaoxin.island.data.nowSecondOfDay
import com.miaoxin.island.ui.IslandHost
import com.miaoxin.island.ui.IslandState
import com.miaoxin.island.ui.MiaoXinTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 前台服务：负责悬浮窗的创建、刷新节奏与位置管理。
 */
class IslandService : Service() {

    private lateinit var wm: WindowManager
    private var root: OverlayRootView? = null
    private var params: WindowManager.LayoutParams? = null

    private val state = IslandState()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickJob: Job? = null

    private val prefs by lazy { AppPrefs.get(this) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createChannel()
        startForeground(NOTI_ID, buildNotification())

        state.config = prefs.loadConfig()
        state.scale = prefs.scale

        ensureOverlay()
        startTicker()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                prefs.islandEnabled = false
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_REFRESH -> reload()
        }
        if (root == null) ensureOverlay()
        if (tickJob?.isActive != true) startTicker()
        return START_STICKY
    }

    private fun reload() {
        state.config = prefs.loadConfig()
        state.scale = prefs.scale
        applyLayout()
        startTicker()
    }

    // ---------------- 悬浮窗 ----------------

    private fun ensureOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        if (root != null) return

        val container = OverlayRootView(this)
        container.attachLifecycle()
        val compose = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val scale = state.scale
                val base = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(base.density * scale, base.fontScale)
                ) {
                    MiaoXinTheme {
                        IslandHost(
                            state = state,
                            onDragBy = ::onDragBy,
                            onDragEnd = ::onDragEnd
                        )
                    }
                }
            }
        }
        container.addView(
            compose,
            android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = offsetPx()
        }

        runCatching { wm.addView(container, lp) }
            .onSuccess {
                root = container
                params = lp
            }
            .onFailure { stopSelf() }
    }

    private fun applyLayout() {
        val v = root ?: return
        val lp = params ?: return
        lp.y = offsetPx()
        runCatching { wm.updateViewLayout(v, lp) }
    }

    private fun offsetPx(): Int {
        val saved = prefs.topOffsetDp
        return if (saved >= 0) dp(saved) else defaultTopPx()
    }

    private fun defaultTopPx(): Int {
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        val statusBar = if (id > 0) resources.getDimensionPixelSize(id) else dp(28)
        return statusBar + dp(6)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun onDragBy(dy: Float) {
        val v = root ?: return
        val lp = params ?: return
        val limit = resources.displayMetrics.heightPixels / 2
        lp.y = (lp.y + dy).toInt().coerceIn(0, limit)
        runCatching { wm.updateViewLayout(v, lp) }
    }

    private fun onDragEnd() {
        val lp = params ?: return
        prefs.topOffsetDp = (lp.y / resources.displayMetrics.density).toInt()
    }

    // ---------------- 刷新节奏 ----------------

    private fun startTicker() {
        tickJob?.cancel()
        tickJob = scope.launch {
            var notiCounter = 0
            while (isActive) {
                state.nowSec = nowSecondOfDay()
                notiCounter++
                // 每 30 秒同步一次常驻通知，避免频繁刷新
                if (notiCounter % (if (prefs.lowPower) 40 else 600) == 0) {
                    runCatching {
                        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                            .notify(NOTI_ID, buildNotification())
                    }
                }
                delay(if (prefs.lowPower) 500L else 50L)
            }
        }
    }

    // ---------------- 通知 ----------------

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL_ID, "灵动岛常驻", NotificationManager.IMPORTANCE_LOW).apply {
                description = "保持秒薪岛悬浮窗运行"
                setShowBadge(false)
            }
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(ch)
        }
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stop = PendingIntent.getService(
            this, 1,
            Intent(this, IslandService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val cfg = prefs.loadConfig()
        val earned = cfg.perSecond * cfg.elapsedWorkSeconds(nowSecondOfDay())

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_island)
            .setContentTitle("今日已赚 ¥" + Fmt.money(earned))
            .setContentText("每秒 ¥" + Fmt.perSecond(cfg.perSecond) + " · 点按调整设置")
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(open)
            .addAction(0, "关闭灵动岛", stop)
            .build()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applyLayout()
    }

    override fun onDestroy() {
        instance = null
        tickJob?.cancel()
        scope.cancel()
        root?.let {
            it.detachLifecycle()
            runCatching { wm.removeView(it) }
        }
        root = null
        params = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.miaoxin.island.START"
        const val ACTION_STOP = "com.miaoxin.island.STOP"
        const val ACTION_REFRESH = "com.miaoxin.island.REFRESH"
        private const val CHANNEL_ID = "island_channel"
        private const val NOTI_ID = 1001

        @Volatile
        var instance: IslandService? = null
            private set

        fun start(context: Context) {
            val intent = Intent(context, IslandService::class.java).setAction(ACTION_START)
            ContextCompat.startForegroundService(context, intent)
        }

        fun refresh(context: Context) {
            val intent = Intent(context, IslandService::class.java).setAction(ACTION_REFRESH)
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stop(context: Context) {
            runCatching { context.startService(Intent(context, IslandService::class.java).setAction(ACTION_STOP)) }
            context.stopService(Intent(context, IslandService::class.java))
        }
    }
}
