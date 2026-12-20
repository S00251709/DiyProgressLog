package com.example.diyprogresslog

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.diyprogresslog.data.projectPhotoFile
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ProjectPhoto(photoPath: String) {
    val context = LocalContext.current.applicationContext

    key(photoPath) {
        val preview by produceState<PhotoPreview>(PhotoPreview.Loading, context) {
            value = withContext(Dispatchers.IO) {
                val bitmap = projectPhotoFile(context, photoPath)?.let(::readProjectPhoto)
                if (bitmap == null) PhotoPreview.Unavailable else PhotoPreview.Ready(bitmap)
            }
        }

        when (val photo = preview) {
            PhotoPreview.Loading -> Text("Loading progress photo…")
            PhotoPreview.Unavailable -> Text("Progress photo unavailable.")
            is PhotoPreview.Ready -> Image(
                bitmap = photo.bitmap.asImageBitmap(),
                contentDescription = "Current progress photo",
                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                contentScale = ContentScale.Fit
            )
        }
    }
}

private sealed interface PhotoPreview {
    data object Loading : PhotoPreview
    data object Unavailable : PhotoPreview
    data class Ready(val bitmap: Bitmap) : PhotoPreview
}

private fun readProjectPhoto(file: File): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    val maxEdge = maxOf(bounds.outWidth, bounds.outHeight)
    var sampleSize = 1
    while (maxEdge / sampleSize > 1200) sampleSize *= 2

    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val bitmap = BitmapFactory.decodeFile(file.path, options) ?: return null

    val orientation = try {
        ExifInterface(file.path).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
    } catch (_: IOException) {
        ExifInterface.ORIENTATION_NORMAL
    }

    val transform = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> transform.setScale(-1f, 1f)
        ExifInterface.ORIENTATION_ROTATE_180 -> transform.setRotate(180f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> transform.setScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            transform.setRotate(90f)
            transform.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_ROTATE_90 -> transform.setRotate(90f)
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            transform.setRotate(270f)
            transform.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_ROTATE_270 -> transform.setRotate(270f)
        else -> return bitmap
    }

    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, transform, true)
}
