package com.example.vidora.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.vidora.engine.QualityMetadataParser
import com.example.vidora.engine.SourceAdapter
import com.example.vidora.model.SessionDownloadStatus
import com.example.vidora.model.SessionDownloadTask
import com.example.vidora.ui.theme.AmberContainer
import com.example.vidora.ui.theme.AmberPulse
import com.example.vidora.ui.theme.CrimsonShield
import com.example.vidora.ui.theme.CyanContainer
import com.example.vidora.ui.theme.ElectricCyan
import com.example.vidora.ui.theme.EmeraldContainer
import com.example.vidora.ui.theme.EmeraldNeon
import com.example.vidora.ui.theme.GlassOutline
import com.example.vidora.ui.theme.MidnightCard
import com.example.vidora.ui.theme.MidnightElevated
import com.example.vidora.ui.theme.ObsidianVoid
import com.example.vidora.ui.theme.SoftViolet
import com.example.vidora.ui.theme.TechMonoStyle
import com.example.vidora.ui.theme.VioletContainer

@Composable
fun DownloadsAndAdaptersScreen(
    downloads: List<SessionDownloadTask>,
    adapters: List<SourceAdapter>,
    onToggleAdapter: (String) -> Unit,
    onRegisterDynamicAdapter: (String) -> Result<String>,
    modifier: Modifier = Modifier,
) {
    var showAddAdapterDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.CloudDownload,
                        contentDescription = null,
                        tint = ElectricCyan,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.downloads_section_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(VioletContainer)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.downloads_session_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = SoftViolet,
                    )
                }
            }
        }

        if (downloads.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MidnightCard),
                    border = BorderStroke(1.dp, GlassOutline),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudDownload,
                            contentDescription = null,
                            tint = ElectricCyan.copy(alpha = 0.65f),
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            text = stringResource(R.string.downloads_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(downloads, key = { it.downloadManagerId }) { task ->
                SessionDownloadCard(task)
            }
        }

        item {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Extension,
                        contentDescription = null,
                        tint = SoftViolet,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.adapters_section_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }

        items(adapters, key = { it.id }) { adapter ->
            AdapterCard(
                adapter = adapter,
                onToggle = { onToggleAdapter(adapter.id) },
            )
        }

        item {
            OutlinedButton(
                onClick = { showAddAdapterDialog = true },
                border = BorderStroke(1.dp, ElectricCyan),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_adapter_button"),
            ) {
                Icon(Icons.Filled.AddCircleOutline, contentDescription = null, tint = ElectricCyan)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.adapters_add_button),
                    color = ElectricCyan,
                )
            }
        }
    }

    if (showAddAdapterDialog) {
        AddDynamicAdapterDialog(
            onDismiss = { showAddAdapterDialog = false },
            onSave = { json ->
                val result = onRegisterDynamicAdapter(json)
                if (result.isSuccess) {
                    showAddAdapterDialog = false
                }
                result
            },
        )
    }
}

@Composable
private fun SessionDownloadCard(task: SessionDownloadTask) {
    val (statusLabel, statusColor) = when (task.status) {
        SessionDownloadStatus.PENDING -> "في الانتظار" to AmberPulse
        SessionDownloadStatus.RUNNING -> "جارٍ التنزيل (${task.progressPercent}%)" to ElectricCyan
        SessionDownloadStatus.PAUSED -> "متوقف مؤقتًا" to AmberPulse
        SessionDownloadStatus.COMPLETED -> "مكتمل" to EmeraldNeon
        SessionDownloadStatus.FAILED -> "فشل" to CrimsonShield
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MidnightCard),
        border = BorderStroke(1.dp, GlassOutline),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = statusColor,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = task.qualityLabel,
                    style = TechMonoStyle,
                    color = ElectricCyan,
                )
                Text(
                    text = QualityMetadataParser.formatBytesArabic(task.fileSizeBytes),
                    style = TechMonoStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            LinearProgressIndicator(
                progress = { (task.progressPercent / 100f).coerceIn(0f, 1f) },
                color = statusColor,
                trackColor = MidnightElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
            )
            task.errorReason?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = CrimsonShield,
                )
            }
        }
    }
}

@Composable
private fun AdapterCard(
    adapter: SourceAdapter,
    onToggle: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MidnightCard),
        border = BorderStroke(1.dp, GlassOutline),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = adapter.name,
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (adapter.isCertified) EmeraldContainer else AmberContainer)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (adapter.isCertified) {
                                Icon(
                                    imageVector = Icons.Filled.Verified,
                                    contentDescription = null,
                                    tint = EmeraldNeon,
                                    modifier = Modifier.size(12.dp),
                                )
                                Spacer(Modifier.width(3.dp))
                            }
                            Text(
                                text = if (adapter.isCertified) "معتمد" else "قيد الاختبار",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (adapter.isCertified) EmeraldNeon else AmberPulse,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = adapter.hostDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (adapter.isBuiltIn) "محول أساسي • ID: ${adapter.id}" else "محول ديناميكي (JSON) • ID: ${adapter.id}",
                    style = TechMonoStyle,
                    color = SoftViolet,
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = adapter.enabled,
                onCheckedChange = { onToggle() },
            )
        }
    }
}

@Composable
private fun AddDynamicAdapterDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Result<String>,
) {
    var jsonText by remember {
        mutableStateOf(
            """
            {
              "id": "custom_archive_mp4",
              "name": "محول الأرشيف المفتوح",
              "hostPattern": "archive.org",
              "allowedExtensions": ["mp4", "webm"],
              "requireExplicitDownloadAttr": false
            }
            """.trimIndent()
        )
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightCard,
        title = {
            Text(
                text = stringResource(R.string.adapters_dialog_title),
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "أضف قواعد مصدر جديد بصيغة JSON لتفعيله فورًا في سجل المحولات دون إعادة بناء التطبيق:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = jsonText,
                        onValueChange = {
                            jsonText = it
                            errorMsg = null
                        },
                        textStyle = TechMonoStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                        minLines = 6,
                        maxLines = 10,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("adapter_json_input"),
                    )
                }
                errorMsg?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonShield,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val res = onSave(jsonText)
                    if (res.isFailure) {
                        errorMsg = res.exceptionOrNull()?.message ?: "صيغة JSON غير صالحة"
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCyan,
                    contentColor = Color(0xFF002026),
                ),
                modifier = Modifier.testTag("save_dynamic_adapter_button"),
            ) {
                Text(stringResource(R.string.adapters_dialog_save))
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(stringResource(R.string.confirm_dialog_cancel))
            }
        },
    )
}
