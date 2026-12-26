package com.obill.app.feature.profile

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.canhub.cropper.CropImageContract
import com.canhub.cropper.CropImageContractOptions
import com.canhub.cropper.CropImageOptions
import com.canhub.cropper.CropImageView
import com.obill.app.data.remote.SaldoTopupItemDto
import com.obill.app.ui.components.ObillCard
import com.obill.app.ui.components.ObillGradientButton
import com.obill.app.ui.components.ObillTopBar
import com.obill.app.ui.components.RemoteUserAvatar
import com.obill.app.ui.components.obillOutlinedFieldColors
import com.obill.app.ui.formatRupiahPlain
import com.obill.app.ui.theme.BlueBrand
import com.obill.app.ui.theme.PageBackground
import com.obill.app.ui.theme.StatusError
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterialApi::class)
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    onLogout: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(Unit) { viewModel.load() }
    var refreshing by remember { mutableStateOf(false) }
    val pullRefreshState = rememberPullRefreshState(
        refreshing = refreshing,
        onRefresh = {
            refreshing = true
            viewModel.load()
        },
    )
    LaunchedEffect(state.loading, state.topupLoading) {
        if (!state.loading && !state.topupLoading) refreshing = false
    }
    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PageBackground)
            .pullRefresh(pullRefreshState),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ObillTopBar(title = "Profil")
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            ) {
                when {
                    state.loading -> {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                        ) { CircularProgressIndicator() }
                    }

                    state.error != null -> Text(state.error!!, color = MaterialTheme.colorScheme.error)
                    state.data != null -> {
                        val d = state.data!!
                        ObillCard {
                            val avatarSeed = d.email.orEmpty().ifBlank { d.id?.toString().orEmpty() }
                                .ifBlank { d.name.orEmpty() }
                            val displayForInitial = d.name.orEmpty().ifBlank { d.email.orEmpty() }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ProfileAvatarEditor(
                                    seed = avatarSeed.ifBlank { "seller" },
                                    displayForInitial = displayForInitial,
                                    imageUrl = d.imageUrl,
                                    photoLoading = state.photoLoading,
                                    hasCustomPhoto = ProfileViewModel.hasCustomPhoto(d),
                                    enabled = !state.saveLoading && !state.photoLoading,
                                    onPicked = { uri -> viewModel.uploadProfilePhoto(context, uri) },
                                    onRemove = viewModel::removeProfilePhoto,
                                    onCropError = viewModel::setPhotoError,
                                )
                                Spacer(Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Profil Seller", style = MaterialTheme.typography.labelLarge)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = d.name.orEmpty().ifBlank { "-" },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    d.email?.takeIf { it.isNotBlank() }?.let { em ->
                                        Text(
                                            text = em,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "Ketuk foto untuk mengubah",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            state.photoError?.let { err ->
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    err,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        Text("Edit Profil", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        ObillCard {
                            OutlinedTextField(
                                value = state.editName,
                                onValueChange = viewModel::onEditNameChange,
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                label = { Text("Nama") },
                                colors = obillOutlinedFieldColors(),
                                enabled = !state.saveLoading,
                            )
                            Spacer(Modifier.height(12.dp))
                            OutlinedTextField(
                                value = d.email.orEmpty(),
                                onValueChange = {},
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                label = { Text("Email") },
                                colors = obillOutlinedFieldColors(),
                                enabled = false,
                                readOnly = true,
                            )
                            Spacer(Modifier.height(12.dp))
                            OutlinedTextField(
                                value = state.editHp,
                                onValueChange = viewModel::onEditHpChange,
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                label = { Text("No. WA / HP") },
                                colors = obillOutlinedFieldColors(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                enabled = !state.saveLoading,
                            )
                            Spacer(Modifier.height(12.dp))
                            OutlinedTextField(
                                value = d.deviceId.orEmpty().ifBlank { "-" },
                                onValueChange = {},
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                label = { Text("Device ID") },
                                colors = obillOutlinedFieldColors(),
                                enabled = false,
                                readOnly = true,
                            )
                            Spacer(Modifier.height(12.dp))
                            OutlinedTextField(
                                value = d.saldo?.let { formatRupiahPlain(it).replace("Rp ", "Rp. ") } ?: "-",
                                onValueChange = {},
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                label = { Text("Saldo") },
                                colors = obillOutlinedFieldColors(),
                                enabled = false,
                                readOnly = true,
                            )
                            if (!d.dateCreated.isNullOrBlank()) {
                                Spacer(Modifier.height(8.dp))
                                DetailRow("Tanggal bergabung", formatProfileDate(d.dateCreated))
                            }

                            Spacer(Modifier.height(16.dp))
                            Text(
                                "Ganti password (opsional)",
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Spacer(Modifier.height(8.dp))
                            PasswordField(
                                value = state.currentPassword,
                                onValueChange = viewModel::onCurrentPasswordChange,
                                label = "Password lama",
                                enabled = !state.saveLoading,
                            )
                            Spacer(Modifier.height(12.dp))
                            PasswordField(
                                value = state.newPassword,
                                onValueChange = viewModel::onNewPasswordChange,
                                label = "Password baru",
                                enabled = !state.saveLoading,
                            )

                            state.saveError?.let { err ->
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    err,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }

                            Spacer(Modifier.height(16.dp))
                            if (state.saveLoading) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.padding(8.dp))
                                }
                            } else {
                                ObillGradientButton(
                                    text = "Simpan",
                                    onClick = viewModel::saveProfile,
                                )
                            }
                        }

                        Spacer(Modifier.height(20.dp))
                        Text("History top up", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))

                        when {
                            state.topupLoading -> {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                ) { CircularProgressIndicator(modifier = Modifier.padding(8.dp)) }
                            }

                            state.topupError != null -> {
                                Text(
                                    state.topupError!!,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }

                            else -> {
                                val envMsg = state.topupApiMessage?.takeIf { it.isNotBlank() }
                                if (envMsg != null) {
                                    Text(
                                        envMsg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                                    )
                                    Spacer(Modifier.height(8.dp))
                                }

                                val h = state.topupHistory
                                if (h != null) {
                                    ObillCard {
                                        Text(
                                            "Total Saldo Bulan ${currentMonthName()}",
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        DetailRow("Bulan", monthName(h.month))
                                        DetailRow("Tahun", h.year?.toString() ?: "-")
                                        DetailRow(
                                            "Total Saldo",
                                            h.totalAmount?.let {
                                                formatRupiahPlain(it.toDouble()).replace("Rp ", "Rp. ")
                                            } ?: "-",
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))

                                    if (h.items.isEmpty()) {
                                        Text(
                                            "Belum ada riwayat top-up pada periode ini.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                                        )
                                    } else {
                                        h.items.forEach { item ->
                                            Spacer(Modifier.height(8.dp))
                                            TopupItemCard(item)
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = { viewModel.logout(onLogout) },
                            enabled = !state.logoutLoading && !state.saveLoading && !state.photoLoading,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                        ) {
                            Text(if (state.logoutLoading) "Memproses…" else "Keluar")
                        }
                    }
                }
            }
        }
        PullRefreshIndicator(
            refreshing = refreshing,
            state = pullRefreshState,
            modifier = Modifier.align(Alignment.TopCenter),
        )
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp),
        )
    }
}

@Composable
private fun ProfileAvatarEditor(
    seed: String,
    displayForInitial: String,
    imageUrl: String?,
    photoLoading: Boolean,
    hasCustomPhoto: Boolean,
    enabled: Boolean,
    onPicked: (Uri) -> Unit,
    onRemove: () -> Unit,
    onCropError: (String) -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }

    val cropImage = rememberLauncherForActivityResult(CropImageContract()) { result ->
        when {
            result.isSuccessful -> {
                val cropped = result.uriContent
                if (cropped != null) {
                    onPicked(cropped)
                } else {
                    onCropError("Hasil crop kosong. Coba lagi.")
                }
            }
            result.error != null -> {
                val msg = result.error?.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Gagal memotong foto."
                onCropError(msg)
            }
            else -> Unit // dibatalkan pengguna
        }
    }

    val pickMedia = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        cropImage.launch(
            CropImageContractOptions(
                uri = uri,
                cropImageOptions = CropImageOptions(
                    guidelines = CropImageView.Guidelines.ON,
                    fixAspectRatio = false,
                    cropShape = CropImageView.CropShape.RECTANGLE,
                    outputCompressFormat = Bitmap.CompressFormat.JPEG,
                    outputCompressQuality = 92,
                    outputRequestWidth = 1280,
                    outputRequestHeight = 1280,
                    outputRequestSizeOptions = CropImageView.RequestSizeOptions.RESIZE_INSIDE,
                    imageSourceIncludeCamera = false,
                    imageSourceIncludeGallery = false,
                    allowRotation = true,
                    allowFlipping = true,
                    multiTouchEnabled = true,
                    centerMoveEnabled = true,
                    showCropOverlay = true,
                    showProgressBar = true,
                    activityTitle = "Potong foto profil",
                ),
            ),
        )
    }

    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled) { showMenu = true },
        contentAlignment = Alignment.Center,
    ) {
        RemoteUserAvatar(
            seed = seed,
            size = 72.dp,
            fallbackInitialSource = displayForInitial,
            imageUrl = imageUrl,
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(24.dp)
                .clip(CircleShape)
                .background(BlueBrand),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.PhotoCamera,
                contentDescription = "Ubah foto",
                tint = Color.White,
                modifier = Modifier.size(14.dp),
            )
        }
        if (photoLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    color = Color.White,
                    strokeWidth = 2.dp,
                )
            }
        }
    }

    if (showMenu) {
        AlertDialog(
            onDismissRequest = { showMenu = false },
            title = { Text("Foto profil") },
            text = { Text("Pilih foto, lalu potong sebelum diunggah.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showMenu = false
                        pickMedia.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                ) {
                    Text("Pilih dari galeri")
                }
            },
            dismissButton = {
                Row {
                    if (hasCustomPhoto) {
                        TextButton(
                            onClick = {
                                showMenu = false
                                onRemove()
                            },
                        ) {
                            Text("Hapus foto", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = { showMenu = false }) {
                        Text("Batal")
                    }
                }
            },
        )
    }
}

@Composable
private fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    enabled: Boolean,
) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        label = { Text(label) },
        colors = obillOutlinedFieldColors(),
        enabled = enabled,
        visualTransformation = if (visible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    imageVector = if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (visible) "Sembunyikan" else "Tampilkan",
                )
            }
        },
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            modifier = Modifier.weight(0.42f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.End,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.58f),
        )
    }
}

@Composable
private fun TopupItemCard(item: SaldoTopupItemDto) {
    val amountLabel = item.amount?.let { formatRupiahPlain(it.toDouble()).replace("Rp ", "Rp. ") } ?: "-"
    val dateLabel = formatTopupDate(item.createdAt)
    val timeLabel = formatTopupTime(item.createdAt)
    val transactionNo = "${item.id}/TOPUP/${currentMonthNumber()}/2026"
    ObillCard {
        Text(transactionNo, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(8.dp))
        DetailRow("Jumlah", amountLabel)
        DetailRow("Tanggal", dateLabel)
        DetailRow("Waktu", timeLabel)
        DetailRow("Action by", item.createdByName.orEmpty().ifBlank { "-" })
    }
}

private fun currentMonthName(): String =
    SimpleDateFormat("MMMM", Locale("id", "ID")).format(Date())

private fun currentMonthNumber(): String =
    SimpleDateFormat("MM", Locale("id", "ID")).format(Date())

private fun monthName(month: Int?): String {
    if (month == null) return "-"
    val cal = Calendar.getInstance().apply {
        set(Calendar.MONTH, (month - 1).coerceIn(0, 11))
    }
    return SimpleDateFormat("MMMM", Locale("id", "ID")).format(cal.time)
}

private fun formatProfileDate(raw: String?): String {
    if (raw.isNullOrBlank()) return "-"
    return runCatching {
        val parsed = listOf(
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US),
            SimpleDateFormat("yyyy-MM-dd", Locale.US),
        ).asSequence().mapNotNull { fmt ->
            runCatching { fmt.parse(raw) }.getOrNull()
        }.firstOrNull() ?: return raw
        SimpleDateFormat("dd MMM yyyy", Locale("id", "ID")).format(parsed)
    }.getOrElse { raw }
}

private fun formatTopupDate(raw: String?): String {
    if (raw.isNullOrBlank()) return "-"
    return runCatching {
        val parsed = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).parse(raw) ?: return raw
        SimpleDateFormat("dd MMM yyyy", Locale("id", "ID")).format(parsed)
    }.getOrElse { raw }
}

private fun formatTopupTime(raw: String?): String {
    if (raw.isNullOrBlank()) return "-"
    return runCatching {
        val parsed = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).parse(raw) ?: return "-"
        SimpleDateFormat("HH:mm:ss", Locale("id", "ID")).format(parsed)
    }.getOrElse { "-" }
}
