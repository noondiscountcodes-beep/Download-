package com.example.vidora.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Downloading
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.vidora.engine.QualityMetadataParser
import com.example.vidora.model.BannerNotification
import com.example.vidora.model.DetectedMedia
import com.example.vidora.model.MediaQualityOption
import com.example.vidora.model.PermissionStatus
import com.example.vidora.model.SmartButtonState
import com.example.vidora.ui.PendingDownloadConfirmation
import com.example.vidora.ui.theme.AmberContainer
import com.example.vidora.ui.theme.AmberPulse
import com.example.vidora.ui.theme.CrimsonContainer
import com.example.vidora.ui.theme.CrimsonShield
import com.example.vidora.ui.theme.CyanContainer
import com.example.vidora.ui.theme.ElectricCyan
import com.example.vidora.ui.theme.EmeraldContainer
import com.example.vidora.ui.theme.EmeraldNeon
import com.example.vidora.ui.theme.GlassOutline
import com.example.vidora.ui.theme.MidnightCard
import com.example.vidora.ui.theme.MidnightElevated
import com.example.vidora.ui.theme.SoftViolet
import com.example.vidora.ui.theme.TechMonoStyle
import com.example.vidora.ui.theme.VioletContainer

@Composable
fun DetectionNotificationBanner(
    banner: BannerNotification?,
    onViewQualities: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = banner != null,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier,
    ) {
        if (banner != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MidnightElevated.copy(alpha = 0.96f),
                border = BorderStroke(
                    1.dp,
                    if (banner.isSourceChange) SoftViolet else ElectricCyan,
                ),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("detection_banner"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (banner.isSourceChange) VioletContainer else CyanContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayCircle,
                            contentDescription = null,
                            tint = if (banner.isSourceChange) SoftViolet else ElectricCyan,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (banner.isSourceChange) {
                                stringResource(R.string.banner_source_changed)
                            } else {
                                stringResource(R.string.banner_video_detected)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (banner.isSourceChange) SoftViolet else ElectricCyan,
                        )
                        Text(
                            text = banner.mediaTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(
                        onClick = onViewQualities,
                        modifier = Modifier.testTag("banner_view_qualities_btn"),
                    ) {
                        Text(
                            text = stringResource(R.string.banner_view_qualities),
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "إغلاق الإشعار",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SmartDownloadFloatingButton(
    state: SmartButtonState,
    detectedCount: Int,
    activeMedia: DetectedMedia?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = state != SmartButtonState.IDLE,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        modifier = modifier,
    ) {
        val infiniteTransition = rememberInfiniteTransition(label = "smart_btn_pulse")
        val pulseAlpha by infiniteTransition.animateFloat(
            initialValue = 0.45f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(
                animation = tween(1100),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "pulse",
        )

        val (labelRes, accentColor, containerColor, icon) = when (state) {
            SmartButtonState.VIDEO_DETECTED -> Quadruple(
                R.string.smart_btn_video_detected,
                ElectricCyan,
                CyanContainer,
                Icons.Filled.PlayCircle,
            )
            SmartButtonState.DOWNLOAD_AVAILABLE -> Quadruple(
                R.string.smart_btn_download_available,
                ElectricCyan,
                MidnightElevated,
                Icons.Filled.Download,
            )
            SmartButtonState.DOWNLOADING -> Quadruple(
                R.string.smart_btn_downloading,
                SoftViolet,
                VioletContainer,
                Icons.Filled.Downloading,
            )
            SmartButtonState.COMPLETED -> Quadruple(
                R.string.smart_btn_completed,
                EmeraldNeon,
                EmeraldContainer,
                Icons.Filled.CheckCircle,
            )
            SmartButtonState.UNSUPPORTED_MEDIA -> Quadruple(
                R.string.smart_btn_unsupported,
                AmberPulse,
                AmberContainer,
                Icons.Filled.WarningAmber,
            )
            SmartButtonState.PROTECTED_MEDIA -> Quadruple(
                R.string.smart_btn_protected,
                CrimsonShield,
                CrimsonContainer,
                Icons.Filled.Lock,
            )
            SmartButtonState.IDLE -> Quadruple(
                R.string.smart_btn_video_detected,
                ElectricCyan,
                MidnightCard,
                Icons.Filled.PlayCircle,
            )
        }

        val borderAlpha = if (state == SmartButtonState.DOWNLOAD_AVAILABLE || state == SmartButtonState.DOWNLOADING) {
            pulseAlpha
        } else {
            0.8f
        }

        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(24.dp),
            color = containerColor,
            border = BorderStroke(1.5.dp, accentColor.copy(alpha = borderAlpha)),
            shadowElevation = 12.dp,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("smart_download_button"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = stringResource(labelRes),
                    tint = accentColor,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val subtitle = when {
                        activeMedia == null -> null
                        activeMedia.qualities.isNotEmpty() -> {
                            val topTier = activeMedia.qualities.firstOrNull()?.tier?.label.orEmpty()
                            "المتاح: ${activeMedia.qualities.size} جودة • الأعلى $topTier"
                        }
                        else -> activeMedia.title
                    }
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (detectedCount > 1) {
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.2f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = "$detectedCount",
                            style = TechMonoStyle,
                            color = accentColor,
                        )
                    }
                }
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MediaQualityBottomSheet(
    detectedMediaList: List<DetectedMedia>,
    activeMedia: DetectedMedia?,
    onSelectMedia: (String) -> Unit,
    onDismiss: () -> Unit,
    onRequestDownload: (DetectedMedia, MediaQualityOption) -> Unit,
) {
    if (activeMedia == null) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedQualityId by remember(activeMedia.signatureId, activeMedia.qualities) {
        mutableStateOf(activeMedia.qualities.firstOrNull()?.id)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MidnightCard,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.testTag("media_quality_sheet"),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Filled.HighQuality,
                        contentDescription = null,
                        tint = ElectricCyan,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.sheet_media_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
            }

            if (detectedMediaList.size > 1) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${stringResource(R.string.sheet_detected_list_title)} (${detectedMediaList.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            detectedMediaList.forEachIndexed { index, item ->
                                FilterChip(
                                    selected = item.signatureId == activeMedia.signatureId,
                                    onClick = { onSelectMedia(item.signatureId) },
                                    label = {
                                        Text(
                                            text = "${index + 1}. ${item.title}",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyanContainer,
                                        selectedLabelColor = ElectricCyan,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MidnightElevated),
                    border = BorderStroke(1.dp, GlassOutline),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 104.dp, height = 64.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(CyanContainer, VioletContainer),
                                    )
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!activeMedia.thumbnailUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = activeMedia.thumbnailUrl,
                                    contentDescription = "صورة مصغرة للفيديو",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.matchParentSize(),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.PlayCircle,
                                    contentDescription = null,
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeMedia.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${stringResource(R.string.sheet_duration_label)}: ${
                                        QualityMetadataParser.formatDurationArabic(activeMedia.durationSeconds)
                                    }",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Verified,
                                    contentDescription = null,
                                    tint = SoftViolet,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "${stringResource(R.string.sheet_adapter_label)}: ${activeMedia.adapterName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SoftViolet,
                                )
                            }
                        }
                    }
                }
            }

            if (activeMedia.permissionStatus != PermissionStatus.ALLOWED) {
                item {
                    val isDrm = activeMedia.permissionStatus == PermissionStatus.PROTECTED_DRM
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDrm) CrimsonContainer else AmberContainer,
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (isDrm) CrimsonShield else AmberPulse,
                        ),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (isDrm) Icons.Filled.Security else Icons.Filled.Info,
                                    contentDescription = null,
                                    tint = if (isDrm) CrimsonShield else AmberPulse,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (isDrm) "محتوى محمي — التنزيل غير متاح" else "التنزيل غير متاح لهذا الوسيط",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isDrm) CrimsonShield else AmberPulse,
                                )
                            }
                            Text(
                                text = activeMedia.denialReason.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            HorizontalDivider(color = GlassOutline.copy(alpha = 0.5f))
                            Text(
                                text = stringResource(R.string.sheet_keep_playing_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                item {
                    Text(
                        text = "${stringResource(R.string.sheet_qualities_title)} (${activeMedia.qualities.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = ElectricCyan,
                    )
                }

                items(activeMedia.qualities, key = { it.id }) { option ->
                    val isSelected = option.id == selectedQualityId
                    QualityOptionRow(
                        option = option,
                        selected = isSelected,
                        onSelect = { selectedQualityId = option.id },
                    )
                }

                item {
                    val chosen = activeMedia.qualities.firstOrNull { it.id == selectedQualityId }
                        ?: activeMedia.qualities.firstOrNull()
                    Button(
                        onClick = {
                            if (chosen != null) {
                                onRequestDownload(activeMedia, chosen)
                            }
                        },
                        enabled = chosen != null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCyan,
                            contentColor = Color(0xFF002026),
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("sheet_start_download_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = null,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (chosen != null) {
                                "${stringResource(R.string.sheet_download_action)} (${chosen.tier.label})"
                            } else {
                                stringResource(R.string.sheet_download_action)
                            },
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QualityOptionRow(
    option: MediaQualityOption,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) CyanContainer.copy(alpha = 0.55f) else MidnightElevated,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) ElectricCyan else GlassOutline,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .testTag("quality_option_${option.tier.name}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(
                selected = selected,
                onClick = onSelect,
            )
            Spacer(Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = option.tier.label,
                            style = TechMonoStyle.copy(fontWeight = FontWeight.Bold),
                            color = if (selected) ElectricCyan else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = option.containerLabel,
                        style = TechMonoStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (option.isHighestAvailable) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(EmeraldContainer)
                                .border(0.5.dp, EmeraldNeon, RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.sheet_highest_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldNeon,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val sizeText = if (option.estimatedSizeBytes != null && option.estimatedSizeBytes > 0) {
                        QualityMetadataParser.formatBytesArabic(option.estimatedSizeBytes)
                    } else {
                        stringResource(R.string.sheet_size_unknown)
                    }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = sizeText,
                            style = TechMonoStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (option.hasAudio == false) {
                                Icons.AutoMirrored.Filled.VolumeOff
                            } else {
                                Icons.AutoMirrored.Filled.VolumeUp
                            },
                            contentDescription = null,
                            tint = if (option.hasAudio == false) AmberPulse else EmeraldNeon,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = when (option.hasAudio) {
                                true -> stringResource(R.string.sheet_audio_included)
                                false -> stringResource(R.string.sheet_video_only)
                                null -> "حالة الصوت غير محددة"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (option.hasAudio == false) AmberPulse else EmeraldNeon,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DownloadConfirmationDialog(
    pending: PendingDownloadConfirmation?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (pending == null) return
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightCard,
        title = {
            Text(
                text = stringResource(R.string.confirm_dialog_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.confirm_dialog_message),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Surface(
                    color = MidnightElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, GlassOutline),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = pending.media.title,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "الجودة: ${pending.quality.tier.label} (${pending.quality.containerLabel})",
                            style = MaterialTheme.typography.bodySmall,
                            color = ElectricCyan,
                        )
                        Text(
                            text = "الحجم المتوقع: ${
                                QualityMetadataParser.formatBytesArabic(pending.quality.estimatedSizeBytes)
                            }",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCyan,
                    contentColor = Color(0xFF002026),
                ),
                modifier = Modifier.testTag("confirm_download_button"),
            ) {
                Text(stringResource(R.string.confirm_dialog_confirm))
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_download_button"),
            ) {
                Text(stringResource(R.string.confirm_dialog_cancel))
            }
        },
    )
}
