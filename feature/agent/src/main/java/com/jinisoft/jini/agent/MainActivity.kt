package com.jinisoft.jini.agent

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jinisoft.jini.agent.ui.AgentApp
import com.jinisoft.jini.agent.ui.AgentViewModel
import com.jinisoft.jini.core.ui.JiniTheme

/**
 * 지니 에이전트 화면.
 *
 * 통합 앱의 공통 테마([JiniTheme])를 그대로 씁니다. 화면 구성은 [AgentApp] 이 맡고,
 * 이 클래스는 테마·ViewModel 연결만 합니다.
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            JiniTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val viewModel: AgentViewModel = viewModel()
                    AgentApp(viewModel = viewModel)
                }
            }
        }
    }
}
