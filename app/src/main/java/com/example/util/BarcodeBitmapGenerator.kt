package com.example.util

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.data.BarcodeFormatType
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix

object BarcodeBitmapGenerator {

    fun validatePayload(value: String, format: BarcodeFormatType): String? {
        val clean = value.trim()
        if (clean.isEmpty()) return "Barcode value cannot be empty."
        if (clean.length > 120) return "Barcode value must be 120 characters or fewer."
        return when (format) {
            BarcodeFormatType.EAN_13 -> {
                if (!clean.all { it.isDigit() } || (clean.length != 12 && clean.length != 13)) {
                    "EAN-13 requires 12 or 13 numeric digits."
                } else null
            }
            BarcodeFormatType.UPC_A -> {
                if (!clean.all { it.isDigit() } || (clean.length != 11 && clean.length != 12)) {
                    "UPC-A requires 11 or 12 numeric digits."
                } else null
            }
            BarcodeFormatType.CODE_39 -> {
                val allowed = Regex("^[0-9A-Z\\-. $/+%]+$")
                if (!allowed.matches(clean.uppercase())) {
                    "Code 39 allows uppercase letters, digits, spaces, and - . $ / + %."
                } else null
            }
            BarcodeFormatType.CODE_128 -> {
                if (clean.any { it.code < 32 || it.code > 126 }) {
                    "Code 128 supports standard printable ASCII characters."
                } else null
            }
            BarcodeFormatType.QR_CODE, BarcodeFormatType.DATA_MATRIX -> null
        }
    }

    fun generateImageBitmap(
        content: String,
        format: BarcodeFormatType,
        widthPx: Int = if (format.is2D) 420 else 640,
        heightPx: Int = if (format.is2D) 420 else 200
    ): ImageBitmap? {
        val clean = content.trim()
        if (clean.isEmpty()) return null
        val zxingFormat = when (format) {
            BarcodeFormatType.QR_CODE -> BarcodeFormat.QR_CODE
            BarcodeFormatType.CODE_128 -> BarcodeFormat.CODE_128
            BarcodeFormatType.EAN_13 -> BarcodeFormat.EAN_13
            BarcodeFormatType.CODE_39 -> BarcodeFormat.CODE_39
            BarcodeFormatType.UPC_A -> BarcodeFormat.UPC_A
            BarcodeFormatType.DATA_MATRIX -> BarcodeFormat.DATA_MATRIX
        }
        val payload = if (format == BarcodeFormatType.CODE_39) clean.uppercase() else clean
        return try {
            val hints = mapOf(EncodeHintType.MARGIN to 2)
            val matrix: BitMatrix = MultiFormatWriter().encode(
                payload,
                zxingFormat,
                widthPx,
                heightPx,
                hints
            )
            val w = matrix.width
            val h = matrix.height
            val pixels = IntArray(w * h)
            for (y in 0 until h) {
                val offset = y * w
                for (x in 0 until w) {
                    pixels[offset + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE
                }
            }
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
            bitmap.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    fun mlKitFormatToRuleFormat(mlKitFormat: Int): String = when (mlKitFormat) {
        com.google.mlkit.vision.barcode.common.Barcode.FORMAT_QR_CODE -> "QR_CODE"
        com.google.mlkit.vision.barcode.common.Barcode.FORMAT_CODE_128 -> "CODE_128"
        com.google.mlkit.vision.barcode.common.Barcode.FORMAT_EAN_13 -> "EAN_13"
        com.google.mlkit.vision.barcode.common.Barcode.FORMAT_CODE_39 -> "CODE_39"
        com.google.mlkit.vision.barcode.common.Barcode.FORMAT_UPC_A -> "UPC_A"
        com.google.mlkit.vision.barcode.common.Barcode.FORMAT_DATA_MATRIX -> "DATA_MATRIX"
        else -> "OTHER"
    }
}
