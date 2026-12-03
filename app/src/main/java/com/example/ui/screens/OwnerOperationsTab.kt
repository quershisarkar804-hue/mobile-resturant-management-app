package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.TableRestaurant
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import com.example.core.formatPkr
import com.example.data.DiningTable
import com.example.data.InventoryItem
import com.example.data.Restaurant
import com.example.data.StaffMember
import com.example.data.StaffRole
import com.example.data.TableStatus
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.StatusBadge
import com.example.ui.state.MainViewModel

private enum class OpsSubTab { TABLES, INVENTORY, STAFF, SETTINGS }

@Composable
fun OwnerOperationsTab(
    restaurant: Restaurant,
    tablesState: UiState<List<DiningTable>>,
    inventoryState: UiState<List<InventoryItem>>,
    staffState: UiState<List<StaffMember>>,
    mainViewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    var subTab by remember { mutableStateOf(OpsSubTab.TABLES) }
    var showAddTable by remember { mutableStateOf(false) }
    var showAddInventory by remember { mutableStateOf(false) }
    var showAddStaff by remember { mutableStateOf(false) }
    var qrPreviewTable by remember { mutableStateOf<DiningTable?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                OpsSubTab.TABLES to "Tables",
                OpsSubTab.INVENTORY to "Stock",
                OpsSubTab.STAFF to "Staff",
                OpsSubTab.SETTINGS to "Settings"
            ).forEach { (tab, label) ->
                FilterChip(
                    selected = subTab == tab,
                    onClick = { subTab = tab },
                    label = { Text(label) }
                )
            }
        }

        when (subTab) {
            OpsSubTab.TABLES -> {
                when (tablesState) {
                    is UiState.Loading -> LoadingStateBox("Loading tables...")
                    is UiState.Error -> ErrorStateCard(tablesState.message, Modifier.padding(16.dp))
                    is UiState.Success -> {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item {
                                Button(
                                    onClick = { showAddTable = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add Dining Table")
                                }
                            }
                            if (tablesState.data.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        icon = Icons.Default.TableRestaurant,
                                        title = "No Tables Configured",
                                        description = "Add dine-in tables and generate QR ordering codes."
                                    )
                                }
                            } else {
                                items(tablesState.data, key = { it.id }) { table ->
                                    val status = TableStatus.safeValueOf(table.status)
                                    Card(
                                        shape = MaterialTheme.shapes.medium,
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(
                                                    "Table ${table.tableNumber}",
                                                    style = MaterialTheme.typography.titleMedium
                                                )
                                                Text(
                                                    "${table.capacity} seats",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                StatusBadge(
                                                    text = status.name,
                                                    containerColor = when (status) {
                                                        TableStatus.AVAILABLE -> MaterialTheme.colorScheme.primaryContainer
                                                        TableStatus.OCCUPIED -> MaterialTheme.colorScheme.errorContainer
                                                        TableStatus.RESERVED -> MaterialTheme.colorScheme.secondaryContainer
                                                    }
                                                )
                                                IconButton(onClick = { qrPreviewTable = table }) {
                                                    Icon(Icons.Default.QrCode2, contentDescription = "QR Table Order")
                                                }
                                                OutlinedButton(
                                                    onClick = { mainViewModel.cycleTableStatus(restaurant.id, table) }
                                                ) {
                                                    Text("Cycle")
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

            OpsSubTab.INVENTORY -> {
                when (inventoryState) {
                    is UiState.Loading -> LoadingStateBox("Loading inventory...")
                    is UiState.Error -> ErrorStateCard(inventoryState.message, Modifier.padding(16.dp))
                    is UiState.Success -> {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item {
                                Button(
                                    onClick = { showAddInventory = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add Ingredient / Stock")
                                }
                            }
                            if (inventoryState.data.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        icon = Icons.Default.Inventory2,
                                        title = "No Inventory Items",
                                        description = "Track raw ingredients, suppliers, and low-stock alerts."
                                    )
                                }
                            } else {
                                items(inventoryState.data, key = { it.id }) { item ->
                                    val isLow = item.quantity <= item.lowStockThreshold
                                    Card(
                                        shape = MaterialTheme.shapes.medium,
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text(item.name, style = MaterialTheme.typography.titleMedium)
                                                    if (isLow) {
                                                        StatusBadge(
                                                            text = "LOW STOCK",
                                                            containerColor = MaterialTheme.colorScheme.errorContainer,
                                                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                                                        )
                                                    }
                                                }
                                                Text(
                                                    "${item.quantity} ${item.unit} • ${item.supplierName} • ${formatPkr(item.costPerUnit)}/${item.unit}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(
                                                    onClick = {
                                                        mainViewModel.adjustInventory(
                                                            restaurant.id,
                                                            item.id,
                                                            (item.quantity - 1.0).coerceAtLeast(0.0)
                                                        )
                                                    }
                                                ) {
                                                    Icon(Icons.Default.Remove, contentDescription = "Deduct stock")
                                                }
                                                IconButton(
                                                    onClick = {
                                                        mainViewModel.adjustInventory(
                                                            restaurant.id,
                                                            item.id,
                                                            item.quantity + 1.0
                                                        )
                                                    }
                                                ) {
                                                    Icon(Icons.Default.Add, contentDescription = "Restock")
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

            OpsSubTab.STAFF -> {
                when (staffState) {
                    is UiState.Loading -> LoadingStateBox("Loading staff roster...")
                    is UiState.Error -> ErrorStateCard(staffState.message, Modifier.padding(16.dp))
                    is UiState.Success -> {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item {
                                Button(
                                    onClick = { showAddStaff = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add Staff Member")
                                }
                            }
                            if (staffState.data.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        icon = Icons.Default.Group,
                                        title = "No Staff Added",
                                        description = "Assign managers, chefs, cashiers, waiters, and riders."
                                    )
                                }
                            } else {
                                items(staffState.data, key = { it.id }) { member ->
                                    Card(
                                        shape = MaterialTheme.shapes.medium,
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(member.name, style = MaterialTheme.typography.titleMedium)
                                                Text(
                                                    "${member.role} • ${member.shift}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    if (member.onDuty) "On Duty" else "Off",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Switch(
                                                    checked = member.onDuty,
                                                    onCheckedChange = {
                                                        mainViewModel.toggleStaffDuty(restaurant.id, member.id, it)
                                                    }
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

            OpsSubTab.SETTINGS -> {
                var name by remember(restaurant.id) { mutableStateOf(restaurant.name) }
                var cuisine by remember(restaurant.id) { mutableStateOf(restaurant.cuisine) }
                var description by remember(restaurant.id) { mutableStateOf(restaurant.description) }
                var hours by remember(restaurant.id) { mutableStateOf(restaurant.openingHours) }
                var deliveryFee by remember(restaurant.id) { mutableStateOf(restaurant.deliveryFee.toInt().toString()) }
                var taxRate by remember(restaurant.id) { mutableStateOf(restaurant.taxRatePercent.toInt().toString()) }
                var serviceRate by remember(restaurant.id) { mutableStateOf(restaurant.serviceChargePercent.toInt().toString()) }
                var openNow by remember(restaurant.id) { mutableStateOf(restaurant.openNow) }

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Restaurant Name") }, modifier = Modifier.fillMaxWidth())
                    }
                    item {
                        OutlinedTextField(value = cuisine, onValueChange = { cuisine = it }, label = { Text("Cuisine") }, modifier = Modifier.fillMaxWidth())
                    }
                    item {
                        OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                    }
                    item {
                        OutlinedTextField(value = hours, onValueChange = { hours = it }, label = { Text("Opening Hours") }, modifier = Modifier.fillMaxWidth())
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = deliveryFee, onValueChange = { deliveryFee = it }, label = { Text("Delivery Rs.") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = taxRate, onValueChange = { taxRate = it }, label = { Text("Tax %") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = serviceRate, onValueChange = { serviceRate = it }, label = { Text("Svc %") }, modifier = Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Accepting Orders (Open Now)", style = MaterialTheme.typography.titleMedium)
                            Switch(checked = openNow, onCheckedChange = { openNow = it })
                        }
                    }
                    item {
                        Button(
                            onClick = {
                                mainViewModel.updateRestaurantSettings(
                                    restaurantId = restaurant.id,
                                    name = name,
                                    cuisine = cuisine,
                                    description = description,
                                    openingHours = hours,
                                    deliveryFee = deliveryFee.toDoubleOrNull() ?: restaurant.deliveryFee,
                                    taxRate = taxRate.toDoubleOrNull() ?: restaurant.taxRatePercent,
                                    serviceCharge = serviceRate.toDoubleOrNull() ?: restaurant.serviceChargePercent,
                                    openNow = openNow
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save Restaurant Settings")
                        }
                    }
                }
            }
        }
    }

    if (showAddTable) {
        var num by remember { mutableStateOf("T-04") }
        var cap by remember { mutableStateOf("4") }
        AlertDialog(
            onDismissRequest = { showAddTable = false },
            title = { Text("Add Table") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = num, onValueChange = { num = it }, label = { Text("Table Number") })
                    OutlinedTextField(value = cap, onValueChange = { cap = it }, label = { Text("Capacity") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    mainViewModel.addTable(restaurant.id, num, cap.toLongOrNull() ?: 4L)
                    showAddTable = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddTable = false }) { Text("Cancel") } }
        )
    }

    qrPreviewTable?.let { tbl ->
        AlertDialog(
            onDismissRequest = { qrPreviewTable = null },
            title = { Text("Table ${tbl.tableNumber} • QR Ordering") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Icon(
                        imageVector = Icons.Default.QrCode2,
                        contentDescription = "QR code",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.height(110.dp).width(110.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Deep Link: restaurantflow://dinein/${restaurant.id}/${tbl.tableNumber}",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            },
            confirmButton = { TextButton(onClick = { qrPreviewTable = null }) { Text("Done") } }
        )
    }

    if (showAddInventory) {
        var name by remember { mutableStateOf("") }
        var unit by remember { mutableStateOf("kg") }
        var qty by remember { mutableStateOf("10") }
        var threshold by remember { mutableStateOf("5") }
        var supplier by remember { mutableStateOf("") }
        var cost by remember { mutableStateOf("450") }
        AlertDialog(
            onDismissRequest = { showAddInventory = false },
            title = { Text("Add Ingredient") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Ingredient Name") })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Qty") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit") }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = threshold, onValueChange = { threshold = it }, label = { Text("Alert Below") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = cost, onValueChange = { cost = it }, label = { Text("Cost Rs.") }, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = supplier, onValueChange = { supplier = it }, label = { Text("Supplier") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        mainViewModel.addInventoryItem(
                            restaurant.id,
                            name,
                            unit,
                            qty.toDoubleOrNull() ?: 0.0,
                            threshold.toDoubleOrNull() ?: 5.0,
                            supplier,
                            cost.toDoubleOrNull() ?: 0.0
                        )
                        showAddInventory = false
                    },
                    enabled = name.isNotBlank()
                ) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddInventory = false }) { Text("Cancel") } }
        )
    }

    if (showAddStaff) {
        var name by remember { mutableStateOf("") }
        var role by remember { mutableStateOf(StaffRole.WAITER) }
        var shift by remember { mutableStateOf("Evening 4PM - 12AM") }
        var phone by remember { mutableStateOf("+92-300-") }
        AlertDialog(
            onDismissRequest = { showAddStaff = false },
            title = { Text("Add Staff Member") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") })
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StaffRole.entries.take(3).forEach { r ->
                            FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.name) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StaffRole.entries.drop(3).forEach { r ->
                            FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.name) })
                        }
                    }
                    OutlinedTextField(value = shift, onValueChange = { shift = it }, label = { Text("Shift") })
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        mainViewModel.addStaff(restaurant.id, name, role, shift, phone)
                        showAddStaff = false
                    },
                    enabled = name.trim().length >= 2
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddStaff = false }) { Text("Cancel") } }
        )
    }
}
