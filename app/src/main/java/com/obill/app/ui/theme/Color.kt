package com.obill.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Tema UI mengacu desain referensi (sky blue / kartu putih / latar soft).
 * Nama OrangeBrand / BlueBrand dipertahankan agar import lama tidak pecah.
 */

/** Primary sky blue (#00AEEF) — header, tombol, nav aktif */
val BlueBrand = Color(0xFF00AEEF)

/** Alias historis: sebelumnya gradient start; sekarang = primary */
val OrangeBrand = BlueBrand

/** Primary gelap sedikit untuk aksen sekunder / teks highlight */
val BlueBrandDark = Color(0xFF0090C8)

val PageBackground = Color(0xFFF5F7FA)
val SplashBackground = Color(0xFFEFEEF3)
val CardSurface = Color(0xFFFFFFFF)

val TextPrimary = Color(0xFF1A1C1E)
val TextSecondary = Color(0xFF6B7280)
val DividerSoft = Color(0xFFE5E7EB)

/** Border form — lebih kontras di atas surface putih modal */
val FieldOutline = Color(0xFFB8C0CC)
val FieldOutlineFocused = BlueBrand

/** Status pastel (kartu ringkasan / badge) */
val StatusSuccess = Color(0xFF2E7D32)
val StatusSuccessBg = Color(0xFFE8F5E9)
val StatusPending = Color(0xFFE65100)
val StatusPendingBg = Color(0xFFFFF3E0)
val StatusInfo = Color(0xFF0277BD)
val StatusInfoBg = Color(0xFFE1F5FE)
val StatusNeutralBg = Color(0xFFEEEEEE)
val StatusError = Color(0xFFD32F2F)
val StatusErrorBg = Color(0xFFFFEBEE)

val IconTintMuted = Color(0xFF9CA3AF)
val PrimarySoft = Color(0xFFE1F6FC)
