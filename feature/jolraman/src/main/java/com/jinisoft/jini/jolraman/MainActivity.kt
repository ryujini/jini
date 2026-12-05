package com.jinisoft.jini.jolraman

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.jinisoft.jini.core.ui.JiniTheme
import com.jinisoft.jini.jolraman.ui.JolramanGameUi
import com.jinisoft.jini.jolraman.ui.JolramanScreen

/**
 * 지니졸라맨 화면(가로 모드).
 *
 * 게임 화면은 오래 들여다보는 화면이라 화면 꺼짐을 막고, 앱을 떠날 때 저장합니다.
 * 가로 게임에 방해되지 않게 상태바·내비게이션바를 숨기고(스와이프하면 잠깐 나타남),
 * 앱이 가려지면 배경음악을 멈춥니다.
 */
class MainActivity : ComponentActivity() {

    private lateinit var game: JolramanGameUi

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // 게임 화면은 어두운 판이라 상태바 글자를 밝게.
        window.statusBarColor = Color(0xFF0B0B09).toArgb()
        window.navigationBarColor = Color(0xFF0B0B09).toArgb()

        // 몰입형 전체화면: 가로 화면을 넓게 쓰고, 시스템 바는 가장자리 스와이프로만 꺼냅니다.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        game = JolramanGameUi(this)
        setContent {
            JiniTheme {
                JolramanScreen(game = game, onExit = { finish() })
            }
        }
    }

    override fun onResume() {
        super.onResume()
        game.onResume()
    }

    override fun onPause() {
        super.onPause()
        game.onPause()
    }

    override fun onDestroy() {
        game.onDestroy()
        super.onDestroy()
    }
}
