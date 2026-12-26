package com.obill.app.feature.dashboard

import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.obill.app.data.remote.PpobTransactionDto
import com.obill.app.feature.ppob.formatRp
import java.io.File
import java.io.FileOutputStream

/** Buat PDF struk PPOB lokal (bukan receipt Hotspot). */
fun writePpobReceiptPdf(tx: PpobTransactionDto, outputFile: File): File {
    val isPln = tx.isPlnKind()
    val token = tx.resolvedToken()
    val lines = buildList {
        add("STRUK TRANSAKSI PPOB")
        add("Onesky / OBill Seller")
        add("--------------------------------")
        add("Jenis          : PPOB")
        add("Tipe           : ${tx.trxType?.ifBlank { "-" } ?: "-"}")
        add("Produk         : ${tx.productName?.ifBlank { "-" } ?: "-"}")
        add("Kategori       : ${tx.productCategory ?: tx.productBrand ?: "-"}")
        add("ID Pelanggan   : ${tx.customerNo?.ifBlank { "-" } ?: "-"}")
        add("Ref            : ${tx.refId?.ifBlank { "-" } ?: "-"}")
        add("Status         : ${tx.status?.ifBlank { "-" } ?: "-"}")
        if (!tx.rc.isNullOrBlank()) add("RC             : ${tx.rc}")
        add("Harga Jual     : ${formatRp(tx.resolvedSellPrice())}")
        if ((tx.komisi ?: 0.0) > 0) add("Komisi         : ${formatRp(tx.komisi)}")
        if (!tx.message.isNullOrBlank()) add("Pesan          : ${tx.message}")
        if (isPln && !token.isNullOrBlank()) {
            add("--------------------------------")
            add("TOKEN LISTRIK")
            add(token)
        } else if (!token.isNullOrBlank()) {
            add("--------------------------------")
            add("SN / TOKEN")
            add(token)
        }
        add("--------------------------------")
        add("Dibuat         : ${tx.createdAt ?: "-"}")
        add("Diperbarui     : ${tx.updatedAt ?: "-"}")
        add("--------------------------------")
        add("Terima kasih.")
    }

    val pageWidth = 300
    val lineHeight = 14
    val top = 28
    val pageHeight = (top + lines.size * lineHeight + 36).coerceAtLeast(420)

    val doc = PdfDocument()
    val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
    val page = doc.startPage(pageInfo)
    val canvas = page.canvas
    val titlePaint = Paint().apply {
        isAntiAlias = true
        textSize = 11f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        color = android.graphics.Color.BLACK
    }
    val bodyPaint = Paint().apply {
        isAntiAlias = true
        textSize = 9f
        typeface = Typeface.MONOSPACE
        color = android.graphics.Color.BLACK
    }
    var y = top.toFloat()
    lines.forEachIndexed { index, line ->
        val paint = if (index == 0 || line.startsWith("TOKEN") || line.startsWith("SN /")) {
            titlePaint
        } else {
            bodyPaint
        }
        canvas.drawText(line, 16f, y, paint)
        y += lineHeight
    }
    doc.finishPage(page)
    outputFile.parentFile?.mkdirs()
    FileOutputStream(outputFile).use { out -> doc.writeTo(out) }
    doc.close()
    return outputFile
}
