package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.formatPkrLong
import com.example.data.RestaurantStatus
import com.example.data.SubscriptionTier
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.MetricKpiCard
import com.example.ui.components.StatusBadge
import com.example.ui.state.MainViewModel

@Composable
fun AdminWorkspaceScreen(
    mainViewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val allRestaurantsState by mainViewModel.adminRestaurantsState.collectAsStateWithLifecycle()
    val plansState by mainViewModel.subscriptionPlansState.collectAsStateWithLifecycle()
    val logsState by mainViewModel.auditLogsState.collectAsStateWithLifecycle()

    var editingTier by remember { mutableStateOf<SubscriptionTier?>(null) }

    if (!mainViewModel.isPlatformAdmin) {
        EmptyStateCard(
            icon = Icons.Default.Security,
            title = "Super Admin Access Restricted",
            description = "This console is protected for the verified platform owner account.",
            modifier = Modifier.padding(16.dp)
        )
        return
    }

    val restaurants = (allRestaurantsState as? UiState.Success)?.data ?: emptyList()
    val plans = (plansState as? UiState.Success)?.data ?: emptyList()
    val logs = (logsState as? UiState.Success)?.data ?: emptyList()

    val activeCount = restaurants.count { it.status == "ACTIVE" }
    val suspendedCount = restaurants.count { it.status == "SUSPENDED" }
    val estimatedMrr = restaurants.filter { it.status == "ACTIVE" }.sumOf { rest ->
        val tier = SubscriptionTier.safeValueOf(rest.subscriptionPlan)
        val doc = plans.firstOrNull { it.code == tier.name }
        doc?.monthlyPricePkr ?: tier.defaultMonthlyPkr
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Super Admin Console", style = MaterialTheme.typography.headlineLarge)
                StatusBadge(text = "VERIFIED")
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricKpiCard(
                    title = "Registered Tenants",
                    value = "${restaurants.size}",
                    subtitle = "$activeCount active • $suspendedCount suspended",
                    icon = Icons.Default.Business,
                    modifier = Modifier.weight(1f)
                )
                MetricKpiCard(
                    title = "Platform MRR",
                    value = formatPkrLong(estimatedMrr),
                    subtitle = "ARR ${formatPkrLong(estimatedMrr * 12)}",
                    icon = Icons.Default.MonetizationOn,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Text("Subscription Plan Pricing (Configurable)", style = MaterialTheme.typography.titleMedium)
        }

        items(SubscriptionTier.entries) { tier ->
            val doc = plans.firstOrNull { it.code == tier.name }
            val monthly = doc?.monthlyPricePkr ?: tier.defaultMonthlyPkr
            val annual = doc?.annualPricePkr ?: tier.defaultAnnualPkr
            val maxProd = doc?.maxProducts ?: tier.defaultMaxProducts
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(tier.displayName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${formatPkrLong(monthly)}/mo • ${formatPkrLong(annual)}/yr • Max $maxProd items",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = { editingTier = tier }) {
                        Text("Edit")
                    }
                }
            }
        }

        item {
            Text("Restaurant Tenants", style = MaterialTheme.typography.titleMedium)
        }

        when (allRestaurantsState) {
            is UiState.Loading -> item { LoadingStateBox("Loading tenants...") }
            is UiState.Error -> item { ErrorStateCard((allRestaurantsState as UiState.Error).message) }
            is UiState.Success -> {
                if (restaurants.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.AdminPanelSettings,
                            title = "No Restaurants Registered",
                            description = "Restaurants created by owners will appear here for governance."
                        )
                    }
                } else {
                    items(restaurants, key = { it.id }) { rest ->
                        val isSuspended = rest.status == "SUSPENDED"
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rest.name, style = MaterialTheme.typography.titleMedium)
                                        Text("${rest.cuisine} • ${rest.subscriptionPlan}", style = MaterialTheme.typography.bodyMedium)
                                    }
                                    StatusBadge(
                                        text = rest.status,
                                        containerColor = if (isSuspended) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (isSuspended) {
                                        Button(
                                            onClick = { mainViewModel.adminSetRestaurantStatus(rest.id, RestaurantStatus.ACTIVE) },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Activate") }
                                    } else {
                                        OutlinedButton(
                                            onClick = { mainViewModel.adminSetRestaurantStatus(rest.id, RestaurantStatus.SUSPENDED) },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Suspend") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("Recent Audit Logs (${logs.size})", style = MaterialTheme.typography.titleMedium)
        }

        items(logs.take(10), key = { it.id }) { log ->
            Card(
                shape = MaterialTheme.shapes.small,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("${log.action} • ${log.targetType}", style = MaterialTheme.typography.labelLarge)
                    Text(log.details, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }

    editingTier?.let { tier ->
        val existing = plans.firstOrNull { it.code == tier.name }
        var monthly by remember { mutableStateOf((existing?.monthlyPricePkr ?: tier.defaultMonthlyPkr).toString()) }
        var annual by remember { mutableStateOf((existing?.annualPricePkr ?: tier.defaultAnnualPkr).toString()) }
        var maxProd by remember { mutableStateOf((existing?.maxProducts ?: tier.defaultMaxProducts).toString()) }
        AlertDialog(
            onDismissRequest = { editingTier = null },
            title = { Text("Configure ${tier.displayName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = monthly, onValueChange = { monthly = it }, label = { Text("Monthly PKR") })
                    OutlinedTextField(value = annual, onValueChange = { annual = it }, label = { Text("Annual PKR") })
                    OutlinedTextField(value = maxProd, onValueChange = { maxProd = it }, label = { Text("Max Products") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    mainViewModel.adminSaveSubscriptionPlan(
                        tier = tier,
                        monthlyPkr = monthly.toLongOrNull() ?: tier.defaultMonthlyPkr,
                        annualPkr = annual.toLongOrNull() ?: tier.defaultAnnualPkr,
                        maxProducts = maxProd.toLongOrNull() ?: tier.defaultMaxProducts
                    )
                    editingTier = null
                }) { Text("Save Plan") }
            },
            dismissButton = { TextButton(onClick = { editingTier = null }) { Text("Cancel") } }
        )
    }
}
