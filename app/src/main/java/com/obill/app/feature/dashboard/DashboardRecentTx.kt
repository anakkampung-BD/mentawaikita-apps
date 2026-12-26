package com.obill.app.feature.dashboard

import com.obill.app.data.remote.PenjualanItemDto
import com.obill.app.data.remote.PpobTransactionDto

enum class DashboardRecentKind {
    Hotspot,
    Ppob,
}

data class DashboardRecentTx(
    val kind: DashboardRecentKind,
    val key: String,
    val title: String,
    val subtitle: String,
    val tanggal: String?,
    val amountLabel: String?,
    val trailing: String?,
    /** ID integer penjualan hotspot untuk receipt_pdf. */
    val hotspotSaleId: Int? = null,
    /** ref_id PPOB. */
    val ppobRefId: String? = null,
    val sortKey: String = tanggal.orEmpty(),
)

fun PenjualanItemDto.toDashboardRecentTx(): DashboardRecentTx {
    val ppob = isPpobTransaction()
    return DashboardRecentTx(
        kind = if (ppob) DashboardRecentKind.Ppob else DashboardRecentKind.Hotspot,
        key = if (ppob) "ppob-${resolvedRefId() ?: id}" else "hotspot-$id",
        title = if (ppob) {
            productName?.takeIf { it.isNotBlank() }
                ?: profil?.takeIf { it.isNotBlank() }
                ?: "PPOB"
        } else {
            "No. $id"
        },
        subtitle = if (ppob) {
            (customerNo ?: buyer)?.trim().orEmpty().ifBlank { "-" }
        } else {
            buyer?.trim().orEmpty().ifBlank { "-" }
        },
        tanggal = tanggal,
        amountLabel = sellingPrice,
        trailing = if (ppob) {
            status?.takeIf { it.isNotBlank() }
                ?: resolvedRefId()?.takeLast(8)
                ?: "-"
        } else {
            kodeVoucher.orEmpty().ifBlank { "-" }
        },
        hotspotSaleId = if (ppob) null else id.toIntOrNull(),
        ppobRefId = if (ppob) resolvedRefId() else null,
        sortKey = tanggal.orEmpty(),
    )
}

fun PpobTransactionDto.toDashboardRecentTx(): DashboardRecentTx =
    DashboardRecentTx(
        kind = DashboardRecentKind.Ppob,
        key = "ppob-${refId ?: hashCode()}",
        title = productName?.takeIf { it.isNotBlank() } ?: "PPOB",
        subtitle = customerNo?.trim().orEmpty().ifBlank { "-" },
        tanggal = createdAt ?: updatedAt,
        amountLabel = sellPrice?.toLong()?.toString() ?: sellPrice?.toString(),
        trailing = status?.takeIf { it.isNotBlank() } ?: "-",
        ppobRefId = refId,
        sortKey = (createdAt ?: updatedAt).orEmpty(),
    )
