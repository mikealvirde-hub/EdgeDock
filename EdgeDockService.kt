package com.edgedock.gamer

import android.accessibilityservice.AccessibilityService
import android.content.Intent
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
    private val homePackages = HashSet<String>(4)

    override fun onServiceConnected() {
        super.onServiceConnected()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        refreshHomePackages()
        Prefs.sp(this).registerOnSharedPreferenceChangeListener(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return

        // Ignorar nuestra propia ventana overlay para no crear bucles
        if (pkg == packageName && activeView != null && onHomeScreen) return

        val isHome = homePackages.contains(pkg)
        if (isHome) {
            onHomeScreen = true
            if (Prefs.isEnabled(this)) {
                if (activeView == null) {
                    showHandle()
                }
            } else {
                hideAll()
            }
        } else {
            // Al abrir cualquier juego o app: desmontaje total (0 RAM de vistas, 0 area tactil)
            if (onHomeScreen || activeView != null) {
                onHomeScreen = false
                hideAll()
            }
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
        Prefs.sp(this).unregisterOnSharedPreferenceChangeListener(this)
        hideAll()
        wm = null
        super.onDestroy()
    }

    private fun refreshHomePackages() {
        homePackages.clear()
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val list = if (Build.VERSION.SDK_INT >= 33) {
            packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        for (ri in list) {
            ri.activityInfo?.packageName?.let { homePackages.add(it) }
        }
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

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            alpha = alphaFrac
            setPadding(
                if (right) dp(6) else 0,
                dp(8),
                if (right) 0 else dp(6),
                dp(8)
            )
        }

        if (isPill) {
            val pill = TextView(this).apply {
                text = if (right) "‹" else "›"
                textSize = 18f
                setTextColor(accent)
                gravity = Gravity.CENTER
                width = dp(24)
                height = dp(64)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#E6080A0F"))
                    setStroke(dp(1), accent)
                    val r = dp(12).toFloat()
                    cornerRadii = if (right) {
                        floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r)
                    } else {
                        floatArrayOf(0f, 0f, r, r, r, r, 0f, 0f)
                    }
                }
            }
            container.addView(pill)
        } else {
            val line = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(5), dp(68))
                background = GradientDrawable().apply {
                    setColor(accent)
                    cornerRadius = dp(4).toFloat()
                }
            }
            container.addView(line)
        }

        container.setOnClickListener { showPanel() }

        val yPos = (screenHeight() * Prefs.getVerticalPercent(this) / 100) - dp(40)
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

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(8), dp(10), dp(8), dp(10))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F0080A0F"))
                setStroke(dp(1), accent)
                val r = dp(16).toFloat()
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

        // Indicador superior minimalista
        val topBar = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(24), dp(3)).apply {
                bottomMargin = dp(8)
            }
            background = GradientDrawable().apply {
                setColor(accent)
                cornerRadius = dp(2).toFloat()
            }
        }
        root.addView(topBar)

        val listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        if (pinned.isEmpty()) {
            val emptyTxt = TextView(this).apply {
                text = "+"
                textSize = 20f
                setTextColor(accent)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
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
                    setPadding(dp(4), dp(4), dp(4), dp(4))
                    layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply {
                        bottomMargin = dp(8)
                    }
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#141B29"))
                        setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                        cornerRadius = dp(12).toFloat()
                    }
                    setOnClickListener { launchApp(pkg) }
                }
                listContainer.addView(item)
            }
        }

        val maxListHeight = (screenHeight() * 0.55f).toInt()
        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            addView(listContainer)
        }
        root.addView(scroll)

        // Separador sutil
        val divider = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(1)).apply {
                topMargin = dp(4)
                bottomMargin = dp(6)
            }
            setBackgroundColor(Color.parseColor("#28FFFFFF"))
        }
        root.addView(divider)

        // Boton ajustes / agregar apps
        val gearBtn = TextView(this).apply {
            text = "⚙"
            textSize = 16f
            setTextColor(accent)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(36))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#141B29"))
                cornerRadius = dp(10).toFloat()
            }
            setOnClickListener { openSettings() }
        }
        root.addView(gearBtn)

        val yPos = (screenHeight() * Prefs.getVerticalPercent(this) / 100) - dp(120)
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
        // Ocultado inmediato antes de lanzar para evitar parpadeos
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
