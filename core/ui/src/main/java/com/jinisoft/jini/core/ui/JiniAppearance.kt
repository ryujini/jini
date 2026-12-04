package com.jinisoft.jini.core.ui

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 통합 앱 지니의 화면 테마 (v1.0.3).
 *
 * 예전에는 여덟 프로그램이 각자 자기 테마(메모는 갈색 종이, 회의는 남색, 스크랩은 청록,
 * 장기는 금빛…)를 들고 있었습니다. 통합 앱에서는 그 개별 테마를 주석으로 막아 두고,
 * 여기 한 곳에서 고른 테마를 홈과 모든 프로그램이 함께 씁니다.
 *
 * 고른 값은 앱 공용 SharedPreferences(`jini_appearance`)에 남아 다음에 앱을 열 때도 유지됩니다.
 */
enum class JiniThemeMode(val key: String, val label: String, val note: String) {
    SYSTEM("system", "시스템", "폰 설정을 따릅니다"),
    LIGHT("light", "라이트", "밝은 종이 바탕"),
    DARK("dark", "다크", "어두운 화면");

    companion object {
        fun byKey(key: String?): JiniThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

object JiniAppearance {

    private const val PREFS = "jini_appearance"
    private const val KEY_THEME_MODE = "theme_mode"

    /** 아직 아무것도 고르지 않았거나, 다른 화면에서 바뀐 값을 함께 보기 위한 흐름. */
    private val modeFlow = MutableStateFlow<JiniThemeMode?>(null)
    val modeChanges: StateFlow<JiniThemeMode?> = modeFlow.asStateFlow()

    /** 저장된 테마(없으면 시스템). */
    fun saved(context: Context): JiniThemeMode {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return JiniThemeMode.byKey(prefs.getString(KEY_THEME_MODE, JiniThemeMode.SYSTEM.key))
    }

    /** 지금 테마(이번 실행에서 고른 값이 있으면 그것, 없으면 저장 값). */
    fun mode(context: Context): JiniThemeMode = modeFlow.value ?: saved(context)

    /** 테마를 골라 저장합니다. 홈·설정·모든 프로그램 화면이 곧바로 다시 그려집니다. */
    fun setMode(context: Context, mode: JiniThemeMode) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_MODE, mode.key)
            .apply()
        modeFlow.value = mode
    }

    /** 이 테마를 실제로 어두운 화면으로 그릴지. */
    fun isDark(mode: JiniThemeMode, systemInDark: Boolean): Boolean = when (mode) {
        JiniThemeMode.SYSTEM -> systemInDark
        JiniThemeMode.LIGHT -> false
        JiniThemeMode.DARK -> true
    }

    /**
     * 상태바·내비게이션 바 색을 통합 테마에 맞춥니다.
     * View/XML 로 만든 프로그램(브라우저·포토·자막 등)이 홈과 같은 톤으로 보이게 하는 데 씁니다.
     */
    fun applySystemBars(activity: Activity, dark: Boolean) {
        val paper = if (dark) 0xFF12100E.toInt() else 0xFFFBF7F2.toInt()
        @Suppress("DEPRECATION")
        activity.window.statusBarColor = paper
        @Suppress("DEPRECATION")
        activity.window.navigationBarColor = paper
        WindowCompat.getInsetsController(activity.window, activity.window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}

/** 지금 고른 테마(바뀌면 다시 그려집니다). */
@Composable
fun rememberJiniThemeMode(): JiniThemeMode {
    val context = LocalContext.current
    val changed by JiniAppearance.modeChanges.collectAsState()
    val saved = remember(context) { JiniAppearance.saved(context) }
    return changed ?: saved
}

/** 지금 테마가 어두운 화면인지(바뀌면 다시 그려집니다). */
@Composable
fun rememberJiniDarkTheme(): Boolean =
    JiniAppearance.isDark(rememberJiniThemeMode(), androidx.compose.foundation.isSystemInDarkTheme())

/**
 * 홈·설정에 놓는 테마 고르기. 세 칸(시스템·라이트·다크) 중 하나를 누르면 전체에 적용됩니다.
 */
@Composable
fun JiniThemeSwitcher(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val current = rememberJiniThemeMode()
    Row(
        modifier = modifier.semantics { contentDescription = "화면 테마 고르기" },
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        JiniThemeMode.entries.forEach { option ->
            val selected = option == current
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surface
                    )
                    .border(
                        BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline
                        ),
                        RoundedCornerShape(10.dp)
                    )
                    .clickable { JiniAppearance.setMode(context, option) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = option.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
