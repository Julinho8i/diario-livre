package org.opendiario.app.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Pipeline de compressão de fotos anexadas: reduz a maior dimensão para
 * 1920 px e regrava em JPEG (qualidade 85), liberando espaço sem depender
 * de bibliotecas proprietárias de imagem.
 */
class CompressImageWorker(appContext: Context, params: WorkerParameters) :
    CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val path = inputData.getString(KEY_PATH) ?: return@withContext Result.failure()
        val source = File(path)
        if (!source.exists()) return@withContext Result.failure()
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(source.absolutePath, bounds)
            val longest = maxOf(bounds.outWidth, bounds.outHeight)
            var sample = 1
            while (longest / (sample * 2) >= MAX_DIMENSION) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = BitmapFactory.decodeFile(source.absolutePath, options) ?: return@runCatching
            val scaled = if (longest > MAX_DIMENSION) {
                val scale = MAX_DIMENSION.toFloat() / longest
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bounds.outWidth * scale).toInt().coerceAtLeast(1),
                    (bounds.outHeight * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else bitmap
            val tmp = File(source.parentFile, source.name + ".tmp.jpg")
            FileOutputStream(tmp).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            if (scaled !== bitmap) scaled.recycle()
            bitmap.recycle()
            if (!tmp.renameTo(source)) {
                tmp.copyTo(source, overwrite = true)
                tmp.delete()
            }
        }.fold(
            onSuccess = { Result.success() },
            onFailure = { Result.retry() }
        )
    }

    companion object {
        const val KEY_PATH = "path"
        private const val MAX_DIMENSION = 1920

        fun enqueue(context: Context, path: String) {
            val request = OneTimeWorkRequestBuilder<CompressImageWorker>()
                .setInputData(workDataOf(KEY_PATH to path))
                .build()
            WorkManager.getInstance(context).enqueue(request)
        }
    }
}
