package com.danielhoop.cardlearning

internal const val QR_PAGE_PREFIX = "CLQR1:"
internal const val DEFAULT_QR_PAGE_BYTE_LIMIT = 1300
internal const val MAX_QR_PAGE_BYTE_LIMIT = 2800

internal fun splitQrPayload(
    payload: String,
    pageByteLimit: Int = DEFAULT_QR_PAGE_BYTE_LIMIT,
): List<String> {
    require(pageByteLimit in 1..MAX_QR_PAGE_BYTE_LIMIT)
    if (payload.toByteArray(Charsets.UTF_8).size <= pageByteLimit) return listOf(payload)
    val parts = mutableListOf<String>()
    var start = 0
    var index = 0
    var bytes = 0
    while (index < payload.length) {
        val codePoint = payload.codePointAt(index)
        val charCount = Character.charCount(codePoint)
        val charBytes = String(Character.toChars(codePoint)).toByteArray(Charsets.UTF_8).size
        if (bytes + charBytes > pageByteLimit && index > start) {
            parts += payload.substring(start, index)
            start = index
            bytes = 0
        }
        bytes += charBytes
        index += charCount
    }
    if (start < payload.length) parts += payload.substring(start)
    val id = java.util.UUID.randomUUID().toString().take(8)
    return parts.mapIndexed { pageIndex, part -> "$QR_PAGE_PREFIX$id:${pageIndex + 1}:${parts.size}:$part" }
}

private data class QrPage(val id: String, val index: Int, val total: Int, val payload: String)

private fun parseQrPage(value: String): QrPage? {
    if (!value.startsWith(QR_PAGE_PREFIX)) return null
    val first = value.indexOf(':', QR_PAGE_PREFIX.length)
    val second = value.indexOf(':', first + 1)
    val third = value.indexOf(':', second + 1)
    if (first < 0 || second < 0 || third < 0) return null
    val index = value.substring(first + 1, second).toIntOrNull() ?: return null
    val total = value.substring(second + 1, third).toIntOrNull() ?: return null
    val id = value.substring(QR_PAGE_PREFIX.length, first)
    if (id.isBlank() || total < 2 || index !in 1..total) return null
    return QrPage(id, index, total, value.substring(third + 1))
}

internal sealed interface QrTransferProgress {
    data class Incomplete(val scanned: Int, val total: Int, val nextPage: Int) : QrTransferProgress
    data class Complete(val payload: String) : QrTransferProgress
    data class Invalid(val reason: String) : QrTransferProgress
}

internal class QrTransferCollector(private val log: (String) -> Unit = {}) {
    private var transferId: String? = null
    private var totalPages = 0
    private val pages = mutableMapOf<Int, String>()

    fun accept(value: String): QrTransferProgress {
        if (!value.startsWith(QR_PAGE_PREFIX)) {
            if (transferId != null) {
                log("Rejected single-page code during transfer=$transferId received=${pages.size}/$totalPages")
                return QrTransferProgress.Invalid("Scan a page from the current transfer.")
            }
            log("Received single-page payload bytes=${value.toByteArray(Charsets.UTF_8).size}")
            return QrTransferProgress.Complete(value)
        }
        val page = parseQrPage(value) ?: run {
            log("Rejected malformed QR page chars=${value.length}")
            return QrTransferProgress.Invalid("This QR code page is invalid.")
        }
        if (transferId != null && (transferId != page.id || totalPages != page.total)) {
            log("Rejected transfer=${page.id} page=${page.index}/${page.total}; expected=$transferId total=$totalPages")
            return QrTransferProgress.Invalid("This page belongs to a different transfer. Scan a page from the current transfer.")
        }
        if (transferId == null) {
            transferId = page.id
            totalPages = page.total
            pages.clear()
        }
        val duplicate = pages.containsKey(page.index)
        pages[page.index] = page.payload
        log("Received transfer=${page.id} page=${page.index}/${page.total} duplicate=$duplicate collected=${pages.size}/$totalPages")
        if (pages.size != totalPages) {
            val nextPage = (1..totalPages).first { it !in pages }
            return QrTransferProgress.Incomplete(pages.size, totalPages, nextPage)
        }
        val payload = (1..totalPages).joinToString("") { pages[it].orEmpty() }
        log("Assembled transfer=$transferId pages=$totalPages bytes=${payload.toByteArray(Charsets.UTF_8).size}")
        reset()
        return QrTransferProgress.Complete(payload)
    }

    fun reset() {
        transferId = null
        totalPages = 0
        pages.clear()
    }
}
