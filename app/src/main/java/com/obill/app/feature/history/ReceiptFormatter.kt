package com.obill.app.feature.history

import com.obill.app.data.remote.ReceiptData
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

fun formatReceiptDotMatrix37(raw: String, saleId: Int): String {
    if (raw.isBlank()) return "-"
    val width = 37
    val separator = "=".repeat((width - 3).coerceAtLeast(1))
    val normalized = raw.replace("\r\n", "\n").replace('\r', '\n')
    val parsed = parseReceipt(normalized)
    if (parsed.base.isEmpty() && parsed.usernameGratis == null) return wrapRaw(normalized, width)

    val tanggal = parsed.base["tanggal"] ?: "-"
    val note = buildInvoiceNo(saleId, tanggal)
    val sales = parsed.base["sales"] ?: "-"
    val paket = parsed.base["paket"] ?: parsed.base["nama paket"] ?: "-"
    val total = parsed.base["total"]?.replace("Rp ", "Rp. ") ?: "-"
    val username = parsed.base["username"] ?: parsed.base["nama pengguna"] ?: "-"
    val password = parsed.base["password"] ?: parsed.base["kata sandi"] ?: "-"
    val berlaku = calculateExpiredFromPackage(tanggal, paket)
        ?: parsed.base["berlaku sampai"]
        ?: parsed.base["berakhir pada"]
        ?: "-"

    val out = mutableListOf<String>()
    out += centerText("@onesky.id", width)
    out += ""
    out += separator
    out += lineLR("No. Invoice", note, width)
    out += lineLR("Tanggal", tanggal, width)
    out += lineLR("Sales", sales, width)
    out += separator
    out += lineLR("Nama Paket", paket, width)
    out += lineLR("Total", total, width)
    out += separator
    out += lineLR("Nama Pengguna", username, width)
    out += lineLR("Kata Sandi", password, width)
    out += lineLR("Berakhir pada", berlaku, width)

    val usernameGratis = parsed.usernameGratis
    if (!usernameGratis.isNullOrBlank()) {
        out += separator
        out += lineLR("Username Gratis", usernameGratis, width)
        out += lineLR("Password Gratis", parsed.passwordGratis ?: password, width)
        val berlakuGratis = parsed.berlakuGratis
            ?: calculateExpiredFromPackage(tanggal, paket)
            ?: "-"
        out += lineLR("Berlaku sampai", berlakuGratis, width)
    }

    out += separator
    out += centerText("Terima kasih.", width)
    return out.joinToString("\n")
}

private data class ParsedReceipt(
    val base: Map<String, String>,
    val usernameGratis: String?,
    val passwordGratis: String?,
    val berlakuGratis: String?,
)

private fun parseReceipt(raw: String): ParsedReceipt {
    val base = linkedMapOf<String, String>()
    var usernameGratis: String? = null
    var passwordGratis: String? = null
    var berlakuGratis: String? = null
    var inGratisBlock = false

    raw.split('\n').forEach { line ->
        val idx = line.indexOf(':')
        if (idx <= 0 || idx >= line.length - 1) return@forEach
        val key = line.substring(0, idx).trim().lowercase()
        val value = line.substring(idx + 1).trim()
        if (key.isBlank() || value.isBlank()) return@forEach
        when {
            key.contains("gratis") -> {
                inGratisBlock = true
                when {
                    key.contains("user") || key.contains("pengguna") -> usernameGratis = value
                    key.contains("pass") || key.contains("sandi") -> passwordGratis = value
                    key.contains("berlaku") || key.contains("berakhir") -> berlakuGratis = value
                    else -> if (key !in base) base[key] = value
                }
            }
            inGratisBlock && (key.contains("berlaku") || key.contains("berakhir")) -> {
                // Baris "Berlaku sampai" kedua setelah blok voucher gratis.
                berlakuGratis = value
            }
            else -> {
                // Simpan kemunculan pertama (normal) agar tidak tertimpa baris gratis.
                if (key !in base) base[key] = value
            }
        }
    }
    return ParsedReceipt(base, usernameGratis, passwordGratis, berlakuGratis)
}

/** Preview struk dari `GET api/seller/receipt`, lengkap dengan blok voucher gratis bila ada. */
fun ReceiptData.receiptPreviewWithGratis(): String =
    ensureVoucherGratisBlock(
        preview = receiptPreview.orEmpty(),
        voucherGratis = voucherGratis,
        fallbackPassword = null,
    )

/**
 * Pastikan blok voucher gratis tampil di teks struk.
 * Server sudah menyertakannya di `receipt_preview`; fungsi ini cadangan jika
 * hanya `voucher_gratis` yang tersedia.
 */
fun ensureVoucherGratisBlock(
    preview: String,
    voucherGratis: String?,
    fallbackPassword: String? = null,
): String {
    val voucher = voucherGratis?.trim().orEmpty()
    if (voucher.isEmpty()) return preview
    if (preview.contains("Username Gratis", ignoreCase = true)) return preview
    val alreadyHasGratisLine = preview
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .split('\n')
        .any { line ->
            val idx = line.indexOf(':')
            if (idx <= 0) return@any false
            val key = line.substring(0, idx).trim().lowercase()
            val value = line.substring(idx + 1).trim()
            key.contains("gratis") && value.equals(voucher, ignoreCase = true)
        }
    if (alreadyHasGratisLine) return preview

    val password = fallbackPassword?.trim()?.takeIf { it.isNotEmpty() }
        ?: extractPasswordFromPreview(preview)
        ?: "-"

    return buildString {
        val trimmed = preview.trimEnd()
        if (trimmed.isNotEmpty()) {
            append(trimmed)
            append('\n')
        }
        appendLine("Username Gratis: $voucher")
        append("Password Gratis: $password")
    }
}

private fun extractPasswordFromPreview(preview: String): String? {
    preview.replace("\r\n", "\n").replace('\r', '\n').split('\n').forEach { line ->
        val idx = line.indexOf(':')
        if (idx <= 0 || idx >= line.length - 1) return@forEach
        val key = line.substring(0, idx).trim().lowercase()
        if (key == "password" || key == "kata sandi") {
            return line.substring(idx + 1).trim().takeIf { it.isNotEmpty() }
        }
    }
    return null
}

private fun wrapRaw(raw: String, width: Int): String {
    val out = mutableListOf<String>()
    raw.split('\n').forEach { original ->
        if (original.isEmpty()) {
            out += ""
            return@forEach
        }
        var remaining = original
        while (remaining.length > width) {
            out += remaining.take(width)
            remaining = remaining.drop(width)
        }
        out += remaining
    }
    return out.joinToString("\n")
}

private fun lineLR(left: String, right: String, width: Int): String {
    val l = left.trim()
    val r = right.trim()
    if (l.isEmpty()) return r.take(width)
    if (r.isEmpty()) return l.take(width)

    val minGap = 1
    var rightPart = r
    var maxLeft = width - minGap - rightPart.length

    if (maxLeft <= 0) {
        rightPart = rightPart.takeLast((width - minGap).coerceAtLeast(1))
        maxLeft = width - minGap - rightPart.length
    }

    val leftPart = if (l.length > maxLeft) l.take(maxLeft.coerceAtLeast(1)) else l
    val spaces = (width - leftPart.length - rightPart.length - 3).coerceAtLeast(minGap)
    return leftPart + " ".repeat(spaces) + rightPart
}

private fun centerText(text: String, width: Int): String {
    if (text.length >= width) return text.take(width)
    val leftPad = (width - text.length) / 2
    return " ".repeat(leftPad) + text
}

private fun buildInvoiceNo(saleId: Int, tanggal: String): String {
    val parsedDate = parseAnyDate(tanggal)
    val month = if (parsedDate != null) {
        SimpleDateFormat("MM", Locale.US).format(parsedDate)
    } else {
        SimpleDateFormat("MM", Locale.US).format(Calendar.getInstance().time)
    }
    val year = if (parsedDate != null) {
        SimpleDateFormat("yyyy", Locale.US).format(parsedDate)
    } else {
        SimpleDateFormat("yyyy", Locale.US).format(Calendar.getInstance().time)
    }
    return "$saleId/TRX/$month/$year"
}

private fun parseAnyDate(raw: String): java.util.Date? {
    val value = raw.trim()
    if (value.isEmpty()) return null
    val patterns = listOf(
        "yyyy-MM-dd HH:mm:ss",
        "yyyy-MM-dd HH:mm",
        "dd MMM yyyy HH:mm:ss",
        "dd MMM yyyy HH:mm",
    )
    val locales = listOf(Locale.ENGLISH, Locale("id", "ID"))
    return patterns.asSequence().flatMap { pattern ->
        locales.asSequence().mapNotNull { locale ->
            runCatching { SimpleDateFormat(pattern, locale).parse(value) }.getOrNull()
        }
    }.firstOrNull()
}

private fun calculateExpiredFromPackage(tanggal: String, paket: String): String? {
    val days = Regex("(\\d+)").find(paket)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: return null
    if (days <= 0) return null

    val inputFormats = listOf(
        SimpleDateFormat("dd MMM yyyy HH:mm:ss", Locale.ENGLISH),
        SimpleDateFormat("dd MMM yyyy HH:mm", Locale.ENGLISH),
        SimpleDateFormat("dd MMM yyyy HH:mm:ss", Locale("id", "ID")),
        SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id", "ID")),
    )
    val parsedDate = inputFormats.asSequence().mapNotNull { fmt ->
        runCatching { fmt.parse(tanggal.trim()) }.getOrNull()
    }.firstOrNull() ?: return null

    val cal = Calendar.getInstance().apply {
        time = parsedDate
        add(Calendar.DAY_OF_MONTH, days)
    }
    return SimpleDateFormat("dd MMM yyyy HH:mm", Locale.ENGLISH).format(cal.time)
}
