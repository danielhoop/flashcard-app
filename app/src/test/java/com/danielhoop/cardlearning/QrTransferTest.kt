package com.danielhoop.cardlearning

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.EncodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QrTransferTest {
    @Test
    fun unicodePagesSurviveQrEncodingAndOutOfOrderDuplicateScans() {
        val payload = "{\"type\":\"group\",\"n\":\"日本語 😀\",\"sets\":[\"${"é:日本語😀".repeat(300)}\"]}"
        val pages = splitQrPayload(payload)
        assertTrue(pages.size > 1)
        val collector = QrTransferCollector()
        val decoded = pages.map(::decodeQr)
        val first = decoded.last()
        val progress = collector.accept(first) as QrTransferProgress.Incomplete
        assertEquals(1, progress.scanned)
        assertEquals(progress, collector.accept(first))
        var result: QrTransferProgress = progress
        decoded.dropLast(1).reversed().forEach { result = collector.accept(it) }
        assertEquals(payload, (result as QrTransferProgress.Complete).payload)
    }

    @Test
    fun thresholdCountsUtf8BytesAndDoesNotSplitEmoji() {
        val single = "😀".repeat(325)
        assertEquals(listOf(single), splitQrPayload(single))
        val payload = single + "😀"
        val pages = splitQrPayload(payload)
        assertEquals(2, pages.size)
        val collector = QrTransferCollector()
        collector.accept(decodeQr(pages[0]))
        assertEquals(payload, (collector.accept(decodeQr(pages[1])) as QrTransferProgress.Complete).payload)
    }

    @Test
    fun unrelatedAndMalformedPagesDoNotDiscardReceivedPages() {
        val payload = "x".repeat(1400)
        val pages = splitQrPayload(payload)
        val unrelated = splitQrPayload("y".repeat(1400))
        val collector = QrTransferCollector()
        collector.accept(pages[0])
        assertTrue(collector.accept(unrelated[1]) is QrTransferProgress.Invalid)
        assertTrue(collector.accept("CLQR1:broken") is QrTransferProgress.Invalid)
        assertTrue(collector.accept("single") is QrTransferProgress.Invalid)
        assertEquals(payload, (collector.accept(pages[1]) as QrTransferProgress.Complete).payload)
    }

    private fun decodeQr(payload: String): String {
        val size = 1100
        val matrix = QRCodeWriter().encode(
            payload, BarcodeFormat.QR_CODE, size, size,
            mapOf(EncodeHintType.CHARACTER_SET to "UTF-8", EncodeHintType.MARGIN to 4),
        )
        val pixels = IntArray(size * size) { index ->
            if (matrix[index % size, index / size]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        }
        return QRCodeReader().decode(
            BinaryBitmap(HybridBinarizer(RGBLuminanceSource(size, size, pixels))),
        ).text
    }
}
