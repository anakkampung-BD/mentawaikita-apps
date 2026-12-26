package com.obill.app.feature.sale

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.obill.app.BuildConfig
import com.obill.app.data.remote.PaketItemDto
import com.obill.app.feature.history.ensureVoucherGratisBlock
import com.obill.app.feature.history.formatReceiptDotMatrix37
import com.obill.app.ui.components.ObillGradientButton
import com.obill.app.ui.components.obillOutlinedFieldColors
import com.obill.app.ui.formatRupiahPlain
import com.obill.app.ui.theme.BlueBrand
import com.obill.app.ui.theme.CardSurface
import com.obill.app.ui.theme.DividerSoft
import com.obill.app.ui.theme.FieldOutline
import com.obill.app.ui.theme.PageBackground
import com.obill.app.ui.theme.PrimarySoft
import com.obill.app.ui.theme.TextPrimary
import com.obill.app.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.roundToLong

private const val WIZ_STEPS = 3

private val StepTitles = listOf(
    "Pilih paket",
    "Nomor WA",
    "Ringkasan",
)

@Composable
fun SaleTransactionDialog(
    viewModel: SaleViewModel,
    onDismiss: () -> Unit,
) {
    val state by viewModel.state.collectAsState()

    var step by remember { mutableIntStateOf(1) }
    var selectedPaketId by remember { mutableStateOf<String?>(null) }
    var noWa by remember { mutableStateOf("") }
    var step2Error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.load()
    }

    fun goTo(newStep: Int) {
        step = newStep.coerceIn(1, WIZ_STEPS)
    }

    fun resetWizard() {
        step = 1
        selectedPaketId = null
        noWa = ""
        step2Error = null
        viewModel.clearSubmitMessage()
    }

    Dialog(
        onDismissRequest = { },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .heightIn(max = 620.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface),
            elevation = CardDefaults.elevatedCardElevation(defaultElevation = 10.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(BlueBrand),
                )

                Column(
                    modifier = Modifier
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    WizardHeader(
                        onClose = {
                            viewModel.clearSubmitMessage()
                            onDismiss()
                        },
                        onBack = if (step in 2..3) {
                            {
                                step2Error = null
                                viewModel.clearSubmitMessage()
                                when (step) {
                                    2 -> goTo(1)
                                    3 -> goTo(2)
                                    else -> Unit
                                }
                            }
                        } else {
                            null
                        },
                    )

                    Spacer(Modifier.height(14.dp))
                    WizardStepIndicator(currentStep = step)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = StepTitles.getOrElse(step - 1) { "Transaksi" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                    )
                    Text(
                        text = "Langkah $step dari $WIZ_STEPS",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )

                    if (state.isLocalMikroTik) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            color = PrimarySoft,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = buildString {
                                    append("Mode lokal · ${state.localRouterLabel ?: BuildConfig.MIKROTIK_HOST}")
                                    if (state.pricesFromLocalCache) append(" · cache API")
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = BlueBrand,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    } else if (!state.sellerAllLocations && !state.sellerDeviceId.isNullOrBlank()) {
                        Spacer(Modifier.height(10.dp))
                        LocationChip(label = state.sellerDeviceId!!)
                    } else if (state.sellerAllLocations) {
                        Spacer(Modifier.height(10.dp))
                        LocationChip(label = "Semua lokasi")
                    }

                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = DividerSoft)
                    Spacer(Modifier.height(14.dp))

                    AnimatedContent(
                        targetState = step,
                        transitionSpec = {
                            val goingForward = targetState > initialState
                            val slideIn = if (goingForward) {
                                slideInHorizontally(
                                    animationSpec = tween(280, easing = FastOutSlowInEasing),
                                    initialOffsetX = { it / 4 },
                                )
                            } else {
                                slideInHorizontally(
                                    animationSpec = tween(280, easing = FastOutSlowInEasing),
                                    initialOffsetX = { -it / 4 },
                                )
                            }
                            val slideOut = if (goingForward) {
                                slideOutHorizontally(
                                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                                    targetOffsetX = { -it / 5 },
                                )
                            } else {
                                slideOutHorizontally(
                                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                                    targetOffsetX = { it / 5 },
                                )
                            }
                            (slideIn + fadeIn(tween(240))) togetherWith (slideOut + fadeOut(tween(180)))
                        },
                        label = "wizard-step",
                    ) { current ->
                        when {
                            state.loading -> {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 36.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(color = BlueBrand)
                                }
                            }
                            state.error != null -> {
                                Text(
                                    state.error!!,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            !state.canTransact -> {
                                Text(
                                    "Hubungi admin, lokasi seller belum diset.",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            else -> when (current) {
                                1 -> StepPilihPaket(
                                    paket = state.paket,
                                    showLocationPerPaket = state.sellerAllLocations,
                                    showMissingPriceHint = state.isLocalMikroTik,
                                    onSelect = { id ->
                                        selectedPaketId = id
                                        step2Error = null
                                        viewModel.clearSubmitMessage()
                                        goTo(2)
                                    },
                                )
                                2 -> StepInputWa(
                                    noWa = noWa,
                                    onNoWaChange = { noWa = it },
                                    stepError = step2Error,
                                    submitLoading = state.submitLoading,
                                    enabled = selectedPaketId != null,
                                    onContinue = {
                                        step2Error = null
                                        val waDigits = noWa.filter(Char::isDigit)
                                        if (waDigits.length < 10) {
                                            step2Error = "Nomor WA minimal 10 digit."
                                            return@StepInputWa
                                        }
                                        noWa = waDigits
                                        viewModel.clearSubmitMessage()
                                        goTo(3)
                                    },
                                )
                                3 -> StepRingkasan(
                                    state = state,
                                    paket = state.paket,
                                    selectedPaketId = selectedPaketId,
                                    noWa = noWa,
                                    onSubmit = {
                                        val pid = selectedPaketId ?: return@StepRingkasan
                                        val waDigits = noWa.filter(Char::isDigit)
                                        if (waDigits.length < 10) {
                                            step2Error = "Nomor WA minimal 10 digit."
                                            goTo(2)
                                            return@StepRingkasan
                                        }
                                        viewModel.clearSubmitMessage()
                                        viewModel.submit(
                                            paketId = pid,
                                            noWa = waDigits,
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val receipt = state.receiptPreview
    if (receipt != null && receipt.isNotBlank()) {
        Dialog(
            onDismissRequest = { },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
            ),
        ) {
            Surface(
                color = Color(0xFFEDEDED),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    val voucherGratis = state.voucherGratis?.trim().orEmpty()
                    if (voucherGratis.isNotEmpty()) {
                        Surface(
                            color = PrimarySoft,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = "Voucher Beli 1 Gratis 1",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BlueBrand,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Username: $voucherGratis",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary,
                                )
                                Text(
                                    text = "Password: ${noWa.ifBlank { "—" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .wrapContentHeight()
                            .heightIn(max = 480.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Text(
                            text = run {
                                val rawWithGratis = ensureVoucherGratisBlock(
                                    preview = receipt,
                                    voucherGratis = state.voucherGratis,
                                    fallbackPassword = noWa,
                                )
                                val saleId = state.saleId
                                if (state.isLocalMikroTik || saleId == null) {
                                    rawWithGratis
                                } else {
                                    formatReceiptDotMatrix37(rawWithGratis, saleId)
                                }
                            },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = Color(0xFF111111),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = {
                                viewModel.clearSubmitMessage()
                                resetWizard()
                            },
                        ) {
                            Text("Tutup")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LocationChip(label: String) {
    Surface(
        color = PrimarySoft,
        shape = RoundedCornerShape(10.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.LocationOn,
                contentDescription = null,
                tint = BlueBrand,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Lokasi: $label",
                style = MaterialTheme.typography.labelMedium,
                color = BlueBrand,
            )
        }
    }
}

@Composable
private fun WizardHeader(
    onClose: () -> Unit,
    onBack: (() -> Unit)?,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Kembali",
                    tint = TextPrimary,
                )
            }
        } else {
            Spacer(Modifier.width(40.dp))
        }
        Text(
            text = "Transaksi penjualan",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
        )
        IconButton(onClick = onClose, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Filled.Close, contentDescription = "Tutup", tint = TextSecondary)
        }
    }
}

@Composable
private fun WizardStepIndicator(currentStep: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(WIZ_STEPS) { index ->
            val n = index + 1
            val done = n < currentStep
            val active = n == currentStep
            Box(
                modifier = Modifier
                    .size(if (active) 28.dp else 24.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            done || active -> BlueBrand
                            else -> PageBackground
                        },
                    )
                    .then(
                        if (!done && !active) {
                            Modifier.border(1.5.dp, FieldOutline, CircleShape)
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (done) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp),
                    )
                } else {
                    Text(
                        text = "$n",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (active) Color.White else TextSecondary,
                    )
                }
            }
            if (index < WIZ_STEPS - 1) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(2.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(if (n < currentStep) BlueBrand else DividerSoft),
                )
            }
        }
    }
}

@Composable
private fun SelectableOptionCard(
    title: String,
    subtitle: String?,
    icon: ImageVector,
    onClick: () -> Unit,
    priceContent: (@Composable () -> Unit)? = null,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = PageBackground,
        border = BorderStroke(1.5.dp, FieldOutline),
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(PrimarySoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = BlueBrand, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (priceContent != null) {
                    Spacer(Modifier.height(4.dp))
                    priceContent()
                }
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun PromoBadge(text: String) {
    Surface(
        color = PrimarySoft,
        shape = RoundedCornerShape(6.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = BlueBrand,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun StepPilihPaket(
    paket: List<PaketItemDto>,
    showLocationPerPaket: Boolean,
    showMissingPriceHint: Boolean,
    onSelect: (String) -> Unit,
) {
    Column {
        paket.forEach { p ->
            val id = p.id.trim()
            if (id.isEmpty()) return@forEach
            val name = p.namaBandwidth.orEmpty().ifBlank { id }
            val priceMain = p.hargaBayarLabel()
            val priceNormal = if (p.hasPotongan) p.hargaNormalLabel() else null
            val showStrike = p.hasPotongan &&
                priceNormal != null &&
                priceMain != null &&
                priceNormal != priceMain
            val badges = buildList {
                if (p.hasPotongan) add("Diskon ${formatRupiahPlain(p.diskonNominal)}")
                if (p.isB1g1) add("Beli 1 Gratis 1")
            }
            val subtitle = buildString {
                if (showLocationPerPaket) {
                    p.deviceId?.takeIf { it.isNotBlank() }?.let { append("Lokasi: $it") }
                }
                if (priceMain == null && showMissingPriceHint) {
                    if (isNotEmpty()) append(" · ")
                    append("Harga belum tersimpan")
                }
                p.timeLimit?.takeIf { it.isNotBlank() }?.let {
                    if (isNotEmpty()) append(" · ")
                    append(it)
                }
                p.diskonProgram?.trim()?.takeIf { it.isNotEmpty() && (p.hasPotongan || p.isB1g1) }?.let {
                    if (isNotEmpty()) append(" · ")
                    append(it)
                }
            }.ifBlank { null }
            SelectableOptionCard(
                title = name,
                subtitle = subtitle,
                icon = Icons.Filled.Wifi,
                onClick = { onSelect(id) },
                priceContent = if (priceMain != null || badges.isNotEmpty()) {
                    {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (priceMain != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (showStrike) {
                                        Text(
                                            text = priceNormal.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                            textDecoration = TextDecoration.LineThrough,
                                        )
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text(
                                        text = priceMain,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (p.hasPotongan) BlueBrand else TextPrimary,
                                    )
                                }
                            }
                            if (badges.isNotEmpty()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    badges.forEach { badge -> PromoBadge(badge) }
                                }
                            }
                        }
                    }
                } else {
                    null
                },
            )
        }
    }
}

@Composable
private fun StepInputWa(
    noWa: String,
    onNoWaChange: (String) -> Unit,
    stepError: String?,
    submitLoading: Boolean,
    enabled: Boolean,
    onContinue: () -> Unit,
) {
    Column {
        Text(
            text = "Masukkan nomor WhatsApp pembeli. Kode voucher akan dibuat otomatis oleh server.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = noWa,
            onValueChange = onNoWaChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("No. WA Pembeli") },
            placeholder = { Text("08xxxxxxxxxx") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = obillOutlinedFieldColors(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            enabled = !submitLoading,
        )
        AnimatedVisibility(
            visible = stepError != null,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(150)),
        ) {
            Column {
                Spacer(Modifier.height(8.dp))
                Text(
                    stepError.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        ObillGradientButton(
            text = "Lanjut",
            enabled = enabled && !submitLoading,
            onClick = onContinue,
        )
    }
}

@Composable
private fun StepRingkasan(
    state: SaleUiState,
    paket: List<PaketItemDto>,
    selectedPaketId: String?,
    noWa: String,
    onSubmit: () -> Unit,
) {
    val paketItem = paket.firstOrNull { it.id == selectedPaketId }
    val lokasi = paketItem?.deviceId?.takeIf { it.isNotBlank() }
        ?: state.transactionDeviceId
        ?: state.sellerDeviceId?.takeIf { it.isNotBlank() && it != "Semua lokasi" }
        ?: if (state.sellerAllLocations) "Semua lokasi" else "—"
    val promoAktif = paketItem != null && (paketItem.hasPotongan || paketItem.isB1g1)
    val hargaBayarTeks = paketItem?.hargaBayarLabel()
        ?: formatHargaRingkasan(paketItem?.sellingPrice)
    val hargaNormalTeks = paketItem?.hargaNormalLabel()

    Column {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = PageBackground,
            border = BorderStroke(1.5.dp, FieldOutline),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RingkasanRow("Paket", paketItem?.namaBandwidth ?: selectedPaketId ?: "—")
                HorizontalDivider(color = DividerSoft)
                if (paketItem?.hasPotongan == true && hargaNormalTeks != null) {
                    RingkasanRow("Harga normal", hargaNormalTeks, strikeThrough = true)
                    HorizontalDivider(color = DividerSoft)
                }
                RingkasanRow(
                    label = if (promoAktif) "Harga bayar" else "Harga",
                    value = hargaBayarTeks,
                )
                if (paketItem?.hasPotongan == true) {
                    HorizontalDivider(color = DividerSoft)
                    val program = paketItem.diskonProgram?.trim().orEmpty()
                    RingkasanRow(
                        label = if (program.isNotEmpty()) "Diskon ($program)" else "Diskon",
                        value = "- ${formatRupiahPlain(paketItem.diskonNominal)}",
                    )
                }
                if (paketItem?.isB1g1 == true) {
                    HorizontalDivider(color = DividerSoft)
                    val program = paketItem.diskonProgram?.trim().orEmpty()
                    RingkasanRow(
                        label = "Promo",
                        value = if (program.isNotEmpty()) "Beli 1 Gratis 1 ($program)" else "Beli 1 Gratis 1",
                    )
                }
                HorizontalDivider(color = DividerSoft)
                RingkasanRow("Lokasi / router", lokasi)
                HorizontalDivider(color = DividerSoft)
                RingkasanRow("No. WA", noWa.ifBlank { "—" })
                if (state.kodeVoucher != null) {
                    HorizontalDivider(color = DividerSoft)
                    RingkasanRow("Kode voucher", state.kodeVoucher!!)
                }
                state.voucherGratis?.trim()?.takeIf { it.isNotEmpty() }?.let { voucher ->
                    HorizontalDivider(color = DividerSoft)
                    RingkasanRow("Voucher gratis", voucher)
                }
            }
        }

        if (state.submitLoading) {
            Spacer(Modifier.height(20.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(Modifier.size(28.dp), color = BlueBrand, strokeWidth = 3.dp)
                Spacer(Modifier.width(12.dp))
                Text("Memproses transaksi…", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
        } else if (state.submitError == null && state.submitSuccessMessage == null && state.receiptPreview == null) {
            Spacer(Modifier.height(20.dp))
            ObillGradientButton(
                text = "Proses transaksi",
                enabled = selectedPaketId != null && noWa.isNotBlank(),
                onClick = onSubmit,
            )
        }

        state.submitError?.let { err ->
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Gagal: $err",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        state.submitSuccessMessage?.let { msg ->
            Spacer(Modifier.height(12.dp))
            Text(
                text = msg,
                color = BlueBrand,
                style = MaterialTheme.typography.bodyMedium,
            )

            // Ringkasan pembayaran dari server (submit_sale) — selalu pakai nilai server.
            if (
                state.resultHargaBayar != null ||
                state.resultHargaNormal != null ||
                (state.resultDiskon ?: 0.0) > 0.0 ||
                state.resultB1g1 == true
            ) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = PageBackground,
                    border = BorderStroke(1.dp, DividerSoft),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.resultHargaNormal?.let {
                            RingkasanRow("Harga normal", formatRupiahDariAngka(it))
                        }
                        val diskon = state.resultDiskon ?: 0.0
                        if (diskon > 0.0) {
                            val program = state.resultDiskonProgram?.trim().orEmpty()
                            RingkasanRow(
                                label = if (program.isNotEmpty()) "Diskon ($program)" else "Diskon",
                                value = "- ${formatRupiahPlain(diskon)}",
                            )
                        }
                        state.resultHargaBayar?.let {
                            RingkasanRow("Harga bayar", formatRupiahDariAngka(it))
                        }
                        if (state.resultB1g1 == true) {
                            val program = state.resultDiskonProgram?.trim().orEmpty()
                            RingkasanRow(
                                label = "Promo",
                                value = if (program.isNotEmpty()) {
                                    "Beli 1 Gratis 1 ($program)"
                                } else {
                                    "Beli 1 Gratis 1"
                                },
                            )
                        }
                    }
                }
            }

            val voucherGratis = state.voucherGratis?.trim().orEmpty()
            if (voucherGratis.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = PrimarySoft,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Voucher Beli 1 Gratis 1",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = BlueBrand,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Username: $voucherGratis",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                        )
                        Text(
                            text = "Password: ${noWa.ifBlank { "—" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        Text(
                            text = "Password sama dengan nomor WhatsApp pembeli.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RingkasanRow(
    label: String,
    value: String,
    strikeThrough: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            modifier = Modifier.weight(0.4f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = if (strikeThrough) TextSecondary else TextPrimary,
            textDecoration = if (strikeThrough) TextDecoration.LineThrough else null,
            modifier = Modifier.weight(0.6f),
            textAlign = TextAlign.End,
            maxLines = 4,
        )
    }
}

/** Format harga ringkasan: `Rp. 10.000` dari string angka server. */
private fun formatHargaRingkasan(raw: String?): String {
    val s = raw?.trim().orEmpty()
    if (s.isEmpty()) return "—"
    val digitsOnly = s.filter { it.isDigit() }
    if (digitsOnly.isEmpty()) return "Rp. $s"
    val n = digitsOnly.toLongOrNull() ?: return "Rp. $s"
    val formatted = String.format(Locale.US, "%,d", n).replace(',', '.')
    return "Rp. $formatted"
}

/** Format nominal angka dari server: `Rp. 10.000`. */
private fun formatRupiahDariAngka(value: Double): String {
    val n = value.roundToLong()
    val formatted = String.format(Locale.US, "%,d", n).replace(',', '.')
    return "Rp. $formatted"
}

/** Harga yang ditampilkan/ditagihkan: `harga_bayar` → fallback `harga_normal` → `selling_price` lama. */
private fun PaketItemDto.hargaBayarLabel(): String? {
    hargaBayar?.let { return formatRupiahDariAngka(it) }
    hargaNormal?.let { return formatRupiahDariAngka(it) }
    return sellingPrice?.trim()?.takeIf { it.isNotBlank() }?.let { formatHargaRingkasan(it) }
}

/** Harga normal untuk dicoret saat program potongan aktif. */
private fun PaketItemDto.hargaNormalLabel(): String? {
    hargaNormal?.let { return formatRupiahDariAngka(it) }
    return sellingPrice?.trim()?.takeIf { it.isNotBlank() }?.let { formatHargaRingkasan(it) }
}
