package com.ryujini.jinijanggi.update

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 업데이트 APK 내려받기 상태.
 *
 * 내려받기는 [UpdateDownloadService] 가 앱 화면과 따로 돌기 때문에, 설정 화면은 이 값을 구독해
 * 진행률·완료·실패를 보여 줍니다. 화면을 닫았다 다시 열어도 진행 상황이 이어집니다.
 */
sealed interface UpdateDownloadState {
    /** 내려받는 중이 아닙니다. */
    data object Idle : UpdateDownloadState

    /** 내려받는 중. [total] 이 -1 이면 전체 크기를 아직 모릅니다. */
    data class Running(val version: String, val done: Long, val total: Long) : UpdateDownloadState {
        val progress: DownloadProgress get() = DownloadProgress(done, total)
    }

    /**
     * 다 받았습니다. [path] 의 APK 로 설치 화면을 띄울 수 있습니다.
     * [auto] 가 true 면 앱이 시작할 때 조용히 미리 받아 둔 것이라, 설치 화면을 곧바로 열지 않고
     * 앱 안에서 "업데이트할까요?" 를 먼저 묻습니다.
     */
    data class Ready(val version: String, val path: String, val auto: Boolean = false) : UpdateDownloadState

    /** 실패했습니다. [message] 는 사용자에게 그대로 보여 줄 한국어 문장입니다. */
    data class Failed(val version: String, val message: String) : UpdateDownloadState
}

/** 앱 안에서 하나뿐인 내려받기 상태 그릇. 서비스가 쓰고 화면이 읽습니다. */
object UpdateDownloadStore {
    private val _state = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    val state: StateFlow<UpdateDownloadState> = _state.asStateFlow()

    fun set(value: UpdateDownloadState) {
        _state.value = value
    }

    fun reset() {
        _state.value = UpdateDownloadState.Idle
    }
}
