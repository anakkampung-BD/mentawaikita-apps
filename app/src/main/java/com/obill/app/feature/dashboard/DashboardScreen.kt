package com.obill.app.feature.dashboard

import android.content.Intent
import android.content.ActivityNotFoundException
import android.content.ClipData
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.obill.app.data.offline.OfflineSaleRecord
import com.obill.app.data.offline.OfflineSaleSyncStatus
import com.obill.app.data.remote.PenjualanItemDto
import com.obill.app.BuildConfig
import com.obill.app.ui.components.ObillCard
import com.obill.app.ui.components.ObillGradientButton
import com.obill.app.ui.components.RemoteUserAvatar
import com.obill.app.ui.formatRupiahPlain
import com.obill.app.ui.theme.BlueBrand
import com.obill.app.ui.theme.OrangeBrand
import com.obill.app.ui.theme.PageBackground
import com.obill.app.ui.theme.PrimarySoft
import com.obill.app.ui.theme.StatusError
import com.obill.app.ui.theme.StatusPending
import com.obill.app.ui.theme.StatusSuccess
import com.obill.app.ui.theme.StatusSuccessBg
import com.obill.app.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

/** Indikator sync sukses — hijau soft sesuai tema referensi */
private val StabiloGreen = StatusSuccess

@OptIn(ExperimentalMaterialApi::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onOpenSale: () -> Unit,
    onOpenQuota: () -> Unit,
    onOpenReport: () -> Unit,
    onOpenPpob: () -> Unit = {},
) {
    val state by viewModel.state.collectAsState()

    val context = LocalContext.current

    LaunchedEffect(state.receiptUri) {
        val uri = state.receiptUri ?: return@LaunchedEffect
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newRawUri("receipt_pdf", uri)
        }
        try {
            val resolveInfos = context.packageManager.queryIntentActivities(viewIntent, 0)
            resolveInfos.forEach { info ->
                context.grantUriPermission(
                    info.activityInfo.packageName,
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            ContextCompat.startActivity(
                context,
                Intent.createChooser(viewIntent, "Buka bukti transaksi PDF"),
                null,
            )
            viewModel.clearReceiptUri()
        } catch (_: ActivityNotFoundException) {
            viewModel.setReceiptError("Tidak ada aplikasi pembaca PDF di perangkat ini.")
            viewModel.clearReceiptUri()
        } catch (_: Exception) {
            viewModel.setReceiptError("File PDF tidak dapat ditampilkan.")
            viewModel.clearReceiptUri()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.load()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPpobAccess()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var refreshing by remember { mutableStateOf(false) }
    val pullRefreshState = rememberPullRefreshState(
        refreshing = refreshing,
        onRefresh = {
            refreshing = true
            viewModel.load()
        },
    )
    LaunchedEffect(state.loading) {
        if (!state.loading) refreshing = false
    }

    val lastCheckOneLine = remember(state.lastSyncAtMillis) {
        val millis = state.lastSyncAtMillis ?: return@remember "-"
        SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("id", "ID")).format(Date(millis))
    }

    val profileText = state.sellerProfile?.name?.takeIf { it.isNotBlank() }
        ?: state.sellerProfile?.email?.takeIf { it.isNotBlank() }
        ?: "-"

    val saldoText = state.sellerProfile?.saldo?.let { formatRupiahPlain(it) } ?: "-"

    val avatarSeed = state.sellerProfile?.email?.takeIf { it.isNotBlank() }
        ?: state.sellerProfile?.id?.toString()
        ?: profileText

    val isOffline = state.isOfflineMode || state.error != null
    val syncLabel = when {
        state.loading || state.syncingOfflineSales -> "Menyinkronkan"
        isOffline -> "Offline"
        else -> "Online"
    }
    val syncBadgeBg = when {
        state.loading || state.syncingOfflineSales -> PrimarySoft
        isOffline -> Color(0xFFFFF3E0)
        else -> StatusSuccessBg
    }
    val syncBadgeFg = when {
        state.loading || state.syncingOfflineSales -> BlueBrand
        isOffline -> StatusPending
        else -> StatusSuccess
    }
    val komisiHariIni = state.data?.komisiHariIni
    val trxHariIni = state.data?.jmlPenjualanHariIni

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PageBackground)
            .pullRefresh(pullRefreshState),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item {
                HomeHeroHeader(
                    profileText = profileText,
                    avatarSeed = avatarSeed,
                    imageUrl = state.sellerProfile?.imageUrl,
                    usePhotoBackground = state.sellerProfile?.hasCustomPhoto == true,
                    isUpToDate = state.isUpToDate,
                    ppobBalanceText = state.ppobBalance?.let { formatRupiahPlain(it) },
                )
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .offset(y = (-36).dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HomeStatusCard(
                        title = "Status Koneksi",
                        value = if (isOffline) {
                            "Mode lokal / API tidak tersedia"
                        } else {
                            "Terhubung ke server OBill"
                        },
                        badge = syncLabel,
                        badgeBg = syncBadgeBg,
                        badgeFg = syncBadgeFg,
                        icon = if (isOffline) Icons.Filled.CloudOff else Icons.Filled.CloudDone,
                        iconBg = PrimarySoft,
                        iconTint = BlueBrand,
                        subtitle = "Last check : $lastCheckOneLine",
                    )
                    HomeBillingStyleCard(
                        title = "Saldo Seller",
                        totalLabel = "Total: $saldoText",
                        dueLabel = when {
                            komisiHariIni != null ->
                                "Komisi hari ini: ${formatRupiahPlain(komisiHariIni)}" +
                                    (trxHariIni?.let { " · $it trx" } ?: "")
                            state.offlineStats != null ->
                                "Offline hari ini: ${state.offlineStats!!.trxToday} trx"
                            else -> "Waktu: ${rememberCurrentTimeText()}"
                        },
                        badge = if (isOffline) "LOKAL" else "AKTIF",
                    )
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .offset(y = (-20).dp),
                ) {
                    Text(
                        "Layanan Utama",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF1A1C1E),
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        HomeServiceItem(
                            label = "Sale",
                            icon = Icons.Filled.AddShoppingCart,
                            bg = PrimarySoft,
                            tint = BlueBrand,
                            onClick = onOpenSale,
                            modifier = Modifier.weight(1f),
                        )
                        HomeServiceItem(
                            label = "Kuota",
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                            bg = StatusSuccessBg,
                            tint = StatusSuccess,
                            onClick = onOpenQuota,
                            modifier = Modifier.weight(1f),
                        )
                        HomeServiceItem(
                            label = "Laporan",
                            icon = Icons.Filled.Assessment,
                            bg = Color(0xFFFFF3E0),
                            tint = StatusPending,
                            onClick = onOpenReport,
                            modifier = Modifier.weight(1f),
                        )
                        if (state.ppobAccessEnabled) {
                            HomeServiceItem(
                                label = "PPOB",
                                icon = Icons.Filled.Payments,
                                bg = Color(0xFFF3E5F5),
                                tint = Color(0xFF7B1FA2),
                                onClick = onOpenPpob,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        HomeServiceItem(
                            label = "Sync",
                            icon = Icons.Filled.Sync,
                            bg = Color(0xFFE0F7FA),
                            tint = Color(0xFF00838F),
                            onClick = {
                                if (isOffline) viewModel.syncOfflineSalesNow()
                                else viewModel.load()
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(
                        if (state.isOfflineMode) "Ringkasan Offline" else "Ringkasan Hari Ini",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            when {
                state.loading && state.data == null && !state.isOfflineMode -> {
                    item {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                state.isOfflineMode -> {
                    itemsOfflineDashboard(
                        state = state,
                        onSyncNow = { viewModel.syncOfflineSalesNow() },
                    )
                }
                state.error != null && state.data == null -> {
                    item {
                        Text(
                            "Gagal memuat dashboard.",
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
                state.data != null -> {
                    val d = state.data!!
                    state.offlineStats?.takeIf { it.pendingCount > 0 }?.let { off ->
                        item {
                            ObillCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        "Menunggu sync: ${off.pendingCount} transaksi offline",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                    Text(
                                        "Nilai pending ${formatRupiahPlain(off.revenuePending)}",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    if (state.syncingOfflineSales) {
                                        Text("Menyinkronkan ke server…", style = MaterialTheme.typography.bodySmall)
                                    }
                                    state.syncMessage?.let { msg ->
                                        Text(msg, style = MaterialTheme.typography.bodySmall, color = BlueBrand)
                                    }
                                    ObillGradientButton(
                                        text = "Sync sekarang",
                                        onClick = { viewModel.syncOfflineSalesNow() },
                                        fillWidth = true,
                                    )
                                }
                            }
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            StatCard(
                                title = "Penjualan hari ini",
                                value = "${d.jmlPenjualanHariIni} trx",
                                accent = BlueBrand,
                                modifier = Modifier.weight(1f),
                            )
                            StatCard(
                                title = "Komisi hari ini",
                                value = formatRupiahPlain(d.komisiHariIni),
                                accent = StatusSuccess,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    item {
                        Spacer(Modifier.height(8.dp))
                        StatCard(
                            title = "Komisi bulan",
                            value = formatRupiahPlain(d.komisiBulan),
                            accent = BlueBrand,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        )
                    }
                    item {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Transaksi terbaru",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    if (state.receiptLoading) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            }
                        }
                    }
                    state.receiptError?.let { err ->
                        item {
                            Text(
                                err,
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                    }
                    val recent = state.recentTransactions.ifEmpty {
                        d.penjualan.map { it.toDashboardRecentTx() }
                    }.take(8)
                    items(recent, key = { it.key }) { tx ->
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            RecentTransactionRow(
                                tx = tx,
                                enabled = !state.receiptLoading,
                                onClick = { viewModel.openRecentReceipt(tx) },
                            )
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }

        PullRefreshIndicator(
            refreshing = refreshing,
            state = pullRefreshState,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

@Composable
private fun HomeHeroHeader(
    profileText: String,
    avatarSeed: String,
    imageUrl: String? = null,
    usePhotoBackground: Boolean = false,
    isUpToDate: Boolean,
    ppobBalanceText: String? = null,
) {
    val context = LocalContext.current
    val photoBgUrl = imageUrl?.trim()?.takeIf { it.isNotBlank() }.takeIf { usePhotoBackground }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
            .background(BlueBrand),
    ) {
        if (photoBgUrl != null) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(photoBgUrl)
                    .crossfade(true)
                    .memoryCacheKey(photoBgUrl)
                    .diskCacheKey(photoBgUrl)
                    .build(),
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center,
            )
            // Overlay agar teks putih tetap terbaca; tetap bernuansa biru brand.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                BlueBrand.copy(alpha = 0.45f),
                                Color.Black.copy(alpha = 0.42f),
                                BlueBrand.copy(alpha = 0.65f),
                            ),
                        ),
                    ),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 56.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                IconButton(onClick = { /* tema: kontrol skala di pojok MainShell */ }) {
                    Icon(Icons.Filled.WbSunny, contentDescription = null, tint = Color.White)
                }
                IconButton(onClick = { }) {
                    Icon(Icons.Filled.Notifications, contentDescription = null, tint = Color.White)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RemoteUserAvatar(
                    seed = avatarSeed,
                    size = 56.dp,
                    fallbackInitialSource = profileText,
                    imageUrl = imageUrl,
                    isOnDarkBackground = true,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Selamat Datang,",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.92f),
                    )
                    Text(
                        profileText.uppercase(Locale.getDefault()),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "OBill v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.8f),
                    )
                    if (isUpToDate || !ppobBalanceText.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            if (isUpToDate) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = Color(0xFFC8E6C9),
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        "Up to date",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White,
                                    )
                                }
                            } else {
                                Spacer(Modifier.width(1.dp))
                            }
                            if (!ppobBalanceText.isNullOrBlank()) {
                                Text(
                                    "PPOB $ppobBalanceText",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeStatusCard(
    title: String,
    value: String,
    badge: String,
    badgeBg: Color,
    badgeFg: Color,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    subtitle: String,
) {
    ObillCard(
        elevation = 3.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text(
                    value,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(badgeBg)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    badge,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = badgeFg,
                )
            }
        }
    }
}

@Composable
private fun HomeBillingStyleCard(
    title: String,
    totalLabel: String,
    dueLabel: String,
    badge: String,
) {
    ObillCard(
        containerColor = StatusSuccessBg,
        elevation = 2.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(StatusSuccess.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = StatusSuccess,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    totalLabel,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = StatusSuccess,
                )
                Text(dueLabel, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 2)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFFC8E6C9))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    badge,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = StatusSuccess,
                )
            }
        }
    }
}

@Composable
private fun HomeServiceItem(
    label: String,
    icon: ImageVector,
    bg: Color,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(bg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

private fun LazyListScope.itemsOfflineDashboard(
    state: DashboardUiState,
    onSyncNow: () -> Unit,
) {
    val stats = state.offlineStats
    val insight = state.hotspotInsight

    item {
        Text(
            "Mode offline — data lokal & MikroTik",
            style = MaterialTheme.typography.labelLarge,
            color = BlueBrand,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }

    if (state.loading && insight == null && state.hotspotError == null) {
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                CircularProgressIndicator()
            }
        }
    }

    state.hotspotError?.let { err ->
        item {
            Text(
                err,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }

    if (insight != null) {
        item {
            Text(
                "Hotspot ${insight.routerIdentity ?: BuildConfig.MIKROTIK_HOST}",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Spacer(Modifier.height(8.dp))
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatCard(
                    title = "User hotspot",
                    value = "${insight.totalUsers}",
                    accent = BlueBrand,
                    modifier = Modifier.weight(1f),
                )
                StatCard(
                    title = "Sesi aktif",
                    value = "${insight.activeSessions}",
                    accent = OrangeBrand,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatCard(
                    title = "Aktif",
                    value = "${insight.enabledUsers}",
                    accent = StabiloGreen,
                    modifier = Modifier.weight(1f),
                )
                StatCard(
                    title = "Disabled",
                    value = "${insight.disabledUsers}",
                    accent = StatusError,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (insight.usersByProfile.isNotEmpty()) {
            item {
                ObillCard(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("User per profil", style = MaterialTheme.typography.labelLarge)
                        insight.usersByProfile.entries.take(8).forEach { (profil, count) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(profil, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                Text("$count", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
    }

    item {
        Text(
            "Statistik transaksi offline",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }

    if (stats != null) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatCard(
                    title = "Trx hari ini",
                    value = "${stats.trxToday}",
                    accent = OrangeBrand,
                    modifier = Modifier.weight(1f),
                )
                StatCard(
                    title = "Omzet hari ini",
                    value = formatRupiahPlain(stats.revenueToday),
                    accent = BlueBrand,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatCard(
                    title = "Menunggu sync",
                    value = "${stats.pendingCount}",
                    accent = StatusError,
                    modifier = Modifier.weight(1f),
                )
                StatCard(
                    title = "Sudah sync",
                    value = "${stats.syncedCount}",
                    accent = StabiloGreen,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        item {
            ObillCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Pending ${formatRupiahPlain(stats.revenuePending)} belum dipotong saldo di server.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    state.syncMessage?.let { msg ->
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = BlueBrand)
                    }
                    ObillGradientButton(
                        text = if (state.syncingOfflineSales) "Menyinkronkan…" else "Sync ke server",
                        onClick = onSyncNow,
                        enabled = !state.syncingOfflineSales && stats.pendingCount > 0,
                        fillWidth = true,
                    )
                }
            }
        }
        item {
            Text(
                "Transaksi offline terbaru",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        if (stats.recent.isEmpty()) {
            item {
                Text(
                    "Belum ada transaksi offline...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        } else {
            items(stats.recent, key = { it.localId }) { row ->
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    OfflineTransactionRow(row)
                }
            }
        }
    } else {
        item {
            Text(
                "Belum ada statistik offline.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

@Composable
private fun OfflineTransactionRow(row: OfflineSaleRecord) {
    val stamp = remember(row.createdAtMillis) {
        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("id", "ID")).format(Date(row.createdAtMillis))
    }
    val price = row.sellingPrice?.filter { it.isDigit() }?.toDoubleOrNull() ?: 0.0
    val statusLabel = when (row.statusEnum()) {
        OfflineSaleSyncStatus.SYNCED -> "Synced"
        OfflineSaleSyncStatus.FAILED -> "Gagal sync"
        OfflineSaleSyncStatus.SYNCING -> "Syncing…"
        OfflineSaleSyncStatus.PENDING -> "Pending"
    }
    val statusColor = when (row.statusEnum()) {
        OfflineSaleSyncStatus.SYNCED -> StatusSuccess
        OfflineSaleSyncStatus.FAILED -> StatusError
        OfflineSaleSyncStatus.SYNCING -> BlueBrand
        OfflineSaleSyncStatus.PENDING -> StatusPending
    }
    ObillCard {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(row.profileName, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text(statusLabel, style = MaterialTheme.typography.bodySmall, color = statusColor)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(stamp, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))
                Text(formatRupiahPlain(price).replace("Rp ", "Rp. "), style = MaterialTheme.typography.labelLarge)
                Text(row.kodeVoucher, style = MaterialTheme.typography.labelLarge)
            }
            row.lastError?.takeIf { it.isNotBlank() }?.let { err ->
                Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, maxLines = 2)
            }
        }
    }
}

@Composable
private fun SyncStatusCard(
    isLoading: Boolean,
    isOffline: Boolean,
    lastCheckText: String,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "syncBlink")
    val blink by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "blinkAlpha",
    )
    val dotColor = when {
        isLoading -> BlueBrand
                        isOffline -> StatusError
                        else -> StabiloGreen
                    }
    ObillCard(modifier = modifier) {
        Column {
            when {
                isLoading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Menyinkronkan…",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
                else -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                                .alpha(blink),
                        )
                        Text(
                            if (isOffline) "Offline" else "Online",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Last check : $lastCheckText",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun rememberCurrentTimeText(): String {
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            nowMillis = System.currentTimeMillis()
        }
    }
    return remember(nowMillis) {
        val sdf = SimpleDateFormat("dd MMM yyyy HH:mm:ss", Locale("id", "ID"))
        sdf.format(Date(nowMillis))
    }
}

@Composable
private fun InfoTile(
    title: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    showProgress: Boolean = false,
    subtitle: String? = null,
) {
    ObillCard(modifier = modifier) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(accent, RoundedCornerShape(99.dp)),
                )
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(8.dp))
            if (showProgress) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(value, style = MaterialTheme.typography.bodySmall)
                }
            } else {
                Text(
                    value,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 3,
                )
            }
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                    maxLines = 2,
                )
            }
        }
    }
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    ObillCard(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(accent),
        )
        Spacer(Modifier.height(10.dp))
        Text(title, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun RecentTransactionRow(
    tx: DashboardRecentTx,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val price = tx.amountLabel?.toDoubleOrNull() ?: 0.0
    val priceLabel = formatRupiahPlain(price).replace("Rp ", "Rp. ")
    val kindLabel = when (tx.kind) {
        DashboardRecentKind.Hotspot -> "Hotspot"
        DashboardRecentKind.Ppob -> "PPOB"
    }
    val kindColor = when (tx.kind) {
        DashboardRecentKind.Hotspot -> BlueBrand
        DashboardRecentKind.Ppob -> StatusSuccess
    }
    ObillCard(
        modifier = Modifier.clickable(
            enabled = enabled,
            onClick = onClick,
        ),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    tx.title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    kindLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = kindColor,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    tx.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    textAlign = TextAlign.End,
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    tx.tanggal.orEmpty().ifBlank { "-" },
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                    maxLines = 2,
                )
                Text(
                    priceLabel,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
                Text(
                    tx.trailing.orEmpty().ifBlank { "-" },
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
