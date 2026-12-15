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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.vidora.model.QaScenarioType
import com.example.vidora.model.QaTestRecord
import com.example.vidora.model.QaTestStatus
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
import com.example.vidora.ui.theme.ObsidianVoid
import com.example.vidora.ui.theme.SoftViolet
import com.example.vidora.ui.theme.TechMonoStyle

@Composable
fun QaLabScreen(
    qaRecords: List<QaTestRecord>,
    onRunComprehensiveVerification: () -> Unit,
    onOpenScenarioInBrowser: (QaScenarioType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val passedCount = qaRecords.count { it.status == QaTestStatus.PASSED }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MidnightCard),
                border = BorderStroke(1.dp, GlassOutline),
                shape = RoundedCornerShape(20.dp),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Science,
                            contentDescription = null,
                            tint = SoftViolet,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.qa_title),
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                    Text(
                        text = stringResource(R.string.qa_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (passedCount == qaRecords.size) EmeraldContainer else CyanContainer)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "الموثق: $passedCount / ${qaRecords.size}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (passedCount == qaRecords.size) EmeraldNeon else ElectricCyan,
                            )
                        }
                        Button(
                            onClick = onRunComprehensiveVerification,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricCyan,
                                contentColor = Color(0xFF002026),
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("qa_verify_all_button"),
                        ) {
                            Icon(Icons.Filled.PlayCircleFilled, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.qa_verify_auto))
                        }
                    }
                }
            }
        }

        items(qaRecords, key = { it.scenario.name }) { record ->
            QaRecordCard(
                record = record,
                onOpenInBrowser = { onOpenScenarioInBrowser(record.scenario) },
            )
        }
    }
}

@Composable
private fun QaRecordCard(
    record: QaTestRecord,
    onOpenInBrowser: () -> Unit,
) {
    val (statusLabel, statusColor, statusBg, statusIcon) = when (record.status) {
        QaTestStatus.PENDING -> Quad(
            stringResource(R.string.qa_status_pending),
            AmberPulse,
            AmberContainer,
            Icons.Filled.HourglassEmpty,
        )
        QaTestStatus.PASSED -> Quad(
            stringResource(R.string.qa_status_passed),
            EmeraldNeon,
            EmeraldContainer,
            Icons.Filled.CheckCircle,
        )
        QaTestStatus.FAILED -> Quad(
            stringResource(R.string.qa_status_failed),
            CrimsonShield,
            CrimsonContainer,
            Icons.Filled.Error,
        )
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MidnightCard),
        border = BorderStroke(
            1.dp,
            if (record.status == QaTestStatus.PASSED) EmeraldNeon.copy(alpha = 0.5f) else GlassOutline,
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("qa_card_${record.scenario.name}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = record.scenario.titleAr,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(statusBg)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                    )
                }
            }

            Text(
                text = record.scenario.descriptionAr,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MidnightElevated)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "المتوقع: ${record.scenario.expectedButtonState.name}",
                    style = TechMonoStyle,
                    color = ElectricCyan,
                )
                record.observedButtonState?.let { observed ->
                    Text(
                        text = "المرصود: ${observed.name}",
                        style = TechMonoStyle,
                        color = statusColor,
                    )
                }
            }

            if (!record.observedDetails.isNullOrBlank()) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = Icons.Filled.Verified,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(14.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = record.observedDetails,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            OutlinedButton(
                onClick = onOpenInBrowser,
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("qa_launch_${record.scenario.name}"),
            ) {
                Icon(
                    imageVector = Icons.Filled.OpenInBrowser,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.qa_run_all),
                    color = ElectricCyan,
                )
            }
        }
    }
}

private data class Quad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
)
