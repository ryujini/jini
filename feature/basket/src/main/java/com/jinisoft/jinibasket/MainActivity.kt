package com.jinisoft.jinibasket

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import com.jinisoft.jini.core.ui.JiniTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.lifecycleScope
import com.jinisoft.jinibasket.ui.JiniBasketApp
import com.jinisoft.jinibasket.update.AppVisibility
import com.jinisoft.jinibasket.update.UpdateAutoCheck
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 게임 중 화면이 꺼지지 않게 합니다.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            // v1.0.3: 바구니만의 우주빛 테마는 주석으로 막고, 통합 앱의 공통 테마를 씁니다.
            // (게임 화면의 판·과일 그림은 게임 그림이라 그대로 두고, 바탕·표면 톤만 맞춥니다.)
            // MaterialTheme(
            //     colorScheme = darkColorScheme(
            //         primary = Color(0xFF4CF0D4),
            //         background = Color(0xFF080D24),
            //         surface = Color(0xFF101940)
            //     )
            // ) {
            //     Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF080D24)) {
            //         JiniBasketApp()
            //     }
            // }
            JiniTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    JiniBasketApp()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // 다운로드가 끝났을 때 앱이 화면에 보이는지 서비스가 알아야 합니다.
        AppVisibility.onActivityStarted()

        // 앱을 켤 때 조용히 새 버전을 확인하고, 있으면 사용자 조작 없이 미리 받아 둡니다.
        // 다 받으면 게임 화면이 '지금 바로 업데이트할까요?' 를 물어봅니다.
        // (화면이 실제로 보이는 onStart 에서 시작해야 안드로이드 12+ 의 백그라운드 서비스 시작 제한에 걸리지 않습니다.)
        lifecycleScope.launch {
            UpdateAutoCheck.checkOnLaunch(this@MainActivity, UpdateAutoCheck.appVersion(this@MainActivity))
        }
    }

    override fun onStop() {
        AppVisibility.onActivityStopped()
        super.onStop()
    }
}
