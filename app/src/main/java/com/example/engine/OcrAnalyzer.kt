package com.example.engine

import android.graphics.Bitmap
import android.os.SystemClock
import com.example.domain.model.OcrBlockSnapshot
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume

data class OcrAnalysisResult(
    val blocks: List<OcrBlockSnapshot>,
    val bitmapHash: String,
    val durationMs: Long,
    val fromCache: Boolean
)

class OcrAnalyzer {

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    private var lastHash: String? = null
    private var lastCachedBlocks: List<OcrBlockSnapshot> = emptyList()
    private val averageDurationMs = AtomicLong(0L)

    fun lastAverageDurationMs(): Long = averageDurationMs.get()

    suspend fun analyzeBitmap(
        bitmap: Bitmap,
        scale: Float = 0.8f
    ): OcrAnalysisResult {
        val hash = computeBitmapHash(bitmap)
        if (hash == lastHash && lastCachedBlocks.isNotEmpty()) {
            return OcrAnalysisResult(
                blocks = lastCachedBlocks,
                bitmapHash = hash,
                durationMs = 0L,
                fromCache = true
            )
        }

        val startMs = SystemClock.elapsedRealtime()
        val scaledBitmap = scaleBitmap(bitmap, scale)
        val blocks = runCatching {
            recognizeSuspend(scaledBitmap)
        }.getOrElse { emptyList() }

        if (scaledBitmap !== bitmap) {
            scaledBitmap.recycle()
        }

        val elapsed = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L)
        val prevAvg = averageDurationMs.get()
        averageDurationMs.set(if (prevAvg == 0L) elapsed else (prevAvg * 3 + elapsed) / 4)

        lastHash = hash
        lastCachedBlocks = blocks

        return OcrAnalysisResult(
            blocks = blocks,
            bitmapHash = hash,
            durationMs = elapsed,
            fromCache = false
        )
    }

    private suspend fun recognizeSuspend(bitmap: Bitmap): List<OcrBlockSnapshot> =
        suspendCancellableCoroutine { cont ->
            val image = InputImage.fromBitmap(bitmap, 0)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    val list = buildList {
                        visionText.textBlocks.forEach { block ->
                            val rect = block.boundingBox
                            if (block.text.isNotBlank()) {
                                add(
                                    OcrBlockSnapshot(
                                        text = block.text,
                                        confidence = 0.85f,
                                        left = rect?.left ?: 0,
                                        top = rect?.top ?: 0,
                                        right = rect?.right ?: 0,
                                        bottom = rect?.bottom ?: 0
                                    )
                                )
                            }
                        }
                    }
                    if (cont.isActive) cont.resume(list)
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(emptyList())
                }
        }

    private fun scaleBitmap(bitmap: Bitmap, scale: Float): Bitmap {
        val clamped = scale.coerceIn(0.4f, 1.0f)
        if (clamped >= 0.98f) return bitmap
        val targetW = (bitmap.width * clamped).toInt().coerceAtLeast(120)
        val targetH = (bitmap.height * clamped).toInt().coerceAtLeast(120)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun computeBitmapHash(bitmap: Bitmap): String {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return "empty"
        var acc = 17L
        val stepX = (w / 6).coerceAtLeast(1)
        val stepY = (h / 8).coerceAtLeast(1)
        var y = stepY / 2
        while (y < h) {
            var x = stepX / 2
            while (x < w) {
                acc = acc * 31L + bitmap.getPixel(x, y)
                x += stepX
            }
            y += stepY
        }
        return "${w}x${h}_$acc"
    }
}
