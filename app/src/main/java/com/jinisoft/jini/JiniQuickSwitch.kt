package com.jinisoft.jini

import android.app.Activity
import android.app.Application
import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.compose.ui.graphics.toArgb
import com.jinisoft.jini.core.common.JiniFeatureEntry
import com.jinisoft.jini.core.ui.JiniAppearance
import com.jinisoft.jini.core.ui.JiniColors
import com.jinisoft.jini.core.ui.JiniFeaturePalette
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 어느 지니 프로그램 화면에서든 한 번에 다른 프로그램으로 넘어가는 단추 (v1.0.4).
 *
 * - 화면 가장자리에 작고 반투명한 '지니' 단추를 띄웁니다. 창 관리자 권한 없이 각 화면의
 *   `android.R.id.content` 위에 겹쳐 놓기만 하므로, 따로 권한을 묻지 않습니다.
 * - 끌어서 위아래·좌우 어디로든 옮길 수 있고, 놓으면 가까운 좌우 가장자리에 붙습니다.
 *   위치(비율)는 앱 공용 SharedPreferences 에 남겨 다음에도 같은 자리에 뜹니다.
 * - 톡 누르면 일곱 프로그램 + 통합 홈이 2열 카드로 뜨고, 한 번 더 누르면 그 화면으로
 *   바로 넘어갑니다(`FLAG_ACTIVITY_REORDER_TO_FRONT` 로 이미 열려 있던 화면은 그대로).
 * - 홈·설정·오류 기록 화면과 작은 창(PiP) 상태에서는 뜨지 않습니다.
 *   설정 › 이동 › '앱 빠른 전환 버튼' 으로 끌 수 있습니다(기본 켜짐).
 */
object JiniQuickSwitch {

    private const val PREFS = "jini_quick_switch"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_X = "button_x_ratio"
    private const val KEY_Y = "button_y_ratio"
    private const val TAG_BUTTON = "jini_quick_switch_button"

    private const val BUTTON_DP = 46
    private const val EDGE_INSET_DP = 4
    private const val SETTING_TITLE = "앱 빠른 전환 버튼"

    /** 평소에는 반투명(0.47)으로 화면을 가리지 않고, 손대는 동안만 또렷하게(1.0) 보입니다. */
    private const val IDLE_ALPHA = 0.47f
    private const val TOUCHED_ALPHA = 1f

    /** 기본 자리: 오른쪽 가장자리, 화면 위에서 62% 지점. */
    private const val DEFAULT_X = 1f
    private const val DEFAULT_Y = 0.62f

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    /** [JiniApp] 에서 한 번 부릅니다. */
    fun install(app: Application) {
        app.registerActivityLifecycleCallbacks(callbacks)
    }

    private val callbacks = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
        override fun onActivityStarted(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

        override fun onActivityResumed(activity: Activity) {
            if (shouldShow(activity)) attach(activity) else detach(activity)
        }

        override fun onActivityPaused(activity: Activity) {
            // 다른 화면으로 넘어가거나 작은 창(PiP)으로 줄어들면 단추를 거둡니다.
            detach(activity)
        }

        override fun onActivityStopped(activity: Activity) = Unit

        override fun onActivityDestroyed(activity: Activity) {
            detach(activity)
        }
    }

    private fun shouldShow(activity: Activity): Boolean {
        if (activity.isFinishing) return false
        if (!isEnabled(activity)) return false
        // 홈·설정·오류 기록 화면에는 이미 프로그램으로 가는 길이 있으니 단추를 띄우지 않습니다.
        if (activity is MainActivity || activity is SettingsActivity || activity is ErrorLogActivity) return false
        // 작은 창(PiP) 에서는 화면을 가리지 않게 합니다.
        if (activity.isInPictureInPictureMode) return false
        return true
    }

    private fun attach(activity: Activity) {
        val root = activity.findViewById<ViewGroup>(android.R.id.content) as? FrameLayout ?: return
        if (root.findViewWithTag<View>(TAG_BUTTON) != null) return

        val button = buildButton(activity)
        button.tag = TAG_BUTTON
        root.addView(button)
        installTouch(activity, root, button)

        root.post { placeFromPrefs(activity, root, button) }
    }

    private fun detach(activity: Activity) {
        val root = activity.findViewById<ViewGroup>(android.R.id.content) as? FrameLayout ?: return
        val button = root.findViewWithTag<View>(TAG_BUTTON) ?: return
        (button.parent as? ViewGroup)?.removeView(button)
    }

    // ── 단추 그리기 ───────────────────────────────────────────────

    private fun buildButton(activity: Activity): View {
        val size = dp(activity, BUTTON_DP)
        return TextView(activity).apply {
            text = "지니"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            includeFontPadding = false
            setPadding(0, 0, 0, 0)
            minimumWidth = 0
            minimumHeight = 0
            // 2026-12-06 리퀴드 글래스: 단색 원 대신 위쪽이 밝게 번지는 유리 원 + 스페큘러 테두리.
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xF23A8F78.toInt(), 0xE61F6F5C.toInt(), 0xE6144F42.toInt())
            ).apply {
                shape = GradientDrawable.OVAL
                setStroke(dp(activity, 1), 0x8CFFFFFF.toInt())
            }
            elevation = dp(activity, 8).toFloat()
            alpha = IDLE_ALPHA
            isClickable = true
            isFocusable = true
            contentDescription = SETTING_TITLE
            layoutParams = FrameLayout.LayoutParams(size, size, Gravity.TOP or Gravity.START)
        }
    }

    private fun installTouch(activity: Activity, root: FrameLayout, button: View) {
        val slop = ViewConfiguration.get(activity).scaledTouchSlop
        var downX = 0f
        var downY = 0f
        var startLeft = 0
        var startTop = 0
        var dragging = false

        button.setOnTouchListener { view, event ->
            val lp = view.layoutParams as? FrameLayout.LayoutParams ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startLeft = lp.leftMargin
                    startTop = lp.topMargin
                    dragging = false
                    view.animate().alpha(TOUCHED_ALPHA).scaleX(1.1f).scaleY(1.1f)
                        .setDuration(90).start()
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (!dragging && (abs(dx) > slop || abs(dy) > slop)) dragging = true
                    if (dragging) {
                        val maxX = (root.width - view.width).coerceAtLeast(0)
                        val maxY = (root.height - view.height).coerceAtLeast(0)
                        lp.leftMargin = (startLeft + dx.toInt()).coerceIn(0, maxX)
                        lp.topMargin = (startTop + dy.toInt()).coerceIn(0, maxY)
                        view.layoutParams = lp
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    view.animate().scaleX(1f).scaleY(1f).alpha(IDLE_ALPHA).setDuration(160).start()
                    if (dragging) {
                        snapToEdge(activity, root, view)
                        savePosition(activity, root, view)
                    } else if (event.actionMasked == MotionEvent.ACTION_UP) {
                        showSwitcher(activity)
                    }
                    true
                }

                else -> false
            }
        }
    }

    private fun snapToEdge(activity: Activity, root: FrameLayout, button: View) {
        val lp = button.layoutParams as? FrameLayout.LayoutParams ?: return
        val inset = dp(activity, EDGE_INSET_DP)
        val maxX = (root.width - button.width).coerceAtLeast(0)
        val centerX = lp.leftMargin + button.width / 2
        lp.leftMargin = if (centerX < root.width / 2) {
            inset.coerceAtMost(maxX)
        } else {
            (maxX - inset).coerceAtLeast(0)
        }
        button.layoutParams = lp
    }

    private fun placeFromPrefs(activity: Activity, root: FrameLayout, button: View) {
        val width = root.width
        val height = root.height
        if (width <= 0 || height <= 0) {
            // 아직 화면 크기를 재기 전이면 한 번 더 기다립니다.
            button.post { placeFromPrefs(activity, root, button) }
            return
        }
        val size = dp(activity, BUTTON_DP)
        val p = prefs(activity)
        val xr = p.getFloat(KEY_X, DEFAULT_X)
        val yr = p.getFloat(KEY_Y, DEFAULT_Y)
        val lp = button.layoutParams as? FrameLayout.LayoutParams ?: return
        val maxX = (width - size).coerceAtLeast(0)
        val maxY = (height - size).coerceAtLeast(0)
        lp.leftMargin = (xr.coerceIn(0f, 1f) * maxX).roundToInt().coerceIn(0, maxX)
        lp.topMargin = (yr.coerceIn(0f, 1f) * maxY).roundToInt().coerceIn(0, maxY)
        button.layoutParams = lp
    }

    private fun savePosition(activity: Activity, root: FrameLayout, button: View) {
        val lp = button.layoutParams as? FrameLayout.LayoutParams ?: return
        val maxX = (root.width - button.width).coerceAtLeast(1)
        val maxY = (root.height - button.height).coerceAtLeast(1)
        prefs(activity).edit()
            .putFloat(KEY_X, lp.leftMargin.toFloat() / maxX)
            .putFloat(KEY_Y, lp.topMargin.toFloat() / maxY)
            .apply()
    }

    // ── 프로그램 고르기 창 ────────────────────────────────────────

    private class Target(
        val name: String,
        val note: String,
        val iconKey: String?,
        val launch: () -> Intent?
    )

    private fun showSwitcher(activity: Activity) {
        if (activity.isFinishing) return

        val configuration = activity.resources.configuration
        val dark = JiniAppearance.isDark(
            JiniAppearance.mode(activity),
            (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        )
        val surface = (if (dark) JiniColors.DarkCard else JiniColors.Card).toArgb()
        val ink = (if (dark) JiniColors.DarkInk else JiniColors.Ink).toArgb()
        val muted = (if (dark) JiniColors.DarkMuted else JiniColors.Muted).toArgb()
        val line = (if (dark) JiniColors.DarkLine else JiniColors.Line).toArgb()
        val chip = (if (dark) JiniColors.DarkGreenSoft else JiniColors.GreenSoft).toArgb()

        val targets = ArrayList<Target>(9)
        targets.add(
            Target(
                name = "통합 홈",
                note = "아홉 프로그램 한눈에 보기",
                iconKey = null,
                launch = { Intent(activity, MainActivity::class.java) }
            )
        )
        JiniFeatureCatalog.registry.features.forEach { feature ->
            targets.add(
                Target(
                    name = feature.displayName,
                    note = feature.description,
                    iconKey = feature.iconKey,
                    launch = { tryLaunch(activity, feature) }
                )
            )
        }

        val dialog = Dialog(activity)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            // 유리 카드: 위는 밝게, 아래는 살짝 가라앉는 반투명 그라데이션 + 흰 테두리.
            background = glassCard(dark, activity)
            setPadding(dp(activity, 18), dp(activity, 16), dp(activity, 18), dp(activity, 16))
            elevation = dp(activity, 18).toFloat()
        }

        val header = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(
            TextView(activity).apply {
                text = "지니 앱 전환"
                setTextColor(ink)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        header.addView(
            TextView(activity).apply {
                text = "✕"
                setTextColor(muted)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                setPadding(dp(activity, 10), dp(activity, 2), dp(activity, 2), dp(activity, 6))
                isClickable = true
                contentDescription = "닫기"
                setOnClickListener { dialog.dismiss() }
            }
        )
        card.addView(header)
        card.addView(
            TextView(activity).apply {
                text = "한 번 눌러 다른 프로그램으로 바로 넘어갑니다"
                setTextColor(muted)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setPadding(0, dp(activity, 2), 0, dp(activity, 10))
            }
        )

        val currentClass = activity.javaClass.name
        targets.chunked(2).forEachIndexed { rowIndex, pair ->
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            pair.forEachIndexed { index, target ->
                val isCurrent = target.launch()?.component?.className == currentClass
                row.addView(
                    buildCell(activity, target, isCurrent, ink, muted, line, chip) {
                        dialog.dismiss()
                        openTarget(activity, target)
                    },
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                )
                if (index == 0 && pair.size == 2) {
                    row.addView(View(activity), LinearLayout.LayoutParams(dp(activity, 8), 1))
                }
            }
            if (pair.size == 1) {
                // 홀수 개일 때 빈 칸을 채워 카드 폭을 맞춥니다.
                row.addView(View(activity), LinearLayout.LayoutParams(0, 1, 1f))
            }
            val rowParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            if (rowIndex > 0) rowParams.topMargin = dp(activity, 8)
            card.addView(row, rowParams)
        }

        dialog.setContentView(card)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(0.32f)
            setGravity(Gravity.CENTER)
            // 안드로이드 12+ 에서는 뒤 화면을 실제로 흐려 유리 느낌을 냅니다(그 아래에서는 조용히 넘어감).
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching {
                    val attrs = attributes
                    attrs.flags = attrs.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                    attrs.blurBehindRadius = dp(activity, 24)
                    attributes = attrs
                }
            }
        }
        dialog.setOnShowListener {
            val metrics = activity.resources.displayMetrics
            val width = minOf((metrics.widthPixels * 0.9f).toInt(), dp(activity, 520))
            dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        dialog.show()
    }

    private fun buildCell(
        activity: Activity,
        target: Target,
        isCurrent: Boolean,
        ink: Int,
        muted: Int,
        line: Int,
        chip: Int,
        onPick: () -> Unit
    ): View {
        val (strong, soft) = if (target.iconKey == null) {
            JiniColors.Green to JiniColors.GreenSoft
        } else {
            JiniFeaturePalette.colors(target.iconKey)
        }
        val letter = if (target.iconKey == null) "홈" else JiniFeaturePalette.letter(target.name, target.iconKey)

        val cell = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = glassCell(chip, line, activity)
            setPadding(dp(activity, 9), dp(activity, 8), dp(activity, 9), dp(activity, 8))
            isClickable = true
            contentDescription = "${target.name} 열기"
            setOnClickListener { onPick() }
        }

        val badgeSize = dp(activity, 28)
        cell.addView(
            TextView(activity).apply {
                text = letter
                gravity = Gravity.CENTER
                setTextColor(strong.toArgb())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                includeFontPadding = false
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(soft.toArgb())
                }
            },
            LinearLayout.LayoutParams(badgeSize, badgeSize).apply {
                marginEnd = dp(activity, 8)
            }
        )

        cell.addView(
            TextView(activity).apply {
                text = target.name
                setTextColor(ink)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )

        if (isCurrent) {
            cell.addView(
                TextView(activity).apply {
                    text = "지금"
                    setTextColor(muted)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                },
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = dp(activity, 4) }
            )
        }
        return cell
    }

    private fun openTarget(activity: Activity, target: Target) {
        val intent = target.launch()
        if (intent == null) {
            Toast.makeText(activity, "${target.name}을(를) 이 기기에서 열 수 없습니다", Toast.LENGTH_SHORT).show()
            return
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        try {
            activity.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(activity, "${target.name} 화면을 찾지 못했습니다", Toast.LENGTH_SHORT).show()
        } catch (e: SecurityException) {
            Toast.makeText(activity, "${target.name}을(를) 열 수 없습니다", Toast.LENGTH_SHORT).show()
        }
    }

    private fun tryLaunch(activity: Activity, feature: JiniFeatureEntry): Intent? = try {
        feature.launchIntent(activity)
    } catch (t: Throwable) {
        null
    }

    // ── 작은 도우미 ──────────────────────────────────────────────

    private fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).roundToInt()

    private fun rounded(color: Int, radiusDp: Int, strokeColor: Int, context: Context): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(context, radiusDp).toFloat()
            setColor(color)
            setStroke(dp(context, 1), strokeColor)
        }

    /** 전환 창의 유리 카드 배경(28dp 모서리·스페큘러 테두리). */
    private fun glassCard(dark: Boolean, context: Context): GradientDrawable {
        val top = if (dark) 0xF22A2A33.toInt() else 0xF2FFFFFF.toInt()
        val bottom = if (dark) 0xE61A1A20.toInt() else 0xE6F3F6F8.toInt()
        val rim = if (dark) 0x59FFFFFF.toInt() else 0xB3FFFFFF.toInt()
        return GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(top, bottom)
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(context, 28).toFloat()
            setStroke(dp(context, 1), rim)
        }
    }

    /** 전환 창 안의 앱 칸(반투명 유리 조각). */
    private fun glassCell(fill: Int, line: Int, context: Context): GradientDrawable {
        // fill 은 테마의 연한 강조색 — 그 위에 흰색을 살짝 섞어 유리 조각처럼 보이게 합니다.
        return GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf((fill and 0x00FFFFFF) or 0x66FFFFFF, (fill and 0x00FFFFFF) or 0x33FFFFFF)
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(context, 16).toFloat()
            setStroke(dp(context, 1), 0x4DFFFFFF)
        }
    }
}
