package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AppealCategory
import com.example.model.ModerationAppeal
import com.example.policies.PlatformPoliciesCatalog
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SignalRed
import com.example.ui.theme.StudioCardSurface
import com.example.ui.theme.StudioDeepSpace
import com.example.ui.theme.StudioElectricBlue
import com.example.ui.theme.StudioGlassBorder
import com.example.ui.theme.StudioLavenderText
import com.example.ui.theme.StudioRoyalPurple

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PoliciesAndSafetyScreen(
    appeals: List<ModerationAppeal>,
    onSubmitAppeal: (AppealCategory, referenceId: String, statement: String) -> String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }
    var expandedId by remember { mutableStateOf<String?>(PlatformPoliciesCatalog.sections.firstOrNull()?.id) }
    var selectedCategory by remember { mutableStateOf(AppealCategory.COPYRIGHT) }
    var referenceId by remember { mutableStateOf("") }
    var statement by remember { mutableStateOf("") }
    var appealError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioDeepSpace)
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(modifier = Modifier.widthIn(max = 800.dp).fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("policies_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PureWhite)
                }
                Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = StudioElectricBlue)
                Column {
                    Text("Policies, Trust & Appeals", style = MaterialTheme.typography.headlineSmall, color = PureWhite, fontWeight = FontWeight.Bold)
                    Text("Legal, Copyright, Privacy, Monetization & Global Payment Rules", style = MaterialTheme.typography.labelSmall, color = StudioLavenderText)
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(PlatformPoliciesCatalog.sections, key = { it.id }) { doc ->
                    val expanded = expandedId == doc.id
                    Surface(
                        color = StudioCardSurface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (expanded) StudioElectricBlue else StudioGlassBorder, RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { expandedId = if (expanded) null else doc.id }
                            .testTag("policy_section_${doc.id}"),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(doc.title, style = MaterialTheme.typography.titleSmall, color = PureWhite, fontWeight = FontWeight.Bold)
                                    Text(doc.summary, style = MaterialTheme.typography.labelSmall, color = StudioLavenderText)
                                }
                                Icon(
                                    imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                    contentDescription = "Expand policy",
                                    tint = PureWhite,
                                )
                            }
                            AnimatedVisibility(visible = expanded) {
                                Text(doc.fullText, style = MaterialTheme.typography.bodySmall, color = PureWhite)
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        color = StudioCardSurface,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().border(1.dp, StudioGlassBorder, RoundedCornerShape(16.dp)),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.Gavel, contentDescription = null, tint = StudioRoyalPurple)
                                Text("Submit Appeal or Copyright Counter-Notice", style = MaterialTheme.typography.titleSmall, color = PureWhite, fontWeight = FontWeight.Bold)
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AppealCategory.entries.forEach { cat ->
                                    FilterChip(
                                        selected = selectedCategory == cat,
                                        onClick = { selectedCategory = cat },
                                        label = { Text(cat.label) },
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = referenceId,
                                onValueChange = { referenceId = it },
                                label = { Text("Post / Track / Transaction ID (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("appeal_reference_input"),
                            )
                            OutlinedTextField(
                                value = statement,
                                onValueChange = { statement = it; appealError = null },
                                label = { Text("Detailed Explanation or Rights License Statement") },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth().testTag("appeal_statement_input"),
                            )
                            if (!appealError.isNullOrBlank()) {
                                Text(appealError!!, style = MaterialTheme.typography.labelSmall, color = SignalRed)
                            }
                            Button(
                                onClick = {
                                    val err = onSubmitAppeal(selectedCategory, referenceId, statement)
                                    if (err != null) {
                                        appealError = err
                                    } else {
                                        referenceId = ""
                                        statement = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioRoyalPurple),
                                modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("submit_appeal_button"),
                            ) {
                                Text("Submit Official Appeal")
                            }
                        }
                    }
                }

                if (appeals.isNotEmpty()) {
                    item {
                        Text("Submitted Appeals (${appeals.size})", style = MaterialTheme.typography.titleSmall, color = PureWhite, fontWeight = FontWeight.Bold)
                    }
                    items(appeals, key = { it.id }) { app ->
                        Surface(
                            color = StudioCardSurface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, StudioGlassBorder, RoundedCornerShape(12.dp)),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("${app.category.label} • ${app.status}", style = MaterialTheme.typography.labelSmall, color = StudioElectricBlue)
                                Text("Ref: ${app.referenceId} • ${app.timestampLabel}", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                                Text(app.statement, style = MaterialTheme.typography.bodySmall, color = StudioLavenderText)
                            }
                        }
                    }
                }
            }
        }
    }
}
