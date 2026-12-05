package com.jinisoft.jini.jolraman

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.jinisoft.jini.core.ui.JiniTheme
import com.jinisoft.jini.jolraman.ui.JolramanGameUi
import com.jinisoft.jini.jolraman.ui.JolramanScreen

/**
 * 지니졸라맨 화면.
 *
 * 게임 화면은 오래 들여다보는 화면이라 화면 꺼짐을 막고, 앱을 떠날 때 저장합니다.
 */
class MainActivity : ComponentActivity() {

    private lateinit var game: JolramanGameUi

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // 게임 화면은 어두운 판이라 상태바 글자를 밝게.
        window.statusBarColor = Color(0xFF0B0B09).toArgb()
        window.navigationBarColor = Color(0xFF0B0B09).toArgb()

        game = JolramanGameUi(this)
        setContent {
            JiniTheme {
                JolramanScreen(game = game, onExit = { finish() })
            }
        }
    }

    override fun onPause() {
        super.onPause()
        game.save()
    }
}
