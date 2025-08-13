package com.gureenjr.fixerror

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import java.io.ByteArrayOutputStream

object ImageUtils {
    // Convert bitmap to Base64
    fun bitmapToBase64(bitmap: Bitmap, quality: Int = 80, maxSizeKB: Int = 200): String {
        val outputStream = ByteArrayOutputStream()
        var qualityLevel = quality

        // Compress until under size limit
        do {
            outputStream.reset()
            bitmap.compress(Bitmap.CompressFormat.JPEG, qualityLevel, outputStream)
            qualityLevel -= 5
        } while (outputStream.toByteArray().size / 1024 > maxSizeKB && qualityLevel > 20)

        return Base64.encodeToString(outputStream.toByteArray(), Base64.DEFAULT)
    }

    // Convert Base64 to bitmap
    fun base64ToBitmap(base64Str: String): Bitmap {
        val decodedBytes = Base64.decode(base64Str, Base64.DEFAULT)
        return BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
    }
}