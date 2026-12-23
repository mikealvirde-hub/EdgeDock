package com.edgedock.gamer

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var rootLayout: LinearLayout
    private lateinit var statusBadge: TextView
    private lateinit var accessBtn: TextView
    private lateinit var appsContainer: LinearLayout
    private var accentColor: Int = Color.parseColor("#00F0FF")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
    }

    override fun onResume() {
        super.onResume()
        updateServiceStatus()
        renderPinnedApps()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

    private fun cardBg(borderColor: Int = Color.parseColor("#1E293B")): GradientDrawable =
        GradientDrawable().apply {
            setColor(Color.parseColor("#0F1420"))
            setStroke(dp(1), borderColor)
            cornerRadius = dp(14).toFloat()
        }

    private fun chipBg(active: Boolean): GradientDrawable =
        GradientDrawable().apply {
            setColor(if (active) Color.parseColor("#1A2438") else Color.parseColor("#0B0F18"))
            setStroke(dp(1), if (active) accentColor else Color.parseColor("#22304A"))
            cornerRadius = dp(10).toFloat()
        }

    private fun buildUi() {
        accentColor = Prefs.getAccentColor(this)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#080A0F"))
            isVerticalScrollBarEnabled = false
        }

        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(24), dp(18), dp(28))
        }

        // Header
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(18) }
        }

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(this).apply {
            text = "EDGEDOCK"
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.12f
            setTextColor(Color.WHITE)
        })
        titleCol.addView(TextView(this).apply {
            text = "PESTAÑA GAMER • ULTRA-LIGERA"
            textSize = 11f
            letterSpacing = 0.1f
            setTextColor(accentColor)
        })
        headerRow.addView(titleCol)

        statusBadge = TextView(this).apply {
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10), dp(5), dp(10), dp(5))
        }
        headerRow.addView(statusBadge)
        rootLayout.addView(headerRow)

        // Card: Permiso y Activación
        val permCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = cardBg(Color.parseColor("#24324A"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        }

        val toggleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        toggleRow.addView(TextView(this).apply {
            text = "Mostrar pestaña en Inicio"
            textSize = 14f
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        val masterSwitch = Switch(this).apply {
            isChecked = Prefs.isEnabled(this@MainActivity)
            setOnCheckedChangeListener { _, checked ->
                Prefs.setEnabled(this@MainActivity, checked)
            }
        }
        toggleRow.addView(masterSwitch)
        permCard.addView(toggleRow)

        permCard.addView(TextView(this).apply {
            text = "Permanece fija en tu pantalla de inicio y se oculta al 100% al abrir cualquier app o juego."
            textSize = 12f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, dp(6), 0, dp(10))
        })

        accessBtn = TextView(this).apply {
            text = "ACTIVAR SERVICIO DE ACCESIBILIDAD"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#080A0F"))
            setPadding(dp(12), dp(11), dp(12), dp(11))
            background = GradientDrawable().apply {
                setColor(accentColor)
                cornerRadius = dp(10).toFloat()
            }
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        permCard.addView(accessBtn)
        rootLayout.addView(permCard)

        // Card: Apps en la pestaña
        val appsCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = cardBg()
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        }
        appsCard.addView(sectionLabel("APPS EN TU PESTAÑA"))

        appsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(6), 0, dp(10))
        }
        appsCard.addView(appsContainer)

        val addAppBtn = TextView(this).apply {
            text = "+ AGREGAR O QUITAR APPS"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(accentColor)
            setPadding(dp(12), dp(11), dp(12), dp(11))
            background = chipBg(true)
            setOnClickListener { showAppPickerDialog() }
        }
        appsCard.addView(addAppBtn)
        rootLayout.addView(appsCard)

        // Card: Estilo Gamer Minimalista
        val styleCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = cardBg()
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        }

        styleCard.addView(sectionLabel("ACENTO NEÓN"))
        val accentRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8); bottomMargin = dp(14) }
        }
        val currentAccent = Prefs.getAccentIndex(this)
        val accentNames = listOf("Cyan", "Purple", "Green")
        accentNames.forEachIndexed { idx, label ->
            val btn = TextView(this).apply {
                text = label
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(if (idx == currentAccent) accentColor else Color.parseColor("#CBD5E1"))
                setPadding(dp(8), dp(10), dp(8), dp(10))
                background = chipBg(idx == currentAccent)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx > 0) marginStart = dp(8)
                }
                setOnClickListener {
                    Prefs.setAccentIndex(this@MainActivity, idx)
                    buildUi()
                    updateServiceStatus()
                    renderPinnedApps()
                }
            }
            accentRow.addView(btn)
        }
        styleCard.addView(accentRow)

        styleCard.addView(sectionLabel("FORMA DE PESTAÑA"))
        val formRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8); bottomMargin = dp(14) }
        }
        val isPill = Prefs.isStylePill(this)
        formRow.addView(optionBtn("Línea Fina", !isPill) {
            Prefs.setStylePill(this, false)
            buildUi(); updateServiceStatus(); renderPinnedApps()
        })
        formRow.addView(optionBtn("Píldora Táctica", isPill, marginStart = dp(8)) {
            Prefs.setStylePill(this, true)
            buildUi(); updateServiceStatus(); renderPinnedApps()
        })
        styleCard.addView(formRow)

        styleCard.addView(sectionLabel("ORILLA DE PANTALLA"))
        val sideRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8); bottomMargin = dp(14) }
        }
        val isRight = Prefs.isSideRight(this)
        sideRow.addView(optionBtn("Izquierda", !isRight) {
            Prefs.setSideRight(this, false)
            buildUi(); updateServiceStatus(); renderPinnedApps()
        })
        sideRow.addView(optionBtn("Derecha", isRight, marginStart = dp(8)) {
            Prefs.setSideRight(this, true)
            buildUi(); updateServiceStatus(); renderPinnedApps()
        })
        styleCard.addView(sideRow)

        // Tamaño de iconos y pestaña
        val sizeVal = TextView(this).apply {
            text = "TAMAÑO DE ICONOS Y PESTAÑA: ${Prefs.getIconSizeDp(this@MainActivity)}dp"
            textSize = 11f
            letterSpacing = 0.08f
            setTextColor(Color.parseColor("#94A3B8"))
        }
        styleCard.addView(sizeVal)
        styleCard.addView(SeekBar(this).apply {
            max = 40
            progress = (Prefs.getIconSizeDp(this@MainActivity) - 44).coerceIn(0, 40)
            setPadding(0, dp(6), 0, dp(12))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val dpSize = p + 44
                    sizeVal.text = "TAMAÑO DE ICONOS Y PESTAÑA: ${dpSize}dp"
                    if (fromUser) Prefs.setIconSizeDp(this@MainActivity, dpSize)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        })

        // Altura vertical
        val vertVal = TextView(this).apply {
            text = "ALTURA VERTICAL: ${Prefs.getVerticalPercent(this@MainActivity)}%"
            textSize = 11f
            letterSpacing = 0.08f
            setTextColor(Color.parseColor("#94A3B8"))
        }
        styleCard.addView(vertVal)
        styleCard.addView(SeekBar(this).apply {
            max = 70
            progress = (Prefs.getVerticalPercent(this@MainActivity) - 15).coerceIn(0, 70)
            setPadding(0, dp(6), 0, dp(12))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val pct = p + 15
                    vertVal.text = "ALTURA VERTICAL: $pct%"
                    if (fromUser) Prefs.setVerticalPercent(this@MainActivity, pct)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        })

        // Opacidad en reposo
        val alphaVal = TextView(this).apply {
            text = "OPACIDAD EN REPOSO: ${Prefs.getIdleAlpha(this@MainActivity)}%"
            textSize = 11f
            letterSpacing = 0.08f
            setTextColor(Color.parseColor("#94A3B8"))
        }
        styleCard.addView(alphaVal)
        styleCard.addView(SeekBar(this).apply {
            max = 75
            progress = (Prefs.getIdleAlpha(this@MainActivity) - 25).coerceIn(0, 75)
            setPadding(0, dp(6), 0, dp(4))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val a = p + 25
                    alphaVal.text = "OPACIDAD EN REPOSO: $a%"
                    if (fromUser) Prefs.setIdleAlpha(this@MainActivity, a)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        })

        rootLayout.addView(styleCard)

        // Footer
        rootLayout.addView(TextView(this).apply {
            text = "EdgeDock v1.1 • Modo Cero RAM • creador: Mike 🐻"
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#475569"))
            setPadding(0, dp(6), 0, dp(12))
        })

        scroll.addView(rootLayout)
        setContentView(scroll)
    }

    private fun sectionLabel(title: String): TextView = TextView(this).apply {
        text = title
        textSize = 11f
        typeface = Typeface.DEFAULT_BOLD
        letterSpacing = 0.1f
        setTextColor(Color.parseColor("#94A3B8"))
    }

    private fun optionBtn(label: String, active: Boolean, marginStart: Int = 0, onClick: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(if (active) accentColor else Color.parseColor("#CBD5E1"))
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = chipBg(active)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                this.marginStart = marginStart
            }
            setOnClickListener { onClick() }
        }

    private fun isAccessibilityEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val target = "$packageName/${EdgeDockService::class.java.name}"
        val shortTarget = "$packageName/.EdgeDockService"
        return enabled.split(':').any { it.equals(target, true) || it.equals(shortTarget, true) }
    }

    private fun updateServiceStatus() {
        val active = isAccessibilityEnabled()
        statusBadge.text = if (active) "● ACTIVO" else "○ INACTIVO"
        val color = if (active) Color.parseColor("#00FF88") else Color.parseColor("#FF4D6D")
        statusBadge.setTextColor(color)
        statusBadge.background = GradientDrawable().apply {
            setColor(Color.parseColor("#111827"))
            setStroke(dp(1), color)
            cornerRadius = dp(8).toFloat()
        }
        accessBtn.visibility = if (active) View.GONE else View.VISIBLE
    }

    private fun renderPinnedApps() {
        appsContainer.removeAllViews()
        val pinned = Prefs.getPinnedApps(this)
        if (pinned.isEmpty()) {
            appsContainer.addView(TextView(this).apply {
                text = "Aún no agregas apps. Toca el botón de abajo para elegir tus favoritas."
                textSize = 12f
                setTextColor(Color.parseColor("#64748B"))
                setPadding(0, dp(4), 0, dp(4))
            })
            return
        }

        val pm = packageManager
        for (pkg in pinned) {
            val label = try {
                val ai = pm.getApplicationInfo(pkg, 0)
                pm.getApplicationLabel(ai).toString()
            } catch (_: Throwable) {
                pkg
            }

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(8), dp(10), dp(8))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#141B29"))
                    cornerRadius = dp(10).toFloat()
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
            }

            row.addView(TextView(this).apply {
                text = label
                textSize = 13f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(Color.WHITE)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })

            row.addView(TextView(this).apply {
                text = "✕"
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#FF4D6D"))
                setPadding(dp(10), dp(4), dp(4), dp(4))
                setOnClickListener {
                    val updated = Prefs.getPinnedApps(this@MainActivity).filter { it != pkg }
                    Prefs.setPinnedApps(this@MainActivity, updated)
                    renderPinnedApps()
                }
            })

            appsContainer.addView(row)
        }
    }

    private fun showAppPickerDialog() {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= 33) {
            packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(0L)
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
        }

        val entries = resolved
            .mapNotNull { ri ->
                val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == packageName) return@mapNotNull null
                val name = ri.loadLabel(packageManager)?.toString() ?: pkg
                pkg to name
            }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }

        val current = Prefs.getPinnedApps(this).toMutableSet()
        val names = entries.map { it.second }.toTypedArray()
        val checked = BooleanArray(entries.size) { i -> current.contains(entries[i].first) }

        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Elige tus apps favoritas")
            .setMultiChoiceItems(names, checked) { _, which, isChecked ->
                val pkg = entries[which].first
                if (isChecked) current.add(pkg) else current.remove(pkg)
            }
            .setPositiveButton("Guardar") { _, _ ->
                val ordered = entries.map { it.first }.filter { current.contains(it) }
                Prefs.setPinnedApps(this, ordered)
                renderPinnedApps()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }
}
