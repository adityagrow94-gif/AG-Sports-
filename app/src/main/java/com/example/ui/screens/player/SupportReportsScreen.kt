package com.example.ui.screens.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.ReportCategory
import com.example.data.model.ReportStatus
import com.example.data.model.SupportReport
import com.example.data.model.UiState
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ArenaBlack
import com.example.ui.theme.ArenaNeonCard
import com.example.ui.theme.ArenaObsidian
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.EmptyArenaState
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonPurpleLight
import com.example.ui.theme.PrimaryNeonButton
import com.example.ui.theme.StatusPill

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SupportReportsScreen(
    userName: String,
    reportsState: UiState<List<SupportReport>>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSubmitReport: (ReportCategory, String, String, String?) -> Unit
) {
    BackHandler(onBack = onBack)

    var category by remember { mutableStateOf(ReportCategory.TOURNAMENT_ISSUE) }
    var subject by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var relatedId by remember { mutableStateOf("") }

    val reports = (reportsState as? UiState.Success)?.data.orEmpty()

    Scaffold(
        containerColor = ArenaBlack,
        topBar = {
            TopAppBar(
                title = { Text("SUPPORT & REPORTS", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = CrispWhite)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ArenaObsidian, titleContentColor = CrispWhite)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                ArenaNeonCard(borderColor = NeonPurple.copy(alpha = 0.5f)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("SUBMIT A REPORT", style = MaterialTheme.typography.titleLarge, color = CrispWhite)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ReportCategory.entries.forEach { cat ->
                                FilterChip(
                                    selected = category == cat,
                                    onClick = { category = cat },
                                    label = { Text(cat.label) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = subject,
                            onValueChange = { subject = it.take(100) },
                            label = { Text("Subject") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = relatedId,
                            onValueChange = { relatedId = it.take(64) },
                            label = { Text("Tournament or Match ID (Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it.take(1000) },
                            label = { Text("Describe the issue or feedback") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        PrimaryNeonButton(
                            text = if (isBusy) "Submitting..." else "Submit Report",
                            onClick = {
                                onSubmitReport(category, subject, description, relatedId.ifBlank { null })
                                subject = ""
                                description = ""
                                relatedId = ""
                            },
                            enabled = !isBusy && subject.trim().length >= 3 && description.trim().length >= 5,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item {
                Text("MY TICKETS (${reports.size})", style = MaterialTheme.typography.titleLarge, color = CrispWhite)
            }

            if (reports.isEmpty()) {
                item {
                    EmptyArenaState(
                        title = "No Tickets Submitted",
                        subtitle = "Report tournament issues, incorrect scores, or feedback above.",
                        icon = Icons.Default.SupportAgent
                    )
                }
            } else {
                items(reports, key = { it.id }) { report ->
                    val statusColor = when (report.parsedStatus) {
                        ReportStatus.OPEN -> ElectricBlue
                        ReportStatus.IN_REVIEW -> AmberWarning
                        ReportStatus.RESOLVED -> EmeraldLive
                        ReportStatus.CLOSED -> MutedSteel
                    }
                    ArenaNeonCard {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(report.subject, style = MaterialTheme.typography.titleMedium, color = CrispWhite, modifier = Modifier.weight(1f))
                                StatusPill(label = report.parsedStatus.label, color = statusColor)
                            }
                            Text(report.parsedCategory.label, style = MaterialTheme.typography.labelSmall, color = NeonPurpleLight)
                            Text(report.description, style = MaterialTheme.typography.bodyMedium, color = MutedSteel)
                            if (!report.adminReply.isNullOrBlank()) {
                                Text("Admin Reply: ${report.adminReply}", style = MaterialTheme.typography.bodyMedium, color = ElectricBlue)
                            }
                        }
                    }
                }
            }
        }
    }
}
