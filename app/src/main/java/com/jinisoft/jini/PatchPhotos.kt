package com.jinisoft.jini

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.jinisoft.jini.core.crashlog.JiniCrashLogging
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * v1.0.16 (이슈 #5): 개선사항에 붙이는 **사진**.
 *
 * - 고른 사진은 권한 없이 읽을 수 있는 `ActivityResultContracts.GetContent` 로 받아
 *   기기 안(`filesDir/logs/attachments/`)으로 복사하며, 긴 쪽을 1600px 로 줄여 저장합니다
 *   (이슈로 올릴 때 본문이 무거워지지 않게).
 * - 파일은 오류 기록과 같은 곳에 두므로, 오류 로그를 모아 보낼 때 사진도 함께 따라갑니다.
 * - 목록에는 작은 썸네일로만 보여 줍니다(원본을 화면에 크게 올리지 않아 메모리를 아낌).
 */
object PatchPhotos {

    /** 한 번에 붙일 수 있는 사진 수. */
    const val MAX_COUNT = 3

    /** 저장할 때 긴 쪽 최대 길이(px). */
    private const val MAX_EDGE = 1600

    private const val JPEG_QUALITY = 85

    /** 썸네일 긴 쪽 최대 길이(px). */
    private const val THUMB_EDGE = 220

    /** 기기에 쌓아 둘 사진 최대 개수(오래된 것부터 지웁니다). */
    private const val MAX_STORED = 30

    fun attachmentsDir(context: Context): File =
        JiniCrashLogging.attachmentsDir(context).apply { runCatching { mkdirs() } }

    /**
     * 고른 사진을 기기 저장소로 가져옵니다. 실패하면 null.
     * (사진 선택 화면에서 돌아온 뒤 **백그라운드 스레드**에서 부릅니다 — 크기 줄이기가 들어 있습니다.)
     */
    fun import(context: Context, uri: Uri): File? {
        val dir = attachmentsDir(context)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_EDGE) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = runCatching {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        }.getOrNull() ?: return null

        val scaled = scaleToFit(decoded)
        return try {
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US).format(Date())
            var target = File(dir, "photo_$stamp.jpg")
            var index = 1
            while (target.exists()) target = File(dir, "photo_${stamp}_${index++}.jpg")
            val flat = flatten(scaled)
            try {
                target.outputStream().use { flat.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
            } finally {
                if (flat !== scaled) flat.recycle()
            }
            target
        } catch (t: Throwable) {
            null
        } finally {
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()
        }
    }

    /** 목록에 보여 줄 작은 그림. 실패하면 null. */
    fun thumbnail(file: File): ImageBitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= THUMB_EDGE) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(file.absolutePath, options)?.asImageBitmap()
    }.getOrNull()

    /** 오래된 사진을 지워 저장 공간을 지킵니다(기록은 파일 이름만 가지고 있으므로 지워져도 무해). */
    fun prune(context: Context) {
        runCatching {
            val files = attachmentsDir(context).listFiles { f -> f.isFile }?.sortedByDescending { it.lastModified() }
                ?: return
            files.drop(MAX_STORED).forEach { it.delete() }
        }
    }

    private fun scaleToFit(source: Bitmap): Bitmap {
        val longEdge = maxOf(source.width, source.height)
        if (longEdge <= MAX_EDGE) return source
        val ratio = MAX_EDGE.toFloat() / longEdge
        val width = (source.width * ratio).toInt().coerceAtLeast(1)
        val height = (source.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, width, height, true)
    }

    /** 투명한 사진을 JPEG 로 저장하면 검게 나오므로 흰 바탕을 깔아 평평하게 만듭니다. */
    private fun flatten(source: Bitmap): Bitmap {
        if (!source.hasAlpha()) return source
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        Canvas(out).apply {
            drawColor(Color.WHITE)
            drawBitmap(source, 0f, 0f, null)
        }
        return out
    }
}
