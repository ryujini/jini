package com.ryujini.jiniphoto.retouch

import android.content.Context
import android.graphics.Bitmap
import com.ryujini.jiniphoto.engine.OnDeviceEditor
import java.io.Closeable

/**
 * 사진 한 장을 스튜디오 보정합니다. (Bitmap ↔ MediaPipe ↔ 순수 계산)
 *
 * 처리용 사본의 긴 변은 품질 모드에 따라 1280(빠른 보정) / 1600(고퀄리티)입니다.
 * 백그라운드 서비스는 [maxDim] 으로 더 큰 값(2048)을 줘서 고화질로 처리합니다.
 * 분석(MediaPipe)은 품질별로 한 번만 열어 재사용하고, 앱을 닫을 때 정리합니다.
 */
class StudioPortraitEnhancer(private val context: Context) : Closeable {

    data class Result(
        val bitmap: Bitmap,
        val faceCount: Int,
        val bodyAdjusted: Boolean,
        /** 증명·여권 규격으로 잘라 냈는지 */
        val cropped: Boolean = false
    )

    private var analyzer: MediaPipeAnalyzer? = null
    private var analyzerQuality: RetouchQuality? = null

    fun enhance(
        source: Bitmap,
        settings: RetouchSettings,
        quality: RetouchQuality,
        progress: (String) -> Unit = {},
        maxDim: Int = quality.workMaxDim
    ): Result {
        val work = OnDeviceEditor.workCopy(source, maxDim)
        val width = work.width
        val height = work.height
        val pixels = IntArray(width * height)
        work.getPixels(pixels, 0, width, 0, 0, width, height)

        val engine = analyzerFor(quality)
        val analysis = engine.analyze(work, progress)

        // v1.0.6 — 인물 보정 단추 한 번으로 잡티·수염 자국·얼굴선·체형을 먼저 자동으로 다듬습니다.
        // MediaPipe 가 이미 찾은 얼굴·포즈·사람 마스크를 그대로 써서 APK 를 키우지 않으며,
        // '피부만 깔끔' 처럼 윤곽을 건드리지 않는 설정이면 슬림은 건너뜁니다.
        if (analysis.faces.isNotEmpty() || analysis.personMask != null) {
            progress("잡티·수염 자국·얼굴선을 자동으로 다듬는 중…")
            AutoPortrait.apply(
                pixels = pixels,
                w = width,
                h = height,
                faces = analysis.faces,
                pose = analysis.pose,
                mask = analysis.personMask,
                slimStrength = if (settings.warpsNothing) 0f else AutoPortrait.DEFAULT_SLIM,
                blemishStrength = ((settings.fineMix + settings.broadMix) / 2f).coerceIn(0.2f, 0.8f),
                shaveStrength = AutoPortrait.DEFAULT_SHAVE
            )
        }

        progress("5차 스무스스텝으로 윤곽을 다듬는 중…")
        val output = StudioPipeline().run(
            StudioPipeline.Input(
                pixels = pixels,
                width = width,
                height = height,
                faces = analysis.faces,
                pose = analysis.pose,
                personMask = analysis.personMask,
                settings = settings,
                quality = quality
            )
        )
        progress("2단 주파수로 피부를 정리하는 중…")
        val result = Bitmap.createBitmap(output.pixels, output.width, output.height, Bitmap.Config.ARGB_8888)
        return Result(
            bitmap = result,
            faceCount = analysis.faces.size,
            bodyAdjusted = analysis.personMask != null && analysis.pose.isNotEmpty() &&
                settings.bodySlimStrength > 0f,
            cropped = output.cropped
        )
    }

    private fun analyzerFor(quality: RetouchQuality): MediaPipeAnalyzer {
        val current = analyzer
        if (current != null && analyzerQuality == quality) return current
        runCatching { current?.close() }
        val created = MediaPipeAnalyzer(context, quality)
        analyzer = created
        analyzerQuality = quality
        return created
    }

    override fun close() {
        runCatching { analyzer?.close() }
        analyzer = null
        analyzerQuality = null
    }
}
