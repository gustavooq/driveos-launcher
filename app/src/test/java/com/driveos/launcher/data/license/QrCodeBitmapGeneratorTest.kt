package com.driveos.launcher.data.license

import com.google.zxing.BinaryBitmap
import com.google.zxing.LuminanceSource
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.assertEquals
import org.junit.Test

class QrCodeBitmapGeneratorTest {

    @Test
    fun `whatsapp purchase qr code round-trips to exact url and message`() {
        val matrix = QrCodeBitmapGenerator.encodeQrMatrix(PRO_PURCHASE_WHATSAPP_URL, 360)
        val bitmap = BinaryBitmap(HybridBinarizer(BitMatrixLuminanceSource(matrix)))
        val decoded = QRCodeReader().decode(bitmap).text

        assertEquals(
            "https://wa.me/5588981013722?text=Quero%20comprar%20a%20vers%C3%A3o%20PRO%20do%20launcher",
            decoded
        )
    }

    private class BitMatrixLuminanceSource(
        private val matrix: BitMatrix
    ) : LuminanceSource(matrix.width, matrix.height) {

        override fun getRow(y: Int, row: ByteArray?): ByteArray {
            val out = if (row != null && row.size >= width) row else ByteArray(width)
            for (x in 0 until width) {
                out[x] = if (matrix.get(x, y)) 0 else 0xFF.toByte()
            }
            return out
        }

        override fun getMatrix(): ByteArray {
            val out = ByteArray(width * height)
            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    out[offset + x] = if (matrix.get(x, y)) 0 else 0xFF.toByte()
                }
            }
            return out
        }
    }
}
