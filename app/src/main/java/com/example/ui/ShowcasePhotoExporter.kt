package com.example.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

/**
 * Native high-resolution Character Showcase PNG exporter & Android Share Sheet dispatcher.
 * Saves cleanly to Pictures/SpinEvo/ (MediaStore on API 29+, app external pictures on API 24-28)
 * and shares via FileProvider without requiring legacy external storage permissions.
 */
object ShowcasePhotoExporter {

    fun saveBitmapToGallery(context: Context, bitmap: Bitmap): Result<String> = runCatching {
        val fileName = "SPIN_EVO_Showcase_${System.currentTimeMillis()}.png"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/SpinEvo")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Không thể tạo ảnh trong Thư viện.")
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: error("Không thể ghi dữ liệu ảnh.")
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Đã lưu ảnh vào Thư viện (Pictures/SpinEvo/$fileName)"
        } else {
            val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir, "SpinEvo")
            if (!dir.exists()) dir.mkdirs()
            val target = File(dir, fileName)
            FileOutputStream(target).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            "Đã lưu ảnh nhân vật: ${target.name}"
        }
    }

    fun shareBitmap(context: Context, bitmap: Bitmap, heroName: String, combatPower: Int): Result<String> = runCatching {
        val exportDir = File(context.cacheDir, "showcase")
        if (!exportDir.exists()) exportDir.mkdirs()
        val outFile = File(exportDir, "spin_evo_showcase_share.png")
        FileOutputStream(outFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "SPIN EVO • $heroName • Chiến Lực $combatPower")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Khoe Nhân Vật SPIN EVO").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        "Đang mở chia sẻ ảnh nhân vật..."
    }
}
