package com.example.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.InputStream
import java.util.EnumMap

object QrCodeHelper {

    /** O "=" separa o código do endereço: versões antigas do app também o encontram ao colar o link. */
    private const val LINK_PREFIX = "fittreino://treino?c="

    /** Câmeras só sabem qual app abrir se o QR Code for um link. */
    fun linkFor(code: String): String = LINK_PREFIX + code

    /** Texto do QR Code de uma foto ou imagem, ou null se não há um legível. */
    fun readQrCode(open: () -> InputStream?): String? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open()?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val largest = maxOf(bounds.outWidth, bounds.outHeight)
        if (largest <= 0) return null
        // Foto de tela pode ter ondulações que somem em um tamanho menor
        return PHOTO_SIZES.map { limit -> generateSequence(1) { it * 2 }.first { largest / it <= limit } }
            .distinct()
            .firstNotNullOfOrNull { sample ->
                val options = BitmapFactory.Options().apply { inSampleSize = sample }
                open()?.use { BitmapFactory.decodeStream(it, null, options) }?.let(::decode)
            }
    }

    private val PHOTO_SIZES = listOf(3000, 1500, 800)

    private fun decode(bitmap: Bitmap): String? {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val source = RGBLuminanceSource(bitmap.width, bitmap.height, pixels)
        bitmap.recycle()
        val hints = mapOf(DecodeHintType.TRY_HARDER to true)
        return listOf(HybridBinarizer(source), GlobalHistogramBinarizer(source)).firstNotNullOfOrNull {
            try {
                QRCodeReader().decode(BinaryBitmap(it), hints).text
            } catch (_: ReaderException) {
                null
            }
        }
    }

    fun generateQrBitmap(
        content: String,
        size: Int = 1024,
        foregroundColor: Int = Color.BLACK,
        backgroundColor: Int = Color.WHITE
    ): Bitmap? {
        return try {
            // Nível L: maior capacidade; o código é lido de uma tela, sem risco de dano
            val hints = EnumMap<EncodeHintType, Any>(EncodeHintType::class.java).apply {
                put(EncodeHintType.CHARACTER_SET, "UTF-8")
                put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.L)
                put(EncodeHintType.MARGIN, 2)
            }
            val bitMatrix = QRCodeWriter().encode(
                content,
                BarcodeFormat.QR_CODE,
                size,
                size,
                hints
            )
            val width = bitMatrix.width
            val height = bitMatrix.height
            val pixels = IntArray(width * height)

            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (bitMatrix.get(x, y)) foregroundColor else backgroundColor
                }
            }

            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, width, 0, 0, width, height)
            }
        } catch (e: Exception) {
            null
        }
    }
}
