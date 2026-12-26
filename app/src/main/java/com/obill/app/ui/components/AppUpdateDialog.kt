package com.obill.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.obill.app.data.repository.AppReleaseInfo
import com.obill.app.ui.theme.BlueBrand
import com.obill.app.ui.theme.BlueBrandDark
import com.obill.app.ui.theme.CardSurface
import com.obill.app.ui.theme.DividerSoft
import com.obill.app.ui.theme.PageBackground
import com.obill.app.ui.theme.PrimarySoft
import com.obill.app.ui.theme.StatusError
import com.obill.app.ui.theme.TextPrimary
import com.obill.app.ui.theme.TextSecondary

enum class AppUpdateUiState {
    Ready,
    Downloading,
    Installing,
    Error,
}

@Composable
fun AppUpdateDialog(
    release: AppReleaseInfo,
    currentVersion: String,
    uiState: AppUpdateUiState,
    downloadProgress: Int,
    errorMessage: String?,
    onUpdateClick: () -> Unit,
    onRetryClick: () -> Unit,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = downloadProgress / 100f,
        animationSpec = tween(300, easing = FastOutSlowInEasing),
        label = "update-progress",
    )

    Dialog(
        onDismissRequest = { },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        AnimatedVisibility(
            visible = true,
            enter = fadeIn(tween(280)) + scaleIn(
                initialScale = 0.92f,
                animationSpec = tween(320, easing = FastOutSlowInEasing),
            ),
            exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.95f),
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                elevation = CardDefaults.elevatedCardElevation(defaultElevation = 12.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(BlueBrand, BlueBrandDark),
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(PrimarySoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (uiState == AppUpdateUiState.Downloading) {
                                    Icons.Filled.CloudDownload
                                } else {
                                    Icons.Filled.SystemUpdate
                                },
                                contentDescription = null,
                                tint = BlueBrand,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "Pembaruan Tersedia",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Versi baru siap dipasang agar aplikasi tetap aman dan lancar.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            VersionChip(
                                label = "Saat ini",
                                version = currentVersion,
                                emphasized = false,
                                modifier = Modifier.weight(1f),
                            )
                            VersionChip(
                                label = "Baru",
                                version = release.latestVersion,
                                emphasized = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (!release.releaseNotes.isNullOrBlank()) {
                            Spacer(Modifier.height(16.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = PageBackground,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .padding(14.dp)
                                        .heightIn(max = 200.dp)
                                        .verticalScroll(rememberScrollState()),
                                ) {
                                    Text(
                                        "Yang baru",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextPrimary,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    parseReleaseNoteLines(release.releaseNotes).forEach { line ->
                                        Row(
                                            modifier = Modifier.padding(vertical = 3.dp),
                                            verticalAlignment = Alignment.Top,
                                        ) {
                                            Text("•", color = BlueBrand, fontWeight = FontWeight.Bold)
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                line,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                        AnimatedContent(
                            targetState = uiState,
                            transitionSpec = {
                                fadeIn(tween(220)) togetherWith fadeOut(tween(160))
                            },
                            label = "update-state",
                        ) { state ->
                            when (state) {
                                AppUpdateUiState.Ready -> {
                                    ObillGradientButton(
                                        text = "Unduh & Pasang Sekarang",
                                        onClick = onUpdateClick,
                                        enabled = true,
                                    )
                                }
                                AppUpdateUiState.Downloading -> {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                "Mengunduh…",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = TextPrimary,
                                            )
                                            Text(
                                                "$downloadProgress%",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = BlueBrand,
                                            )
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        LinearProgressIndicator(
                                            progress = { animatedProgress.coerceIn(0f, 1f) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(8.dp)
                                                .clip(RoundedCornerShape(99.dp)),
                                            color = BlueBrand,
                                            trackColor = DividerSoft,
                                        )
                                    }
                                }
                                AppUpdateUiState.Installing -> {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(36.dp),
                                            color = BlueBrand,
                                            strokeWidth = 3.dp,
                                        )
                                        Spacer(Modifier.height(12.dp))
                                        Text(
                                            "Membuka pemasang…",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextSecondary,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            "Ikuti petunjuk di layar untuk menyelesaikan update.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                                AppUpdateUiState.Error -> {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = errorMessage ?: "Gagal mengunduh update.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = StatusError,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        Spacer(Modifier.height(14.dp))
                                        ObillGradientButton(
                                            text = "Coba Lagi",
                                            onClick = onRetryClick,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VersionChip(
    label: String,
    version: String,
    emphasized: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (emphasized) PrimarySoft else PageBackground,
        border = BorderStroke(
            1.dp,
            if (emphasized) BlueBrand.copy(alpha = 0.35f) else DividerSoft,
        ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(
                version,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (emphasized) BlueBrand else TextPrimary,
            )
        }
    }
}

private fun parseReleaseNoteLines(raw: String): List<String> {
    return raw
        .lineSequence()
        .map { it.trim().removePrefix("•").removePrefix("-").trim() }
        .filter { it.isNotBlank() && !it.startsWith("Apa yang baru", ignoreCase = true) }
        .filter { !it.matches(Regex("Release\\s+\\d.*", RegexOption.IGNORE_CASE)) }
        .toList()
}
