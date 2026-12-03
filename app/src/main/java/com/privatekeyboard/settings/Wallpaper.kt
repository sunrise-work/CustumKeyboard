package com.privatekeyboard.settings

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File

private const val WALLPAPER_NAME = "wallpaper.jpg"
private const val MAX_WALLPAPER_SIDE = 1440

/** Файл обоев во внутреннем хранилище приложения. Не пропадает после перезагрузки. */
fun wallpaperFile(context: Context): File = File(context.filesDir, WALLPAPER_NAME)

/** Копирует выбранное фото в файл обоев. Вызывать на IO-потоке. Возвращает false при ошибке. */
fun saveWallpaper(context: Context, uri: Uri): Boolean {
    return runCatching {
        val input = context.contentResolver.openInputStream(uri) ?: return@runCatching false
        input.use { stream ->
            wallpaperFile(context).outputStream().use { output -> stream.copyTo(output) }
        }
        true
    }.getOrDefault(false)
}

/** Удаляет файл обоев. Вызывать на IO-потоке. */
fun deleteWallpaper(context: Context) {
    wallpaperFile(context).delete()
}

/**
 * Декодирует обои с уменьшением до MAX_WALLPAPER_SIDE, чтобы не тратить память.
 * Возвращает null, если файла нет или он не читается. Вызывать на IO-потоке.
 */
fun decodeWallpaper(context: Context): ImageBitmap? {
    val file = wallpaperFile(context)
    if (!file.exists()) return null
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_WALLPAPER_SIDE) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(file.absolutePath, options)?.asImageBitmap()
    }.getOrNull()
}
