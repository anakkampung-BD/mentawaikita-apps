package com.obill.app.feature.ppob

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import com.obill.app.data.remote.PpobProductDto
import com.obill.app.data.remote.PpobTransactionDto
import com.obill.app.ui.components.ComingSoonSweetAlertDialog
import com.obill.app.ui.components.ObillGradientButton
import com.obill.app.ui.components.obillOutlinedFieldColors
import com.obill.app.ui.theme.BlueBrand
import com.obill.app.ui.theme.CardSurface
import com.obill.app.ui.theme.DividerSoft
import com.obill.app.ui.theme.FieldOutline
import com.obill.app.ui.theme.PageBackground
import com.obill.app.ui.theme.PrimarySoft
import com.obill.app.ui.theme.StatusError
import com.obill.app.ui.theme.StatusErrorBg
import com.obill.app.ui.theme.StatusPending
import com.obill.app.ui.theme.StatusPendingBg
import com.obill.app.ui.theme.StatusSuccess
import com.obill.app.ui.theme.StatusSuccessBg
import com.obill.app.ui.theme.TextPrimary
import com.obill.app.ui.theme.TextSecondary

private val WhatsAppGreen = Color(0xFF25D366)

@Composable
fun PpobDialog(
    viewModel: PpobViewModel,
    onDismiss: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val wizardIndex = viewModel.wizardIndex(state.step)
    val showWizardChrome = state.step != PpobStep.History && state.step != PpobStep.Result

    LaunchedEffect(Unit) {
        viewModel.open()
    }

    Dialog(
        onDismissRequest = { },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.94f)
                .padding(horizontal = 12.dp),
            shape = RoundedCornerShape(22.dp),
            color = CardSurface,
            shadowElevation = 12.dp,
        ) {
            Column(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(BlueBrand),
                )

                WizardTopBar(
                    title = when (state.step) {
                        PpobStep.History -> "Riwayat PPOB"
                        PpobStep.Result -> "Hasil transaksi"
                        else -> "Transaksi PPOB"
                    },
                    showHistory = state.step == PpobStep.Cmd,
                    showBack = true,
                    onBack = {
                        when (state.step) {
                            PpobStep.Cmd -> onDismiss()
                            else -> viewModel.goBack()
                        }
                    },
                    onHistory = viewModel::showHistory,
                    onClose = onDismiss,
                )

                if (showWizardChrome && wizardIndex in 1..PpobViewModel.WIZARD_STEPS) {
                    Column(Modifier.padding(horizontal = 18.dp)) {
                        Spacer(Modifier.height(4.dp))
                        WizardStepIndicator(
                            currentStep = wizardIndex,
                            totalSteps = PpobViewModel.WIZARD_STEPS,
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = stepTitle(state.step),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                        )
                        Text(
                            text = "Langkah $wizardIndex dari ${PpobViewModel.WIZARD_STEPS}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = DividerSoft)
                    }
                }

                AnimatedContent(
                    targetState = state.step,
                    transitionSpec = {
                        val order = listOf(
                            PpobStep.Cmd,
                            PpobStep.Category,
                            PpobStep.Product,
                            PpobStep.Input,
                            PpobStep.Confirm,
                            PpobStep.Result,
                        )
                        val from = order.indexOf(initialState).takeIf { it >= 0 } ?: 0
                        val to = order.indexOf(targetState).takeIf { it >= 0 } ?: 0
                        val forward = to >= from
                        val slideIn = slideInHorizontally(
                            animationSpec = tween(280, easing = FastOutSlowInEasing),
                            initialOffsetX = { if (forward) it / 4 else -it / 4 },
                        )
                        val slideOut = slideOutHorizontally(
                            animationSpec = tween(220, easing = FastOutSlowInEasing),
                            targetOffsetX = { if (forward) -it / 5 else it / 5 },
                        )
                        (slideIn + fadeIn(tween(240))) togetherWith (slideOut + fadeOut(tween(180)))
                    },
                    label = "ppob-wizard",
                    modifier = Modifier.weight(1f),
                ) { step ->
                    when (step) {
                        PpobStep.Cmd -> CmdStep(viewModel)
                        PpobStep.Category -> CategoryStep(state, viewModel)
                        PpobStep.Product -> ProductStep(state, viewModel)
                        PpobStep.Input -> InputStep(state, viewModel)
                        PpobStep.Confirm -> ConfirmStep(state, viewModel)
                        PpobStep.Result -> ResultStep(state, viewModel, onDismiss)
                        PpobStep.History -> HistoryStep(state, viewModel)
                    }
                }

                if (showWizardChrome) {
                    WizardFooter(
                        state = state,
                        onBack = {
                            if (state.step == PpobStep.Cmd) onDismiss()
                            else viewModel.goBack()
                        },
                        onPrimary = {
                            when (state.step) {
                                PpobStep.Input -> viewModel.continueFromInput()
                                PpobStep.Confirm -> viewModel.confirmAction()
                                else -> Unit
                            }
                        },
                    )
                }
            }
        }

        if (state.showLowPpobBalanceAlert) {
            ComingSoonSweetAlertDialog(
                title = "Saldo PPOB hampir habis",
                description = "Hubungi admin untuk melakukan top up saldo PPOB di server.",
                onConfirm = viewModel::dismissLowPpobBalanceAlert,
            )
        }

        if (state.syncBusy) {
            SyncProductsOverlay(jobLabel = state.syncJobLabel)
        }

        state.syncToastMessage?.let { msg ->
            SyncToastBanner(
                message = msg,
                type = state.syncToastType,
                onDismiss = viewModel::dismissSyncToast,
            )
        }
    }
}

@Composable
private fun SyncProductsOverlay(jobLabel: String?) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .zIndex(20f)
            .clickable(enabled = false) { },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = CardSurface,
            shadowElevation = 8.dp,
            modifier = Modifier.padding(horizontal = 32.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(color = BlueBrand, modifier = Modifier.size(36.dp))
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Menyinkronkan produk…",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = jobLabel?.takeIf { it.isNotBlank() }
                        ?: "Mengambil katalog Digiflazz",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun SyncToastBanner(
    message: String,
    type: String?,
    onDismiss: () -> Unit,
) {
    val bg = when (type?.lowercase()) {
        "success" -> StatusSuccessBg
        "warning", "info" -> StatusPendingBg
        else -> StatusErrorBg
    }
    val fg = when (type?.lowercase()) {
        "success" -> StatusSuccess
        "warning", "info" -> StatusPending
        else -> StatusError
    }
    LaunchedEffect(message, type) {
        delay(3500)
        onDismiss()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(30f)
            .padding(horizontal = 20.dp, vertical = 28.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = bg,
            border = BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = message,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = fg,
                )
                TextButton(onClick = onDismiss) {
                    Text("OK", color = fg)
                }
            }
        }
    }
}

@Composable
private fun WizardTopBar(
    title: String,
    showHistory: Boolean,
    showBack: Boolean,
    onBack: () -> Unit,
    onHistory: () -> Unit,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showBack) {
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
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (showHistory) {
            IconButton(onClick = onHistory, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Filled.History, contentDescription = "Riwayat", tint = TextSecondary)
            }
        } else {
            Spacer(Modifier.width(40.dp))
        }
        IconButton(onClick = onClose, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Filled.Close, contentDescription = "Tutup", tint = TextSecondary)
        }
    }
}

@Composable
private fun WizardStepIndicator(currentStep: Int, totalSteps: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(totalSteps) { index ->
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
                        if (!done && !active) Modifier.border(1.5.dp, FieldOutline, CircleShape)
                        else Modifier,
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
            if (index < totalSteps - 1) {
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
private fun WizardFooter(
    state: PpobUiState,
    onBack: () -> Unit,
    onPrimary: () -> Unit,
) {
    val primaryLabel = when (state.step) {
        PpobStep.Input -> if (state.nameChecking) "Mengecek nama…" else "Lanjut"
        PpobStep.Confirm -> when {
            state.submitting && state.cmd == PpobCmd.Pasca && !state.inquiryReady -> "Cek tagihan…"
            state.submitting -> "Memproses…"
            state.cmd == PpobCmd.Pasca && !state.inquiryReady -> "Cek Tagihan"
            state.cmd == PpobCmd.Pasca -> "Bayar Sekarang"
            state.cmd == PpobCmd.Prepaid && state.needsNameCheck() -> "Beli"
            else -> "Bayar ${formatRp(state.selectedProduct?.sellPrice)}"
        }
        else -> null
    }
    val primaryEnabled = when (state.step) {
        PpobStep.Input ->
            state.customerNo.isNotBlank() && !state.submitting && !state.nameChecking
        PpobStep.Confirm ->
            !state.submitting && !state.nameChecking &&
                (state.cmd != PpobCmd.Prepaid || state.canSubmitPrepaid())
        else -> false
    }
    val showPrimary = primaryLabel != null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CardSurface)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        HorizontalDivider(color = DividerSoft)
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, FieldOutline),
                enabled = !state.submitting && !state.nameChecking,
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("Kembali", color = TextPrimary, fontWeight = FontWeight.SemiBold)
            }
            if (showPrimary) {
                Box(modifier = Modifier.weight(1.35f)) {
                    ObillGradientButton(
                        text = primaryLabel!!,
                        onClick = onPrimary,
                        enabled = primaryEnabled,
                    )
                }
            }
        }
    }
}

@Composable
private fun CmdStep(viewModel: PpobViewModel) {
    val state by viewModel.state.collectAsState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Pilih tipe transaksi",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
        )
        PpobCmd.entries.forEach { cmd ->
            ServiceTypeCard(
                cmd = cmd,
                selected = false,
                onClick = { viewModel.selectCmd(cmd) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(4.dp))
        SyncProductsCard(
            lastSyncAt = state.syncLastAt,
            waitLabel = state.syncWaitLabel,
            countdownSec = state.syncCooldownRemainingSec,
            canSync = state.syncCanSync && !state.syncBusy,
            busy = state.syncBusy,
            onSync = viewModel::startProductSync,
        )
    }
}

@Composable
private fun SyncProductsCard(
    lastSyncAt: String?,
    waitLabel: String?,
    countdownSec: Int?,
    canSync: Boolean,
    busy: Boolean,
    onSync: () -> Unit,
) {
    val countdownText = when {
        countdownSec != null && countdownSec > 0 ->
            com.obill.app.data.remote.formatSyncCountdownLabel(countdownSec)
        !waitLabel.isNullOrBlank() && !canSync -> waitLabel
        else -> null
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = PageBackground,
        border = BorderStroke(1.dp, DividerSoft),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Katalog Digiflazz",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = when {
                    !lastSyncAt.isNullOrBlank() -> "Terakhir sync: $lastSyncAt"
                    else -> "Belum ada info sync produk."
                },
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            if (countdownText != null) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StatusPendingBg,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = countdownText,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = StatusPending,
                            modifier = Modifier.weight(1f),
                        )
                        if (countdownSec != null && countdownSec > 0) {
                            Text(
                                text = "%d s".format(countdownSec),
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = StatusPending,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onSync,
                enabled = canSync && !busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.5.dp, if (canSync) BlueBrand else FieldOutline),
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        color = BlueBrand,
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Sedang sync…", color = TextSecondary)
                } else {
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = null,
                        tint = if (canSync) BlueBrand else TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (countdownSec != null && countdownSec > 0) {
                            "Tunggu $countdownSec dtk"
                        } else {
                            "Sync Produk"
                        },
                        color = if (canSync) BlueBrand else TextSecondary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryStep(state: PpobUiState, viewModel: PpobViewModel) {
    val kinds = remember(state.products) {
        state.products.map { it.resolvedKind() }.distinct()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = PrimarySoft,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = state.cmd?.label ?: "-",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelMedium,
                color = BlueBrand,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(14.dp))

        when {
            state.loadingCatalog -> {
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = BlueBrand)
                }
            }
            state.catalogError != null && state.products.isEmpty() -> {
                EmptyBlock(
                    message = state.catalogError!!,
                    actionLabel = "Sync Produk",
                    onAction = viewModel::startProductSync,
                    secondaryLabel = "Muat ulang",
                    onSecondary = viewModel::loadCatalog,
                )
            }
            kinds.isEmpty() -> EmptyBlock(
                message = "Belum ada kategori produk. Sync katalog Digiflazz dulu.",
                actionLabel = "Sync Produk",
                onAction = viewModel::startProductSync,
            )
            else -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                ) {
                    items(kinds, key = { it }) { kind ->
                        KindCard(
                            kind = kind,
                            selected = false,
                            onClick = { viewModel.selectKind(kind) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductStep(state: PpobUiState, viewModel: PpobViewModel) {
    val filtered = remember(
        state.products,
        state.selectedKind,
        state.selectedBrand,
        state.searchQuery,
    ) {
        state.products
            .asSequence()
            .filter { it.resolvedKind() == state.selectedKind }
            .filter {
                state.selectedBrand == null ||
                    it.resolvedBrand().equals(state.selectedBrand, ignoreCase = true)
            }
            .filter {
                val q = state.searchQuery.trim()
                if (q.isEmpty()) true
                else {
                    it.productName.orEmpty().contains(q, ignoreCase = true) ||
                        it.buyerSkuCode.contains(q, ignoreCase = true) ||
                        it.resolvedBrand().contains(q, ignoreCase = true)
                }
            }
            .toList()
    }
    val brands = remember(state.products, state.selectedKind) {
        state.products
            .filter { it.resolvedKind() == state.selectedKind }
            .map { it.resolvedBrand() }
            .distinct()
            .sorted()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = PrimarySoft,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "${state.cmd?.label.orEmpty()} · ${kindLabel(state.selectedKind.orEmpty())}",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelMedium,
                color = BlueBrand,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(10.dp))

        if (brands.size > 1) {
            ChipRow(
                items = brands.map { it to it },
                selectedKey = state.selectedBrand,
                onSelect = viewModel::setBrand,
                allowClear = true,
            )
            Spacer(Modifier.height(10.dp))
        }

        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = viewModel::setSearch,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Cari nama / SKU") },
            leadingIcon = {
                Icon(Icons.Filled.Search, contentDescription = null, tint = TextSecondary)
            },
            colors = obillOutlinedFieldColors(),
            shape = RoundedCornerShape(14.dp),
        )
        Spacer(Modifier.height(12.dp))

        if (filtered.isEmpty()) {
            EmptyBlock(message = "Tidak ada produk pada kategori ini.")
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
            ) {
                items(filtered, key = { it.buyerSkuCode }) { product ->
                    ProductCard(
                        product = product,
                        selected = state.selectedProduct?.buyerSkuCode == product.buyerSkuCode,
                        onClick = { viewModel.selectProduct(product) },
                    )
                }
            }
        }
    }
}

@Composable
private fun InputStep(state: PpobUiState, viewModel: PpobViewModel) {
    val product = state.selectedProduct ?: return
    val label = when {
        product.needsNameCheck && product.nameCheckType.equals("pln", ignoreCase = true) ->
            "Nomor meter / ID pelanggan"
        product.needsNameCheck && product.nameCheckType.equals("dana", ignoreCase = true) ->
            "Nomor HP DANA"
        product.resolvedKind() == "pln" -> "Nomor meter / ID pelanggan"
        product.resolvedKind() == "pascabayar" -> "ID pelanggan / nomor tagihan"
        product.resolvedKind() == "game" || product.resolvedKind() == "games" ->
            "ID / username game"
        else -> "Nomor HP tujuan"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        SummaryCard(
            title = product.productName ?: product.buyerSkuCode,
            rows = listOf(
                "Kategori Produk" to product.resolvedBrand(),
                "Harga Jual" to formatRp(product.sellPrice),
                "Komisi Penjualan" to formatRp(product.komisi ?: 0.0),
            ),
        )
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = state.customerNo,
            onValueChange = viewModel::setCustomerNo,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text(label) },
            enabled = !state.nameChecking,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = obillOutlinedFieldColors(),
            shape = RoundedCornerShape(14.dp),
        )
        if (state.nameChecking) {
            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = BlueBrand, modifier = Modifier.size(28.dp))
            }
        }
        if (state.submitError != null) {
            Spacer(Modifier.height(10.dp))
            ErrorBanner(state.submitError!!)
        }
    }
}

@Composable
private fun ConfirmStep(state: PpobUiState, viewModel: PpobViewModel) {
    val product = state.selectedProduct ?: return
    val inquiry = state.inquiry
    val tx = state.result?.transaction
    val pascaName = inquiryField(inquiry, "customer_name", "nama", "name", "subscriber_name")
    val period = inquiryField(inquiry, "period", "periode", "bulan")
    val amount = tx?.amount ?: tx?.sellPrice ?: product.sellPrice
    val needsName = state.needsNameCheck()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        SummaryCard(
            title = product.productName ?: "Ringkasan",
            rows = buildList {
                add("Tujuan" to state.customerNo)
                add("Kategori Produk" to product.resolvedBrand())
                if (state.cmd == PpobCmd.Pasca && state.inquiryReady) {
                    if (!pascaName.isNullOrBlank()) add("Nama" to pascaName)
                    if (!period.isNullOrBlank()) add("Periode" to period)
                    add("Ref" to (state.inquiryRefId ?: "-"))
                    add("Total" to formatRp(amount))
                } else {
                    add("Harga Jual" to formatRp(product.sellPrice))
                }
                add("Komisi Penjualan" to formatRp(product.komisi ?: tx?.komisi ?: 0.0))
            },
        )

        if (needsName && state.cmd == PpobCmd.Prepaid) {
            Spacer(Modifier.height(12.dp))
            NameCheckCard(state = state, onEditNumber = viewModel::clearNameCheckForEdit)
        }

        if (state.cmd == PpobCmd.Pasca && !state.inquiryReady) {
            Spacer(Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = PageBackground,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Tagihan akan dicek dulu. Setelah bayar, potongan dari saldo PPOB (bukan saldo hotspot).",
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }

        if (state.submitError != null) {
            Spacer(Modifier.height(10.dp))
            ErrorBanner(state.submitError!!)
        }
        if (state.submitting || state.nameChecking) {
            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = BlueBrand, modifier = Modifier.size(28.dp))
            }
        }
    }
}

@Composable
private fun NameCheckCard(
    state: PpobUiState,
    onEditNumber: () -> Unit,
) {
    val name = state.customerName?.takeIf { it.isNotBlank() }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = if (name != null) StatusSuccessBg else PageBackground,
        border = BorderStroke(
            1.dp,
            if (name != null) StatusSuccess.copy(alpha = 0.35f) else DividerSoft,
        ),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = "Nama Pelanggan",
                style = MaterialTheme.typography.labelMedium,
                color = if (name != null) StatusSuccess else TextSecondary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = name ?: "Nama belum terverifikasi",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
            )
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onEditNumber) { Text("Ubah nomor") }
        }
    }
}

@Composable
private fun ResultStep(
    state: PpobUiState,
    viewModel: PpobViewModel,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val tx = state.result?.transaction
    val outcome = resolvePpobOutcome(tx)
    val success = outcome == PpobOutcome.Success
    val pending = outcome == PpobOutcome.Pending
    val failed = outcome == PpobOutcome.Failed
    val isPln = tx?.isPlnKind() == true ||
        (state.selectedProduct?.resolvedKind().orEmpty().contains("pln", ignoreCase = true))
    // Token listrik: transaction.token, fallback sn (khusus PLN / bila ada SN).
    val token = when {
        isPln -> tx?.resolvedToken()
        else -> tx?.resolvedToken()
    }
    val sellPrice = tx?.resolvedSellPrice()
    var showWaForm by remember { mutableStateOf(false) }
    var buyerPhone by remember(tx?.buyerPhone) {
        mutableStateOf(tx?.buyerPhone.orEmpty().filter { it.isDigit() || it == '+' })
    }
    var buyerPhoneError by remember { mutableStateOf<String?>(null) }

    val title = when (outcome) {
        PpobOutcome.Success -> "Transaksi Sukses"
        PpobOutcome.Pending -> "Sedang Diproses"
        PpobOutcome.Failed -> "Transaksi Gagal"
    }
    val detailMessage = when {
        failed -> ppobFailureReason(tx, state.result?.message ?: state.result?.error)
        success -> tx?.message?.takeIf { it.isNotBlank() }
            ?: state.result?.message?.takeIf { it.isNotBlank() }
            ?: "Transaksi berhasil."
        else -> tx?.message?.takeIf { it.isNotBlank() }
            ?: "Menunggu konfirmasi dari Digiflazz…"
    }
    val (icon, tint, bg) = when (outcome) {
        PpobOutcome.Success -> Triple(Icons.Filled.CheckCircle, StatusSuccess, StatusSuccessBg)
        PpobOutcome.Pending -> Triple(Icons.Filled.HourglassTop, StatusPending, StatusPendingBg)
        PpobOutcome.Failed -> Triple(Icons.Filled.Error, StatusError, StatusErrorBg)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(bg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(42.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = detailMessage,
            color = if (failed) StatusError else TextSecondary,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (pending && state.polling) {
            Spacer(Modifier.height(10.dp))
            CircularProgressIndicator(color = StatusPending, modifier = Modifier.size(22.dp))
        }
        if (!state.pollError.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = StatusErrorBg,
            ) {
                Text(
                    text = state.pollError!!,
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusError,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        SummaryCard(
            title = tx?.productName ?: state.selectedProduct?.productName ?: "Transaksi",
            rows = buildList {
                add("Tujuan" to (tx?.customerNo ?: state.customerNo))
                add("Ref" to (tx?.refId ?: "-"))
                add("Status" to (tx?.status ?: title))
                if (!tx?.rc.isNullOrBlank()) add("RC" to tx!!.rc!!)
                // Harga jual ke pembeli / referensi potongan PPOB — BUKAN saldo hotspot.
                add("Harga Jual" to formatRp(sellPrice))
                if ((tx?.komisi ?: 0.0) > 0) add("Komisi Penjualan" to formatRp(tx?.komisi))
            },
        )

        if (success && isPln && !token.isNullOrBlank()) {
            Spacer(Modifier.height(12.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = PrimarySoft,
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = if (isPln) "Token Listrik" else "Token / SN",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = token,
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                copyTextToClipboard(context, token, label = "Token")
                                Toast.makeText(context, "Token disalin", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.5.dp, FieldOutline),
                        ) {
                            Icon(
                                Icons.Filled.ContentCopy,
                                contentDescription = null,
                                tint = TextPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Salin Token", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = {
                                buyerPhoneError = null
                                showWaForm = true
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = WhatsAppGreen,
                                contentColor = Color.White,
                            ),
                        ) {
                            Text("Kirim ke WA", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        if (success && !isPln && !token.isNullOrBlank()) {
            Spacer(Modifier.height(12.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = PrimarySoft,
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Token / SN", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = token,
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        if (pending) {
            ObillGradientButton(
                text = if (state.polling) "Memeriksa status…" else "Periksa Status",
                onClick = viewModel::refreshTransactionResult,
                enabled = !state.polling,
            )
            Spacer(Modifier.height(8.dp))
        }
        ObillGradientButton(text = "Transaksi Baru", onClick = viewModel::newTransaction)
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
            Text("Tutup")
        }
    }

    if (showWaForm && success && !token.isNullOrBlank()) {
        SendTokenWhatsAppDialog(
            buyerPhone = buyerPhone,
            phoneError = buyerPhoneError,
            onPhoneChange = {
                buyerPhone = it.filter { ch -> ch.isDigit() || ch == '+' }
                buyerPhoneError = null
            },
            onDismiss = { showWaForm = false },
            onSend = {
                val normalized = normalizeWhatsAppPhone(buyerPhone)
                if (normalized == null) {
                    buyerPhoneError = "Nomor WhatsApp pembeli tidak valid."
                    return@SendTokenWhatsAppDialog
                }
                val message = buildBuyerPpobShareText(
                    tx = tx,
                    token = token,
                    customerName = state.customerName,
                    fallbackCustomerNo = state.customerNo,
                    fallbackProductName = state.selectedProduct?.productName,
                    isPln = isPln,
                )
                val opened = openWhatsAppToNumber(context, normalized, message)
                if (opened) {
                    showWaForm = false
                } else {
                    buyerPhoneError = "Tidak bisa membuka WhatsApp."
                }
            },
        )
    }
}

@Composable
private fun SendTokenWhatsAppDialog(
    buyerPhone: String,
    phoneError: String?,
    onPhoneChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSend: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(20.dp),
            color = CardSurface,
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Kirim ke WhatsApp",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Masukkan nomor WhatsApp pembeli. Ringkasan berisi token & harga jual saja (tanpa komisi).",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = buyerPhone,
                    onValueChange = onPhoneChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Nomor WhatsApp pembeli") },
                    placeholder = { Text("08xxxxxxxxxx") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    isError = phoneError != null,
                    supportingText = phoneError?.let { { Text(it, color = StatusError) } },
                    colors = obillOutlinedFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onSend,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    enabled = buyerPhone.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WhatsAppGreen,
                        contentColor = Color.White,
                    ),
                ) {
                    Text("Kirim Ringkasan", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text("Batal")
                }
            }
        }
    }
}

private fun copyTextToClipboard(context: Context, text: String, label: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun normalizeWhatsAppPhone(raw: String): String? {
    val digits = raw.filter { it.isDigit() }
    if (digits.length < 9) return null
    val normalized = when {
        digits.startsWith("62") -> digits
        digits.startsWith("0") -> "62${digits.drop(1)}"
        else -> digits
    }
    return normalized.takeIf { it.length in 10..15 }
}

private fun openWhatsAppToNumber(context: Context, phoneE164Digits: String, message: String): Boolean {
    val uri = Uri.parse(
        "https://wa.me/$phoneE164Digits?text=${Uri.encode(message)}",
    )
    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return runCatching {
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}

private fun buildBuyerPpobShareText(
    tx: PpobTransactionDto?,
    token: String,
    customerName: String?,
    fallbackCustomerNo: String,
    fallbackProductName: String?,
    isPln: Boolean,
): String {
    val product = tx?.productName ?: fallbackProductName ?: if (isPln) "Token Listrik PLN" else "Transaksi PPOB"
    val customerNo = tx?.customerNo ?: fallbackCustomerNo
    val sellPrice = formatRp(tx?.resolvedSellPrice() ?: tx?.sellPrice)
    val ref = tx?.refId?.takeIf { it.isNotBlank() }
    val name = customerName?.takeIf { it.isNotBlank() }
    return buildString {
        appendLine(if (isPln) "*Bukti Token Listrik PLN*" else "*Bukti Transaksi PPOB*")
        appendLine()
        appendLine("Produk: $product")
        appendLine("ID Pelanggan: $customerNo")
        if (!name.isNullOrBlank()) appendLine("Nama: $name")
        appendLine()
        appendLine(if (isPln) "Token Listrik:" else "Token / SN:")
        appendLine(token)
        appendLine()
        appendLine("Harga: $sellPrice")
        if (!ref.isNullOrBlank()) appendLine("Ref: $ref")
        appendLine("Status: Sukses")
        appendLine()
        append("Terima kasih.")
    }.trim()
}

@Composable
private fun HistoryStep(state: PpobUiState, viewModel: PpobViewModel) {
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = viewModel::goBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Kembali")
            }
        }
        when {
            state.historyLoading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = BlueBrand)
                }
            }
            state.historyError != null && state.history.isEmpty() -> {
                EmptyBlock(
                    message = state.historyError!!,
                    actionLabel = "Coba lagi",
                    onAction = viewModel::loadHistory,
                )
            }
            state.history.isEmpty() -> EmptyBlock(message = "Belum ada transaksi PPOB.")
            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.history, key = { it.refId ?: it.hashCode().toString() }) { tx ->
                        HistoryCard(tx)
                    }
                }
            }
        }
    }
}

@Composable
private fun ServiceTypeCard(
    cmd: PpobCmd,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .heightIn(min = 88.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) PrimarySoft else PageBackground,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.5.dp,
            color = if (selected) BlueBrand else FieldOutline,
        ),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(PrimarySoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (cmd == PpobCmd.Prepaid) Icons.Filled.Bolt else Icons.Filled.ReceiptLong,
                    contentDescription = null,
                    tint = BlueBrand,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(cmd.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                Spacer(Modifier.height(2.dp))
                Text(
                    cmd.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun KindCard(
    kind: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .heightIn(min = 72.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) PrimarySoft else PageBackground,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) BlueBrand else DividerSoft,
        ),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) BlueBrand.copy(alpha = 0.15f) else CardSurface),
                contentAlignment = Alignment.Center,
            ) {
                Icon(kindIcon(kind), contentDescription = null, tint = BlueBrand, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(
                kindLabel(kind),
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun kindIcon(kind: String): ImageVector = when (kind.lowercase()) {
    "pulsa" -> Icons.Filled.PhoneAndroid
    "data" -> Icons.Filled.Wifi
    "pln" -> Icons.Filled.Bolt
    "emoney" -> Icons.Filled.AccountBalanceWallet
    "game", "games" -> Icons.Filled.SportsEsports
    "pascabayar" -> Icons.Filled.ReceiptLong
    else -> Icons.Filled.Payments
}

@Composable
private fun ProductCard(
    product: PpobProductDto,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) PrimarySoft else PageBackground,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) BlueBrand else DividerSoft,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = product.productName ?: product.buyerSkuCode,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = product.resolvedBrand(),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatRp(product.sellPrice),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = BlueBrand,
                )
                if ((product.komisi ?: 0.0) > 0) {
                    Text(
                        text = "Komisi ${formatRp(product.komisi)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusSuccess,
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryCard(tx: PpobTransactionDto) {
    val outcome = resolvePpobOutcome(tx)
    val badgeBg = when (outcome) {
        PpobOutcome.Success -> StatusSuccessBg
        PpobOutcome.Pending -> StatusPendingBg
        PpobOutcome.Failed -> StatusErrorBg
    }
    val badgeFg = when (outcome) {
        PpobOutcome.Success -> StatusSuccess
        PpobOutcome.Pending -> StatusPending
        PpobOutcome.Failed -> StatusError
    }
    val badgeText = when (outcome) {
        PpobOutcome.Success -> "Sukses"
        PpobOutcome.Pending -> "Pending"
        PpobOutcome.Failed -> "Gagal"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = PageBackground,
        border = BorderStroke(1.dp, DividerSoft),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = tx.productName ?: tx.buyerSkuCode ?: "-",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                StatusPill(text = badgeText, bg = badgeBg, fg = badgeFg)
            }
            Spacer(Modifier.height(6.dp))
            Text(tx.customerNo ?: "-", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatRp(tx.sellPrice), fontWeight = FontWeight.Medium, color = TextPrimary)
                Text(tx.createdAt ?: "", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
        }
    }
}

@Composable
private fun SummaryCard(title: String, rows: List<Pair<String, String>>) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = PageBackground,
        border = BorderStroke(1.dp, DividerSoft),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
            Spacer(Modifier.height(10.dp))
            rows.forEachIndexed { index, (label, value) ->
                if (index > 0) {
                    HorizontalDivider(color = DividerSoft, modifier = Modifier.padding(vertical = 8.dp))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label, color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        value,
                        color = TextPrimary,
                        fontWeight = FontWeight.Medium,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.End,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ChipRow(
    items: List<Pair<String, String>>,
    selectedKey: String?,
    onSelect: (String?) -> Unit,
    allowClear: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (allowClear) {
            MiniChip(label = "Semua", selected = selectedKey == null, onClick = { onSelect(null) })
        }
        items.forEach { (key, label) ->
            MiniChip(
                label = label,
                selected = selectedKey == key,
                onClick = { onSelect(if (selectedKey == key && allowClear) null else key) },
            )
        }
    }
}

@Composable
private fun MiniChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .heightIn(min = 34.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = if (selected) PrimarySoft else PageBackground,
        border = BorderStroke(1.dp, if (selected) BlueBrand.copy(alpha = 0.45f) else DividerSoft),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) BlueBrand else TextSecondary,
        )
    }
}

@Composable
private fun StatusPill(text: String, bg: Color, fg: Color) {
    Surface(shape = RoundedCornerShape(999.dp), color = bg) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg,
        )
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = StatusErrorBg,
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(12.dp),
            color = StatusError,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun EmptyBlock(
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(message, color = TextSecondary, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(10.dp))
            TextButton(onClick = onAction) { Text(actionLabel) }
        }
        if (secondaryLabel != null && onSecondary != null) {
            TextButton(onClick = onSecondary) { Text(secondaryLabel) }
        }
    }
}
