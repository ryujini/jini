package com.jinisoft.jinibasket.update

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 업데이트 흐름의 지금 단계. 화면(설정)이 이 값을 지켜보며 그립니다. */
enum class UpdatePhase { IDLE, CHECKING, UP_TO_DATE, AVAILABLE, DOWNLOADING, DOWNLOADED, FAILED }

data class UpdateState(
    val phase: UpdatePhase = UpdatePhase.IDLE,
    /** 화면에 보여 줄 한 줄 안내. */
    val status: String = "",
    /** 내려받는 동안 0f~1f, 크기를 모르면 null. */
    val percent: Float? = null,
    val info: UpdateChecker.Info? = null,
    /** 다 받아 둔 APK 의 경로(설치 버튼용). */
    val readyApkPath: String? = null,
)

/**
 * 업데이트 서비스와 화면이 같은 앱 프로세스에서 도니, 이 객체 하나로 진행 상황을 나눠 봅니다.
 * 서비스는 백그라운드에서도 돌 수 있어서 화면을 다시 열어도 진행률이 그대로 보입니다.
 */
object UpdateBus {

    private val _state = MutableStateFlow(UpdateState())
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    @Synchronized
    fun set(next: UpdateState) {
        _state.value = next
    }

    @Synchronized
    fun update(block: (UpdateState) -> UpdateState) {
        _state.value = block(_state.value)
    }

    fun isDownloading(): Boolean = _state.value.phase == UpdatePhase.DOWNLOADING
}
