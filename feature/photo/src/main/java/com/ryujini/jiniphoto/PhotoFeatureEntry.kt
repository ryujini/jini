package com.ryujini.jiniphoto

import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.jinisoft.jini.core.common.JiniFeatureEntry
import com.jinisoft.jini.core.common.JiniFeatureIcons
import com.jinisoft.jini.core.common.JiniResourceSpec
import java.io.File

/**
 * 지니포토 — 통합 앱의 기능 진입점.
 *
 * 얼굴 메시·포즈 모델(33MB)은 APK 에 넣지 않고 처음 한 번 내려받습니다.
 * 받는 일은 :core:resources 가 맡고, 화면을 열 때 아직 없으면 안내만 남깁니다
 * (사진 보기·자르기 같은 기본 기능은 모델 없이도 동작합니다).
 */
object PhotoFeatureEntry : JiniFeatureEntry {

    private const val FACE_MODEL = "models/face_landmarker.task"
    private const val POSE_MODEL = "models/pose_landmarker_heavy.task"

    private const val RELEASE_BASE =
        "https://github.com/ryujini/jini/releases/download/v1.0.0"

    override val id: String = "photo"
    override val displayName: String = "지니포토"
    override val description: String = "얼굴·포즈·글자 인식과 사진 보정"
    override val iconKey: String = JiniFeatureIcons.PHOTO

    override val requiredResources: List<JiniResourceSpec> = listOf(
        JiniResourceSpec(
            id = "photo-face-model",
            displayName = "지니포토 얼굴 인식 모델",
            urls = listOf(
                "$RELEASE_BASE/face_landmarker.task",
                "https://storage.googleapis.com/mediapipe-models/face_landmarker/face_landmarker/float16/1/face_landmarker.task"
            ),
            targetPath = FACE_MODEL,
            expectedBytes = 3_758_596L,
            sha256 = "64184e229b263107bc2b804c6625db1341ff2bb731874b0bcc2fe6544e0bc9ff",
            optional = false,
            ownerFeatureId = "photo"
        ),
        JiniResourceSpec(
            id = "photo-pose-model",
            displayName = "지니포토 포즈 인식 모델",
            urls = listOf(
                "$RELEASE_BASE/pose_landmarker_heavy.task",
                "https://storage.googleapis.com/mediapipe-models/pose_landmarker/pose_landmarker_heavy/float16/1/pose_landmarker_heavy.task"
            ),
            targetPath = POSE_MODEL,
            expectedBytes = 30_664_242L,
            sha256 = "64437af838a65d18e5ba7a0d39b465540069bc8aae8308de3e318aad31fcbc7b",
            optional = true,
            ownerFeatureId = "photo"
        )
    )

    override fun launchIntent(context: Context): Intent {
        val missing = requiredResources.any { spec ->
            !File(context.filesDir, "resources/${spec.targetPath}").isFile
        }
        if (missing) {
            Toast.makeText(
                context,
                "지니포토 모델을 내려받는 중입니다. 잠시 뒤 얼굴·포즈 기능이 켜집니다.",
                Toast.LENGTH_LONG
            ).show()
        }
        return Intent(context, MainActivity::class.java)
    }
}
