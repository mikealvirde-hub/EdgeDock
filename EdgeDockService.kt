package com.edgedock.gamer

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class EdgeDockService : AccessibilityService(),
    SharedPreferences.OnSharedPreferenceChangeListener {

    private var wm: WindowManager? = null
    private var activeView: View? = null
    private var isExpanded = false
    private var onHomeScreen = false

    private val homePackages = HashSet<String>(6)
    private val launchableCache = HashMap<String, Boolean>(64)

    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_USER_PRESENT) {
                if (onHomeScreen && Prefs.isEnabled(this@EdgeDockService)) {
                    if (activeView == null || activeView?.isAttachedToWindow != true) {
                        showHandle()
                    }
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        refreshHomePackages()
        Prefs.sp(this).registerOnSharedPreferenceChangeListener(this)
        val filter = IntentFilter(Intent.ACTION_USER_PRESENT)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(unlockReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(unlockReceiver, filter)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        val cls = event.className?.toString() ?: ""

        // 1. Nuestra propia app: ocultar solo si abres MainActivity; ignorar nuestro overlay
        if (pkg == packageName) {
            if (cls.contains("MainActivity")) {
                onHomeScreen = false
                hideAll()
            }
            return
        }

        // 2. Pantalla de inicio (Launcher)
        if (homePackages.contains(pkg)) {
            onHomeScreen = true
            if (Prefs.isEnabled(this)) {
                if (activeView == null || activeView?.isAttachedToWindow != true) {
                    showHandle()
                }
            } else {
                hideAll()
            }
            return
        }

        // 3. Ignorar ventanas transitorias del sistema (barra de volumen, capturas,
        //    notificaciones, teclados, toasts) para que NO desaparezca en Inicio
        if (pkg == "com.android.systemui" || pkg == "android") {
            return
        }
        if (!isRealLaunchableApp(pkg)) {
            return
        }

        // 4. App real o juego abierto: desmontaje total (0 RAM de vistas, 0 area tactil)
        if (onHomeScreen || activeView != null) {
            onHomeScreen = false
            hideAll()
        }
    }

    override fun onInterrupt() {
        hideAll()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (onHomeScreen && Prefs.isEnabled(this)) {
            if (isExpanded) showPanel() else showHandle()
        }
    }

    override fun onSharedPreferenceChanged(sp: SharedPreferences?, key: String?) {
        if (!Prefs.isEnabled(this)) {
            hideAll()
            return
        }
        if (onHomeScreen) {
            if (isExpanded) showPanel() else showHandle()
        }
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(unlockReceiver)
        } catch (_: Throwable) {
        }
        Prefs.sp(this).unregisterOnSharedPreferenceChangeListener(this)
        hideAll()
        launchableCache.clear()
        wm = null
        super.onDestroy()
    }

    private fun refreshHomePackages() {
        homePackages.clear()
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val list = if (Build.VERSION.SDK_INT >= 33) {
            packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(0L)
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
        }
        for (ri in list) {
            ri.activityInfo?.packageName?.let { homePackages.add(it) }
        }
        val def = if (Build.VERSION.SDK_INT >= 33) {
            packageManager.resolveActivity(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        def?.activityInfo?.packageName?.let { homePackages.add(it) }
    }

    private fun isRealLaunchableApp(pkg: String): Boolean {
        launchableCache[pkg]?.let { return it }
        val launchable = try {
            packageManager.getLaunchIntentForPackage(pkg) != null
        } catch (_: Throwable) {
            false
        }
        if (launchableCache.size > 120) {
            launchableCache.clear()
        }
        launchableCache[pkg] = launchable
        return launchable
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

    private fun screenHeight(): Int = resources.displayMetrics.heightPixels

    private fun hideAll() {
        val view = activeView ?: return
        activeView = null
        isExpanded = false
        try {
            wm?.removeViewImmediate(view)
        } catch (_: Throwable) {
            try {
                wm?.removeView(view)
            } catch (_: Throwable) {
            }
        }
    }

    private fun showHandle() {
        hideAll()
        val manager = wm ?: return
        val accent = Prefs.getAccentColor(this)
        val right = Prefs.isSideRight(this)
        val isPill = Prefs.isStylePill(this)
        val alphaFrac = Prefs.getIdleAlpha(this) / 100f
        val scale = Prefs.getIconSizeDp(this) / 62f

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            alpha = alphaFrac
            // Area tactil comoda sin invadir la pantalla
            setPadding(
                if (right) dp(12) else 0,
                dp(10),
                if (right) 0 else dp(12),
                dp(10)
            )
        }

        if (isPill) {
            val pillW = dp((30 * scale).toInt().coerceIn(26, 42))
            val pillH = dp((92 * scale).toInt().coerceIn(76, 126))
            val pill = TextView(this).apply {
                text = if (right) "«" else "»"
                textSize = 20f
                setTextColor(accent)
                gravity = Gravity.CENTER
                width = pillW
                height = pillH
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#EB080A0F"))
                    setStroke(dp(2), accent)
                    val r = dp(14).toFloat()
                    cornerRadii = if (right) {
                        floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r)
                    } else {
                        floatArrayOf(0f, 0f, r, r, r, r, 0f, 0f)
                    }
                }
            }
            container.addView(pill)
        } else {
            val lineW = dp((7 * scale).toInt().coerceIn(6, 11))
            val lineH = dp((98 * scale).toInt().coerceIn(80, 134))
            val line = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(lineW, lineH)
                background = GradientDrawable().apply {
                    setColor(accent)
                    cornerRadius = dp(5).toFloat()
                }
            }
            container.addView(line)
        }

        container.setOnClickListener { showPanel() }

        val yPos = (screenHeight() * Prefs.getVerticalPercent(this) / 100) - dp(56)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = (if (right) Gravity.END else Gravity.START) or Gravity.TOP
            x = 0
            y = yPos.coerceAtLeast(dp(40))
        }

        try {
            manager.addView(container, params)
            activeView = container
            isExpanded = false
        } catch (_: Throwable) {
        }
    }

    private fun showPanel() {
        hideAll()
        val manager = wm ?: return
        val accent = Prefs.getAccentColor(this)
        val right = Prefs.isSideRight(this)
        val pinned = Prefs.getPinnedApps(this)
        val iconSize = dp(Prefs.getIconSizeDp(this))
        val iconPad = dp(6)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F2080A0F"))
                setStroke(dp(2), accent)
                val r = dp(20).toFloat()
                cornerRadii = if (right) {
                    floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r)
                } else {
                    floatArrayOf(0f, 0f, r, r, r, r, 0f, 0f)
                }
            }
            setOnTouchListener { _, ev ->
                if (ev.action == MotionEvent.ACTION_OUTSIDE) {
                    showHandle()
                    true
                } else {
                    false
                }
            }
        }

        // Barra superior tactil para plegar rapidamente
        val topBar = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(4)).apply {
                bottomMargin = dp(12)
            }
            background = GradientDrawable().apply {
                setColor(accent)
                cornerRadius = dp(3).toFloat()
            }
            setOnClickListener { showHandle() }
        }
        root.addView(topBar)

        val listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        if (pinned.isEmpty()) {
            val emptyTxt = TextView(this).apply {
                text = "+"
                textSize = 26f
                setTextColor(accent)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(iconSize, iconSize)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#141B29"))
                    setStroke(dp(1), accent)
                    cornerRadius = dp(14).toFloat()
                }
                setOnClickListener { openSettings() }
            }
            listContainer.addView(emptyTxt)
        } else {
            val pm = packageManager
            for (pkg in pinned) {
                val icon = try {
                    pm.getApplicationIcon(pkg)
                } catch (_: Throwable) {
                    continue
                }
                val item = ImageView(this).apply {
                    setImageDrawable(icon)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setPadding(iconPad, iconPad, iconPad, iconPad)
                    layoutParams = LinearLayout.LayoutParams(iconSize, iconSize).apply {
                        bottomMargin = dp(10)
                    }
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#141B29"))
                        setStroke(dp(1), Color.parseColor("#33FFFFFF"))
                        cornerRadius = dp(16).toFloat()
                    }
                    setOnClickListener { launchApp(pkg) }
                }
                listContainer.addView(item)
            }
        }

        val maxListHeight = (screenHeight() * 0.65f).toInt()
        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            addView(listContainer)
        }
        root.addView(scroll)

        val divider = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(1)).apply {
                topMargin = dp(4)
                bottomMargin = dp(10)
            }
            setBackgroundColor(Color.parseColor("#30FFFFFF"))
        }
        root.addView(divider)

        val gearBtn = TextView(this).apply {
            text = "⚙"
            textSize = 22f
            setTextColor(accent)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(iconSize, dp(46))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#141B29"))
                setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
                cornerRadius = dp(14).toFloat()
            }
            setOnClickListener { openSettings() }
        }
        root.addView(gearBtn)

        val yPos = (screenHeight() * Prefs.getVerticalPercent(this) / 100) - dp(160)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = (if (right) Gravity.END else Gravity.START) or Gravity.TOP
            x = 0
            y = yPos.coerceIn(dp(40), (screenHeight() - maxListHeight).coerceAtLeast(dp(40)))
        }

        try {
            manager.addView(root, params)
            activeView = root
            isExpanded = true
        } catch (_: Throwable) {
        }
    }

    private fun launchApp(pkg: String) {
        onHomeScreen = false
        hideAll()
        val intent = packageManager.getLaunchIntentForPackage(pkg) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        try {
            startActivity(intent)
        } catch (_: Throwable) {
        }
    }

    private fun openSettings() {
        onHomeScreen = false
        hideAll()
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        try {
            startActivity(intent)
        } catch (_: Throwable) {
        }
    }
}
