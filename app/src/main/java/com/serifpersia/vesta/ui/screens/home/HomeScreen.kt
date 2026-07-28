package com.serifpersia.vesta.ui.screens.home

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.serifpersia.vesta.ui.components.MedicationCard
import com.serifpersia.vesta.ui.components.SectionHeader
import com.serifpersia.vesta.ui.components.StatCard
import com.serifpersia.vesta.ui.components.scheduleLabel
import com.serifpersia.vesta.viewmodel.HomeViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onAddMedication: () -> Unit,
    onMedicationClick: (Long) -> Unit,
    viewModel: HomeViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Vesta",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddMedication,
                containerColor = MaterialTheme.colorScheme.primary,
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add medication")
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StatCard(
                        label = "Doses",
                        value = "${state.totalDoses}",
                        modifier = Modifier.weight(1f),
                    )
                    StatCard(
                        label = "Taken",
                        value = "${state.takenDoses}",
                        modifier = Modifier.weight(1f),
                    )
                    StatCard(
                        label = "Adherence",
                        value = "${(state.adherencePercent * 100).toInt()}%",
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (state.allDone && state.medications.isNotEmpty()) {
                item {
                    SectionHeader("All done for today!")
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "All medications taken today",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                }
            } else if (state.nextDoseMedication != null) {
                val nextMed = state.nextDoseMedication!!
                item {
                    SectionHeader("Next Dose")
                    MedicationCard(
                        name = nextMed.name,
                        strength = nextMed.strength,
                        strengthUnit = nextMed.strengthUnit,
                        doseQuantity = nextMed.doseQuantity,
                        times = state.nextDoseTime,
                        color = nextMed.color,
                        enabled = true,
                        onClick = { },
                    )
                }
            }

            if (state.medications.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 64.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "No medications yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Tap + to add your first medication",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            )
                        }
                    }
                }
            } else {
                item {
                    SectionHeader("Today's Medications")
                }
                items(state.medications) { med ->
                    MedicationCard(
                        name = med.name,
                        strength = med.strength,
                        strengthUnit = med.strengthUnit,
                        doseQuantity = med.doseQuantity,
                        times = med.times,
                        color = med.color,
                        enabled = med.enabled,
                        onClick = { onMedicationClick(med.id) },
                    )
                }
            }

            if (state.offDays.isNotEmpty()) {
                item {
                    SectionHeader("Upcoming")
                }
                items(state.offDays) { med ->
                    MedicationCard(
                        name = med.name,
                        strength = med.strength,
                        strengthUnit = med.strengthUnit,
                        doseQuantity = med.doseQuantity,
                        times = scheduleLabel(med),
                        color = med.color,
                        enabled = med.enabled,
                        onClick = { onMedicationClick(med.id) },
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(80.dp))
            }
        }
    }
}
